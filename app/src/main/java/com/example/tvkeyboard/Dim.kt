package com.example.tvkeyboard

import android.content.Context
import android.graphics.Typeface
import kotlin.math.max
import kotlin.math.min

/**
 * Screen-size helper. Every size in the keyboard is authored for a 1920x1080 screen
 * ("design px") and multiplied by [s], so the keyboard looks the same on 720p, 1080p, 4K, etc.
 */
class Dim(context: Context) {
    val screenW: Int
    val screenH: Int
    val s: Float

    init {
        val m = context.resources.displayMetrics
        screenW = max(m.widthPixels, m.heightPixels)
        screenH = min(m.widthPixels, m.heightPixels)
        s = min(screenW / 1920f, screenH / 1080f)
    }

    fun px(design: Float): Int = max(1, (design * s).toInt())
    fun pxF(design: Float): Float = design * s

    /** Width of the key area; the glass panel itself always spans the whole screen. */
    val contentWidth: Int get() = min(px(1560f), (screenW * 0.92f).toInt())

    companion object {
        const val ROW_H = 64f
        const val ROW_GAP = 10f
        const val SUGGEST_H = 56f
    }
}

/** Inter, bundled in res/font. Falls back to the system font if loading ever fails. */
object Fonts {
    private var medium: Typeface? = null
    private var semibold: Typeface? = null

    fun medium(ctx: Context): Typeface =
        medium ?: load(ctx, R.font.inter_medium, "sans-serif-medium").also { medium = it }

    fun semibold(ctx: Context): Typeface =
        semibold ?: load(ctx, R.font.inter_semibold, "sans-serif-medium").also { semibold = it }

    private fun load(ctx: Context, res: Int, fallback: String): Typeface = try {
        ctx.resources.getFont(res)
    } catch (e: Exception) {
        Typeface.create(fallback, Typeface.NORMAL)
    }
}
