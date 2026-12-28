package app.flowtype.core

/** The text arithmetic behind typing into someone else's field. */
object Insertion {

    /** Returns [text] with a leading space if it would otherwise run into what is already there. */
    fun spaced(before: CharSequence?, text: String): String {
        val last = before?.lastOrNull() ?: return text
        val first = text.firstOrNull() ?: return text
        val needsSpace = !last.isWhitespace() && last !in "([{“‘@#/-_" && (first.isLetterOrDigit() || first in "([{“‘₹$")
        return if (needsSpace) " $text" else text
    }

    data class Result(val text: String, val cursor: Int)

    /** Replaces the selection in [current] with [text]. A negative selection means "at the end". */
    fun splice(current: String, selectionStart: Int, selectionEnd: Int, text: String): Result {
        val a = if (selectionStart < 0) current.length else selectionStart.coerceAtMost(current.length)
        val b = if (selectionEnd < 0) a else selectionEnd.coerceAtMost(current.length)
        val start = minOf(a, b)
        val end = maxOf(a, b)
        val insert = spaced(current.substring(0, start), text)
        return Result(current.substring(0, start) + insert + current.substring(end), start + insert.length)
    }
}
