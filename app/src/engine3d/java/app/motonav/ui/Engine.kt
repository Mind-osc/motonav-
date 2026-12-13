package app.motonav.ui

import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.PropertyValue
import org.maplibre.android.style.terrain.Terrain as Terrain3D

/** Μηχανή χάρτη με 3D έδαφος (δοκιμαστική εφαρμογή «Streetwolf 3D»). */
object Engine {
    const val HAS_3D = true

    /** Η γραμμή πίσω από το βελάκι κόβεται το πολύ ανά τόσα ms / μέτρα (η μηχανή αυτή την ξαναχτίζει σε κομμάτια). */
    const val TRIM_MS = 500L
    const val TRIM_M = 8.0

    fun setLoadMode(map: MapLibreMap) {
        runCatching { map.setTerrainLoadMode(org.maplibre.android.maps.TerrainLoadMode.BALANCED) }
    }

    fun setTerrain(style: Style, demSource: String?, exaggeration: Float) {
        runCatching { style.setTerrain(demSource?.let { Terrain3D(it, exaggeration) }) }
    }

    /** Σκιά/φως σκίασης: εδώ ως λίστα (πολλές κατευθύνσεις φωτός). */
    fun hillshadeColors(shadow: String, highlight: String): Array<PropertyValue<*>> = arrayOf(
        PropertyFactory.hillshadeShadowColor(arrayOf(shadow)),
        PropertyFactory.hillshadeHighlightColor(arrayOf(highlight)),
    )
}
