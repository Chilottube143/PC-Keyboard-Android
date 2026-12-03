package com.pckeyboard.app

import android.inputmethodservice.InputMethodService
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView

class PcKeyboardService : InputMethodService() {
    private var shifted = false
    private var symbols = false
    private var hindi = false
    private var ctrl = false
    private var alt = false
    private var fn = false
    private lateinit var panel: LinearLayout
    private val bg = Color.rgb(12, 15, 24)
    private val key = Color.rgb(34, 40, 55)
    private val accent = Color.rgb(111, 75, 210)

    override fun onCreateInputView(): View {
        panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(4, 7, 4, 7)
            setBackgroundColor(bg)
        }
        buildKeyboard()
        return panel
    }

    private fun buildKeyboard() {
        panel.removeAllViews()
        val functionScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val functionRow = LinearLayout(this)
        listOf("Esc", "F1", "F2", "F3", "F4", "F5", "F6", "F7", "F8", "F9", "F10", "F11", "F12", "PrtSc", "ScrLk", "Pause").forEach { label ->
            addKey(functionRow, label, 1f, small = true) { special(label) }
        }
        functionScroll.addView(functionRow)
        panel.addView(functionScroll)
        if (symbols) {
            row("1234567890".map { it.toString() })
            row(listOf("@", "#", "$", "%", "&", "*", "-", "+", "(", ")"))
            row(listOf("/", ":", ";", "!", "?", "'", "\"", "=", "_"))
        } else {
            row(listOf("1","2","3","4","5","6","7","8","9","0"))
            row(listOf("q","w","e","r","t","y","u","i","o","p"))
            row(listOf("a","s","d","f","g","h","j","k","l"))
            row(listOf("Shift","z","x","c","v","b","n","m","Delete"))
        }
        val modifiers = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Tab", "Ctrl", "Alt", "Fn", "←", "↓", "↑", "→", "Home", "End").forEach { label ->
            addKey(modifiers, label, 1f, small = true) {
                when (label) {
                    "Ctrl" -> { ctrl = !ctrl; buildKeyboard() }
                    "Alt" -> { alt = !alt; buildKeyboard() }
                    "Fn" -> { fn = !fn; buildKeyboard() }
                    else -> special(label)
                }
            }
        }
        panel.addView(modifiers)
        val bottom = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        addKey(bottom, "?123", 1.2f) { symbols = !symbols; buildKeyboard() }
        addKey(bottom, "हिं", 0.9f) { hindi = !hindi; buildKeyboard() }
        addKey(bottom, ",", 0.7f) { commit(",") }
        addKey(bottom, "Space", 4f) { commit(" ") }
        addKey(bottom, ".", 0.7f) { commit(".") }
        addKey(bottom, "Enter", 1.4f) { special("Enter") }
        panel.addView(bottom)
        val clipboard = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Copy", "Paste", "Cut", "Select All", "PgUp", "PgDn", "Ins").forEach { label ->
            addKey(clipboard, label, 1f, small = true) { special(label) }
        }
        panel.addView(clipboard)
    }

    private fun row(labels: List<String>) {
        val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        labels.forEach { label ->
            addKey(line, if (shifted && label.length == 1) label.uppercase() else label, 1f) {
                if (label == "Shift") { shifted = !shifted; buildKeyboard() }
                else if (label == "Delete") special("Delete")
                else if (hindi) commit(hindiMap[label] ?: label)
                else commit(if (shifted) label.uppercase() else label)
            }
        }
        panel.addView(line)
    }

    private fun addKey(parent: LinearLayout, label: String, weight: Float, small: Boolean = false, action: () -> Unit) {
        val b = Button(this).apply {
            text = label
            textSize = if (small) 9f else 14f
            isAllCaps = false
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(if (label in listOf("Shift", "Enter", "?123", "हिं")) accent else key))
            minHeight = if (small) 38 else 43
            minimumHeight = minHeight
            setPadding(1, 0, 1, 0)
            setOnClickListener { action() }
        }
        val lp = LinearLayout.LayoutParams(0, -2, weight).apply { setMargins(2, 2, 2, 2) }
        parent.addView(b, lp)
    }

    private fun commit(value: String) {
        currentInputConnection?.commitText(value, 1)
        if (shifted) { shifted = false; buildKeyboard() }
    }

    private fun special(label: String) {
        val code = when (label) {
            "Esc" -> KeyEvent.KEYCODE_ESCAPE
            "Tab" -> KeyEvent.KEYCODE_TAB
            "Enter" -> KeyEvent.KEYCODE_ENTER
            "Delete" -> KeyEvent.KEYCODE_DEL
            "←" -> KeyEvent.KEYCODE_DPAD_LEFT
            "→" -> KeyEvent.KEYCODE_DPAD_RIGHT
            "↑" -> KeyEvent.KEYCODE_DPAD_UP
            "↓" -> KeyEvent.KEYCODE_DPAD_DOWN
            "Home" -> KeyEvent.KEYCODE_MOVE_HOME
            "End" -> KeyEvent.KEYCODE_MOVE_END
            "Ins" -> KeyEvent.KEYCODE_INSERT
            "PgUp" -> KeyEvent.KEYCODE_PAGE_UP
            "PgDn" -> KeyEvent.KEYCODE_PAGE_DOWN
            "F1" -> KeyEvent.KEYCODE_F1; "F2" -> KeyEvent.KEYCODE_F2; "F3" -> KeyEvent.KEYCODE_F3
            "F4" -> KeyEvent.KEYCODE_F4; "F5" -> KeyEvent.KEYCODE_F5; "F6" -> KeyEvent.KEYCODE_F6
            "F7" -> KeyEvent.KEYCODE_F7; "F8" -> KeyEvent.KEYCODE_F8; "F9" -> KeyEvent.KEYCODE_F9
            "F10" -> KeyEvent.KEYCODE_F10; "F11" -> KeyEvent.KEYCODE_F11; "F12" -> KeyEvent.KEYCODE_F12
            "Copy" -> KeyEvent.KEYCODE_C; "Paste" -> KeyEvent.KEYCODE_V; "Cut" -> KeyEvent.KEYCODE_X; "Select All" -> KeyEvent.KEYCODE_A
            else -> null
        }
        if (code != null) {
            val meta = (if (ctrl || label in listOf("Copy", "Paste", "Cut", "Select All")) KeyEvent.META_CTRL_ON else 0) or
                (if (alt) KeyEvent.META_ALT_ON else 0) or (if (shifted) KeyEvent.META_SHIFT_ON else 0)
            currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code).apply { metaState = meta })
            currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code).apply { metaState = meta })
        }
    }

    private val hindiMap = mapOf("a" to "अ", "b" to "ब", "c" to "च", "d" to "द", "e" to "ए", "f" to "फ", "g" to "ग", "h" to "ह", "i" to "इ", "j" to "ज", "k" to "क", "l" to "ल", "m" to "म", "n" to "न", "o" to "ओ", "p" to "प", "q" to "क", "r" to "र", "s" to "स", "t" to "त", "u" to "उ", "v" to "व", "w" to "व", "x" to "क्ष", "y" to "य", "z" to "ज़")
}
