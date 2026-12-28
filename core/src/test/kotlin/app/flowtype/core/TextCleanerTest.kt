package app.flowtype.core

import org.junit.Assert.assertEquals
import org.junit.Test

class TextCleanerTest {
    private val cleaner = TextCleaner()

    private fun check(input: String, expected: String, tone: Tone = Tone.NEUTRAL) =
        assertEquals("input: $input", expected, cleaner.clean(input, tone))

    @Test fun removesFillers() {
        check("um I think uh we should go", "I think we should go.")
        check("So, um, I think it works", "So, I think it works.")
        check("Um, hello there friend", "Hello there friend.")
        check("that is all, um.", "That is all.")
        check("it was, you know, pretty good", "It was, pretty good.")
    }

    @Test fun keepsRealWords() {
        check("do you know him", "Do you know him?")
        check("take him to the ER now", "Take him to the ER now.")
        assertEquals("Wir treffen uns um acht.", TextCleaner(CleanerOptions(language = "de-DE")).clean("wir treffen uns um acht"))
    }

    @Test fun collapsesStutters() {
        check("the the report is is ready", "The report is ready.")
        check("I, I think so too", "I think so too.")
        check("he had had enough of it", "He had had enough of it.")
    }

    @Test fun correctsValues() {
        check("meet at 5, no, 6", "Meet at 6.")
        check("meet at 5 no 6", "Meet at 6.")
        check("meet at 5 pm no 6", "Meet at 6 pm.")
        check("meet at five no wait six", "Meet at six.")
        check("see you on Monday, sorry, Tuesday", "See you on Tuesday.")
        check("call me today actually tomorrow", "Call me tomorrow.")
        check("it costs 50 rupees no 60 rupees", "It costs 60 rupees.")
        check("meet at 5, no, 6, no, 7", "Meet at 7.")
    }

    @Test fun correctsFromARepeatedWord() {
        check("send it on Monday, no, on Friday", "Send it on Friday.")
        check("I will call you no wait I will text you", "I will text you.")
    }

    @Test fun correctsOneWordAfterAStrongCue() {
        check("let's order pizza no wait burgers", "Let's order burgers.")
        check("send it to John I mean Jane", "Send it to Jane.")
    }

    @Test fun leavesOrdinaryNoAlone() {
        check("there is no way to do that", "There is no way to do that.")
        check("there were 10, no one came", "There were 10, no one came.")
        check("I said no to him", "I said no to him.")
        check("what I mean is this works", "What I mean is this works.")
        check("I actually like it", "I actually like it.")
    }

    @Test fun scratchThatDropsTheSentence() {
        check("buy milk. call mom scratch that call dad", "Buy milk. Call dad.")
        check("buy milk. call mom. scratch that.", "Buy milk.")
        check("I need to scratch that itch", "I need to scratch that itch.")
    }

    @Test fun appliesSpokenPunctuation() {
        check("hello comma how are you question mark", "Hello, how are you?")
        check("first line new line second line", "First line\nSecond line")
        check("dear team new paragraph the build passed full stop", "Dear team\n\nThe build passed.")
        check("shopping list bullet point milk bullet point eggs", "Shopping list\n• Milk\n• Eggs")
    }

    @Test fun keepsCommandWordsUsedAsWords() {
        check("the trial period ends soon", "The trial period ends soon.")
        check("we launched a new line of shoes", "We launched a new line of shoes.")
    }

    @Test fun fixesCapitalsAndQuestions() {
        check("i think i'm late. sorry about that", "I think I'm late. Sorry about that.")
        check("can you send the file", "Can you send the file?")
        check("when you arrive call me", "When you arrive call me.")
        check("what time is the meeting", "What time is the meeting?")
        check("iPhone sales are up", "iPhone sales are up.")
        check("mail a@b.com about it", "Mail a@b.com about it.")
        check("see you at 6 p.m. tomorrow", "See you at 6 p.m. tomorrow.")
    }

    @Test fun shortFragmentsGetNoFullStop() {
        check("new york", "New york")
    }

    @Test fun formalToneExpandsSlang() {
        check("yeah I'm gonna send it", "Yes I'm going to send it.", Tone.FORMAL)
    }

    @Test fun casualToneDropsTheFinalFullStop() {
        check("on my way see you soon.", "On my way see you soon", Tone.CASUAL)
        check("are you coming", "Are you coming?", Tone.CASUAL)
    }

    @Test fun rawToneChangesNothing() {
        check("um meet at 5 no 6", "um meet at 5 no 6", Tone.RAW)
    }

    @Test fun neverThrowsOnOddInput() {
        val words = listOf(
            "no", "wait", "sorry", "i", "mean", "5", "pm", "Monday", "um", "comma", "period",
            "new", "line", "scratch", "that", ",", ".", "?", "\"", "(", "•",
        )
        val random = java.util.Random(1)
        repeat(5000) {
            val input = List(random.nextInt(12)) { words[random.nextInt(words.size)] }.joinToString(" ")
            Tone.entries.forEach { tone -> cleaner.clean(input, tone) }
        }
    }

    @Test fun handlesMixedLanguageAndEmptyInput() {
        check("कल मिलते हैं दोस्त", "कल मिलते हैं दोस्त।")
        check("kal meeting hai na", "Kal meeting hai na.")
        check("", "")
        check("um uh", "")
    }
}
