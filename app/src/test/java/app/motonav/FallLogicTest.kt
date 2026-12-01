package app.motonav

import app.motonav.safety.FallLogic
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FallLogicTest {
    @Test fun impactThenStillAlarms() {
        val f = FallLogic()
        assertFalse(f.onSpeed(0, 60.0))
        f.onAccelG(1_000, 6.0)
        assertFalse(f.onSpeed(2_000, 1.0))
        assertFalse(f.onSpeed(10_000, 0.5))
        assertTrue(f.onSpeed(17_500, 0.0))
    }

    @Test fun potholeWhileRidingNoAlarm() {
        val f = FallLogic()
        f.onSpeed(0, 70.0)
        f.onAccelG(500, 5.0)
        assertFalse(f.onSpeed(1_500, 65.0))
        assertFalse(f.onSpeed(20_000, 0.0)) // σταμάτησες αργότερα σε φανάρι: όχι πτώση
        assertFalse(f.onSpeed(40_000, 0.0))
    }

    @Test fun droppedPhoneWhileParkedNoAlarm() {
        val f = FallLogic()
        f.onAccelG(1_000, 8.0) // δεν κινιόσουν
        assertFalse(f.onSpeed(20_000, 0.0))
    }

    @Test fun smallBumpsIgnored() {
        val f = FallLogic()
        f.onSpeed(0, 50.0)
        f.onAccelG(500, 2.5)
        assertFalse(f.onSpeed(20_000, 0.0))
    }
}
