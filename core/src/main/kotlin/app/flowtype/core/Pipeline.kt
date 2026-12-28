package app.flowtype.core

/**
 * The steps between the recognizer and the text field.
 *
 * Call [clean], optionally send the result to a [app.flowtype.core.RefinePrompt]-based language
 * model, then call [expand]. Snippets run last so that their contents, which are often
 * addresses or phone numbers, are never sent to a model.
 */
class Pipeline(
    options: CleanerOptions = CleanerOptions(),
    vocabulary: List<VocabularyEntry> = emptyList(),
    snippets: List<Snippet> = emptyList(),
) {
    private val cleaner = TextCleaner(options)
    private val vocabulary = Vocabulary(vocabulary)
    private val snippets = Snippets(snippets)

    fun clean(raw: String, tone: Tone): String =
        cleaner.clean(vocabulary.apply(raw), tone, vocabulary.writtenWords)

    fun expand(text: String): String = snippets.apply(text)
}
