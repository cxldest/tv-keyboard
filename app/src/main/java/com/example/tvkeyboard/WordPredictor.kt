package com.example.tvkeyboard

/**
 * A small built-in word list for the prediction bar. Earlier words win, so the lists are ordered
 * roughly by how common each word is: core English first, then device and TV words (this is a
 * TV keyboard, so "dis" should offer Disney), then the long tail of everyday words.
 */
object WordPredictor {

    /** Shown in the bar at the start of a sentence, and as filler when there is nothing better. */
    val starters = listOf("I", "The", "I'm")

    private const val CORE = """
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
        aren't haven't hasn't hadn't weren't mustn't needn't who's how's here's where's she'll he'll
        we'll they'll you'll you've we've they've you'd we'd they'd he'd she'd
        where why while without within whether which still should really right place problem
        before between both through during every great little long many much never
        next off old own same she's he's something someone everything anything nothing
        app best email free game games morning night today top
    """

    private const val MORE = """
        able above across act actually afraid again against age ago agree air almost alone along
        already always among amount animal another answer anyone anyway apart area arm around arrive
        art ask asked away baby bad bag ball bank bar base beautiful bed behind better big bit black
        blue board boat body book born boy break breakfast bright brother busy call called car card
        care carry case catch cause center certain chair chance check child children choose city
        class clean clear close coffee cold college color company computer cook cool copy correct
        cost couple course cover crazy cross cry dance dark date daughter dead dear death deep
        different dinner direction doctor dog door double down draw dream dress drink drive drop
        early earth east easy eat else end enjoy enough enter entire especially event ever everybody
        everyone exactly example excited excuse eye face fact fair far fast father fear feel feeling
        felt few field fight figure fill final find fine finger finish fire fish five floor fly food
        foot force forget form forward found four friend front full fun funny future garden gave
        general girl glad glass gold gone grand green ground group guess guy hair half happy hard
        hat hate head heard heart heavy held here hide hill history hit hope horse hospital hot hotel
        hour house however huge human hundred hurry husband idea imagine important inside instead
        interest interesting iron issue job join joke juice jump kept kid kind kitchen knew
        knock land language large last late laugh law lay lead least leave left leg less letter lie
        life light line list listen lock lonely longer lost lot loud low lucky lunch machine mad mail
        main major man map mark market marry matter maybe mean means member men mention message
        middle might mile milk mind mine minute miss mistake mom moment money month moon mother
        mountain mouth movie mr mrs music must name nation near nearly neck needed neither nervous
        nice nobody noise none normal north nose note notice number ocean often oh oil once online
        order ordinary outside paint pair paper parent park part party past path peace pen perfect
        perhaps person phone pick picture piece plan plane plant plate pocket point police poor
        possible power pretty price probably project proud public push put question quick quickly
        quiet quite race rain rather ready real reason recently red rest return rich ride ring rise
        river road rock room round rule sad safe sat save scared school sea second secret seen sense
        sentence serious seven several shall share sharp shoe shop short shot shoulder shout shut
        sick side sign silent silver simple since single sister six size skin sky sleep slow small
        smile smoke snow soft soldier somebody somehow sometimes son song soon sort sound south
        space special speed spot spring square star start state station step stone store story
        straight strange street strong student study stuff such suddenly summer sun sure surprise
        table tall taught tea teach teacher team tear ten terrible test theirs themselves thick thin
        thing third those though thought thousand throw ticket tie tight tired together told tonight
        tool tooth total touch toward town toy trade train travel tree trip trouble truck true trust
        truth try turn twenty twice type uncle under understand unless until upon upstairs used
        useful usually vacation village visit voice wake wall war warm wash water wear wedding
        weight west wet whatever whole whose wide wife wild window wine winter wish woman wonder
        wonderful wood word world worry worse worst worth wrong yard yellow yesterday yet young
        yourself zero
        absolutely accept accident actor address admit advice afternoon airport alive amazing
        angry annoying apartment apologize appointment argue arrange attention available awake
        awesome bathroom beach beer bicycle birthday bored borrow bottle brain bread bridge
        brilliant brown brush buddy business butter button cake calm camp careful careless
        cheap cheese chicken chocolate church clothes cloud club coat comfortable complete confused
        conversation count country cousin cream culture curious customer daily danger decision
        delicious describe design dessert detail dirty discuss disease dollar downtown dry earlier
        education either elephant empty engine enormous equal escape evening exam exercise exciting
        expensive experience explain extra fabulous fail family famous farm fashion fault
        favorite festival fever finally flower focus forest forgive fresh fridge friendly
        frightened furniture gift giant goodbye grandfather grandmother grass guitar gym habit
        handsome hang hardly health healthy helpful holiday honest hungry hurt ice impossible
        independent information introduce invite island jacket jealous journey kingdom
        knowledge lady lazy leader lemon lesson library lift lightning lovely luck magic manager
        marriage meal medicine meeting memory mirror modern museum nature neighbor newspaper
        nowhere nurse office officer orange outdoors painting pants parents passport patient
        pencil perfectly photograph pillow pilot pizza planet pleasant pleasure politics pool popular
        position positive potato practice prepare present president pressure prison prize
        promise protect purple purpose quarter queen quietly rabbit radio realize receive recipe
        record relax relationship remind repeat reply research respect restaurant result review
        rice rough sandwich satisfied scary schedule science scream season seat seriously
        service shape shirt shower shy silly sing situation skirt smart smell soup spider
        sport stairs stomach storm stranger strength stress strict stupid subject success sugar
        suit supermarket surprised sweet swim system tablet taste taxi telephone temperature terrific
        theater thirsty thunder tidy tiny tomorrow tongue topic tourist towel traffic tradition
        trousers twin umbrella unhappy uniform universe unusual vegetable video view violin
        visitor vote waiter weak weather website week weekend whisper worried writer
        yogurt zoo
    """

    private const val DEVICE = """
        account active application apps assistant audio automatic backup battery
        bluetooth brightness browser cable camera cancel charge chat click
        clock code confirm connect connected connection contact control controller
        cursor customize data default delete device display done download edit enable exit
        favorites feedback file filter gallery guest guide input install internet keyboard
        link loading login logout manage microphone mode network notification notifications
        offline option options pair password pause photo photos playback
        playlist power preferences previous privacy profile quality recent refresh remote
        remove reset restart restore resume rewind screen screensaver scroll search
        security select settings setup shuffle signal skip software
        sound speaker storage subscribe subscription support switch sync
        timer touchpad unlock unmute update upgrade upload username version volume wallpaper
        wifi wireless
    """

    private const val TV = """
        Netflix YouTube Hulu Disney Peacock Paramount Prime Amazon Apple HBO Discovery
        Crunchyroll Twitch Spotify Pandora Roku Plex Tubi Pluto Vudu Sling Fubo Showtime Starz
        Britbox Funimation Shudder Vimeo Facebook Instagram TikTok Google Chrome Chromecast Android
        Samsung Sony Xbox PlayStation Nintendo Steam Twitter Reddit WhatsApp Zoom Skype
        TV television channel channels satellite antenna HDMI stream streaming
        movies series shows episode episodes seasons trailer trailers clip clips scene
        documentary documentaries comedy comedies drama dramas thriller thrillers romance romantic
        fantasy mystery crime adventure animation animated anime cartoon cartoons kids
        reality sitcom horror western musical biography superhero classic classics indie foreign
        action suspense supernatural zombie vampire detective spy heist
        sports football soccer basketball baseball hockey tennis golf cricket boxing wrestling
        racing Olympics highlights score scores league playoffs championship finals
        news business finance technology cooking recipes fitness workout yoga meditation
        relaxing asmr gaming gameplay tutorial lessons podcast podcasts songs album albums
        concert concerts karaoke lyrics soundtrack playlists remix acoustic instrumental
        subtitles subtitle captions dubbed english spanish french german italian japanese korean
        hindi chinese arabic portuguese russian turkish
        trending recommended featured latest newest upcoming premiere premieres finale
        binge marathon rewatch watchlist released award awards winner winners nominated
        oscar emmy grammy rated funniest scariest
        Marvel Batman Superman Spiderman Avengers Pixar Simpsons Friends Seinfeld Pokemon Naruto
        Minecraft Fortnite Mario Zelda Frozen Shrek Barbie Matrix Godzilla Jurassic Transformers
        Terminator Rocky Bond Hobbit Harry Potter Narnia Sesame Peppa Bluey Cocomelon Mickey
        Minnie Goofy Donald Pooh Simba Moana Encanto Coco Aladdin Mulan Tangled Zootopia
        Ratatouille
    """

    private val words: List<String> = (CORE + DEVICE + TV + MORE)
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }

    /** Words that tend to follow another word, shown while no word is being typed. */
    private val followers: Map<String, List<String>> = mapOf(
        "i" to listOf("am", "want", "think"),
        "i'm" to listOf("not", "going", "sure"),
        "i'll" to listOf("be", "see", "try"),
        "i've" to listOf("been", "got", "seen"),
        "you" to listOf("can", "are", "know"),
        "you're" to listOf("welcome", "right", "so"),
        "we" to listOf("can", "are", "need"),
        "they" to listOf("are", "have", "were"),
        "he" to listOf("is", "was", "said"),
        "she" to listOf("is", "was", "said"),
        "it" to listOf("is", "was", "will"),
        "it's" to listOf("a", "not", "time"),
        "that" to listOf("is", "was", "the"),
        "that's" to listOf("a", "great", "not"),
        "this" to listOf("is", "was", "one"),
        "the" to listOf("best", "same", "first"),
        "a" to listOf("lot", "little", "few"),
        "an" to listOf("amazing", "old", "interesting"),
        "to" to listOf("be", "do", "see"),
        "of" to listOf("the", "course", "my"),
        "in" to listOf("the", "a", "my"),
        "on" to listOf("the", "a", "my"),
        "for" to listOf("the", "a", "you"),
        "with" to listOf("the", "a", "you"),
        "and" to listOf("the", "I", "then"),
        "but" to listOf("I", "the", "it"),
        "or" to listOf("not", "maybe", "something"),
        "so" to listOf("much", "I", "many"),
        "if" to listOf("you", "I", "we"),
        "what" to listOf("is", "are", "do"),
        "what's" to listOf("up", "the", "on"),
        "where" to listOf("is", "are", "can"),
        "when" to listOf("I", "you", "we"),
        "why" to listOf("is", "are", "do"),
        "how" to listOf("to", "are", "much"),
        "who" to listOf("is", "are", "was"),
        "can" to listOf("you", "we", "I"),
        "can't" to listOf("wait", "believe", "find"),
        "could" to listOf("you", "be", "not"),
        "would" to listOf("you", "be", "like"),
        "will" to listOf("be", "you", "not"),
        "do" to listOf("you", "not", "we"),
        "don't" to listOf("know", "want", "have"),
        "does" to listOf("it", "he", "she"),
        "did" to listOf("you", "he", "not"),
        "is" to listOf("it", "there", "a"),
        "are" to listOf("you", "we", "they"),
        "was" to listOf("a", "the", "it"),
        "were" to listOf("you", "they", "not"),
        "be" to listOf("a", "there", "able"),
        "have" to listOf("a", "to", "been"),
        "has" to listOf("been", "a", "to"),
        "had" to listOf("a", "to", "been"),
        "not" to listOf("sure", "a", "the"),
        "no" to listOf("one", "problem", "way"),
        "yes" to listOf("please", "I", "we"),
        "please" to listOf("let", "send", "help"),
        "thank" to listOf("you"),
        "thanks" to listOf("for", "so", "a"),
        "hello" to listOf("there", "how", "everyone"),
        "hi" to listOf("there", "how", "everyone"),
        "hey" to listOf("there", "how", "can"),
        "good" to listOf("morning", "night", "luck"),
        "let" to listOf("me", "us", "it"),
        "let's" to listOf("go", "see", "watch"),
        "just" to listOf("a", "the", "wanted"),
        "want" to listOf("to", "a", "some"),
        "need" to listOf("to", "a", "help"),
        "like" to listOf("a", "to", "the"),
        "love" to listOf("you", "it", "this"),
        "see" to listOf("you", "the", "what"),
        "look" to listOf("at", "like", "for"),
        "watch" to listOf("the", "a", "it"),
        "play" to listOf("the", "some", "a"),
        "open" to listOf("the", "a", "it"),
        "search" to listOf("for", "the", "a"),
        "go" to listOf("to", "back", "ahead"),
        "going" to listOf("to", "on", "back"),
        "get" to listOf("the", "a", "it"),
        "make" to listOf("sure", "a", "it"),
        "take" to listOf("a", "me", "the"),
        "turn" to listOf("on", "off", "up"),
        "volume" to listOf("up", "down", "control"),
        "my" to listOf("favorite", "name", "friend"),
        "your" to listOf("favorite", "name", "own"),
        "our" to listOf("new", "own", "best"),
        "their" to listOf("own", "new", "favorite"),
        "there" to listOf("is", "are", "was"),
        "here" to listOf("is", "are", "we"),
        "very" to listOf("much", "good", "well"),
        "really" to listOf("good", "want", "like"),
        "also" to listOf("have", "like", "the"),
        "then" to listOf("I", "we", "the"),
        "because" to listOf("I", "of", "the"),
        "about" to listOf("the", "a", "it"),
        "from" to listOf("the", "a", "my"),
        "at" to listOf("the", "least", "home"),
        "by" to listOf("the", "a", "myself"),
        "as" to listOf("a", "well", "soon"),
        "new" to listOf("movies", "episodes", "releases"),
        "best" to listOf("movies", "way", "of"),
        "top" to listOf("movies", "shows", "rated"),
        "free" to listOf("movies", "shows", "trial"),
        "live" to listOf("TV", "stream", "news"),
        "tv" to listOf("shows", "series", "guide"),
        "movie" to listOf("night", "trailer", "review"),
        "movies" to listOf("like", "about", "online"),
    )

    /** Up to three suggestions for the bar when no word is being typed, based on the word before. */
    fun next(previous: String): List<String> {
        val key = previous.lowercase().replace('’', '\'')
        val picks = followers[key].orEmpty()
        return (picks + starters).distinct().take(3)
    }

    /** Up to [max] completions for [prefix], using the same capitalization the person typed. */
    fun complete(prefix: String, max: Int = 2): List<String> {
        if (prefix.isEmpty()) return emptyList()
        val lower = prefix.lowercase().replace('’', '\'')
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
