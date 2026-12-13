package app.motonav.car

import androidx.car.app.navigation.model.LaneDirection
import app.motonav.geo.LatLon
import app.motonav.routing.RouteType
import java.net.URLDecoder

/** Καθαρή λογική του Android Auto (χωρίς Android), για να ελέγχεται με τεστ. */
object CarLogic {
    /** Τι ζήτησε το «Ok Google, πήγαινε…»: σημείο, ή κείμενο για αναζήτηση, και όνομα αν υπάρχει. */
    data class NavRequest(val point: LatLon?, val query: String?, val label: String?)

    private val COORD = Regex("""^\s*(-?\d+(?:\.\d+)?)\s*,\s*(-?\d+(?:\.\d+)?)\s*(?:\((.*)\))?\s*$""")

    /** geo:lat,lon · geo:lat,lon?q=lat,lon(Όνομα) · geo:0,0?q=διεύθυνση · google.navigation:q=… */
    fun parseNavigate(uri: String?): NavRequest? {
        if (uri.isNullOrBlank()) return null
        val s = uri.trim()
        val body = when {
            s.startsWith("geo:", ignoreCase = true) -> s.substring(4)
            s.startsWith("google.navigation:", ignoreCase = true) -> "0,0?" + s.substringAfter(':')
            else -> return null
        }
        val path = body.substringBefore('?')
        val params = body.substringAfter('?', "").split('&').mapNotNull {
            val k = it.substringBefore('=', "")
            if (k.isEmpty()) null else k.lowercase() to decode(it.substringAfter('='))
        }.toMap()
        val q = params["q"]?.trim()?.takeIf { it.isNotEmpty() }
        q?.let { COORD.matchEntire(it) }?.let { m ->
            val p = LatLon(m.groupValues[1].toDouble(), m.groupValues[2].toDouble())
            if (valid(p)) return NavRequest(p, null, m.groupValues[3].trim().takeIf { it.isNotEmpty() })
        }
        val here = COORD.matchEntire(path)?.let { LatLon(it.groupValues[1].toDouble(), it.groupValues[2].toDouble()) }?.takeIf(::valid)
        if (q != null) return NavRequest(null, q, q)
        return here?.let { NavRequest(it, null, null) }
    }

    private fun valid(p: LatLon) = !(p.lat == 0.0 && p.lon == 0.0) && p.lat in -90.0..90.0 && p.lon in -180.0..180.0

    private fun decode(s: String) = runCatching { URLDecoder.decode(s, "UTF-8") }.getOrDefault(s)

    /** Το σχήμα μιας λωρίδας για το Android Auto (από τα ονόματα που βγάζει η διαδρομή). */
    fun laneShape(direction: String?): Int = when (direction) {
        "SLIGHT_RIGHT" -> LaneDirection.SHAPE_SLIGHT_RIGHT
        "RIGHT" -> LaneDirection.SHAPE_NORMAL_RIGHT
        "SHARP_RIGHT" -> LaneDirection.SHAPE_SHARP_RIGHT
        "SLIGHT_LEFT" -> LaneDirection.SHAPE_SLIGHT_LEFT
        "LEFT" -> LaneDirection.SHAPE_NORMAL_LEFT
        "SHARP_LEFT" -> LaneDirection.SHAPE_SHARP_LEFT
        "RIGHT_U_TURN" -> LaneDirection.SHAPE_U_TURN_RIGHT
        "LEFT_U_TURN" -> LaneDirection.SHAPE_U_TURN_LEFT
        else -> LaneDirection.SHAPE_STRAIGHT
    }

    /** Επόμενος τύπος διαδρομής στο κουμπί του αυτοκινήτου (η «Κίνηση» μόνο με κλειδί TomTom). */
    fun nextRouteType(now: RouteType, traffic: Boolean): RouteType {
        val order = listOf(RouteType.FASTEST, RouteType.TWISTY, RouteType.DIRT) + if (traffic) listOf(RouteType.TRAFFIC) else emptyList()
        val i = order.indexOf(now)
        return order[(i + 1).mod(order.size)]
    }

    /** Ζουμ του χάρτη με τα κουμπιά + / − (όρια για να μη χαθεί το βελάκι). */
    fun zoomStep(now: Double, delta: Int): Double = (now + delta).coerceIn(-3.0, 2.0)

    /** Τα κουτάκια πάνω στον χάρτη: όλα με το ίδιο κενό από τις άκρες και μεταξύ τους. */
    data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float)

    /**
     * Θέσεις για ταχύτητα και όριο (κάτω αριστερά, στη σειρά) και κάμερα (πάνω αριστερά) μέσα στο ελεύθερο
     * κομμάτι της οθόνης. Ίδιο κενό gap παντού: από τις άκρες και μεταξύ των κουτιών.
     */
    fun layout(vl: Float, vt: Float, vr: Float, vb: Float, gap: Float, speed: Float, limit: Float?, camW: Float?, camH: Float): Triple<Box, Box?, Box?> {
        val sp = Box(vl + gap, vb - gap - speed, vl + gap + speed, vb - gap)
        val lim = limit?.let { Box(sp.right + gap, vb - gap - it, sp.right + gap + it, vb - gap) }
        val cam = camW?.let { Box(vl + gap, vt + gap, (vl + gap + it).coerceAtMost(vr - gap), vt + gap + camH) }
        return Triple(sp, lim, cam)
    }
}
