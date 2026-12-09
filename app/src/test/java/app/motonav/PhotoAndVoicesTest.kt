package app.motonav

import app.motonav.nav.ElevenClient
import app.motonav.search.PhotoLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoAndVoicesTest {
    @Test fun photoLocationRejectsZeroAndOutOfRange() {
        assertTrue(PhotoLocation.valid(37.98, 23.72))
        assertFalse(PhotoLocation.valid(0.0, 0.0))
        assertFalse(PhotoLocation.valid(95.0, 23.0))
    }

    @Test fun voicesKeepGender() {
        val json = """{"voices":[{"voice_id":"a","name":"Adam","category":"premade","labels":{"gender":"male"}},
            {"voice_id":"b","name":"Rachel","category":"premade","labels":{"gender":"Female"}},{"voice_id":"c","name":"X","category":"premade"}]}"""
        val v = ElevenClient.parseVoices(json)
        assertEquals(listOf("male", "female", ""), v.map { it.gender })
    }
}
