package com.example.tvkeyboard

import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.inputmethodservice.InputMethodService
import android.os.SystemClock
import android.text.InputType
import android.view.Gravity
import android.view.InputDevice
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout

/**
 * Android TV input method: a liquid-glass keyboard docked to the bottom of the screen.
 *
 * The remote's arrow keys move a highlight across the keys and OK types the highlighted key.
 * Back hides the keyboard (handled by the system).
 */
class TvKeyboardService : InputMethodService(), GlassKeyboardView.Listener {

    private var keyboard: GlassKeyboardView? = null
    private var dim: Dim? = null
    private var layoutMode = KbLayout.LETTERS
    private var shift = ShiftState.OFF
    private var config = KeyboardConfig()
    private var suggestionsOff = false
    private var lastShiftTap = 0L
    private var lastSpaceTap = 0L

    // region window

    override fun onCreate() {
        super.onCreate()
        WordPredictor.init(this)
    }

    override fun onCreateInputView(): View {
        val d = Dim(this)
        dim = d
        val view = GlassKeyboardView(this, d)
        view.listener = this
        keyboard = view
        view.setLayout(layoutMode, config)
        view.setShift(shift)
        view.setSuggestionsVisible(!suggestionsOff)

        // Docked: the glass panel spans the full width and sits flush with the bottom edge.
        val root = FrameLayout(this)
        root.addView(
            view,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM,
            ),
        )
        return root
    }

    override fun onWindowShown() {
        super.onWindowShown()
        applyGlassWindow()
    }

    /** Transparent window, plus a real background blur where the TV supports it (Android 12+). */
    private fun applyGlassWindow() {
        val w = window?.window ?: return
        w.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        val d = dim ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                val wm = getSystemService(WindowManager::class.java)
                if (wm != null && wm.isCrossWindowBlurEnabled) w.setBackgroundBlurRadius(d.px(48f))
            } catch (_: Throwable) {
                // No blur on this device: the translucent black panel still looks fine.
            }
        }
    }

    // A TV remote can be reported as a "hardware keyboard"; show the on-screen keyboard anyway.
    override fun onEvaluateInputViewShown(): Boolean = true

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Light/dark switch: rebuild so the new color resources apply.
        if (keyboard != null) {
            setInputView(onCreateInputView())
            updateSuggestions()
        }
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)

        val kind = fieldKind(info)
        config = KeyboardConfig(
            field = kind,
            enterLabel = enterLabel(info),
            enterIsAction = enterIsAction(info),
            emojiCategory = config.emojiCategory,
        )
        suggestionsOff = kind != FieldKind.TEXT ||
            (info.inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0
        layoutMode = if (kind == FieldKind.NUMBER || kind == FieldKind.PHONE) {
            KbLayout.NUMBERS
        } else {
            KbLayout.LETTERS
        }
        shift = ShiftState.OFF
        lastSpaceTap = 0L

        keyboard?.let {
            it.setSuggestionsVisible(!suggestionsOff)
            it.setLayout(layoutMode, config)
            it.setShift(shift)
            it.focusDefault()
        }
        updateAutoShift()
        updateSuggestions()
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int,
    ) {
        super.onUpdateSelection(
            oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd,
        )
        updateSuggestions()
    }

    // endregion

    // region remote control

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val kb = keyboard
        if (kb != null && handlesRemote(keyCode, event)) {
            return if (keyCode in NAV_KEYS) kb.move(keyCode, event.repeatCount) else kb.press(event.repeatCount)
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        val kb = keyboard
        if (kb != null && handlesRemote(keyCode, event)) {
            if (keyCode in CONFIRM_KEYS) kb.release()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    /** Only take over the keys while the keyboard is visible, and never from a real typing keyboard. */
    private fun handlesRemote(keyCode: Int, event: KeyEvent): Boolean {
        if (!isInputViewShown) return false
        if (keyCode !in NAV_KEYS && keyCode !in CONFIRM_KEYS) return false
        return event.device?.keyboardType != InputDevice.KEYBOARD_TYPE_ALPHABETIC
    }

    // endregion

    // region key handling

    override fun onKey(spec: KeySpec) {
        when (spec.code) {
            Code.SHIFT -> handleShift()
            Code.DELETE -> handleDelete()
            Code.SPACE -> handleSpace()
            Code.ENTER -> handleEnter()
            Code.GLOBE -> switchKeyboard()
            Code.TO_NUMBERS -> switchLayout(KbLayout.NUMBERS)
            Code.TO_SYMBOLS -> switchLayout(KbLayout.SYMBOLS)
            Code.TO_EMOJI -> switchLayout(KbLayout.EMOJI)
            Code.TO_LETTERS -> {
                switchLayout(KbLayout.LETTERS)
                updateAutoShift()
            }
            else -> if (Code.isCat(spec.code)) {
                config = config.copy(emojiCategory = Code.catIndex(spec.code))
                switchLayout(KbLayout.EMOJI)
            } else {
                handleChar(spec)
            }
        }
    }

    override fun onSuggestion(text: String) {
        val ic = currentInputConnection ?: return
        val before = textBefore()
        val word = wordAtEnd(before)
        val prev = previousWord(before, word)
        if (text.isNotEmpty() && !text[0].isLetter()) {
            // An emoji suggestion goes after the word instead of replacing it.
            learnWord(word, prev)
            commit(if (word.isNotEmpty()) " $text " else "$text ")
        } else {
            if (word.isNotEmpty()) ic.deleteSurroundingText(word.length, 0)
            learnWord(text, prev)
            commit("$text ")
        }
        lastSpaceTap = 0L
        updateAutoShift()
        updateSuggestions()
    }

    private fun switchLayout(target: KbLayout) {
        layoutMode = target
        keyboard?.setLayout(layoutMode, config)
        keyboard?.setShift(shift)
    }

    private fun handleChar(spec: KeySpec) {
        val text = if (spec.isLetter && shift != ShiftState.OFF) spec.label.uppercase() else spec.label
        if (text.isNotEmpty() && !text[0].isLetter() && text != "'") learnCurrent()
        commit(text)
        if (shift == ShiftState.ONCE) {
            shift = ShiftState.OFF
            keyboard?.setShift(shift)
        }
        updateAutoShift()
        updateSuggestions()
    }

    private fun handleShift() {
        if (layoutMode != KbLayout.LETTERS) return
        val now = SystemClock.uptimeMillis()
        shift = when {
            shift == ShiftState.LOCKED -> ShiftState.OFF
            shift == ShiftState.ONCE && now - lastShiftTap < DOUBLE_TAP_MS -> ShiftState.LOCKED
            shift == ShiftState.ONCE -> ShiftState.OFF
            else -> ShiftState.ONCE
        }
        lastShiftTap = now
        keyboard?.setShift(shift)
    }

    private fun handleSpace() {
        val ic = currentInputConnection ?: return
        learnCurrent()
        val now = SystemClock.uptimeMillis()
        val before = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
        val doubleSpace = config.field == FieldKind.TEXT &&
            now - lastSpaceTap < 500 &&
            before.length == 2 &&
            before[1] == ' ' &&
            before[0].isLetterOrDigit()
        if (doubleSpace) {
            // Two quick spaces after a word become ". " like on iOS.
            ic.deleteSurroundingText(1, 0)
            commit(". ")
        } else {
            commit(" ")
        }
        lastSpaceTap = now
        updateAutoShift()
        updateSuggestions()
    }

    private fun handleDelete() {
        val ic = currentInputConnection ?: return
        if (isRawField()) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        } else if (!ic.getSelectedText(0).isNullOrEmpty()) {
            ic.commitText("", 1)
        } else if (!ic.deleteSurroundingTextInCodePoints(1, 0)) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        }
        updateAutoShift()
        updateSuggestions()
    }

    private fun handleEnter() {
        learnCurrent()
        if (isRawField()) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        } else if (!sendDefaultEditorAction(true)) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        }
        updateAutoShift()
        updateSuggestions()
    }

    private fun switchKeyboard() {
        if (!switchToNextInputMethod(false)) {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
        }
    }

    private fun commit(text: String) {
        if (isRawField() && text.all { it.code < 0xD800 }) {
            text.forEach { sendKeyChar(it) }
        } else {
            currentInputConnection?.commitText(text, 1)
        }
    }

    /** Fields such as TV search boxes that only understand raw key events. */
    private fun isRawField(): Boolean = currentInputEditorInfo?.inputType == InputType.TYPE_NULL

    // endregion

    // region shift, predictions

    private fun updateAutoShift() {
        if (shift == ShiftState.LOCKED || layoutMode != KbLayout.LETTERS) return
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo ?: return
        val wantsCaps = ic.getCursorCapsMode(info.inputType) != 0
        val target = if (wantsCaps) ShiftState.ONCE else ShiftState.OFF
        if (target != shift) {
            shift = target
            keyboard?.setShift(shift)
        }
    }

    private fun textBefore(): String =
        currentInputConnection?.getTextBeforeCursor(64, 0)?.toString().orEmpty()

    private fun wordAtEnd(before: String): String = WORD_AT_END.find(before)?.value.orEmpty()

    /** The word before the one being typed; empty at the start of a sentence. */
    private fun previousWord(before: String, current: String): String =
        PREV_WORD.find(before.dropLast(current.length))?.groupValues?.get(1).orEmpty()

    private fun currentWord(): String = if (suggestionsOff) "" else wordAtEnd(textBefore())

    private fun learnCurrent() {
        if (suggestionsOff) return
        val before = textBefore()
        val word = wordAtEnd(before)
        if (word.isNotEmpty()) WordPredictor.learn(word, previousWord(before, word))
    }

    private fun learnWord(word: String, prev: String) {
        if (!suggestionsOff && word.isNotEmpty()) WordPredictor.learn(word, prev)
    }

    private fun updateSuggestions() {
        val kb = keyboard ?: return
        if (suggestionsOff) {
            kb.setSuggestions(emptyList(), false)
            return
        }
        val before = textBefore()
        val word = wordAtEnd(before)
        val prev = previousWord(before, word)
        val list = WordPredictor.suggestions(word, prev, GlassKeyboardView.SLOTS)
        val shown = if (word.isEmpty() && shift != ShiftState.OFF) {
            list.map { it.replaceFirstChar { c -> c.uppercase() } }
        } else {
            list
        }
        kb.setSuggestions(shown, word.isNotEmpty())
    }

    // endregion

    // region editor info

    private fun fieldKind(info: EditorInfo): FieldKind {
        val type = info.inputType
        return when (type and InputType.TYPE_MASK_CLASS) {
            InputType.TYPE_CLASS_NUMBER -> FieldKind.NUMBER
            InputType.TYPE_CLASS_PHONE -> FieldKind.PHONE
            InputType.TYPE_CLASS_TEXT -> when (type and InputType.TYPE_MASK_VARIATION) {
                InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS -> FieldKind.EMAIL
                InputType.TYPE_TEXT_VARIATION_URI -> FieldKind.URL
                InputType.TYPE_TEXT_VARIATION_PASSWORD,
                InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD -> FieldKind.PASSWORD
                else -> FieldKind.TEXT
            }
            else -> FieldKind.TEXT
        }
    }

    private fun enterLabel(info: EditorInfo): String {
        val custom = info.actionLabel?.toString()
        if (!custom.isNullOrEmpty()) return custom
        return when (info.imeOptions and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_GO -> "go"
            EditorInfo.IME_ACTION_SEARCH -> "search"
            EditorInfo.IME_ACTION_SEND -> "send"
            EditorInfo.IME_ACTION_NEXT -> "next"
            EditorInfo.IME_ACTION_DONE -> "done"
            EditorInfo.IME_ACTION_PREVIOUS -> "prev"
            else -> "return"
        }
    }

    private fun enterIsAction(info: EditorInfo): Boolean {
        if ((info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0) return false
        return when (info.imeOptions and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_NONE, EditorInfo.IME_ACTION_UNSPECIFIED -> false
            else -> true
        }
    }

    // endregion

    private companion object {
        const val DOUBLE_TAP_MS = 400L
        val WORD_AT_END = Regex("[\\p{L}'’]+$")
        val PREV_WORD = Regex("([\\p{L}'’]+)[ \\t]*$")
        val NAV_KEYS = setOf(
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
        )
        val CONFIRM_KEYS = setOf(
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_BUTTON_A,
        )
    }
}
