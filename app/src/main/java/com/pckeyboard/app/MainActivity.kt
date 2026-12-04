package com.pckeyboard.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private var appOpenAdsAllowedForSession = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Initialize ads only when the user opens the app, never when the IME keyboard starts.
        (application as? PcKeyboardApplication)?.initializeAds()

        // Google recommends not showing an App Open ad on the user's very first launch.
        val adPreferences = getSharedPreferences("pc_keyboard_ad_prefs", Context.MODE_PRIVATE)
        appOpenAdsAllowedForSession = adPreferences.getBoolean("has_launched_before", false)
        adPreferences.edit().putBoolean("has_launched_before", true).apply()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 28, 28, 28)
            setBackgroundColor(Color.rgb(9, 11, 18))
        }
        val title = TextView(this).apply {
            text = "PC Keyboard"
            textSize = 30f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        val info = TextView(this).apply {
            text = "Offline PC-style keyboard for Android\n\nEnable the keyboard, then select it as your current input method."
            textSize = 16f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 14, 0, 18)
        }
        val sizeTitle = TextView(this).apply {
            text = "Keyboard size"
            textSize = 18f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 10, 0, 8)
        }
        val sizeInfo = TextView(this).apply {
            text = "Small uses less screen space. Change takes effect the next time the keyboard opens."
            textSize = 13f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 12)
        }
        val sizeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val sizePrefs = getSharedPreferences("keyboard_layout_prefs", Context.MODE_PRIVATE)
        fun sizeButton(label: String, value: String): Button {
            return Button(this).apply {
                text = label
                isAllCaps = false
                setOnClickListener {
                    sizePrefs.edit().putString("keyboard_size", value).apply()
                    updateSizeButtons(sizeRow, sizePrefs.getString("keyboard_size", "small") ?: "small")
                }
            }
        }
        sizeRow.addView(sizeButton("Small", "small"), LinearLayout.LayoutParams(0, -2, 1f))
        sizeRow.addView(sizeButton("Medium", "medium"), LinearLayout.LayoutParams(0, -2, 1f))
        sizeRow.addView(sizeButton("Large", "large"), LinearLayout.LayoutParams(0, -2, 1f))
        updateSizeButtons(sizeRow, sizePrefs.getString("keyboard_size", "small") ?: "small")

        val enable = Button(this).apply {
            text = "Enable PC Keyboard"
            setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        }
        val select = Button(this).apply {
            text = "Select PC Keyboard"
            setOnClickListener {
                (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
            }
        }
        val mouseInfo = TextView(this).apply {
            text = "Mouse Touchpad controls the phone screen. Enable its Accessibility service to use pointer, click and scroll."
            textSize = 13f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 8)
        }
        val enableMouse = Button(this).apply {
            text = "Enable Mouse Touchpad"
            isAllCaps = false
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        root.addView(title)
        root.addView(info)
        root.addView(sizeTitle)
        root.addView(sizeRow, LinearLayout.LayoutParams(-1, -2))
        root.addView(sizeInfo)
        root.addView(enable, LinearLayout.LayoutParams(-1, -2))
        root.addView(select, LinearLayout.LayoutParams(-1, -2))
        root.addView(mouseInfo)
        root.addView(enableMouse, LinearLayout.LayoutParams(-1, -2))
        setContentView(root)
    }

    private fun updateSizeButtons(row: LinearLayout, selected: String) {
        for (index in 0 until row.childCount) {
            val button = row.getChildAt(index) as? Button ?: continue
            val value = when (index) {
                0 -> "small"
                1 -> "medium"
                else -> "large"
            }
            button.alpha = if (value == selected) 1f else 0.58f
            button.text = when (value) {
                "small" -> if (value == selected) "✓ Small" else "Small"
                "medium" -> if (value == selected) "✓ Medium" else "Medium"
                else -> if (value == selected) "✓ Large" else "Large"
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (appOpenAdsAllowedForSession) {
            (application as? PcKeyboardApplication)?.showAppOpenAdIfAvailable(this)
        }
    }
}
