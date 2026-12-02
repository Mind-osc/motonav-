package app.motonav.ui

import org.junit.Assert.assertTrue
import org.junit.Test

class MapPoisTest {
    @Test
    fun eachClassBelongsToOneCategory() {
        val all = MapPois.cats.flatMap { it.classes }
        assertTrue("διπλές κλάσεις: " + all.groupBy { it }.filter { it.value.size > 1 }.keys, all.size == all.toSet().size)
    }
}
