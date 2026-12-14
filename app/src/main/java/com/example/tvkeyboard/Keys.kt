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
    const val EMOJI = -10
    const val TO_EMOJI = -11
    const val CAT_BASE = -30 // emoji category tabs: CAT_BASE - index

    fun cat(index: Int) = CAT_BASE - index
    fun isCat(code: Int) = code <= CAT_BASE && code > CAT_BASE - 20
    fun catIndex(code: Int) = CAT_BASE - code
}

enum class KeyStyle { LETTER, SPECIAL, ACTION, SUGGEST }
enum class KbLayout { LETTERS, NUMBERS, SYMBOLS, EMOJI }
enum class ShiftState { OFF, ONCE, LOCKED }
enum class FieldKind { TEXT, EMAIL, URL, NUMBER, PHONE, PASSWORD }

data class KeySpec(
    val label: String,
    val code: Int,
    val weight: Float = 1f,
    val style: KeyStyle = KeyStyle.LETTER,
    val iconRes: Int = 0,
    val repeatable: Boolean = false,
    val isLetter: Boolean = false,
    /** Typed instead of [label] when the key is held (the small hint in the corner). */
    val alt: String? = null,
) {
    val isSpacer: Boolean get() = code == Code.SPACER
}

data class KeyboardConfig(
    val field: FieldKind = FieldKind.TEXT,
    val enterLabel: String = "return",
    val enterIsAction: Boolean = false,
    val emojiCategory: Int = 0,
)

object EmojiData {
    /** Icons shown on the category tabs. */
    val icons = listOf("😀", "👍", "\u2764\uFE0F", "🐶", "🍔", "⚽", "📺")

    private val raw = listOf(
        "😀 😃 😄 😁 😆 😅 😂 🤣 😊 😇 🙂 😉 😍 🥰 😘 😋 😛 😜 🤪 😎 🤩 🥳 😏 😒 😞 😢 😭 😡 🤔 😴",
        "👍 👎 👌 \u270C\uFE0F 🤞 🤟 🤘 🤙 👈 👉 👆 👇 👋 ✋ 🖖 👏 🙌 🤝 🙏 💪 👀 👅 👄 🧠 👶 👦 👧 👨 👩 👴",
        "\u2764\uFE0F 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 💕 💞 💓 💗 💖 💘 💝 🔥 ✨ ⭐ 🌟 💫 🎉 🎊 🎁 🎂 🎈 🎵 🎶 💯",
        "🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🐔 🐧 🐦 🦆 🦅 🦉 🐺 🐴 🦄 🐝 🦋 🐢 🐍 🐙 🐬",
        "🍎 🍌 🍇 🍓 🍉 🍑 🍍 🥭 🥑 🍅 🌽 🥕 🍞 🧀 🍳 🥓 🍔 🍟 🍕 🌭 🌮 🍣 🍜 🍩 🍪 🍰 🍫 🍿 ☕ 🍺",
        "⚽ 🏀 🏈 ⚾ 🎾 🏐 🏉 🎱 🏓 🏸 🥊 🎮 🎯 🎲 🎬 🎤 🎧 🎸 🎹 🥁 🎨 🏆 🥇 🏁 🚗 🚀 🏠 ⚡ 🌈 \u2600\uFE0F",
        "📺 📱 💻 🔋 💡 📷 📹 📞 🔔 🔍 🔒 🔑 📌 📎 📝 📚 📅 ⏰ 💰 💳 🛒 🔧 📦 ✅ ❌ ❗ ❓ 💬 💤 🚫",
    )

    /** 30 emoji per category = 3 rows of 10. */
    val pages: List<List<String>> = raw.map { page -> page.split(" ").filter { it.isNotEmpty() } }
}

/** Key layouts. Every row's weights add up to 10 so rows line up. */
object Layouts {

    private const val ROW_WEIGHT = 10f

    fun rows(layout: KbLayout, cfg: KeyboardConfig): List<List<KeySpec>> = when (layout) {
        KbLayout.LETTERS -> listOf(
            // Hold a top-row letter to type its number.
            chars("qwertyuiop", letters = true, alts = "1234567890"),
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

        KbLayout.EMOJI -> {
            val page = EmojiData.pages[cfg.emojiCategory.coerceIn(0, EmojiData.pages.lastIndex)]
            page.chunked(10).map { row -> row.map { KeySpec(it, Code.EMOJI) } } + listOf(emojiBottom(cfg))
        }
    }

    private fun chars(
        s: String,
        letters: Boolean = false,
        weight: Float = 1f,
        alts: String? = null,
    ): List<KeySpec> = s.mapIndexed { i, c ->
        KeySpec(c.toString(), c.code, weight, isLetter = letters, alt = alts?.getOrNull(i)?.toString())
    }

    private fun spacer(weight: Float) = KeySpec("", Code.SPACER, weight)

    private fun shift() = KeySpec("", Code.SHIFT, 1.5f, KeyStyle.SPECIAL, R.drawable.ic_shift)

    private fun delete() =
        KeySpec("", Code.DELETE, 1.5f, KeyStyle.SPECIAL, R.drawable.ic_delete, repeatable = true)

    private fun emojiBottom(cfg: KeyboardConfig): List<KeySpec> {
        val tabs = EmojiData.icons.mapIndexed { i, icon ->
            val active = i == cfg.emojiCategory
            KeySpec(icon, Code.cat(i), 1f, if (active) KeyStyle.ACTION else KeyStyle.SPECIAL)
        }
        return listOf(KeySpec("ABC", Code.TO_LETTERS, 1.5f, KeyStyle.SPECIAL)) + tabs + delete()
    }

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

        if (cfg.field == FieldKind.TEXT) {
            lead += KeySpec("😊", Code.TO_EMOJI, 1f, KeyStyle.SPECIAL)
        }

        // Email and URL fields get the keys people need most.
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
