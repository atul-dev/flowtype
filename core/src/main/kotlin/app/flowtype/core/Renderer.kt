package app.flowtype.core

/** Turns tokens back into text, fixing spacing, capitals and end punctuation. */
internal object Renderer {

    private val slang = mapOf(
        "gonna" to "going to", "wanna" to "want to", "gotta" to "have to", "kinda" to "kind of",
        "sorta" to "sort of", "gimme" to "give me", "lemme" to "let me", "dunno" to "don't know",
        "yeah" to "yes", "yep" to "yes", "yup" to "yes", "nope" to "no", "thx" to "thanks",
        "pls" to "please", "plz" to "please",
    )

    private val pronounI = mapOf("i" to "I", "i'm" to "I'm", "i'll" to "I'll", "i've" to "I've", "i'd" to "I'd")

    private const val NO_SPACE_BEFORE = ".,!?;:…।)]}”"
    private const val NO_SPACE_AFTER = "([{“‘¿¡"

    fun render(input: List<Token>, tone: Tone, keepAsWritten: Set<String>): String {
        val tokens = tidyPunctuation(input)
        if (tone == Tone.FORMAL) expandSlang(tokens)
        capitalize(tokens, keepAsWritten)
        endPunctuation(tokens, tone)
        return join(tokens)
    }

    private fun tidyPunctuation(input: List<Token>): MutableList<Token> {
        val out = mutableListOf<Token>()
        for (token in input) {
            val last = out.lastOrNull()
            if (token.kind == Kind.PUNCT && token.text[0] in ",;:") {
                // No comma at the start of a line or after other punctuation.
                if (last == null || last.kind != Kind.WORD && last.text !in listOf(")", "\"", "”")) continue
            }
            if (token.endsSentence && token.kind == Kind.PUNCT && last?.kind == Kind.PUNCT && last.text in listOf(",", ";", ":")) {
                out.removeAt(out.lastIndex)
            }
            out.add(token)
        }
        // A dangling comma at the very end comes from a removed filler.
        while (out.lastOrNull()?.let { it.kind == Kind.PUNCT && it.text in listOf(",", ";", ":") } == true) {
            out.removeAt(out.lastIndex)
        }
        while (out.firstOrNull()?.kind == Kind.BREAK && !out.first().text.contains('•')) out.removeAt(0)
        while (out.lastOrNull()?.kind == Kind.BREAK) out.removeAt(out.lastIndex)
        return out
    }

    private fun expandSlang(tokens: MutableList<Token>) {
        for (i in tokens.indices) {
            val full = slang[tokens[i].lower]
            if (tokens[i].isWord && full != null) tokens[i] = Token.word(full)
        }
    }

    private fun capitalize(tokens: MutableList<Token>, keepAsWritten: Set<String>) {
        var sentenceStart = true
        for (i in tokens.indices) {
            val token = tokens[i]
            if (token.endsSentence) {
                sentenceStart = true
                continue
            }
            if (!token.isWord) continue
            val pronoun = pronounI[token.lower.replace('’', '\'')]
            tokens[i] = when {
                token.text in keepAsWritten -> token
                pronoun != null -> Token.word(if ('’' in token.text) pronoun.replace('\'', '’') else pronoun)
                sentenceStart && !looksSpecial(token.text) ->
                    Token.word(token.text.replaceFirstChar { it.uppercaseChar() })
                else -> token
            }
            sentenceStart = false
        }
    }

    /** iPhone, eBay, addresses and links keep their own capitals. */
    private fun looksSpecial(word: String) =
        word.drop(1).any { it.isUpperCase() } || '@' in word || '/' in word || word.trimEnd('.').contains('.')

    private fun endPunctuation(tokens: MutableList<Token>, tone: Tone) {
        val last = tokens.lastOrNull() ?: return
        if (tone == Tone.CASUAL && last.kind == Kind.PUNCT && last.text == ".") {
            tokens.removeAt(tokens.lastIndex)
            return
        }
        if (!last.isWord || looksSpecial(last.text)) return

        var start = tokens.lastIndex
        while (start > 0 && !tokens[start - 1].endsSentence) start--
        // List items take no full stop.
        if (tokens.getOrNull(start - 1)?.text?.contains('•') == true) return
        val words = tokens.subList(start, tokens.size).filter { it.isWord }.map { it.lower }

        if (isQuestion(words)) {
            tokens.add(Token.punct("?"))
            return
        }
        // Short fragments are usually search terms or field values, not sentences.
        // After a finished sentence, even a short one is a sentence too.
        val followsSentence = tokens.getOrNull(start - 1)?.kind == Kind.PUNCT
        val needed = when {
            followsSentence -> 1
            tone == Tone.FORMAL -> 2
            else -> 3
        }
        if (tone != Tone.CASUAL && words.size >= needed) {
            val devanagari = last.text.any { it in '\u0900'..'\u097F' }
            tokens.add(Token.punct(if (devanagari) "।" else "."))
        }
    }

    private val openers = setOf("so", "and", "but", "hey", "also", "okay", "ok")
    private val modals = setOf("can", "could", "would", "will", "should", "shall", "may")
    private val auxiliaries = setOf("do", "does", "did", "are", "is", "was", "were", "have", "has", "am")
    private val subjects = setOf("you", "i", "we", "he", "she", "they", "it")
    private val wh = setOf("what", "where", "when", "why", "who", "how", "which")
    private val whFollowers = auxiliaries + modals + setOf("time", "much", "many", "long", "about")

    private fun isQuestion(all: List<String>): Boolean {
        val words = all.dropWhile { it in openers }
        val first = words.getOrNull(0) ?: return false
        val second = words.getOrNull(1) ?: return false
        return when {
            first in modals -> second in subjects
            first in auxiliaries -> second in subjects || second == "there"
            first in wh -> second in whFollowers
            first.substringBefore('\'') in wh -> first.endsWith("'s")
            else -> false
        }
    }

    private fun join(tokens: List<Token>): String {
        val out = StringBuilder()
        var glue = true
        var quotes = 0
        for (token in tokens) {
            if (token.kind == Kind.BREAK) {
                out.append(if (out.isEmpty()) token.text.trimStart('\n') else token.text)
                glue = true
                continue
            }
            var closes = token.kind == Kind.PUNCT && token.text[0] in NO_SPACE_BEFORE
            var opens = token.kind == Kind.PUNCT && token.text[0] in NO_SPACE_AFTER
            if (token.text == "\"") {
                if (quotes % 2 == 0) opens = true else closes = true
                quotes++
            }
            if (!glue && !closes) out.append(' ')
            out.append(token.text)
            glue = opens
        }
        return out.toString()
    }
}
