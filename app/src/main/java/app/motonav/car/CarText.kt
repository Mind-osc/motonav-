package app.motonav.car

import app.motonav.i18n.trf
import app.motonav.routing.RouteType
import app.motonav.i18n.tr
import java.util.Locale
import kotlin.math.roundToInt

/** Κείμενα για την οθόνη του αυτοκινήτου. */
object CarText {
    fun km(m: Double): String =
        if (m < 1000) "${((m / 10).roundToInt() * 10)} m" else String.format(Locale("el", "GR"), "%.1f km", m / 1000)

    fun time(seconds: Double): String {
        val min = (seconds / 60).roundToInt()
        return if (min >= 60) trf("{0} ώ {1} λ", min / 60, min % 60) else trf("{0} λεπτά", min)
    }

    fun routeType(t: RouteType): String = when (t) {
        RouteType.FASTEST -> tr("Γρήγορη")
        RouteType.TWISTY -> tr("Στροφές")
        RouteType.DIRT -> tr("Χώμα")
        RouteType.TRAFFIC -> tr("Κίνηση")
    }
}
