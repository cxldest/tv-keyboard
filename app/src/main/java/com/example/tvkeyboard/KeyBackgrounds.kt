package com.example.tvkeyboard

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity

/** Liquid-glass backgrounds: translucent gradients with a thin bright edge. */
object KeyBackgrounds {

    fun textColor(ctx: Context, style: KeyStyle): Int =
        ctx.getColor(if (style == KeyStyle.ACTION) R.color.key_action_text else R.color.key_text)

    /** Full-width dark glass panel with a soft highlight line along its top edge. */
    fun panel(ctx: Context, dim: Dim): Drawable {
        val base = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(ctx.getColor(R.color.kb_panel_top), ctx.getColor(R.color.kb_panel_bottom)),
        )
        val edge = GradientDrawable().apply { setColor(ctx.getColor(R.color.kb_panel_edge)) }
        return LayerDrawable(arrayOf(base, edge)).apply {
            setLayerGravity(1, Gravity.TOP)
            setLayerHeight(1, dim.px(1.5f))
        }
    }

    fun create(ctx: Context, dim: Dim, style: KeyStyle): Drawable {
        val radius = dim.pxF(14f)
        val edgePx = dim.px(1.2f)
        val ringPx = dim.px(3f)
        fun c(res: Int) = ctx.getColor(res)

        fun glass(top: Int, bottom: Int, stroke: Int, strokePx: Int) =
            GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, bottom)).apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = radius
                setStroke(strokePx, stroke)
            }

        val normal: Drawable
        val pressed: Drawable
        val selected: Drawable
        val ring = c(R.color.key_focus_ring)

        when (style) {
            KeyStyle.LETTER, KeyStyle.SPECIAL -> {
                normal = if (style == KeyStyle.LETTER) {
                    glass(c(R.color.key_top), c(R.color.key_bottom), c(R.color.key_edge), edgePx)
                } else {
                    glass(c(R.color.key_special_top), c(R.color.key_special_bottom), c(R.color.key_edge), edgePx)
                }
                pressed = glass(c(R.color.key_pressed_top), c(R.color.key_pressed_bottom), ring, edgePx)
                selected = glass(c(R.color.key_sel_top), c(R.color.key_sel_bottom), ring, ringPx)
            }
            KeyStyle.ACTION -> {
                normal = glass(c(R.color.key_action_top), c(R.color.key_action_bottom), c(R.color.key_edge), edgePx)
                pressed = glass(c(R.color.key_action_bottom), c(R.color.key_action_bottom), ring, edgePx)
                selected = glass(c(R.color.key_action_top), c(R.color.key_action_bottom), ring, ringPx)
            }
            KeyStyle.SUGGEST -> {
                normal = glass(Color.TRANSPARENT, Color.TRANSPARENT, Color.TRANSPARENT, 0)
                pressed = glass(c(R.color.key_pressed_top), c(R.color.key_pressed_bottom), Color.TRANSPARENT, 0)
                selected = glass(c(R.color.key_sel_top), c(R.color.key_sel_bottom), ring, ringPx)
            }
        }

        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
            addState(intArrayOf(android.R.attr.state_selected), selected)
            addState(intArrayOf(), normal)
        }
    }
}
