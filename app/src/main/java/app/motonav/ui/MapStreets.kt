package app.motonav.ui

import app.motonav.geo.Geo
import app.motonav.geo.LatLon
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.style.sources.VectorSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.LineString
import org.maplibre.geojson.MultiLineString
import kotlin.math.abs

/**
 * Το όνομα του δρόμου κατευθείαν από τα πλακίδια του χάρτη (OpenMapTiles «transportation_name»):
 * αμέσως, χωρίς internet. Μόνο στους δικούς μας χάρτες (πηγή «openmaptiles»).
 */
object MapStreets {
    class Road(val name: String, val line: List<LatLon>)

    /** Παίρνει τους δρόμους με όνομα από τα φορτωμένα πλακίδια. Στο main thread (MapLibre). */
    fun snapshot(map: MapLibreMap, english: Boolean): List<Road> {
        val src = map.style?.getSourceAs<VectorSource>("openmaptiles") ?: return emptyList()
        val feats = runCatching { src.querySourceFeatures(arrayOf("transportation_name"), null) }.getOrNull() ?: return emptyList()
        val out = ArrayList<Road>(feats.size)
        for (f in feats) {
            val name = nameOf(f, english) ?: continue
            when (val g = f.geometry()) {
                is LineString -> out += Road(name, g.coordinates().map { LatLon(it.latitude(), it.longitude()) })
                is MultiLineString -> g.coordinates().forEach { l -> out += Road(name, l.map { LatLon(it.latitude(), it.longitude()) }) }
                else -> {}
            }
        }
        return out
    }

    private fun str(f: Feature, k: String): String? =
        if (f.hasProperty(k)) runCatching { f.getStringProperty(k) }.getOrNull()?.takeIf { it.isNotBlank() } else null

    private fun nameOf(f: Feature, english: Boolean): String? {
        val name = if (english) str(f, "name:en") ?: str(f, "name:latin") ?: str(f, "name")
        else str(f, "name:el") ?: str(f, "name:nonlatin") ?: str(f, "name")
        return name ?: str(f, "ref")
    }

    /**
     * Ο δρόμος όπου είσαι: ο πιο κοντινός (≤ 25 m), με προτίμηση σε όσους πάνε προς την κατεύθυνσή σου
     * (για να μη «πιάνει» τον κάθετο στις διασταυρώσεις).
     */
    fun nearest(roads: List<Road>, at: LatLon, bearing: Double?): String? {
        var best: String? = null
        var bestScore = Double.MAX_VALUE
        val box = 0.0005 // ~50 m: γρήγορο φίλτρο πριν τους υπολογισμούς
        for (r in roads) {
            for (i in 0 until r.line.size - 1) {
                val a = r.line[i]
                val b = r.line[i + 1]
                if (minOf(a.lat, b.lat) - box > at.lat || maxOf(a.lat, b.lat) + box < at.lat) continue
                if (minOf(a.lon, b.lon) - box > at.lon || maxOf(a.lon, b.lon) + box < at.lon) continue
                val d = Geo.project(at, a, b).second
                if (d > 25.0) continue
                var score = d
                if (bearing != null && Geo.distance(a, b) > 3.0) {
                    var diff = abs(Geo.bearing(a, b) - bearing) % 180.0
                    if (diff > 90.0) diff = 180.0 - diff
                    if (diff > 40.0) score += 30.0
                }
                if (score < bestScore) { bestScore = score; best = r.name }
            }
        }
        return best
    }
}
