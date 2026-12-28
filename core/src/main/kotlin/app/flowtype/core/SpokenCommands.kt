package app.flowtype.core

/** Turns "comma", "new line", "scratch that" and friends into what they mean. */
internal object SpokenCommands {

    private class Command(val words: List<String>, val token: Token)

    private val commands = listOf(
        Command(listOf("new", "paragraph"), Token.lineBreak("\n\n")),
        Command(listOf("new", "line"), Token.lineBreak("\n")),
        Command(listOf("bullet", "point"), Token.lineBreak("\n• ")),
        Command(listOf("question", "mark"), Token.punct("?")),
        Command(listOf("exclamation", "mark"), Token.punct("!")),
        Command(listOf("exclamation", "point"), Token.punct("!")),
        Command(listOf("full", "stop"), Token.punct(".")),
        Command(listOf("period"), Token.punct(".")),
        Command(listOf("comma"), Token.punct(",")),
        Command(listOf("semicolon"), Token.punct(";")),
    )

    /** A command word after one of these is ordinary speech: "a long period", "the new line". */
    private val guards = setOf(
        "a", "an", "the", "this", "that", "these", "those", "each", "every", "any", "no", "one",
        "my", "your", "his", "her", "our", "their", "its", "of", "same", "whole", "entire",
        "trial", "grace", "time", "notice", "long", "short", "brief", "first", "second", "last",
        "next", "oxford",
    )

    fun apply(tokens: List<Token>): MutableList<Token> {
        val out = mutableListOf<Token>()
        var i = 0
        while (i < tokens.size) {
            val command = commands.firstOrNull { matches(tokens, i, it.words) }
            val previous = out.lastOrNull()?.takeIf { it.isWord }?.lower
            val following = command?.let { tokens.getOrNull(i + it.words.size) }
            if (command != null && previous !in guards && following?.lower != "of") {
                // The recognizer often adds its own punctuation next to the spoken one.
                if (command.token.kind == Kind.PUNCT && out.lastOrNull()?.kind == Kind.PUNCT) {
                    out.removeAt(out.lastIndex)
                }
                out.add(command.token)
                i += command.words.size
                while (tokens.getOrNull(i)?.kind == Kind.PUNCT) i++
            } else {
                out.add(tokens[i])
                i++
            }
        }
        return out
    }

    /** "scratch that" throws away the sentence being spoken, or the last one if none is open. */
    fun applyScratch(tokens: MutableList<Token>): MutableList<Token> {
        var i = 0
        while (i + 1 < tokens.size) {
            if (tokens[i].lower == "scratch" && tokens[i + 1].lower == "that" && isCommand(tokens, i)) {
                var end = i + 2
                while (end < tokens.size && tokens[end].kind == Kind.PUNCT) end++
                var start = i
                while (start > 0 && (tokens[start - 1].kind == Kind.PUNCT)) start--
                while (start > 0 && !tokens[start - 1].endsSentence) start--
                tokens.subList(start, end).clear()
                i = start
            } else {
                i++
            }
        }
        return tokens
    }

    private fun isCommand(tokens: List<Token>, i: Int): Boolean {
        val previous = tokens.getOrNull(i - 1)?.lower
        return previous !in setOf("to", "can", "will", "should", "could", "i'll", "don't")
    }

    private fun matches(tokens: List<Token>, at: Int, words: List<String>): Boolean =
        at + words.size <= tokens.size &&
            words.indices.all { tokens[at + it].isWord && tokens[at + it].lower == words[it] }
}
