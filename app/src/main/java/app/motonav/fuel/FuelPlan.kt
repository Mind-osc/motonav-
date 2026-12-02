package app.motonav.fuel

/**
 * Σχεδιασμός ανεφοδιασμού: με την αυτονομία της μηχανής (km με γεμάτο), ένα περιθώριο ασφαλείας (%)
 * και πόσο γεμάτο ξεκινάς, διαλέγει πού να γεμίσεις πάνω στη διαδρομή.
 * Άπληστα: σε κάθε βήμα το πιο μακρινό βενζινάδικο που φτάνεις χωρίς να πέσεις στο περιθώριο
 * (λιγότερες στάσεις). Αν δεν φτάνεις στο επόμενο, λέει πού τελειώνει η ασφαλής βενζίνη.
 */
object FuelPlan {
    data class Result(
        /** Πού να γεμίσεις, με τη σειρά. */
        val stops: List<FuelOnRouteStop>,
        /** Αν δεν φτάνεις: μέτρα από την αρχή όπου τελειώνει η ασφαλής βενζίνη. */
        val shortfallAtM: Double?,
    )

    fun plan(
        stations: List<FuelOnRouteStop>,
        lengthM: Double,
        rangeKm: Int,
        reservePct: Int,
        startFraction: Double,
        fromM: Double = 0.0,
    ): Result {
        if (rangeKm <= 0) return Result(emptyList(), null)
        val full = rangeKm * 1000.0
        val reserve = full * reservePct.coerceIn(0, 90) / 100.0
        val sorted = stations.filter { it.alongM > fromM && it.alongM < lengthM }.sortedBy { it.alongM }
        val out = mutableListOf<FuelOnRouteStop>()
        var pos = fromM
        var reach = pos + (full * startFraction.coerceIn(0.0, 1.0) - reserve).coerceAtLeast(0.0)
        while (reach < lengthM) {
            val next = sorted.lastOrNull { it.alongM > pos && it.alongM <= reach }
                ?: return Result(out, reach)
            out += next
            pos = next.alongM
            reach = pos + (full - reserve)
        }
        return Result(out, null)
    }
}
