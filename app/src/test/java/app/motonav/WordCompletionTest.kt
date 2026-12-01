package app.motonav

import app.motonav.ui.wordCompletions
import org.junit.Assert.assertEquals
import org.junit.Test

class WordCompletionTest {
    @Test fun completesLastWordWithoutAccents() {
        assertEquals(listOf("Μωραϊτίνη"), wordCompletions("μωραιτ", listOf("Μωραϊτίνη", "Μωραϊτίνη 12")))
    }

    @Test fun noneForShortTokenNumberOrTrailingSpace() {
        assertEquals(emptyList<String>(), wordCompletions("μω", listOf("Μωραϊτίνη")))
        assertEquals(emptyList<String>(), wordCompletions("μωραιτινη 40", listOf("Μωραϊτίνη")))
        assertEquals(emptyList<String>(), wordCompletions("μωραιτ ", listOf("Μωραϊτίνη")))
    }

    @Test fun onlyLongerWordsAndAtMostThree() {
        val r = wordCompletions("παπα", listOf("Παπανικολή", "Παπαδιαμάντη", "Παπαφλέσσα", "Παπάγου", "Παπα"))
        assertEquals(3, r.size)
        assert(r.none { it == "Παπα" })
    }
}
