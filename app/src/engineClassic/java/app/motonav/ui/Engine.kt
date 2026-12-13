package app.motonav.ui

import android.graphics.Color
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.PropertyValue

/** Η κανονική, σταθερή μηχανή χάρτη (MapLibre): χωρίς 3D έδαφος. */
object Engine {
    const val HAS_3D = false

    /** Η γραμμή πίσω από το βελάκι κόβεται σε κάθε ενημέρωση (όπως πάντα). */
    const val TRIM_MS = 0L
    const val TRIM_M = 0.0

    fun setLoadMode(map: MapLibreMap) = Unit

    fun setTerrain(style: Style, demSource: String?, exaggeration: Float) = Unit

    fun hillshadeColors(shadow: String, highlight: String): Array<PropertyValue<*>> = arrayOf(
        PropertyFactory.hillshadeShadowColor(Color.parseColor(shadow)),
        PropertyFactory.hillshadeHighlightColor(Color.parseColor(highlight)),
    )
}
