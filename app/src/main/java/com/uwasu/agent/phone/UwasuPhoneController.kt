package com.uwasu.agent.phone

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * User-confirmed phone actions. These open Android system apps; they do not
 * silently place calls or send messages.
 */
object UwasuPhoneController {
    fun openDialer(context: Context, phoneNumber: String = ""): Boolean {
        val intent = Intent(Intent.ACTION_DIAL).apply {
            data = if (phoneNumber.isBlank()) Uri.parse("tel:")
                   else Uri.fromParts("tel", phoneNumber.trim(), null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launch(context, intent)
    }

    fun composeSms(context: Context, phoneNumber: String, message: String = ""): Boolean {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.fromParts("smsto", phoneNumber.trim(), null)
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launch(context, intent)
    }

    fun composeEmail(context: Context, address: String, subject: String = "", body: String = ""): Boolean {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            putExtra(Intent.EXTRA_EMAIL, arrayOf(address))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launch(context, intent)
    }

    fun openWebPage(context: Context, url: String): Boolean {
        val normalized = if (url.startsWith("http://") || url.startsWith("https://")) url
                         else "https://$url"
        return launch(context, Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    fun openAppDetails(context: Context, packageName: String): Boolean {
        val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launch(context, intent)
    }

    private fun launch(context: Context, intent: Intent): Boolean =
        try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
}
