package com.uwasu.agent

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class UwasuAccessibilityService : AccessibilityService() {
    companion object { @Volatile var instance: UwasuAccessibilityService? = null }

    override fun onServiceConnected() { instance = this }
    override fun onUnbind(intent: Intent?): Boolean { instance = null; return super.onUnbind(intent) }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    private fun nodes(n: AccessibilityNodeInfo? = rootInActiveWindow): List<AccessibilityNodeInfo> =
        if (n == null) emptyList()
        else listOf(n) + (0 until n.childCount).flatMap { nodes(n.getChild(it)) }

    private fun label(n: AccessibilityNodeInfo) =
        if (n.isPassword) "" else (n.text ?: n.contentDescription)?.toString().orEmpty()

    fun readScreen(): String =
        nodes().map { label(it) }.filter { it.isNotBlank() }.distinct().joinToString("\n").take(1500)

    fun tap(text: String): Boolean {
        var n = nodes().firstOrNull { label(it).equals(text, true) }
        while (n != null && !n.isClickable) n = n.parent
        return n?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
    }

    fun type(text: String): Boolean {
        val field = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        if (field.isPassword) return false
        val args = Bundle()
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        return field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun openApp(name: String): Boolean {
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val app = packageManager.queryIntentActivities(query, 0)
            .firstOrNull { it.loadLabel(packageManager).toString().equals(name, true) } ?: return false
        val launch = packageManager.getLaunchIntentForPackage(app.activityInfo.packageName) ?: return false
        startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }
}
