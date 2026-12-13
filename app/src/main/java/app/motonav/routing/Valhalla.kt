package app.motonav.routing

import app.motonav.geo.Geo
import app.motonav.geo.LatLon
import app.motonav.i18n.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Μεγάλες αποστάσεις (π.χ. Αθήνα → Βαλτική): ο δωρεάν δημόσιος server Valhalla του OpenStreetMap (FOSSGIS).
 * Βγάζει διαδρομή σε όλη την Ευρώπη σε δευτερόλεπτα, χωρίς κλειδί, ενώ το BRouter σε τέτοιες αποστάσεις
 * αργεί τόσο που ο server του το κόβει. Μόνο για τη «Γρήγορη»: στροφές/χώμα μένουν στο BRouter.
 */
class ValhallaClient(private val url: String = URL_ROUTE) {
    suspend fun routes(points: List<LatLon>, headingDeg: Float?, avoidTolls: Boolean, avoidMotorways: Boolean, alternates: Int = 0): List<Route> =
        withContext(Dispatchers.IO) {
            val body = request(points, headingDeg, avoidTolls, avoidMotorways, alternates)
            val conn = URL(url).openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 15_000
                conn.readTimeout = 60_000
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("User-Agent", "Streetwolf (motorcycle navigation)")
                conn.outputStream.use { it.write(body.toByteArray()) }
                val code = conn.responseCode
                val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    val msg = runCatching { JSONObject(text).optString("error") }.getOrNull()?.takeIf { it.isNotBlank() } ?: "HTTP $code"
                    throw IOException("Valhalla: $msg")
                }
                ValhallaParse.routes(text)
            } finally {
                conn.disconnect()
            }
        }

    companion object {
        const val URL_ROUTE = "https://valhalla1.openstreetmap.de/route"

        /** Από τόσα km (σε ευθεία, σε κάποιο κομμάτι της διαδρομής) και πάνω η «Γρήγορη» πάει στο Valhalla. */
        const val LONG_LEG_M = 600_000.0

        fun longLeg(points: List<LatLon>): Boolean = points.zipWithNext().any { (a, b) -> Geo.distance(a, b) > LONG_LEG_M }

        /** Το σώμα του αιτήματος. Costing «auto»: το «motorcycle» του server έχει όριο 500 km. */
        fun request(points: List<LatLon>, headingDeg: Float?, avoidTolls: Boolean, avoidMotorways: Boolean, alternates: Int): String {
            val locs = JSONArray()
            points.forEachIndexed { i, p ->
                locs.put(JSONObject().put("lat", p.lat).put("lon", p.lon).apply {
                    put("type", if (i == 0 || i == points.lastIndex) "break" else "through")
                    if (i == 0 && headingDeg != null) put("heading", headingDeg.toInt()).put("heading_tolerance", 45)
                })
            }
            val auto = JSONObject()
                .put("use_tolls", if (avoidTolls) 0.0 else 0.5)
                .put("use_highways", if (avoidMotorways) 0.0 else 1.0)
            return JSONObject()
                .put("locations", locs)
                .put("costing", "auto")
                .put("costing_options", JSONObject().put("auto", auto))
                .put("directions_options", JSONObject().put("units", "kilometers").put("language", "el-GR"))
                .apply { if (alternates > 0) put("alternates", alternates) }
                .toString()
        }
    }
}

/** Ανάγνωση της απάντησης του Valhalla (χωρίς Android, για τεστ). */
object ValhallaParse {
    fun routes(json: String): List<Route> {
        val o = JSONObject(json)
        val trips = buildList {
            o.optJSONObject("trip")?.let { add(it) }
            val alts = o.optJSONArray("alternates") ?: JSONArray()
            for (i in 0 until alts.length()) alts.optJSONObject(i)?.optJSONObject("trip")?.let { add(it) }
        }
        if (trips.isEmpty()) throw RoutingException(tr("Δεν βρέθηκε διαδρομή."), RoutingException.Kind.OTHER)
        return trips.mapNotNull { runCatching { one(it) }.getOrNull() }
            .ifEmpty { throw RoutingException(tr("Δεν βρέθηκε διαδρομή."), RoutingException.Kind.OTHER) }
    }

    private fun one(trip: JSONObject): Route {
        val points = ArrayList<LatLon>()
        val maneuvers = ArrayList<Pair<Int, JSONObject>>()
        val legs = trip.optJSONArray("legs") ?: JSONArray()
        for (l in 0 until legs.length()) {
            val leg = legs.optJSONObject(l) ?: continue
            val shape = decode(leg.optString("shape"))
            if (shape.isEmpty()) continue
            // Τα σκέλη ενώνονται στο ίδιο σημείο: το πρώτο σημείο του επόμενου είναι το τελευταίο του προηγούμενου.
            val offset = if (points.isEmpty()) 0 else points.size - 1
            points.addAll(if (points.isEmpty()) shape else shape.drop(1))
            val ms = leg.optJSONArray("maneuvers") ?: JSONArray()
            for (i in 0 until ms.length()) ms.optJSONObject(i)?.let { maneuvers += (offset + it.optInt("begin_shape_index")) to it }
        }
        if (points.size < 2) throw RoutingException(tr("Δεν βρέθηκε διαδρομή."), RoutingException.Kind.OTHER)
        val cumulative = DoubleArray(points.size)
        for (i in 1 until points.size) cumulative[i] = cumulative[i - 1] + Geo.distance(points[i - 1], points[i])

        val out = ArrayList<Maneuver>()
        val motorway = ArrayList<Pair<Double, Double>>()
        maneuvers.forEachIndexed { k, (idx0, m) ->
            val idx = idx0.coerceIn(0, points.lastIndex)
            val type = m.optInt("type")
            val end = maneuvers.getOrNull(k + 1)?.first?.coerceIn(0, points.lastIndex) ?: points.lastIndex
            if (m.optBoolean("highway", false)) motorway += cumulative[idx] to cumulative[end]
            val turn = turnFor(type) ?: return@forEachIndexed
            val sign = m.optJSONObject("sign")
            out += Maneuver(
                pointIndex = idx,
                turn = turn,
                exit = if (turn == Turn.ROUNDABOUT) m.optInt("roundabout_exit_count", 0) else 0,
                angle = 0,
                atMeters = cumulative[idx],
                street = m.optJSONArray("street_names")?.optString(0)?.ifBlank { null },
                exitNumber = sign?.optJSONArray("exit_number_elements")?.optJSONObject(0)?.optString("text")?.ifBlank { null },
                signpost = sign?.optJSONArray("exit_toward_elements")?.optJSONObject(0)?.optString("text")?.ifBlank { null },
            )
        }
        out.sortBy { it.atMeters }
        out += Maneuver(points.lastIndex, Turn.ARRIVE, 0, 0, cumulative.last())

        val roadKinds = ArrayList<Pair<Double, RoadKind>>()
        var at = 0.0
        motorway.sortedBy { it.first }.forEach { (a, b) ->
            if (a > at) roadKinds += a to RoadKind.OTHER
            roadKinds += b to RoadKind.MOTORWAY
            at = b
        }
        if (at < cumulative.last()) roadKinds += cumulative.last() to RoadKind.OTHER

        val time = trip.optJSONObject("summary")?.optDouble("time", Double.NaN) ?: Double.NaN
        return Route(
            points = points,
            elevations = points.map { null },
            cumulative = cumulative,
            maneuvers = out,
            durationS = if (time.isNaN()) cumulative.last() / (80.0 / 3.6) else time,
            source = "Valhalla",
            roadKinds = roadKinds,
        )
    }

    /** Τύποι στροφών του Valhalla → οι δικές μας. Οι «συνέχισε ευθεία», «ξεκίνα» κ.λπ. δεν είναι στροφές. */
    fun turnFor(type: Int): Turn? = when (type) {
        9 -> Turn.SLIGHT_RIGHT
        10 -> Turn.RIGHT
        11 -> Turn.SHARP_RIGHT
        12, 13 -> Turn.UTURN
        14 -> Turn.SHARP_LEFT
        15 -> Turn.LEFT
        16 -> Turn.SLIGHT_LEFT
        18, 20 -> Turn.EXIT_RIGHT
        19, 21 -> Turn.EXIT_LEFT
        23 -> Turn.KEEP_RIGHT
        24 -> Turn.KEEP_LEFT
        26 -> Turn.ROUNDABOUT
        else -> null
    }

    /** Encoded polyline με ακρίβεια 6 δεκαδικών (μορφή του Valhalla). */
    fun decode(s: String): List<LatLon> {
        val out = ArrayList<LatLon>()
        var i = 0
        var lat = 0L
        var lon = 0L
        fun next(): Long {
            var result = 0L
            var shift = 0
            while (i < s.length) {
                val b = s[i++].code - 63
                result = result or ((b and 0x1f).toLong() shl shift)
                shift += 5
                if (b < 0x20) break
            }
            return if (result and 1L != 0L) (result shr 1).inv() else result shr 1
        }
        while (i < s.length) {
            lat += next()
            if (i > s.length) break
            lon += next()
            out += LatLon(lat / 1e6, lon / 1e6)
        }
        return out
    }

    fun encode(points: List<LatLon>): String {
        val sb = StringBuilder()
        var pLat = 0L
        var pLon = 0L
        fun put(v: Long) {
            var x = if (v < 0) (v shl 1).inv() else v shl 1
            while (x >= 0x20) { sb.append(((0x20 or (x and 0x1f).toInt()) + 63).toChar()); x = x shr 5 }
            sb.append((x + 63).toInt().toChar())
        }
        points.forEach {
            val la = Math.round(it.lat * 1e6)
            val lo = Math.round(it.lon * 1e6)
            put(la - pLat); put(lo - pLon)
            pLat = la; pLon = lo
        }
        return sb.toString()
    }
}
