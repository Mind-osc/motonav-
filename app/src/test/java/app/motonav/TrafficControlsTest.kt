package app.motonav

import app.motonav.geo.Geo
import app.motonav.geo.LatLon
import app.motonav.nav.Phrases
import app.motonav.nav.VoiceLang
import app.motonav.routing.Maneuver
import app.motonav.routing.Route
import app.motonav.routing.TrafficControl
import app.motonav.routing.TrafficControls
import app.motonav.routing.Turn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrafficControlsTest {
    // Ανατολικά 200 m, μετά δεξιά (νότια) 200 m. Στροφή στο σημείο 1.
    private val a = LatLon(37.9800, 23.7000)
    private val corner = LatLon(37.9800, 23.7000 + 200.0 / (111_320.0 * Math.cos(Math.toRadians(37.98))))
    private val b = LatLon(37.9800 - 200.0 / 111_320.0, corner.lon)

    private fun route(): Route {
        val pts = listOf(a, corner, b)
        val cum = DoubleArray(3)
        for (i in 1 until 3) cum[i] = cum[i - 1] + Geo.distance(pts[i - 1], pts[i])
        val m = Maneuver(1, Turn.RIGHT, 0, 90, cum[1])
        return Route(pts, listOf(null, null, null), cum, listOf(m, Maneuver(2, Turn.ARRIVE, 0, 0, cum[2])), 60.0)
    }

    @Test
    fun signalOnOurApproachCounts() {
        val r = route()
        val m = r.maneuvers.first()
        val light = TrafficControls.Node(r.pointAt(m.atMeters - 20.0), TrafficControl.SIGNALS)
        assertEquals(TrafficControl.SIGNALS, TrafficControls.match(r, m, listOf(light)))
    }

    @Test
    fun stopOnCrossRoadIsIgnored() {
        val r = route()
        val m = r.maneuvers.first()
        // ΣΤΟΠ 25 m βόρεια της διασταύρωσης: σε άλλο δρόμο, όχι στον δικό μας.
        val stop = TrafficControls.Node(LatLon(corner.lat + 25.0 / 111_320.0, corner.lon), TrafficControl.STOP)
        assertNull(TrafficControls.match(r, m, listOf(stop)))
    }

    @Test
    fun signalsWinOverStop() {
        val r = route()
        val m = r.maneuvers.first()
        val nodes = listOf(
            TrafficControls.Node(r.pointAt(m.atMeters - 10.0), TrafficControl.STOP),
            TrafficControls.Node(corner, TrafficControl.SIGNALS),
        )
        assertEquals(TrafficControl.SIGNALS, TrafficControls.match(r, m, nodes))
    }

    @Test
    fun parsesOverpassNodes() {
        val json = """{"elements":[
            {"type":"node","lat":37.98,"lon":23.70,"tags":{"highway":"traffic_signals"}},
            {"type":"node","lat":37.99,"lon":23.71,"tags":{"highway":"stop"}},
            {"type":"node","lat":37.99,"lon":23.71,"tags":{"highway":"crossing"}}
        ]}"""
        val n = TrafficControls.parse(json)
        assertEquals(listOf(TrafficControl.SIGNALS, TrafficControl.STOP), n.map { it.control })
    }

    @Test
    fun phraseMentionsTheLight() {
        VoiceLang.english = false
        val m = Maneuver(1, Turn.RIGHT, 0, 90, 100.0, control = TrafficControl.SIGNALS)
        assertEquals("Στο φανάρι, στρίψε δεξιά", Phrases.capitalized(Phrases.action(m)))
        val s = Maneuver(1, Turn.LEFT, 0, -90, 100.0, control = TrafficControl.STOP)
        assertEquals("Στο ΣΤΟΠ, στρίψε αριστερά", Phrases.capitalized(Phrases.action(s)))
        // Σε κυκλικό κόμβο δεν λέγεται.
        val rb = Maneuver(1, Turn.ROUNDABOUT, 2, 0, 100.0, control = TrafficControl.SIGNALS)
        assertEquals("Στον κυκλικό κόμβο, πάρε την δεύτερη έξοδο", Phrases.capitalized(Phrases.action(rb)))
        VoiceLang.english = true
        assertEquals("at the traffic lights, turn right", Phrases.action(m))
        VoiceLang.english = false
    }

    @Test
    fun currentStreetFollowsLastTurn() {
        val r = route()
        r.startStreet = "Πανεπιστημίου"
        r.maneuvers.first().street = "Κολοκοτρώνη"
        assertEquals("Πανεπιστημίου", r.streetAt(50.0))
        assertEquals("Κολοκοτρώνη", r.streetAt(250.0))
    }
}
