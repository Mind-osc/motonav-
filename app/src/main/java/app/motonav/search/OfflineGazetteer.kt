package app.motonav.search

import android.content.Context
import app.motonav.geo.Geo
import app.motonav.geo.LatLon
import app.motonav.i18n.tr
import app.motonav.i18n.trf

/**
 * Αναζήτηση χωρίς internet: πόλεις, χωριά, οικισμοί, νησιά, κορυφές και διάσελα της Ελλάδας
 * (assets/places/gr.tsv, από το OpenStreetMap· το ανανεώνει κάθε μήνα το GitHub Actions).
 * Και οδοί (assets/places/gr-streets.tsv), χωρίς αριθμούς σπιτιών.
 */
object OfflineGazetteer {
    private class Entry(val name: String, val latin: String, val norm: String, val normLatin: String, val lat: Double, val lon: Double, val kind: String, val detail: String)

    @Volatile private var appContext: Context? = null
    @Volatile private var entries: List<Entry>? = null

    /** Οδοί: φορτώνονται μόνο την πρώτη φορά που χρειάζονται (μεγάλο αρχείο). */
    private class Street(val name: String, val norm: String, val bare: String, val lat: Double, val lon: Double, val area: String)
    @Volatile private var streets: List<Street>? = null

    private fun loadStreets(): List<Street> {
        streets?.let { return it }
        val ctx = appContext ?: return emptyList()
        val list = runCatching {
            ctx.assets.open("places/gr-streets.tsv").bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.mapNotNull { line ->
                    val f = line.split('\t')
                    if (f.size < 3) return@mapNotNull null
                    val lat = f[1].toDoubleOrNull() ?: return@mapNotNull null
                    val lon = f[2].toDoubleOrNull() ?: return@mapNotNull null
                    Street(f[0], PlaceParsers.normalize(f[0]), PlaceParsers.stripStreetType(f[0]), lat, lon, f.getOrElse(3) { "" })
                }.toList()
            }
        }.getOrDefault(emptyList())
        streets = list
        return list
    }

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    private fun load(): List<Entry> {
        entries?.let { return it }
        val ctx = appContext ?: return emptyList()
        val list = runCatching {
            ctx.assets.open("places/gr.tsv").bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.mapNotNull { line -> parseLine(line) }.toList()
            }
        }.getOrDefault(emptyList())
        entries = list
        return list
    }

    private fun parseLine(line: String): Entry? {
        val f = line.split('\t')
        if (f.size < 5) return null
        val lat = f[2].toDoubleOrNull() ?: return null
        val lon = f[3].toDoubleOrNull() ?: return null
        return Entry(f[0], f[1], PlaceParsers.normalize(f[0]), PlaceParsers.normalize(f[1]), lat, lon, f[4], f.getOrElse(5) { "" })
    }

    val available: Boolean get() = load().isNotEmpty()

    /** Σημεία (βενζίνη, συνεργεία, καφέ…): assets/places/gr-pois.tsv. */
    private class Poi(val name: String, val lat: Double, val lon: Double, val kind: String)
    @Volatile private var pois: List<Poi>? = null

    /** Υπάρχουν offline σημεία μέσα στην εφαρμογή; */
    fun hasPois(): Boolean = loadPois().isNotEmpty()

    private fun loadPois(): List<Poi> {
        pois?.let { return it }
        val ctx = appContext ?: return emptyList()
        val list = runCatching {
            ctx.assets.open("places/gr-pois.tsv").bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.mapNotNull { line ->
                    val f = line.split('\t')
                    if (f.size < 4) return@mapNotNull null
                    Poi(f[0], f[1].toDoubleOrNull() ?: return@mapNotNull null, f[2].toDoubleOrNull() ?: return@mapNotNull null, f[3])
                }.toList()
            }
        }.getOrDefault(emptyList())
        pois = list
        return list
    }

    private fun kindsOf(cat: Category): Set<String> = when (cat) {
        Category.FUEL -> setOf("fuel")
        Category.FOOD -> setOf("restaurant", "fast_food")
        Category.CAFE -> setOf("cafe")
        Category.GARAGE -> setOf("motorcycle", "motorcycle_repair", "car_repair", "tyres")
        Category.LODGING -> setOf("hotel", "guest_house", "hostel", "camp_site", "alpine_hut")
        Category.VIEW -> setOf("viewpoint")
        Category.WATER -> setOf("drinking_water")
        Category.MOTO -> setOf("motorcycle", "motorcycle_repair")
        Category.WASH -> setOf("car_wash")
    }

    /** Κατηγορία γύρω σου χωρίς internet: τα πιο κοντινά (έως 60) σε ακτίνα radiusM. */
    fun category(cat: Category, near: LatLon, radiusM: Int): List<Place> {
        val kinds = kindsOf(cat)
        return loadPois().asSequence()
            .filter { it.kind in kinds }
            .map { it to Geo.distance(near, LatLon(it.lat, it.lon)) }
            .filter { it.second <= radiusM }
            .sortedBy { it.second }
            .take(300)
            .map { (p, _) -> Place(p.name.ifBlank { cat.fallbackName }, if (p.name.isBlank()) "" else cat.fallbackName, p.lat, p.lon, p.kind) }
            .toList()
    }

    /** Σημεία συγκεκριμένων ειδών μέσα σε ένα ορθογώνιο (για «επόμενα σημεία στη διαδρομή»). */
    fun poisIn(s: Double, w: Double, n: Double, e: Double, kinds: Set<String>): List<Place> =
        loadPois().asSequence()
            .filter { it.kind in kinds && it.lat in s..n && it.lon in w..e }
            .map { Place(it.name, "", it.lat, it.lon, it.kind) }
            .toList()

    /** Βενζινάδικα κοντά σε σημεία (για «βενζίνη στη διαδρομή» χωρίς internet). */
    fun fuelNear(points: List<LatLon>, maxM: Double): List<Pair<String, LatLon>> {
        if (points.isEmpty()) return emptyList()
        val minLat = points.minOf { it.lat } - 0.02
        val maxLat = points.maxOf { it.lat } + 0.02
        val minLon = points.minOf { it.lon } - 0.02
        val maxLon = points.maxOf { it.lon } + 0.02
        return loadPois().filter { it.kind == "fuel" && it.lat in minLat..maxLat && it.lon in minLon..maxLon }
            .map { it.name to LatLon(it.lat, it.lon) }
    }

    private fun weight(kind: String) = when (kind) {
        "city" -> 0
        "town" -> 1
        "island" -> 2
        "village" -> 3
        "peak", "pass", "volcano" -> 4
        "suburb", "quarter", "neighbourhood" -> 5
        else -> 6
    }

    private fun kindLabel(kind: String) = when (kind) {
        "city" -> tr("Πόλη")
        "town" -> tr("Κωμόπολη")
        "village" -> tr("Χωριό")
        "hamlet", "isolated_dwelling" -> tr("Οικισμός")
        "island", "islet" -> tr("Νησί")
        "peak", "volcano" -> tr("Κορυφή")
        "pass" -> tr("Διάσελο")
        "suburb", "quarter", "neighbourhood" -> tr("Περιοχή")
        else -> tr("Τοποθεσία")
    }

    /** Ταχυδρομικοί κώδικες Ελλάδας (assets/places/gr-postcodes.tsv: ΤΚ \t lat \t lon \t περιοχή). */
    private class Postcode(val code: String, val lat: Double, val lon: Double, val area: String)
    @Volatile private var postcodes: List<Postcode>? = null

    private fun loadPostcodes(): List<Postcode> {
        postcodes?.let { return it }
        val ctx = appContext ?: return emptyList()
        val list = runCatching {
            ctx.assets.open("places/gr-postcodes.tsv").bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.mapNotNull { line ->
                    val f = line.split('\t')
                    if (f.size < 3) return@mapNotNull null
                    Postcode(f[0], f[1].toDoubleOrNull() ?: return@mapNotNull null, f[2].toDoubleOrNull() ?: return@mapNotNull null, f.getOrElse(3) { "" })
                }.toList()
            }
        }.getOrDefault(emptyList())
        postcodes = list
        return list
    }

    /**
     * Χωρίς internet: Ελλάδα (μέρη, οδοί, ΤΚ) και οι χώρες που έχεις κατεβάσει (CountrySearch).
     * Πρώτα ό,τι είναι πιο κοντά σου (στη Γερμανία, πρώτα τα γερμανικά).
     */
    fun search(query: String, near: LatLon?, limit: Int = 15): List<Place> {
        val ctx = appContext
        val greek = searchGreece(query, near, limit)
        val foreign = if (ctx != null) runCatching { CountrySearch.search(ctx, query, near, limit) }.getOrDefault(emptyList()) else emptyList()
        if (foreign.isEmpty()) return greek
        if (greek.isEmpty()) return foreign
        fun d(p: Place) = near?.let { Geo.distance(it, p.latLon) } ?: 0.0
        return (if (d(foreign[0]) < d(greek[0])) foreign + greek else greek + foreign).take(limit)
    }

    private fun searchGreece(query: String, near: LatLon?, limit: Int): List<Place> {
        // Ταχυδρομικός κώδικας («104 31», «10431»): μόνο αυτοί.
        if (CountrySearch.looksLikePostcode(query) && query.none { it.isLetter() }) {
            val code = query.replace(" ", "")
            return loadPostcodes().asSequence()
                .filter { it.code == code || (code.length >= 3 && it.code.startsWith(code)) }
                .sortedWith(compareBy<Postcode> { if (it.code == code) 0 else 1 }.thenBy { p -> near?.let { Geo.distance(it, LatLon(p.lat, p.lon)) } ?: 0.0 })
                .take(limit)
                .map { Place(it.code.let { c -> if (c.length == 5) c.substring(0, 3) + " " + c.substring(3) else c }, listOf(tr("Ταχυδρομικός κώδικας"), it.area).filter { a -> a.isNotBlank() }.joinToString(" · ") + tr(" · χωρίς internet"), it.lat, it.lon, "postcode") }
                .toList()
        }
        val q = PlaceParsers.normalize(query)
        if (q.length < 2) return emptyList()
        data class Hit(val e: Entry, val score: Int)
        val hits = ArrayList<Hit>()
        for (e in load()) {
            val s = when {
                e.norm == q || e.normLatin == q -> 0
                e.norm.startsWith(q) || e.normLatin.startsWith(q) -> 1
                e.norm.split(' ', '-').any { it.startsWith(q) } || e.normLatin.split(' ', '-').any { it.startsWith(q) } -> 2
                q.length >= 4 && (e.norm.contains(q) || e.normLatin.contains(q)) -> 3
                else -> continue
            }
            hits += Hit(e, s)
        }
        val places = hits.sortedWith(
            compareBy<Hit> { it.score }
                .thenBy { weight(it.e.kind) }
                .thenBy { h -> near?.let { Geo.distance(it, LatLon(h.e.lat, h.e.lon)) } ?: 0.0 },
        ).take(limit).map { h ->
            val detail = listOf(kindLabel(h.e.kind), h.e.detail).filter { it.isNotBlank() }.joinToString(" · ")
            h.score to Place(h.e.name, trf("{0} · χωρίς internet", detail), h.e.lat, h.e.lon, h.e.kind)
        }

        // Οδοί: «Λιοσίων», «λεωφ. Αλεξάνδρας», «Αριστοτέλους» (χωρίς αριθμό). Πρώτα οι πιο κοντινές.
        val qb = PlaceParsers.stripStreetType(query).ifEmpty { q }
        val streetHits = ArrayList<Pair<Int, Street>>()
        if (qb.length >= 3) {
            for (st in loadStreets()) {
                val sc = when {
                    st.bare == qb || st.norm == q -> 0
                    st.bare.startsWith(qb) -> 1
                    st.bare.split(' ').any { it.startsWith(qb) } -> 2
                    else -> continue
                }
                streetHits += sc to st
            }
        }
        val streetPlaces = streetHits.sortedWith(
            compareBy<Pair<Int, Street>> { it.first }
                .thenBy { (_, st) -> near?.let { Geo.distance(it, LatLon(st.lat, st.lon)) } ?: 0.0 },
        ).take(limit).map { (sc, st) ->
            sc to Place(st.name, listOf(tr("Οδός"), st.area).filter { it.isNotBlank() }.joinToString(" · ") + tr(" · χωρίς internet"), st.lat, st.lon, "street")
        }

        // Ίδιο «πόσο ταιριάζει»: πρώτα τα μέρη (πόλη/χωριό), μετά οι οδοί.
        return (places + streetPlaces).sortedBy { it.first }.map { it.second }.take(limit)
    }
}
