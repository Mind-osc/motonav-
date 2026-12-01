package app.motonav.tolls

import app.motonav.fuel.FuelOnRoute
import app.motonav.geo.LatLon
import app.motonav.routing.OnRoute
import app.motonav.routing.Route
import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale

/**
 * Διόδια μοτοσικλέτας (κατηγορία 1) στη διαδρομή.
 * Οι σταθμοί έρχονται από το OpenStreetMap (barrier=toll_booth κοντά στη γραμμή), οι τιμές από τον πίνακα 2026
 * (έρευνα 1/12/2026, πηγές: φορείς και Τύπος). Ό,τι δεν ξέρουμε φαίνεται ως «άγνωστη τιμή», όχι ως εκτίμηση.
 */
object Tolls {
    const val VALID_FROM_YEAR = 2026

    enum class Status { CONFIRMED, OPERATOR, OLD, MISSING }

    /** stems: κομμάτια του ονόματος (χωρίς τόνους, πεζά) που ταιριάζουν με το όνομα του σταθμού στο OSM. */
    class Station(val road: String, val name: String, val stems: List<String>, val main: Boolean?, val price: Double?, val status: Status, val lastKnown: String? = null)

    private fun s(road: String, name: String, stems: String, main: Boolean?, price: Double?, status: Status = Status.CONFIRMED, last: String? = null) =
        Station(road, name, stems.split(",").map { norm(it) }, main, price, status, last)

    private const val OL = "Ολυμπία Οδός"
    private const val MO = "Μορέας"
    private const val NO = "Νέα Οδός"
    private const val IO = "Ιόνια Οδός"
    private const val KO = "Κεντρική Οδός"
    private const val AE = "Αυτοκινητόδρομος Αιγαίου"
    private const val EG = "Εγνατία Οδός"

    val table: List<Station> = listOf(
        // Πρώτα η Γέφυρα: το «Αντιρρίου» περιέχει και το «ριου» (σταθμός Ρίου της Ολυμπίας).
        s("Γέφυρα Ρίου–Αντιρρίου", "Γέφυρα Ρίου–Αντιρρίου", "αντιρρι,χαριλαος,gefyra", null, 2.50),
        // Ολυμπία Οδός
        s(OL, "Ελευσίνας", "ελευσιν", true, 1.70), s(OL, "Ισθμού", "ισθμ", true, 1.50), s(OL, "Κιάτου", "κιατ", true, 1.90),
        s(OL, "Ελαιώνα", "ελαιων", true, 2.70), s(OL, "Ρίου", "ριου", true, 1.90), s(OL, "Πατρών", "πατρ", true, 2.50),
        s(OL, "Πύργου", "πυργ", true, 1.50), s(OL, "Νέας Περάμου", "περαμ", false, 1.10), s(OL, "Πάχης", "παχη", false, 0.70),
        s(OL, "Αγίων Θεοδώρων", "θεοδωρ", false, 0.40), s(OL, "Ζευγολατιού", "ζευγολατ", false, 0.60), s(OL, "Κιάτου (πλευρικός)", "κιατ", false, 0.70),
        s(OL, "Δερβενίου", "δερβεν", false, 1.10), s(OL, "Ακράτας", "ακρατ", false, 1.40), s(OL, "Καλαβρύτων", "καλαβρυτ", false, 2.00),
        s(OL, "Δρεπάνου", "δρεπαν", false, 1.40), s(OL, "Κάτω Αχαΐας", "αχαι", false, 1.50), s(OL, "Αμαλιάδας", "αμαλιαδ", false, 0.90),
        // Μορέας
        s(MO, "Σπαθοβουνίου", "σπαθοβουν", true, 2.00), s(MO, "Νεστάνης", "νεσταν", true, 1.90), s(MO, "Γέφυρας Μάναρη", "μαναρ", true, 1.60),
        s(MO, "Βελιγοστής", "βελιγοστ", true, 1.00), s(MO, "Καλαμάτας", "καλαματ", true, 1.50), s(MO, "Πετρίνας", "πετριν", true, 2.40),
        s(MO, "Παραδεισίων", "παραδεισ", false, 0.60), s(MO, "Αρφαρών", "αρφαρ", false, 0.60), s(MO, "Θουρίας", "θουρι", false, 0.40),
        // Γέφυρα και Αττική
        s("Αττική Οδός", "Αττική Οδός (είσοδος)", "αττικ", null, 1.25),
        // Νέα Οδός Α1
        s(NO, "Αφίδνες", "αφιδν", true, 2.70, Status.OPERATOR), s(NO, "Καπανδρίτι", "καπανδριτ", false, 1.65, Status.OPERATOR),
        s(NO, "Μαλακάσα", "μαλακασα", false, 1.15, Status.OPERATOR), s(NO, "Οινόφυτα", "οινοφυτ", false, 0.55, Status.OPERATOR),
        s(NO, "Θήβα", "θηβ", true, 3.20, Status.OPERATOR), s(NO, "Θήβα (πλευρικός)", "θηβ", false, 1.25, Status.OPERATOR),
        s(NO, "Τραγάνα", "τραγαν", true, 3.15, Status.OPERATOR), s(NO, "Τραγάνα (πλευρικός)", "τραγαν", false, 2.55, Status.OPERATOR),
        // Ιόνια Οδός
        s(IO, "Κλόκοβα", "κλοκοβ", true, 2.50), s(IO, "Γαβρολίμνη", "γαβρολιμν", false, 1.75), s(IO, "Μεσολόγγι", "μεσολογγ", false, 1.05),
        s(IO, "Αγγελόκαστρο", "αγγελοκαστρ", true, 2.90), s(IO, "Κουβαράς", "κουβαρα", false, 1.35), s(IO, "Μενίδι", "μενιδ", true, 2.50),
        s(IO, "Άρτα", "αρτα", false, 0.60), s(IO, "Γοργόμυλος", "γοργομυλ", false, 0.85), s(IO, "Τέροβο", "τεροβ", true, 2.55),
        // Κεντρική Οδός
        s(KO, "Αγία Τριάδα", "αγια τριαδα", true, 1.45, Status.OPERATOR), s(KO, "Μώλος", "μωλο", false, 0.25, Status.OPERATOR),
        s(KO, "Μπράλος (Θερμοπύλες)", "μπραλ,θερμοπυλ", false, 0.50, Status.OPERATOR), s(KO, "Μαυρομαντήλα", "μαυρομαντηλ", true, 1.55, Status.OPERATOR),
        s(KO, "Αγία Μαρίνα", "αγια μαρινα", false, 1.00, Status.OPERATOR), s(KO, "Στυλίδα", "στυλιδ", false, 0.50, Status.OPERATOR),
        s(KO, "Λιανοκλάδι", "λιανοκλαδ", true, 1.40, Status.OPERATOR), s(KO, "Ανάβρα", "αναβρ", false, 1.50, Status.OPERATOR),
        s(KO, "Σοφάδες", "σοφαδ", true, 2.60, Status.OPERATOR), s(KO, "Προάστιο", "προαστι", false, 0.85, Status.OPERATOR),
        s(KO, "Τρίκαλα", "τρικαλ", true, 2.25, Status.OPERATOR), s(KO, "Τρίκαλα (πλευρικός)", "τρικαλ", false, 0.60, Status.OPERATOR),
        s(KO, "Καλαμπάκα", "καλαμπακ", false, 0.65, Status.OPERATOR), s(KO, "Οξύνεια", "οξυνει", true, 3.15, Status.OPERATOR),
        s(KO, "Αγιόφυλλο", "αγιοφυλλ", false, 1.10, Status.OPERATOR),
        // Αιγαίου: μόνο 2024
        s(AE, "Πελασγία", "πελασγ", true, null, Status.OLD, "2,60 (2024)"), s(AE, "Μοσχοχώρι", "μοσχοχωρ", true, null, Status.OLD, "3,00 (2024)"),
        s(AE, "Μακρυχώρι", "μακρυχωρ", true, null, Status.OLD, "1,90 (2024)"), s(AE, "Λεπτοκαρυά", "λεπτοκαρυ", true, null, Status.OLD, "2,40 (2024)"),
        s(AE, "Κλειδί", "κλειδ,αιγινι", true, null, Status.OLD, "1,70 (2024)"), s(AE, "Γλύφα", "γλυφ", false, null, Status.OLD, "1,90 (2024)"),
        s(AE, "Βελεστίνο", "βελεστιν", false, null, Status.OLD, "0,90 (2024)"), s(AE, "Μ. Μοναστήρι", "μοναστηρ", false, null, Status.OLD, "1,40 (2024)"),
        s(AE, "Κιλελέρ", "κιλελερ", false, null, Status.OLD, "1,80 (2024)"), s(AE, "Γυρτώνη", "γυρτων", false, null, Status.OLD, "0,50 (2024)"),
        s(AE, "Ευαγγελισμός", "ευαγγελισμ", false, null, Status.OLD, "0,90 (2024)"), s(AE, "Πυργετός", "πυργετ", false, null, Status.OLD, "1,30 (2024)"),
        s(AE, "Πλαταμώνας", "πλαταμων", false, null, Status.OLD, "0,50 (2024)"),
        // Εγνατία: ανά χιλιόμετρο από το 2026, χωρίς τιμές ανά σταθμό
        s(EG, "Τύρια", "τυρι", true, null, Status.MISSING), s(EG, "Παμβώτιδα", "παμβωτιδ", true, null, Status.MISSING),
        s(EG, "Μαλακάσι", "μαλακασι", true, null, Status.MISSING), s(EG, "Σιάτιστα", "σιατιστ", true, null, Status.MISSING),
        s(EG, "Πολύμυλος", "πολυμυλ", true, null, Status.MISSING), s(EG, "Μάλγαρα", "μαλγαρ", true, null, Status.MISSING),
        s(EG, "Ανάληψη", "αναληψ", true, null, Status.MISSING), s(EG, "Ασπροβάλτα", "ασπροβαλτ", true, null, Status.MISSING),
        s(EG, "Μουσθένη", "μουσθεν", true, null, Status.MISSING), s(EG, "Καβάλα", "καβαλ", true, null, Status.MISSING),
        s(EG, "Ίασμος", "ιασμ", true, null, Status.MISSING), s(EG, "Μέστη", "μεστη", true, null, Status.MISSING),
        s(EG, "Αρδάνιο", "αρδανι", true, null, Status.MISSING), s(EG, "Ιεροπηγή", "ιεροπηγ", true, null, Status.MISSING),
        s(EG, "Εύζωνοι", "ευζων", true, null, Status.MISSING), s(EG, "Στρυμονικό", "στρυμονικ", true, null, Status.MISSING),
        s(EG, "Προμαχώνας", "προμαχων", true, null, Status.MISSING),
        s("Ζεύξη Ακτίου–Πρέβεζας", "Σήραγγα Ακτίου", "ακτι,πρεβεζ", null, null, Status.OLD, "0,70 (2021)"),
    )

    fun norm(s: String): String = Normalizer.normalize(s.lowercase(Locale("el")), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").replace('ς', 'σ').trim()

    /** Ο σταθμός του πίνακα για ένα όνομα OSM. main: true αν είναι πάνω στον αυτοκινητόδρομο, false αν σε ράμπα. */
    fun match(osmName: String, main: Boolean?): Station? {
        val n = " " + norm(osmName) + " "
        val hits = table.filter { st -> st.stems.any { it.isNotBlank() && n.contains(it) } }
        if (hits.isEmpty()) return null
        if (hits.size == 1 || main == null) return hits.first()
        return hits.firstOrNull { it.main == main } ?: hits.first()
    }

    /** Σταθμός διοδίων στο OSM. main = true σε motorway/trunk, false σε *_link, null άγνωστο. */
    class Booth(val id: Long, val pos: LatLon, val name: String, val main: Boolean?)

    class OnRouteToll(val booth: Booth, val alongM: Double, val station: Station?) {
        val price: Double? get() = station?.price
    }

    class Summary(val tolls: List<OnRouteToll>) {
        val known: Double get() = tolls.mapNotNull { it.price }.sum()
        val unknown: Int get() = tolls.count { it.price == null }
    }

    fun query(route: Route): String {
        val parts = FuelOnRoute.boxes(route, padDeg = 0.003).joinToString("\n") { b ->
            String.format(Locale.US, " node[\"barrier\"=\"toll_booth\"](%.4f,%.4f,%.4f,%.4f);", b[0], b[1], b[2], b[3])
        }
        return "[out:json][timeout:50];\n(\n$parts\n)->.t;\n.t out body;\nway(bn.t)[\"highway\"];\nout body;"
    }

    fun parse(json: String): List<Booth> {
        val els = JSONObject(json).optJSONArray("elements") ?: return emptyList()
        val nodeMain = HashMap<Long, Boolean>()
        for (i in 0 until els.length()) {
            val e = els.optJSONObject(i) ?: continue
            if (e.optString("type") != "way") continue
            val hw = e.optJSONObject("tags")?.optString("highway").orEmpty()
            val main = when {
                hw.endsWith("_link") -> false
                hw == "motorway" || hw == "trunk" || hw == "primary" -> true
                else -> continue
            }
            val nds = e.optJSONArray("nodes") ?: continue
            for (k in 0 until nds.length()) {
                val id = nds.optLong(k)
                // Αν ένας κόμβος είναι και σε κύρια και σε ράμπα, μετράει ως ράμπα (πλευρικός).
                nodeMain[id] = (nodeMain[id] ?: true) && main
            }
        }
        val out = ArrayList<Booth>()
        for (i in 0 until els.length()) {
            val e = els.optJSONObject(i) ?: continue
            if (e.optString("type") != "node") continue
            val tags = e.optJSONObject("tags") ?: JSONObject()
            fun tag(k: String) = tags.optString(k).takeIf { it.isNotBlank() }
            val name = listOfNotNull(tag("name:el"), tag("name"), tag("operator")).joinToString(" ")
            val id = e.optLong("id")
            out += Booth(id, LatLon(e.optDouble("lat"), e.optDouble("lon")), name, nodeMain[id])
        }
        return out
    }

    /**
     * Οι σταθμοί που περνάει η διαδρομή, με τη σειρά. Θάλαμοι του ίδιου σταθμού (πολλές λωρίδες, < 250 m) μετράνε μία φορά.
     */
    fun along(route: Route, booths: List<Booth>, maxOffM: Double = 35.0): Summary {
        val on = booths.mapNotNull { b ->
            OnRoute.project(route, b.pos)?.takeIf { it.offM <= maxOffM }?.let { OnRouteToll(b, it.alongM, match(b.name, b.main)) }
        }.sortedBy { it.alongM }
        val out = ArrayList<OnRouteToll>()
        for (t in on) {
            val prev = out.lastOrNull()
            if (prev != null && t.alongM - prev.alongM < 250) continue
            out += t
        }
        return Summary(out)
    }
}
