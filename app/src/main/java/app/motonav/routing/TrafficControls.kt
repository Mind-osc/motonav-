package app.motonav.routing

import app.motonav.geo.LatLon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale

/**
 * Φανάρια και ΣΤΟΠ στις στροφές, για οδηγίες όπως «Στο φανάρι, στρίψε δεξιά».
 * Ρωτάμε το OpenStreetMap (Overpass) για σημεία highway=traffic_signals / highway=stop γύρω από κάθε στροφή
 * και κρατάμε μόνο όσα είναι πάνω στον δικό μας δρόμο, λίγο πριν ή πάνω στη διασταύρωση
 * (όχι π.χ. ΣΤΟΠ στον κάθετο δρόμο). Θέλει internet· χωρίς αυτό οι οδηγίες μένουν όπως ήταν.
 */
object TrafficControls {
    class Node(val at: LatLon, val control: TrafficControl)

    private const val CHUNK = 40
    private const val MAX_MANEUVERS = 160
    /** Πόσο πριν από τη διασταύρωση ψάχνουμε (τα φανάρια στο OSM μπαίνουν συχνά στη γραμμή στάσης). */
    private const val BEFORE_M = 45.0
    private const val AFTER_M = 8.0
    /** Πόσο μακριά από τη γραμμή μας μετράει ακόμα ως «πάνω στον δρόμο μας». */
    private const val ON_ROAD_M = 9.0

    private val TURNS = setOf(
        Turn.LEFT, Turn.SLIGHT_LEFT, Turn.SHARP_LEFT, Turn.RIGHT, Turn.SLIGHT_RIGHT, Turn.SHARP_RIGHT, Turn.UTURN,
    )

    fun candidates(route: Route): List<Maneuver> =
        route.maneuvers.filter { it.turn in TURNS && it.control == null }.take(MAX_MANEUVERS)

    fun query(route: Route, ms: List<Maneuver>): String = buildString {
        append("[out:json][timeout:25];(")
        ms.forEach { m ->
            val p = route.pointAt(m.atMeters - 15.0)
            append(String.format(Locale.US, "node(around:45,%.6f,%.6f)[highway~\"^(traffic_signals|stop)$\"];", p.lat, p.lon))
        }
        append(");out;")
    }

    fun parse(json: String): List<Node> {
        val els = JSONObject(json).optJSONArray("elements") ?: return emptyList()
        val out = ArrayList<Node>()
        for (i in 0 until els.length()) {
            val o = els.optJSONObject(i) ?: continue
            val kind = when (o.optJSONObject("tags")?.optString("highway")) {
                "traffic_signals" -> TrafficControl.SIGNALS
                "stop" -> TrafficControl.STOP
                else -> continue
            }
            if (!o.has("lat") || !o.has("lon")) continue
            out += Node(LatLon(o.getDouble("lat"), o.getDouble("lon")), kind)
        }
        return out
    }

    /** Φανάρι ή ΣΤΟΠ πάνω στη γραμμή μας, από [BEFORE_M] πριν ως [AFTER_M] μετά τη στροφή. Το φανάρι κερδίζει. */
    fun match(route: Route, m: Maneuver, nodes: List<Node>): TrafficControl? {
        val approach = route.slice(maxOf(0.0, m.atMeters - BEFORE_M), minOf(route.lengthM, m.atMeters + AFTER_M))
        if (approach.size < 2) return null
        val on = nodes.filter { n -> distToLine(n.at, approach) <= ON_ROAD_M }
        return when {
            on.any { it.control == TrafficControl.SIGNALS } -> TrafficControl.SIGNALS
            on.any { it.control == TrafficControl.STOP } -> TrafficControl.STOP
            else -> null
        }
    }

    private fun distToLine(p: LatLon, line: List<LatLon>): Double {
        var best = Double.MAX_VALUE
        for (i in 0 until line.size - 1) {
            val d = app.motonav.geo.Geo.project(p, line[i], line[i + 1]).second
            if (d < best) best = d
        }
        return best
    }

    /** Συμπληρώνει φανάρια/ΣΤΟΠ πάνω στις κινήσεις. Επιστρέφει πόσα βρήκε. */
    suspend fun fill(route: Route): Int = withContext(Dispatchers.IO) {
        var found = 0
        for (chunk in candidates(route).chunked(CHUNK)) {
            val nodes = parse(app.motonav.net.Overpass.query(query(route, chunk), 30_000))
            for (m in chunk) {
                match(route, m, nodes)?.let { m.control = it; found++ }
            }
        }
        found
    }
}
