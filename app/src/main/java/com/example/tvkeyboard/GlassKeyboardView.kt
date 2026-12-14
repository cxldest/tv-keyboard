package com.example.tvkeyboard

import android.content.Context
import android.graphics.Rect
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import kotlin.math.abs

private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

/**
 * The docked glass keyboard: a prediction bar on top and four rows of keys below it.
 * The panel spans the full TV width; the keys sit in a centered, auto-scaled block.
 *
 * Remote navigation is "virtual focus": the service forwards D-pad events to [move] / [press] /
 * [release]. Movement is free: it wraps around the edges (Left on the first key lands on the
 * last key of the row, Down on the bottom row goes back up to the predictions) and speeds up
 * while an arrow is held.
 */
class GlassKeyboardView(context: Context, private val dim: Dim) : LinearLayout(context) {

    interface Listener {
        fun onKey(spec: KeySpec)
        fun onSuggestion(text: String)
    }

    var listener: Listener? = null

    // nav[0] is the prediction bar, nav[1..] are the key rows.
    private val nav = ArrayList<List<KeyView>>()
    private val suggestionViews = ArrayList<KeyView>()
    private var suggestionValues: List<String> = emptyList()
    private val suggestionRow = LinearLayout(context)
    private val rowsHost = LinearLayout(context)
    private val letterKeys = ArrayList<KeyView>()
    private var shiftKey: KeyView? = null
    private var heldKey: KeyView? = null

    private var shift = ShiftState.OFF
    private var layoutMode = KbLayout.LETTERS
    private var selRow = 2
    private var selCol = 4
    private var desiredX = -1f
    private var cursorView: KeyView? = null

    init {
        orientation = VERTICAL
        clipChildren = false
        clipToPadding = false
        val side = ((dim.screenW - dim.contentWidth) / 2).coerceAtLeast(dim.px(16f))
        // The extra bottom padding keeps the keys clear of the TV's overscan edge.
        setPadding(side, dim.px(14f), side, dim.px(30f))
        background = KeyBackgrounds.panel(context, dim)

        buildSuggestionRow()
        addView(suggestionRow, LayoutParams(MATCH, dim.px(Dim.SUGGEST_H)))

        rowsHost.orientation = VERTICAL
        rowsHost.clipChildren = false
        addView(rowsHost, LayoutParams(MATCH, WRAP).apply { topMargin = dim.px(8f) })

        nav.add(suggestionViews)
    }

    // region building

    private fun buildSuggestionRow() {
        suggestionRow.orientation = HORIZONTAL
        suggestionRow.clipChildren = false
        suggestionRow.gravity = Gravity.CENTER_VERTICAL
        for (i in 0 until SLOTS) {
            val slot = KeyView(context, KeySpec("", Code.SUGGESTION, style = KeyStyle.SUGGEST), dim) { v, s ->
                handleKey(v, s)
            }
            suggestionViews.add(slot)
            suggestionRow.addView(
                slot,
                LayoutParams(0, MATCH, 1f).apply {
                    val m = dim.px(3f)
                    setMargins(m, m, m, m)
                },
            )
            if (i < SLOTS - 1) {
                val divider = View(context).apply {
                    setBackgroundColor(context.getColor(R.color.suggest_divider))
                }
                suggestionRow.addView(divider, LayoutParams(dim.px(1f), dim.px(22f)))
            }
        }
    }

    fun setLayout(layout: KbLayout, cfg: KeyboardConfig) {
        layoutMode = layout
        heldKey = null
        rowsHost.removeAllViews()
        while (nav.size > 1) nav.removeAt(nav.size - 1)
        letterKeys.clear()
        shiftKey = null

        Layouts.rows(layout, cfg).forEachIndexed { index, specs ->
            val row = LinearLayout(context).apply {
                orientation = HORIZONTAL
                clipChildren = false
            }
            val keys = ArrayList<KeyView>()
            for (spec in specs) {
                if (spec.isSpacer) {
                    row.addView(View(context), LayoutParams(0, MATCH, spec.weight))
                    continue
                }
                val key = KeyView(context, spec, dim) { v, s -> handleKey(v, s) }
                row.addView(
                    key,
                    LayoutParams(0, MATCH, spec.weight).apply {
                        setMargins(dim.px(4f), 0, dim.px(4f), 0)
                    },
                )
                keys.add(key)
                if (spec.isLetter) letterKeys.add(key)
                if (spec.code == Code.SHIFT) shiftKey = key
            }
            rowsHost.addView(
                row,
                LayoutParams(MATCH, dim.px(Dim.ROW_H)).apply {
                    if (index > 0) topMargin = dim.px(Dim.ROW_GAP)
                },
            )
            nav.add(keys)
        }

        applyShift()
        clampSelection()
        refreshCursor()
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
            // The Shift key lights up while it is active.
            it.setStyle(if (upper) KeyStyle.LETTER else KeyStyle.SPECIAL)
        }
    }

    fun setSuggestionsVisible(visible: Boolean) {
        suggestionRow.visibility = if (visible) View.VISIBLE else View.GONE
    }

    /** [quoteFirst] shows the first item in quotes, like iOS does for the word being typed. */
    fun setSuggestions(items: List<String>, quoteFirst: Boolean) {
        suggestionValues = items
        suggestionViews.forEachIndexed { i, view ->
            val value = items.getOrNull(i).orEmpty()
            view.setLabel(if (i == 0 && quoteFirst && value.isNotEmpty()) "“$value”" else value)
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

    /** Handles a D-pad arrow. Always consumes the key so focus never escapes behind the keyboard. */
    fun move(keyCode: Int, holdCount: Int): Boolean {
        val cur = current() ?: return true
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                val inRow = candidates(selRow)
                if (inRow.isEmpty()) return true
                val dir = if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) -1 else 1
                val step = if (holdCount > 8) 2 else 1 // sprint while the arrow is held
                val from = inRow.indexOf(cur).coerceAtLeast(0)
                place(inRow[Math.floorMod(from + dir * step, inRow.size)])
                desiredX = -1f
            }
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                val dir = if (keyCode == KeyEvent.KEYCODE_DPAD_UP) -1 else 1
                var target = -1
                for (i in 1..nav.size) {
                    val row = Math.floorMod(selRow + dir * i, nav.size)
                    if (row != selRow && candidates(row).isNotEmpty()) {
                        target = row
                        break
                    }
                }
                if (target >= 0) {
                    if (desiredX < 0f) desiredX = centerX(cur)
                    candidates(target).minByOrNull { abs(centerX(it) - desiredX) }?.let { place(it) }
                }
            }
        }
        return true
    }

    /** OK / Enter on the remote. First call is the press, later calls are auto-repeat. */
    fun press(repeatCount: Int): Boolean {
        if (repeatCount == 0) {
            val key = current() ?: return true
            heldKey = key
            key.onDown()
        } else {
            heldKey?.onHold()
        }
        return true
    }

    fun release() {
        heldKey?.onUp()
        heldKey = null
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

    private fun handleKey(view: KeyView, spec: KeySpec) {
        if (view.spec.code == Code.SUGGESTION) {
            val value = suggestionValues.getOrNull(suggestionViews.indexOf(view))
            if (!value.isNullOrEmpty()) listener?.onSuggestion(value)
        } else {
            listener?.onKey(spec)
        }
    }

    companion object {
        /** Number of prediction slots in the bar. */
        const val SLOTS = 5
    }
}
