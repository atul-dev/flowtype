package app.flowtype.core

data class CleanerOptions(
    val removeFillers: Boolean = true,
    val selfCorrections: Boolean = true,
    val spokenPunctuation: Boolean = true,
    /** BCP 47 tag of the dictation language, such as "en-IN". */
    val language: String = "en-US",
)

/** Rule-based cleanup of a speech transcript. Pure Kotlin, no network, no cost. */
class TextCleaner(private val options: CleanerOptions = CleanerOptions()) {

    fun clean(raw: String, tone: Tone = Tone.NEUTRAL, keepAsWritten: Set<String> = emptySet()): String {
        if (tone == Tone.RAW) return raw.trim()
        var tokens = Token.tokenize(raw.trim())
        if (options.spokenPunctuation) tokens = SpokenCommands.apply(tokens)
        if (options.removeFillers) tokens = Fillers.apply(tokens, options.language)
        if (options.selfCorrections) {
            tokens = SpokenCommands.applyScratch(tokens)
            tokens = Corrections.apply(tokens)
        }
        return Renderer.render(tokens, tone, keepAsWritten)
    }
}
