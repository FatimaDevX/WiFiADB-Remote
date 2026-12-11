package com.fatimadev.wirelessdebugging

import android.Manifest
import android.app.Activity
import android.content.*
import android.content.pm.PackageManager
import android.os.*
import android.provider.Settings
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

    private lateinit var wifiStatus: TextView
    private lateinit var debugStatus: TextView
    private lateinit var accessibilityStatus: TextView
    private lateinit var lastCheck: TextView
    private lateinit var checkButton: Button

    private val handler = Handler(Looper.getMainLooper())

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateDashboard()
        }
    }

    private val refresh = object : Runnable {
        override fun run() {
            updateDashboard()
            handler.postDelayed(this, 5000)
        }
    }

    private fun dp(value: Int) =
        (value * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        buildInterface()

        val filter = IntentFilter(
            "com.fatimadev.wirelessdebugging.STATUS"
        )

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
            setPadding(dp(22), dp(35), dp(22), dp(25))
            setBackgroundColor(Color.WHITE)
        }

        val title = TextView(this).apply {
            text = "WIRELESS DEBUGGING"
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(21, 101, 192))
            setPadding(0, dp(10), 0, dp(25))
        }

        val description = TextView(this).apply {
            text = "Wi-Fi and Wireless Debugging Monitor"
            textSize = 15f
            setTextColor(Color.DKGRAY)
            gravity = Gravity.CENTER
        }

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(20))
            setBackgroundColor(Color.rgb(240, 245, 252))
        }

        wifiStatus = createStatusText()
        debugStatus = createStatusText()
        accessibilityStatus = createStatusText()

        panel.addView(label("WI-FI CONNECTION"))
        panel.addView(wifiStatus)

        panel.addView(label("WIRELESS DEBUGGING"))
        panel.addView(debugStatus)

        panel.addView(label("ACCESSIBILITY PERMISSION"))
        panel.addView(accessibilityStatus)

        lastCheck = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.DKGRAY)
            setPadding(0, dp(18), 0, 0)
        }

        panel.addView(lastCheck)

        val enableButton = Button(this).apply {
            text = "ENABLE ACCESSIBILITY"
            setOnClickListener {
                startActivity(
                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                )
            }
        }

        checkButton = Button(this).apply {
            text = "RUN NOW (ENSURE ON)"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(21, 101, 192))

            setOnClickListener {
                startWirelessDebuggingCheck()
            }
        }

        val startWifi = Button(this).apply {
            text = "START WI-FI MONITORING"
            setOnClickListener {
                startMonitoring()
            }
        }

        val stopWifi = Button(this).apply {
            text = "STOP WI-FI MONITORING"
            setOnClickListener {
                stopMonitoring()
            }
        }

        root.addView(title)
        root.addView(description)

        root.addView(
            panel,
            LinearLayout.LayoutParams(
                -1, -2
            ).apply {
                topMargin = dp(25)
            }
        )

        root.addView(
            enableButton,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(18)
            }
        )

        root.addView(
            checkButton,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(8)
            }
        )

        root.addView(startWifi)
        root.addView(stopWifi)

        setContentView(root)
    }

    private fun createStatusText() =
        TextView(this).apply {
            textSize = 19f
            setTextColor(Color.DKGRAY)
            setPadding(0, dp(8), 0, dp(18))
        }

    private fun label(value: String) =
        TextView(this).apply {
            text = value
            textSize = 12f
            setTextColor(Color.GRAY)
        }

    private fun isAccessibilityEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val component = ComponentName(
            this,
            WirelessDebuggingAccessibilityService::class.java
        ).flattenToString()

        return enabled.split(":").any {
            it.equals(component, ignoreCase = true)
        }
    }

    private fun startWirelessDebuggingCheck() {

        if (!isAccessibilityEnabled()) {
            Toast.makeText(
                this,
                "Enable Accessibility permission first.",
                Toast.LENGTH_LONG
            ).show()

            startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            )
            return
        }

        if (prefs.getBoolean("check_requested", false)) {
            Toast.makeText(
                this,
                "A check is already running.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        prefs.edit()
            .putBoolean("auto_check_enabled", true)
            .putBoolean("check_requested", true)
            .putBoolean("search_submitted", false)
            .putString("wireless_debugging_status", "CHECKING")
            .putLong("check_started_at", System.currentTimeMillis())
            .apply()

        checkButton.isEnabled = false
        updateDashboard()

        try {
            sendBroadcast(
                Intent("com.fatimadev.wirelessdebugging.OPEN_NOTIFICATION_SHADE")
                    .setPackage(packageName)
            )
        } catch (e: Exception) {
            prefs.edit()
                .putBoolean("check_requested", false)
                .putString(
                    "wireless_debugging_status",
                    "UNABLE TO OPEN SETTINGS"
                )
                .apply()

            checkButton.isEnabled = true
            updateDashboard()
        }
    }

    private fun startMonitoring() {

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                100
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

    private fun stopMonitoring() {
        stopService(Intent(this, MonitoringService::class.java))

        prefs.edit()
            .putBoolean("monitoring", false)
            .apply()

        updateDashboard()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        )

        if (requestCode == 100 &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            startMonitoring()
        }
    }


    // Read the actual Android Wireless Debugging state.
    private fun readWirelessDebuggingState(): String {
        return try {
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
        } catch (e: Exception) {
            "UNKNOWN"
        }
    }

    private fun refreshWirelessDebuggingState(): String {
        val current = readWirelessDebuggingState()

        val previous = prefs.getString(
            "last_confirmed_debug_state", ""
        ) ?: ""

        if (current != "UNKNOWN" && current != previous) {
            prefs.edit()
                .putString("last_confirmed_debug_state", current)
                .putLong(
                    "debug_state_changed_at",
                    System.currentTimeMillis()
                )
                .apply()
        }

        prefs.edit()
            .putLong(
                "debug_state_last_verified",
                System.currentTimeMillis()
            )
            .apply()

        return current
    }

    private fun updateDashboard() {

        val wifi = prefs.getBoolean("wifi_connected", false)
        val monitoring = prefs.getBoolean("monitoring", false)

        val debug = refreshWirelessDebuggingState()

        wifiStatus.text =
            if (monitoring) {
                if (wifi) "CONNECTED" else "NOT CONNECTED"
            } else {
                "MONITORING STOPPED"
            }

        wifiStatus.setTextColor(
            if (wifi && monitoring) Color.rgb(0, 140, 0)
            else Color.DKGRAY
        )

        debugStatus.text = debug

        debugStatus.setTextColor(
            when (debug) {
                "ON" -> Color.rgb(0, 150, 0)
                "OFF" -> Color.RED
                "CHECKING" -> Color.rgb(21, 101, 192)
                "UNKNOWN" -> Color.rgb(230, 130, 0)
                "NOT AVAILABLE" -> Color.rgb(230, 130, 0)
                else -> Color.DKGRAY
            }
        )

        val enabled = isAccessibilityEnabled()

        accessibilityStatus.text =
            if (enabled) "ENABLED" else "NOT ENABLED"

        accessibilityStatus.setTextColor(
            if (enabled) Color.rgb(0, 140, 0)
            else Color.RED
        )

        val timestamp = prefs.getLong(
            "wireless_debugging_last_check",
            0L
        )

        val stateChanged = prefs.getLong(
            "debug_state_changed_at", 0L
        )

        lastCheck.text = buildString {
            append("Last check: ")
            append(
                if (timestamp > 0L)
                    SimpleDateFormat(
                        "dd/MM/yyyy HH:mm:ss",
                        Locale.getDefault()
                    ).format(Date(timestamp))
                else "Not recorded"
            )

            append("\nLast confirmed state change: ")
            append(
                if (stateChanged > 0L)
                    SimpleDateFormat(
                        "dd/MM/yyyy HH:mm:ss",
                        Locale.getDefault()
                    ).format(Date(stateChanged))
                else "Not recorded"
            )
        }

        val checking = prefs.getBoolean("check_requested", false)

        checkButton.isEnabled = !checking
        checkButton.text =
            if (checking) "CHECK IN PROGRESS..." else "RUN NOW (ENSURE ON)"
    }

    override fun onResume() {
        super.onResume()
        updateDashboard()
    }

    override fun onDestroy() {
        handler.removeCallbacks(refresh)
        unregisterReceiver(receiver)
        super.onDestroy()
    }
}
