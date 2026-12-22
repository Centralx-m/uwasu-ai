
// app/src/main/java/com/uwasu/agent/UwasuToolRegistry.kt

package com.uwasu.agent

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import org.json.JSONObject
import java.time.LocalDate

class UwasuToolRegistry(context: Context) {

    private val appContext = context.applicationContext

    private val preferences = appContext.getSharedPreferences(
        "uwasu_local_tools",
        Context.MODE_PRIVATE
    )

    fun call(name: String, args: JSONObject): String {
        return try {
            when (name.lowercase()) {

                "read_screen" ->
                    UwasuAccessibilityService.readScreen()

                "go_back" ->
                    UwasuAccessibilityService.goBack()

                "click_text" -> {
                    val target = args.optString(
                        "text",
                        args.optString("target", "")
                    )
                    UwasuAccessibilityService.clickText(target)
                }

                "type_text" -> {
                    val value = args.optString("text", "")
                    UwasuAccessibilityService.typeText(value)
                }

                "open_app", "launch_app" -> {
                    val appName = args.optString(
                        "app",
                        args.optString("name", "")
                    )
                    openApp(appName)
                }

                "record_sale" -> recordSale(args)

                "get_daily_sales" -> getDailySales()

                "open_accessibility_settings" -> {
                    val intent = Intent(
                        Settings.ACTION_ACCESSIBILITY_SETTINGS
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }

                    appContext.startActivity(intent)
                    "Opening accessibility settings."
                }

                else -> "Unknown Uwasu tool: $name"
            }
        } catch (error: Exception) {
            "Tool error: ${error.message ?: "Unknown error"}"
        }
    }

    private fun openApp(appName: String): String {
        if (appName.isBlank()) {
            return "Please specify an app to open."
        }

        val launcherIntent = Intent(
            Intent.ACTION_MAIN
        ).addCategory(Intent.CATEGORY_LAUNCHER)

        val activities = if (Build.VERSION.SDK_INT >= 33) {
            appContext.packageManager.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            appContext.packageManager.queryIntentActivities(
                launcherIntent,
                0
            )
        }

        val match = activities.firstOrNull {
            it.loadLabel(appContext.packageManager)
                .toString()
                .contains(appName, ignoreCase = true)
        } ?: return "App not found: $appName"

        val packageName = match.activityInfo.packageName

        val intent = appContext.packageManager
            .getLaunchIntentForPackage(packageName)
            ?: return "Could not launch $appName."

        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)

        return "Opening ${match.loadLabel(appContext.packageManager)}."
    }

    private fun recordSale(args: JSONObject): String {
        val amount = args.optDouble(
            "amount",
            args.optDouble("value", -1.0)
        )

        if (amount <= 0 || amount.isNaN() || amount.isInfinite()) {
            return "Please provide a valid sale amount."
        }

        val today = LocalDate.now().toString()

        val currentTotal = preferences.getFloat(
            "sales_$today",
            0f
        ).toDouble()

        val newTotal = currentTotal + amount

        val saved = preferences.edit()
            .putFloat("sales_$today", newTotal.toFloat())
            .putInt(
                "sales_count_$today",
                preferences.getInt("sales_count_$today", 0) + 1
            )
            .commit()

        return if (saved) {
            "Sale recorded. Today's total is ${formatAmount(newTotal)}."
        } else {
            "Could not save the sale."
        }
    }

    private fun getDailySales(): String {
        val today = LocalDate.now().toString()

        val total = preferences.getFloat(
            "sales_$today",
            0f
        ).toDouble()

        val count = preferences.getInt(
            "sales_count_$today",
            0
        )

        return "Today's sales: ${formatAmount(total)}. Transactions: $count."
    }

    private fun formatAmount(amount: Double): String {
        return "₦" + String.format(
            java.util.Locale.US,
            "%,.2f",
            amount
        )
    }
}
