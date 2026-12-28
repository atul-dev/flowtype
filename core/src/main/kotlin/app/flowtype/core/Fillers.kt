package app.flowtype.core

/** Removes "um", "uh" and stuttered words. */
internal object Fillers {

    private val english = setOf("um", "umm", "ummm", "uh", "uhh", "uhhh", "uhm", "erm", "er", "hmm", "hmmm")

    /** Words that are real words in some languages, so they are kept there. */
    private val realWords = mapOf(
        "de" to setOf("um", "er"),
        "pt" to setOf("um"),
    )

    /** Only words that are practically never doubled on purpose. */
    private val stutters = setOf(
        "a", "an", "the", "i", "and", "to", "of", "is", "we", "you", "it", "in", "on",
        "for", "my", "so", "but", "with", "at", "he", "she", "they",
    )

    fun apply(tokens: MutableList<Token>, language: String): MutableList<Token> {
        val keep = realWords[language.substringBefore('-').lowercase()].orEmpty()
        var i = 0
        while (i < tokens.size) {
            val token = tokens[i]
            // All-capitals "ER" or "UM" is an abbreviation, not a hesitation.
            val isAbbreviation = token.text.length > 1 && token.text.all { it.isUpperCase() }
            if (token.isWord && token.lower in english && token.lower !in keep && !isAbbreviation) {
                tokens.removeAt(i)
                val before = tokens.getOrNull(i - 1)
                val after = tokens.getOrNull(i)
                if (after?.kind == Kind.PUNCT && (after.isComma || after.text == "…") &&
                    (before == null || before.kind != Kind.WORD)
                ) {
                    tokens.removeAt(i)
                }
                continue
            }
            if (isCommaDelimitedYouKnow(tokens, i)) {
                tokens.subList(i, i + 3).clear()
                continue
            }
            i++
        }
        return collapseStutters(tokens)
    }

    private fun isCommaDelimitedYouKnow(tokens: List<Token>, i: Int): Boolean =
        tokens.getOrNull(i - 1)?.isComma == true &&
            tokens.getOrNull(i)?.lower == "you" &&
            tokens.getOrNull(i + 1)?.lower == "know" &&
            tokens.getOrNull(i + 2)?.isComma == true

    private fun collapseStutters(tokens: MutableList<Token>): MutableList<Token> {
        var i = 0
        while (i + 1 < tokens.size) {
            val word = tokens[i]
            val next = if (tokens[i + 1].isComma) tokens.getOrNull(i + 2) else tokens[i + 1]
            if (word.isWord && word.lower in stutters && next?.isWord == true && next.lower == word.lower) {
                val span = if (tokens[i + 1].isComma) 2 else 1
                repeat(span) { tokens.removeAt(i + 1) }
            } else {
                i++
            }
        }
        return tokens
    }
}
