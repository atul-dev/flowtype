package app.flowtype.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DictionaryTest {
    private val pipeline = Pipeline(
        vocabulary = listOf(VocabularyEntry("flow type", "FlowType"), VocabularyEntry("cube control", "kubectl")),
        snippets = listOf(Snippet("my email", "sam@example.com"), Snippet("sign off", "Thanks,\nSam")),
    )

    @Test fun vocabularyKeepsItsSpellingAtTheStartOfASentence() {
        assertEquals("kubectl is installed now.", pipeline.clean("cube control is installed now", Tone.NEUTRAL))
        assertEquals("I like FlowType a lot.", pipeline.clean("I like flow type a lot", Tone.NEUTRAL))
    }

    @Test fun aLoneTriggerBecomesExactlyTheExpansion() {
        assertEquals("sam@example.com", pipeline.expand("My email."))
    }

    @Test fun snippetsExpandInsideASentence() {
        assertEquals("Write to sam@example.com today.", pipeline.expand("Write to my email today."))
    }

    @Test fun snippetsMatchWholeWordsOnly() {
        assertEquals("Army emails arrived.", pipeline.expand("Army emails arrived."))
    }

    @Test fun toneFollowsTheApp() {
        val resolver = ToneResolver(overrides = mapOf("com.whatsapp" to Tone.FORMAL))
        assertEquals(Tone.FORMAL, resolver.resolve("com.whatsapp"))
        assertEquals(Tone.FORMAL, resolver.resolve("com.google.android.gm"))
        assertEquals(Tone.CASUAL, resolver.resolve("org.telegram.messenger"))
        assertEquals(Tone.NEUTRAL, resolver.resolve("com.example.unknown"))
        assertEquals(Tone.NEUTRAL, resolver.resolve(null))
    }

    @Test fun refinedTextIsRejectedWhenItIsNotACleanup() {
        assertEquals("Meet at 6.", RefinePrompt.accept("meet at six", "\"Meet at 6.\""))
        assertNull(RefinePrompt.accept("hi", "Sure! Here is a long answer about everything you could want to know."))
        assertNull(RefinePrompt.accept("hi", "   "))
        assertNull(RefinePrompt.accept("hi", null))
    }
}
