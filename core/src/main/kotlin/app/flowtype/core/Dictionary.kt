package app.flowtype.core

/** A word or name to spell your way: what the recognizer hears, and what to write. */
data class VocabularyEntry(val spoken: String, val written: String)

/** A spoken shortcut that expands into longer text. */
data class Snippet(val trigger: String, val expansion: String)

/** Matches whole words only, in any script. */
private fun phrase(text: String): Regex {
    val body = text.trim().split(Regex("\\s+")).joinToString("\\s+") { Regex.escape(it) }
    val wordChar = "[\\p{L}\\p{M}\\p{N}_]"
    return Regex("(?<!$wordChar)$body(?!$wordChar)", setOf(RegexOption.IGNORE_CASE))
}

class Vocabulary(private val entries: List<VocabularyEntry>) {
    /** The written forms, so that the cleaner leaves their capitals alone. */
    val writtenWords: Set<String> = entries.flatMap { it.written.split(' ') }.toSet()

    fun apply(text: String): String = entries
        .filter { it.spoken.isNotBlank() }
        .sortedByDescending { it.spoken.length }
        .fold(text) { acc, entry -> phrase(entry.spoken).replace(acc) { entry.written } }
}

class Snippets(private val snippets: List<Snippet>) {
    fun apply(text: String): String {
        val usable = snippets.filter { it.trigger.isNotBlank() }.sortedByDescending { it.trigger.length }
        // A dictation that is only the trigger becomes exactly the expansion, with no full stop.
        val bare = text.trim().trimEnd('.', '!', '?', '।').trim()
        usable.firstOrNull { it.trigger.trim().equals(bare, ignoreCase = true) }?.let { return it.expansion }

        // Expansions are swapped in last, so that one snippet never expands inside another.
        var out = text
        val used = mutableListOf<String>()
        for (snippet in usable) {
            val marker = "\u0000${used.size}\u0000"
            val replaced = phrase(snippet.trigger).replace(out) { marker }
            if (replaced != out) {
                used.add(snippet.expansion)
                out = replaced
            }
        }
        used.forEachIndexed { index, expansion -> out = out.replace("\u0000$index\u0000", expansion) }
        return out
    }
}
