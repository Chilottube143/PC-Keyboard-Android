package com.pckeyboard.app

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Offline PC-style IME.
 *
 * Modifier keys are latched: tap Ctrl/Alt/Shift, then tap a key to send a
 * real Android KeyEvent with the modifier meta-state. The modifier clears
 * after that key, just like a one-shot PC keyboard shortcut.
 */
class PcKeyboardService : InputMethodService() {
    private var shifted = false
    private var capsLocked = false
    private var symbols = false
    private var hindi = false
    private var ctrl = false
    private var ctrlLocked = false
    private var lastCtrlTapAt = 0L
    private var alt = false
    private var win = false
    private var fn = false

    private lateinit var panel: LinearLayout

    // User-selected keyboard height. Small is the default for phones.
    private val keyboardScale: Float
        get() = when (getSharedPreferences("keyboard_layout_prefs", MODE_PRIVATE)
            .getString("keyboard_size", "small")) {
            "medium" -> 1.0f
            "large" -> 1.18f
            else -> 0.82f
        }

    private val keyboardBackgroundColor = Color.rgb(12, 15, 24)
    private val normalKey = Color.rgb(35, 42, 58)
    private val accentKey = Color.rgb(91, 65, 177)
    private val activeKey = Color.rgb(38, 116, 105)
    private val textColor = Color.WHITE

    override fun onCreateInputView(): View {
        panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(scaledDp(3), scaledDp(3), scaledDp(3), scaledDp(3))
            setBackgroundColor(keyboardBackgroundColor)
            clipToPadding = false
            clipChildren = false
            // Android 15+ edge-to-edge IME windows can place the navigation
            // bar over the last keyboard row. Reserve its actual inset.
            setOnApplyWindowInsetsListener { view, insets ->
                val bottom = if (Build.VERSION.SDK_INT >= 30) {
                    insets.getInsets(WindowInsets.Type.navigationBars()).bottom
                } else {
                    @Suppress("DEPRECATION")
                    insets.systemWindowInsetBottom
                }
                view.setPadding(scaledDp(3), scaledDp(3), scaledDp(3), scaledDp(3) + bottom)
                insets
            }
        }
        buildKeyboard()
        return panel
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        // Never carry a latched modifier into a different text field.
        ctrl = ctrlLocked
        alt = false
        win = false
        shifted = false
        fn = false
    }

    private fun buildKeyboard() {
        if (!::panel.isInitialized) return
        panel.removeAllViews()

        val functionScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val functionRow = horizontalRow()
        listOf("Esc", "F1", "F2", "F3", "F4", "F5", "F6", "F7", "F8", "F9",
            "F10", "F11", "F12", "PrtSc", "ScrLk", "Pause").forEach { label ->
            addKey(functionRow, label, if (label.length > 4) 1.35f else 1f, compact = true) {
                performKey(label)
            }
        }
        functionScroll.addView(functionRow)
        panel.addView(functionScroll, rowParams(30))

        if (symbols) {
            addKeyRow(listOf("1","2","3","4","5","6","7","8","9","0"))
            addKeyRow(listOf("@", "#", "$", "%", "&", "*", "-", "+", "(", ")"))
            addKeyRow(listOf("/", ":", ";", "!", "?", "'", "\"", "=", "_"))
        } else {
            addKeyRow(listOf("1","2","3","4","5","6","7","8","9","0"))
            addKeyRow(listOf("q","w","e","r","t","y","u","i","o","p"))
            addKeyRow(listOf("a","s","d","f","g","h","j","k","l"))
            addKeyRow(listOf("Shift","z","x","c","v","b","n","m","Backspace"),
                weights = listOf(1.45f,1f,1f,1f,1f,1f,1f,1f,1.45f))
        }

        val modifiers = horizontalRow()
        listOf("Tab", "Ctrl", "Alt", "Win", "Fn", "←", "↓", "↑", "→").forEach { label ->
            addKey(modifiers, label, if (label.length > 2) 1.15f else 1f, compact = true) {
                when (label) {
                    "Ctrl" -> toggleCtrl()
                    "Alt" -> { alt = !alt; buildKeyboard() }
                    "Win" -> { win = !win; buildKeyboard() }
                    "Fn" -> { fn = !fn; buildKeyboard() }
                    else -> performKey(label)
                }
            }
        }
        panel.addView(modifiers, rowParams())

        val navigation = horizontalRow()
        listOf("Caps", "Home", "End", "Ins", "Del", "PgUp", "PgDn", "Menu").forEach { label ->
            addKey(navigation, label, 1f, compact = true) { performKey(label) }
        }
        panel.addView(navigation, rowParams())

        val bottom = horizontalRow()
        addKey(bottom, "?123", 1.25f, compact = true) { symbols = !symbols; buildKeyboard() }
        addKey(bottom, "हिं", 0.9f, compact = true) { hindi = !hindi; buildKeyboard() }
        addKey(bottom, ",", 0.65f) { typeText(",") }
        addKey(bottom, "Space", 3.6f) { typeText(" ") }
        addKey(bottom, ".", 0.65f) { typeText(".") }
        addKey(bottom, "Enter", 1.35f, compact = true) { performKey("Enter") }
        panel.addView(bottom, rowParams())

        val clipboard = horizontalRow()
        listOf("Copy", "Paste", "Cut", "Select All", "Mouse").forEach { label ->
            addKey(clipboard, label, 1f, compact = true) {
                if (label == "Mouse") {
                    sendBroadcast(Intent(PcMouseAccessibilityService.ACTION_TOGGLE).setPackage(packageName))
                } else performKey(label)
            }
        }
        panel.addView(clipboard, rowParams(30))
    }

    private fun addKeyRow(labels: List<String>, weights: List<Float> = List(labels.size) { 1f }) {
        val line = horizontalRow()
        labels.forEachIndexed { index, label ->
            val shown = if (label.length == 1 && (shifted xor capsLocked)) label.uppercase() else label
            addKey(line, shown, weights[index]) {
                if (label == "Shift") {
                    shifted = !shifted
                    buildKeyboard()
                } else {
                    performKey(label)
                }
            }
        }
        panel.addView(line, rowParams())
    }

    private fun horizontalRow() = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = android.view.Gravity.CENTER_VERTICAL
        clipChildren = false
        clipToPadding = false
    }

    private fun rowParams(heightDp: Int = 34) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, scaledDp(heightDp)
    ).apply {
        bottomMargin = scaledDp(1)
    }

    private fun addKey(
        parent: LinearLayout,
        label: String,
        weight: Float,
        compact: Boolean = false,
        action: () -> Unit
    ) {
        val isModifierActive = (label == "Ctrl" && ctrl) ||
            (label == "Ctrl" && ctrlLocked) || (label == "Alt" && alt) ||
            (label == "Fn" && fn) || (label == "Win" && win) || (label == "Shift" && shifted) || (label == "Caps" && capsLocked)
        val isAccent = label in listOf("Shift", "Enter", "?123", "हिं", "Space")
        val view = TextView(this).apply {
            text = label
            textSize = (if (compact) 9f else 13f) * keyboardScale
            setTextColor(textColor)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = android.view.Gravity.CENTER
            isSingleLine = true
            setPadding(scaledDp(1), 0, scaledDp(1), 0)
            background = GradientDrawable().apply {
                setColor(if (isModifierActive) activeKey else if (isAccent) accentKey else normalKey)
                cornerRadius = dp(7).toFloat()
                setStroke(dp(1), Color.rgb(54, 62, 82))
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
        parent.addView(view, LinearLayout.LayoutParams(0, scaledDp(if (compact) 27 else 30), weight).apply {
            setMargins(scaledDp(1), scaledDp(1), scaledDp(1), scaledDp(1))
        })
    }

    private fun performKey(label: String) {
        if (label == "Caps") {
            capsLocked = !capsLocked
            buildKeyboard()
            return
        }
        val connection = currentInputConnection ?: return
        val shortcut = label in listOf("Copy", "Paste", "Cut", "Select All")
        var actualLabel = when (label) {
            "Copy" -> "c"
            "Paste" -> "v"
            "Cut" -> "x"
            "Select All" -> "a"
            else -> label
        }

        if (fn) {
            actualLabel = when (actualLabel) {
                "1" -> "F1"; "2" -> "F2"; "3" -> "F3"; "4" -> "F4"; "5" -> "F5"
                "6" -> "F6"; "7" -> "F7"; "8" -> "F8"; "9" -> "F9"; "0" -> "F10"
                "-" -> "F11"; "=" -> "F12"
                else -> actualLabel
            }
        }

        val hasModifier = ctrl || alt || win || shifted || shortcut
        val arrowDirection = when (actualLabel) {
            "←" -> -1
            "→" -> 1
            "↑" -> -2
            "↓" -> 2
            else -> 0
        }
        if (arrowDirection != 0 && !ctrl && !alt && !win) {
            moveCursor(arrowDirection, shifted)
        } else if (actualLabel.length == 1 && !hasModifier) {
            // Normal text (including Hindi mapping) must use commitText.
            val output = if (hindi && actualLabel[0].isLetter()) {
                hindiMap[actualLabel.lowercase()] ?: actualLabel
            } else {
                actualLabel
            }
            connection.commitText(if (shifted xor capsLocked) output.uppercase() else output, 1)
        } else {
            val code = if (actualLabel.length == 1) keyCodeFor(actualLabel[0])
                else keyCodeForSpecial(actualLabel)
            if (code != null) {
                val meta = (if (ctrl || shortcut) KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON else 0) or
                    (if (alt) KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON else 0) or
                    (if (win) KeyEvent.META_META_ON or KeyEvent.META_META_LEFT_ON else 0) or
                    (if (shifted) KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON else 0)
                sendKey(code, meta)
            }
        }

        // Ctrl remains active when double-tap locked; other modifiers are one-shot.
        if (ctrl || alt || win || shifted || fn) {
            ctrl = ctrlLocked
            if (!ctrlLocked) lastCtrlTapAt = 0L
            alt = false
            win = false
            shifted = false
            fn = false
            buildKeyboard()
        }
    }

    // Single tap = one shortcut. Double tap within 400 ms = lock/unlock Ctrl.
    private fun toggleCtrl() {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastCtrlTapAt in 1..400) {
            ctrlLocked = !ctrlLocked
            ctrl = ctrlLocked
            lastCtrlTapAt = 0L
        } else {
            if (!ctrlLocked) ctrl = true
            lastCtrlTapAt = now
        }
        buildKeyboard()
    }

    // Use InputConnection selection APIs for reliable horizontal cursor movement.
    private fun moveCursor(direction: Int, extendSelection: Boolean) {
        val connection = currentInputConnection ?: return
        val extracted = connection.getExtractedText(ExtractedTextRequest(), 0)

        if (extracted != null && extracted.text != null) {
            val fullText = extracted.text.toString()
            val textLength = fullText.length
            val startOffset = extracted.selectionStart.coerceIn(0, textLength)
            val endOffset = extracted.selectionEnd.coerceIn(0, textLength)

            if (direction == -1 || direction == 1) {
                val target = if (!extendSelection && startOffset != endOffset) {
                    if (direction < 0) minOf(startOffset, endOffset) else maxOf(startOffset, endOffset)
                } else {
                    (endOffset + direction).coerceIn(0, textLength)
                }
                val targetStart = if (extendSelection) startOffset else target
                if (connection.setSelection(targetStart, target)) return
            } else if ((direction == -2 || direction == 2) && fullText.contains("\n")) {
                val cursor = if (!extendSelection && startOffset != endOffset) {
                    if (direction < 0) minOf(startOffset, endOffset) else maxOf(startOffset, endOffset)
                } else endOffset
                val currentLineStart = fullText.lastIndexOf('\n', cursor - 1) + 1
                val currentLineEndFound = fullText.indexOf('\n', cursor)
                val currentLineEnd = if (currentLineEndFound < 0) textLength else currentLineEndFound
                val column = (cursor - currentLineStart).coerceAtLeast(0)
                val target = if (direction == -2 && currentLineStart > 0) {
                    val previousLineEnd = currentLineStart - 1
                    val previousLineStart = fullText.lastIndexOf('\n', previousLineEnd - 1) + 1
                    (previousLineStart + column).coerceAtMost(previousLineEnd)
                } else if (direction == 2 && currentLineEnd < textLength) {
                    val nextLineStart = currentLineEnd + 1
                    val nextLineEndFound = fullText.indexOf('\n', nextLineStart)
                    val nextLineEnd = if (nextLineEndFound < 0) textLength else nextLineEndFound
                    (nextLineStart + column).coerceAtMost(nextLineEnd)
                } else cursor
                val targetStart = if (extendSelection) startOffset else target
                if (connection.setSelection(targetStart, target)) return
            }
        }

        // Fall back to native DPAD key events for wrapped visual lines and editors
        // that do not expose extracted text (for example, some custom text widgets).
        val keyCode = when (direction) {
            -1 -> KeyEvent.KEYCODE_DPAD_LEFT
            1 -> KeyEvent.KEYCODE_DPAD_RIGHT
            -2 -> KeyEvent.KEYCODE_DPAD_UP
            else -> KeyEvent.KEYCODE_DPAD_DOWN
        }
        val meta = if (extendSelection) KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON else 0
        sendKey(keyCode, meta)
    }

    private fun typeText(value: String) {
        val connection = currentInputConnection ?: return
        val keyCode = when (value) {
            " " -> KeyEvent.KEYCODE_SPACE
            "," -> KeyEvent.KEYCODE_COMMA
            "." -> KeyEvent.KEYCODE_PERIOD
            else -> null
        }
        if ((ctrl || alt || win || shifted) && keyCode != null) {
            val meta = (if (ctrl) KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON else 0) or
                (if (alt) KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON else 0) or
                (if (win) KeyEvent.META_META_ON or KeyEvent.META_META_LEFT_ON else 0) or
                (if (shifted) KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON else 0)
            sendKey(keyCode, meta)
        } else {
            connection.commitText(if (shifted xor capsLocked) value.uppercase() else value, 1)
        }
        if (ctrl || alt || win || shifted || fn) {
            ctrl = ctrlLocked
            if (!ctrlLocked) lastCtrlTapAt = 0L
            alt = false
            win = false
            shifted = false
            fn = false
            buildKeyboard()
        }
    }

    private fun sendKey(keyCode: Int, metaState: Int = 0) {
        val connection = currentInputConnection ?: return
        val now = android.os.SystemClock.uptimeMillis()
        connection.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, metaState))
        connection.sendKeyEvent(KeyEvent(now, android.os.SystemClock.uptimeMillis(),
            KeyEvent.ACTION_UP, keyCode, 0, metaState))
    }

    private fun keyCodeFor(char: Char): Int? = when (char.lowercaseChar()) {
        in 'a'..'z' -> KeyEvent.KEYCODE_A + (char.lowercaseChar() - 'a')
        in '0'..'9' -> KeyEvent.KEYCODE_0 + (char - '0')
        else -> when (char) {
            ',' -> KeyEvent.KEYCODE_COMMA
            '.' -> KeyEvent.KEYCODE_PERIOD
            ' ' -> KeyEvent.KEYCODE_SPACE
            else -> null
        }
    }

    private fun keyCodeForSpecial(label: String): Int? = when (label) {
        "Esc" -> KeyEvent.KEYCODE_ESCAPE
        "Tab" -> KeyEvent.KEYCODE_TAB
        "Enter" -> KeyEvent.KEYCODE_ENTER
        "Backspace" -> KeyEvent.KEYCODE_DEL
        "Caps" -> KeyEvent.KEYCODE_CAPS_LOCK
        "Del" -> KeyEvent.KEYCODE_FORWARD_DEL
        "Menu" -> KeyEvent.KEYCODE_MENU
        "←" -> KeyEvent.KEYCODE_DPAD_LEFT
        "→" -> KeyEvent.KEYCODE_DPAD_RIGHT
        "↑" -> KeyEvent.KEYCODE_DPAD_UP
        "↓" -> KeyEvent.KEYCODE_DPAD_DOWN
        "Home" -> KeyEvent.KEYCODE_MOVE_HOME
        "End" -> KeyEvent.KEYCODE_MOVE_END
        "Ins" -> KeyEvent.KEYCODE_INSERT
        "PgUp" -> KeyEvent.KEYCODE_PAGE_UP
        "PgDn" -> KeyEvent.KEYCODE_PAGE_DOWN
        "PrtSc" -> KeyEvent.KEYCODE_SYSRQ
        "ScrLk" -> KeyEvent.KEYCODE_SCROLL_LOCK
        "Pause" -> KeyEvent.KEYCODE_BREAK
        "F1" -> KeyEvent.KEYCODE_F1
        "F2" -> KeyEvent.KEYCODE_F2
        "F3" -> KeyEvent.KEYCODE_F3
        "F4" -> KeyEvent.KEYCODE_F4
        "F5" -> KeyEvent.KEYCODE_F5
        "F6" -> KeyEvent.KEYCODE_F6
        "F7" -> KeyEvent.KEYCODE_F7
        "F8" -> KeyEvent.KEYCODE_F8
        "F9" -> KeyEvent.KEYCODE_F9
        "F10" -> KeyEvent.KEYCODE_F10
        "F11" -> KeyEvent.KEYCODE_F11
        "F12" -> KeyEvent.KEYCODE_F12
        else -> null
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    private fun scaledDp(value: Int): Int = dp((value * keyboardScale).toInt().coerceAtLeast(1))

    private val hindiMap = mapOf(
        "a" to "अ", "b" to "ब", "c" to "च", "d" to "द", "e" to "ए",
        "f" to "फ", "g" to "ग", "h" to "ह", "i" to "इ", "j" to "ज",
        "k" to "क", "l" to "ल", "m" to "म", "n" to "न", "o" to "ओ",
        "p" to "प", "q" to "क", "r" to "र", "s" to "स", "t" to "त",
        "u" to "उ", "v" to "व", "w" to "व", "x" to "क्ष", "y" to "य", "z" to "ज़"
    )
}
