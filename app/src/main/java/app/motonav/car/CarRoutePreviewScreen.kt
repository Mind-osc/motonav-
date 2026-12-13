package app.motonav.car

import android.text.SpannableString
import android.text.Spanned
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Distance
import androidx.car.app.model.DistanceSpan
import androidx.car.app.model.DurationSpan
import androidx.car.app.model.ItemList
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.RoutePreviewNavigationTemplate
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import app.motonav.R
import app.motonav.i18n.tr
import app.motonav.i18n.trf
import app.motonav.nav.NavSession
import app.motonav.nav.Simulator
import app.motonav.routing.Route
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Πριν το «Ξεκίνα»: η διαδρομή και οι εναλλακτικές της στη λίστα (ο χάρτης δείχνει όποια διαλέξεις),
 * τύπος διαδρομής και προσομοίωση.
 */
class CarRoutePreviewScreen(
    carContext: CarContext,
    private val session: NavSession,
    private val onMapChanged: () -> Unit,
) : Screen(carContext) {
    /** Σταθερή σειρά στη λίστα, ακόμη κι όταν αλλάζει η «κύρια» διαδρομή στο session. */
    private var shown: List<Route> = emptyList()
    private var selected = 0

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                lifecycleScope.launch {
                    var last: List<Any?>? = null
                    while (true) {
                        if (session.canAskAlternatives) session.requestAlternatives()
                        val key = listOf(session.route, session.alternatives, session.alternativesLoading, session.planning, session.error, session.routeType, session.navigating)
                        if (key != last) {
                            last = key
                            if (session.navigating) { screenManager.pop(); return@launch }
                            refreshList()
                            onMapChanged()
                            invalidate()
                        }
                        delay(500)
                    }
                }
            }
        })
    }

    private fun refreshList() {
        val main = session.route
        val all = listOfNotNull(main) + session.alternatives.map { it.route }
        // Αν είναι οι ίδιες διαδρομές με άλλη σειρά (διάλεξες εναλλακτική), κρατάμε τη σειρά της λίστας.
        if (shown.size == all.size && shown.all { r -> all.any { it === r } }) return
        shown = all
        selected = 0
    }

    private fun select(index: Int) {
        val r = shown.getOrNull(index) ?: return
        selected = index
        if (r !== session.route) {
            val i = session.alternatives.indexOfFirst { it.route === r }
            if (i >= 0) session.selectAlternative(i)
        }
        onMapChanged()
        invalidate()
    }

    private fun icon(res: Int) = CarIcon.Builder(IconCompat.createWithResource(carContext, res)).build()

    override fun onGetTemplate(): Template {
        val b = RoutePreviewNavigationTemplate.Builder()
            .setTitle(session.destinationName ?: tr("Προορισμός"))
            .setHeaderAction(Action.BACK)
        val strip = ActionStrip.Builder()
            .addAction(
                Action.Builder().setTitle(CarText.routeType(session.routeType)).setOnClickListener {
                    val next = CarLogic.nextRouteType(session.routeType, session.trafficKey.isNotBlank())
                    session.chooseRouteType(next)
                    CarToast.makeText(carContext, trf("Διαδρομή: {0}", CarText.routeType(next)), CarToast.LENGTH_SHORT).show()
                    invalidate()
                }.build(),
            )
            .addAction(
                Action.Builder().setIcon(icon(R.drawable.ic_car_sim)).setOnClickListener {
                    if (session.route == null) return@setOnClickListener
                    Simulator.speedUp = 1
                    Simulator.active = true
                    session.start()
                }.build(),
            )
        b.setActionStrip(strip.build())
        b.setNavigateAction(Action.Builder().setTitle(tr("Ξεκίνα")).setOnClickListener {
            if (session.route == null) return@setOnClickListener
            Simulator.active = false
            session.start()
        }.build())

        val error = session.error
        if (shown.isEmpty()) {
            if (session.planning || error == null) return b.setLoading(true).build()
            val list = ItemList.Builder().setNoItemsMessage(trf("Δεν βγήκε διαδρομή: {0}", error.message ?: "")).build()
            return b.setItemList(list).build()
        }
        val list = ItemList.Builder().setOnSelectedListener { select(it) }.setSelectedIndex(selected.coerceIn(0, shown.size - 1))
        shown.forEachIndexed { i, r ->
            val secs = r.durationS * session.trafficFactor
            val name = if (i == 0) CarText.routeType(session.routeType) else trf("Εναλλακτική {0}", i)
            val title = SpannableString("  · $name").apply {
                setSpan(DurationSpan.create(secs.roundToInt().toLong()), 0, 1, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
            }
            val dist = SpannableString(" ").apply {
                setSpan(DistanceSpan.create(distance(r.lengthM)), 0, 1, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
            }
            list.addItem(Row.Builder().setTitle(title).addText(dist).build())
        }
        if (session.alternativesLoading) b.setTitle(trf("{0} · ψάχνω εναλλακτικές…", session.destinationName ?: tr("Προορισμός")))
        return b.setItemList(list.build()).build()
    }

    private fun distance(m: Double): Distance =
        if (m < 1000) Distance.create(m, Distance.UNIT_METERS) else Distance.create(m / 1000, Distance.UNIT_KILOMETERS_P1)
}
