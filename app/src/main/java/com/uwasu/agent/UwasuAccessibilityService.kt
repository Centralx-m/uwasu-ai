
// app/src/main/java/com/uwasu/agent/UwasuAccessibilityService.kt

package com.uwasu.agent

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class UwasuAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        private var activeService: UwasuAccessibilityService? = null

        fun isConnected(): Boolean {
            return activeService != null
        }

        fun readScreen(): String {
            return activeService?.readVisibleScreen()
                ?: "Accessibility service is not enabled."
        }

        fun goBack(): String {
            val service = activeService
                ?: return "Accessibility service is not enabled."

            return if (
                service.performGlobalAction(
                    GLOBAL_ACTION_BACK
                )
            ) {
                "Went back."
            } else {
                "Unable to go back."
            }
        }

        fun clickText(target: String): String {
            val service = activeService
                ?: return "Accessibility service is not enabled."

            return service.clickVisibleText(target)
        }

        fun typeText(value: String): String {
            val service = activeService
                ?: return "Accessibility service is not enabled."

            return service.typeIntoFocusedField(value)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()

        activeService = this

        serviceInfo = serviceInfo.apply {
            eventTypes =
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                AccessibilityEvent.TYPE_VIEW_CLICKED or
                AccessibilityEvent.TYPE_VIEW_FOCUSED or
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED or
                AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED

            feedbackType =
                AccessibilityServiceInfo.FEEDBACK_GENERIC

            flags =
                AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS

            notificationTimeout = 100
        }
    }

    override fun onAccessibilityEvent(
        event: AccessibilityEvent?
    ) {
        if (event == null) return

        // Screen events are processed when Uwasu requests
        // screen information or an accessibility action.
    }

    override fun onInterrupt() {
        // Android may interrupt accessibility feedback.
    }

    private fun readVisibleScreen(): String {
        val root = rootInActiveWindow
            ?: return "No accessible screen is currently available."

        return try {
            val lines = mutableListOf<String>()

            collectText(root, lines)

            if (lines.isEmpty()) {
                "No readable text found on this screen."
            } else {
                lines.distinct().joinToString("\n")
            }
        } catch (error: Exception) {
            "Could not read screen: ${error.message}"
        } finally {
            root.recycle()
        }
    }

    private fun collectText(
        node: AccessibilityNodeInfo,
        output: MutableList<String>
    ) {
        val text = node.text?.toString()?.trim()
        val description =
            node.contentDescription?.toString()?.trim()

        if (!text.isNullOrEmpty()) {
            output.add(text)
        }

        if (
            !description.isNullOrEmpty() &&
            description != text
        ) {
            output.add(description)
        }

        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue

            try {
                collectText(child, output)
            } finally {
                child.recycle()
            }
        }
    }

    private fun clickVisibleText(target: String): String {
        if (target.isBlank()) {
            return "Please specify what Uwasu should click."
        }

        val root = rootInActiveWindow
            ?: return "No accessible screen is available."

        return try {
            val matches = root.findAccessibilityNodeInfosByText(
                target
            )

            val node = matches.firstOrNull()
                ?: return "Could not find: $target"

            try {
                var clickable: AccessibilityNodeInfo? = node

                while (
                    clickable != null &&
                    !clickable.isClickable
                ) {
                    clickable = clickable.parent
                }

                val success = clickable?.performAction(
                    AccessibilityNodeInfo.ACTION_CLICK
                ) ?: false

                if (success) {
                    "Clicked: $target"
                } else {
                    "Unable to click: $target"
                }
            } finally {
                matches.forEach {
                    it.recycle()
                }
            }
        } catch (error: Exception) {
            "Click failed: ${error.message}"
        } finally {
            root.recycle()
        }
    }

    private fun typeIntoFocusedField(value: String): String {
        if (value.isEmpty()) {
            return "There is no text to enter."
        }

        val root = rootInActiveWindow
            ?: return "No accessible screen is available."

        return try {
            val focused = root.findFocus(
                AccessibilityNodeInfo.FOCUS_INPUT
            ) ?: return "No focused text field was found."

            try {
                if (!focused.isEditable) {
                    return "The focused element is not editable."
                }

                val arguments = Bundle().apply {
                    putCharSequence(
                        AccessibilityNodeInfo
                            .ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                        value
                    )
                }

                if (
                    focused.performAction(
                        AccessibilityNodeInfo.ACTION_SET_TEXT,
                        arguments
                    )
                ) {
                    "Text entered successfully."
                } else {
                    "Android rejected the text-entry action."
                }
            } finally {
                focused.recycle()
            }
        } catch (error: Exception) {
            "Text entry failed: ${error.message}"
        } finally {
            root.recycle()
        }
    }

    override fun onDestroy() {
        if (activeService === this) {
            activeService = null
        }

        super.onDestroy()
    }
}
