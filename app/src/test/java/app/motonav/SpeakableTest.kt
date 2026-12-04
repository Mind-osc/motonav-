package app.motonav

import app.motonav.nav.speakableText
import org.junit.Assert.assertEquals
import org.junit.Test

class SpeakableTest {
    @Test
    fun turnKeepsItsFinalVowel() {
        assertEquals("Σε 200 μέτρα, στρίψαι, δεξιά", speakableText("Σε 200 μέτρα, στρίψε δεξιά"))
        assertEquals("Στρίψαι, αριστερά.", speakableText("Στρίψε αριστερά."))
        assertEquals("Στο φανάρι, στρίψαι, δεξιά", speakableText("Στο φανάρι, στρίψε δεξιά"))
        assertEquals("στρίψται, δεξιά", speakableText("στρίψτε δεξιά"))
        // Άλλες λέξεις δεν αλλάζουν.
        assertEquals("Κάνε αναστροφή", speakableText("Κάνε αναστροφή"))
    }
}
