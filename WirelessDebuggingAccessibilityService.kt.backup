package com.fatimadev.wirelessdebugging

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class WirelessDebuggingAccessibilityService : AccessibilityService() {

    private val prefs by lazy {
        getSharedPreferences("monitoring", MODE_PRIVATE)
    }

    private val handler = Handler(Looper.getMainLooper())
    private var lastActionTime = 0L

    private val watchdog = object : Runnable {
        override fun run() {
            if (prefs.getBoolean("check_requested", false)) {
                val started = prefs.getLong("check_started_at", 0L)

                if (started > 0L &&
                    System.currentTimeMillis() - started > 30000L
                ) {
                    finishCheck("UNABLE TO CHECK")
                    return
                }
            }

            handler.postDelayed(this, 1000)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        handler.removeCallbacks(watchdog)
        handler.post(watchdog)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!prefs.getBoolean("check_requested", false)) return

        // Only inspect the Android Settings app.
        if (event.packageName?.toString() != "com.android.settings") return

        val now = SystemClock.elapsedRealtime()
        if (now - lastActionTime < 400) return

        try {
            val root = rootInActiveWindow ?: return

            // A visible "no results" message means the setting wasn't found.
            if (containsNoResultsMessage(root)) {
                finishCheck("NOT AVAILABLE")
                return
            }

            // Look for the actual setting label, excluding editable search fields.
            val matchingLabel = findWirelessDebuggingLabel(root)

            if (matchingLabel != null) {
                val status = findRelatedSwitch(matchingLabel)

                if (status != null) {
                    finishCheck(status)
                    return
                }

                // This may be a search result. Open its row, but never toggle it.
                if (clickMatchingRow(matchingLabel)) {
                    lastActionTime = now
                }
                return
            }

            // Search field: enter the query. Settings may update results automatically.
            val searchField = findSearchField(root)

            if (searchField != null) {
                val arguments = android.os.Bundle().apply {
                    putCharSequence(
                        AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                        "Wireless debugging"
                    )
                }

                if (searchField.performAction(
                        AccessibilityNodeInfo.ACTION_SET_TEXT,
                        arguments
                    )
                ) {
                    prefs.edit()
                        .putBoolean("search_submitted", true)
                        .apply()

                    lastActionTime = now
                }
                return
            }

            // If the search page isn't open, open its Search control.
            val searchButton = findSearchButton(root)

            if (searchButton != null &&
                searchButton.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            ) {
                lastActionTime = now
            }

        } catch (e: Exception) {
            Log.e("WirelessDebugging", "Settings inspection failed", e)
            finishCheck("UNABLE TO CHECK")
        }
    }

    private fun findWirelessDebuggingLabel(
        node: AccessibilityNodeInfo
    ): AccessibilityNodeInfo? {
        val text = node.text?.toString().orEmpty()
        val description = node.contentDescription?.toString().orEmpty()

        if (!node.isEditable &&
            (
                text.contains("wireless debugging", ignoreCase = true) ||
                description.contains("wireless debugging", ignoreCase = true)
            )
        ) {
            return node
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findWirelessDebuggingLabel(child)
            if (found != null) return found
        }

        return null
    }

    private fun findRelatedSwitch(
        label: AccessibilityNodeInfo
    ): String? {
        var parent = label.parent

        // Only inspect nearby row containers, not the entire screen.
        repeat(3) {
            val row = parent ?: return null
            val controls = mutableListOf<AccessibilityNodeInfo>()

            collectSwitchControls(row, controls)

            if (controls.size == 1 && row.isClickable) {
                return if (controls[0].isChecked) "ON" else "OFF"
            }

            parent = row.parent
        }

        return null
    }

    private fun collectSwitchControls(
        node: AccessibilityNodeInfo,
        result: MutableList<AccessibilityNodeInfo>
    ) {
        val className = node.className?.toString().orEmpty()

        if (node.isCheckable &&
            (
                className.contains("switch", ignoreCase = true) ||
                className.contains("checkbox", ignoreCase = true) ||
                className.contains("toggle", ignoreCase = true)
            )
        ) {
            result.add(node)
            return
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectSwitchControls(child, result)
        }
    }

    private fun clickMatchingRow(
        label: AccessibilityNodeInfo
    ): Boolean {
        var node = label.parent

        repeat(4) {
            val current = node ?: return false

            if (current.isClickable && !current.isCheckable) {
                return current.performAction(
                    AccessibilityNodeInfo.ACTION_CLICK
                )
            }

            node = current.parent
        }

        return false
    }

    private fun findSearchField(
        node: AccessibilityNodeInfo
    ): AccessibilityNodeInfo? {
        val className = node.className?.toString().orEmpty()

        if (node.isEditable &&
            className.contains("EditText", ignoreCase = true)
        ) {
            return node
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findSearchField(child)
            if (found != null) return found
        }

        return null
    }

    private fun findSearchButton(
        node: AccessibilityNodeInfo
    ): AccessibilityNodeInfo? {
        val text = node.text?.toString().orEmpty()
        val description = node.contentDescription?.toString().orEmpty()
        val label = "$text $description"

        if (node.isClickable &&
            label.contains("search", ignoreCase = true) &&
            !label.contains("wireless debugging", ignoreCase = true)
        ) {
            return node
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findSearchButton(child)
            if (found != null) return found
        }

        return null
    }

    private fun containsNoResultsMessage(
        node: AccessibilityNodeInfo
    ): Boolean {
        val text = node.text?.toString().orEmpty()
        val description = node.contentDescription?.toString().orEmpty()
        val combined = "$text $description"

        if (
            combined.contains("no results", ignoreCase = true) ||
            combined.contains("nothing found", ignoreCase = true) ||
            combined.contains("no items", ignoreCase = true)
        ) {
            return true
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (containsNoResultsMessage(child)) return true
        }

        return false
    }

    private fun finishCheck(status: String) {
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

        handler.removeCallbacks(watchdog)

        val update = Intent("com.fatimadev.wirelessdebugging.STATUS")
        update.setPackage(packageName)
        sendBroadcast(update)

        val dashboard = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }

        startActivity(dashboard)
    }

    override fun onInterrupt() {
        // No setting is changed when the service is interrupted.
    }

    override fun onDestroy() {
        handler.removeCallbacks(watchdog)
        super.onDestroy()
    }
}
