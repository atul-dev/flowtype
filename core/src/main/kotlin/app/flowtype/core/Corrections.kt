package app.flowtype.core

/**
 * Resolves spoken self-corrections: "meet at 5, no, 6" becomes "meet at 6".
 *
 * It only rewrites when the two sides clearly belong together, because a wrong rewrite changes
 * what the user meant while a missed one is easy to see and fix. Three rules, in order:
 *  1. same kind of value on both sides (time or number, weekday, month, relative day);
 *  2. the correction restarts from a word just said ("on Monday, no, on Tuesday");
 *  3. for unmistakable cues, one word replaces one word ("pizza, no wait, burgers").
 */
internal object Corrections {

    private class Cue(val words: List<String>, val strength: Strength)

    /** WEAK cues are also ordinary words, NAMES cues only swap values and names. */
    private enum class Strength { WEAK, NAMES, STRONG }

    private val cues = listOf(
        Cue(listOf("no", "i", "meant"), Strength.STRONG),
        Cue(listOf("sorry", "i", "meant"), Strength.STRONG),
        Cue(listOf("no", "wait"), Strength.STRONG),
        Cue(listOf("wait", "no"), Strength.STRONG),
        Cue(listOf("no", "sorry"), Strength.STRONG),
        Cue(listOf("sorry", "no"), Strength.STRONG),
        Cue(listOf("or", "rather"), Strength.STRONG),
        Cue(listOf("i", "mean"), Strength.NAMES),
        Cue(listOf("make", "that"), Strength.NAMES),
        Cue(listOf("sorry"), Strength.NAMES),
        Cue(listOf("actually"), Strength.WEAK),
        Cue(listOf("no"), Strength.WEAK),
    )

    private enum class ValueClass { NUMBER, WEEKDAY, MONTH, RELATIVE_DAY }

    private val numberWords = setOf(
        "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
        "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen",
        "eighteen", "nineteen", "twenty", "thirty", "forty", "fifty", "sixty", "seventy",
        "eighty", "ninety", "hundred", "thousand", "lakh", "crore", "million", "billion",
        "half", "noon", "midnight",
    )
    private val units = setOf(
        "am", "pm", "a.m", "p.m", "o'clock", "dollars", "rupees", "euros", "pounds", "percent",
        "minutes", "hours", "days", "weeks", "months", "years", "people", "km", "kg",
    )
    private val numeral = Regex("""[₹$€£]?\d+([.,:]\d+)*(st|nd|rd|th|am|pm|%)?""", RegexOption.IGNORE_CASE)
    private val weekdays = setOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday")
    private val months = setOf(
        "january", "february", "march", "april", "june", "july", "august",
        "september", "october", "november", "december",
    )
    private val relativeDays = setOf("today", "tomorrow", "tonight", "yesterday")

    /** Words that follow "no" in ordinary speech, as in "no one" or "no more". */
    private val notAfterBareNo = setOf("one", "more", "less", "longer", "need", "problem")

    fun apply(tokens: MutableList<Token>): MutableList<Token> {
        var i = 0
        var rewrites = 0
        while (i < tokens.size && rewrites < 20) {
            val cue = cues.firstOrNull { matches(tokens, i, it.words) }
            val next = if (cue != null) resolve(tokens, i, cue) else null
            if (next != null) {
                i = next
                rewrites++
            } else {
                i++
            }
        }
        return tokens
    }

    /** Rewrites around the cue at [at]. Returns where to carry on, or null if nothing changed. */
    private fun resolve(tokens: MutableList<Token>, at: Int, cue: Cue): Int? {
        // Left side: everything before the cue, skipping one comma. A full stop ends the thought.
        var leftEnd = at
        val commaBefore = tokens.getOrNull(leftEnd - 1)?.isComma == true
        if (commaBefore) leftEnd--
        if (tokens.getOrNull(leftEnd - 1)?.isWord != true) return null

        var rightStart = at + cue.words.size
        val commaAfter = tokens.getOrNull(rightStart)?.isComma == true
        if (commaAfter) rightStart++
        val first = tokens.getOrNull(rightStart)?.takeIf { it.isWord } ?: return null

        if (cue.words == listOf("no") && !commaAfter && first.lower in notAfterBareNo) return null

        return replaceValue(tokens, leftEnd, rightStart)
            ?: replaceFromAnchor(tokens, leftEnd, rightStart, cue, commaBefore && commaAfter)
            ?: replaceWord(tokens, leftEnd, rightStart, cue)
    }

    private fun replaceValue(tokens: MutableList<Token>, leftEnd: Int, rightStart: Int): Int? {
        val rightClass = classOf(tokens[rightStart]) ?: return null
        var rightEnd = rightStart
        while (rightEnd < tokens.size && tokens[rightEnd].isWord && classOf(tokens[rightEnd]) == rightClass) rightEnd++
        val rightUnit = tokens.getOrNull(rightEnd)?.lower?.takeIf { rightClass == ValueClass.NUMBER && it in units }

        var valueEnd = leftEnd
        var leftUnit: Token? = null
        if (rightClass == ValueClass.NUMBER && tokens[valueEnd - 1].lower.trimEnd('.') in units) {
            leftUnit = tokens[valueEnd - 1]
            valueEnd--
        }
        var valueStart = valueEnd
        while (valueStart > 0 && tokens[valueStart - 1].isWord && classOf(tokens[valueStart - 1]) == rightClass) valueStart--
        if (valueStart == valueEnd) return null

        val replacement = tokens.subList(rightStart, rightEnd).toMutableList()
        // "5 pm, no, 6" keeps the "pm".
        val keptUnit = if (rightUnit == null) leftUnit else null
        keptUnit?.let { replacement.add(it) }
        tokens.subList(valueStart, rightEnd).clear()
        tokens.addAll(valueStart, replacement)
        return valueStart
    }

    private fun replaceFromAnchor(
        tokens: MutableList<Token>,
        leftEnd: Int,
        rightStart: Int,
        cue: Cue,
        setOffByCommas: Boolean,
    ): Int? {
        if (cue.strength == Strength.WEAK && !setOffByCommas) return null
        if (tokens.getOrNull(rightStart + 1)?.isWord != true) return null
        val anchor = tokens[rightStart].lower
        var i = leftEnd - 1
        while (i >= 0 && i >= leftEnd - ANCHOR_WINDOW && tokens[i].isWord) {
            if (tokens[i].lower == anchor) {
                tokens.subList(i, rightStart).clear()
                return i
            }
            i--
        }
        return null
    }

    private fun replaceWord(tokens: MutableList<Token>, leftEnd: Int, rightStart: Int, cue: Cue): Int? {
        if (cue.strength == Strength.WEAK) return null
        val old = tokens[leftEnd - 1]
        val new = tokens[rightStart]
        // Only when the correction is a short tail, not the start of a new clause.
        var tail = rightStart
        while (tail < tokens.size && tokens[tail].isWord) tail++
        if (tail - rightStart > 2) return null
        if (cue.strength == Strength.NAMES) {
            val names = leftEnd >= 2 && tokens[leftEnd - 2].isWord && isName(old) && isName(new)
            if (!names) return null
        }
        tokens.subList(leftEnd - 1, rightStart).clear()
        return leftEnd - 1
    }

    private fun isName(token: Token) =
        token.text.length > 1 && token.text[0].isUpperCase() && token.text[1].isLowerCase()

    private fun classOf(token: Token): ValueClass? {
        val word = token.lower
        return when {
            numeral.matches(word) || word in numberWords -> ValueClass.NUMBER
            word in weekdays -> ValueClass.WEEKDAY
            word in months -> ValueClass.MONTH
            word in relativeDays -> ValueClass.RELATIVE_DAY
            else -> null
        }
    }

    private fun matches(tokens: List<Token>, at: Int, words: List<String>): Boolean {
        var i = at
        for ((index, word) in words.withIndex()) {
            val token = tokens.getOrNull(i) ?: return false
            if (!token.isWord || token.lower != word) return false
            i++
            // "no, wait" is the same cue as "no wait".
            if (index < words.lastIndex && tokens.getOrNull(i)?.isComma == true) i++
        }
        return true
    }

    private const val ANCHOR_WINDOW = 4
}
