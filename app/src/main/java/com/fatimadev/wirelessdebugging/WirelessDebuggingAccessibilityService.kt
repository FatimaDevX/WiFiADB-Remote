package com.fatimadev.wirelessdebugging

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class WirelessDebuggingAccessibilityService : AccessibilityService() {

    private val prefs by lazy {
        getSharedPreferences("monitoring", MODE_PRIVATE)
    }

    private var lastActionTime = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!prefs.getBoolean("auto_check_enabled", false)) return
        if (!prefs.getBoolean("check_requested", false)) return

        // Only inspect Android Settings. Never inspect other apps.
        if (event.packageName?.toString() != "com.android.settings") return

        // Avoid repeatedly clicking or submitting while Settings updates.
        val now = SystemClock.elapsedRealtime()
        if (now - lastActionTime < 700) return

        try {
            val root = rootInActiveWindow ?: return

            val matchingLabel = findWirelessDebuggingLabel(root)

            if (matchingLabel != null) {
                val status = findRelatedSwitch(matchingLabel)

                if (status != null) {
                    finishCheck(status)
                    return
                }

                // We found the setting's label. Open its result row if needed.
                if (!matchingLabel.isCheckable) {
                    clickMatchingRow(matchingLabel)
                    lastActionTime = now
                }
                return
            }

            // No setting label visible yet: try Settings search.
            val searchField = findSearchField(root)

            if (searchField != null) {
                val query = android.os.Bundle().apply {
                    putCharSequence(
                        AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                        "Wireless debugging"
                    )
                }

                if (searchField.performAction(
                        AccessibilityNodeInfo.ACTION_SET_TEXT,
                        query
                    )
                ) {
                    prefs.edit().putBoolean("search_submitted", true).apply()
                    lastActionTime = now
                }
                return
            }

            // If the search box is not open, look for an obvious Search control.
            val searchButton = findSearchButton(root)
            if (searchButton != null &&
                searchButton.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            ) {
                lastActionTime = now
                return
            }

            // Don't report OFF just because the setting hasn't appeared.
            val started = prefs.getLong("check_started_at", 0L)
            if (started > 0L && System.currentTimeMillis() - started > 20000L) {
                val noResults = containsNoResultsMessage(root)
                finishCheck(if (noResults) "NOT AVAILABLE" else "NOT FOUND")
            }

        } catch (e: Exception) {
            Log.e("WirelessDebugging", "Settings inspection failed", e)
            prefs.edit()
                .putString("wireless_debugging_status", "UNABLE TO CHECK")
                .putBoolean("check_requested", false)
                .apply()
            sendStatusUpdate()
        }
    }

    private fun findWirelessDebuggingLabel(
        node: AccessibilityNodeInfo
    ): AccessibilityNodeInfo? {
        val text = node.text?.toString().orEmpty()
        val description = node.contentDescription?.toString().orEmpty()

        if (text.contains("wireless debugging", ignoreCase = true) ||
            description.contains("wireless debugging", ignoreCase = true)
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
        // Search only the label's nearby row/container, not the whole screen.
        var parent = label.parent
        repeat(4) {
            if (parent == null) return null

            val controls = mutableListOf<AccessibilityNodeInfo>()
            collectCheckableControls(parent, controls)

            if (controls.size == 1) {
                return if (controls[0].isChecked) "ON" else "OFF"
            }

            parent = parent.parent
        }
        return null
    }

    private fun collectCheckableControls(
        node: AccessibilityNodeInfo,
        result: MutableList<AccessibilityNodeInfo>
    ) {
        if (node.isCheckable) {
            result.add(node)
            return
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectCheckableControls(child, result)
        }
    }

    private fun clickMatchingRow(label: AccessibilityNodeInfo) {
        var node: AccessibilityNodeInfo? = label
        repeat(5) {
            if (node == null) return
            if (node!!.isClickable && !node!!.isCheckable) {
                node!!.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                return
            }
            node = node!!.parent
        }
    }

    private fun findSearchField(
        node: AccessibilityNodeInfo
    ): AccessibilityNodeInfo? {
        val className = node.className?.toString().orEmpty()
        val hint = node.hintText?.toString().orEmpty()
        val description = node.contentDescription?.toString().orEmpty()
        val text = node.text?.toString().orEmpty()

        val looksLikeSearch =
            className.contains("EditText", ignoreCase = true) &&
            (
                hint.contains("search", ignoreCase = true) ||
                description.contains("search", ignoreCase = true) ||
                text.contains("search", ignoreCase = true) ||
                node.isEditable
            )

        if (looksLikeSearch && node.isEditable) return node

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
        ) return true

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (containsNoResultsMessage(child)) return true
        }
        return false
    }

    private fun finishCheck(status: String) {
        prefs.edit()
            .putString("wireless_debugging_status", status)
            .putLong("wireless_debugging_last_check", System.currentTimeMillis())
            .putBoolean("check_requested", false)
            .putBoolean("search_submitted", false)
            .apply()

        sendStatusUpdate()

        // Return to the dashboard after completing the scan.
        val dashboard = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }

        startActivity(dashboard)
    }

    private fun sendStatusUpdate() {
        val update = Intent("com.fatimadev.wirelessdebugging.STATUS")
        update.setPackage(packageName)
        sendBroadcast(update)
    }

    override fun onInterrupt() {}
}
