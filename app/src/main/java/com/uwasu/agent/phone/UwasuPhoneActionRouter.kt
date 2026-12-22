package com.uwasu.agent.phone

import android.content.Context

/**
 * Narrow action router suitable for connecting to UwasuAgent.
 * It intentionally returns a confirmation-needed result for calls and SMS.
 */
class UwasuPhoneActionRouter(private val context: Context) {
    fun handle(action: String, target: String = "", text: String = ""): String {
        return when (action.lowercase().trim()) {
            "dial" -> if (UwasuPhoneController.openDialer(context, target))
                "Dialer opened. Review the number and tap Call yourself."
                else "Could not open the dialer."

            "sms" -> if (target.isBlank()) "A phone number is required."
                else if (UwasuPhoneController.composeSms(context, target, text))
                    "Messaging app opened. Review and send the message yourself."
                else "Could not open the messaging app."

            "web" -> if (target.isBlank()) "A website address is required."
                else if (UwasuPhoneController.openWebPage(context, target))
                    "Browser opened."
                else "Could not open the browser."

            "contacts_permission_status" ->
                if (UwasuPermissionChecker.hasContacts(context))
                    "Contacts permission is granted."
                else "Contacts permission is not granted. Ask the user to enable it."

            else -> "Unsupported phone action."
        }
    }
}
