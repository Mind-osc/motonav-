package app.motonav.trips

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.motonav.geo.LatLon
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import app.motonav.i18n.tr

/** Μια διαδρομή που έκανες και την κράτησες με όνομα (π.χ. «Σπίτι μέσω Πάρνηθας»). Την ξανακάνεις με «Ακολούθησε». */
data class SavedRoute(val id: String, val name: String, val lengthM: Double, val createdMs: Long)

/** Αποθηκευμένες διαδρομές: ένα GPX η καθεμιά, στο κινητό (files/routes/), και μια λίστα με τα ονόματα. */
object SavedRoutes {
    var list by mutableStateOf<List<SavedRoute>>(emptyList())
        private set
    private var loaded = false

    private fun dir(c: Context) = File(c.filesDir, "routes").apply { mkdirs() }
    private fun index(c: Context) = File(dir(c), "index.json")
    fun file(c: Context, id: String) = File(dir(c), "$id.gpx")

    fun load(c: Context) {
        if (loaded) return
        loaded = true
        list = runCatching {
            val a = JSONArray(index(c).readText())
            (0 until a.length()).mapNotNull { i ->
                a.optJSONObject(i)?.let { o -> SavedRoute(o.getString("id"), o.optString("name"), o.optDouble("len"), o.optLong("at")) }
            }.filter { file(c, it.id).exists() }
        }.getOrDefault(emptyList())
    }

    private fun write(c: Context) {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("id", it.id).put("name", it.name).put("len", it.lengthM).put("at", it.createdMs)) }
        runCatching { index(c).writeText(a.toString()) }
    }

    /** Αντιγράφει το GPX μιας καταγραφής και το κρατάει με όνομα. */
    fun saveFromGpx(c: Context, gpx: File, name: String, lengthM: Double): SavedRoute? {
        load(c)
        val id = "r" + System.currentTimeMillis()
        return runCatching {
            gpx.copyTo(file(c, id), overwrite = true)
            val r = SavedRoute(id, name.trim().ifBlank { tr("Διαδρομή") }.take(40), lengthM, System.currentTimeMillis())
            list = listOf(r) + list
            write(c)
            r
        }.getOrNull()
    }

    fun rename(c: Context, id: String, name: String) {
        load(c)
        list = list.map { if (it.id == id) it.copy(name = name.trim().take(40).ifBlank { it.name }) else it }
        write(c)
    }

    fun delete(c: Context, id: String) {
        load(c)
        runCatching { file(c, id).delete() }
        runCatching { planFile(c, id).delete() }
        list = list.filterNot { it.id == id }
        write(c)
    }

    fun points(c: Context, id: String): List<LatLon> =
        runCatching { Gpx.parse(file(c, id).readText()).map { it.position } }.getOrDefault(emptyList())

    /** Τα σημεία που πάτησες στον editor (για να ξανανοίξει για αλλαγές): files/routes/<id>.plan.json */
    fun planFile(c: Context, id: String) = File(dir(c), "$id.plan.json")

    fun hasPlan(c: Context, id: String) = planFile(c, id).exists()

    /** Διαδρομή από τον editor: GPX με όλη τη γραμμή (και υψόμετρα) + τα σημεία και ο τύπος. */
    fun savePlanned(
        c: Context, name: String, line: List<LatLon>, ele: List<Double?>, lengthM: Double,
        waypoints: List<Pair<LatLon, String?>>, type: String, replaceId: String? = null,
    ): SavedRoute? {
        load(c)
        val id = replaceId ?: ("r" + System.currentTimeMillis())
        return runCatching {
            val safe = name.trim().ifBlank { tr("Διαδρομή") }.take(40)
            val esc = safe.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            val sb = StringBuilder()
            sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<gpx version=\"1.1\" creator=\"Streetwolf\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n")
            waypoints.forEachIndexed { i, (p, n) ->
                sb.append(String.format(java.util.Locale.US, "<wpt lat=\"%.6f\" lon=\"%.6f\"><name>%s</name></wpt>\n", p.lat, p.lon,
                    (n ?: "${i + 1}").replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")))
            }
            sb.append("<trk><name>").append(esc).append("</name><trkseg>\n")
            line.forEachIndexed { i, p ->
                val e = ele.getOrNull(i)
                if (e != null) sb.append(String.format(java.util.Locale.US, "<trkpt lat=\"%.6f\" lon=\"%.6f\"><ele>%.1f</ele></trkpt>\n", p.lat, p.lon, e))
                else sb.append(String.format(java.util.Locale.US, "<trkpt lat=\"%.6f\" lon=\"%.6f\"/>\n", p.lat, p.lon))
            }
            sb.append("</trkseg></trk>\n</gpx>\n")
            file(c, id).writeText(sb.toString())
            val wp = JSONArray()
            waypoints.forEach { (p, n) -> wp.put(JSONObject().put("lat", p.lat).put("lon", p.lon).apply { if (n != null) put("name", n) }) }
            planFile(c, id).writeText(JSONObject().put("type", type).put("points", wp).toString())
            val r = SavedRoute(id, safe, lengthM, System.currentTimeMillis())
            list = listOf(r) + list.filterNot { it.id == id }
            write(c)
            r
        }.getOrNull()
    }

    /** Τα σημεία και ο τύπος μιας διαδρομής του editor. null αν δεν φτιάχτηκε εκεί. */
    fun plan(c: Context, id: String): Pair<List<Pair<LatLon, String?>>, String>? = runCatching {
        val o = JSONObject(planFile(c, id).readText())
        val a = o.getJSONArray("points")
        (0 until a.length()).map { i ->
            val p = a.getJSONObject(i)
            LatLon(p.getDouble("lat"), p.getDouble("lon")) to p.optString("name").ifBlank { null }
        } to o.optString("type", "FASTEST")
    }.getOrNull()
}
