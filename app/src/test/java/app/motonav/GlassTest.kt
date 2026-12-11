package app.motonav

import app.motonav.ui.theme.Glass
import app.motonav.ui.theme.ThemeSettings
import app.motonav.ui.theme.resolveColors
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassTest {
    @Test fun glassMakesSurfacesTranslucentWithRim() {
        val off = resolveColors(ThemeSettings())
        val on = resolveColors(ThemeSettings(glass = true))
        assertTrue(off.base.surface.alpha > 0.99f)
        assertTrue(on.base.surface.alpha < 0.9f)
        assertTrue(on.base.border.alpha < 0.3f)
    }

    @Test fun moreFrostIsMoreOpaqueAndBlurrier() {
        val a = resolveColors(ThemeSettings(glass = true, glassFrost = 0f)).base.surface.alpha
        val b = resolveColors(ThemeSettings(glass = true, glassFrost = 1f)).base.surface.alpha
        assertTrue(b > a)
        assertTrue(Glass.blurFor(1f, 3f) > Glass.blurFor(0f, 3f))
    }
}
