package com.fatimadev.wirelessdebugging

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

class WirelessDebuggingAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())

    private val refresh = object : Runnable {
        override fun run() {
            reportState()
            handler.postDelayed(this, 2000)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        reportState()
        handler.post(refresh)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        reportState()
    }

    private fun reportState() {
        val state = try {
            when (
                Settings.Global.getInt(
                    contentResolver,
                    "adb_wifi_enabled",
                    -1
                )
            ) {
                1 -> "ON"
                0 -> "OFF"
                else -> "UNKNOWN"
            }
        } catch (_: Exception) {
            "UNKNOWN"
        }

        val prefs = getSharedPreferences(
            "monitoring",
            MODE_PRIVATE
        )

        val previous = prefs.getString("last_confirmed_debug_state", "")

        if (state != "UNKNOWN" && state != previous) {
            prefs.edit()
                .putString("last_confirmed_debug_state", state)
                .putLong("debug_state_changed_at", System.currentTimeMillis())
                .apply()
        }

        prefs.edit()
            .putString("wireless_debugging_status", state)
            .putLong("debug_state_last_verified", System.currentTimeMillis())
            .apply()

        sendBroadcast(
            Intent("com.fatimadev.wirelessdebugging.STATUS")
                .setPackage(packageName)
        )
    }

    override fun onInterrupt() {
        handler.removeCallbacks(refresh)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
