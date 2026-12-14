package com.example.tvkeyboard

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** Helper screen: enable the keyboard, switch to it, and try it in a text box. */
class SetupActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
        val maxWidth = minOf(resources.displayMetrics.widthPixels - dp(96), dp(720))

        val title = TextView(this).apply {
            text = getString(R.string.app_name)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val intro = TextView(this).apply {
            text = "Use the remote to move between the keys and press OK to type. " +
                "Back hides the keyboard.\n\n" +
                "1. Enable the keyboard.\n" +
                "2. Switch to it.\n" +
                "3. Click the box below to try it."
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setLineSpacing(0f, 1.15f)
        }
        val enable = Button(this).apply {
            text = "1  Enable keyboard"
            setOnClickListener { openKeyboardSettings() }
        }
        val choose = Button(this).apply {
            text = "2  Switch to this keyboard"
            setOnClickListener {
                (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
            }
        }
        val tryIt = EditText(this).apply {
            hint = "3  Try it here"
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_DONE
        }

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(title)
            addView(intro, LinearLayout.LayoutParams(maxWidth, wrap).apply { topMargin = dp(12) })
            addView(enable, LinearLayout.LayoutParams(maxWidth, wrap).apply { topMargin = dp(24) })
            addView(choose, LinearLayout.LayoutParams(maxWidth, wrap).apply { topMargin = dp(8) })
            addView(tryIt, LinearLayout.LayoutParams(maxWidth, wrap).apply { topMargin = dp(16) })
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(
                column,
                FrameLayout.LayoutParams(wrap, wrap, Gravity.CENTER),
            )
        }
        setContentView(scroll)
    }

    private fun openKeyboardSettings() {
        try {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(
                this,
                "Open Settings > Device Preferences > Keyboard > Manage keyboards",
                Toast.LENGTH_LONG,
            ).show()
        }
    }
}
