package app.motonav

import app.motonav.geo.LatLon
import app.motonav.routing.RoutingData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutingDataTest {
    @Test fun tileNames() {
        assertEquals("E20_N35", RoutingData.tileOf(37.98, 23.72)) // Αθήνα
        assertEquals("E20_N40", RoutingData.tileOf(40.64, 22.94)) // Θεσσαλονίκη
        assertEquals("E15_N35", RoutingData.tileOf(39.62, 19.92)) // Κέρκυρα
        assertEquals("W5_N50", RoutingData.tileOf(51.5, -0.12))  // Λονδίνο
    }

    @Test fun greeceCoversMainland() {
        val athensThessaloniki = RoutingData.tilesFor(listOf(LatLon(37.98, 23.72), LatLon(40.64, 22.94)))
        assertTrue(athensThessaloniki.all { it in RoutingData.GREECE })
        assertEquals(setOf("E20_N35", "E20_N40"), athensThessaloniki)
    }
}
