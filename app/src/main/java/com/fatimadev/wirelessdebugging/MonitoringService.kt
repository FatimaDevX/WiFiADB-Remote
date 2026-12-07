package com.fatimadev.wirelessdebugging

import android.app.*
import android.content.*
import android.net.*
import android.os.*
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class MonitoringService : Service() {

    private val executor = Executors.newSingleThreadScheduledExecutor()
    private var monitorTask: java.util.concurrent.ScheduledFuture<*>? = null

    private val prefs by lazy {
        getSharedPreferences("monitoring", MODE_PRIVATE)
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(1001, notification("Starting Wi-Fi monitoring"))
        checkWifi()
        monitorTask = executor.scheduleAtFixedRate(
            { checkWifi() }, 15, 15, TimeUnit.SECONDS
        )
    }

    private fun checkWifi() {
        val manager = getSystemService(ConnectivityManager::class.java)
        val network = manager.activeNetwork
        val capabilities = network?.let {
            manager.getNetworkCapabilities(it)
        }

        val connected = capabilities?.hasTransport(
            NetworkCapabilities.TRANSPORT_WIFI
        ) == true

        val status = if (connected) "CONNECTED" else "NOT CONNECTED"

        prefs.edit()
            .putBoolean("wifi_connected", connected)
            .putString("wifi_status", status)
            .putLong("last_check", System.currentTimeMillis())
            .apply()

        val intent = Intent("com.fatimadev.wirelessdebugging.STATUS")
        intent.setPackage(packageName)
        sendBroadcast(intent)

        val managerNotification =
            getSystemService(NotificationManager::class.java)

        managerNotification.notify(1001, notification("Wi-Fi: $status"))
    }

    private fun notification(message: String): Notification {
        return Notification.Builder(this, "wifi_monitor")
            .setContentTitle("Wireless Debugging")
            .setContentText(message)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setOngoing(true)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                "wifi_monitor",
                "Wi-Fi Monitoring",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        monitorTask?.cancel(true)
        executor.shutdownNow()
        prefs.edit().putBoolean("monitoring", false).apply()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
