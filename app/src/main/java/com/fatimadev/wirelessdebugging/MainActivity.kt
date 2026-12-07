package com.fatimadev.wirelessdebugging

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    private var titleTaps = 0
    private lateinit var dashboard: LinearLayout
    private lateinit var statusText: TextView

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
            setBackgroundColor(Color.WHITE)
        }

        val title = TextView(this).apply {
            text = "Wireless Debugging"
            textSize = 28f
            setTextColor(Color.rgb(21, 101, 192))
            gravity = Gravity.CENTER
            setPadding(0, dp(20), 0, dp(20))
            setOnClickListener {
                titleTaps++
                if (titleTaps >= 7) {
                    dashboard.visibility = View.VISIBLE
                    titleTaps = 0
                }
            }
        }

        val subtitle = TextView(this).apply {
            text = "Wireless network monitoring"
            textSize = 16f
            setTextColor(Color.DKGRAY)
            gravity = Gravity.CENTER
        }

        statusText = TextView(this).apply {
            text = "Monitoring is currently stopped."
            textSize = 16f
            setTextColor(Color.DKGRAY)
            gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, dp(24))
        }

        dashboard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(0, dp(24), 0, 0)
        }

        dashboard.addView(TextView(this).apply {
            text = "Monitoring dashboard"
            textSize = 22f
            setTextColor(Color.rgb(21, 101, 192))
            gravity = Gravity.CENTER
        })

        dashboard.addView(TextView(this).apply {
            text = "Network monitoring controls will be added next."
            textSize = 15f
            setTextColor(Color.DKGRAY)
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, 0)
        })

        root.addView(title)
        root.addView(subtitle)
        root.addView(statusText)
        root.addView(dashboard)

        setContentView(root)
    }
}
