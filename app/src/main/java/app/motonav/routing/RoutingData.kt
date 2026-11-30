package app.motonav.routing

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.motonav.geo.LatLon
import app.motonav.i18n.tr
import app.motonav.i18n.trf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.floor

/**
 * Δεδομένα διαδρομών χωρίς internet (.rd5 του BRouter, ένα αρχείο ανά τετράγωνο 5°×5°),
 * που τα κατεβάζει το ίδιο το Streetwolf: δεν χρειάζεται η εφαρμογή BRouter.
 */
object RoutingData {
    const val BASE_URL = "https://brouter.de/brouter/segments4/"
    /** Αντίγραφο στο GitHub (release «routing-data» του public repo): πρώτα από εκεί, μετά από το brouter.de. */
    const val MIRROR_URL = "https://github.com/Mind-osc/motonav-/releases/download/routing-data/"

    /**
     * Ανοίγει σύνδεση για ένα τετράγωνο: πρώτα το αντίγραφο στο GitHub, αλλιώς το brouter.de
     * (π.χ. όταν το brouter.de δεν βρίσκεται: «Unable to resolve host»). null = δεν υπάρχει πουθενά (θάλασσα).
     */
    private fun open(tile: String, method: String = "GET"): HttpURLConnection? {
        var last: Exception? = null
        var missing = 0
        val urls = listOf(MIRROR_URL, BASE_URL)
        for (base in urls) {
            val conn = URL("$base$tile.rd5").openConnection() as HttpURLConnection
            conn.requestMethod = method
            conn.instanceFollowRedirects = true
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.setRequestProperty("User-Agent", "Streetwolf")
            try {
                val code = conn.responseCode
                if (code in 200..299) return conn
                conn.disconnect()
                if (code == 404) missing++ else last = java.io.IOException("HTTP $code")
            } catch (e: Exception) {
                conn.disconnect()
                last = e
            }
        }
        if (missing == urls.size) return null
        // Αν το ένα έλειπε (404) και το άλλο δεν απάντησε, δεν ξέρουμε: λάθος.
        throw last ?: java.io.IOException("HTTP 404")
    }

    /** Τα τετράγωνα που καλύπτουν όλη την Ελλάδα (και την Κέρκυρα, και τη νότια Κρήτη). */
    val GREECE = listOf("E20_N35", "E20_N40", "E25_N35", "E25_N40", "E15_N35", "E20_N30")

    /** Άνοιγμα της οθόνης «Χάρτες χωρίς internet» από την κάρτα διαδρομής. */
    var openOfflineScreen by mutableStateOf(false)

    var progress by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    /** Αλλάζει σε κάθε αλλαγή αρχείων, για να ξαναδιαβάσει η οθόνη. */
    var version by mutableStateOf(0)
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    fun dir(c: Context): File =
        File(c.applicationContext.getExternalFilesDir(null) ?: c.applicationContext.filesDir, "brouter/segments4").apply { mkdirs() }

    fun file(c: Context, tile: String) = File(dir(c), "$tile.rd5")

    fun has(c: Context, tile: String) = file(c, tile).let { it.exists() && it.length() > 0 }

    fun hasAny(c: Context) = dir(c).listFiles { f -> f.name.endsWith(".rd5") }?.isNotEmpty() == true

    fun sizeBytes(c: Context, tiles: List<String> = GREECE) = tiles.sumOf { file(c, it).takeIf { f -> f.exists() }?.length() ?: 0L }

    fun updatedAt(c: Context, tiles: List<String> = GREECE) = tiles.mapNotNull { file(c, it).takeIf { f -> f.exists() }?.lastModified() }.maxOrNull()

    /** Το τετράγωνο ενός σημείου, όπως τα ονομάζει το BRouter (π.χ. E20_N35). */
    fun tileOf(lat: Double, lon: Double): String {
        val lo = (floor(lon / 5.0) * 5).toInt()
        val la = (floor(lat / 5.0) * 5).toInt()
        return (if (lo < 0) "W${-lo}" else "E$lo") + "_" + (if (la < 0) "S${-la}" else "N$la")
    }

    /** Τα τετράγωνα που χρειάζεται μια διαδρομή: τα σημεία της και η ευθεία ανάμεσά τους (ανά ~10 km). */
    fun tilesFor(points: List<LatLon>): Set<String> {
        val out = LinkedHashSet<String>()
        for (i in points.indices) {
            val a = points[i]
            out += tileOf(a.lat, a.lon)
            if (i + 1 < points.size) {
                val b = points[i + 1]
                val steps = (maxOf(kotlin.math.abs(b.lat - a.lat), kotlin.math.abs(b.lon - a.lon)) / 0.1).toInt()
                for (s in 1 until steps) {
                    val t = s.toDouble() / steps
                    out += tileOf(a.lat + (b.lat - a.lat) * t, a.lon + (b.lon - a.lon) * t)
                }
            }
        }
        return out
    }

    /** Τα τετράγωνα που καλύπτουν ένα ορθογώνιο (νότος, δύση, βορράς, ανατολή), π.χ. μια χώρα. */
    fun tilesForBounds(b: DoubleArray): List<String> {
        val out = LinkedHashSet<String>()
        var la = floor(b[0] / 5.0) * 5
        while (la < b[2]) {
            var lo = floor(b[1] / 5.0) * 5
            while (lo < b[3]) { out += tileOf(la + 0.1, lo + 0.1); lo += 5 }
            la += 5
        }
        return out.toList()
    }

    fun covers(c: Context, points: List<LatLon>) = tilesFor(points).all { has(c, it) }

    fun online(c: Context): Boolean {
        val cm = c.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    val busy get() = job?.isActive == true

    /** Πόσα MB είναι τα τετράγωνα στον server (για να το ξέρεις πριν κατεβάσεις). */
    fun remoteSize(tile: String): Long = runCatching {
        val conn = open(tile, "HEAD") ?: return@runCatching 0L
        try { conn.contentLengthLong.coerceAtLeast(0) } finally { conn.disconnect() }
    }.getOrDefault(0L)

    /** Κατεβάζει (ή ενημερώνει) τα τετράγωνα, ένα-ένα, σε .part και μετά στη θέση τους. */
    fun download(c: Context, tiles: List<String> = GREECE) {
        if (busy) return
        val app = c.applicationContext
        error = null
        job = scope.launch {
            try {
                tiles.forEachIndexed { i, tile ->
                    val target = file(app, tile)
                    val part = File(target.parentFile, "$tile.rd5.part")
                    val conn = open(tile) ?: return@forEachIndexed // θάλασσα: δεν υπάρχει αρχείο
                    try {
                        val total = conn.contentLengthLong
                        var done = 0L
                        conn.inputStream.use { inp ->
                            part.outputStream().use { out ->
                                val buf = ByteArray(64 * 1024)
                                var last = 0L
                                while (true) {
                                    val n = inp.read(buf)
                                    if (n < 0) break
                                    out.write(buf, 0, n)
                                    done += n
                                    if (done - last > 512 * 1024) {
                                        last = done
                                        progress = trf("Δεδομένα διαδρομών {0}/{1} · {2} MB{3}", i + 1, tiles.size, done / 1_048_576,
                                            if (total > 0) " / ${total / 1_048_576} MB" else "")
                                    }
                                }
                            }
                        }
                        if (total > 0 && part.length() != total) throw java.io.IOException(tr("το αρχείο κόπηκε"))
                        target.delete()
                        if (!part.renameTo(target)) throw java.io.IOException(tr("δεν γράφτηκε το αρχείο"))
                        version++
                    } finally {
                        conn.disconnect()
                        part.delete()
                    }
                }
            } catch (e: Exception) {
                error = trf("Δεν κατέβηκαν τα δεδομένα διαδρομών: {0}", e.message)
            } finally {
                progress = null
                version++
            }
        }
    }

    fun delete(c: Context, tiles: List<String> = GREECE) {
        if (busy) return
        tiles.forEach { file(c, it).delete() }
        version++
    }
}
