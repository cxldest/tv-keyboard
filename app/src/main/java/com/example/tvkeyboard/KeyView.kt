package com.example.tvkeyboard

import android.annotation.SuppressLint
import android.content.Context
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
private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
private const val LONG_PRESS_MS = 380L

/**
 * One key. It is not a real focus target: the remote's D-pad is handled by the input method
 * service (see [GlassKeyboardView.move]), which marks one key as the "cursor" via [setCursor].
 * Touch input works too. Keys with an [KeySpec.alt] type it when held, otherwise on release.
 */
@SuppressLint("ViewConstructor")
class KeyView(
    context: Context,
    val spec: KeySpec,
    private val dim: Dim,
    private val onKey: (KeyView, KeySpec) -> Unit,
) : FrameLayout(context) {

    private val labelView: TextView
    private val iconView: ImageView
    private var style = spec.style
    private var longFired = false
    private val altSpec: KeySpec? = spec.alt?.let { KeySpec(it, it[0].code) }

    private val longRunnable = Runnable {
        if (isPressed && !longFired) {
            longFired = true
            altSpec?.let {
                playSoundEffect(SoundEffectConstants.CLICK)
                onKey(this, it)
            }
        }
    }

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
        background = KeyBackgrounds.create(context, dim, style)

        val isEmoji = spec.code == Code.EMOJI || spec.code == Code.TO_EMOJI || Code.isCat(spec.code)
        val maxSize = when {
            spec.style == KeyStyle.SUGGEST -> 26f
            isEmoji -> 36f
            spec.label.length > 1 -> 24f
            else -> 32f
        }
        val minSize = if (maxSize > 30f) 16f else 12f

        labelView = TextView(context).apply {
            gravity = Gravity.CENTER
            includeFontPadding = false
            maxLines = 1
            typeface = if (spec.style == KeyStyle.ACTION) Fonts.semibold(context) else Fonts.medium(context)
            setPadding(dim.px(6f), 0, dim.px(6f), 0)
            // Font auto scaling: the text shrinks to fit the key, whatever the TV resolution.
            setAutoSizeTextTypeUniformWithConfiguration(
                dim.pxF(minSize).toInt(), dim.pxF(maxSize).toInt(), 1, TypedValue.COMPLEX_UNIT_PX,
            )
            setTextColor(KeyBackgrounds.textColor(context, style))
            text = spec.label
        }
        addView(labelView, LayoutParams(MATCH, MATCH))

        iconView = ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            visibility = View.GONE
        }
        val iconSize = dim.px(34f)
        addView(iconView, LayoutParams(iconSize, iconSize, Gravity.CENTER))

        if (spec.iconRes != 0) setIcon(spec.iconRes)

        spec.alt?.let { hint ->
            val hintView = TextView(context).apply {
                text = hint
                includeFontPadding = false
                typeface = Fonts.medium(context)
                setTextSize(TypedValue.COMPLEX_UNIT_PX, dim.pxF(15f))
                setTextColor(context.getColor(R.color.key_hint))
            }
            addView(
                hintView,
                LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.END).apply {
                    topMargin = dim.px(6f)
                    rightMargin = dim.px(9f)
                },
            )
        }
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
        background = KeyBackgrounds.create(context, dim, style)
        labelView.setTextColor(KeyBackgrounds.textColor(context, style))
    }

    /** Shows or hides the highlight that tells the person which key OK will press. */
    fun setCursor(on: Boolean) {
        isSelected = on
        val scale = if (on) 1.08f else 1f
        animate()
            .scaleX(scale)
            .scaleY(scale)
            .translationZ(if (on) dim.pxF(4f) else 0f) // also draws the lifted key above its neighbours
            .setDuration(90)
            .start()
    }

    // region press handling (shared by touch and the remote)

    fun onDown() {
        isPressed = true
        longFired = false
        if (altSpec != null) postDelayed(longRunnable, LONG_PRESS_MS) else performClick()
    }

    /** The remote's auto-repeat while OK is held. */
    fun onHold() {
        if (spec.repeatable) performClick()
    }

    fun onUp(commit: Boolean = true) {
        removeCallbacks(longRunnable)
        removeCallbacks(repeatRunnable)
        if (commit && isPressed && altSpec != null && !longFired) performClick()
        isPressed = false
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                onDown()
                if (spec.repeatable) postDelayed(repeatRunnable, 420)
            }
            MotionEvent.ACTION_UP -> onUp(true)
            MotionEvent.ACTION_CANCEL -> onUp(false)
        }
        return true
    }

    override fun performClick(): Boolean {
        playSoundEffect(SoundEffectConstants.CLICK)
        onKey(this, spec)
        return true
    }

    // endregion

    override fun onDetachedFromWindow() {
        removeCallbacks(longRunnable)
        removeCallbacks(repeatRunnable)
        super.onDetachedFromWindow()
    }
}
