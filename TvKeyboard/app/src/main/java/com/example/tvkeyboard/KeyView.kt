package com.example.tvkeyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.SoundEffectConstants
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView

private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT

/**
 * One key. It is not a real focus target: the remote's D-pad is handled by the input method
 * service (see [IosKeyboardView.move]), which marks one key as the "cursor" via [setCursor].
 * Touch input still works.
 */
@SuppressLint("ViewConstructor")
class KeyView(
    context: Context,
    val spec: KeySpec,
    private val onKey: (KeyView) -> Unit,
) : FrameLayout(context) {

    private val density = resources.displayMetrics.density
    private val labelView: TextView
    private val iconView: ImageView
    private var style = spec.style

    private val repeatRunnable = object : Runnable {
        override fun run() {
            if (!isPressed) return
            performClick()
            postDelayed(this, 55)
        }
    }

    val text: String get() = labelView.text.toString()

    init {
        clipChildren = false
        isClickable = true
        isFocusable = false
        background = KeyBackgrounds.create(context, style)

        labelView = TextView(context).apply {
            gravity = Gravity.CENTER
            includeFontPadding = false
            maxLines = 1
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            val sp = when {
                spec.style == KeyStyle.SUGGEST -> 16f
                spec.label.length > 1 -> 15f
                else -> 22f
            }
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
            setTextColor(KeyBackgrounds.textColor(context, style))
            text = spec.label
        }
        addView(labelView, LayoutParams(MATCH, MATCH))

        iconView = ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            visibility = View.GONE
        }
        val iconSize = (24 * density).toInt()
        addView(iconView, LayoutParams(iconSize, iconSize, Gravity.CENTER))

        if (spec.iconRes != 0) setIcon(spec.iconRes)
    }

    fun setLabel(value: String) {
        labelView.text = value
    }

    fun setIcon(res: Int) {
        iconView.setImageResource(res)
        iconView.visibility = View.VISIBLE
        labelView.visibility = View.GONE
    }

    fun setStyle(newStyle: KeyStyle) {
        if (newStyle == style) return
        style = newStyle
        background = KeyBackgrounds.create(context, style)
        labelView.setTextColor(KeyBackgrounds.textColor(context, style))
    }

    /** Shows or hides the highlight that tells the person which key OK will press. */
    fun setCursor(on: Boolean) {
        isSelected = on
        val scale = if (on) 1.08f else 1f
        animate()
            .scaleX(scale)
            .scaleY(scale)
            .translationZ(if (on) 4 * density else 0f) // also draws the lifted key above its neighbours
            .setDuration(90)
            .start()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                isPressed = true
                performClick()
                if (spec.repeatable) postDelayed(repeatRunnable, 420)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isPressed = false
                removeCallbacks(repeatRunnable)
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        playSoundEffect(SoundEffectConstants.CLICK)
        onKey(this)
        return true
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(repeatRunnable)
        super.onDetachedFromWindow()
    }
}
