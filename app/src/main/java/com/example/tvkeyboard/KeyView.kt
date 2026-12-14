package com.example.tvkeyboard

import android.annotation.SuppressLint
import android.content.Context
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.SoundEffectConstants
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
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
            // Inter everywhere; word labels on special keys (123, return, search) use Medium.
            val wordOnSpecialKey = spec.label.length > 1 &&
                (spec.style == KeyStyle.SPECIAL || spec.style == KeyStyle.ACTION)
            typeface = if (wordOnSpecialKey) KeyFonts.medium(context) else KeyFonts.regular(context)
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

    /** [animated] fades the new text in with a small upward slide (used by the prediction bar). */
    fun setLabel(value: String, animated: Boolean = false) {
        if (labelView.text.toString() == value) return
        labelView.text = value
        labelView.animate().cancel()
        if (animated && value.isNotEmpty()) {
            labelView.alpha = 0.25f
            labelView.translationY = 3 * density
            labelView.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(140)
                .setInterpolator(DecelerateInterpolator())
                .start()
        } else {
            labelView.alpha = 1f
            labelView.translationY = 0f
        }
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
        if (isSelected == on) return
        isSelected = on
        updateScale()
    }

    /** Pressing (touch or the remote's OK) squeezes the key a little; letting go springs it back. */
    override fun setPressed(pressed: Boolean) {
        val was = isPressed
        super.setPressed(pressed)
        if (was != pressed) updateScale()
    }

    /** One animation for both the cursor lift and the press squeeze, so they never fight. */
    private fun updateScale() {
        val scale = (if (isSelected) CURSOR_SCALE else 1f) * (if (isPressed) PRESS_SCALE else 1f)
        animate()
            .scaleX(scale)
            .scaleY(scale)
            .translationZ(if (isSelected) 4 * density else 0f) // also draws the lifted key above its neighbours
            .setDuration(if (isPressed) 60L else 130L)
            .setInterpolator(DecelerateInterpolator())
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

    private companion object {
        const val CURSOR_SCALE = 1.08f
        const val PRESS_SCALE = 0.93f
    }
}
