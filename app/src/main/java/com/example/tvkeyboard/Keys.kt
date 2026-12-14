package com.example.tvkeyboard

/** Special key codes. Positive codes are plain characters. */
object Code {
    const val SPACE = 32
    const val SHIFT = -1
    const val DELETE = -2
    const val TO_NUMBERS = -3
    const val TO_LETTERS = -4
    const val TO_SYMBOLS = -5
    const val ENTER = -6
    const val GLOBE = -7
    const val SUGGESTION = -8
    const val SPACER = -9
}

enum class KeyStyle { LETTER, SPECIAL, ACTION, SUGGEST }
enum class KbLayout { LETTERS, NUMBERS, SYMBOLS }
enum class ShiftState { OFF, ONCE, LOCKED }
enum class FieldKind { TEXT, EMAIL, URL, NUMBER, PHONE, PASSWORD }

object KeyboardTheme {
    /**
     * true  = flat, uniform keys with no drop shadows (the iOS 26/27 opaque look).
     * false = classic iOS 18 look: darker Shift/123/Delete/Return keys and a shadow under every key.
     */
    const val FLAT = true
}

data class KeySpec(
    val label: String,
    val code: Int,
    val weight: Float = 1f,
    val style: KeyStyle = KeyStyle.LETTER,
    val iconRes: Int = 0,
    val repeatable: Boolean = false,
    val isLetter: Boolean = false,
) {
    val isSpacer: Boolean get() = code == Code.SPACER
}

data class KeyboardConfig(
    val field: FieldKind = FieldKind.TEXT,
    val enterLabel: String = "return",
    val enterIsAction: Boolean = false,
)

/** Key layouts. Every row's weights add up to 10 so rows line up like on iOS. */
object Layouts {

    private const val ROW_WEIGHT = 10f

    fun rows(layout: KbLayout, cfg: KeyboardConfig): List<List<KeySpec>> = when (layout) {
        KbLayout.LETTERS -> listOf(
            chars("qwertyuiop", letters = true),
            listOf(spacer(0.5f)) + chars("asdfghjkl", letters = true) + spacer(0.5f),
            listOf(shift()) + chars("zxcvbnm", letters = true) + delete(),
            bottom(layout, cfg),
        )

        KbLayout.NUMBERS -> listOf(
            chars("1234567890"),
            chars("-/:;()$&@\""),
            listOf(KeySpec("#+=", Code.TO_SYMBOLS, 1.5f, KeyStyle.SPECIAL)) +
                chars(".,?!'", weight = 1.4f) + delete(),
            bottom(layout, cfg),
        )

        KbLayout.SYMBOLS -> listOf(
            chars("[]{}#%^*+="),
            chars("_\\|~<>€£₱¥"),
            listOf(KeySpec("123", Code.TO_NUMBERS, 1.5f, KeyStyle.SPECIAL)) +
                chars(".,?!'", weight = 1.4f) + delete(),
            bottom(layout, cfg),
        )
    }

    private fun chars(s: String, letters: Boolean = false, weight: Float = 1f): List<KeySpec> =
        s.map { KeySpec(it.toString(), it.code, weight, isLetter = letters) }

    private fun spacer(weight: Float) = KeySpec("", Code.SPACER, weight)

    private fun shift() = KeySpec("", Code.SHIFT, 1.5f, KeyStyle.SPECIAL, R.drawable.ic_shift)

    private fun delete() =
        KeySpec("", Code.DELETE, 1.5f, KeyStyle.SPECIAL, R.drawable.ic_delete, repeatable = true)

    private fun bottom(layout: KbLayout, cfg: KeyboardConfig): List<KeySpec> {
        val toggle = if (layout == KbLayout.LETTERS) {
            KeySpec("123", Code.TO_NUMBERS, 1.4f, KeyStyle.SPECIAL)
        } else {
            KeySpec("ABC", Code.TO_LETTERS, 1.4f, KeyStyle.SPECIAL)
        }
        val lead = mutableListOf(
            toggle,
            KeySpec("", Code.GLOBE, 1f, KeyStyle.SPECIAL, R.drawable.ic_globe),
        )
        val tail = mutableListOf<KeySpec>()

        // Email and URL fields get the keys people need most, like iOS does.
        when (cfg.field) {
            FieldKind.EMAIL -> {
                lead += KeySpec("@", '@'.code)
                tail += KeySpec(".", '.'.code)
            }
            FieldKind.URL -> {
                lead += KeySpec("/", '/'.code)
                tail += KeySpec(".", '.'.code)
            }
            else -> Unit
        }

        tail += KeySpec(
            cfg.enterLabel,
            Code.ENTER,
            2f,
            if (cfg.enterIsAction) KeyStyle.ACTION else KeyStyle.SPECIAL,
        )

        val spaceWeight = ROW_WEIGHT - (lead + tail).sumOf { it.weight.toDouble() }.toFloat()
        return lead + KeySpec("space", Code.SPACE, spaceWeight) + tail
    }
}
