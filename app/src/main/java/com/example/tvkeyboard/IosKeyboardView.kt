package com.example.tvkeyboard

import android.content.Context
import android.graphics.Rect
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import kotlin.math.abs

private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

/**
 * The keyboard panel: a prediction bar on top and four rows of keys below it.
 *
 * Remote-control navigation is "virtual focus": the input method service forwards D-pad key
 * events to [move] / [press] / [release], and this view moves a highlighted cursor between keys.
 * That works even when the TV does not give the keyboard window real view focus.
 */
class IosKeyboardView(context: Context) : LinearLayout(context) {

    interface Listener {
        fun onKey(spec: KeySpec)
        fun onSuggestion(text: String)
    }

    var listener: Listener? = null

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = (v * density).toInt()

    // nav[0] is the prediction bar, nav[1..] are the key rows.
    private val nav = ArrayList<List<KeyView>>()
    private val suggestionViews = ArrayList<KeyView>()
    private var suggestionValues: List<String> = emptyList()
    private var quotedFirst = false
    private val suggestionRow = LinearLayout(context)
    private val rowsHost = LinearLayout(context)
    private val letterKeys = ArrayList<KeyView>()
    private var shiftKey: KeyView? = null

    private var shift = ShiftState.OFF
    private var layoutMode = KbLayout.LETTERS
    private var selRow = 2
    private var selCol = 4
    private var desiredX = -1f
    private var cursorView: KeyView? = null

    init {
        orientation = LinearLayout.VERTICAL
        clipChildren = false
        clipToPadding = false
        setPadding(dp(10f), dp(8f), dp(10f), dp(10f))
        background = KeyBackgrounds.panel(context)

        buildSuggestionRow()
        addView(suggestionRow, LayoutParams(MATCH, dp(38f)))

        rowsHost.orientation = LinearLayout.VERTICAL
        rowsHost.clipChildren = false
        addView(rowsHost, LayoutParams(MATCH, WRAP).apply { topMargin = dp(6f) })

        nav.add(suggestionViews)
    }

    // region building

    private fun buildSuggestionRow() {
        suggestionRow.orientation = LinearLayout.HORIZONTAL
        suggestionRow.clipChildren = false
        suggestionRow.gravity = Gravity.CENTER_VERTICAL
        for (i in 0 until 3) {
            val slot = KeyView(context, KeySpec("", Code.SUGGESTION, style = KeyStyle.SUGGEST)) {
                handleKey(it)
            }
            suggestionViews.add(slot)
            suggestionRow.addView(
                slot,
                LayoutParams(0, MATCH, 1f).apply {
                    setMargins(dp(2f), dp(2f), dp(2f), dp(2f))
                },
            )
            if (i < 2) {
                val divider = View(context).apply {
                    setBackgroundColor(context.getColor(R.color.suggest_divider))
                }
                suggestionRow.addView(divider, LayoutParams(dp(1f), dp(18f)))
            }
        }
    }

    /** [animate] fades the new key rows in (used when switching between ABC / 123 / #+=). */
    fun setLayout(layout: KbLayout, cfg: KeyboardConfig, animate: Boolean = false) {
        layoutMode = layout
        rowsHost.removeAllViews()
        while (nav.size > 1) nav.removeAt(nav.size - 1)
        letterKeys.clear()
        shiftKey = null

        Layouts.rows(layout, cfg).forEachIndexed { index, specs ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                clipChildren = false
            }
            val keys = ArrayList<KeyView>()
            for (spec in specs) {
                if (spec.isSpacer) {
                    row.addView(View(context), LayoutParams(0, MATCH, spec.weight))
                    continue
                }
                val key = KeyView(context, spec) { handleKey(it) }
                row.addView(
                    key,
                    LayoutParams(0, MATCH, spec.weight).apply {
                        setMargins(dp(3.5f), 0, dp(3.5f), 0)
                    },
                )
                keys.add(key)
                if (spec.isLetter) letterKeys.add(key)
                if (spec.code == Code.SHIFT) shiftKey = key
            }
            rowsHost.addView(
                row,
                LayoutParams(MATCH, dp(44f)).apply { if (index > 0) topMargin = dp(8f) },
            )
            nav.add(keys)
        }

        applyShift()
        clampSelection()
        refreshCursor()

        rowsHost.animate().cancel()
        if (animate) {
            rowsHost.alpha = 0f
            rowsHost.animate().alpha(1f).setDuration(150).setInterpolator(DecelerateInterpolator()).start()
        } else {
            rowsHost.alpha = 1f
        }
    }

    /** Slides the whole keyboard up a little and fades it in when it appears. */
    fun playEnter() {
        animate().cancel()
        alpha = 0f
        translationY = dp(24f).toFloat()
        animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(220)
            .setInterpolator(DecelerateInterpolator(1.5f))
            .start()
    }

    // endregion

    // region state from the service

    fun setShift(state: ShiftState) {
        shift = state
        applyShift()
    }

    private fun applyShift() {
        val upper = shift != ShiftState.OFF
        for (key in letterKeys) {
            key.setLabel(if (upper) key.spec.label.uppercase() else key.spec.label)
        }
        shiftKey?.let {
            it.setIcon(
                when (shift) {
                    ShiftState.OFF -> R.drawable.ic_shift
                    ShiftState.ONCE -> R.drawable.ic_shift_on
                    ShiftState.LOCKED -> R.drawable.ic_caps_lock
                },
            )
            // Like iOS: the Shift key turns light while it is active.
            it.setStyle(if (upper) KeyStyle.LETTER else KeyStyle.SPECIAL)
        }
    }

    fun setSuggestionsVisible(visible: Boolean) {
        suggestionRow.visibility = if (visible) View.VISIBLE else View.GONE
    }

    /** [quoteFirst] shows the first item in quotes, like iOS does for the word being typed. */
    fun setSuggestions(items: List<String>, quoteFirst: Boolean) {
        suggestionValues = items
        val modeChanged = quoteFirst != quotedFirst
        quotedFirst = quoteFirst
        suggestionViews.forEachIndexed { i, view ->
            val value = items.getOrNull(i).orEmpty()
            // The word being typed changes on every key press, so only its first appearance animates.
            val animated = i > 0 || !quoteFirst || modeChanged
            view.setLabel(if (i == 0 && quoteFirst && value.isNotEmpty()) "“$value”" else value, animated)
        }
        clampSelection()
        refreshCursor()
    }

    // endregion

    // region remote navigation

    fun focusDefault() {
        selRow = if (layoutMode == KbLayout.LETTERS) 2 else 1
        selCol = 4
        desiredX = -1f
        clampSelection()
        refreshCursor()
    }

    /**
     * Handles a D-pad arrow. Always consumes the key so focus never escapes behind the keyboard.
     * The cursor wraps around: Right on the last key of a row lands on the first key, Left on the
     * first key lands on the last, and Up / Down wrap between the top and bottom rows.
     */
    fun move(keyCode: Int): Boolean {
        val cur = current() ?: return true
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                val inRow = candidates(selRow)
                if (inRow.isNotEmpty()) {
                    val step = if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) -1 else 1
                    val from = inRow.indexOf(cur)
                    val next = if (from < 0) 0 else (from + step).mod(inRow.size)
                    place(inRow[next])
                    desiredX = -1f
                }
            }
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                val step = if (keyCode == KeyEvent.KEYCODE_DPAD_UP) -1 else 1
                var row = selRow
                var found = false
                // Skip rows with nothing to select (for example an empty prediction bar).
                for (i in nav.indices) {
                    row = (row + step).mod(nav.size)
                    if (candidates(row).isNotEmpty()) {
                        found = true
                        break
                    }
                }
                if (found && row != selRow) {
                    if (desiredX < 0f) desiredX = centerX(cur)
                    val target = candidates(row).minByOrNull { abs(centerX(it) - desiredX) }
                    if (target != null) place(target)
                }
            }
        }
        return true
    }

    /** OK / Enter on the remote. Held keys repeat only for keys like Delete. */
    fun press(repeatCount: Int): Boolean {
        val key = current() ?: return true
        if (repeatCount == 0) {
            key.isPressed = true
            key.performClick()
        } else if (key.spec.repeatable) {
            key.performClick()
        }
        return true
    }

    fun release() {
        current()?.isPressed = false
    }

    private fun current(): KeyView? = nav.getOrNull(selRow)?.getOrNull(selCol)

    private fun candidates(row: Int): List<KeyView> =
        nav[row].filter { row != 0 || it.text.isNotEmpty() }

    private fun place(view: KeyView) {
        for (r in nav.indices) {
            val c = nav[r].indexOf(view)
            if (c >= 0) {
                selRow = r
                selCol = c
                break
            }
        }
        refreshCursor()
    }

    private fun clampSelection() {
        if (nav.isEmpty()) return
        selRow = selRow.coerceIn(0, nav.lastIndex)
        // Never rest the cursor on an empty prediction slot.
        if (selRow == 0 && nav[0].none { it.text.isNotEmpty() }) selRow = minOf(1, nav.lastIndex)
        val row = nav[selRow]
        selCol = selCol.coerceIn(0, maxOf(0, row.lastIndex))
        if (selRow == 0 && current()?.text.isNullOrEmpty()) {
            selCol = row.indexOfFirst { it.text.isNotEmpty() }.coerceAtLeast(0)
        }
    }

    private fun refreshCursor() {
        val target = current()
        if (cursorView !== target) {
            cursorView?.setCursor(false)
            cursorView = target
        }
        target?.setCursor(true)
    }

    private fun centerX(view: View): Float {
        val rect = Rect(0, 0, view.width, view.height)
        offsetDescendantRectToMyCoords(view, rect)
        return rect.exactCenterX()
    }

    // endregion

    private fun handleKey(view: KeyView) {
        if (view.spec.code == Code.SUGGESTION) {
            val value = suggestionValues.getOrNull(suggestionViews.indexOf(view))
            if (!value.isNullOrEmpty()) listener?.onSuggestion(value)
        } else {
            listener?.onKey(view.spec)
        }
    }
}
