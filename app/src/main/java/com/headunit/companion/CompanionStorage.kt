package com.headunit.companion

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.delay

object CompanionStorage {
    private const val PREFS = "headunit_prefs"
    private const val KEY_PACKAGES = "autostart_packages"
    private const val KEY_DELAY_SEC = "autostart_delay_sec"
    private const val KEY_ON_WAKE = "autostart_on_wake"
    private const val KEY_NIGHT_BRIGHTNESS = "night_brightness"

    fun getAutoStartPackages(context: Context): Set<String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PACKAGES, "") ?: ""
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    fun setAutoStartPackages(context: Context, packages: Set<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_PACKAGES, packages.joinToString(",")).apply()
    }

    fun getDelaySec(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_DELAY_SEC, 4)

    fun setDelaySec(context: Context, sec: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY_DELAY_SEC, sec.coerceIn(0, 60)).apply()
    }

    fun isWakeEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ON_WAKE, true)

    fun setWakeEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ON_WAKE, enabled).apply()
    }

    suspend fun launchSavedApps(context: Context) {
        val packages = getAutoStartPackages(context)
        if (packages.isEmpty()) return
        val delayMs = getDelaySec(context) * 1000L
        if (delayMs > 0) delay(delayMs)

        val pm = context.packageManager
        for (pkg in packages) {
            try {
                val launchIntent = pm.getLaunchIntentForPackage(pkg)
                if (launchIntent != null) {
                    launchIntent.addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                    )
                    context.startActivity(launchIntent)
                    delay(900L)
                }
            } catch (_: Exception) {
            }
        }
    }
}
