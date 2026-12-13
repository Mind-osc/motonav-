package app.motonav

import androidx.car.app.navigation.model.LaneDirection
import app.motonav.car.CarLogic
import app.motonav.routing.RouteType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarLogicTest {
    @Test fun parsesCoordinatesAndLabels() {
        val a = CarLogic.parseNavigate("geo:37.9838,23.7275")!!
        assertEquals(37.9838, a.point!!.lat, 1e-9)
        assertNull(a.query)
        val b = CarLogic.parseNavigate("geo:0,0?q=38.25,21.73(Πάτρα)")!!
        assertEquals(21.73, b.point!!.lon, 1e-9)
        assertEquals("Πάτρα", b.label)
    }

    @Test fun parsesAddressQueries() {
        val a = CarLogic.parseNavigate("geo:0,0?q=Ερμού+10%2C+Αθήνα")!!
        assertNull(a.point)
        assertEquals("Ερμού 10, Αθήνα", a.query)
        val b = CarLogic.parseNavigate("google.navigation:q=Μετέωρα")!!
        assertEquals("Μετέωρα", b.query)
        assertNull(CarLogic.parseNavigate("https://example.com"))
        assertNull(CarLogic.parseNavigate("geo:0,0"))
    }

    @Test fun laneShapesAndRouteTypes() {
        assertEquals(LaneDirection.SHAPE_NORMAL_LEFT, CarLogic.laneShape("LEFT"))
        assertEquals(LaneDirection.SHAPE_STRAIGHT, CarLogic.laneShape(null))
        assertEquals(RouteType.TWISTY, CarLogic.nextRouteType(RouteType.FASTEST, traffic = false))
        assertEquals(RouteType.FASTEST, CarLogic.nextRouteType(RouteType.DIRT, traffic = false))
        assertEquals(RouteType.TRAFFIC, CarLogic.nextRouteType(RouteType.DIRT, traffic = true))
        assertEquals(2.0, CarLogic.zoomStep(2.0, 1), 0.0)
        assertEquals(-3.0, CarLogic.zoomStep(-3.0, -1), 0.0)
    }

    @Test fun overlayBoxesKeepTheSameGapEverywhere() {
        val gap = 12f
        val (sp, lim, cam) = CarLogic.layout(100f, 50f, 900f, 600f, gap, 72f, 72f, 200f, 48f)
        assertEquals(100f + gap, sp.left)
        assertEquals(600f - gap, sp.bottom)
        assertEquals(gap, lim!!.left - sp.right)
        assertEquals(sp.bottom, lim.bottom)
        assertEquals(50f + gap, cam!!.top)
        assertEquals(sp.left, cam.left)
        assertTrue(cam.bottom < sp.top)
    }
}
