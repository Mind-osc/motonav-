package app.motonav

import app.motonav.geo.LatLon
import app.motonav.routing.RoadKind
import app.motonav.routing.Turn
import app.motonav.routing.ValhallaClient
import app.motonav.routing.ValhallaParse
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ValhallaTest {
    private val leg1 = listOf(LatLon(37.9838, 23.7275), LatLon(37.99, 23.73), LatLon(38.0, 23.74))
    private val leg2 = listOf(LatLon(38.0, 23.74), LatLon(38.01, 23.75), LatLon(38.02, 23.76))

    private fun man(type: Int, begin: Int, street: String? = null, exits: Int = 0, highway: Boolean = false) = JSONObject()
        .put("type", type).put("begin_shape_index", begin).put("roundabout_exit_count", exits).put("highway", highway)
        .apply { if (street != null) put("street_names", JSONArray().put(street)) }

    @Test fun polylineRoundTrip() {
        val back = ValhallaParse.decode(ValhallaParse.encode(leg1 + LatLon(-12.345678, -98.765432)))
        assertEquals(4, back.size)
        assertEquals(-98.765432, back.last().lon, 1e-6)
        assertEquals(37.9838, back.first().lat, 1e-6)
    }

    @Test fun parsesLegsManeuversAndAlternates() {
        val trip = JSONObject()
            .put("summary", JSONObject().put("time", 1234.0))
            .put("legs", JSONArray()
                .put(JSONObject().put("shape", ValhallaParse.encode(leg1)).put("maneuvers", JSONArray().put(man(1, 0)).put(man(15, 1, "Συγγρού", highway = true)).put(man(5, 2))))
                .put(JSONObject().put("shape", ValhallaParse.encode(leg2)).put("maneuvers", JSONArray().put(man(1, 0)).put(man(26, 1, exits = 2)).put(man(4, 2)))))
        val json = JSONObject().put("trip", trip).put("alternates", JSONArray().put(JSONObject().put("trip", trip))).toString()
        val routes = ValhallaParse.routes(json)
        assertEquals(2, routes.size)
        val r = routes.first()
        assertEquals(5, r.points.size)
        assertEquals(1234.0, r.durationS, 0.0)
        assertEquals("Valhalla", r.source)
        val turns = r.maneuvers.map { it.turn }
        assertEquals(listOf(Turn.LEFT, Turn.ROUNDABOUT, Turn.ARRIVE), turns)
        assertEquals(1, r.maneuvers[0].pointIndex)
        assertEquals("Συγγρού", r.maneuvers[0].street)
        assertEquals(3, r.maneuvers[1].pointIndex)
        assertEquals(2, r.maneuvers[1].exit)
        assertEquals(RoadKind.MOTORWAY, r.roadKindAt(r.cumulative[1] + 1))
    }

    @Test fun longLegsAndRequest() {
        val athens = LatLon(37.98, 23.73)
        assertFalse(ValhallaClient.longLeg(listOf(athens, LatLon(40.64, 22.94))))
        assertTrue(ValhallaClient.longLeg(listOf(athens, LatLon(53.94, 21.08))))
        val req = JSONObject(ValhallaClient.request(listOf(athens, LatLon(53.94, 21.08)), 90f, avoidTolls = true, avoidMotorways = false, alternates = 2))
        assertEquals("auto", req.getString("costing"))
        assertEquals(0.0, req.getJSONObject("costing_options").getJSONObject("auto").getDouble("use_tolls"), 0.0)
        assertEquals(2, req.getInt("alternates"))
        assertEquals(90, req.getJSONArray("locations").getJSONObject(0).getInt("heading"))
    }
}
