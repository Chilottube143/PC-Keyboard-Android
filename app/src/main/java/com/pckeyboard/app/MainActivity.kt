package com.pckeyboard.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Color
import android.view.Gravity

class MainActivity : Activity() {
    private var appOpenAdsAllowedForSession = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Initialize ads only when the user opens the app, never when the IME keyboard starts.
        (application as? PcKeyboardApplication)?.initializeAds()

        // Google recommends not showing an App Open ad on the user's very first launch.
        val preferences = getSharedPreferences("pc_keyboard_ad_prefs", Context.MODE_PRIVATE)
        appOpenAdsAllowedForSession = preferences.getBoolean("has_launched_before", false)
        preferences.edit().putBoolean("has_launched_before", true).apply()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 36, 28, 36)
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
            setPadding(0, 18, 0, 28)
        }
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
        root.addView(title)
        root.addView(info)
        root.addView(enable, LinearLayout.LayoutParams(-1, -2))
        root.addView(select, LinearLayout.LayoutParams(-1, -2))
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        if (appOpenAdsAllowedForSession) {
            (application as? PcKeyboardApplication)?.showAppOpenAdIfAvailable(this)
        }
    }
}
