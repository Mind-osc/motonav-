package app.motonav.fuel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FuelPlanTest {
    private fun stop(id: String, km: Double) = FuelOnRouteStop(FuelStation(id, "S$id", 0.0, 0.0), km * 1000, 0.0)

    @Test fun noStopNeededWhenRangeCoversRoute() {
        val p = FuelPlan.plan(listOf(stop("a", 50.0)), lengthM = 200_000.0, rangeKm = 400, reservePct = 20, startFraction = 1.0)
        assertTrue(p.stops.isEmpty())
        assertNull(p.shortfallAtM)
    }

    @Test fun picksFarthestReachableStation() {
        // 300 km αυτονομία, 20% περιθώριο → 240 km ασφαλή. Διαδρομή 400 km.
        val stops = listOf(stop("a", 100.0), stop("b", 200.0), stop("c", 260.0), stop("d", 350.0))
        val p = FuelPlan.plan(stops, 400_000.0, 300, 20, 1.0)
        assertEquals(listOf("b"), p.stops.map { it.station.id })
        assertNull(p.shortfallAtM)
    }

    @Test fun multipleStopsOnLongRoute() {
        val stops = (1..9).map { stop("s$it", it * 100.0) }
        val p = FuelPlan.plan(stops, 1_000_000.0, 300, 20, 1.0)
        assertEquals(listOf("s2", "s4", "s6", "s8"), p.stops.map { it.station.id })
    }

    @Test fun halfTankStopsEarlier() {
        val stops = listOf(stop("a", 100.0), stop("b", 200.0))
        val p = FuelPlan.plan(stops, 300_000.0, 300, 20, 0.5)
        // Μισό: 150 km μείον 60 km περιθώριο = 90 km → κανένα βενζινάδικο μέσα → έλλειψη στα 90 km.
        assertTrue(p.stops.isEmpty())
        assertEquals(90_000.0, p.shortfallAtM!!, 1.0)
    }

    @Test fun reportsGapLongerThanRange() {
        val stops = listOf(stop("a", 100.0), stop("b", 500.0))
        val p = FuelPlan.plan(stops, 600_000.0, 300, 20, 1.0)
        assertEquals(listOf("a"), p.stops.map { it.station.id })
        assertEquals(340_000.0, p.shortfallAtM!!, 1.0)
    }
}
