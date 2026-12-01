package app.motonav

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import app.motonav.data.DisplayPrefs
import app.motonav.ui.LayoutPreset
import app.motonav.ui.slide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutAndPresetsTest {
    private val screen = Rect(0f, 0f, 1000f, 2000f)
    private val item = listOf(Rect(100f, 100f, 200f, 200f))

    @Test fun slideStopsAtObstacleEdge() {
        // Εμπόδιο δεξιά στα 300 (ήδη «φουσκωμένο» με το κενό): σέρνω +500 → σταματάει στα 100 (200→300).
        val obstacle = listOf(Rect(300f, 50f, 400f, 250f))
        assertEquals(100f, slide(item, Offset.Zero, Offset(500f, 0f), obstacle, screen), 0.01f)
    }

    @Test fun slidePassesObstacleInOtherLane() {
        // Εμπόδιο σε άλλο ύψος: δεν μπλοκάρει την οριζόντια κίνηση.
        val obstacle = listOf(Rect(300f, 500f, 400f, 600f))
        assertEquals(500f, slide(item, Offset.Zero, Offset(500f, 0f), obstacle, screen), 0.01f)
    }

    @Test fun slideStaysOnScreen() {
        assertEquals(-100f, slide(item, Offset.Zero, Offset(-500f, 0f), emptyList(), screen), 0.01f)
        assertEquals(1800f, slide(item, Offset.Zero, Offset(0f, 5000f), emptyList(), screen), 0.01f)
    }

    @Test fun slideUsesAlreadyMoved() {
        // Έχει ήδη μετακινηθεί +50: μέχρι το εμπόδιο στα 300 μένουν 50.
        val obstacle = listOf(Rect(300f, 50f, 400f, 250f))
        assertEquals(50f, slide(item, Offset(50f, 0f), Offset(500f, 0f), obstacle, screen), 0.01f)
    }

    @Test fun minimalPresetHidesExtras() {
        val d = LayoutPreset.MINIMAL.apply(DisplayPrefs())
        assertFalse(d.showGMeter)
        assertFalse(d.showLean)
        assertFalse(d.zoomButtons)
        assertTrue(d.showCompass)
    }

    @Test fun proPresetShowsAll() {
        val d = LayoutPreset.PRO.apply(DisplayPrefs())
        assertTrue(d.showGMeter && d.showLean && d.showAltitude && d.zoomButtons)
    }
}
