package app.motonav.search

import app.motonav.geo.Geo
import app.motonav.geo.LatLon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import app.motonav.i18n.tr
import app.motonav.i18n.trf

data class Place(
    val name: String,
    val detail: String,
    val lat: Double,
    val lon: Double,
    val kind: String = "",
    /** Λίστα σελιδοδεικτών (κενό = «Αγαπημένα») και χρώμα της (ARGB, 0 = χρώμα θέματος). */
    val list: String = "",
    val color: Int = 0,
) {
    val latLon: LatLon get() = LatLon(lat, lon)
    val listName: String get() = list.ifBlank { DEFAULT_LIST }

    companion object {
        const val DEFAULT_LIST = "Αγαπημένα"
    }
}

/** Κατηγορίες «κοντά μου». Φίλτρα OpenStreetMap για το Overpass. */
/** tomtom: κατηγορίες TomTom (γρήγορη αναζήτηση με κλειδί)· null = μόνο OpenStreetMap. */
enum class Category(val label: String, val filter: String, val fallbackName: String, val tomtom: String? = null) {
    FUEL(tr("Βενζίνη"), "[amenity=fuel]", tr("Βενζινάδικο"), "7311"),
    FOOD(tr("Φαγητό"), "[amenity~\"^(restaurant|fast_food)$\"]", tr("Φαγητό"), "7315"),
    CAFE(tr("Καφές"), "[amenity=cafe]", tr("Καφέ"), "9376"),
    GARAGE(tr("Συνεργείο"), "[shop~\"^(motorcycle|motorcycle_repair|car_repair|tyres)$\"]", tr("Συνεργείο"), "7310"),
    LODGING(tr("Ύπνος"), "[tourism~\"^(hotel|guest_house|hostel|camp_site)$\"]", tr("Κατάλυμα"), "7314,7360"),
    VIEW(tr("Θέα"), "[tourism=viewpoint]", tr("Θέα"), "7337"),
    WATER(tr("Νερό"), "[amenity=drinking_water]", tr("Βρύση")),
    MOTO(tr("Μηχανές"), "[shop~\"^(motorcycle|motorcycle_repair)$\"]", tr("Μαγαζί μηχανών")),
    WASH(tr("Πλυντήριο"), "[amenity=car_wash]", tr("Πλυντήριο"), "9155"),
}

/**
 * Αναζήτηση με internet.
 * Κείμενο: Photon (komoot), βασισμένο στο OpenStreetMap, χωρίς κλειδί.
 * Κατηγορίες: Overpass API, ό,τι υπάρχει στο OpenStreetMap γύρω σου.
 * Η offline αναζήτηση έρχεται μαζί με τον offline χάρτη.
 */
class PlaceSearch(private val tomtomKey: String = "") {
    /** Το τελευταίο λάθος δικτύου (για διάγνωση όταν βγαίνουν αποτελέσματα «χωρίς internet»). */
    @Volatile var lastError: String? = null

    /**
     * Photon σε κάθε γράμμα· με «Αναζήτηση»/φωνή (thorough) και Nominatim. Μαζί (το Nominatim ξέρει καλύτερα δήμους και ελληνικά ονόματα),
     * χωρίς διπλά, και ταξινόμηση πρώτα κατά το πόσο ταιριάζει το όνομα, μετά πόλεις/χωριά,
     * και στο τέλος η απόσταση. Έτσι το «Αχαρνές» φέρνει τις Αχαρνές πριν από την οδό Αχαρνών.
     */
    suspend fun text(query: String, near: LatLon?, thorough: Boolean = false): List<Place> = coroutineScope {
        // «Λ. Συγγρού» → «Λεωφόρος Συγγρού», «Πλ.» → «Πλατεία» κ.λπ.
        val q = PlaceParsers.expandAbbreviations(query.trim())
        if (q.length < 2) return@coroutineScope emptyList()
        fun photonUrl(text: String) = buildString {
            append("https://photon.komoot.io/api/?limit=15&q=")
            append(enc(text))
            if (near != null) append(String.format(Locale.US, "&lat=%.5f&lon=%.5f", near.lat, near.lon))
        }
        val split = PlaceParsers.splitHouseNumber(q)
        // Διασταύρωση («Λιοσίων & Πραΐδου»): από τα δεδομένα μέσα στην εφαρμογή, και χωρίς internet.
        val crossing = async(Dispatchers.IO) { if (OfflineCross.split(q) != null) runCatching { OfflineCross.search(q, near) }.getOrDefault(emptyList()) else emptyList() }
        val photon = async(Dispatchers.IO) { runCatching { PlaceParsers.photon(get(photonUrl(q))) } }
        // Χωρίς τόνο («συγγρου»): το Photon δεν ταιριάζει «συγγρου» με «Συγγρού». Ο τόνος στα ελληνικά είναι πάντα
        // σε μία από τις 3 τελευταίες συλλαβές, οπότε ρωτάμε και αυτές τις (έως 3) εκδοχές.
        val variants = PlaceParsers.accentVariants(split?.first ?: q).map { v -> if (split != null) "$v ${split.second}" else v }
        val accented = variants.map { v -> async(Dispatchers.IO) { runCatching { PlaceParsers.photon(get(photonUrl(v))) } } }
        // «Αριστοτέλους 227»: αν ο αριθμός δεν υπάρχει στο OpenStreetMap, το Photon φέρνει μόνο
        // μακρινούς δρόμους που τον έχουν. Ψάχνουμε και τον δρόμο σκέτο, για να βγει ο κοντινός.
        val streetOnly = async(Dispatchers.IO) {
            if (split == null) return@async Result.success(emptyList<Place>())
            runCatching {
                // όλες οι εκδοχές μαζί (όχι η μία μετά την άλλη: ήταν αργό)
                coroutineScope {
                    (listOf(split.first) + PlaceParsers.accentVariants(split.first))
                        .map { v -> async { runCatching { PlaceParsers.photon(get(photonUrl(v))) }.getOrDefault(emptyList()) } }
                        .flatMap { it.await() }
                }
            }
        }
        val nominatim = async(Dispatchers.IO) {
            if (!thorough) return@async Result.success(emptyList<Place>())
            runCatching {
                val url = buildString {
                    append("https://nominatim.openstreetmap.org/search?format=jsonv2&addressdetails=1&limit=10&accept-language=el&q=")
                    append(enc(q))
                    if (near != null) {
                        // προτίμηση (όχι όριο) σε ±1° γύρω σου
                        append(String.format(Locale.US, "&viewbox=%.4f,%.4f,%.4f,%.4f", near.lon - 1, near.lat + 1, near.lon + 1, near.lat - 1))
                    }
                }
                PlaceParsers.nominatim(get(url))
            }
        }
        // Αριθμοί σπιτιών: το OpenStreetMap στην Ελλάδα έχει λίγους. Το TomTom (με το κλειδί σου) έχει σχεδόν όλους
        // και καταλαβαίνει μισές λέξεις, χωρίς τόνους, χωρίς «Λεωφόρος». Με κλειδί το ρωτάμε σε κάθε αναζήτηση
        // (typeahead όσο γράφεις· η εφαρμογή περιμένει 400 ms μετά το τελευταίο γράμμα).
        val tomtom = async(Dispatchers.IO) {
            if (tomtomKey.isBlank() || q.length < 3) return@async Result.success(emptyList<Place>())
            runCatching {
                val url = buildString {
                    append("https://api.tomtom.com/search/2/search/")
                    append(enc(q).replace("+", "%20"))
                    append(".json?limit=10&countrySet=GR&language=el-GR&typeahead=")
                    append(if (thorough) "false" else "true")
                    append("&key=")
                    append(enc(tomtomKey))
                    if (near != null) append(String.format(Locale.US, "&lat=%.5f&lon=%.5f", near.lat, near.lon))
                }
                PlaceParsers.tomtom(get(url))
            }
        }
        // Όριο χρόνου: όποια πηγή αργεί (συνήθως το Photon) δεν κρατάει όλη την αναζήτηση.
        val deadline = System.currentTimeMillis() + (if (thorough) 10_000L else 4_500L)
        suspend fun <T> kotlinx.coroutines.Deferred<Result<T>>.within(): Result<T> {
            val left = (deadline - System.currentTimeMillis()).coerceAtLeast(1L)
            return kotlinx.coroutines.withTimeoutOrNull(left) { await() } ?: run { cancel(); Result.failure(IOException("timeout")) }
        }
        val t = tomtom.within()
        val a = photon.within()
        val av = accented.map { it.within() }
        val b = nominatim.within()
        val c = streetOnly.within()
        // Ακυρώθηκε (έγραψες άλλο γράμμα): όχι «χωρίς internet» από τα αποτυχημένα (ακυρωμένα) αιτήματα.
        ensureActive()
        lastError = (t.exceptionOrNull() ?: a.exceptionOrNull())?.let { it.javaClass.simpleName + ": " + (it.message ?: "") }
        if (a.isFailure && b.isFailure && c.isFailure && t.isFailure && av.all { it.isFailure }) {
            // Χωρίς internet: πόλεις, χωριά και κορυφές από τη λίστα μέσα στην εφαρμογή.
            val crossings = crossing.await() + runCatching { app.motonav.data.ImportedPois.search(q, near) }.getOrDefault(emptyList())
            if (crossings.isNotEmpty()) return@coroutineScope crossings
            val offline = withContext(Dispatchers.IO) { OfflineGazetteer.search(split?.first ?: q, near) }
            if (offline.isNotEmpty()) return@coroutineScope PlaceParsers.markMissingNumber(offline, split?.second)
            throw (a.exceptionOrNull() ?: IOException("search"))
        }
        val ranked = PlaceParsers.rank(
            q,
            a.getOrDefault(emptyList()) + av.flatMap { it.getOrDefault(emptyList()) } + c.getOrDefault(emptyList()),
            t.getOrDefault(emptyList()) + b.getOrDefault(emptyList()),
            near,
        )
        val mine = runCatching { app.motonav.data.ImportedPois.search(q, near) }.getOrDefault(emptyList())
        var online = ranked
        // Online τίποτα (π.χ. «μωραιτινη 35», ενώ η οδός γράφεται «Μωραΐτίνη»): ξαναρωτάμε με το όνομα όπως
        // είναι γραμμένο στα δεδομένα της εφαρμογής, για να βγει και ο αριθμός.
        val offline = if (online.isEmpty()) withContext(Dispatchers.IO) { OfflineGazetteer.search(split?.first ?: q, near) } else emptyList()
        if (online.isEmpty() && offline.isNotEmpty()) {
            val names = offline.map { it.name }.distinct().take(2)
            val retry = names.map { n ->
                val qq = if (split != null) "$n ${split.second}" else n
                async(Dispatchers.IO) {
                    runCatching {
                        val tt = if (tomtomKey.isBlank()) emptyList() else PlaceParsers.tomtom(get(buildString {
                            append("https://api.tomtom.com/search/2/search/")
                            append(enc(qq).replace("+", "%20"))
                            append(".json?limit=10&countrySet=GR&language=el-GR&typeahead=false&key=")
                            append(enc(tomtomKey))
                            if (near != null) append(String.format(Locale.US, "&lat=%.5f&lon=%.5f", near.lat, near.lon))
                        }))
                        tt to runCatching { PlaceParsers.photon(get(photonUrl(qq))) }.getOrDefault(emptyList())
                    }.getOrNull()
                }
            }.mapNotNull { it.within2(deadline + 3_000L) }
            online = PlaceParsers.rank(q, retry.flatMap { it.second }, retry.flatMap { it.first }, near)
                .filter { p -> offline.any { o -> PlaceParsers.normalize(p.name).startsWith(PlaceParsers.normalize(o.name).take(5)) } }
        }
        // Μαγαζιά/σημεία (π.χ. φαρμακεία από εισαγωγή) πρώτα μόνο αν δεν ψάχνεις δρόμο/πόλη που βρέθηκε.
        val addressHit = online.any { it.kind in PlaceParsers.streetOrPlaceKinds && PlaceParsers.textScore(split?.first ?: q, it.name.replace(Regex("\\s*\\d+\\p{L}?$"), "")) <= 1 }
        val marked = PlaceParsers.markMissingNumber(online, split?.second)
        val result = crossing.await() + (if (addressHit || split != null) marked + mine else mine + marked)
        // Με internet: τα αποτελέσματα από τη λίστα της εφαρμογής χωρίς τη σημείωση «χωρίς internet».
        result.ifEmpty {
            PlaceParsers.markMissingNumber(offline.map { it.copy(detail = it.detail.removeSuffix(tr(" · χωρίς internet"))) }, split?.second)
        }
    }

    /**
     * Κατηγορία γύρω σου. Με κλειδί TomTom: TomTom (1–2″). Αλλιώς, ή αν δεν βρει τίποτα, OpenStreetMap/Overpass,
     * που όταν έχει φόρτο αργεί πολύ· γι' αυτό σταματάμε στα 40″ με μήνυμα αντί για ατελείωτο «Ψάχνω…».
     */
    suspend fun category(cat: Category, near: LatLon, radiusM: Int = 10_000): List<Place> = withContext(Dispatchers.IO) {
        if (tomtomKey.isNotBlank() && cat.tomtom != null) {
            val found = runCatching {
                // Σελίδες των 100 (το όριο του TomTom), ως 300: σε πυκνές περιοχές τα 50 πρώτα χωρούσαν σε ~1 km
                // και μεγαλύτερη ακτίνα δεν έδειχνε τίποτα παραπάνω.
                val all = ArrayList<Place>()
                for (ofs in listOf(0, 100, 200)) {
                    val url = String.format(
                        Locale.US,
                        "https://api.tomtom.com/search/2/nearbySearch/.json?lat=%.6f&lon=%.6f&radius=%d&limit=100&ofs=%d&categorySet=%s&language=el-GR&key=%s",
                        near.lat, near.lon, radiusM, ofs, cat.tomtom, enc(tomtomKey),
                    )
                    val page = PlaceParsers.tomtom(get(url)).map { if (it.name.isBlank()) it.copy(name = cat.fallbackName) else it }
                    all += page
                    if (page.size < 100) break
                }
                all.distinctBy { "${it.name}|${it.lat}|${it.lon}" }
            }.getOrNull()
            if (!found.isNullOrEmpty()) return@withContext found
        }
        // Χωρίς κλειδί TomTom: πρώτα τα σημεία που έχει μέσα η εφαρμογή (όλη η Ελλάδα, από OpenStreetMap, άμεσα).
        // Το Overpass είναι συχνά «γεμάτο» (502/504 ή δεν απαντά), και τότε ο κόσμος έβλεπε «τίποτα».
        val offline = OfflineGazetteer.category(cat, near, radiusM)
        if (offline.size >= 3) return@withContext offline
        val query = String.format(
            Locale.US,
            "[out:json][timeout:15];nwr(around:%d,%.5f,%.5f)%s;out center 300;",
            radiusM, near.lat, near.lon, cat.filter,
        )
        // Το πολύ ~35″ συνολικά (μετά δεν δοκιμάζει άλλον server), χωρίς να τρέχει τίποτα μόνο του αν κλείσεις την αναζήτηση.
        try {
            val json = app.motonav.net.Overpass.query(query, 15_000, deadlineMs = 25_000)
            PlaceParsers.overpass(json, near, cat.fallbackName).ifEmpty { offline }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // Χωρίς internet (ή server που δεν απαντά): από τη λίστα μέσα στην εφαρμογή.
            OfflineGazetteer.category(cat, near, radiusM * 3).ifEmpty { throw e }
        }
    }

    /** Όνομα για σημείο στον χάρτη (δρόμος / χωριό), από το Photon. null αν δεν βρεθεί ή δεν υπάρχει internet. */
    suspend fun reverse(p: LatLon): String? = withContext(Dispatchers.IO) {
        runCatching {
            val url = String.format(Locale.US, "https://photon.komoot.io/reverse?lat=%.6f&lon=%.6f&limit=1", p.lat, p.lon)
            PlaceParsers.photon(get(url)).firstOrNull()?.let { pl ->
                listOf(pl.name, pl.detail.substringBefore(",")).filter { it.isNotBlank() }.distinct().joinToString(", ")
            }
        }.getOrNull()
            // Χωρίς internet (ή το Photon δεν βρήκε τίποτα): η πιο κοντινή διασταύρωση από τα δεδομένα της εφαρμογής.
            ?: runCatching { OfflineCross.nearest(p) }.getOrNull()
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private suspend fun <T> kotlinx.coroutines.Deferred<T?>.within2(deadline: Long): T? {
        val left = (deadline - System.currentTimeMillis()).coerceAtLeast(1L)
        return kotlinx.coroutines.withTimeoutOrNull(left) { await() } ?: run { cancel(); null }
    }

    private fun get(url: String): String = request(url, null)

    private fun post(url: String, body: String): String = request(url, body)

    private fun request(url: String, body: String?): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 8_000
            c.readTimeout = 20_000
            c.setRequestProperty("User-Agent", "Streetwolf/0.1 (personal Android app)")
            c.setRequestProperty("Accept", "application/json")
            if (body != null) {
                c.requestMethod = "POST"
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = c.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            return c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            c.disconnect()
        }
    }
}

object PlaceParsers {

    private fun JSONObject.str(key: String): String =
        if (!has(key) || isNull(key)) "" else optString(key).trim()

    fun photon(json: String): List<Place> {
        val feats = JSONObject(json).optJSONArray("features") ?: return emptyList()
        val out = ArrayList<Place>()
        for (i in 0 until feats.length()) {
            val f = feats.optJSONObject(i) ?: continue
            val coords = f.optJSONObject("geometry")?.optJSONArray("coordinates") ?: continue
            if (coords.length() < 2) continue
            val p = f.optJSONObject("properties") ?: JSONObject()
            val street = listOf(p.str("street"), p.str("housenumber")).filter { it.isNotEmpty() }.joinToString(" ")
            val town = p.str("city").ifEmpty { p.str("district") }.ifEmpty { p.str("locality") }
            val name = listOf(p.str("name"), street, town).firstOrNull { it.isNotEmpty() } ?: continue
            val detail = listOf(
                street.takeIf { it != name },
                town.takeIf { it != name },
                p.str("county").ifEmpty { p.str("state") },
                p.str("country").takeIf { p.str("countrycode").uppercase(Locale.ROOT) != "GR" },
            ).filterNotNull().filter { it.isNotEmpty() }.distinct().joinToString(", ")
            out += Place(
                name = name,
                detail = detail,
                lat = coords.getDouble(1),
                lon = coords.getDouble(0),
                kind = p.str("osm_value"),
            )
        }
        return out.distinctBy { Triple(it.name, (it.lat * 1e4).toLong(), (it.lon * 1e4).toLong()) }
    }

    fun nominatim(json: String): List<Place> {
        val arr = JSONArray(json)
        val out = ArrayList<Place>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val lat = o.optString("lat").toDoubleOrNull() ?: continue
            val lon = o.optString("lon").toDoubleOrNull() ?: continue
            val addr = o.optJSONObject("address") ?: JSONObject()
            val road = listOf(addr.str("road"), addr.str("house_number")).filter { it.isNotEmpty() }.joinToString(" ")
            val name = o.str("name").ifEmpty { road }.ifEmpty { o.str("display_name").substringBefore(",") }
            if (name.isEmpty()) continue
            val town = addr.str("city").ifEmpty { addr.str("town") }.ifEmpty { addr.str("village") }
                .ifEmpty { addr.str("municipality") }.ifEmpty { addr.str("suburb") }
            val detail = listOf(
                road.takeIf { it != name },
                town.takeIf { it != name },
                addr.str("county").ifEmpty { addr.str("state_district") }.ifEmpty { addr.str("state") },
                addr.str("country").takeIf { addr.str("country_code").lowercase(Locale.ROOT) != "gr" },
            ).filterNotNull().filter { it.isNotEmpty() }.distinct().joinToString(", ")
            val type = o.str("addresstype").ifEmpty { o.str("type") }
            out += Place(name, detail, lat, lon, type)
        }
        return out
    }

    /** TomTom Search: διευθύνσεις με αριθμό («Point Address»), δρόμοι, σημεία. */
    fun tomtom(json: String): List<Place> {
        val arr = JSONObject(json).optJSONArray("results") ?: return emptyList()
        val out = ArrayList<Place>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val pos = o.optJSONObject("position") ?: continue
            val lat = pos.optDouble("lat")
            val lon = pos.optDouble("lon")
            if (lat.isNaN() || lon.isNaN()) continue
            val a = o.optJSONObject("address") ?: JSONObject()
            val street = listOf(a.str("streetName"), a.str("streetNumber")).filter { it.isNotEmpty() }.joinToString(" ")
            val poi = o.optJSONObject("poi")?.str("name").orEmpty()
            val name = poi.ifEmpty { street }.ifEmpty { a.str("municipality") }.ifEmpty { a.str("freeformAddress") }
            if (name.isEmpty()) continue
            val detail = listOf(
                street.takeIf { it != name },
                a.str("municipalitySubdivision").ifEmpty { a.str("municipality") }.takeIf { it != name },
                a.str("countrySecondarySubdivision"),
            ).filterNotNull().filter { it.isNotEmpty() }.distinct().joinToString(", ")
            val kind = when (o.str("type")) {
                "Point Address", "Address Range" -> "house"
                "Street" -> "street"
                "Geography" -> "town"
                else -> "poi"
            }
            out += Place(name, detail, lat, lon, kind)
        }
        return out
    }

    /** Λέξεις που λένε τι είδους δρόμος είναι. Χωρίς τόνους, πεζά (όπως τα βγάζει το normalize). */
    private val streetTypes = setOf(
        "λεωφορος", "λεωφ", "λ", "οδος", "οδ", "πλατεια", "πλ", "παροδος", "παρ", "πεζοδρομος",
        "εθνικη", "επαρχιακη", "οδου", "λεωφορου", "πλατειας",
    ).map { normalize(it) }.toSet()

    /** Είδη αποτελεσμάτων που είναι δρόμος (όχι σπίτι/μαγαζί): εκεί λέμε «χωρίς τον αριθμό». */
    private val streetKinds = setOf(
        "street", "road", "residential", "primary", "secondary", "tertiary", "trunk", "motorway", "unclassified",
        "living_street", "service", "pedestrian", "primary_link", "secondary_link", "tertiary_link", "trunk_link", "track",
    )

    /** «Λ. Συγγρού», «Λεωφ Συγγρού» → «Λεωφόρος Συγγρού»· «Πλ.» → «Πλατεία»· «Οδ.» → «Οδός». */
    fun expandAbbreviations(q: String): String {
        var t = q
        val rules = listOf(
            Regex("(?iu)(^|\\s)(λ|λεωφ|λεωφ\\.|λ\\.)(?=\\s)") to "Λεωφόρος",
            Regex("(?iu)(^|\\s)(πλ|πλ\\.)(?=\\s)") to "Πλατεία",
            Regex("(?iu)(^|\\s)(οδ|οδ\\.)(?=\\s)") to "Οδός",
        )
        for ((re, full) in rules) t = re.replace(t) { m -> m.groupValues[1] + full }
        return t.replace(Regex("\\s+"), " ").trim()
    }

    /** Χωρίς «Λεωφόρος», «Οδός», «Πλατεία» μπροστά (για να ταιριάζει «Συγγρού» με «Λεωφόρος Ανδρέα Συγγρού»). */
    fun stripStreetType(s: String): String {
        val words = normalize(s).split(Regex("[\\s,.]+")).filter { it.isNotEmpty() }
        return words.dropWhile { it in streetTypes }.joinToString(" ")
    }

    private val accentOf = mapOf('α' to 'ά', 'ε' to 'έ', 'η' to 'ή', 'ι' to 'ί', 'ο' to 'ό', 'υ' to 'ύ', 'ω' to 'ώ')
    private val diphthongs = setOf("αι", "ει", "οι", "ου", "υι", "αυ", "ευ")

    /**
     * Ελληνική λέξη χωρίς τόνο → οι εκδοχές με τόνο σε καθεμία από τις 3 τελευταίες συλλαβές
     * («συγγρου» → «σύγγρου», «συγγρού»). Μόνο για την πιο μακριά λέξη χωρίς τόνο (≥ 4 γράμματα), έως 3 εκδοχές.
     * Κενή λίστα αν όλα έχουν ήδη τόνο ή δεν είναι ελληνικά.
     */
    fun accentVariants(q: String): List<String> {
        val words = q.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        fun greekNoAccent(w: String) = w.length >= 4 && w.all { it in 'α'..'ω' || it in 'Α'..'Ω' || it == 'ς' } &&
            java.text.Normalizer.normalize(w, java.text.Normalizer.Form.NFD) == w
        val target = words.withIndex().filter { greekNoAccent(it.value) }.maxByOrNull { it.value.length } ?: return emptyList()
        val w = target.value.lowercase(Locale.ROOT).let { if (it.endsWith("σ")) it.dropLast(1) + "ς" else it }
        // θέσεις συλλαβών: (θέση γράμματος που παίρνει τόνο)
        val nuclei = ArrayList<Int>()
        var i = 0
        while (i < w.length) {
            if (w[i] in accentOf) {
                if (i + 1 < w.length && w.substring(i, i + 2) in diphthongs) { nuclei += i + 1; i += 2; continue }
                nuclei += i
            }
            i++
        }
        if (nuclei.size < 2) return emptyList() // μονοσύλλαβες δεν παίρνουν τόνο
        return nuclei.takeLast(3).reversed().map { pos ->
            val acc = StringBuilder(w).apply { setCharAt(pos, accentOf.getValue(w[pos])) }.toString()
            words.toMutableList().apply { this[target.index] = acc }.joinToString(" ")
        }
    }

    /**
     * Έγραψες αριθμό αλλά το αποτέλεσμα είναι ο δρόμος χωρίς αυτόν (δεν τον ξέρει το OpenStreetMap):
     * το λέμε στην περιγραφή, για να μη νομίζεις ότι σε πάει στην πόρτα.
     */
    fun markMissingNumber(list: List<Place>, number: String?): List<Place> {
        if (number == null) return list
        val re = Regex("(^|\\s)" + Regex.escape(number) + "($|\\s|,)")
        return list.map { p ->
            if (p.kind !in streetKinds || re.containsMatchIn(p.name) || p.detail.contains(tr("χωρίς τον αριθμό"))) p
            else p.copy(detail = listOf(trf("χωρίς τον αριθμό {0}", number), p.detail).filter { it.isNotBlank() }.joinToString(" · "))
        }
    }

    /** Δρόμοι και οικισμοί (όχι μαγαζιά/σημεία). */
    val streetOrPlaceKinds: Set<String> get() = streetKinds + placeKinds

    /** Πεζά, χωρίς τόνους, ς → σ. */
    fun normalize(s: String): String {
        val d = java.text.Normalizer.normalize(s.lowercase(Locale.ROOT), java.text.Normalizer.Form.NFD)
        return d.replace(Regex("\\p{Mn}+"), "").replace('ς', 'σ').replace("ß", "ss").trim()
    }

    private val placeKinds = setOf(
        "city", "town", "village", "hamlet", "suburb", "municipality", "locality", "neighbourhood",
        "quarter", "island", "administrative", "county", "state", "region",
    )

    /** Πόσο ταιριάζει το όνομα: 0 ίδιο, 1 αρχίζει έτσι, 2 το περιέχει (ή τη ρίζα, π.χ. Αχαρνές/Αχαρνών), 3 τίποτα. */
    fun textScore(query: String, name: String): Int {
        val q = normalize(query)
        val n = normalize(name)
        if (q.isEmpty()) return 3
        if (n == q) return 0
        // «Συγγρού» = «Λεωφόρος Συγγρού»· και «Ανδρέα Συγγρού» όταν γράφεις μόνο το επώνυμο.
        val qc = stripStreetType(query)
        val nc = stripStreetType(name)
        if (qc.isNotEmpty() && nc == qc) return 0
        if (n.startsWith(q)) return 1
        if (qc.isNotEmpty() && (nc.startsWith(qc) || nc.endsWith(" $qc"))) return 1
        val words = n.split(Regex("[\\s,.\\-]+")).filter { it.isNotEmpty() }
        if (words.any { it == q }) return 1
        if (n.contains(q)) return 2
        // ρίζα: χωρίς τις 2 τελευταίες (καταλήξεις πτώσεων), τουλάχιστον 4 γράμματα
        val stem = if (q.length >= 6) q.dropLast(2) else q
        if (stem.length >= 4 && words.any { it.startsWith(stem) }) return 2
        return 3
    }

    /** «Αριστοτέλους 227» ή «227 Αριστοτέλους» → ("Αριστοτέλους", "227"). */
    fun splitHouseNumber(q: String): Pair<String, String>? {
        val t = q.trim()
        Regex("^(.*\\D)[\\s,]+(\\d+[\\p{L}]?)$").find(t)?.let { m ->
            val street = m.groupValues[1].trim().trimEnd(',')
            if (street.length >= 3) return street to m.groupValues[2]
        }
        Regex("^(\\d+[\\p{L}]?)[\\s,]+(\\D.*)$").find(t)?.let { m ->
            val street = m.groupValues[2].trim()
            if (street.length >= 3) return street to m.groupValues[1]
        }
        return null
    }

    fun rank(query: String, photon: List<Place>, nominatim: List<Place>, near: LatLon?): List<Place> {
        data class Scored(val p: Place, val score: Double)
        val split = splitHouseNumber(query)
        val nameQuery = split?.first ?: query
        val number = split?.second
        val all = ArrayList<Scored>()
        fun add(list: List<Place>, sourceBonus: Double) {
            list.forEachIndexed { i, p ->
                var sc = textScore(nameQuery, p.name.replace(Regex("\\s*\\d+\\p{L}?$"), "")).toDouble()
                if (number != null) {
                    // ο σωστός αριθμός σπιτιού μπαίνει πρώτος, εκτός αν είναι πολύ μακριά
                    sc += if (Regex("(^|\\s)" + Regex.escape(number) + "($|\\s)").containsMatchIn(p.name)) -0.3 else 0.2
                }
                if (p.kind in placeKinds) sc -= 1.2
                if (near != null) sc += kotlin.math.log10(Geo.distance(near, p.latLon) / 1000.0 + 1.0) * 0.6
                sc += i * 0.03 + sourceBonus
                all += Scored(p, sc)
            }
        }
        add(nominatim, 0.0)
        add(photon, 0.01)
        val out = ArrayList<Place>()
        for (s in all.sortedBy { it.score }) {
            val dup = out.any { o ->
                normalize(o.name) == normalize(s.p.name) && Geo.distance(o.latLon, s.p.latLon) < (if (s.p.kind in placeKinds) 3000.0 else 300.0)
            }
            if (!dup) out += s.p
        }
        // Μαγαζιά/αλυσίδες («coffee island», «shell»): πρώτα όσα είναι ως 5 km γύρω σου, κατά απόσταση,
        // και μετά τα μακρινά (π.χ. ένα «Coffe Island» 40 km μακριά που ταιριάζει ακριβώς στο όνομα).
        // Όχι όταν ψάχνεις πόλη/χωριό (πρώτο αποτέλεσμα οικισμός με ίδιο όνομα).
        val top = out.firstOrNull()
        val streetKinds = setOf("house", "residential", "street", "road", "primary", "secondary", "tertiary", "unclassified", "living_street", "service", "trunk", "motorway", "pedestrian", "footway", "track", "path")
        // Όχι όταν ψάχνεις διεύθυνση: αν βρέθηκε δρόμος με αυτό το όνομα, δεν πετάγονται μπροστά φαρμακεία κ.λπ. «κοντά σου».
        val streetHit = out.any { it.kind in streetKinds && textScore(nameQuery, it.name) <= 1 }
        if (near != null && number == null && !streetHit && !(top != null && top.kind in placeKinds && textScore(nameQuery, top.name) == 0)) {
            val close = out.filter { it.kind !in placeKinds && it.kind !in streetKinds && Geo.distance(near, it.latLon) <= 5000 && looseMatch(nameQuery, it.name) }
                .sortedBy { Geo.distance(near, it.latLon) }
            if (close.isNotEmpty()) return (close + out.filter { it !in close }).take(20)
        }
        return out.take(20)
    }

    /** Χαλαρό ταίριασμα για ονόματα μαγαζιών: κάθε λέξη του ερωτήματος ξεκινάει όπως κάποια λέξη του ονόματος (4 γράμματα), με ή χωρίς ορθογραφικό λάθος στο τέλος. */
    fun looseMatch(query: String, name: String): Boolean {
        val qw = normalize(query).split(Regex("[\\s,.\\-]+")).filter { it.length >= 3 }
        if (qw.isEmpty()) return false
        val nw = normalize(name).split(Regex("[\\s,.\\-&]+")).filter { it.isNotEmpty() }
        return qw.all { q -> val k = minOf(4, q.length); nw.any { it.length >= k && it.take(k) == q.take(k) } }
    }

    fun overpass(json: String, near: LatLon, fallbackName: String): List<Place> {
        val els: JSONArray = JSONObject(json).optJSONArray("elements") ?: return emptyList()
        val out = ArrayList<Place>()
        for (i in 0 until els.length()) {
            val e = els.optJSONObject(i) ?: continue
            val center = e.optJSONObject("center")
            val lat = if (e.has("lat")) e.optDouble("lat") else center?.optDouble("lat") ?: continue
            val lon = if (e.has("lon")) e.optDouble("lon") else center?.optDouble("lon") ?: continue
            if (lat.isNaN() || lon.isNaN()) continue
            val tags = e.optJSONObject("tags") ?: JSONObject()
            val name = tags.str("name").ifEmpty { tags.str("brand") }.ifEmpty { tags.str("operator") }.ifEmpty { fallbackName }
            val detail = listOf(
                tags.str("brand").takeIf { it != name },
                listOf(tags.str("addr:street"), tags.str("addr:housenumber")).filter { it.isNotEmpty() }.joinToString(" "),
                tags.str("addr:city"),
                tags.str("opening_hours").takeIf { it.isNotEmpty() }?.let { trf("ωράριο: {0}", it) },
            ).filterNotNull().filter { it.isNotEmpty() }.distinct().joinToString(" · ")
            out += Place(name, detail, lat, lon, tags.str("amenity").ifEmpty { tags.str("shop") }.ifEmpty { tags.str("tourism") })
        }
        return out.sortedBy { Geo.distance(near, it.latLon) }
    }
}
