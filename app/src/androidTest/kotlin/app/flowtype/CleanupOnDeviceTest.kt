package app.flowtype

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.flowtype.core.Pipeline
import app.flowtype.core.Snippet
import app.flowtype.core.Tone
import app.flowtype.core.VocabularyEntry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Android's regular expressions differ from the desktop's, so the cleaner is checked here too. */
@RunWith(AndroidJUnit4::class)
class CleanupOnDeviceTest {
    private val pipeline = Pipeline(
        vocabulary = listOf(VocabularyEntry("flow type", "FlowType")),
        snippets = listOf(Snippet("my email", "sam@example.com")),
    )

    @Test fun cleansSpeech() {
        assertEquals("Meet at 6.", pipeline.clean("um meet at 5, no, 6", Tone.NEUTRAL))
        assertEquals("Hello, how are you?", pipeline.clean("hello comma how are you question mark", Tone.NEUTRAL))
        assertEquals("I like FlowType a lot.", pipeline.clean("i like flow type a lot", Tone.NEUTRAL))
        assertEquals("See you at 6 p.m. tomorrow.", pipeline.clean("see you at 6 p.m. tomorrow", Tone.NEUTRAL))
        assertEquals("Write to sam@example.com today.", pipeline.expand("Write to my email today."))
    }
}
