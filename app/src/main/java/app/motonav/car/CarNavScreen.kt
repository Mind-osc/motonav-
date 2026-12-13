package app.motonav.car

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.DateTimeWithZone
import androidx.car.app.model.Distance
import androidx.car.app.model.Template
import androidx.car.app.navigation.NavigationManager
import androidx.car.app.navigation.NavigationManagerCallback
import androidx.car.app.navigation.model.Destination
import androidx.car.app.navigation.model.Lane
import androidx.car.app.navigation.model.LaneDirection
import androidx.car.app.navigation.model.Maneuver
import androidx.car.app.navigation.model.MessageInfo
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.navigation.model.RoutingInfo
import androidx.car.app.navigation.model.Step
import androidx.car.app.navigation.model.TravelEstimate
import androidx.car.app.navigation.model.Trip
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import app.motonav.R
import app.motonav.cameras.CameraStore
import app.motonav.data.ImportedPois
import app.motonav.data.SettingsRepo
import app.motonav.geo.Geo
import app.motonav.geo.LatLon
import app.motonav.i18n.tr
import app.motonav.i18n.trf
import app.motonav.nav.NavSession
import app.motonav.nav.NavState
import app.motonav.nav.Phrases
import app.motonav.nav.Simulator
import app.motonav.routing.Route
import app.motonav.routing.Turn
import app.motonav.search.OfflineGazetteer
import app.motonav.search.Place
import app.motonav.search.PlaceSearch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.TimeZone
import kotlin.math.roundToInt

/**
 * Η κύρια οθόνη στο Android Auto: χάρτης (με ταχύτητα, όριο, κάμερες), ταμπέλα στροφής με λωρίδες,
 * χρόνος άφιξης, αναζήτηση, «Κοντά μου», προορισμοί, προσομοίωση. Τα ίδια στοιχεία πάνε και στον
 * πίνακα οργάνων του αυτοκινήτου (όπου υποστηρίζεται) και σε ειδοποίηση όταν βλέπεις άλλη εφαρμογή.
 */
class CarNavScreen(carContext: CarContext) : Screen(carContext) {
    private val session: NavSession = CarBridge.session(carContext, lifecycleScope)
    private val renderer = CarMapRenderer(carContext).also { it.session = session }
    private val navManager = carContext.getCarService(NavigationManager::class.java)
    private val notifier = CarTurnNotifier(carContext)
    private var started = false
    private var tomtomKey = ""

    private val gps = LocationListener { loc: Location ->
        if (Simulator.active) return@LocationListener
        // Αν το κινητό στέλνει ήδη στίγματα στην ίδια πλοήγηση, δεν στέλνουμε διπλά.
        if (CarBridge.ownsSession(session) || session.lastFixAgeMs > 2500) session.onLocation(loc)
        renderer.update()
    }

    init {
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(renderer)
        navManager.setNavigationManagerCallback(object : NavigationManagerCallback {
            override fun onStopNavigation() {
                Simulator.active = false
                session.stop()
                invalidate()
            }
        })
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                startGps()
                loadSettings()
                // Έλεγχος κάθε δευτερόλεπτο (δουλεύει και χωρίς ανοιχτή την εφαρμογή στο κινητό).
                lifecycleScope.launch {
                    var last: List<Any?>? = null
                    while (true) {
                        val key = listOf(
                            session.navigating, session.route, session.destination, session.destinationName,
                            session.planning, session.arrived, session.muted, session.error, Simulator.active, Simulator.speedUp,
                            session.state?.next, session.state?.distToNextM?.let { (it / 10).roundToInt() },
                            session.state?.remainingS?.let { (it / 60).roundToInt() }, CarBridge.carVisible,
                        )
                        if (key != last) {
                            last = key
                            syncNavigationState()
                            renderer.update()
                            invalidate()
                        }
                        delay(1000)
                    }
                }
                lifecycleScope.launch { simulate() }
            }

            override fun onDestroy(owner: LifecycleOwner) {
                runCatching { carContext.getSystemService(LocationManager::class.java).removeUpdates(gps) }
                if (started) navManager.navigationEnded()
                notifier.clear()
                renderer.release()
                CarBridge.release()
            }
        })
    }

    private fun loadSettings() {
        lifecycleScope.launch {
            val repo = SettingsRepo(carContext.applicationContext)
            val display = repo.display.first()
            tomtomKey = display.tomtomKey
            if (session.trafficKey.isBlank()) session.trafficKey = display.tomtomKey
            renderer.showCameras = display.showCameras
            renderer.glass = repo.theme.first().glass
            renderer.cameras = withContext(Dispatchers.IO) {
                runCatching {
                    ImportedPois.init(carContext.applicationContext)
                    val store = CameraStore(carContext.applicationContext)
                    store.merge(store.loadOsm(), store.loadMine(), store.loadBundled() + ImportedPois.cameras())
                }.getOrDefault(emptyList())
            }
            renderer.update()
        }
    }

    private fun startGps() {
        if (ContextCompat.checkSelfPermission(carContext, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        runCatching {
            carContext.getSystemService(LocationManager::class.java)
                .requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, gps, Looper.getMainLooper())
        }
    }

    /**
     * Προσομοίωση από το αυτοκίνητο: «ψεύτικο» GPS πάνω στη διαδρομή με το όριο του δρόμου × 1/2/4.
     * Αν είναι ανοιχτή η εφαρμογή στο κινητό, την κάνει εκείνη (δεν στέλνουμε διπλά).
     */
    private suspend fun simulate() {
        var current: Route? = null
        var along = 0.0
        var pos: LatLon? = null
        while (true) {
            delay(1000)
            if (!session.navigating && Simulator.active && CarBridge.ownsSession(session)) Simulator.active = false
            val r = session.route
            if (!Simulator.active || !session.navigating || r == null || r.points.size < 2) { current = null; pos = null; continue }
            if (!CarBridge.ownsSession(session) && session.lastFixAgeMs <= 2500) continue
            if (r !== current) {
                along = pos?.let { app.motonav.routing.OnRoute.project(r, it)?.alongM } ?: 0.0
                current = r
            }
            val kmh = (r.speedLimitAt(along) ?: 50).coerceIn(30, 130).toDouble()
            along = (along + kmh / 3.6 * Simulator.speedUp).coerceAtMost(r.lengthM)
            val p = r.pointAt(along)
            val ahead = r.pointAt((along + 20.0).coerceAtMost(r.lengthM))
            pos = p
            val loc = Location("sim").apply {
                latitude = p.lat
                longitude = p.lon
                if (Geo.distance(p, ahead) > 1.0) bearing = Geo.bearing(p, ahead).toFloat()
                speed = (kmh / 3.6).toFloat()
                accuracy = 4f
                time = System.currentTimeMillis()
                elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            }
            session.onLocation(loc)
            renderer.update()
        }
    }

    /** Λέμε στο Android Auto πότε πλοηγούμαστε (για να μη μιλάνε δύο εφαρμογές μαζί) και του δίνουμε τη στροφή. */
    private fun syncNavigationState() {
        if (session.navigating && !started) {
            started = true
            runCatching { navManager.navigationStarted() }
        } else if (!session.navigating && started) {
            started = false
            runCatching { navManager.navigationEnded() }
        }
        val st = session.state
        val next = st?.next
        if (session.navigating && !session.arrived && st != null && next != null) {
            runCatching { navManager.updateTrip(trip(st, next)) }
            notifier.update(CarBridge.carVisible, next, st.distToNextM)
        } else {
            notifier.clear()
        }
    }

    private fun here(): LatLon? = session.lastLocation?.let { LatLon(it.latitude, it.longitude) }

    /** Νέος προορισμός (από λίστα, αναζήτηση, «Κοντά μου», φωνή): πάμε στην προεπισκόπηση της διαδρομής. */
    fun goTo(place: Place) {
        if (session.navigating) {
            Simulator.active = false
            session.stop()
        }
        session.pick(place.latLon, place.name)
        screenManager.popToRoot()
        screenManager.push(CarRoutePreviewScreen(carContext, session) { renderer.update() })
    }

    /** «Ok Google, πήγαινε στο …» (και άλλες εφαρμογές που ζητάνε πλοήγηση). */
    fun handleIntent(intent: Intent?) {
        if (intent?.action != CarContext.ACTION_NAVIGATE) return
        val req = CarLogic.parseNavigate(intent.dataString) ?: return
        req.point?.let { p ->
            goTo(Place(req.label ?: tr("Προορισμός"), "", p.lat, p.lon))
            return
        }
        val q = req.query ?: return
        lifecycleScope.launch {
            val near = here()
            val found = runCatching { PlaceSearch(tomtomKey).text(q, near, thorough = true).firstOrNull() }.getOrNull()
                ?: runCatching { OfflineGazetteer.search(q, near).firstOrNull() }.getOrNull()
            if (found == null) CarToast.makeText(carContext, trf("Δεν βρέθηκε: {0}", q), CarToast.LENGTH_LONG).show()
            else goTo(found)
        }
    }

    /** Στο Android Auto μόνο ένα κουμπί της μπάρας μπορεί να έχει κείμενο· τα άλλα είναι εικονίδια. */
    private fun action(title: String, onClick: () -> Unit): Action =
        Action.Builder().setTitle(title).setOnClickListener { onClick(); invalidate() }.build()

    private fun iconAction(res: Int, onClick: () -> Unit): Action =
        Action.Builder()
            .setIcon(CarIcon.Builder(IconCompat.createWithResource(carContext, res)).build())
            .setOnClickListener { onClick(); invalidate() }
            .build()

    private fun openDestinations() = screenManager.push(CarDestinationsScreen(carContext) { goTo(it) })
    private fun openSearch() = screenManager.push(CarSearchScreen(carContext, ::here, tomtomKey) { goTo(it) })
    private fun openNearby() = screenManager.push(CarCategoryScreen(carContext, ::here, tomtomKey) { goTo(it) })
    private fun openPreview() = screenManager.push(CarRoutePreviewScreen(carContext, session) { renderer.update() })

    private fun zoom(delta: Int) {
        renderer.zoomDelta = CarLogic.zoomStep(renderer.zoomDelta, delta)
        renderer.update()
    }

    override fun onGetTemplate(): Template {
        val strip = ActionStrip.Builder()
        val route = session.route
        when {
            session.navigating -> {
                strip.addAction(action(tr("Τέλος")) { Simulator.active = false; session.stop() })
                strip.addAction(iconAction(if (session.muted) R.drawable.ic_car_mute else R.drawable.ic_car_sound) { session.toggleMute() })
                strip.addAction(iconAction(R.drawable.ic_car_search) { openSearch() })
                if (Simulator.active) strip.addAction(iconAction(R.drawable.ic_car_fast) {
                    Simulator.speedUp = when (Simulator.speedUp) { 1 -> 2; 2 -> 4; else -> 1 }
                    CarToast.makeText(carContext, trf("Προσομοίωση {0}×", Simulator.speedUp), CarToast.LENGTH_SHORT).show()
                })
                else strip.addAction(iconAction(R.drawable.ic_car_nearby) { openNearby() })
            }
            route != null -> {
                strip.addAction(action(tr("Ξεκίνα")) { Simulator.active = false; session.start() })
                strip.addAction(iconAction(R.drawable.ic_car_sim) { openPreview() })
                strip.addAction(iconAction(R.drawable.ic_car_close) { session.clear() })
                strip.addAction(iconAction(R.drawable.ic_car_search) { openSearch() })
            }
            else -> {
                strip.addAction(action(tr("Αναζήτηση")) { openSearch() })
                strip.addAction(iconAction(R.drawable.ic_car_place) { openDestinations() })
                strip.addAction(iconAction(R.drawable.ic_car_nearby) { openNearby() })
            }
        }
        val mapStrip = ActionStrip.Builder()
            .addAction(iconAction(R.drawable.ic_car_plus) { zoom(1) })
            .addAction(iconAction(R.drawable.ic_car_minus) { zoom(-1) })
            .build()
        val b = NavigationTemplate.Builder().setActionStrip(strip.build()).setMapActionStrip(mapStrip)

        val st = session.state
        val next = st?.next
        when {
            session.navigating && session.arrived -> b.setNavigationInfo(MessageInfo.Builder(tr("Έφτασες!")).build())
            session.navigating && st != null && next != null -> {
                b.setNavigationInfo(RoutingInfo.Builder().setCurrentStep(step(st, next), distance(st.distToNextM)).build())
                b.setDestinationTravelEstimate(destinationEstimate(st))
            }
            session.navigating || session.planning -> b.setNavigationInfo(RoutingInfo.Builder().setLoading(true).build())
            route != null -> {
                b.setNavigationInfo(
                    MessageInfo.Builder(session.destinationName ?: tr("Προορισμός"))
                        .setText(trf("{0} · {1} — πάτα «Ξεκίνα»", CarText.time(route.durationS * session.trafficFactor), CarText.km(route.lengthM)))
                        .build(),
                )
            }
            session.error != null -> b.setNavigationInfo(MessageInfo.Builder(tr("Δεν βγήκε διαδρομή")).setText(session.error?.message ?: "").build())
            else -> b.setNavigationInfo(MessageInfo.Builder("Streetwolf").setText(tr("Πάτα «Αναζήτηση», τον προορισμό ή «Κοντά μου»")).build())
        }
        return b.build()
    }

    /** Η επόμενη στροφή, με τις λωρίδες όταν τις ξέρουμε. */
    private fun step(st: NavState, next: app.motonav.routing.Maneuver): Step {
        val road = Phrases.road(next)
        val b = Step.Builder(listOfNotNull(Phrases.action(next).replaceFirstChar { it.uppercase() }, road).joinToString(" · "))
            .setManeuver(maneuver(next))
        road?.let { b.setRoad(it) }
        val lanes = if (session.rerouting) null else session.route?.lanesAt(st.progressM)
        if (!lanes.isNullOrEmpty()) {
            lanes.take(MAX_LANES).forEach { lane ->
                val l = Lane.Builder()
                val dirs = lane.directions.ifEmpty { listOf("STRAIGHT") }
                dirs.forEach { d -> l.addDirection(LaneDirection.create(CarLogic.laneShape(d), lane.follow != null && d == lane.follow)) }
                b.addLane(l.build())
            }
            b.setLanesImage(CarIcon.Builder(IconCompat.createWithBitmap(CarArt.lanes(lanes.take(MAX_LANES)))).build())
        }
        return b.build()
    }

    private fun destinationEstimate(st: NavState): TravelEstimate {
        val remainingS = st.remainingS * session.trafficFactor
        return TravelEstimate.Builder(
            distance(st.remainingM),
            DateTimeWithZone.create(System.currentTimeMillis() + (remainingS * 1000).toLong(), TimeZone.getDefault()),
        ).setRemainingTimeSeconds(remainingS.toLong()).build()
    }

    /** Για τον πίνακα οργάνων και τις ειδοποιήσεις του αυτοκινήτου. */
    private fun trip(st: NavState, next: app.motonav.routing.Maneuver): Trip {
        val perM = if (st.remainingM > 1) st.remainingS * session.trafficFactor / st.remainingM else 0.0
        val toNextS = (st.distToNextM * perM).toLong()
        val stepEstimate = TravelEstimate.Builder(
            distance(st.distToNextM),
            DateTimeWithZone.create(System.currentTimeMillis() + toNextS * 1000, TimeZone.getDefault()),
        ).setRemainingTimeSeconds(toNextS).build()
        val dest = Destination.Builder().setName(session.destinationName ?: tr("Προορισμός")).build()
        return Trip.Builder()
            .addStep(step(st, next), stepEstimate)
            .addDestination(dest, destinationEstimate(st))
            .apply { session.route?.streetAt(st.progressM)?.let { setCurrentRoad(it) } }
            .build()
    }

    private fun distance(m: Double): Distance = when {
        m < 1000 -> Distance.create(((m / 10).roundToInt() * 10).toDouble(), Distance.UNIT_METERS)
        else -> Distance.create((m / 100).roundToInt() / 10.0, Distance.UNIT_KILOMETERS_P1)
    }

    private fun maneuver(m: app.motonav.routing.Maneuver): Maneuver {
        val roundabout = m.turn == Turn.ROUNDABOUT || m.turn == Turn.ROUNDABOUT_LEFT
        val type = when (m.turn) {
            Turn.STRAIGHT -> Maneuver.TYPE_STRAIGHT
            Turn.LEFT -> Maneuver.TYPE_TURN_NORMAL_LEFT
            Turn.SLIGHT_LEFT -> Maneuver.TYPE_TURN_SLIGHT_LEFT
            Turn.SHARP_LEFT -> Maneuver.TYPE_TURN_SHARP_LEFT
            Turn.RIGHT -> Maneuver.TYPE_TURN_NORMAL_RIGHT
            Turn.SLIGHT_RIGHT -> Maneuver.TYPE_TURN_SLIGHT_RIGHT
            Turn.SHARP_RIGHT -> Maneuver.TYPE_TURN_SHARP_RIGHT
            Turn.KEEP_LEFT -> Maneuver.TYPE_KEEP_LEFT
            Turn.KEEP_RIGHT -> Maneuver.TYPE_KEEP_RIGHT
            Turn.UTURN -> Maneuver.TYPE_U_TURN_LEFT
            Turn.EXIT_LEFT -> Maneuver.TYPE_OFF_RAMP_NORMAL_LEFT
            Turn.EXIT_RIGHT -> Maneuver.TYPE_OFF_RAMP_NORMAL_RIGHT
            Turn.ROUNDABOUT, Turn.ROUNDABOUT_LEFT ->
                if (m.exit > 0) Maneuver.TYPE_ROUNDABOUT_ENTER_AND_EXIT_CCW else Maneuver.TYPE_ROUNDABOUT_ENTER_CCW
            Turn.ARRIVE -> Maneuver.TYPE_DESTINATION
        }
        return Maneuver.Builder(type)
            .setIcon(CarIcon.Builder(IconCompat.createWithBitmap(CarArt.arrow(m.turn, m.exit))).build())
            .apply { if (roundabout && m.exit > 0) setRoundaboutExitNumber(m.exit) }
            .build()
    }

    private companion object {
        const val MAX_LANES = 7
    }
}
