package com.example.tvkeyboard

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable

/** Builds the solid (opaque) key and panel backgrounds from the color resources. */
object KeyBackgrounds {

    private class Palette(val normal: Int, val pressed: Int, val selected: Int, val ring: Int)

    fun textColor(ctx: Context, style: KeyStyle): Int =
        ctx.getColor(if (style == KeyStyle.ACTION) R.color.key_action_text else R.color.key_text)

    fun panel(ctx: Context): Drawable {
        val d = ctx.resources.displayMetrics.density
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 22f * d
            setColor(ctx.getColor(R.color.kb_panel))
            setStroke(maxOf(1, d.toInt()), ctx.getColor(R.color.kb_panel_edge))
        }
    }

    fun create(ctx: Context, style: KeyStyle): Drawable {
        val d = ctx.resources.displayMetrics.density
        val radius = 10f * d
        val flat = KeyboardTheme.FLAT
        val shadowPx = if (flat || style == KeyStyle.SUGGEST) 0 else maxOf(1, (1.5f * d).toInt())
        val ringPx = maxOf(2, (2.5f * d).toInt())

        fun color(res: Int) = ctx.getColor(res)

        val letter = Palette(
            color(R.color.key_letter),
            color(R.color.key_letter_pressed),
            color(R.color.key_letter),
            color(R.color.key_focus_ring),
        )
        val p = when (style) {
            KeyStyle.LETTER -> letter
            KeyStyle.SPECIAL -> if (flat) {
                letter
            } else {
                Palette(
                    color(R.color.key_special),
                    color(R.color.key_special_pressed),
                    color(R.color.key_special),
                    color(R.color.key_focus_ring),
                )
            }
            KeyStyle.ACTION -> Palette(
                color(R.color.key_action),
                color(R.color.key_action_pressed),
                color(R.color.key_action),
                color(R.color.key_action_ring),
            )
            KeyStyle.SUGGEST -> Palette(
                Color.TRANSPARENT,
                color(R.color.key_letter_pressed),
                color(R.color.key_letter),
                color(R.color.key_focus_ring),
            )
        }

        fun rounded(fill: Int) = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(fill)
        }

        fun layer(face: Int, withRing: Boolean): Drawable {
            val parts = ArrayList<Drawable>()
            if (shadowPx > 0) parts.add(rounded(color(R.color.key_shadow)))
            parts.add(rounded(face))
            if (withRing) {
                parts.add(GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = radius
                    setColor(Color.TRANSPARENT)
                    setStroke(ringPx, p.ring)
                })
            }
            val ld = LayerDrawable(parts.toTypedArray())
            if (shadowPx > 0) ld.setLayerInset(1, 0, 0, 0, shadowPx)
            return ld
        }

        return StateListDrawable().apply {
            addState(
                intArrayOf(android.R.attr.state_pressed, android.R.attr.state_selected),
                layer(p.pressed, true),
            )
            addState(intArrayOf(android.R.attr.state_pressed), layer(p.pressed, false))
            addState(intArrayOf(android.R.attr.state_selected), layer(p.selected, true))
            addState(intArrayOf(), layer(p.normal, false))
        }
    }
}
