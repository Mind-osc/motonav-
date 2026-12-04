package app.motonav.routing

import app.motonav.geo.LatLon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Ονόματα δρόμων και φανάρια/ΣΤΟΠ στις στροφές, σε ΜΙΑ ερώτηση στο OpenStreetMap ανά 40 στροφές
 * (πριν ήταν δύο χωριστές). Ό,τι βρέθηκε κρατιέται σε μνήμη ανά διασταύρωση: σε νέα διαδρομή ή επανυπολογισμό
 * ρωτάμε μόνο για τις στροφές που δεν έχουμε ξαναδεί.
 */
object RouteOsmInfo {
    private class Known(val street: String?, val control: TrafficControl?, val hasStreet: Boolean)

    private const val CHUNK = 40
    private const val MAX = 160
    private const val CACHE_MAX = 3000
    private val cache = object : LinkedHashMap<String, Known>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Known>?) = size > CACHE_MAX
    }

    /** Η διασταύρωση (± ~11 m) και η κίνηση: η ίδια στροφή σε άλλη διαδρομή βγάζει το ίδιο κλειδί. */
    internal fun key(at: LatLon, turn: Turn) = String.format(Locale.US, "%.4f,%.4f,%s", at.lat, at.lon, turn.name)

    private val NAME_SKIP = setOf(Turn.ARRIVE, Turn.ROUNDABOUT, Turn.ROUNDABOUT_LEFT)

    /** [names]: και ονόματα (μόνο BRouter· το TomTom τα έχει ήδη). Επιστρέφει πόσες στροφές ρωτήθηκαν. */
    suspend fun fill(route: Route, names: Boolean): Int = withContext(Dispatchers.IO) {
        val wantControl = TrafficControls.candidates(route).toSet()
        val ms = route.maneuvers.filter { m ->
            (names && m.turn !in NAME_SKIP && m.street == null) || m in wantControl
        }.take(MAX)

        // Πρώτα ό,τι ξέρουμε ήδη.
        val misses = ArrayList<Maneuver>()
        for (m in ms) {
            val k = synchronized(cache) { cache[key(route.pointAt(m.atMeters), m.turn)] }
            if (k == null || (names && !k.hasStreet && m.turn !in NAME_SKIP)) { misses += m; continue }
            if (m.street == null && k.street != null) m.street = k.street
            if (m.control == null && m in wantControl) m.control = k.control
        }

        // Ο δρόμος από όπου ξεκινάς (για το «είσαι στην …»).
        val start = Maneuver(0, Turn.STRAIGHT, 0, 0, 0.0)
        val startProbe = if (names && route.startStreet == null && route.lengthM > 60.0)
            StreetNames.Probe(start, route.pointAt(20.0), route.pointAt(50.0)) else null

        var asked = 0
        val chunks = misses.chunked(CHUNK).ifEmpty { if (startProbe != null) listOf(emptyList()) else emptyList() }
        for ((n, chunk) in chunks.withIndex()) {
            val probes = chunk.filter { names && it.turn !in NAME_SKIP && it.street == null }
                .map { StreetNames.Probe(it, route.pointAt(it.atMeters + 25.0), route.pointAt(it.atMeters + 55.0)) } +
                listOfNotNull(startProbe.takeIf { n == 0 })
            val lights = chunk.filter { it in wantControl }
            if (probes.isEmpty() && lights.isEmpty()) continue
            val q = buildString {
                append("[out:json][timeout:25];(")
                probes.forEach { p -> append(String.format(Locale.US, "way(around:18,%.6f,%.6f)[highway][name];", p.a.lat, p.a.lon)) }
                lights.forEach { m ->
                    val p = route.pointAt(m.atMeters - 15.0)
                    append(String.format(Locale.US, "node(around:45,%.6f,%.6f)[highway~\"^(traffic_signals|stop)$\"];", p.lat, p.lon))
                }
                append(");out tags geom;")
            }
            val json = app.motonav.net.Overpass.query(q, 30_000)
            val ways = StreetNames.parse(json)
            val nodes = TrafficControls.parse(json)
            asked += chunk.size
            for (p in probes) StreetNames.match(p, ways)?.let { p.maneuver.street = it }
            for (m in lights) TrafficControls.match(route, m, nodes)?.let { m.control = it }
            synchronized(cache) {
                for (m in chunk) {
                    cache[key(route.pointAt(m.atMeters), m.turn)] = Known(m.street, m.control, hasStreet = names || m.street != null)
                }
            }
        }
        start.street?.let { route.startStreet = it }
        asked
    }
}
