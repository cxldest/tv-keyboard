package com.example.tvkeyboard

import android.content.Context
import android.content.SharedPreferences
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Offline word suggestions: ranked completions, next-word prediction, typo fixes, missing
 * apostrophes, emoji for common words, and learning from what the person types.
 * Learned words stay on the device (private SharedPreferences) and are never learned
 * from password, email, URL or number fields.
 */
object WordPredictor {

    private var prefs: SharedPreferences? = null
    private val learnedUni = HashMap<String, Int>()
    private val learnedBi = HashMap<String, HashMap<String, Int>>() // previous word -> next word -> count

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("predictor", Context.MODE_PRIVATE)
        prefs = p
        for ((key, value) in p.all) {
            val n = value as? Int ?: continue
            if (key.startsWith("u:")) {
                learnedUni[key.substring(2)] = n
            } else if (key.startsWith("b:")) {
                val parts = key.substring(2).split(' ')
                if (parts.size == 2) learnedBi.getOrPut(parts[0]) { HashMap() }[parts[1]] = n
            }
        }
    }

    // region public API

    /**
     * What the prediction bar should show. With a word being typed: the word itself first, then
     * fixes and completions, with an emoji last when one fits. With no word: likely next words.
     */
    fun suggestions(current: String, prev: String, slots: Int): List<String> {
        val prevLower = prev.lowercase()
        if (current.isEmpty()) return nextWords(prevLower, slots)

        val lower = current.lowercase().replace('’', '\'')
        val emoji = EMOJI_FOR[lower]
        val wordSlots = if (emoji != null) slots - 1 else slots

        val out = LinkedHashSet<String>()
        out.add(current)
        CONTRACTIONS[lower]?.let { out.add(it) }
        for (w in completions(current, lower, prevLower)) {
            if (out.size >= wordSlots) break
            out.add(w)
        }
        if (out.size < wordSlots) {
            for (w in typoFixes(current, lower)) {
                if (out.size >= wordSlots) break
                out.add(w)
            }
        }
        val list = out.take(wordSlots).toMutableList()
        if (emoji != null) list.add(emoji)
        return list
    }

    /** Remembers a finished word (and which word came before it). */
    fun learn(word: String, prev: String) {
        val p = prefs ?: return
        val w = word.lowercase().replace('’', '\'')
        if (w.length < 2 || w.length > 24 || !w.all { it.isLetter() || it == '\'' }) return

        val edit = p.edit()
        val count = (learnedUni[w] ?: 0) + 1
        learnedUni[w] = count
        edit.putInt("u:$w", count)

        val pl = prev.lowercase().replace('’', '\'')
        if (pl.isNotEmpty()) {
            val map = learnedBi.getOrPut(pl) { HashMap() }
            val n = (map[w] ?: 0) + 1
            map[w] = n
            edit.putInt("b:$pl $w", n)
        }
        edit.apply()
        if (learnedUni.size > 3000) prune()
    }

    // endregion

    // region ranking

    private fun freqScore(lower: String): Int {
        val r = rank[lower] ?: return 0
        return 100 - r * 100 / base.size
    }

    private fun bigramScore(prev: String, word: String): Int {
        if (prev.isEmpty()) return 0
        val learned = learnedBi[prev]?.get(word)
        if (learned != null) return 40 + min(learned, 10) * 6
        return if (BIGRAMS[prev]?.contains(word) == true) 40 else 0
    }

    private fun completions(typed: String, lower: String, prev: String): List<String> {
        val scored = HashMap<String, Int>()
        for (w in baseLower) {
            if (w.length > lower.length && w.startsWith(lower)) scored[w] = freqScore(w)
        }
        for ((w, n) in learnedUni) {
            if (w.length > lower.length && w.startsWith(lower)) {
                scored[w] = (scored[w] ?: 0) + 60 + min(n, 20) * 6
            }
        }
        for (w in scored.keys.toList()) scored[w] = scored.getValue(w) + bigramScore(prev, w)
        return scored.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key.length })
            .map { display(it.key, typed) }
    }

    /** Words one edit away from [lower]: a wrong, missing, extra or swapped letter. */
    private fun typoFixes(typed: String, lower: String): List<String> {
        if (lower.length < 3) return emptyList()
        val scored = HashMap<String, Int>()
        for (w in baseLower) {
            if (abs(w.length - lower.length) <= 1 && within1(lower, w)) scored[w] = freqScore(w)
        }
        for ((w, n) in learnedUni) {
            if (abs(w.length - lower.length) <= 1 && within1(lower, w)) {
                scored[w] = (scored[w] ?: 0) + 40 + min(n, 20) * 4
            }
        }
        return scored.entries.sortedByDescending { it.value }.take(3).map { display(it.key, typed) }
    }

    private fun nextWords(prev: String, slots: Int): List<String> {
        val emoji = EMOJI_FOR[prev]
        val wordSlots = if (emoji != null) slots - 1 else slots
        val out = LinkedHashSet<String>()
        if (prev.isEmpty()) {
            out.addAll(STARTERS)
        } else {
            learnedBi[prev]?.entries?.sortedByDescending { it.value }?.forEach { out.add(it.key) }
            BIGRAMS[prev]?.let { out.addAll(it) }
        }
        for (w in FILLERS) if (out.size < wordSlots) out.add(w)
        val list = out.take(wordSlots).toMutableList()
        if (emoji != null) list.add(emoji)
        return list
    }

    /** Words like "I" and "I'm" keep their capital; the rest follows the case the person typed. */
    private fun display(lower: String, typed: String): String {
        val canonical = canon[lower]
        if (canonical != null && canonical.any { it.isUpperCase() }) return canonical
        val letters = typed.filter { it.isLetter() }
        return when {
            letters.length > 1 && letters.all { it.isUpperCase() } -> lower.uppercase()
            typed.isNotEmpty() && typed[0].isUpperCase() -> lower.replaceFirstChar { it.uppercase() }
            else -> lower
        }
    }

    private fun within1(a: String, b: String): Boolean {
        if (a == b) return false
        val la = a.length
        val lb = b.length
        if (abs(la - lb) > 1) return false
        if (la == lb) {
            var i = 0
            while (i < la && a[i] == b[i]) i++
            if (i == la) return false
            if (a.regionMatches(i + 1, b, i + 1, la - i - 1)) return true // one wrong letter
            return i + 1 < la && a[i] == b[i + 1] && a[i + 1] == b[i] &&
                a.regionMatches(i + 2, b, i + 2, la - i - 2) // two swapped letters
        }
        val s = if (la < lb) a else b
        val l = if (la < lb) b else a
        var i = 0
        while (i < s.length && s[i] == l[i]) i++
        return s.regionMatches(i, l, i + 1, s.length - i) // one missing / extra letter
    }

    private fun prune() {
        val p = prefs ?: return
        val edit = p.edit()
        val uni = learnedUni.entries.iterator()
        while (uni.hasNext()) {
            val e = uni.next()
            if (e.value <= 1) {
                edit.remove("u:${e.key}")
                uni.remove()
            }
        }
        for ((prev, map) in learnedBi) {
            val it = map.entries.iterator()
            while (it.hasNext()) {
                val e = it.next()
                if (e.value <= 1) {
                    edit.remove("b:$prev ${e.key}")
                    it.remove()
                }
            }
        }
        edit.apply()
    }

    // endregion

    // region data

    private val STARTERS = listOf("I", "The", "What", "How", "Hello")
    private val FILLERS = listOf("the", "to", "and", "a", "of")

    private val CONTRACTIONS = mapOf(
        "dont" to "don't", "cant" to "can't", "wont" to "won't", "im" to "I'm", "ive" to "I've",
        "isnt" to "isn't", "arent" to "aren't", "doesnt" to "doesn't", "didnt" to "didn't",
        "wasnt" to "wasn't", "werent" to "weren't", "couldnt" to "couldn't",
        "shouldnt" to "shouldn't", "wouldnt" to "wouldn't", "havent" to "haven't",
        "hasnt" to "hasn't", "thats" to "that's", "whats" to "what's", "lets" to "let's",
        "youre" to "you're", "theyre" to "they're", "theres" to "there's", "heres" to "here's",
    )

    private val BIGRAMS = mapOf(
        "i" to listOf("am", "think", "love", "don't", "was", "have", "will", "want"),
        "i'm" to listOf("not", "going", "so", "sorry", "just", "a"),
        "you" to listOf("can", "are", "know", "have", "want", "need", "should"),
        "the" to listOf("best", "first", "same", "most", "new", "next", "last"),
        "to" to listOf("be", "the", "get", "see", "do", "watch", "go"),
        "how" to listOf("to", "are", "do", "much", "many", "about"),
        "what" to listOf("is", "are", "do", "about", "time", "happened"),
        "where" to listOf("is", "are", "can", "do"),
        "can" to listOf("you", "i", "we", "not"),
        "do" to listOf("you", "not", "i", "we"),
        "it" to listOf("is", "was", "will", "to"),
        "is" to listOf("it", "the", "there", "this", "not"),
        "this" to listOf("is", "will", "one", "week", "morning"),
        "good" to listOf("morning", "night", "evening", "luck", "job"),
        "thank" to listOf("you", "god"),
        "thanks" to listOf("for", "a", "so"),
        "happy" to listOf("birthday", "new", "to", "with"),
        "see" to listOf("you", "the", "more", "all"),
        "watch" to listOf("movies", "netflix", "youtube", "the", "live", "free"),
        "play" to listOf("music", "video", "games", "the", "songs"),
        "open" to listOf("youtube", "netflix", "settings", "the", "app"),
        "search" to listOf("for", "movies", "music", "videos"),
        "best" to listOf("movies", "songs", "of", "way", "friend"),
        "new" to listOf("movies", "episodes", "season", "year", "songs"),
        "free" to listOf("movies", "to", "online", "download"),
        "wifi" to listOf("password", "network", "settings"),
        "tv" to listOf("shows", "series", "channels", "remote"),
    )

    private val EMOJI_FOR = mapOf(
        "love" to "\u2764\uFE0F", "happy" to "😊", "smile" to "😊", "sad" to "😢", "cry" to "😢",
        "lol" to "😂", "haha" to "😂", "funny" to "😂", "laugh" to "😂", "thanks" to "🙏",
        "thank" to "🙏", "please" to "🙏", "yes" to "👍", "ok" to "👍", "okay" to "👍",
        "good" to "👍", "great" to "👍", "no" to "👎", "cool" to "😎", "fire" to "🔥",
        "music" to "🎵", "movie" to "🎬", "movies" to "🎬", "tv" to "📺", "pizza" to "🍕",
        "food" to "🍔", "coffee" to "☕", "birthday" to "🎂", "party" to "🎉",
        "congratulations" to "🎉", "sleep" to "😴", "tired" to "😴", "angry" to "😠",
        "sorry" to "😔", "hello" to "👋", "hi" to "👋", "hey" to "👋", "bye" to "👋",
        "star" to "⭐", "game" to "🎮", "home" to "🏠", "car" to "🚗", "money" to "💰",
        "kiss" to "😘", "wow" to "😮", "dog" to "🐶", "cat" to "🐱",
    )

    /** Roughly ordered from most to least common, with TV-related words at the end. */
    private val RAW = """
        the be to of and a in that have I it for not on with he as you do at this but his by from
        they we say her she or an will my one all would there their what so up out if about who get
        which go me when make can like time no just him know take people into year your good some
        could them see other than then now look only come its over think also back after use two how
        our work first well way even new want because any these give day most us is are was were
        been has had did said each tell does set three need home hand high keep let begin seem help
        show hear play run move live believe hold bring happen write provide sit stand lose pay meet
        include continue learn change watch follow stop create speak read allow add spend grow open
        walk win offer remember love consider appear buy wait serve send expect build stay fall cut
        reach remain suggest raise pass sell require report decide pull please thanks thank hello
        hey sorry yes okay welcome don't can't won't I'm I'll I've I'd it's that's there's what's
        let's you're they're we're isn't doesn't didn't wasn't couldn't shouldn't wouldn't aren't
        haven't hasn't weren't here's where why while without within whether still should really
        right place problem much many never next off old own same something someone everything
        anything nothing before between both through during every great little long again against
        almost already always another around away being below better big call came care city close
        country course different done down early end enough ever example face family far feel few
        find found friend girl given going gone got group guess happy hard head house idea important
        information job kind large last late left life line made man might mind money month mother
        name near night number often once order part person point possible power present put
        question quite rather real room school side small start state story street system talk team
        things thought together told took town try turn under until upon used very voice water week
        whole woman word world young able above across act actually afraid agree ahead air alone
        along among answer anyone anyway area ask asked baby bad bag bed best birthday black blue
        body book both boy break brother brought busy car carry case catch cause child children
        class clean clear cold color company country dad dark dead dear died dinner doing door
        draw dream drink drive eat eight enjoy evening everyone eye fast father feeling fight fine
        fire five fix food foot forget forward four free fun future game gave glad gold ground
        guy half hair happened hate heart heavy hello hit hope hot hour human hurt inside instead
        itself join keep kid king knew known land laugh lead least leave less letter light list
        listen lot low lunch mean mom morning mouth movie music near nice nobody noise note
        office oh ok online outside page paper party past phone picture plan pretty probably
        public quick quiet ready reason rest road rock run sad safe saw school second sense seven
        short sign sing six sleep slow smile snow song soon sound space special spent star step
        stuff summer sun sure surprise table taken tea ten test thank thing thinking though thought
        tired today tonight tomorrow top touch tree true trust truth tv twenty type understand
        usually video visit wake wall war warm wash wedding wear weather wife wind window winter
        wish woke won wonder wonderful worry worse worth wrong yeah yesterday yet
        series episode season netflix youtube prime music search settings password username email
        wifi network channel remote volume screen app apps games news sports live trending
        recommended comedy action drama horror kids documentary anime cartoon english subtitles
        trailer download install update account login profile pause subscribe disney hotstar
        spotify bluetooth hdmi browser google chrome photos camera language keyboard display sound
        brightness resolution restart reset storage version
    """.trimIndent().split(Regex("\\s+")).filter { it.isNotEmpty() }

    private val base: List<String> = RAW.distinct()
    private val baseLower: List<String> = base.map { it.lowercase() }.distinct()
    private val rank: Map<String, Int> = HashMap<String, Int>().also { m ->
        base.forEachIndexed { i, w -> m.putIfAbsent(w.lowercase(), i) }
    }
    private val canon: Map<String, String> = base.associateBy { it.lowercase() }

    // endregion
}
