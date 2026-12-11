package com.fatimadev.wirelessdebugging

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Path
import android.accessibilityservice.GestureDescription
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class WirelessDebuggingAccessibilityService : AccessibilityService() {

    private val prefs by lazy {
        getSharedPreferences("monitoring", MODE_PRIVATE)
    }

    private val handler = Handler(Looper.getMainLooper())

    private val checkTimeout = Runnable {
        if (prefs.getBoolean("check_requested", false)) {
            finishCheck("WIRELESS DEBUGGING ITEM NOT FOUND")
        }
    }

    private val openShadeReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(
            context: android.content.Context?,
            intent: Intent?
        ) {
            if (!prefs.getBoolean("check_requested", false)) return

            performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)

            handler.postDelayed({
                performDownwardSwipe()
            }, 500)

            handler.postDelayed({
                performDownwardSwipe()
            }, 1100)

            handler.removeCallbacks(checkTimeout)
            handler.postDelayed(checkTimeout, 10000)
        }
    }

    private fun performDownwardSwipe() {
        if (!prefs.getBoolean("check_requested", false)) return

        val metrics = resources.displayMetrics
        val x = metrics.widthPixels / 2f

        val path = Path().apply {
            moveTo(x, metrics.heightPixels * 0.20f)
            lineTo(x, metrics.heightPixels * 0.85f)
        }

        val gesture = GestureDescription.Builder()
            .addStroke(
                GestureDescription.StrokeDescription(path, 0, 300)
            )
            .build()

        dispatchGesture(gesture, null, null)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()

        val filter = android.content.IntentFilter(
            "com.fatimadev.wirelessdebugging.OPEN_NOTIFICATION_SHADE"
        )

        if (android.os.Build.VERSION.SDK_INT >= 33) {
            registerReceiver(openShadeReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(openShadeReceiver, filter)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!prefs.getBoolean("check_requested", false)) return

        try {
            val root = rootInActiveWindow ?: return
            val target = findWirelessDebuggingNode(root) ?: return

            var clickable: AccessibilityNodeInfo? = target
            var depth = 0

            while (clickable != null && depth <= 2) {
                if (clickable.isClickable) {
                    val clicked = clickable.performAction(
                        AccessibilityNodeInfo.ACTION_CLICK
                    )

                    if (clicked) {
                        finishCheck("WIRELESS DEBUGGING ITEM TAPPED")
                    } else {
                        finishCheck("FOUND - TAP FAILED")
                    }
                    return
                }

                clickable = clickable.parent
                depth++
            }

            finishCheck("FOUND - NOT CLICKABLE")

        } catch (e: Exception) {
            Log.e("WirelessDebugging", "Panel inspection failed", e)
            finishCheck("UNABLE TO CHECK")
        }
    }

    private fun findWirelessDebuggingNode(
        node: AccessibilityNodeInfo
    ): AccessibilityNodeInfo? {
        val text = node.text?.toString()?.trim().orEmpty()
        val description = node.contentDescription?.toString()?.trim().orEmpty()

        if (
            text.equals("Wireless debugging", ignoreCase = true) ||
            description.equals("Wireless debugging", ignoreCase = true)
        ) {
            return node
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val match = findWirelessDebuggingNode(child)
            if (match != null) return match
        }

        return null
    }

    private fun finishCheck(status: String) {
        handler.removeCallbacks(checkTimeout)
        if (!prefs.getBoolean("check_requested", false)) return

        prefs.edit()
            .putString("wireless_debugging_status", status)
            .putLong(
                "wireless_debugging_last_check",
                System.currentTimeMillis()
            )
            .putBoolean("check_requested", false)
            .putBoolean("search_submitted", false)
            .putBoolean("auto_check_enabled", false)
            .apply()

        sendBroadcast(
            Intent("com.fatimadev.wirelessdebugging.STATUS")
                .setPackage(packageName)
        )
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        try {
            unregisterReceiver(openShadeReceiver)
        } catch (_: Exception) {
        }

        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
