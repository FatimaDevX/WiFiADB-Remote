package com.fatimadev.wirelessdebugging

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val prefs = context.getSharedPreferences(
            "monitoring", Context.MODE_PRIVATE
        )

        if (prefs.getBoolean("monitoring", false)) {
            val service = Intent(context, MonitoringService::class.java)

            if (Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(service)
            } else {
                context.startService(service)
            }
        }
    }
}
