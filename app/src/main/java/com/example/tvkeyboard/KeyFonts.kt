package com.example.tvkeyboard

import android.content.Context
import android.content.res.Resources
import android.graphics.Typeface

/**
 * The keyboard's typeface: Inter (SIL Open Font License, see /licenses), bundled in res/font.
 * Every label on the keyboard (keys, return key, prediction bar) goes through here.
 */
object KeyFonts {

    @Volatile private var regular: Typeface? = null
    @Volatile private var medium: Typeface? = null

    /** Inter Regular: letters, numbers, symbols and the prediction bar. */
    fun regular(ctx: Context): Typeface =
        regular ?: load(ctx, R.font.inter_regular, Typeface.NORMAL).also { regular = it }

    /** Inter Medium: word labels on special keys such as 123, return and search. */
    fun medium(ctx: Context): Typeface =
        medium ?: load(ctx, R.font.inter_medium, Typeface.NORMAL).also { medium = it }

    private fun load(ctx: Context, res: Int, fallbackStyle: Int): Typeface = try {
        ctx.resources.getFont(res)
    } catch (e: Resources.NotFoundException) {
        Typeface.create(Typeface.SANS_SERIF, fallbackStyle)
    }
}
