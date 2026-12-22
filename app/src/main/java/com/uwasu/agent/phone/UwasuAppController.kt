package com.uwasu.agent.phone

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

data class UwasuInstalledApp(val label: String, val packageName: String)

/** Launch installed apps by package name or visible app label. */
class UwasuAppController(private val context: Context) {
    fun launch(packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) { false }
    }

    fun findInstalledApps(query: String, limit: Int = 30): List<UwasuInstalledApp> {
        val pm = context.packageManager
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return emptyList()
        return try {
            @Suppress("DEPRECATION")
            val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            apps.mapNotNull { app ->
                val label = pm.getApplicationLabel(app).toString()
                if (label.lowercase().contains(needle)) UwasuInstalledApp(label, app.packageName) else null
            }.sortedBy { it.label.lowercase() }.take(limit)
        } catch (_: Exception) { emptyList() }
    }
}
