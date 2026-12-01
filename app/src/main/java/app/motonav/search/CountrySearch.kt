package app.motonav.search

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.motonav.geo.Geo
import app.motonav.geo.LatLon
import app.motonav.i18n.tr
import app.motonav.i18n.trf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream

/**
 * Αναζήτηση χωρίς internet στις «Άλλες χώρες»: πόλεις/χωριά, δρόμοι και ταχυδρομικοί κώδικες ανά χώρα.
 * Τα αρχεία τα φτιάχνει μία φορά τον μήνα το GitHub (release «search-data» του public repo) και κατεβαίνουν
 * μαζί με τον χάρτη της χώρας: files/search/<κωδικός>.tsv. Γραμμές (δες tools/places/build_search_pbf.py):
 *     P|S|Z \t όνομα \t κλειδί \t lat \t lon \t είδος/περιοχή
 * Δεν φορτώνονται στη μνήμη (η Γερμανία έχει εκατοντάδες χιλιάδες δρόμους): διαβάζονται γραμμή-γραμμή.
 */
object CountrySearch {
    const val BASE_URL = "https://github.com/Mind-osc/motonav-/releases/download/search-data/"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    var progress by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    /** Αλλάζει μετά από κάθε κατέβασμα/σβήσιμο (για να ξανασχεδιαστεί η οθόνη). */
    var version by mutableStateOf(0)
        private set

    fun dir(c: Context) = File(c.applicationContext.filesDir, "search").apply { mkdirs() }
    fun file(c: Context, code: String) = File(dir(c), "$code.tsv")
    fun has(c: Context, code: String) = file(c, code).let { it.exists() && it.length() > 0 }
    fun delete(c: Context, code: String) { file(c, code).delete(); version++ }

    private val queue = ArrayDeque<String>()
    private var running = false

    /** Κατεβάζει (ή ενημερώνει) το αρχείο αναζήτησης μιας χώρας. Μπαίνουν στη σειρά, ένα-ένα. */
    fun download(c: Context, code: String, name: String) {
        val app = c.applicationContext
        synchronized(queue) {
            if (code in queue) return
            queue.addLast(code)
            if (running) return
            running = true
        }
        error = null
        scope.launch {
            while (true) {
                val next = synchronized(queue) { queue.removeFirstOrNull() ?: run { running = false; null } } ?: break
                runCatching { fetch(app, next, name) }.onFailure {
                    error = trf("Δεν κατέβηκε η αναζήτηση για {0}: {1}", name, it.message)
                }
            }
            progress = null
            version++
        }
    }

    /** Ενημέρωση: όσα αρχεία αναζήτησης είναι πάνω από 60 μέρες, ξανακατεβαίνουν (μαζί με τη μηνιαία ενημέρωση χαρτών). */
    fun refreshOld(c: Context) {
        val limit = System.currentTimeMillis() - 60L * 24 * 3600 * 1000
        dir(c).listFiles()?.filter { it.name.endsWith(".tsv") && it.lastModified() < limit }?.forEach { f ->
            val code = f.name.removeSuffix(".tsv")
            download(c, code, code.uppercase())
        }
    }

    private fun fetch(c: Context, code: String, name: String) {
        val target = file(c, code)
        val part = File(target.parentFile, "$code.tsv.part")
        val conn = URL("$BASE_URL$code.tsv.gz").openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = true
        conn.connectTimeout = 15_000
        conn.readTimeout = 30_000
        conn.setRequestProperty("User-Agent", "Streetwolf")
        try {
            if (conn.responseCode !in 200..299) throw java.io.IOException("HTTP ${conn.responseCode}")
            val total = conn.contentLengthLong
            var done = 0L
            val counting = object : java.io.FilterInputStream(conn.inputStream) {
                override fun read(b: ByteArray, off: Int, len: Int): Int {
                    val n = super.read(b, off, len)
                    if (n > 0) {
                        done += n
                        progress = trf("Αναζήτηση {0}: {1} MB{2}", name, done / 1_048_576, if (total > 0) " / ${total / 1_048_576} MB" else "")
                    }
                    return n
                }
            }
            GZIPInputStream(counting, 64 * 1024).use { inp -> part.outputStream().use { inp.copyTo(it, 64 * 1024) } }
            target.delete()
            if (!part.renameTo(target)) throw java.io.IOException(tr("δεν γράφτηκε το αρχείο"))
        } finally {
            conn.disconnect()
            part.delete()
        }
    }

    /** Μοιάζει με ταχυδρομικό κώδικα (π.χ. «80331», «104 31», «1010», «SW1A»): ψηφία, ίσως και γράμματα. */
    fun looksLikePostcode(q: String): Boolean {
        val t = q.replace(" ", "")
        return t.length in 3..8 && t.count { it.isDigit() } >= 3
    }

    private fun kindLabel(kind: String) = when (kind) {
        "city" -> tr("Πόλη")
        "town" -> tr("Κωμόπολη")
        "village" -> tr("Χωριό")
        "hamlet", "isolated_dwelling" -> tr("Οικισμός")
        "island" -> tr("Νησί")
        "suburb", "quarter", "neighbourhood" -> tr("Περιοχή")
        else -> tr("Τοποθεσία")
    }

    private class Hit(val score: Int, val dist: Double, val place: Place)

    /**
     * Ψάχνει στα αρχεία όλων των χωρών που έχεις κατεβάσει. Σειρά: ΤΚ (ακριβώς) · πόλη/χωριό · δρόμος,
     * και μέσα σε καθένα ό,τι ταιριάζει καλύτερα και είναι πιο κοντά.
     */
    fun search(c: Context, query: String, near: LatLon?, limit: Int = 15): List<Place> {
        val files = dir(c).listFiles { f -> f.name.endsWith(".tsv") }.orEmpty()
        if (files.isEmpty()) return emptyList()
        val q = PlaceParsers.normalize(query)
        if (q.length < 2) return emptyList()
        val qPc = query.replace(" ", "").lowercase()
        val pc = looksLikePostcode(query)
        val qb = PlaceParsers.stripStreetType(query).ifEmpty { q }
        val hits = ArrayList<Hit>()
        val offline = tr(" · χωρίς internet")
        for (f in files) {
            runCatching {
                f.bufferedReader(Charsets.UTF_8, 256 * 1024).useLines { lines ->
                    for (line in lines) {
                        if (line.length < 8) continue
                        val t = line[0]
                        // πεδία: 0 είδος, 1 όνομα, 2 κλειδί, 3 lat, 4 lon, 5 επιπλέον
                        val i1 = line.indexOf('\t', 2); if (i1 < 0) continue
                        val i2 = line.indexOf('\t', i1 + 1); if (i2 < 0) continue
                        val key = line.substring(i1 + 1, i2)
                        val score = when (t) {
                            'Z' -> when {
                                !pc -> continue
                                key == qPc -> 0
                                key.startsWith(qPc) -> 2
                                else -> continue
                            }
                            'P' -> when {
                                pc -> continue
                                key == q -> 1
                                key.startsWith(q) -> 3
                                q.length >= 3 && key.split(' ', '-').any { it.startsWith(q) } -> 4
                                else -> continue
                            }
                            'S' -> when {
                                pc || qb.length < 3 -> continue
                                key == qb || key == q -> 2
                                key.startsWith(qb) -> 4
                                key.split(' ', '-').any { it.startsWith(qb) } -> 5
                                else -> continue
                            }
                            else -> continue
                        }
                        val p = line.split('\t')
                        if (p.size < 5) continue
                        val lat = p[3].toDoubleOrNull() ?: continue
                        val lon = p[4].toDoubleOrNull() ?: continue
                        val extra = p.getOrElse(5) { "" }
                        val d = near?.let { Geo.distance(it, LatLon(lat, lon)) } ?: 0.0
                        val place = when (t) {
                            'Z' -> Place(p[1], listOf(tr("Ταχυδρομικός κώδικας"), extra).filter { it.isNotBlank() }.joinToString(" · ") + offline, lat, lon, "postcode")
                            'S' -> Place(p[1], listOf(tr("Οδός"), extra).filter { it.isNotBlank() }.joinToString(" · ") + offline, lat, lon, "street")
                            else -> Place(p[1], kindLabel(extra) + offline, lat, lon, extra)
                        }
                        hits += Hit(score, d, place)
                        // Πάρα πολλά (π.χ. «haupt» στη Γερμανία): κρατάμε τα καλύτερα, για να μη γεμίσει η μνήμη.
                        if (hits.size > 4000) {
                            hits.sortWith(compareBy<Hit> { it.score }.thenBy { it.dist })
                            while (hits.size > 500) hits.removeAt(hits.lastIndex)
                        }
                    }
                }
            }
        }
        return hits.sortedWith(compareBy<Hit> { it.score }.thenBy { it.dist }).take(limit).map { it.place }
    }
}
