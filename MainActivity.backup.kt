package com.fatimadev.wirelessdebugging

import android.Manifest
import android.app.Activity
import android.content.*
import android.content.pm.PackageManager
import android.os.*
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private val prefs by lazy {
        getSharedPreferences("monitoring", MODE_PRIVATE)
    }

    private lateinit var status: TextView
    private lateinit var dashboard: LinearLayout
    private lateinit var lastCheck: TextView
    private var taps = 0

    private val handler = Handler(Looper.getMainLooper())

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateDashboard()
        }
    }

    private val refresh = object : Runnable {
        override fun run() {
            updateDashboard()
            handler.postDelayed(this, 15000)
        }
    }

    private fun dp(value: Int) =
        (value * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        buildInterface()

        val filter = IntentFilter("com.fatimadev.wirelessdebugging.STATUS")

        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(receiver, filter)
        }

        handler.post(refresh)
        updateDashboard()
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(40), dp(24), dp(24))
            setBackgroundColor(Color.WHITE)
        }

        val title = TextView(this).apply {
            text = "Wireless Debugging"
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(21, 101, 192))
            setPadding(0, dp(15), 0, dp(25))

            setOnClickListener {
                taps++
                if (taps >= 7) {
                    dashboard.visibility =
                        if (dashboard.visibility == android.view.View.VISIBLE)
                            android.view.View.GONE
                        else
                            android.view.View.VISIBLE
                    taps = 0
                    updateDashboard()
                }
            }
        }

        val description = TextView(this).apply {
            text = "Wireless network monitoring"
            textSize = 16f
            setTextColor(Color.DKGRAY)
        }

        status = TextView(this).apply {
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(0, dp(25), 0, dp(25))
        }

        val start = Button(this).apply {
            text = "START MONITORING"
            setOnClickListener {
                startMonitoring()
            }
        }

        val stop = Button(this).apply {
            text = "STOP MONITORING"
            setOnClickListener {
                stopMonitoring()
            }
        }

        dashboard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = android.view.View.GONE
            gravity = Gravity.CENTER
            setPadding(0, dp(25), 0, 0)
        }

        dashboard.addView(TextView(this).apply {
            text = "MONITORING DASHBOARD"
            textSize = 21f
            setTextColor(Color.rgb(21, 101, 192))
        })

        lastCheck = TextView(this).apply {
            textSize = 16f
            setTextColor(Color.DKGRAY)
            setPadding(0, dp(20), 0, 0)
        }

        dashboard.addView(lastCheck)

        root.addView(title)
        root.addView(description)
        root.addView(status)
        root.addView(start)
        root.addView(stop)
        root.addView(dashboard)

        setContentView(root)
    }

    private fun startMonitoring() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100
            )
            return
        }

        prefs.edit().putBoolean("monitoring", true).apply()

        val intent = Intent(this, MonitoringService::class.java)

        if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }

        updateDashboard()
    }


    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == 100 &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            startMonitoring()
        } else if (requestCode == 100) {
            Toast.makeText(
                this,
                "Notification permission is needed to start monitoring.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun stopMonitoring() {
        stopService(Intent(this, MonitoringService::class.java))
        prefs.edit().putBoolean("monitoring", false).apply()
        updateDashboard()
    }

    private fun updateDashboard() {
        if (!::status.isInitialized) return

        val active = prefs.getBoolean("monitoring", false)
        val wifi = prefs.getBoolean("wifi_connected", false)
        val timestamp = prefs.getLong("last_check", 0L)

        status.text = if (active) {
            "MONITORING: ACTIVE\nWi-Fi: " +
                if (timestamp == 0L) "Checking..." else
                    if (wifi) "CONNECTED" else "NOT CONNECTED"
        } else {
            "MONITORING: STOPPED"
        }

        lastCheck.text = if (timestamp > 0L) {
            "Wi-Fi: ${if (wifi) "CONNECTED" else "NOT CONNECTED"}\n" +
                "Last checked: " +
                SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                    .format(Date(timestamp))
        } else {
            "Waiting for first Wi-Fi check."
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(refresh)
        unregisterReceiver(receiver)
        super.onDestroy()
    }
}
