package app.flowtype.core

internal enum class Kind { WORD, PUNCT, BREAK }

internal data class Token(val text: String, val kind: Kind) {
    val lower: String get() = text.lowercase()
    val isWord get() = kind == Kind.WORD
    val isComma get() = kind == Kind.PUNCT && text == ","
    val endsSentence get() = kind == Kind.BREAK || (kind == Kind.PUNCT && text.first() in SENTENCE_END)

    companion object {
        const val SENTENCE_END = ".!?…।"
        private const val TRAILING = ".,!?;:…।"
        private const val LEADING = "([{\"“‘¿¡"
        private const val CLOSING = ")]}\"”"

        /** "p.m.", "e.g." and titles keep their full stop. */
        private val ABBREVIATION = Regex("""(\p{L}\.){2,}|(?i)(mr|mrs|ms|dr|prof)\.""")

        fun word(text: String) = Token(text, Kind.WORD)
        fun punct(text: String) = Token(text, Kind.PUNCT)
        fun lineBreak(text: String) = Token(text, Kind.BREAK)

        /**
         * Splits on white space and peels punctuation off the edges of each chunk, so that
         * inner punctuation ("5:30", "3.5", "a@b.com") stays part of its word.
         */
        fun tokenize(input: String): MutableList<Token> {
            val out = mutableListOf<Token>()
            input.split('\n').forEachIndexed { index, line ->
                if (index > 0) out.add(lineBreak("\n"))
                for (chunk in line.split(Regex("[\\s\\u00A0]+"))) {
                    if (chunk.isEmpty()) continue
                    var start = 0
                    var end = chunk.length
                    while (start < end && chunk[start] in LEADING) {
                        out.add(punct(chunk[start].toString()))
                        start++
                    }
                    val tail = ArrayDeque<Token>()
                    while (end > start && (chunk[end - 1] in TRAILING || chunk[end - 1] in CLOSING)) {
                        if (ABBREVIATION.matches(chunk.substring(start, end))) break
                        tail.addFirst(punct(chunk[end - 1].toString()))
                        end--
                    }
                    if (end > start) out.add(word(chunk.substring(start, end)))
                    out.addAll(tail)
                }
            }
            return out
        }
    }
}
