package app.flowtype.core

import org.junit.Assert.assertEquals
import org.junit.Test

class InsertionTest {
    @Test fun addsASpaceOnlyWhenNeeded() {
        assertEquals(" world", Insertion.spaced("Hello", "world"))
        assertEquals("world", Insertion.spaced("Hello ", "world"))
        assertEquals("world", Insertion.spaced("", "world"))
        assertEquals("world", Insertion.spaced(null, "world"))
        assertEquals("sam", Insertion.spaced("mail@", "sam"))
    }

    @Test fun insertsAtTheCursor() {
        assertEquals(Insertion.Result("one two three", 7), Insertion.splice("one three", 3, 3, "two"))
    }

    @Test fun replacesTheSelectionInEitherDirection() {
        assertEquals(Insertion.Result("big dog", 7), Insertion.splice("big cat", 4, 7, "dog"))
        assertEquals(Insertion.Result("big dog", 7), Insertion.splice("big cat", 7, 4, "dog"))
    }

    @Test fun appendsWhenTheCursorIsUnknown() {
        assertEquals(Insertion.Result("Hi there", 8), Insertion.splice("Hi", -1, -1, "there"))
    }
}
