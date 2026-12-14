package com.example.tvkeyboard

/** A tiny built-in word list for the prediction bar. Ordered roughly by how common each word is. */
object WordPredictor {

    /** Shown in the bar when there is no word being typed. */
    val starters = listOf("I", "The", "I'm")

    private val words: List<String> = """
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
        let's you're they're we're isn't doesn't didn't wasn't couldn't shouldn't wouldn't
        where why while without within whether which still should really right place problem
        movie movies series episode season netflix youtube prime video music search settings
        password username email wifi network channel remote volume screen app apps game games news
        weather sports live free best top popular trending recommended comedy action drama horror
        family kids documentary anime cartoon english today tomorrow tonight morning evening night
        week weekend before between both through during every great little long many much never
        next off old own same she's he's something someone everything anything nothing little
    """.trimIndent().split(Regex("\\s+")).filter { it.isNotEmpty() }.distinct()

    /** Up to [max] completions for [prefix], using the same capitalization the person typed. */
    fun complete(prefix: String, max: Int = 2): List<String> {
        if (prefix.isEmpty()) return emptyList()
        val lower = prefix.lowercase()
        val out = ArrayList<String>()
        for (word in words) {
            if (word.length > lower.length && word.lowercase().startsWith(lower)) {
                out.add(matchCase(prefix, word))
                if (out.size == max) break
            }
        }
        return out
    }

    private fun matchCase(prefix: String, word: String): String {
        val letters = prefix.filter { it.isLetter() }
        return when {
            letters.length > 1 && letters.all { it.isUpperCase() } -> word.uppercase()
            prefix[0].isUpperCase() -> word.replaceFirstChar { it.uppercase() }
            else -> word
        }
    }
}
