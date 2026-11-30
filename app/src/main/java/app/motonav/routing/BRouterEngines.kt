package app.motonav.routing

import android.content.Context
import android.os.Bundle
import app.motonav.i18n.tr
import btools.router.FormatJson
import btools.router.RoutingContext
import btools.router.RoutingEngine
import btools.router.RoutingParamCollector
import btools.routingapp.IBRouterService
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

/**
 * Η μηχανή BRouter μέσα στο Streetwolf (ίδια με της εφαρμογής BRouter, βλ. το module brouter).
 * Δέχεται τις ίδιες παραμέτρους (Bundle) με την υπηρεσία της εφαρμογής, άρα όλος ο υπόλοιπος κώδικας μένει ίδιος.
 */
class EmbeddedBRouter(context: Context) {
    private val app = context.applicationContext
    private val profilesDir = File(app.filesDir, "brouter/profiles2")

    /** lookups.dat και προφίλ από τα assets, μία φορά ανά έκδοση της εφαρμογής. */
    private fun ensureProfiles() {
        val stamp = File(profilesDir, ".version")
        val ver = app.packageManager.getPackageInfo(app.packageName, 0).lastUpdateTime.toString()
        if (stamp.exists() && stamp.readText() == ver) return
        profilesDir.mkdirs()
        for (name in listOf("lookups.dat", "car-vario.brf", "moto-dirt.brf")) {
            app.assets.open("brouter/$name").use { inp -> File(profilesDir, name).outputStream().use { inp.copyTo(it) } }
        }
        stamp.writeText(ver)
    }

    private fun profileFile(params: Bundle): File {
        params.getString("remoteProfile")?.let { text ->
            val f = File(profilesDir, "remote-${sha1(text).take(12)}.brf")
            if (!f.exists()) f.writeText(text)
            return f
        }
        // Τα car-fast / car-eco της εφαρμογής BRouter είναι το car-vario με άλλο vmax (το δίνουμε εμείς).
        return File(profilesDir, "car-vario.brf")
    }

    fun track(params: Bundle): String {
        ensureProfiles()
        val collector = RoutingParamCollector()
        val waypoints = collector.getWayPointList(params.getString("lonlats") ?: return "no points!")
        if (waypoints.size < 2) return "we need two lat/lon points at least!"
        val rc = RoutingContext()
        rc.localFunction = profileFile(params).absolutePath
        rc.rawTrackPath = null
        val skip = setOf("lonlats", "remoteProfile", "profile", "extraParams", "maxRunningTime")
        val map = HashMap<String, String>()
        for (k in params.keySet()) if (k !in skip) params.getString(k)?.let { map[k] = it }
        collector.setParams(rc, waypoints, map)
        params.getString("extraParams")?.takeIf { it.isNotBlank() }?.let {
            collector.setProfileParams(rc, collector.getUrlParams(it))
        }
        val maxMs = (params.getString("maxRunningTime")?.toLongOrNull() ?: 60L) * 1000L
        val engine = RoutingEngine(null, null, RoutingData.dir(app), waypoints, rc, RoutingEngine.BROUTER_ENGINEMODE_ROUTING)
        engine.quite = true
        engine.doRun(maxMs)
        engine.errorMessage?.let { return it }
        val track = engine.foundTrack ?: return tr("Δεν βρέθηκε διαδρομή.")
        return FormatJson(rc).format(track)
    }
}

/**
 * Διαδρομή από τον δημόσιο server του BRouter (brouter.de), όταν δεν υπάρχουν δεδομένα στο κινητό
 * ούτε η εφαρμογή BRouter. Θέλει internet. Ίδιες παράμετροι, ίδια απάντηση (GeoJSON με οδηγίες).
 */
object OnlineBRouter {
    private const val URL_ROUTE = "https://brouter.de/brouter"
    private const val URL_PROFILE = "https://brouter.de/brouter/profile"
    private val uploaded = HashMap<String, String>()

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun http(url: String, body: String? = null): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 90_000
        conn.setRequestProperty("User-Agent", "Streetwolf")
        try {
            if (body != null) {
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "text/plain; charset=utf-8")
                conn.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            return code to text
        } finally {
            conn.disconnect()
        }
    }

    /** Το δικό μας προφίλ (moto-dirt) ανεβαίνει μία φορά και παίρνει όνομα «custom_…». */
    private fun uploadProfile(text: String, fresh: Boolean): String {
        val key = sha1(text)
        if (!fresh) uploaded[key]?.let { return it }
        val (code, body) = http(URL_PROFILE, text)
        val id = runCatching { JSONObject(body).optString("profileid") }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: throw java.io.IOException(runCatching { JSONObject(body).optString("error") }.getOrNull()?.takeIf { it.isNotBlank() } ?: "HTTP $code")
        uploaded[key] = id
        return id
    }

    fun track(params: Bundle, freshProfile: Boolean = false): String {
        val q = StringBuilder()
        fun add(k: String, v: String?) { if (!v.isNullOrBlank()) q.append(if (q.isEmpty()) "?" else "&").append(k).append('=').append(enc(v)) }
        add("lonlats", params.getString("lonlats"))
        val remote = params.getString("remoteProfile")
        add("profile", if (remote != null) uploadProfile(remote, freshProfile) else params.getString("profile"))
        add("alternativeidx", params.getString("alternativeidx") ?: "0")
        add("format", "geojson")
        add("timode", params.getString("timode"))
        add("heading", params.getString("heading"))
        add("nogos", params.getString("nogos"))
        params.getString("extraParams")?.split('&')?.filter { '=' in it }?.forEach {
            add("profile:" + it.substringBefore('='), it.substringAfter('='))
        }
        // Ο server (brouter.de) κόβει αιτήματα όταν είναι φορτωμένος («operation killed by thread-priority-watchdog»,
        // 503/429): ξαναδοκιμάζουμε μόνοι μας, με παύση 2″ και 5″.
        var code = 0
        var body = ""
        for ((attempt, pause) in listOf(0L, 2_000L, 5_000L).withIndex()) {
            if (pause > 0) Thread.sleep(pause)
            val r = runCatching { http(URL_ROUTE + q) }.getOrElse { e -> if (attempt == 2) throw e else (0 to (e.message ?: "")) }
            code = r.first; body = r.second
            if (code in 200..299 && body.trimStart().startsWith("{")) return body
            if (!busy(code, body)) break
        }
        // Το ανεβασμένο προφίλ λήγει στον server: ξανά μία φορά.
        if (remote != null && !freshProfile && "profile" in body.lowercase()) return track(params, freshProfile = true)
        if (busy(code, body)) return SERVER_BUSY + body.take(120)
        return body.ifBlank { "HTTP $code" }
    }

    /** Μήνυμα για «ο server είναι φορτωμένος» (το αναγνωρίζει η εφαρμογή και δείχνει ελληνικό μήνυμα). */
    const val SERVER_BUSY = "server busy: "

    private fun busy(code: Int, body: String): Boolean {
        val b = body.lowercase()
        return code == 503 || code == 429 || code == 502 || code == 504 || "watchdog" in b || "killed" in b || "timeout" in b || "timed out" in b
    }
}

/**
 * Μία «υπηρεσία BRouter» για όλο τον υπόλοιπο κώδικα, που διαλέγει μόνη της:
 * 1. η μηχανή μέσα στο Streetwolf, αν υπάρχουν στο κινητό τα δεδομένα για τη διαδρομή,
 * 2. η εφαρμογή BRouter, αν είναι εγκατεστημένη (όπως μέχρι τώρα),
 * 3. ο server του BRouter, αν υπάρχει internet.
 * Αν μία πηγή δεν έχει δεδομένα για την περιοχή, δοκιμάζει την επόμενη.
 */
class RoutingSources(
    private val context: Context,
    private val appService: () -> IBRouterService?,
) : IBRouterService.Stub() {
    private val embedded = EmbeddedBRouter(context)

    /** Από πού βγήκε η τελευταία διαδρομή (για το μήνυμα στην κάρτα). */
    var lastSource: String? = null
        private set

    private fun noData(result: String?): Boolean {
        val m = result?.lowercase() ?: return true
        return "datafile" in m || ".rd5" in m || "segment" in m
    }

    /** Βγήκε διαδρομή (GeoJSON/GPX); αλλιώς είναι μήνυμα λάθους. */
    private fun isTrack(result: String?): Boolean {
        val t = result?.trimStart() ?: return false
        return t.startsWith("{") || t.startsWith("<")
    }

    override fun getTrackFromParams(params: Bundle): String? {
        val points = params.getString("lonlats")?.split('|')?.mapNotNull { p ->
            val parts = p.split(',')
            val lon = parts.getOrNull(0)?.trim()?.toDoubleOrNull()
            val lat = parts.getOrNull(1)?.trim()?.toDoubleOrNull()
            if (lon != null && lat != null) app.motonav.geo.LatLon(lat, lon) else null
        }.orEmpty()
        var last: String? = null
        if (points.isNotEmpty() && RoutingData.covers(context, points)) {
            last = runCatching { embedded.track(Bundle(params)) }.getOrElse { it.message ?: it.toString() }
            if (isTrack(last)) { lastSource = "embedded"; return last }
        }
        appService()?.let { s ->
            // Η εφαρμογή BRouter: μόνο αν έβγαλε διαδρομή. Με οποιοδήποτε λάθος (χωρίς δεδομένα για εκεί,
            // «operation killed by thread-priority-watchdog» κ.λπ.) πάμε στον server.
            val r = runCatching { s.getTrackFromParams(Bundle(params)) }.getOrElse { it.message ?: it.toString() }
            if (isTrack(r)) { lastSource = "app"; return r }
            if (last == null || noData(last)) last = r
        }
        if (RoutingData.online(context)) {
            last = runCatching { OnlineBRouter.track(Bundle(params)) }.getOrElse { it.message ?: it.toString() }
            lastSource = "online"
            return last
        }
        // Τίποτα: χωρίς internet και χωρίς δεδομένα για εδώ.
        return last?.takeIf { !noData(it) } ?: "datafile missing: ${RoutingData.tilesFor(points).filter { !RoutingData.has(context, it) }.joinToString()}.rd5"
    }
}

internal fun sha1(s: String): String =
    MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
