@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package app.motonav.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.aspectRatio
import app.motonav.ui.theme.Tokens
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import app.motonav.group.VoiceRecorder
import app.motonav.group.NavShare
import app.motonav.group.GroupLink
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.platform.LocalClipboardManager
import app.motonav.routing.Turn
import app.motonav.routing.Lane
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.onSizeChanged
import app.motonav.search.Place
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import android.Manifest
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import android.os.Build
import app.motonav.nav.NavBus
import app.motonav.nav.NavService
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import app.motonav.cameras.CameraAlerts
import app.motonav.cameras.CameraClient
import app.motonav.cameras.CameraStore
import app.motonav.cameras.SpeedCamera
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import app.motonav.data.DisplayPrefs
import app.motonav.routing.RouteType
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.motonav.data.SettingsRepo
import app.motonav.sensors.InstrumentEngine
import app.motonav.sensors.Instruments
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Looper
import android.os.SystemClock
import org.maplibre.android.location.OnCameraTrackingChangedListener
import org.maplibre.android.location.OnLocationCameraTransitionListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.outlined.Star as OutlinedStar
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import app.motonav.fuel.FuelOnRoute
import app.motonav.fuel.FuelOnRouteStop
import app.motonav.fuel.FuelStation
import app.motonav.hazards.Hazard
import app.motonav.hazards.HazardKind
import app.motonav.hazards.HazardStore
import app.motonav.hazards.Hazards
import app.motonav.routing.ElevationProfile
import app.motonav.weather.Sky
import app.motonav.weather.WeatherPoint
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.ui.platform.LocalView
import app.motonav.R
import app.motonav.geo.Geo
import app.motonav.geo.LatLon
import app.motonav.nav.NavSession
import app.motonav.nav.NavState
import app.motonav.nav.Phrases
import app.motonav.routing.BRouterClient
import app.motonav.routing.Route
import app.motonav.routing.RoutingException
import app.motonav.ui.theme.AppColors
import app.motonav.ui.theme.LocalAppColors
import app.motonav.ui.theme.MotoType
import app.motonav.ui.theme.Radius
import app.motonav.ui.theme.Space
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.LocationComponentOptions
import org.maplibre.android.location.modes.CameraMode
import org.maplibre.android.location.modes.RenderMode
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import app.motonav.i18n.tr
import app.motonav.i18n.trf

// Προσωρινά online χάρτες OpenFreeMap (OpenStreetMap, δωρεάν, χωρίς κλειδί).
// Οι διαδρομές είναι ήδη offline (BRouter). Ο offline χάρτης έρχεται μετά.
private const val STYLE_DARK = "https://tiles.openfreemap.org/styles/dark"
private const val STYLE_LIGHT = "https://tiles.openfreemap.org/styles/liberty"

/** Μεγέθη για όρθια και πλάγια οθόνη. Στην πλάγια όλα πιο μικρά, για να φαίνεται ο χάρτης. */
data class Sizes(
    val button: Dp,
    val speedBox: Dp,
    val speedText: TextStyle,
    val maneuverIcon: Dp,
    val maneuverText: TextStyle,
    val panelPadding: Dp,
    val sideWidth: Dp,
    /** Στρογγυλά όργανα (πυξίδα, υψόμετρο). */
    val dial: Dp,
    /** Μικρά κουμπιά (σίγαση, κέντραρε, αναζήτηση, ρυθμίσεις στην όρθια). */
    val smallButton: Dp,
)

private val Portrait = Sizes(
    button = 56.dp,
    speedBox = 76.dp,
    speedText = MotoType.speed.copy(fontSize = 38.sp, lineHeight = 40.sp),
    maneuverIcon = 64.dp,
    maneuverText = MotoType.maneuver.copy(fontSize = 34.sp, lineHeight = 38.sp),
    panelPadding = Space.md,
    sideWidth = Dp.Unspecified,
    dial = 56.dp,
    smallButton = 48.dp,
)

private val Landscape = Sizes(
    button = 56.dp,
    speedBox = 80.dp,
    speedText = MotoType.speed.copy(fontSize = 38.sp, lineHeight = 40.sp),
    maneuverIcon = 52.dp,
    maneuverText = MotoType.maneuver.copy(fontSize = 28.sp, lineHeight = 32.sp),
    panelPadding = Space.sm,
    sideWidth = 300.dp,
    dial = 56.dp,
    smallButton = 48.dp,
)

private val LocalSizes = staticCompositionLocalOf { Portrait }

/** S01 Χάρτης + S03/S04 προορισμός και διαδρομή + S05 πλοήγηση (πρώτη έκδοση). */
@Composable
fun MapScreen(
    display: DisplayPrefs,
    onOpenSettings: () -> Unit,
    onOpenOffline: () -> Unit = {},
    shownTrack: List<LatLon>? = null,
    onClearTrack: () -> Unit = {},
    pip: Boolean = false,
) {
    val context = LocalContext.current
    val c = LocalAppColors.current
    val scope = rememberCoroutineScope()
    val session = remember { NavSession(context, scope) }
    // Το Android Auto δείχνει την ίδια πλοήγηση με το κινητό.
    DisposableEffect(session) {
        app.motonav.car.CarBridge.phoneSession = session
        onDispose { if (app.motonav.car.CarBridge.phoneSession === session) app.motonav.car.CarBridge.phoneSession = null }
    }
    DisposableEffect(Unit) { onDispose { session.dispose() } }

    var hasLocation by remember { mutableStateOf(hasLocationPermission(context)) }
    val askLocation = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result -> hasLocation = result.values.any { it } }
    val requestLocation = {
        askLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
    LaunchedEffect(Unit) { if (!hasLocation) requestLocation() }
    LaunchedEffect(Unit) { LayoutPrefs.init(context) }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    // Μπαταρία: στο παρασκήνιο GPS μόνο αν πλοηγείσαι ή μοιράζεσαι θέση στην παρέα.
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val foreground = lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    val gps = rememberGps(hasLocation, active = foreground || session.navigating || session.recordingFree || GroupLink.code != null)
    // Οθόνη αναμμένη μόνο στην πλοήγηση ή όταν κινείσαι (και 3 λεπτά μετά). Αλλιώς σβήνει κανονικά.
    val view = LocalView.current
    var movingAt by remember { mutableStateOf(0L) }
    LaunchedEffect(gps.value.speedKmh) {
        if ((gps.value.speedKmh ?: 0f) >= 10f) movingAt = SystemClock.elapsedRealtime()
    }
    LaunchedEffect(session.navigating, movingAt) {
        if (session.navigating) { view.keepScreenOn = true; return@LaunchedEffect }
        val left = KEEP_ON_AFTER_MOVING_MS - (SystemClock.elapsedRealtime() - movingAt)
        if (movingAt != 0L && left > 0) {
            view.keepScreenOn = true
            kotlinx.coroutines.delay(left)
        }
        view.keepScreenOn = false
    }
    // GPS κλειστό: το παράθυρο του Android «Ενεργοποίηση τοποθεσίας» (ένα «OK»), αλλιώς οι Ρυθμίσεις τοποθεσίας.
    val gpsDialog = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { }
    val turnOnGps: () -> Unit = {
        val openSettings = {
            runCatching {
                context.startActivity(
                    android.content.Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
        try {
            val request = com.google.android.gms.location.LocationSettingsRequest.Builder()
                .addLocationRequest(
                    com.google.android.gms.location.LocationRequest.Builder(
                        com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY, 1000L,
                    ).build(),
                )
                .setAlwaysShow(true)
                .build()
            com.google.android.gms.location.LocationServices.getSettingsClient(context)
                .checkLocationSettings(request)
                .addOnFailureListener { e ->
                    if (e is com.google.android.gms.common.api.ResolvableApiException) {
                        runCatching { gpsDialog.launch(androidx.activity.result.IntentSenderRequest.Builder(e.resolution).build()) }
                            .onFailure { openSettings() }
                    } else {
                        openSettings()
                    }
                }
        } catch (_: Throwable) {
            openSettings() // χωρίς Google Play Services
        }
    }
    // Trip A: ξεκινάει από το μηδέν με κάθε πλοήγηση/καταγραφή και σταματάει στο τέλος της.
    var wasRiding by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(session.recording) {
        val prev = wasRiding
        wasRiding = session.recording
        if (prev == false && session.recording) app.motonav.trips.TripMeter.startRide()
        if (prev == true && !session.recording) app.motonav.trips.TripMeter.endRide()
    }
    LaunchedEffect(gps.value.location) { gps.value.location?.let(session::onLocation) }
    // Προσομοίωση: «ψεύτικο» GPS πάνω στη διαδρομή, με το όριο του δρόμου (30–130 km/h) × 1/2/4.
    LaunchedEffect(app.motonav.nav.Simulator.active) {
        if (!app.motonav.nav.Simulator.active) return@LaunchedEffect
        var current: app.motonav.routing.Route? = null
        var along = 0.0
        var pos: LatLon? = null
        while (app.motonav.nav.Simulator.active) {
            val r = session.route
            if (r == null || r.points.size < 2) { kotlinx.coroutines.delay(1_000); continue }
            if (r !== current) {
                along = pos?.let { app.motonav.routing.OnRoute.project(r, it)?.alongM } ?: 0.0
                current = r
            }
            // Ως 130: στην εθνική να φαίνεται και ο μακρινός ορίζοντας (από 100 km/h).
            val kmh = (r.speedLimitAt(along) ?: 50).coerceIn(30, 130).toDouble()
            along = (along + kmh / 3.6 * app.motonav.nav.Simulator.speedUp).coerceAtMost(r.lengthM)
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
            gps.value = gps.value.copy(enabled = true, location = loc, speedKmh = kmh.toFloat())
            kotlinx.coroutines.delay(1_000)
        }
    }

    val mapView = rememberMapViewWithLifecycle()
    // fps χάρτη: 30 στην οδήγηση, όσο πάει η οθόνη (60/120) σταματημένος, 20 με ζέστη ή χαμηλή μπαταρία.
    val battery = rememberBattery()
    val hot = rememberThermalHot()
    val riding = session.navigating || (gps.value.speedKmh ?: 0f) >= 10f
    val screenHz = remember(view) {
        runCatching { view.display?.supportedModes?.maxOf { it.refreshRate }?.toInt() }.getOrNull()?.coerceIn(30, 144) ?: 60
    }
    // Μετά από «Ξεκίνα», «κέντραρε» ή αλλαγή βορρά: πλήρη Hz για λίγα δευτερόλεπτα, ώσπου να τελειώσει
    // η κίνηση της κάμερας (ζουμ, κλίση, περιστροφή)· μετά πέφτει στα 30 της οδήγησης.
    var fpsBoost by remember { mutableStateOf(false) }
    var fpsBoostKey by remember { mutableStateOf(0) }
    LaunchedEffect(fpsBoostKey) {
        if (fpsBoostKey == 0) return@LaunchedEffect
        fpsBoost = true
        kotlinx.coroutines.delay(4_000)
        fpsBoost = false
    }
    LaunchedEffect(session.navigating) { if (session.navigating) fpsBoostKey++ }
    val mapFps = when {
        // Εξοικονόμηση: λιγότερα καρέ (το βελάκι κινείται λίγο πιο «βηματικά», το κινητό ζεσταίνεται πολύ λιγότερο).
        display.powerSave -> if (hot) 12 else if (riding) 15 else 24
        hot || (battery.percent < 20 && !battery.charging) -> 20
        fpsBoost -> screenHz
        riding -> 30
        else -> screenHz
    }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    // Ονόματα δρόμων κατευθείαν από τα πλακίδια του χάρτη (αμέσως, χωρίς internet): ο δρόμος όπου είσαι
    // και, αν δεν το ξέρουμε ήδη, ο δρόμος όπου θα μπεις στην επόμενη στροφή.
    var streetHere by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(map, session.navigating, display.showStreetName) {
        if (!session.navigating) streetHere = null
        val m = map ?: return@LaunchedEffect
        if (!session.navigating) return@LaunchedEffect
        // Πού βρήκαμε τελευταία φορά όνομα: το κρατάμε ώσπου να βρεθεί άλλο ή να απομακρυνθείς 80 m
        // (στην αρχή της πλοήγησης ο χάρτης φορτώνει ακόμα τα πλακίδια του κοντινού ζουμ).
        var foundAt: LatLon? = null
        // Δεν διαβάζουμε τον χάρτη κάθε δευτερόλεπτο: μόνο αν κινήθηκες ≥ 25 m ή πέρασαν 5″ (λιγότερη δουλειά, λιγότερη μπαταρία).
        var lastAt: LatLon? = null
        var lastT = 0L
        while (true) {
            val loc = gps.value.location
            val r = session.route
            val st = session.state
            val nowT = SystemClock.elapsedRealtime()
            val due = loc != null && (lastAt == null || nowT - lastT >= 5_000 || Geo.distance(lastAt!!, LatLon(loc.latitude, loc.longitude)) >= 25.0)
            if (loc != null && due) {
                lastAt = LatLon(loc.latitude, loc.longitude)
                lastT = nowT
                val en = app.motonav.i18n.Lang.english
                val roads = runCatching { MapStreets.snapshot(m, en) }.getOrDefault(emptyList())
                val here = LatLon(loc.latitude, loc.longitude)
                val heading = if (loc.hasBearing() && (gps.value.speedKmh ?: 0f) > 5f) loc.bearing.toDouble() else null
                val next = st?.next
                val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    val cur = if (display.showStreetName) MapStreets.nearest(roads, here, heading) else null
                    val nextName = if (r != null && next != null && next.street == null && next.turn != app.motonav.routing.Turn.ARRIVE) {
                        val a = r.pointAt(next.atMeters + 30.0)
                        val b = r.pointAt(next.atMeters + 50.0)
                        MapStreets.nearest(roads, a, if (Geo.distance(a, b) > 3.0) Geo.bearing(a, b) else null)
                    } else null
                    cur to nextName
                }
                if (result.first != null) {
                    streetHere = result.first
                    foundAt = here
                } else if (foundAt == null || Geo.distance(foundAt!!, here) > 80.0) {
                    streetHere = null
                }
                if (next != null && next.street == null) result.second?.let { next.street = it }
            }
            kotlinx.coroutines.delay(1_000)
        }
    }
    var style by remember { mutableStateOf<Style?>(null) }
    var centered by remember { mutableStateOf(false) }
    var trackingListenerAdded by remember { mutableStateOf(false) }
    var trackingDismissedAt by remember { mutableStateOf(0L) }
    /** Η κάμερα ακολουθεί το βελάκι (κοιτάει προς τα εκεί που πας): μόνο τότε τεντώνεται το βελάκι για την κλίση. */
    var cameraFollows by remember { mutableStateOf(true) }
    var lastCompassPush by remember { mutableStateOf(0L) }
    // Στυλ χάρτη: ο δικός μας ή MapTiler. Αν ένα δεν φορτώσει (π.χ. χωρίς internet), πάμε στο επόμενο της λίστας.
    val styleUrls = remember(c.map.isDark, display.mapStyle, display.maptilerKey) {
        MapStyles.urls(display.mapStyle, c.map.isDark, display.maptilerKey, if (c.map.isDark) STYLE_DARK else STYLE_LIGHT)
    }
    var styleIdx by remember(styleUrls) { mutableStateOf(0) }
    val styleUrl = styleUrls[styleIdx.coerceIn(0, styleUrls.lastIndex)]
    val ownStyle = styleUrl == STYLE_DARK || styleUrl == STYLE_LIGHT
    DisposableEffect(mapView, styleUrls) {
        val l = MapView.OnDidFailLoadingMapListener { if (styleIdx < styleUrls.lastIndex) styleIdx++ }
        mapView.addOnDidFailLoadingMapListener(l)
        onDispose { mapView.removeOnDidFailLoadingMapListener(l) }
    }

    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val sizes = if (landscape) Landscape else Portrait
    val density = LocalDensity.current.density

    val repo = remember { SettingsRepo(context.applicationContext) }
    val recents by repo.recents.collectAsStateWithLifecycle(initialValue = emptyList())
    val shortcuts by repo.shortcuts.collectAsStateWithLifecycle(initialValue = emptyList())
    val homePlace by repo.home.collectAsStateWithLifecycle(initialValue = null)
    val markerPrefs by repo.marker.collectAsStateWithLifecycle(initialValue = MarkerPrefs())
    val workPlace by repo.work.collectAsStateWithLifecycle(initialValue = null)
    val favorites by repo.favorites.collectAsStateWithLifecycle(initialValue = emptyList())
    val favLists = remember(favorites) { favorites.groupBy { it.listName }.map { (n, ps) -> n to (ps.firstOrNull { it.color != 0 }?.color ?: 0) } }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    val (instruments, resetMax, resetG) = rememberInstruments(gps.value.location, active = foreground || session.navigating || session.recordingFree)

    // ---- Κάμερες
    val cameraStore = remember { CameraStore(context) }
    val cameraClient = remember { CameraClient() }
    val bundledCameras = remember { cameraStore.loadBundled() }
    var cameras by remember { mutableStateOf(cameraStore.merge(cameraStore.loadOsm(), cameraStore.loadMine(), bundledCameras + app.motonav.data.ImportedPois.cameras())) }
    // Κάμερες από εισαγμένα αρχεία (π.χ. 4GPS): μπαίνουν/βγαίνουν μόλις αλλάξουν
    LaunchedEffect(app.motonav.data.ImportedPois.version) {
        cameras = cameraStore.merge(cameraStore.loadOsm(), cameraStore.loadMine(), bundledCameras + app.motonav.data.ImportedPois.cameras())
    }
    var camFetchedAt by remember { mutableStateOf<LatLon?>(null) }
    var camFailAt by remember { mutableStateOf(0L) }
    var cameraAlert by remember { mutableStateOf<Pair<SpeedCamera, Double>?>(null) }
    val announcedCams = remember { mutableSetOf<String>() }
    var cameraMarkedAt by remember { mutableStateOf(0L) }
    var hasMoved by remember { mutableStateOf(false) }
    var cameraTilt by remember { mutableStateOf(0) }
    // 3D ανάγλυφο μόνο όταν ο χάρτης είναι γερμένος (από ψηλά δεν φαίνεται και τρώει άδικα).
    // Με υστέρηση: ανάβει από 15°, σβήνει κάτω από 5°, για να μην αναβοσβήνει.
    var terrainTilted by remember { mutableStateOf(false) }
    LaunchedEffect(cameraTilt) {
        if (cameraTilt >= 15) terrainTilted = true else if (cameraTilt <= 5) terrainTilted = false
    }
    // Με 3D, το πολύ 60 καρέ: σταθερά 60 κυλάνε πιο ομαλά από 120 που πέφτουν, και τρώνε πολύ λιγότερο.
    // 3D αναμμένο τώρα (γερμένος χάρτης, όχι εξοικονόμηση, όχι ζέστη).
    val terrain3dOn = Engine.HAS_3D && display.terrain3d && terrainTilted && !display.powerSave && !hot
    // Σέρνεις τον χάρτη με το δάχτυλο (ως να σταματήσει).
    var mapDragging by remember { mutableStateOf(false) }
    // Γυαλί: χωρίς θόλωμα όσο δουλεύει το 3D έδαφος (τα πάνελ γίνονται σκούρα συμπαγή), για να μην κολλάει.
    LaunchedEffect(terrain3dOn) { app.motonav.ui.theme.Glass.paused = terrain3dOn }
    LaunchedEffect(mapFps, terrain3dOn) { mapView.setMaximumFps(if (terrain3dOn) minOf(mapFps, 60) else mapFps) }
    // Ορατή περιοχή (νότος, δύση, βορράς, ανατολή, ζουμ) μετά από κάθε μετακίνηση, για τα μέρη μηχανόβιων.
    var visibleArea by remember { mutableStateOf<DoubleArray?>(null) }
    val spotCache = remember { app.motonav.spots.SpotCache(java.io.File(context.filesDir, "spots")) }
    var spotsLoading by remember { mutableStateOf(false) }
    // Το μέρος που πάτησες (για να δείξει φωτογραφία στην κάρτα).
    var selectedSpot by remember { mutableStateOf<app.motonav.spots.Spot?>(null) }
    var spots by remember { mutableStateOf<List<app.motonav.spots.Spot>>(emptyList()) }
    var weatherOpen by remember { mutableStateOf(false) }
    // Παρέα: ποιον πάτησες στον χάρτη, και αν ηχογραφείς τώρα.
    var selectedFriend by remember { mutableStateOf<String?>(null) }
    // Σημείο του χάρτη που πάτησες (καφέ, φαρμακείο, βενζινάδικο…): κάρτα από κάτω.
    var tappedPoi by remember { mutableStateOf<TappedPoi?>(null) }
    // «Αρχή νέας διαδρομής» από την κάρτα: ξεκινάει μόνη της μόλις βγει η διαδρομή.
    var autoStart by remember { mutableStateOf(false) }
    // Αναζήτηση κατηγορίας: ανοιχτή λίστα (ο χάρτης κρατάει περισσότερο χώρο κάτω) ή μόνο το βελάκι.
    var catListOpen by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    // Ύψος της κάρτας προορισμού στην όρθια προβολή, για να χωράει η διαδρομή στον χάρτη που μένει ελεύθερος.
    var bottomPanelPx by remember { mutableStateOf(0) }
    var shownLoc by remember { mutableStateOf<Location?>(null) }
    val puckFilter = remember { PuckFilter() }
    var wasSnapped by remember { mutableStateOf(false) }
    val snapInfo = remember { SnapInfo() }
    var lastMovingBearing by remember { mutableStateOf<Float?>(null) }
    // Δική σου κάμερα που πάτησες: περιμένει επιβεβαίωση για σβήσιμο.
    var cameraToDelete by remember { mutableStateOf<String?>(null) }
    // Κλίση δρόμου: στην πλοήγηση από το προφίλ της διαδρομής (χωρίς θόρυβο), αλλιώς από τους αισθητήρες.
    val speedLimitNow = session.state?.let { st -> session.route?.speedLimitAt(st.progressM) }?.takeIf { session.navigating }
    val gradeNow = session.state?.let { st -> session.route?.gradeAt(st.progressM) }
        ?.takeIf { session.navigating } ?: instruments.gradePct

    // ---- Βενζίνη στη διαδρομή (OpenStreetMap)
    var fuelRaw by remember { mutableStateOf<List<FuelStation>>(emptyList()) }
    var fuelOnRoute by remember { mutableStateOf<List<FuelOnRouteStop>>(emptyList()) }
    var fuelShown by remember { mutableStateOf(false) }
    var fuelPlanStops by remember { mutableStateOf<List<app.motonav.fuel.FuelOnRouteStop>>(emptyList()) }
    var stopsOpen by remember { mutableStateOf(false) }
    var fuelLoading by remember { mutableStateOf(false) }
    var tollSummary by remember { mutableStateOf<app.motonav.tolls.Tolls.Summary?>(null) }
    // Το Overpass δεν απάντησε (μετά από 3 προσπάθειες). Πάτημα στο ⛽ = ξανά.
    var fuelFailed by remember { mutableStateOf(false) }
    var fuelRetry by remember { mutableStateOf(0) }
    var fuelOpen by remember { mutableStateOf(false) }
    val progressNow = if (session.navigating) session.state?.progressM ?: 0.0 else 0.0
    val fuelAhead = FuelOnRoute.ahead(fuelOnRoute, progressNow)
    val elevation = remember(session.route) { session.route?.let { ElevationProfile.of(it) } }

    // ---- Αναφορές κινδύνου (μόνο στο κινητό σου)
    val hazardStore = remember { HazardStore(context.filesDir) }
    var hazards by remember { mutableStateOf(hazardStore.load()) }
    var reportOpen by remember { mutableStateOf(false) }
    // Γρήγορες ενέργειες (μετρητής ταξιδιού, πλακίδια, διακόπτες) και αναφορά χάρτη στο OSM
    var quickOpen by remember { mutableStateOf(false) }
    var appsOpen by remember { mutableStateOf(false) }
    // Ύψη πάνω/κάτω στη δεξιά πλευρά: ανάμεσά τους μπαίνει η λωρίδα επιτάχυνσης.
    var rightTopPx by remember { mutableStateOf(0) }
    var rightBottomPx by remember { mutableStateOf(0) }
    /** Ύψος της πυξίδας/ταχύτητας κάτω δεξιά στο όρθιο (το g μπαίνει ακριβώς από πάνω της, δίπλα στα κουμπιά). */
    var gaugesPx by remember { mutableStateOf(0) }
    // Αποτελέσματα κατηγορίας της αναζήτησης (π.χ. Καφές): αριθμημένοι κύκλοι στον χάρτη
    var categoryPins by remember { mutableStateOf<List<app.motonav.search.Place>>(emptyList()) }
    // Μετά από πάτημα στον χάρτη: η κατηγορία μένει στον χάρτη χωρίς το φύλλο (πάτημα σε σημείο = προορισμός)
    var browse by remember { mutableStateOf<Pair<String, List<app.motonav.search.Place>>?>(null) }
    val shownPins = if (categoryPins.isNotEmpty()) categoryPins else browse?.second.orEmpty()
    // Κύκλος ακτίνας: όσο ψάχνεις κατηγορία (στο φύλλο ή στον χάρτη).
    val radiusOn = SearchRadius.category != null && SearchRadius.center != null && (showSearch || browse != null) && !session.navigating
    LaunchedEffect(browse == null, showSearch) { if (browse == null && !showSearch) SearchRadius.category = null }
    // Στον χάρτη (μετά το φύλλο): αλλάζεις την ακτίνα → ξαναψάχνει γύρω από το ίδιο κέντρο.
    LaunchedEffect(SearchRadius.meters) {
        val cat = SearchRadius.category ?: return@LaunchedEffect
        val center = SearchRadius.center ?: return@LaunchedEffect
        if (browse == null || showSearch) return@LaunchedEffect
        val r = SearchRadius.meters
        val found = runCatching { app.motonav.search.PlaceSearch(display.tomtomKey).category(cat, center, radiusM = r) }.getOrNull() ?: return@LaunchedEffect
        if (browse != null) browse = cat.label to found.filter { app.motonav.geo.Geo.distance(center, it.latLon) <= r }
    }
    LaunchedEffect(session.navigating) { if (session.navigating) browse = null }
    var mapReportOpen by remember { mutableStateOf(false) }
    // Μετρητής ταξιδιού A/B: κάθε στίγμα (με ή χωρίς πλοήγηση)
    LaunchedEffect(gps.value.location) { gps.value.location?.let { if (!app.motonav.nav.Simulator.active) app.motonav.trips.TripMeter.add(it) } }
    // Επόμενα σημεία στη διαδρομή (offline): υπολογίζονται μία φορά ανά διαδρομή
    val routePoiKinds = remember(display.nextPois) { app.motonav.routing.RoutePoiKind.entries.filter { it.name in display.nextPois } }
    val routePois by androidx.compose.runtime.produceState(emptyList<app.motonav.routing.RoutePoi>(), session.route, routePoiKinds) {
        val r = session.route
        value = if (r == null || routePoiKinds.isEmpty()) emptyList()
        else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { runCatching { app.motonav.routing.RoutePois.along(r, routePoiKinds) }.getOrDefault(emptyList()) }
    }
    val nextPois = if (session.navigating) app.motonav.routing.RoutePois.next(routePois, progressNow) else emptyList()
    var reportedAt by remember { mutableStateOf(0L) }
    var hazardAlert by remember { mutableStateOf<Pair<Hazard, Double>?>(null) }
    val announcedHazards = remember { mutableSetOf<String>() }
    var hazardToDelete by remember { mutableStateOf<String?>(null) }
    var noGoToDelete by remember { mutableStateOf<app.motonav.routing.NoGo?>(null) }
    val recenterRef = remember { mutableStateOf<(() -> Unit)?>(null) }

    // Το μικρόφωνο της παρέας μόνο όταν είσαι σε παρέα με κάποιον ακόμα (ή αν είναι ήδη ανοιχτό, για να το κλείσεις).
    val groupActive = GroupLink.code != null && (GroupLink.micOn || GroupLink.members.any { it.uid != GroupLink.myUid })

    // ---- Όριο ταχύτητας: άκρες οθόνης και φωνή
    val speedNow = gps.value.speedKmh ?: 0f
    val overspeed = speedLimitNow != null && speedNow > speedLimitNow + 3

    Box(Modifier.fillMaxSize().then(with(app.motonav.ui.theme.Glass) { Modifier.glassHost(drawMap = true) })) {
        AndroidView(
            factory = {
                mapView.also { mv ->
                    mv.getMapAsync { m ->
                        // Ξεκινάμε από την Ελλάδα, όχι από τον ωκεανό στο 0,0.
                        m.cameraPosition = CameraPosition.Builder()
                            .target(LatLng(38.6, 23.5))
                            .zoom(6.0)
                            .build()
                        // Χωρίς το λογότυπο MapLibre. Το μικρό (i) μένει: είναι η αναφορά στο OpenStreetMap.
                        m.uiSettings.isLogoEnabled = false
                        // Η αναφορά στο OpenStreetMap είναι στις Ρυθμίσεις → Πηγές και άδειες.
                        m.uiSettings.isAttributionEnabled = false
                        // Έχουμε δική μας πυξίδα κάτω.
                        m.uiSettings.isCompassEnabled = false
                        m.addOnMapClickListener { p ->
                            // Πάτημα στον χάρτη: το pill μουσικής ανεβαίνει και μένει το κουμπάκι.
                            MediaPillState.onMapTap()
                            val pt = m.projection.toScreenLocation(p)
                            val r = 28f * density
                            // Πάτημα σε μέλος της παρέας: πληροφορίες και «πήγαινε εκεί».
                            val friend = m.queryRenderedFeatures(
                                android.graphics.RectF(pt.x - r, pt.y - r, pt.x + r, pt.y + r),
                                FriendsLayer.L_FRIENDS,
                            ).firstOrNull()?.getStringProperty("uid")
                            if (friend != null) {
                                selectedFriend = friend
                                return@addOnMapClickListener true
                            }
                            // Πάτημα σε εναλλακτική (γραμμή ή συννεφάκι): γίνεται η κύρια.
                            if (!session.navigating && session.alternatives.isNotEmpty()) {
                                val alt = m.queryRenderedFeatures(
                                    android.graphics.RectF(pt.x - r, pt.y - r, pt.x + r, pt.y + r),
                                    RouteLayers.L_ALT_LABEL, RouteLayers.L_ALT,
                                ).firstOrNull()?.getNumberProperty("idx")?.toInt()
                                if (alt != null) {
                                    session.selectAlternative(alt)
                                    return@addOnMapClickListener true
                                }
                            }
                            // Πάτημα σε σημείο της κατηγορίας (π.χ. καφέ): γίνεται προορισμός, με κάρτα και «Ξεκίνα».
                            if (!session.navigating && browse != null) {
                                val i = m.queryRenderedFeatures(
                                    android.graphics.RectF(pt.x - r, pt.y - r, pt.x + r, pt.y + r),
                                    CategoryPins.LAYER,
                                ).firstOrNull()?.getNumberProperty("i")?.toInt()
                                val p = i?.let { browse?.second?.getOrNull(it) }
                                if (p != null) {
                                    browse = null
                                    session.pick(p.latLon, p.name)
                                    return@addOnMapClickListener true
                                }
                            }
                            // Πάτημα σε εικονίδιο του χάρτη (καφέ, φαρμακείο, βενζινάδικο…): κάρτα με τι είναι και «Λήψη οδηγιών».
                            val poi = PoiTap.hit(m, android.graphics.RectF(pt.x - r, pt.y - r, pt.x + r, pt.y + r))
                            if (poi != null) {
                                tappedPoi = poi
                                return@addOnMapClickListener true
                            }
                            if (tappedPoi != null) {
                                tappedPoi = null
                                return@addOnMapClickListener true
                            }
                            // Πάτημα σε δικό σου σημείο (εισαγμένο αρχείο): γίνεται προορισμός.
                            if (!session.navigating) {
                                val f = m.queryRenderedFeatures(
                                    android.graphics.RectF(pt.x - r, pt.y - r, pt.x + r, pt.y + r),
                                    PoiLayer.LAYER,
                                ).firstOrNull()
                                val p = f?.let { app.motonav.data.ImportedPois.point(it.getStringProperty("c") ?: "", it.getNumberProperty("i")?.toInt() ?: -1) }
                                if (p != null) {
                                    session.pick(LatLon(p.lat, p.lon), p.name)
                                    return@addOnMapClickListener true
                                }
                            }
                            // Πάτημα σε μέρος μηχανόβιων: γίνεται προορισμός (κάρτα με όνομα, διαδρομή, ★).
                            if (!session.navigating) {
                                val spotId = m.queryRenderedFeatures(
                                    android.graphics.RectF(pt.x - r, pt.y - r, pt.x + r, pt.y + r),
                                    SpotLayer.LAYER,
                                ).firstOrNull()?.getStringProperty("id")
                                val spot = spots.firstOrNull { it.id == spotId }
                                if (spot != null) {
                                    selectedSpot = spot
                                    session.pick(spot.latLon, spot.name)
                                    return@addOnMapClickListener true
                                }
                            }
                            // Πάτημα σε περιοχή αποφυγής: ρωτάει αν να σβηστεί.
                            val ng = m.queryRenderedFeatures(pt, NoGoLayer.LAYER).firstOrNull()
                            if (ng != null && !session.navigating) {
                                val idx = ng.getNumberProperty("i")?.toInt()
                                noGoToDelete = idx?.let { app.motonav.routing.NoGoAreas.list.getOrNull(it) }
                                if (noGoToDelete != null) return@addOnMapClickListener true
                            }
                            // Πάτημα σε σελιδοδείκτη: διαδρομή εκεί.
                            val bm = m.queryRenderedFeatures(
                                android.graphics.RectF(pt.x - r, pt.y - r, pt.x + r, pt.y + r),
                                BookmarkLayer.LAYER,
                            ).firstOrNull()
                            if (bm != null && !session.navigating) {
                                val g = bm.geometry() as? org.maplibre.geojson.Point
                                if (g != null) {
                                    session.pick(LatLon(g.latitude(), g.longitude()), bm.getStringProperty("name"))
                                    return@addOnMapClickListener true
                                }
                            }
                            // Πάτημα σε αναφορά κινδύνου: ρωτάει αν να σβηστεί.
                            val hz = m.queryRenderedFeatures(
                                android.graphics.RectF(pt.x - r, pt.y - r, pt.x + r, pt.y + r),
                                HazardLayer.LAYER,
                            ).firstOrNull()?.getStringProperty("id")
                            if (hz != null) {
                                hazardToDelete = hz
                                return@addOnMapClickListener true
                            }
                            val hit = m.queryRenderedFeatures(
                                android.graphics.RectF(pt.x - r, pt.y - r, pt.x + r, pt.y + r),
                                CameraLayer.LAYER,
                            ).firstOrNull { f -> f.getStringProperty("src") == "mine" }
                            cameraToDelete = hit?.getStringProperty("id")
                            hit != null
                        }
                        m.addOnCameraMoveStartedListener { reason ->
                            if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) mapDragging = true
                        }
                        m.addOnCameraIdleListener {
                            mapDragging = false
                            // κλίση κάμερας ανά 5°, για το τέντωμα του βελακιού
                            cameraTilt = (Math.round(m.cameraPosition.tilt / 5.0) * 5).toInt()
                            val b = m.projection.visibleRegion.latLngBounds
                            app.motonav.map.MapBus.visible = doubleArrayOf(b.latitudeSouth, b.longitudeWest, b.latitudeNorth, b.longitudeEast)
                            visibleArea = doubleArrayOf(b.latitudeSouth, b.longitudeWest, b.latitudeNorth, b.longitudeEast, m.cameraPosition.zoom)
                        }
                        m.addOnMapLongClickListener { p ->
                            session.pick(LatLon(p.latitude, p.longitude))
                            true
                        }
                        map = m
                    }
                }
            },
            modifier = Modifier.fillMaxSize().then(with(app.motonav.ui.theme.Glass) { Modifier.glassSource() }),
        )

        LaunchedEffect(map, styleUrl) {
            val m = map ?: return@LaunchedEffect
            style = null
            // 3D: «Balanced» = ίδια ευκρίνεια κοντά σου με το «Quality» (1024 px), αλλά χωρίς απότομες
            // κορυφώσεις φόρτου ανά καρέ και με λίγο λιγότερη απόσταση στον ορίζοντα: λιγότερη μπαταρία.
            Engine.setLoadMode(m)
            m.setStyle(Style.Builder().fromUri(styleUrl)) { loaded ->
                if (c.map.isDark && ownStyle) {
                    MapContrast.apply(loaded)
                    // 3D κτίρια και στον σκούρο, όπως στο φωτεινό.
                    runCatching { MapStyles.addDarkBuildings3d(loaded) }
                }
                Terrain.apply(loaded, c.map.isDark, display.showRelief && !display.powerSave && !terrain3dOn, display.maptilerKey, display.showContours && !display.powerSave, display.showDirt)
                style = loaded
            }
        }
        // Με αναμμένο 3D, χωρίς σκίαση βουνών: το ανάγλυφο φαίνεται ήδη, και έτσι δεν διαβάζονται δύο φορές τα υψόμετρα.
        LaunchedEffect(style, display.showRelief, display.maptilerKey, display.showContours, display.showDirt, display.powerSave, display.navTilt, display.mapBuildings, terrain3dOn) {
            CameraPrefs.powerSave = display.powerSave
            CameraPrefs.navTilt = display.navTilt.toDouble()
            val s = style ?: return@LaunchedEffect
            // Κτίρια: κρυφά / επίπεδα / 3D. Στην εξοικονόμηση χωρίς 3D (βαρύ σχέδιο στην κάρτα γραφικών).
            runCatching { MapStyles.applyBuildings(s, display.mapBuildings, display.powerSave) }
            runCatching { MapStyles.hideSeaBorders(s) }
            Terrain.apply(s, c.map.isDark, display.showRelief && !display.powerSave && !terrain3dOn, display.maptilerKey, display.showContours && !display.powerSave, display.showDirt)
        }
        // Σημεία ενδιαφέροντος του χάρτη (φαγητό, καφέ, μαγαζιά…), ανά κατηγορία· κρυμμένα στην πλοήγηση.
        LaunchedEffect(style, display.mapPoiCats, session.navigating, c.map.isDark) {
            val s = style ?: return@LaunchedEffect
            runCatching { MapPois.apply(s, display.mapPoiCats, density, c.map.textMuted.toArgb(), c.map.bg.toArgb(), session.navigating) }
        }
        // Στην πλοήγηση: τα ονόματα των χωριών/πόλεων μεγάλα και έντονα πάνω στην περιοχή που περνάς.
        LaunchedEffect(style, session.navigating, c.map.isDark, app.motonav.i18n.Lang.english) {
            val s = style ?: return@LaunchedEffect
            runCatching { NavPlaces.apply(s, session.navigating, c.map.isDark, app.motonav.i18n.Lang.english) }
        }
        LaunchedEffect(style, display.mapLatinNames, app.motonav.i18n.Lang.english) {
            style?.let { MapLabels.apply(it, display.mapLatinNames, app.motonav.i18n.Lang.english) }
        }
        // 3D ανάγλυφο: γερμένος χάρτης, όχι εξοικονόμηση, όχι όταν ζεσταίνεται το κινητό.
        LaunchedEffect(style, terrain3dOn, display.terrainHeight) {
            val s = style ?: return@LaunchedEffect
            Terrain.exaggeration = display.terrainHeight
            runCatching { Terrain.set3d(s, terrain3dOn) }
        }
        LaunchedEffect(style, hasLocation, c, markerPrefs) {
            val m = map ?: return@LaunchedEffect
            val s = style ?: return@LaunchedEffect
            if (hasLocation) showMyLocation(context, m, s, c, markerPrefs, cameraTilt.toDouble())
            RouteLayers.marker = markerPrefs
            RouteLayers.install(s, c)
            // Αν η θέση ήρθε πριν φορτώσει ο χάρτης, τη δίνουμε τώρα.
            val loc = gps.value.location ?: gps.value.lastKnown
            if (loc != null && m.locationComponent.isLocationComponentActivated) {
                m.locationComponent.forceLocationUpdate(loc)
            }
        }
        // Πυξίδα μόνο πριν ξεκινήσεις (άνοιγμα εφαρμογής ή «Ξεκίνα»). Μόλις κινηθείς, σε στάση
        // (φανάρι) το βελάκι μένει στην τελευταία κατεύθυνση κίνησης και ο χάρτης δεν γυρίζει.
        LaunchedEffect(session.navigating) {
            if (session.navigating) hasMoved = false
        }
        // Η θέση πηγαίνει κατευθείαν στο βελάκι (δεν περιμένουμε δεύτερο GPS του χάρτη).
        LaunchedEffect(style, gps.value.location, gps.value.lastKnown) {
            val loc0 = gps.value.location
            if (loc0 != null && loc0.hasSpeed() && loc0.speed * 3.6f >= 10f && loc0.hasBearing() && (!loc0.hasAccuracy() || loc0.accuracy <= 20f)) {
                hasMoved = true
                lastMovingBearing = loc0.bearing
            }
            val m = map ?: return@LaunchedEffect
            if (style == null || !m.locationComponent.isLocationComponentActivated) return@LaunchedEffect
            // Το lastKnown (μπορεί να είναι από δίκτυο, «στον δρόμο») μόνο πριν το πρώτο στίγμα GPS.
            val raw = gps.value.location ?: gps.value.lastKnown?.takeIf { shownLoc == null } ?: return@LaunchedEffect
            // Στην πλοήγηση το βελάκι κάθεται πάνω στη μωβ γραμμή (όχι δίπλα της, στις γραμμές κίνησης).
            val snapped = snapToRoute(raw, session.state?.takeIf { session.navigating }, session.route, wasSnapped, snapInfo)
            wasSnapped = snapped !== raw
            // Μέσα στο σπίτι το GPS «χορεύει» 10–60 m και δίνει και ψεύτικη ταχύτητα. Το PuckFilter κρατάει
            // το βελάκι ακίνητο ώσπου να δει πραγματική κίνηση (καλή ακρίβεια + ταχύτητα σε 2 συνεχόμενα στίγματα).
            val held = shownLoc
            val keep = puckFilter.hold(
                held?.let { it.distanceTo(snapped) },
                if (raw.hasSpeed()) raw.speed * 3.6f else null,
                if (raw.hasAccuracy()) raw.accuracy else null,
            )
            val loc = if (keep && held != null) {
                Location(snapped).apply {
                    latitude = held.latitude
                    longitude = held.longitude
                    bearing = held.bearing
                }
            } else {
                snapped
            }
            shownLoc = loc
            // Στην πλοήγηση με ταχύτητα: όχι εκεί που ήσουν όταν μετρήθηκε το στίγμα, αλλά εκεί που είσαι τώρα πάνω στη γραμμή.
            val now = session.route?.takeIf { session.navigating && wasSnapped }
                ?.let { extrapolateOnRoute(it, snapInfo, SystemClock.elapsedRealtimeNanos(), loc) }
            m.locationComponent.forceLocationUpdate(now ?: withCompassWhenStopped(loc, if (hasMoved) lastMovingBearing else instruments.headingDeg))
            // Η γραμμή ξεκινάει από το ίδιο σημείο με το βελάκι (όχι από το στίγμα): δεν ξεκολλάνε.
            if (session.navigating && wasSnapped && !keep) {
                val r = session.route
                val along = extrapolatedAlong(snapInfo, SystemClock.elapsedRealtimeNanos()) ?: snapInfo.alongM
                if (r != null && along != null) RouteLayers.setRemainingAlong(style!!, r, along)
            }
            if (!centered) {
                centered = true
                m.locationComponent.cameraMode = CameraMode.TRACKING_GPS
                m.animateCamera(
                    CameraUpdateFactory.newCameraPosition(
                        CameraPosition.Builder().target(LatLng(loc.latitude, loc.longitude)).zoom(15.0).build()
                    )
                )
            }
        }
        // Ανάμεσα στα στίγματα (κάθε 150 ms) το βελάκι προχωράει πάνω στη γραμμή με την ταχύτητά σου.
        LaunchedEffect(session.navigating, style) {
            while (session.navigating) {
                kotlinx.coroutines.delay(150)
                val m = map ?: continue
                if (style == null || !m.locationComponent.isLocationComponentActivated || !wasSnapped) continue
                val r = session.route ?: continue
                val base = shownLoc ?: continue
                val t = SystemClock.elapsedRealtimeNanos()
                val p = extrapolateOnRoute(r, snapInfo, t, base) ?: continue
                m.locationComponent.forceLocationUpdate(p)
                extrapolatedAlong(snapInfo, t)?.let { a -> style?.let { RouteLayers.setRemainingAlong(it, r, a) } }
            }
        }
        LaunchedEffect(display.showAlternatives) { session.showAlternatives = display.showAlternatives }
        LaunchedEffect(display.moreCurves) { session.router.moreCurves = display.moreCurves }
        LaunchedEffect(display.car) {
            app.motonav.routing.Vehicle.car = display.car
            if (display.car && session.routeType == RouteType.DIRT) session.chooseRouteType(RouteType.FASTEST)
        }
        LaunchedEffect(display.avoidFerries, display.avoidMain, display.avoidNarrow, display.avoidUnpaved) {
            val A = app.motonav.routing.Avoid
            val changed = A.ferries != display.avoidFerries || A.mainRoads != display.avoidMain || A.narrow != display.avoidNarrow || A.unpaved != display.avoidUnpaved
            A.ferries = display.avoidFerries
            A.mainRoads = display.avoidMain
            A.narrow = display.avoidNarrow
            A.unpaved = display.avoidUnpaved
            if (changed && !session.navigating && session.destination != null) session.plan()
        }
        LaunchedEffect(style, session.alternatives, session.route, session.navigating) {
            val s = style ?: return@LaunchedEffect
            val alts = if (session.navigating) emptyList() else session.alternatives
            RouteLayers.setAlternatives(s, alts, session.route?.durationS)
            // Χωράμε στην οθόνη και τις εναλλακτικές.
            val m = map
            val r = session.route
            if (alts.isNotEmpty() && m != null && r != null) fitRoute(m, r, landscape, density, bottomPanelPx, alts.map { it.route })
        }
        LaunchedEffect(display.tomtomKey) {
            session.trafficKey = display.tomtomKey
            session.refreshTraffic(force = true)
        }
        // Μέρη μηχανόβιων: κατεβαίνουν ανά κελί ~11 km όταν ο χάρτης σταθεί σε ζουμ 11+.
        LaunchedEffect(visibleArea, display.showSpots) {
            val a = visibleArea ?: return@LaunchedEffect
            if (!display.showSpots || a[4] < 11.0) return@LaunchedEffect
            kotlinx.coroutines.delay(700) // περιμένουμε να σταματήσει το σύρσιμο
            val cells = app.motonav.spots.Spots.cells(a[0], a[1], a[2], a[3])
            if (cells.size > 40) return@LaunchedEffect
            val now = System.currentTimeMillis()
            val missing = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { spotCache.missing(cells, now) }
            if (spotCache.all.size != spots.size) spots = spotCache.all
            if (missing.isEmpty()) return@LaunchedEffect
            val d = app.motonav.spots.Spots.CELL
            val s0 = missing.minOf { it.first } * d
            val w0 = missing.minOf { it.second } * d
            val n0 = (missing.maxOf { it.first } + 1) * d
            val e0 = (missing.maxOf { it.second } + 1) * d
            spotsLoading = true
            val found = try {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    // Το Overpass θέλει 30–50″ για μια πόλη· αφήνουμε έως 90″.
                    app.motonav.spots.Spots.parse(app.motonav.net.Overpass.query(app.motonav.spots.Spots.query(s0, w0, n0, e0), 90_000))
                        .also { spotCache.add(missing, it) }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                spotsLoading = false
                throw e
            } catch (e: Exception) {
                null
            }
            spotsLoading = false
            if (found == null) spotCache.failed(missing, now) else spots = spotCache.all
        }
        LaunchedEffect(style, shownPins, c, radiusOn, SearchRadius.meters, SearchRadius.center, catListOpen) {
            val s = style ?: return@LaunchedEffect
            val m = map ?: return@LaunchedEffect
            runCatching { CategoryPins.set(s, shownPins, c.accent.toArgb(), c.onAccent.toArgb(), c.map.bg.toArgb(), c.map.text.toArgb()) }
            runCatching { RadiusCircle.set(s, if (radiusOn) SearchRadius.center else null, SearchRadius.meters, c.accent.toArgb()) }
            // Με κύκλο: ο χάρτης χωράει όλο τον κύκλο (απομακρύνεται ή πλησιάζει μαζί με το slider).
            if (radiusOn) {
                val center = SearchRadius.center!!
                if (m.locationComponent.isLocationComponentActivated) m.locationComponent.cameraMode = CameraMode.NONE
                val b = LatLngBounds.Builder().apply { SearchRadius.ring(center, SearchRadius.meters, 16).forEach { include(LatLng(it.latitude(), it.longitude())) } }
                runCatching {
                    val pads = if (landscape) {
                        intArrayOf((60 * density).toInt(), (70 * density).toInt(), (60 * density).toInt(), (40 * density).toInt())
                    } else {
                        val bottom = if (showSearch && catListOpen) (m.height * 0.58f).toInt() else if (showSearch) (360 * density).toInt() else (150 * density).toInt()
                        intArrayOf((40 * density).toInt(), (110 * density).toInt(), (40 * density).toInt(), bottom)
                    }
                    smoothFit(m, b.build(), pads, 900)
                }
                return@LaunchedEffect
            }
            if (shownPins.isEmpty()) return@LaunchedEffect
            // Όλα τα σημεία (και εσύ) στο πάνω μέρος της οθόνης, πάνω από το φύλλο της αναζήτησης.
            if (m.locationComponent.isLocationComponentActivated) m.locationComponent.cameraMode = CameraMode.NONE
            // Ένα σημείο (διάλεξες αποτέλεσμα): ο χάρτης πάει πάνω του, κοντά, για να δεις ότι είναι αυτό που ψάχνεις.
            if (shownPins.size == 1) {
                val p = shownPins[0]
                val bottomPad = if (landscape) 40.0 * density else m.height * 0.45
                runCatching {
                    smoothTo(m,
                        org.maplibre.android.camera.CameraPosition.Builder()
                            .target(LatLng(p.lat, p.lon)).zoom(16.0).tilt(0.0).bearing(0.0)
                            .padding(0.0, 100.0 * density, 0.0, bottomPad)
                            .build(),
                    )
                }
                return@LaunchedEffect
            }
            val me = gps.value.location ?: gps.value.lastKnown
            val b = LatLngBounds.Builder().apply {
                shownPins.forEach { include(LatLng(it.lat, it.lon)) }
                me?.let { include(LatLng(it.latitude, it.longitude)) }
            }
            runCatching {
                val pads = if (landscape) {
                    intArrayOf((60 * density).toInt(), (70 * density).toInt(), (60 * density).toInt(), (40 * density).toInt())
                } else {
                    val bottom = when {
                        categoryPins.isNotEmpty() && catListOpen -> (m.height * 0.58f).toInt()
                        categoryPins.isNotEmpty() -> (360 * density).toInt()
                        else -> (140 * density).toInt()
                    }
                    intArrayOf((50 * density).toInt(), (120 * density).toInt(), (50 * density).toInt(), bottom)
                }
                smoothFit(m, b.build(), pads, 1000)
            }
        }
        // Χρώμα κλίσης πάνω στη γραμμή της διαδρομής
        LaunchedEffect(style, session.route, display.slopeColors) {
            val s = style ?: return@LaunchedEffect
            runCatching { SlopeLayer.set(s, session.route, display.slopeColors) }
        }
        // Δικά σου σημεία (εισαγμένα αρχεία POI)
        LaunchedEffect(style, app.motonav.data.ImportedPois.version, c.map.isDark, session.navigating) {
            val s = style ?: return@LaunchedEffect
            runCatching { PoiLayer.set(s, density, c.map.text.toArgb(), c.map.bg.toArgb(), session.navigating) }
        }
        LaunchedEffect(style, spots, display.showSpots, display.hiddenSpots, c.map.isDark) {
            val s = style ?: return@LaunchedEffect
            if (display.showSpots) SpotLayer.set(s, spots.filter { it.kind.name !in display.hiddenSpots }, density, c.map.text.toArgb(), c.map.bg.toArgb())
            else SpotLayer.clear(s)
        }
        // Κίνηση πάνω στη διαδρομή πάντα· σε όλους τους δρόμους μόνο αν το ανοίξεις (Ρυθμίσεις / Γρήγορες ενέργειες).
        LaunchedEffect(style, display.trafficAllRoads, display.tomtomKey) {
            val s = style ?: return@LaunchedEffect
            TrafficLayer.set(s, display.tomtomKey.takeIf { display.trafficAllRoads }, c.map.isDark)
        }
        LaunchedEffect(style, session.route, session.routeTraffic, display.showTraffic, session.state?.segIndex, session.navigating) {
            val s = style ?: return@LaunchedEffect
            val r = session.route
            val t = session.routeTraffic
            val from = if (session.navigating) session.state?.progressM ?: 0.0 else 0.0
            if (r != null && t.route === r && display.showTraffic) RouteLayers.setTraffic(s, r, t.jams, from)
            else RouteLayers.setTraffic(s, null, emptyList(), 0.0)
        }
        // Σταματημένος: ο χάρτης και το βελάκι γυρίζουν με την πυξίδα (έως 4 φορές το δευτερόλεπτο).
        LaunchedEffect(instruments.headingDeg) {
            val m = map ?: return@LaunchedEffect
            if (style == null || !m.locationComponent.isLocationComponentActivated) return@LaunchedEffect
            // Μόνο περιστροφή: η θέση είναι αυτή που δείχνει ήδη το βελάκι (φιλτραρισμένη), όχι το ωμό GPS,
            // αλλιώς το βελάκι πηγαινοέρχεται ανάμεσα στις δύο 4 φορές το δευτερόλεπτο.
            val loc = shownLoc ?: return@LaunchedEffect
            val now = SystemClock.elapsedRealtime()
            if (now - lastCompassPush < 250) return@LaunchedEffect
            if (hasMoved || (gps.value.speedKmh ?: 0f) >= STOPPED_KMH || instruments.headingDeg == null) return@LaunchedEffect
            lastCompassPush = now
            m.locationComponent.forceLocationUpdate(withCompassWhenStopped(loc, instruments.headingDeg))
        }
        // Και όταν ξεκινάει/σταματάει η πλοήγηση: η γραμμή ξαναζωγραφίζεται ολόκληρη (δεν μένει κομμένη
        // εκεί που σταμάτησε η προσομοίωση).
        LaunchedEffect(style, session.route, session.navigating) {
            val s = style ?: return@LaunchedEffect
            RouteLayers.setRoute(s, session.route)
            val r = session.route
            val m = map
            if (r != null && m != null && !session.navigating) fitRoute(m, r, landscape, density, bottomPanelPx)
        }
        // Η κάρτα άλλαξε ύψος (π.χ. μπήκε στάση): ξαναχωράμε τη διαδρομή πάνω από αυτήν.
        LaunchedEffect(bottomPanelPx / 40) {
            val r = session.route
            val m = map
            if (style != null && r != null && m != null && !session.navigating) fitRoute(m, r, landscape, density, bottomPanelPx)
        }
        // Παλιά διαδρομή από το ημερολόγιο.
        LaunchedEffect(style, shownTrack) {
            val s = style ?: return@LaunchedEffect
            TrackLayer.set(s, shownTrack)
            val m = map ?: return@LaunchedEffect
            val t = shownTrack
            if (t != null && t.size >= 2) {
                if (m.locationComponent.isLocationComponentActivated) m.locationComponent.cameraMode = CameraMode.NONE
                val b = LatLngBounds.Builder().apply { t.forEach { include(LatLng(it.lat, it.lon)) } }.build()
                val pad = (40 * density).toInt()
                smoothFit(m, b, intArrayOf(pad, pad, pad, pad))
            }
        }
        LaunchedEffect(session.arrived) {
            if (session.arrived) {
                kotlinx.coroutines.delay(10_000)
                session.clearArrived()
            }
        }
        // Μόλις φτάσεις: η διεύθυνση του προορισμού κάτω από την κουκκίδα (π.χ. «Συγγρού 256»), για να ξέρεις ποιο νούμερο είναι.
        // Μένει ώσπου να απομακρυνθείς ~80 m ή να ξεκινήσεις νέα πλοήγηση.
        var arrivalText by remember { mutableStateOf<String?>(null) }
        var arrivalPos by remember { mutableStateOf<Location?>(null) }
        LaunchedEffect(session.arrivedAt) {
            val dest = session.arrivedAt
            if (dest == null) { arrivalText = null; arrivalPos = null; return@LaunchedEffect }
            arrivalPos = shownLoc?.let { Location(it) }
            val name = session.arrivedName?.trim()?.takeIf { it.isNotBlank() }
            arrivalText = name
            val addr = runCatching { app.motonav.search.PlaceSearch().reverse(dest) }.getOrNull()?.trim()
            arrivalText = listOfNotNull(name, addr?.takeIf { it.isNotBlank() && (name == null || !name.contains(it.substringBefore(","))) })
                .joinToString("\n").ifBlank { null }
        }
        LaunchedEffect(shownLoc) {
            val at = arrivalPos ?: return@LaunchedEffect
            val now = shownLoc ?: return@LaunchedEffect
            if (at.distanceTo(now) > 80f) session.arrivedAt = null
        }
        LaunchedEffect(style, arrivalText, arrivalPos, c) {
            val s = style ?: return@LaunchedEffect
            val pos = arrivalPos
            runCatching { ArrivalLabel.set(s, pos?.latitude, pos?.longitude, arrivalText, c.map.text.toArgb(), c.map.bg.toArgb()) }
        }
        // Κλίση στο ημερολόγιο (μέγιστα).
        LaunchedEffect(instruments.leanDeg) {
            if (session.recording && !session.recordingPaused) session.recordLean(instruments.leanDeg)
        }
        // Γύρισες το κινητό (ή μπήκες/βγήκες από το παραθυράκι) στην πλοήγηση: το βέλος στη σωστή θέση του νέου ύψους,
        // αμέσως και χωρίς νέα «πτήση» της κάμερας (πριν: μετάβαση 0,9″ + 3 μετρήσεις ≈ 3″ που φαινόταν σαν κόλλημα).
        DisposableEffect(map) {
            val m = map
            RotationBus.beforeResize = {
                if (m != null && session.navigating && m.locationComponent.isLocationComponentActivated && m.cameraPosition.tilt > 1.0) {
                    app.motonav.CrashLog.note("γύρισμα: κλίση 0 πριν το νέο μέγεθος")
                    val lc = m.locationComponent
                    val tracking = lc.cameraMode == CameraMode.TRACKING_GPS || lc.cameraMode == CameraMode.TRACKING
                    runCatching { if (tracking) lc.tiltWhileTracking(0.0, 0L) else m.moveCamera(CameraUpdateFactory.tiltTo(0.0)) }
                }
            }
            onDispose { RotationBus.beforeResize = null }
        }
        LaunchedEffect(display.readableGauges) { app.motonav.ui.theme.GaugePrefs.readable = display.readableGauges }
        LaunchedEffect(display.reduceMotion) {
            val sys = runCatching { android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }.getOrDefault(1f)
            app.motonav.ui.theme.MotionPrefs.reduce = display.reduceMotion || sys == 0f
        }
        LaunchedEffect(display.routeIconLabels) { app.motonav.ui.theme.RouteIconPrefs.labels = display.routeIconLabels }
        LaunchedEffect(landscape, pip, display.navTilt) {
            app.motonav.CrashLog.note("οθόνη: landscape=$landscape pip=$pip tilt=${display.navTilt} nav=${session.navigating} map=${map?.width?.toInt()}x${map?.height?.toInt()}")
            CameraPrefs.pip = pip
            CameraPrefs.navTilt = display.navTilt.toDouble()
            val m = map ?: return@LaunchedEffect
            if (session.navigating && style != null && m.locationComponent.isLocationComponentActivated) {
                // Περιμένουμε ο χάρτης να πάρει ΠΡΑΓΜΑΤΙΚΑ το νέο μέγεθος (σωστός προσανατολισμός, σταθερό για 3 μετρήσεις).
                // Πριν: σταθερά 0,12″, και καμιά φορά διάβαζε το παλιό ύψος → λάθος περιθώριο, βέλος εκτός οθόνης.
                var w0 = -1; var h0 = -1; var stable = 0; var waited = 0
                while (waited < 1500) {
                    kotlinx.coroutines.delay(60); waited += 60
                    val w = m.width.toInt(); val hh = m.height.toInt()
                    if (w == w0 && hh == h0 && w > 0 && hh > 0) {
                        stable++
                        if (stable >= 2 && (pip || (w > hh) == landscape)) break
                    } else { w0 = w; h0 = hh; stable = 0 }
                }
                val lc = m.locationComponent
                if (lc.cameraMode == CameraMode.TRACKING_GPS || lc.cameraMode == CameraMode.TRACKING) {
                    val h = m.height.toInt()
                    val known = navTopByHeight.containsKey(h * (if (pip) -1 else 1))
                    runCatching {
                        lc.paddingWhileTracking(navPadding(m), 0L)
                        // Η κλίση είχε πέσει στο 0 στην αρχή του γυρίσματος (RotationBus): ξανανεβαίνει ομαλά.
                        lc.tiltWhileTracking(CameraPrefs.tiltNow(), 800L)
                    }
                    kotlinx.coroutines.delay(850) // η μέτρηση του βέλους μετά το τέλος της κλίσης
                    correctPuckHeight(m, navTop(m), 0, verifyOnly = known)
                } else centerOnMe(m, true)
            }
        }
        // Παρέα: στέλνουμε τη θέση (και την πλοήγηση) και δείχνουμε τους άλλους.
        LaunchedEffect(gps.value.location) {
            val loc = gps.value.location ?: return@LaunchedEffect
            if (GroupLink.code == null) return@LaunchedEffect
            val r = session.route
            val d = session.destination
            val st = session.state
            val share = if (session.navigating && r != null && d != null && st != null) {
                NavShare(d, session.destinationName, System.currentTimeMillis() + (st.remainingS * 1000).toLong(), r.points.drop(st.segIndex))
            } else null
            GroupLink.publish(loc, share)
        }
        // VOX: ακούει όσο είσαι σε παρέα με «Με τη φωνή» και ανοιχτό μικρόφωνο.
        val micPermitted = androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        LaunchedEffect(GroupLink.code, GroupLink.voxMode, GroupLink.micOn, micPermitted) { GroupLink.updateVox(micPermitted) }
        var voxTalking by remember { mutableStateOf(false) }
        LaunchedEffect(GroupLink.code, GroupLink.voxMode) {
            while (GroupLink.code != null && GroupLink.voxMode) { voxTalking = GroupLink.voxTalking; kotlinx.coroutines.delay(150) }
            voxTalking = false
        }
        var friendsTick by remember { mutableStateOf(0) }
        LaunchedEffect(Unit) {
            while (true) { kotlinx.coroutines.delay(30_000); friendsTick++ }
        }
        LaunchedEffect(style, GroupLink.members, GroupLink.code, friendsTick) {
            val s = style ?: return@LaunchedEffect
            runCatching { FriendsLayer.set(context, s, if (GroupLink.code == null) emptyList() else GroupLink.members, GroupLink.myUid) }
        }
        LaunchedEffect(selectedFriend) {
            if (selectedFriend != null) { kotlinx.coroutines.delay(10_000); selectedFriend = null }
        }
        // Η κάμερα γέρνει (50°) μόνο στην πλοήγηση: τότε το βελάκι τεντώνεται για να μη φαίνεται πατημένο.
        // Όταν η κάμερα ακολουθεί (κοιτάει μπροστά), το βελάκι τεντώνεται για την κλίση και φαίνεται «όρθιο».
        // Όταν γυρίσεις/γείρεις τον χάρτη με δύο δάχτυλα, μένει χωρίς τέντωμα: ξαπλωμένο στον χάρτη, χωρίς στράβωμα.
        LaunchedEffect(style, cameraTilt, markerPrefs, c, cameraFollows) {
            val s = style ?: return@LaunchedEffect
            s.addImage(PUCK_IMAGE, PuckArt.bitmap(context, markerPrefs, c.accent.toArgb(), if (cameraFollows) puckStretch(cameraTilt.toDouble()) else 1f))
        }
        // Ζουμ ανάλογα με την ταχύτητα (κάθε ~3 s, μόνο όταν η κάμερα σε ακολουθεί).
        var lastAutoZoomAt by remember { mutableStateOf(0L) }
        val speedBucket = ((gps.value.speedKmh ?: 0f) / 10f).toInt()
        val nearTurn = (session.state?.distToNextM ?: 1e9) < 250.0
        var highway by remember { mutableStateOf(false) }
        highway = session.navigating && highwayMode(highway, gps.value.speedKmh ?: 0f)
        val exitClose = highway && (session.state?.distToNextM ?: 1e9) < 600.0
        LaunchedEffect(speedBucket, nearTurn, highway, exitClose, session.navigating) {
            val m = map ?: return@LaunchedEffect
            if (!session.navigating || style == null) return@LaunchedEffect
            val lc = m.locationComponent
            if (!lc.isLocationComponentActivated || (lc.cameraMode != CameraMode.TRACKING_GPS && lc.cameraMode != CameraMode.TRACKING)) return@LaunchedEffect
            val now = SystemClock.elapsedRealtime()
            if (now - lastAutoZoomAt < 3_000) kotlinx.coroutines.delay(3_000 - (now - lastAutoZoomAt))
            val target = navZoomFor(gps.value.speedKmh ?: 0f, session.state?.distToNextM, highway)
            if (kotlin.math.abs(m.cameraPosition.zoom - target) < 0.3) return@LaunchedEffect
            lastAutoZoomAt = SystemClock.elapsedRealtime()
            runCatching { lc.zoomWhileTracking(target, 2_000L) }
        }
        // «Τέλος» από την ειδοποίηση.
        LaunchedEffect(Unit) {
            NavBus.stopRequests.collect { session.stop() }
        }
        // Η ειδοποίηση δείχνει την επόμενη οδηγία (αλλάζει μόνο όταν αλλάζει το κείμενο).
        LaunchedEffect(session.state?.next, session.state?.distToNextM?.let { (it / 50).toInt() }, session.navigating) {
            val st = session.state ?: return@LaunchedEffect
            if (!session.navigating) return@LaunchedEffect
            val m = st.next ?: return@LaunchedEffect
            NavService.update(
                context,
                "${formatShortDistance(st.distToNextM)} · ${Phrases.capitalized(Phrases.action(m))}",
            )
        }
        // Άδεια ειδοποιήσεων (Android 13+), για να φαίνεται η ειδοποίηση πλοήγησης.
        LaunchedEffect(session.navigating) {
            if (session.navigating && Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        // Στην πλοήγηση η γραμμή «σβήνει» πίσω σου.
        LaunchedEffect(style, session.state) {
            val s = style ?: return@LaunchedEffect
            val r = session.route ?: return@LaunchedEffect
            val st = session.state ?: return@LaunchedEffect
            // Κολλημένο στη γραμμή: το κόψιμο το κάνει η θέση του βελακιού (πιο πάνω). Εδώ μόνο όταν δεν είναι.
            if (session.navigating && (!wasSnapped || snapInfo.alongM == null)) RouteLayers.setRemaining(s, r, st.segIndex, st.snapped)
        }
        // Αν μετακινήσεις τον χάρτη στην πλοήγηση, επιστρέφει στο κέντρο μόνος του μετά από 7 s.
        LaunchedEffect(style, hasLocation) {
            val m = map ?: return@LaunchedEffect
            if (style == null || trackingListenerAdded || !m.locationComponent.isLocationComponentActivated) return@LaunchedEffect
            trackingListenerAdded = true
            m.locationComponent.addOnCameraTrackingChangedListener(object : OnCameraTrackingChangedListener {
                override fun onCameraTrackingDismissed() {
                    trackingDismissedAt = SystemClock.elapsedRealtime()
                    cameraFollows = false
                }
                override fun onCameraTrackingChanged(currentMode: Int) {
                    cameraFollows = currentMode == CameraMode.TRACKING_GPS || currentMode == CameraMode.TRACKING_COMPASS
                }
            })
        }
        LaunchedEffect(gps.value.location) {
            val m = map ?: return@LaunchedEffect
            if (!session.navigating || !m.locationComponent.isLocationComponentActivated) return@LaunchedEffect
            val lc = m.locationComponent
            if (lc.cameraMode == CameraMode.NONE && SystemClock.elapsedRealtime() - trackingDismissedAt > 7_000) {
                centerOnMe(m, navigating = true)
            }
        }
        // Κάμερες γύρω σου (40 km): ξανά όταν απομακρυνθείς 20 km. Χωρίς internet μένουν οι αποθηκευμένες.
        LaunchedEffect(gps.value.location, display.showCameras) {
            val loc = gps.value.location ?: return@LaunchedEffect
            if (!display.showCameras) return@LaunchedEffect
            val here = LatLon(loc.latitude, loc.longitude)
            val last = camFetchedAt
            if (last != null && Geo.distance(last, here) < 20_000) return@LaunchedEffect
            if (SystemClock.elapsedRealtime() - camFailAt < 120_000) return@LaunchedEffect
            camFetchedAt = here
            try {
                val osm = cameraClient.around(here)
                cameraStore.saveOsm(osm)
                cameras = cameraStore.merge(osm, cameraStore.loadMine(), bundledCameras + app.motonav.data.ImportedPois.cameras())
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                camFetchedAt = null
                camFailAt = SystemClock.elapsedRealtime()
            }
        }
        // Κάμερα μπροστά σου ≤ 300 m: μπάρα + μία φορά φωνή.
        LaunchedEffect(gps.value.location) {
            val loc = gps.value.location ?: return@LaunchedEffect
            if (!display.showCameras) {
                cameraAlert = null
                return@LaunchedEffect
            }
            val here = LatLon(loc.latitude, loc.longitude)
            val heading = if (loc.hasBearing() && loc.speed > 2f) loc.bearing.toDouble() else null
            val a = CameraAlerts.ahead(
                here, heading, cameras,
                route = if (session.navigating) session.route else null,
                progressM = if (session.navigating) session.state?.progressM else null,
            )
            cameraAlert = a
            if (a != null && a.first.id !in announcedCams) {
                announcedCams += a.first.id
                if (display.cameraVoice) {
                    session.announceAlert(Phrases.L("${a.first.title} σε ", "${a.first.titleEn} in ") + Phrases.distance(a.second) + (a.first.maxspeed?.let { Phrases.L(", όριο $it", ", limit $it") } ?: ""))
                }
            }
            announcedCams.retainAll { id ->
                cameras.firstOrNull { it.id == id }?.let { Geo.distance(here, it.position) < 600 } ?: false
            }
        }
        LaunchedEffect(style, cameras, display.showCameras) {
            val s = style ?: return@LaunchedEffect
            CameraLayer.set(s, if (display.showCameras) cameras else emptyList())
        }
        LaunchedEffect(style, session.destination, session.stops) {
            val s = style ?: return@LaunchedEffect
            RouteLayers.setDestination(s, session.destination, session.stops.map { it.position })
        }
        // Η διαδρομή σταματάει πριν από τον προορισμό (π.χ. κλειστός/ιδιωτικός δρόμος): διακεκομμένη ως την κουκκίδα.
        LaunchedEffect(style, session.route, session.destination) {
            val s = style ?: return@LaunchedEffect
            val end = session.route?.points?.lastOrNull()
            val dest = session.destination
            RouteLayers.setGap(s, if (end != null && dest != null) listOf(end to dest) else emptyList())
        }
        LaunchedEffect(session.navigating) {
            val m = map ?: return@LaunchedEffect
            if (!m.locationComponent.isLocationComponentActivated) return@LaunchedEffect
            centerOnMe(m, session.navigating)
        }

        // Βενζινάδικα: τα αποθηκευμένα μπαίνουν αμέσως πάνω στη νέα διαδρομή, μετά ρωτάμε το Overpass.
        LaunchedEffect(session.route, display.showFuel, fuelRetry) {
            val r = session.route
            fuelFailed = false
            if (r == null || !display.showFuel) {
                fuelOnRoute = emptyList()
                fuelLoading = false
                return@LaunchedEffect
            }
            // Πρώτα από τη λίστα μέσα στην εφαρμογή (δουλεύει και χωρίς internet), μετά από OpenStreetMap/TomTom.
            val offlineFuel = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                app.motonav.search.OfflineGazetteer.fuelNear(r.points, FuelOnRoute.MAX_OFF_M).map { (n, p) ->
                    app.motonav.fuel.FuelStation("off-${p.lat},${p.lon}", n.ifBlank { tr("Βενζινάδικο") }, p.lat, p.lon)
                }
            }
            fuelRaw = (fuelRaw + offlineFuel.filter { o -> fuelRaw.none { Geo.distance(it.position, o.position) < 80 } }).takeLast(3_000)
            fuelOnRoute = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { FuelOnRoute.along(r, fuelRaw) }
            kotlinx.coroutines.delay(1_500) // αν αλλάξει πάλι η διαδρομή (εναλλακτικές, νέος υπολογισμός), δεν ρωτάμε άδικα
            fuelLoading = true
            try {
                // Το Overpass συχνά είναι φορτωμένο (μαζί ρωτάνε και τα ονόματα δρόμων): έως 3 προσπάθειες.
                for (attempt in 0 until 3) {
                    try {
                        // OpenStreetMap (Overpass) και, με κλειδί, TomTom κατά μήκος της διαδρομής, μαζί.
                        // Φτάνει να απαντήσει ένα από τα δύο.
                        val key = display.tomtomKey
                        val found = kotlinx.coroutines.coroutineScope {
                            val osm = async(kotlinx.coroutines.Dispatchers.IO) {
                                val t0 = SystemClock.elapsedRealtime()
                                runCatching { FuelOnRoute.parse(app.motonav.net.Overpass.query(FuelOnRoute.query(r), 60_000)) }
                                    .also { res -> app.motonav.fuel.FuelDiag.osm(res.getOrNull()?.size, res.exceptionOrNull(), SystemClock.elapsedRealtime() - t0, FuelOnRoute.boxes(r).size) }
                            }
                            val tt = async(kotlinx.coroutines.Dispatchers.IO) {
                                val t0 = SystemClock.elapsedRealtime()
                                (if (key.isBlank()) Result.failure(java.io.IOException(tr("χωρίς κλειδί")))
                                else runCatching { FuelOnRoute.tomtomAlong(r, key) })
                                    .also { res -> app.motonav.fuel.FuelDiag.tomtom(res.getOrNull()?.size, res.exceptionOrNull(), SystemClock.elapsedRealtime() - t0, key.isNotBlank()) }
                            }
                            val a = osm.await()
                            val b = tt.await()
                            a.exceptionOrNull()?.let { android.util.Log.w("MotoNav", "fuel osm: ${it.message}") }
                            b.exceptionOrNull()?.let { android.util.Log.w("MotoNav", "fuel tomtom: ${it.message}") }
                            if (a.isFailure && b.isFailure) throw (a.exceptionOrNull() ?: java.io.IOException("fuel"))
                            // TomTom και OSM για το ίδιο πρατήριο: κρατάμε το ένα (< 80 m).
                            val osmList = a.getOrDefault(emptyList())
                            osmList + b.getOrDefault(emptyList()).filter { t -> osmList.none { Geo.distance(it.position, t.position) < 80 } }
                        }
                        // Τα «offline» που υπάρχουν και στα online φεύγουν (κρατάμε τα online, έχουν ώρες κ.λπ.).
                        fuelRaw = (fuelRaw.filterNot { o -> o.id.startsWith("off-") && found.any { Geo.distance(it.position, o.position) < 80 } } + found)
                            .distinctBy { it.id }.takeLast(3_000)
                        fuelOnRoute = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { FuelOnRoute.along(r, fuelRaw) }
                        fuelFailed = false
                        app.motonav.fuel.FuelDiag.result(fuelOnRoute.size, r.lengthM / 1000.0)
                        break
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        android.util.Log.w("MotoNav", "fuel on route: ${e.message}")
                        fuelFailed = true
                        if (attempt < 2) kotlinx.coroutines.delay(8_000L * (attempt + 1))
                    }
                }
            } finally {
                fuelLoading = false
            }
        }
        // Διόδια στη διαδρομή (μοτοσικλέτα, τιμές 2026): σταθμοί από OpenStreetMap, τιμές από τον πίνακα.
        LaunchedEffect(session.route, session.avoidTolls) {
            val r = session.route
            tollSummary = null
            if (r == null || session.avoidTolls || app.motonav.routing.Vehicle.car) return@LaunchedEffect
            kotlinx.coroutines.delay(1_000) // μετά τα βενζινάδικα, να μη ρωτάμε μαζί το Overpass
            for (attempt in 0 until 2) {
                val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching { app.motonav.tolls.Tolls.along(r, app.motonav.tolls.Tolls.parse(app.motonav.net.Overpass.query(app.motonav.tolls.Tolls.query(r), 60_000))) }
                }
                if (res.isSuccess) { tollSummary = res.getOrNull(); break }
                kotlinx.coroutines.delay(8_000)
            }
        }
        LaunchedEffect(session.navigating) { if (!session.navigating) fuelOpen = false }
        // Τα βενζινάδικα στον χάρτη: στην προεπισκόπηση μόνο αν πατήσεις τη γραμμή ⛽ της κάρτας·
        // στην πλοήγηση μόνο το επόμενο (όλα όσα είναι μπροστά αν ανοίξεις τη λίστα).
        LaunchedEffect(session.destination) { fuelShown = false; fuelPlanStops = emptyList() }
        val fuelOnMap = when {
            session.navigating && fuelOpen -> fuelAhead
            session.navigating -> fuelAhead.take(1)
            fuelShown -> fuelOnRoute
            // Σχεδιασμός ανεφοδιασμού: τα βενζινάδικα όπου θα γεμίσεις, στον χάρτη από πριν.
            else -> fuelPlanStops
        }
        val fuelNextId = if (!session.navigating && !fuelShown) fuelPlanStops.firstOrNull()?.station?.id else fuelAhead.firstOrNull()?.station?.id
        LaunchedEffect(style, fuelOnMap.map { it.station.id }, fuelNextId, display.showFuel, c.map.isDark) {
            val s = style ?: return@LaunchedEffect
            FuelLayer.set(s, if (display.showFuel) fuelOnMap else emptyList(), if (session.navigating || (!fuelShown && fuelPlanStops.isNotEmpty())) fuelNextId else null, density, c.map.text.toArgb(), c.map.bg.toArgb())
        }
        // Κίνδυνος μπροστά σου ≤ 500 m: μπάρα + μία φορά φωνή.
        LaunchedEffect(gps.value.location, hazards) {
            val loc = gps.value.location ?: return@LaunchedEffect
            val here = LatLon(loc.latitude, loc.longitude)
            val heading = if (loc.hasBearing() && loc.speed > 2f) loc.bearing.toDouble() else null
            val now = System.currentTimeMillis()
            val a = Hazards.ahead(
                here, heading, hazards.filter { it.alive(now) },
                route = if (session.navigating) session.route else null,
                progressM = if (session.navigating) session.state?.progressM else null,
            )
            hazardAlert = a
            if (a != null && a.first.id !in announcedHazards && now - a.first.createdAtMs > 60_000) {
                announcedHazards += a.first.id
                session.announce(Phrases.L("Προσοχή, ${a.first.kind.label.lowercase(Locale("el", "GR"))} σε ", "Caution, ${a.first.kind.labelEn} in ") + Phrases.distance(a.second) + ".")
            }
            announcedHazards.retainAll { id -> hazards.firstOrNull { it.id == id }?.let { Geo.distance(here, it.position) < 900 } ?: false }
        }
        // Οι ληγμένες αναφορές σβήνουν μόνες τους.
        LaunchedEffect(Unit) {
            while (true) {
                kotlinx.coroutines.delay(300_000)
                hazards = hazardStore.load()
            }
        }
        LaunchedEffect(style, hazards) {
            val s = style ?: return@LaunchedEffect
            HazardLayer.set(s, hazards, density)
        }
        LaunchedEffect(Unit) { app.motonav.trips.SavedRoutes.load(context) }
        // Νέα έκδοση της εφαρμογής; (το πολύ κάθε 6 ώρες)
        LaunchedEffect(Unit) { runCatching { app.motonav.update.Updater.check(context) } }
        // Οι offline χάρτες ενημερώνονται μόνοι τους μία φορά τον μήνα, με Wi‑Fi (όταν είναι έτοιμος ο χάρτης).
        LaunchedEffect(style != null) {
            if (style != null) runCatching { app.motonav.map.OfflineMaps.autoUpdate(context) }
        }
        LaunchedEffect(style, app.motonav.routing.NoGoAreas.list, app.motonav.routing.NoGoAreas.temp) {
            val s = style ?: return@LaunchedEffect
            NoGoLayer.set(s, app.motonav.routing.NoGoAreas.list + app.motonav.routing.NoGoAreas.temp)
        }
        val accentArgb = LocalAppColors.current.accent.toArgb()
        LaunchedEffect(style, favorites, accentArgb) {
            val s = style ?: return@LaunchedEffect
            BookmarkLayer.set(s, favorites, accentArgb)
        }
        LaunchedEffect(hazardToDelete) {
            if (hazardToDelete != null) {
                kotlinx.coroutines.delay(8_000)
                hazardToDelete = null
            }
        }
        // «Όριο 50»: μία φορά όταν το περνάς για 3″. Ξανά μόνο αφού πέσεις κάτω από το όριο ή αλλάξει.
        var overspeedSaidFor by remember { mutableStateOf<Int?>(null) }
        val underLimit = speedLimitNow != null && speedNow < speedLimitNow
        LaunchedEffect(underLimit, speedLimitNow) { if (underLimit) overspeedSaidFor = null }
        LaunchedEffect(overspeed, speedLimitNow) {
            if (!overspeed || !session.navigating || !display.speedVoice) return@LaunchedEffect
            kotlinx.coroutines.delay(3_000)
            if (overspeedSaidFor != speedLimitNow) {
                overspeedSaidFor = speedLimitNow
                session.announce(Phrases.L("Όριο $speedLimitNow.", "Speed limit $speedLimitNow."))
            }
        }
        // Κακός καιρός στα επόμενα 10 km: μία φορά φωνή ανά σημείο.
        val announcedWeather = remember { mutableSetOf<Long>() }
        LaunchedEffect(session.navigating) { if (session.navigating) announcedWeather.clear() }
        LaunchedEffect(session.weather, (progressNow / 1_000).toInt(), session.navigating) {
            if (!session.navigating || !display.speedVoice) return@LaunchedEffect
            val bad = session.weather.firstOrNull { it.isBad && it.atMeters > progressNow && it.atMeters - progressNow <= 10_000 }
                ?: return@LaunchedEffect
            val key = (bad.atMeters / 5_000).toLong()
            if (announcedWeather.add(key)) {
                session.announce(Phrases.L("Προσοχή, ${weatherPhrase(bad)} σε ", "Caution, ${weatherPhraseEn(bad)} in ") + Phrases.distance(bad.atMeters - progressNow) + ".")
            }
        }
        val report: (HazardKind) -> Unit = { kind ->
            val loc = gps.value.location ?: gps.value.lastKnown
            if (loc != null) {
                val heading = if (loc.hasBearing() && loc.speed > 2f) loc.bearing.toDouble() else instruments.headingDeg?.toDouble()
                hazards = hazardStore.add(kind, LatLon(loc.latitude, loc.longitude), heading)
                reportedAt = SystemClock.elapsedRealtime()
            }
            reportOpen = false
        }
        val deleteHazard = {
            hazardToDelete?.let { id ->
                hazards = hazardStore.remove(id)
                if (hazardAlert?.first?.id == id) hazardAlert = null
            }
            hazardToDelete = null
        }
        val addFuelStop: (FuelOnRouteStop) -> Unit = { f ->
            session.addStopNow(f.station.position, f.station.name)
            fuelOpen = false
        }

        val markCamera = {
            val loc = gps.value.location
            if (loc != null) {
                val heading = if (loc.hasBearing() && loc.speed > 2f) loc.bearing.toDouble() else instruments.headingDeg?.toDouble()
                cameras = cameraStore.merge(cameraStore.loadOsm(), cameraStore.addMine(LatLon(loc.latitude, loc.longitude), heading), bundledCameras + app.motonav.data.ImportedPois.cameras())
                cameraMarkedAt = SystemClock.elapsedRealtime()
            }
        }
        val deleteCamera = {
            cameraToDelete?.let { id ->
                cameras = cameraStore.merge(cameraStore.loadOsm(), cameraStore.removeMine(id), bundledCameras + app.motonav.data.ImportedPois.cameras())
                if (cameraAlert?.first?.id == id) cameraAlert = null
            }
            cameraToDelete = null
        }
        LaunchedEffect(cameraToDelete) {
            if (cameraToDelete != null) {
                kotlinx.coroutines.delay(8_000)
                cameraToDelete = null
            }
        }
        // Αποθήκευση του προορισμού: "home", "work" ή "fav".
        val saveDestination: (String) -> Unit = { kind ->
            session.destination?.let { d ->
                val place = Place(
                    session.destinationName ?: tr("Σημείο στον χάρτη"),
                    String.format(Locale.US, "%.4f, %.4f", d.lat, d.lon),
                    d.lat, d.lon, "saved",
                )
                scope.launch {
                    when (kind) {
                        "home" -> repo.setHome(place)
                        "work" -> repo.setWork(place)
                        else -> if (kind.startsWith("fav:")) {
                            val listName = kind.removePrefix("fav:").substringBeforeLast("|")
                            val col = kind.substringAfterLast("|").toIntOrNull() ?: 0
                            repo.saveFavorite(place.copy(list = listName, color = col))
                        } else repo.toggleFavorite(place)
                    }
                }
            }
        }
        val followTrack = {
            shownTrack?.let { session.followTrack(it) }
            onClearTrack()
        }
        val friend = GroupLink.members.firstOrNull { it.uid == selectedFriend }
        val friendPill = friend?.let { m ->
            val parts = listOfNotNull(
                m.name,
                m.speedKmh?.let { "${it.toInt()} km/h" },
                FriendsLayer.subtitle(m, GroupLink.now()),
                m.destName?.let { trf("πάει: {0}", it) },
            )
            parts.joinToString(" · ") + if (!session.navigating) tr("\nΠάτα εδώ να πας εκεί") else ""
        }
        val onFriendPill = {
            friend?.let { if (!session.navigating) session.pick(it.position, it.name) }
            selectedFriend = null
        }
        // Χειριστήριο τιμονιού (Ρυθμίσεις → Χειριστήριο τιμονιού).
        LaunchedEffect(showSearch, reportOpen, pip) { app.motonav.nav.KeyBus.mapActive = !showSearch && !reportOpen && !pip }
        DisposableEffect(Unit) { onDispose { app.motonav.nav.KeyBus.mapActive = false } }
        LaunchedEffect(Unit) {
            app.motonav.nav.KeyBus.events.collect { a ->
                when (a) {
                    app.motonav.nav.KeyBus.Action.ZOOM_IN -> map?.animateCamera(CameraUpdateFactory.zoomBy(1.0), 300)
                    app.motonav.nav.KeyBus.Action.ZOOM_OUT -> map?.animateCamera(CameraUpdateFactory.zoomBy(-1.0), 300)
                    app.motonav.nav.KeyBus.Action.CENTER -> recenterRef.value?.invoke()
                    app.motonav.nav.KeyBus.Action.MUTE -> session.toggleMute()
                    app.motonav.nav.KeyBus.Action.REPORT -> reportOpen = true
                    app.motonav.nav.KeyBus.Action.SEARCH -> if (!session.navigating) showSearch = true
                }
            }
        }
        val toggleNorth: () -> Unit = {
            fpsBoostKey++
            CameraPrefs.northUp = !CameraPrefs.northUp
            map?.let { centerOnMe(it, session.navigating) }
        }
        val recenter = {
            fpsBoostKey++
            val m = map
            if (m != null && hasLocation && m.locationComponent.isLocationComponentActivated) {
                val lc = m.locationComponent
                val r = session.route
                val st = session.state
                if (session.navigating && lc.cameraMode != CameraMode.NONE && r != null && st != null) {
                    // Πάτημα στην πυξίδα ενώ σε ακολουθεί: όλη η διαδρομή που μένει (για ~12″), μετά ξανά σε σένα.
                    val rest = r.points.drop(st.segIndex.coerceAtMost(r.points.size - 2))
                    if (rest.size >= 2) {
                        lc.cameraMode = CameraMode.NONE
                        trackingDismissedAt = SystemClock.elapsedRealtime() + 5_000
                        val b = LatLngBounds.Builder()
                        rest.forEach { b.include(LatLng(it.lat, it.lon)) }
                        // Από πάνω (χωρίς κλίση/στροφή της πλοήγησης) και με χώρο για τα πάνελ:
                        // με την κλίση των 50° και το padding της πλοήγησης το «χώρεμα» έβγαινε στραβό.
                        val d = density
                        val pads = if (landscape) intArrayOf((440 * d).toInt(), (40 * d).toInt(), (150 * d).toInt(), (40 * d).toInt())
                        else intArrayOf((40 * d).toInt(), (210 * d).toInt(), (40 * d).toInt(), (190 * d).toInt())
                        runCatching { smoothFit(m, b.build(), pads) }
                    } else centerOnMe(m, true)
                } else {
                    centerOnMe(m, session.navigating)
                }
            }
        }
        recenterRef.value = recenter

        // Κάτω από τις οδηγίες: κίνδυνος μπροστά, βενζίνη (και υψόμετρο όταν ανοίξει).
        val navExtras: @Composable () -> Unit = {
            hazardAlert?.let { (h, d) ->
                HazardBar(h, d, confirmDelete = hazardToDelete == h.id) {
                    if (hazardToDelete == h.id) { deleteHazard() } else { hazardToDelete = h.id }
                }
            }
            if (hazardToDelete != null && hazardAlert?.first?.id != hazardToDelete) {
                val k = hazards.firstOrNull { it.id == hazardToDelete }?.kind
                StatusPill("${k?.emoji ?: ""} ${k?.label ?: tr("Αναφορά")}: πάτα εδώ για να σβηστεί.", onClick = deleteHazard)
            }
            if (reportedAt > 0 && SystemClock.elapsedRealtime() - reportedAt < 4_000) StatusPill(tr("Σημειώθηκε. Θα σε ειδοποιήσω όταν ξαναπεράσεις."))
            if (session.navigating && session.stops.isNotEmpty()) NextStopPill(session, stopsOpen) { stopsOpen = !stopsOpen }
            if (session.navigating && display.showFuel) {
                if (fuelOpen) {
                    FuelList(fuelAhead, progressNow, addFuelStop) { fuelOpen = false }
                    elevation?.let { p ->
                        Surface(shape = RoundedCornerShape(Radius.lg), color = c.base.surface, border = BorderStroke(1.dp, c.outline), modifier = Modifier.fillMaxWidth().then(with(app.motonav.ui.theme.Glass) { Modifier.liquid(Radius.lg) })) {
                            ElevationChart(p, progressNow, Modifier.padding(Space.md))
                        }
                    }
                } else {
                    // Μόνο όταν βρέθηκε βενζινάδικο μπροστά σου· όσο ψάχνει ή αν δεν βρει, τίποτα.
                    fuelAhead.firstOrNull()?.let { next ->
                        FuelPill(next, progressNow, loading = false) { fuelOpen = true }
                    }
                }
            }
        }

        if (pip) {
            PipOverlay(session.state?.takeIf { session.navigating }, session.rerouting)
        } else CompositionLocalProvider(LocalSizes provides sizes) {
            val st = session.state?.let { it.copy(remainingS = it.remainingS * session.trafficFactor) }
            // Καθυστέρηση από κίνηση στον χρόνο που μένει (0 χωρίς κλειδί TomTom → πράσινο).
            val tripDelayS = session.state?.let { it.remainingS * (session.trafficFactor - 1.0) }?.coerceAtLeast(0.0) ?: 0.0
            val navControls: @Composable () -> Unit = {
                RideIconButton(Icons.Filled.Close, tr("Τέλος πλοήγησης"), session::stop, kind = ButtonKind.STOP, size = sizes.button, themeName = "close")
                RideIconButton(
                    ImageVector.vectorResource(if (session.muted) R.drawable.ic_voice_off else R.drawable.ic_voice),
                    if (session.muted) tr("Άνοιγμα φωνής") else tr("Σίγαση φωνής"),
                    session::toggleMute,
                    kind = if (session.muted) ButtonKind.SECONDARY else ButtonKind.PRIMARY,
                    size = sizes.button,
                    themeName = if (session.muted) "mute" else "soundOn",
                )
            }
            val quickButton: @Composable (androidx.compose.ui.unit.Dp) -> Unit = { sz ->
                RideIconButton(ImageVector.vectorResource(R.drawable.ic_bolt), tr("Γρήγορες ενέργειες"), { quickOpen = true }, size = sz, themeName = "lightningAction")
            }
            val appsButton: @Composable (androidx.compose.ui.unit.Dp) -> Unit = { sz ->
                RideIconButton(ImageVector.vectorResource(R.drawable.ic_apps), tr("Εφαρμογές"), { appsOpen = true }, size = sz, themeName = "menuGrid")
            }
            val browseButtons: @Composable () -> Unit = {
                RideIconButton(Icons.Filled.Search, tr("Αναζήτηση"), { showSearch = true }, size = sizes.button, themeName = "search")
                RideIconButton(Icons.Filled.Settings, tr("Ρυθμίσεις"), onOpenSettings, size = sizes.button, themeName = "settings")
            }
            val recenterButton: @Composable () -> Unit = {
                RideIconButton(Icons.Filled.LocationOn, tr("Κέντραρε σε μένα"), recenter, kind = ButtonKind.PRIMARY, size = sizes.button)
            }
            // Πυξίδα και υψόμετρο αριστερά από την ταχύτητα, κλισιόμετρο πάνω από την ταχύτητα.
            // Ταχύτητα + πυξίδα + υψόμετρο + κλίση σε ένα όργανο. Πάτημα = κέντραρε, παρατεταμένο = βορράς πάνω.
            val gauges: @Composable () -> Unit = {
                SpeedCompass(
                    speedKmh = gps.value.speedKmh,
                    limitKmh = speedLimitNow,
                    headingDeg = instruments.headingDeg,
                    width = sizes.speedBox * 1.15f,
                    height = sizes.speedBox,
                    speedText = sizes.speedText,
                    showCompass = display.showCompass,
                    altitudeM = instruments.altitudeM,
                    gradePct = gradeNow,
                    showAltitude = false, // το υψόμετρο είναι πάνω αριστερά, δίπλα στην ώρα
                    lean = instruments.leanDeg,
                    maxLeft = instruments.maxLeft,
                    maxRight = instruments.maxRight,
                    showLean = display.showLean && !display.car && instruments.leanAvailable,
                    onTap = recenter,
                    onLongPress = toggleNorth,
                    onResetLean = resetMax,
                    limitAtBottom = landscape,
                )
            }
            // Μόνο οι μπάρες του συστήματος, όχι η εγκοπή της κάμερας: τα πάνελ φτάνουν σχεδόν στην άκρη.
            val edges = Modifier
                .fillMaxSize()
                // Χωρίς κενό για την κάμερα της οθόνης στο πλάι: τα κουμπιά πάνε τέρμα στις άκρες (η κάμερα είναι στη μέση και δεν ενοχλεί).
                .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.navigationBars))
                .padding(Space.xs)
            if (display.customStatus && !pip) {
                StatusStrip(
                    gps.value.satellites,
                    gps.value.enabled,
                    altitudeM = if (display.showAltitude) instruments.altitudeM else null,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .windowInsetsTopHeight(WindowInsets.statusBarsIgnoringVisibility),
                    weather = { st -> WeatherInline(session.weather, session.state?.progressM ?: 0.0, st) { weatherOpen = !weatherOpen } },
                )
            }

            if (landscape) {
                Box(edges) {
                    // Πάνω αριστερά: οδηγίες, χρόνος, προορισμός. Μόνο όσο ύψος χρειάζεται, για να μην «τρώει» αγγίγματα.
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            // Προεπισκόπηση: πιο φαρδιά κάρτα, για να χωράνε άνετα χρόνος, επιλογές και κουμπιά.
                            .width(if (!session.navigating && session.destination != null) 400.dp else sizes.sideWidth)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(Space.sm),
                    ) {
                        Box(Modifier.movable("top", tr("Οδηγίες στροφής"))) { Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) { TopContent(session, gps.value, hasLocation, requestLocation, cameraAlert, cameraMarkedAt, shownTrack != null, onClearTrack, cameraToDelete != null, deleteCamera, { id -> cameraToDelete = id }, followTrack, turnOnGps, friendPill, onFriendPill, recording || voxTalking, display.roadColors, spotsLoading && !session.navigating) } }
                        // Προσομοίωση: ξεχωριστό στοιχείο κάτω από την ταμπέλα, στη στήλη (ίδιο κενό με τα άλλα, ποτέ από πάνω της).
                        if (session.navigating) SimulationPill { app.motonav.nav.Simulator.active = false; session.stop() }
                        Column(Modifier.fillMaxWidth().movable("extras", tr("Βενζίνη, στάσεις, ειδοποιήσεις")), verticalArrangement = Arrangement.spacedBy(Space.sm)) { navExtras() }
                        if (!session.navigating && session.destination != null) {
                            // Η κάρτα «Ξεκίνα» μένει όπου ήταν: με κενό για την κάμερα της οθόνης.
                            Box(Modifier.windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))) {
                                DestinationCard(session, gps.value.location, onAddStop = { session.addingStop = true; showSearch = true }, onSave = saveDestination, spot = selectedSpot?.takeIf { it.latLon == session.destination }, fuel = if (display.showFuel) fuelOnRoute else null, fuelLoading = fuelLoading, fuelFailed = fuelFailed, elevation = elevation, lists = favLists, fuelShown = fuelShown, onFuelTap = { fuelShown = !fuelShown }, tolls = tollSummary, tankRangeKm = display.tankRangeKm, fuelReservePct = display.fuelReservePct, onFuelPlan = { fuelPlanStops = it })
                            }
                        }
                    }
                    // Κάτω αριστερά: η μπάρα άφιξης τέρμα αριστερά, και από πάνω της το ηχείο.
                    if (session.navigating) {
                        Column(
                            Modifier.align(Alignment.BottomStart),
                            verticalArrangement = Arrangement.spacedBy(Space.sm),
                        ) {
                            NextPoisBar(nextPois, progressNow, { p -> session.addStopNow(p.place.latLon, p.place.name) }, modifier = Modifier.movable("pois", tr("Επόμενα στη διαδρομή")))
                            RideIconButton(
                                ImageVector.vectorResource(if (session.muted) R.drawable.ic_voice_off else R.drawable.ic_voice),
                                if (session.muted) tr("Άνοιγμα φωνής") else tr("Σίγαση φωνής"),
                                session::toggleMute,
                                kind = if (session.muted) ButtonKind.SECONDARY else ButtonKind.PRIMARY,
                                size = sizes.smallButton,
                                modifier = Modifier.movable("mute", tr("Φωνή (σίγαση)")),
                            )
                            // Ο δρόμος όπου είσαι, πάνω από την μπάρα άφιξης.
                            val hereLand = if (display.showStreetName) streetHere ?: st?.let { session.route?.streetAt(it.progressM) } else null
                            if (hereLand != null) CurrentStreetPill(hereLand, Modifier.widthIn(max = 330.dp).movable("streetName", tr("Δρόμος όπου είσαι")))
                            if (st != null) TripBar(st, Modifier.movable("trip", tr("Άφιξη, χρόνος, απόσταση")).width(330.dp).height(sizes.button), compact = true, delayS = tripDelayS, doneBeforeM = session.tripDoneM)
                        }
                    }
                    // Πάνω δεξιά: κουμπιά και καιρός.
                    Column(
                        Modifier.align(Alignment.TopEnd).onSizeChanged { rightTopPx = it.height },
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(Space.sm),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                            // Οριζόντια από προεπιλογή· «Περιστροφή» στην αλλαγή διάταξης για κάθετα.
                            val landButtons: @Composable () -> Unit = {
                                if (groupActive) TalkButton(sizes.smallButton, { recording = it })
                                RideIconButton(Icons.Filled.Warning, tr("Αναφορά κινδύνου ή κάμερας"), { reportOpen = true }, size = sizes.smallButton, themeName = "dangerWarning")
                                quickButton(sizes.smallButton)
                                appsButton(sizes.smallButton)
                                if (!session.navigating) browseButtons()
                            }
                            if (LayoutPrefs.vertical("buttons", true, default = false)) {
                                Column(Modifier.movable("buttons", tr("Κουμπιά")), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Space.sm)) { landButtons() }
                            } else {
                                Row(Modifier.movable("buttons", tr("Κουμπιά")), horizontalArrangement = Arrangement.spacedBy(Space.sm)) { landButtons() }
                            }
                            // Πλάγιο: το ✕ πάνω δεξιά, δίπλα στις συντομεύσεις, ΞΕΧΩΡΙΣΤΟ στοιχείο:
                            // κρύβεται/κουνιέται μόνο του (αν κρύψεις τα «Κουμπιά», το ✕ μένει).
                            if (session.navigating) RideIconButton(Icons.Filled.Close, tr("Τέλος πλοήγησης"), session::stop, Modifier.movable("closeTop", tr("Τέλος πλοήγησης")), kind = ButtonKind.STOP, size = sizes.smallButton, themeName = "close")
                        }
                        // Pill μουσικής: κάτω από τα κουμπιά, με μικρό κενό.
                        Box(Modifier.movable("media", tr("Μουσική"))) { MediaPill(docked = true) }
                        if (!display.customStatus) Box(Modifier.movable("weather", tr("Καιρός"))) { WeatherPill(session.weather, session.state?.progressM ?: 0.0) }
                        else if (weatherOpen) WeatherPill(session.weather, session.state?.progressM ?: 0.0, startExpanded = true, onClose = { weatherOpen = false })
                    }
                    // Κάτω δεξιά: όργανα και ταχύτητα.
                    Column(Modifier.align(Alignment.BottomEnd).onSizeChanged { rightBottomPx = it.height }, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Box(Modifier.movable("speed", tr("Ταχύτητα και πυξίδα"))) { gauges() }
                    }
                }
            } else {
                Box(edges) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .onSizeChanged { rightTopPx = it.height },
                        verticalArrangement = Arrangement.spacedBy(Space.sm),
                    ) {
                        Box(Modifier.movable("top", tr("Οδηγίες στροφής"))) { Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) { TopContent(session, gps.value, hasLocation, requestLocation, cameraAlert, cameraMarkedAt, shownTrack != null, onClearTrack, cameraToDelete != null, deleteCamera, { id -> cameraToDelete = id }, followTrack, turnOnGps, friendPill, onFriendPill, recording || voxTalking, display.roadColors, spotsLoading && !session.navigating) } }
                        // Προσομοίωση: ξεχωριστό στοιχείο κάτω από την ταμπέλα, στη στήλη (ίδιο κενό με τα άλλα, ποτέ από πάνω της).
                        if (session.navigating) SimulationPill { app.motonav.nav.Simulator.active = false; session.stop() }
                        Column(Modifier.fillMaxWidth().movable("extras", tr("Βενζίνη, στάσεις, ειδοποιήσεις")), verticalArrangement = Arrangement.spacedBy(Space.sm)) { navExtras() }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            // Ο καιρός είναι πάνω πάνω (στο καρτελάκι). Εδώ μόνο η λίστα όταν τον πατήσεις.
                            if (!display.customStatus) Box(Modifier.movable("weather", tr("Καιρός"))) { WeatherPill(session.weather, session.state?.progressM ?: 0.0) }
                            else if (weatherOpen) WeatherPill(session.weather, session.state?.progressM ?: 0.0, startExpanded = true, onClose = { weatherOpen = false })
                        }
                    }

                    // Προεπισκόπηση διαδρομής: μόνο η κάρτα κάτω, χωρίς κουμπιά και όργανα, για να φαίνεται η διαδρομή.
                    val preview = !session.navigating && session.destination != null
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .onSizeChanged { bottomPanelPx = if (preview) it.height else 0; rightBottomPx = it.height },
                        verticalArrangement = Arrangement.spacedBy(Space.sm),
                    ) {
                        if (!session.navigating && session.destination != null) {
                            DestinationCard(session, gps.value.location, onAddStop = { session.addingStop = true; showSearch = true }, onSave = saveDestination, spot = selectedSpot?.takeIf { it.latLon == session.destination }, fuel = if (display.showFuel) fuelOnRoute else null, fuelLoading = fuelLoading, fuelFailed = fuelFailed, elevation = elevation, lists = favLists, fuelShown = fuelShown, onFuelTap = { fuelShown = !fuelShown }, tolls = tollSummary, tankRangeKm = display.tankRangeKm, fuelReservePct = display.fuelReservePct, onFuelPlan = { fuelPlanStops = it })
                        }
                        // Αριστερά: (κάμερα, σίγαση) + χρόνος, και από κάτω ✕.
                        // Δεξιά, σε στήλη από κάτω προς τα πάνω: ταχύτητα · κλισιόμετρο · πυξίδα+υψόμετρο · κέντραρε.
                        if (!preview) Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(Space.sm),
                        ) {
                            // Τα κουμπιά (⚠ ⚡ ▦ …): κάθετα δεξιά από προεπιλογή, και στην πλοήγηση. «Περιστροφή» στην αλλαγή
                            // διάταξης: οριζόντια (στην πλοήγηση κάτω αριστερά, δίπλα στο όνομα του δρόμου).
                            val btnVertical = LayoutPrefs.vertical("buttons", false, default = true)
                            val groupButtons: @Composable () -> Unit = {
                                if (groupActive && !session.navigating) TalkButton(sizes.smallButton, { recording = it })
                                RideIconButton(Icons.Filled.Warning, tr("Αναφορά κινδύνου ή κάμερας"), { reportOpen = true }, size = sizes.smallButton, themeName = "dangerWarning")
                                quickButton(sizes.smallButton)
                                appsButton(sizes.smallButton)
                                if (!session.navigating) {
                                    RideIconButton(Icons.Filled.Search, tr("Αναζήτηση"), { showSearch = true }, size = sizes.smallButton, themeName = "search")
                                    RideIconButton(Icons.Filled.Settings, tr("Ρυθμίσεις"), onOpenSettings, size = sizes.smallButton, themeName = "settings")
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                                if (session.navigating) {
                                    // Πυξίδα, από κάτω υψόμετρο, από κάτω η κάμερα.
                                    if (groupActive) TalkButton(sizes.smallButton, { recording = it })
                                    // Επόμενα στη διαδρομή (⛽ ☕ …): πάνω από τα κουμπιά.
                                    NextPoisBar(nextPois, progressNow, { p -> session.addStopNow(p.place.latLon, p.place.name) }, modifier = Modifier.movable("pois", tr("Επόμενα στη διαδρομή")))
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
                                        if (!btnVertical) Row(Modifier.movable("buttons", tr("Κουμπιά")), horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
                                            groupButtons()
                                        }
                                        // Ο δρόμος όπου είσαι τώρα (δίπλα στα κουμπιά, στο κενό ως την ταχύτητα).
                                        val here = if (display.showStreetName) streetHere ?: st?.let { session.route?.streetAt(it.progressM) } else null
                                        if (here != null) CurrentStreetPill(here, Modifier.weight(1f, fill = false).movable("streetName", tr("Δρόμος όπου είσαι")))
                                    }
                                    // Τέρμα κάτω αριστερά: ηχείο, και δίπλα του άφιξη/χρόνος/απόσταση (το ✕ είναι πάνω από την ταχύτητα).
                                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                                        RideIconButton(
                                            ImageVector.vectorResource(if (session.muted) R.drawable.ic_voice_off else R.drawable.ic_voice),
                                            if (session.muted) tr("Άνοιγμα φωνής") else tr("Σίγαση φωνής"),
                                            session::toggleMute,
                                            kind = if (session.muted) ButtonKind.SECONDARY else ButtonKind.PRIMARY,
                                            size = sizes.smallButton,
                                            modifier = Modifier.movable("mute", tr("Φωνή (σίγαση)")),
                                        )
                                        if (st != null) TripBar(st, Modifier.weight(1f).movable("trip", tr("Άφιξη, χρόνος, απόσταση")).height(sizes.smallButton), compact = true, delayS = tripDelayS, narrow = true, doneBeforeM = session.tripDoneM)
                                    }
                                }
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                                if (btnVertical) Column(Modifier.movable("buttons", tr("Κουμπιά")), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                                    groupButtons()
                                } else if (!session.navigating) Row(Modifier.movable("buttons", tr("Κουμπιά")), horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
                                    groupButtons()
                                }
                                if (session.navigating) RideIconButton(Icons.Filled.Close, tr("Τέλος πλοήγησης"), session::stop, Modifier.movable("close", tr("Τέλος πλοήγησης")), kind = ButtonKind.STOP, size = sizes.smallButton, themeName = "close")
                                Box(Modifier.onSizeChanged { gaugesPx = it.height }.movable("speed", tr("Ταχύτητα και πυξίδα"))) { gauges() }
                            }
                        }
                    }
                }
            }
        }

        if (!pip) {
            val edge = when {
                display.edgeWarnings && display.overspeedGlow && overspeed -> EdgeAlert.OVERSPEED
                display.flagOver120 && speedNow > 120f -> EdgeAlert.CHECKERED
                display.edgeWarnings && (hazardAlert?.second ?: 1e9) < 300 -> EdgeAlert.HAZARD
                display.edgeWarnings && (cameraAlert?.second ?: 1e9) < 200 -> EdgeAlert.CAMERA
                else -> null
            }
            EdgeGlow(edge)
            // Πιο γρήγορη διαδρομή λόγω κίνησης: πρόταση, ποτέ αυτόματη αλλαγή.
            session.fasterOffer?.let { (_, gainS) ->
                Box(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = Space.md), contentAlignment = androidx.compose.ui.BiasAlignment(0f, -0.1f)) {
                    androidx.compose.material3.Surface(
                        shape = RoundedCornerShape(Radius.lg),
                        color = LocalAppColors.current.base.surface,
                        border = BorderStroke(1.dp, LocalAppColors.current.outline),
                        shadowElevation = 6.dp,
                    ) {
                        Row(Modifier.padding(start = Space.md, end = Space.xs, top = Space.xs, bottom = Space.xs), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                            Text(trf("Λιγότερη κίνηση: −{0}′", (gainS / 60).roundToInt()), style = MotoType.body.copy(fontWeight = FontWeight.SemiBold), color = LocalAppColors.current.base.success)
                            TextChoice(tr("Πάρ' την"), selected = true, onClick = { session.acceptFasterOffer() })
                            TextChoice("✕", selected = false, onClick = { session.declineFasterOffer() })
                        }
                    }
                }
            }
            Box(
                Modifier.fillMaxSize().safeDrawingPadding().padding(top = 64.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    // Αποτελέσματα στον χάρτη: μόνο ένα ✕ για να κλείσουν.
                    if (browse != null) {
                        androidx.compose.material3.Surface(
                            onClick = { browse = null },
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = LocalAppColors.current.base.surface,
                            border = BorderStroke(1.dp, LocalAppColors.current.outline),
                            shadowElevation = 4.dp,
                            modifier = Modifier.size(48.dp).semantics { contentDescription = tr("Κλείσιμο αποτελεσμάτων") },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Close, contentDescription = null, tint = LocalAppColors.current.base.text, modifier = Modifier.size(24.dp))
                            }
                        }
                    }
                    RecPill(session)
                    noGoToDelete?.let { ng ->
                        androidx.compose.material3.Surface(
                            shape = RoundedCornerShape(Radius.lg),
                            color = LocalAppColors.current.base.surface,
                            border = BorderStroke(1.dp, LocalAppColors.current.outline),
                        ) {
                            Row(Modifier.padding(horizontal = Space.md, vertical = Space.xs), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                                Text(tr("Σβήσιμο περιοχής αποφυγής;"), style = MotoType.label, color = LocalAppColors.current.base.text)
                                TextChoice(tr("Ναι"), selected = true, onClick = { app.motonav.routing.NoGoAreas.remove(ng); noGoToDelete = null })
                                TextChoice(tr("Όχι"), selected = false, onClick = { noGoToDelete = null })
                            }
                        }
                    }
                    if (!session.navigating) UpdatePill()
                }
            }
            // «Αποθήκευση διαδρομής;»: μαζεμένη, αριστερά στη μέση της οθόνης (όχι πάνω στην ταμπέλα/στα κουμπιά πάνω).
            if (!session.navigating && session.savePrompt != null && !pip) {
                Box(
                    Modifier.fillMaxSize().safeDrawingPadding().padding(start = Space.md),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    SaveRoutePrompt(session, Modifier.width(220.dp))
                }
            }
            // Οι χάρτες MapTiler θέλουν ορατή αναφορά (όρος της δωρεάν χρήσης).
            if (!ownStyle && !pip) {
                Box(Modifier.fillMaxSize().safeDrawingPadding().padding(start = 6.dp, bottom = 2.dp), contentAlignment = Alignment.BottomStart) {
                    Text("© MapTiler © OpenStreetMap", style = TextStyle(fontSize = 9.sp), color = Color.White.copy(alpha = 0.75f),
                        modifier = Modifier.background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(3.dp)).padding(horizontal = 3.dp))
                }
            }
            // Στον χάρτη με κατηγορία (π.χ. Φαγητό): slider ακτίνας κάτω στη μέση.
            if (radiusOn && browse != null && !showSearch && session.destination == null) {
                Box(Modifier.fillMaxSize().safeDrawingPadding().padding(bottom = Space.lg), contentAlignment = Alignment.BottomCenter) {
                    RadiusSlider(Modifier.widthIn(max = 240.dp))
                }
            }
            // Λωρίδα επιτάχυνσης στη δεξιά άκρη, ανάμεσα στα κουμπιά πάνω και στην ταχύτητα κάτω.
            if (display.showGMeter && !(!session.navigating && session.destination != null)) {
                val dens = LocalDensity.current
                // Σταθερή «άγκυρα» πάνω δεξιά. Μέχρι να τη μετακινήσεις, μπαίνει μόνη της στη μέση του κενού ανάμεσα
                // στα κουμπιά πάνω και κάτω. Μόλις τη σύρεις, η θέση κλειδώνει (ίδια απόσταση από πάνω σε κάθε άνοιγμα).
                androidx.compose.foundation.layout.BoxWithConstraints(
                    Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.navigationBars))
                        .padding(Space.xs),
                    contentAlignment = Alignment.TopEnd,
                ) {
                    val gPlace = LayoutPrefs.get("g", landscape)
                    val topPad = with(dens) { rightTopPx.toDp() } + Space.md
                    val bottomPad = with(dens) { rightBottomPx.toDp() } + Space.md
                    val gap = (maxHeight - topPad - bottomPad).coerceAtLeast(0.dp)
                    // Όρθιο: από προεπιλογή δίπλα στα κουμπιά, με το κάτω άκρο ακριβώς πάνω από την πυξίδα.
                    val besideButtons = !landscape && gaugesPx > 0
                    val gH = if (gPlace.pinned || besideButtons) minOf(200.dp, maxHeight) else gap.coerceIn(minOf(160.dp, maxHeight), minOf(200.dp, maxHeight))
                    val autoDy = if (besideButtons) (maxHeight - with(dens) { gaugesPx.toDp() } - Space.sm - gH).value.coerceAtLeast(0f)
                    else (topPad + (gap - gH) / 2).value.coerceAtLeast(0f)
                    val yMax = (maxHeight - gH).value.coerceAtLeast(0f)
                    GBar(
                        instruments, resetG, if (landscape) sizes.speedBox * 1.15f else sizes.smallButton,
                        Modifier
                            .movable(
                                "g", tr("Επιτάχυνση g"), yRange = 0f..yMax, parts = gBarParts(!landscape, LocalDensity.current.density), autoDy = autoDy,
                                // Όρθιο: αριστερά από τη στήλη των κουμπιών (κουμπί + κενό), όχι πάνω της.
                                autoDx = if (besideButtons) -(sizes.smallButton + Space.sm).value else null,
                            )
                            .height(gH),
                        portrait = !landscape,
                    )
                }
            }
            // Κουμπιά zoom ＋ / − (για γάντια / off-road): δεξιά στη μέση, αριστερά από τη λωρίδα g.
            // Όχι στην προεπισκόπηση διαδρομής στο όρθιο (η κάρτα «Ξεκίνα» πιάνει όλο το κάτω μέρος).
            // Στο πλάγιο η κάρτα είναι αριστερά, οπότε τα zoom μένουν δεξιά.
            if (display.zoomButtons && !pip && !(!landscape && !session.navigating && session.destination != null)) {
                val dens = LocalDensity.current
                val gW = if (display.showGMeter && !(!session.navigating && session.destination != null)) {
                    gBarWidth(!landscape) + Space.sm
                } else 0.dp
                androidx.compose.foundation.layout.BoxWithConstraints(
                    Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.navigationBars))
                        .padding(Space.xs)
                        .padding(
                            top = with(dens) { rightTopPx.toDp() } + Space.md,
                            bottom = with(dens) { rightBottomPx.toDp() } + Space.md,
                            end = gW,
                        ),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    // Αρχική θέση: δεξιά, στη μέση του κενού ανάμεσα στα πάνω και στα κάτω στοιχεία.
                    // Μετακίνηση: ελεύθερα σε όλη την οθόνη (μόνο να μη βγαίνουν έξω).
                    val free = ((maxHeight - sizes.smallButton * 2 - Space.sm) / 2).value.coerceAtLeast(0f)
                    val topPad = (with(dens) { rightTopPx.toDp() } + Space.md).value
                    val bottomPad = (with(dens) { rightBottomPx.toDp() } + Space.md).value
                    val left = (maxWidth - sizes.smallButton).value.coerceAtLeast(0f)
                    Column(
                        Modifier.movable("zoom", tr("Κουμπιά zoom"), yRange = -(free + topPad)..(free + bottomPad), xRange = -left..gW.value),
                        verticalArrangement = Arrangement.spacedBy(Space.sm),
                    ) {
                        RideIconButton(Icons.Filled.Add, tr("Μεγέθυνση"), { map?.animateCamera(CameraUpdateFactory.zoomBy(1.0), 250) }, size = sizes.smallButton, themeName = "zoomIn")
                        RideIconButton(ImageVector.vectorResource(R.drawable.ic_zoom_out), tr("Σμίκρυνση"), { map?.animateCamera(CameraUpdateFactory.zoomBy(-1.0), 250) }, size = sizes.smallButton, themeName = "zoomOut")
                    }
                }
            }
            // Pill μουσικής (Spotify κ.λπ.) πάνω πάνω στο κέντρο.
            if (!landscape) MediaPill()
            // Αλλαγή διάταξης: η μπάρα με μέγεθος/απόκρυψη/τέλος, στη μέση της οθόνης.
            if (LayoutPrefs.editing && !pip) Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = if (layoutBarAtTop()) Alignment.TopCenter else Alignment.BottomCenter) { LayoutEditBar() }
            MediaHandle()
        }
        if (reportOpen && !pip) GlassSheet { ReportSheet(
            onPick = report,
            onClose = { reportOpen = false },
            onCamera = { markCamera(); reportOpen = false },
            onRoadClosed = if (session.navigating && !session.followingTrack) ({ session.roadClosedAhead(); reportOpen = false }) else null,
            onReroute = if (session.navigating) ({ session.rerouteNow(); reportOpen = false }) else null,
        ) }
        BackHandler(enabled = reportOpen) { reportOpen = false }
        val themeNow by repo.theme.collectAsState(app.motonav.ui.theme.ThemeSettings())
        if (appsOpen && !pip) GlassSheet { AppsPanel(landscape, onClose = { appsOpen = false }) }
        BackHandler(enabled = appsOpen) { appsOpen = false }
        if (quickOpen && !pip) GlassSheet { QuickActionsPanel(
            themeMode = themeNow.mode,
            onTheme = { mode -> scope.launch { repo.save(themeNow.copy(mode = mode)) } },
            onToggleNorth = { toggleNorth() },
            landscape = landscape,
            display = display,
            onDisplayChange = { d -> scope.launch { repo.saveDisplay(d) } },
            recording = session.recording,
            recordingPaused = session.recordingPaused,
            muted = session.muted,
            onRecord = { if (!session.recording) session.startRecording() else session.togglePause() },
            onMute = session::toggleMute,
            onHazard = { quickOpen = false; reportOpen = true },
            onMapReport = { quickOpen = false; mapReportOpen = true },
            onSaveHere = {
                val l = gps.value.location ?: gps.value.lastKnown
                if (l == null) {
                    android.widget.Toast.makeText(context, tr("Χρειάζεται στίγμα GPS."), android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    val name = tr("Θέση ") + java.text.SimpleDateFormat("d/M HH:mm", java.util.Locale("el", "GR")).format(java.util.Date())
                    scope.launch { repo.saveFavorite(app.motonav.search.Place(name, "", l.latitude, l.longitude, "saved")) }
                    android.widget.Toast.makeText(context, trf("Αποθηκεύτηκε στα Αγαπημένα: {0}", name), android.widget.Toast.LENGTH_SHORT).show()
                }
            },
            onShareHere = {
                val l = gps.value.location ?: gps.value.lastKnown
                if (l == null) {
                    android.widget.Toast.makeText(context, tr("Χρειάζεται στίγμα GPS."), android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    val link = String.format(java.util.Locale.US, "https://maps.google.com/?q=%.6f,%.6f", l.latitude, l.longitude)
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(android.content.Intent.EXTRA_TEXT, trf("Είμαι εδώ: {0}", link))
                    runCatching { context.startActivity(android.content.Intent.createChooser(send, tr("Κοινοποίηση θέσης")).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            },
            onClose = { quickOpen = false },
        ) }
        BackHandler(enabled = quickOpen) { quickOpen = false }
        if (MapOptionsUi.open && !pip) {
            val themeOpt by repo.theme.collectAsState(app.motonav.ui.theme.ThemeSettings())
            GlassSheet {
                MapOptionsSheet(
                    display = display,
                    onDisplayChange = { d -> scope.launch { repo.saveDisplay(d) } },
                    themeMode = themeOpt.mode,
                    onTheme = { mode -> scope.launch { repo.save(themeOpt.copy(mode = mode)) } },
                    here = (gps.value.location ?: gps.value.lastKnown)?.let { LatLon(it.latitude, it.longitude) },
                    dark = c.map.isDark,
                    ownDark = STYLE_DARK,
                    ownLight = STYLE_LIGHT,
                    landscape = landscape,
                    onClose = { MapOptionsUi.open = false },
                )
            }
            BackHandler { MapOptionsUi.open = false }
        }
        if (QuickSwitchesUi.open && !pip) {
            GlassSheet {
                QuickSwitchesSheet(
                    display = display,
                    onDisplayChange = { d -> scope.launch { repo.saveDisplay(d) } },
                    muted = session.muted,
                    onMute = session::toggleMute,
                    landscape = landscape,
                    onClose = { QuickSwitchesUi.open = false },
                )
            }
            BackHandler { QuickSwitchesUi.open = false }
        }
        LaunchedEffect(style, tappedPoi) { style?.let { runCatching { PoiTap.highlight(it, tappedPoi, density) } } }
        LaunchedEffect(autoStart, session.route, session.planning, session.error) {
            if (!autoStart) return@LaunchedEffect
            if (session.error != null) { autoStart = false; return@LaunchedEffect }
            if (session.route != null && !session.planning && !session.navigating) { autoStart = false; session.start() }
        }
        tappedPoi?.let { poi ->
            if (!pip && !quickOpen && !showSearch) GlassSheet { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                PoiCard(
                    poi = poi,
                    here = (gps.value.location ?: gps.value.lastKnown)?.let { LatLon(it.latitude, it.longitude) },
                    navigating = session.navigating,
                    onDirections = { tappedPoi = null; session.pick(poi.latLon, poi.name) },
                    onAddStop = { tappedPoi = null; session.addStopNow(poi.latLon, poi.name) },
                    onNewRoute = {
                        tappedPoi = null
                        session.stop()
                        session.pick(poi.latLon, poi.name)
                        autoStart = true
                    },
                    onSave = {
                        scope.launch { repo.saveFavorite(app.motonav.search.Place(poi.name, "", poi.latLon.lat, poi.latLon.lon, "saved")) }
                        android.widget.Toast.makeText(context, trf("Αποθηκεύτηκε στα Αγαπημένα: {0}", poi.name), android.widget.Toast.LENGTH_SHORT).show()
                    },
                    onClose = { tappedPoi = null },
                    modifier = Modifier.widthIn(max = 560.dp).navigationBarsPadding(),
                )
            } }
            BackHandler { tappedPoi = null }
        }
        if (mapReportOpen && !pip) {
            val l = gps.value.location ?: gps.value.lastKnown
            GlassSheet { MapReportSheet(l?.latitude, l?.longitude, onClose = { mapReportOpen = false }) }
        }
        BackHandler(enabled = mapReportOpen) { mapReportOpen = false }

        // Γυαλί: η αναζήτηση έχει δικό της θόλωμα, που σκεπάζει και τα κουμπιά του χάρτη από κάτω (όχι μόνο τον χάρτη).
        if (showSearch && !pip) Box(Modifier.fillMaxSize().then(with(app.motonav.ui.theme.Glass) { Modifier.glassHost(drawMap = false, level = 1) })) {
          androidx.compose.runtime.CompositionLocalProvider(app.motonav.ui.theme.Glass.LocalLevel provides 1) {
            SearchScreen(
                onOpenOffline = { showSearch = false; onOpenOffline() },
                near = (gps.value.location ?: gps.value.lastKnown)?.let { LatLon(it.latitude, it.longitude) },
                speedKmh = gps.value.speedKmh,
                recents = recents,
                tomtomKey = display.tomtomKey,
                autoKeyboard = display.searchKeyboard,
                onMapResults = { categoryPins = it },
                onBrowseMap = { label, places -> browse = label to places; showSearch = false },
                onCategoryList = { catListOpen = it },
                onPick = { place ->
                    showSearch = false
                    scope.launch { repo.addRecent(place) }
                    session.pick(place.latLon, place.name)
                },
                onBack = { showSearch = false },
                home = homePlace,
                work = workPlace,
                favorites = favorites,
                onSetHome = { scope.launch { repo.setHome(it) } },
                onSetWork = { scope.launch { repo.setWork(it) } },
                onClearHome = { scope.launch { repo.clearHome() } },
                onClearWork = { scope.launch { repo.clearWork() } },
                shortcuts = shortcuts,
                onAddShortcut = { scope.launch { repo.addShortcut(it) } },
                onRemoveShortcut = { scope.launch { repo.removeShortcut(it) } },
                onClearHistory = { session.clearHistory() },
                onClearRecents = { scope.launch { repo.clearRecents() } },
                onToggleFavorite = { scope.launch { repo.toggleFavorite(it) } },
                stopMode = session.addingStop,
                onLoop = { hours ->
                    showSearch = false
                    session.planLoop(hours)
                },
                savedRoutes = app.motonav.trips.SavedRoutes.list,
                onFollowSaved = { r ->
                    showSearch = false
                    val pts = app.motonav.trips.SavedRoutes.points(context, r.id)
                    if (pts.size >= 2) session.followTrack(pts, r.name)
                },
                history = session.history,
                onReplay = { h ->
                    showSearch = false
                    session.replay(h)
                },
            )
          }
        }
        BackHandler(enabled = showSearch) { showSearch = false }
    }
}

// ---------------------------------------------------------------- περιεχόμενο

@Composable
private fun TopContent(
    session: NavSession,
    gps: GpsState,
    hasLocation: Boolean,
    requestLocation: () -> Unit,
    cameraAlert: Pair<SpeedCamera, Double>? = null,
    cameraMarkedAt: Long = 0L,
    trackShown: Boolean = false,
    onClearTrack: () -> Unit = {},
    confirmDelete: Boolean = false,
    onDeleteCamera: () -> Unit = {},
    onAskDelete: (String) -> Unit = {},
    onFollowTrack: () -> Unit = {},
    turnOnGps: () -> Unit = {},
    friendPill: String? = null,
    onFriendPill: () -> Unit = {},
    recording: Boolean = false,
    roadColors: Boolean = true,
    spotsLoading: Boolean = false,
) {
    if (spotsLoading) StatusPill(tr("Φορτώνω θέες, νερά, μαγαζιά μηχανών… (μισό λεπτό την πρώτη φορά)"))
    if (recording) StatusPill(if (GroupLink.voxMode) tr("● Σε ακούνε…") else tr("● Μιλάς… άφησε το κουμπί για αποστολή"))
    GroupLink.speaking?.let { StatusPill(trf("🔊 {0} μιλάει", it)) }
    friendPill?.let { StatusPill(it, onClick = onFriendPill) }
    val st = session.state
    if (session.addingStop) StatusPill(tr("Διάλεξε στάση: πάτα παρατεταμένα στον χάρτη ή ψάξε. Πάτα εδώ για άκυρο."), onClick = { session.addingStop = false })
    if (trackShown) {
        StatusPill(tr("Διαδρομή από αρχείο (γαλάζια). Πάτα εδώ για να κλείσει."), onClick = onClearTrack)
        if (!session.navigating) StatusPill(tr("Ακολούθησε αυτή τη διαδρομή"), onClick = onFollowTrack)
    }
    // Οδηγία, λωρίδες και κάμερα σε στήλη: η κίτρινη ταμπέλα της κάμερας κάτω από την οδηγία, όχι πάνω της.
    if ((session.navigating && st != null) || cameraAlert != null) Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        if (session.navigating && st != null) {
            ManeuverPanel(st, session.rerouting, if (roadColors) signColorFor(session.route, st) else null)
            if (!session.rerouting) session.route?.lanesAt(st.progressM)?.let { LaneBar(it) }
        }
        if (cameraAlert != null) {
            // Τέρμα αριστερά, στη στοίχιση των άλλων καρτών.
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                val cam = cameraAlert.first
                CameraBar(
                    cameraAlert.second, cam.maxspeed, gps.speedKmh,
                    if (cam.source == "mine") tr("Δική σου κάμερα") else cam.title,
                    onClick = if (cam.source == "mine") ({ onAskDelete(cam.id) }) else null,
                )
            }
        }
    }
    if (app.motonav.ui.theme.Glass.meter) StatusPill(app.motonav.ui.theme.Glass.meterText.ifBlank { tr("Μετράω καρέ…") })
    if (confirmDelete) StatusPill(tr("Δική σου κάμερα. Πάτα εδώ για να σβηστεί."), onClick = onDeleteCamera)
    if (cameraMarkedAt > 0 && SystemClock.elapsedRealtime() - cameraMarkedAt < 4_000) {
        StatusPill(tr("Η κάμερα σημειώθηκε εδώ."))
    }
    when {
        !hasLocation -> StatusPill(tr("Χρειάζομαι την τοποθεσία σου. Πάτα εδώ."), onClick = requestLocation)
        !gps.enabled -> StatusPill(tr("Το GPS είναι κλειστό. Πάτα εδώ να ανοίξει."), onClick = turnOnGps)
        gps.location == null -> StatusPill(tr("Ψάχνω σήμα GPS…"))
        session.arrived -> StatusPill(tr("Έφτασες! Η διαδρομή αποθηκεύτηκε."))
    }
    if (session.navigating && session.greekVoiceMissing) {
        StatusPill(tr("Λείπει η ελληνική φωνή: Ρυθμίσεις → Κείμενο σε ομιλία."))
    }
}

/** Λωρίδες πριν τη στροφή: η σωστή με το χρώμα του θέματος, οι άλλες γκρι. */
@Composable
private fun LaneBar(lanes: List<Lane>) {
    val c = LocalAppColors.current
    Surface(shape = RoundedCornerShape(Radius.md), color = c.base.surface, border = BorderStroke(1.dp, c.outline), modifier = with(app.motonav.ui.theme.Glass) { Modifier.liquid(Radius.md) }) {
        Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            lanes.take(7).forEach { lane ->
                val on = lane.follow != null
                Box(
                    Modifier
                        .size(34.dp)
                        .background(if (on) c.accent.copy(alpha = 0.2f) else Color.Transparent, RoundedCornerShape(Radius.sm)),
                    contentAlignment = Alignment.Center,
                ) {
                    ManeuverIcon(laneTurn(lane.follow ?: lane.directions.firstOrNull().orEmpty()), if (on) c.accent else c.base.textMuted, Modifier.size(26.dp))
                }
            }
        }
    }
}

private fun laneTurn(direction: String): Turn = when (direction) {
    "SLIGHT_RIGHT" -> Turn.SLIGHT_RIGHT
    "RIGHT" -> Turn.RIGHT
    "SHARP_RIGHT" -> Turn.SHARP_RIGHT
    "SLIGHT_LEFT" -> Turn.SLIGHT_LEFT
    "LEFT" -> Turn.LEFT
    "SHARP_LEFT" -> Turn.SHARP_LEFT
    "RIGHT_U_TURN", "LEFT_U_TURN" -> Turn.UTURN
    else -> Turn.STRAIGHT
}

/** Στο μικρό παράθυρο: μόνο η επόμενη στροφή και η απόσταση. */
@Composable
private fun PipOverlay(s: NavState?, rerouting: Boolean) {
    val c = LocalAppColors.current
    val m = s?.next ?: return
    Box(Modifier.fillMaxSize().padding(6.dp), contentAlignment = Alignment.TopStart) {
        Surface(shape = RoundedCornerShape(Radius.sm), color = c.base.surface, border = BorderStroke(1.dp, c.outline)) {
            Row(Modifier.padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (rerouting) {
                    Text(tr("Νέα διαδρομή…"), style = MotoType.label, color = c.base.text)
                } else {
                    ManeuverIcon(m.turn, c.accent, Modifier.size(26.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(formatShortDistance(s.distToNextM), style = MotoType.title.copy(fontSize = 16.sp, lineHeight = 18.sp), color = c.base.text)
                }
            }
        }
    }
}

/** Χρώματα ταμπέλας (από τα δείγματα που έστειλες). */
object SignColors {
    val MOTORWAY = Color(0xFF24A046)   // πράσινο: αυτοκινητόδρομος (όπως οι πινακίδες στην Ελλάδα)
    val MAIN = Color(0xFF377DF6)       // γαλάζιο: εθνική / κύρια οδός
    /** Η λωρίδα «Έπειτα…» κάτω από τη γαλάζια ταμπέλα. */
    val MAIN_STRIP = Color(0xFF316BCE)
    val DIRT = Color(0xFFF58142)       // πορτοκαλί: χωματόδρομος
    val ARRIVE = Color(0xFF66023C)     // μπορντό: τελευταία στροφή πριν τον προορισμό / άφιξη
}

/**
 * Το χρώμα της ταμπέλας: ο δρόμος όπου βγαίνεις στην επόμενη στροφή (30 m μετά από αυτήν).
 * Μπορντό όταν η επόμενη κίνηση είναι η άφιξη ή η τελευταία πριν από αυτήν. null = κανονική ταμπέλα.
 */
fun signColorFor(route: Route?, s: NavState): Color? {
    val m = s.next ?: return null
    if (route == null) return null
    if (m.turn == Turn.ARRIVE || s.then?.turn == Turn.ARRIVE) return SignColors.ARRIVE
    return when (route.roadKindAt(m.atMeters + 30.0)) {
        app.motonav.routing.RoadKind.MOTORWAY -> SignColors.MOTORWAY
        app.motonav.routing.RoadKind.MAIN -> SignColors.MAIN
        app.motonav.routing.RoadKind.DIRT -> SignColors.DIRT
        app.motonav.routing.RoadKind.OTHER -> null
    }
}

/** Η λωρίδα «Έπειτα…» κάτω από την ταμπέλα: το ίδιο χρώμα, λίγο πιο σκούρο (στη μαύρη ταμπέλα λίγο πιο ανοιχτό). */
private fun stripColorFor(sign: Color, dark: Boolean): Color =
    if (!dark && sign == SignColors.MAIN) SignColors.MAIN_STRIP
    else if (dark) Color(minOf(1f, sign.red + 0.06f), minOf(1f, sign.green + 0.06f), minOf(1f, sign.blue + 0.07f), sign.alpha)
    else Color(sign.red * 0.86f, sign.green * 0.86f, sign.blue * 0.86f, sign.alpha)

@Composable
private fun ManeuverPanel(s: NavState, rerouting: Boolean, signColor: Color? = null) {
    val base = LocalAppColors.current
    // Χρωματιστή ταμπέλα: λευκά γράμματα και βελάκι πάνω στο χρώμα του δρόμου.
    // Κανονικά μαύρη (το χρώμα του θέματος). Σε μεγαλύτερο δρόμο παίρνει το χρώμα του (αυτοκινητόδρομος, εθνική, χώμα, άφιξη).
    val c = if (signColor == null || rerouting) base else base.copy(
        // Γυαλί: η ταμπέλα κρατάει σχεδόν όλο το χρώμα της (έντονη), με λίγο θόλωμα από πίσω.
        base = base.base.copy(surface = if (base.glass) signColor.copy(alpha = 0.9f) else signColor, text = Color.White, textMuted = Color.White.copy(alpha = 0.85f)),
        accent = Color.White,
        outline = Color.White.copy(alpha = 0.55f),
    )
    val sizes = LocalSizes.current
    // Μεγαλώνει όσο πλησιάζεις τη στροφή: 100% πάνω από 300 m, έως 135% πάνω της.
    val target = if (rerouting || s.next == null) 1f else (1f + 0.35f * (1f - (s.distToNextM / 300.0).toFloat().coerceIn(0f, 1f)))
    val grow by animateFloatAsState(target, animationSpec = tween(600), label = "grow")
    val bigText = sizes.maneuverText.copy(
        fontSize = sizes.maneuverText.fontSize * grow,
        lineHeight = sizes.maneuverText.lineHeight * grow,
    )
    // Όσο φαρδιά χρειάζεται το κείμενο (όχι όλη την οθόνη), αριστερά. Μεγαλώνει μόνο αν χρειαστεί.
    // Χωρίς περίγραμμα, στρογγυλές γωνίες, και από κάτω πιο σκούρα λωρίδα «Έπειτα μετά από …».
    val colored = signColor != null && !rerouting
    Surface(
        shape = RoundedCornerShape(Radius.lg),
        color = c.base.surface,
        border = if (base.glass) BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)) else null,
        // Χωρίς liquid στην ταμπέλα: η διάθλαση στην άκρη έδειχνε σαν σκιά.
        modifier = Modifier.wrapContentWidth(Alignment.Start),
    ) {
      Column(Modifier.width(androidx.compose.foundation.layout.IntrinsicSize.Max)) {
        Row(
            modifier = Modifier
                .padding(start = sizes.panelPadding, top = sizes.panelPadding, bottom = sizes.panelPadding, end = sizes.panelPadding + Space.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val m = s.next
            if (rerouting || m == null) {
                Text(tr("Νέα διαδρομή…"), style = MotoType.title, color = c.base.text)
            } else {
                // Το βελάκι πιάνει όλο το ύψος της καρτέλας: μετράμε πόσο ψηλά είναι τα κείμενα δίπλα του.
                val density = androidx.compose.ui.platform.LocalDensity.current
                var textH by remember { mutableStateOf(0) }
                // Με όριο: αλλιώς στο οριζόντιο (στενή στήλη 300 dp) το μεγάλο βελάκι στένευε το κείμενο, το κείμενο
                // έσπαγε σε περισσότερες γραμμές και ψήλωνε, το βελάκι μεγάλωνε ξανά… ώσπου το κείμενο εξαφανιζόταν.
                val iconSize = maxOf(sizes.maneuverIcon * grow, with(density) { textH.toDp() })
                    .coerceAtMost(sizes.maneuverIcon * grow * 1.5f)
                ManeuverIcon(m.turn, c.accent, Modifier.size(iconSize))
                Spacer(Modifier.width(Space.md))
                Column(Modifier.onSizeChanged { textH = it.height }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(formatShortDistance(s.distToNextM), style = bigText.copy(fontWeight = FontWeight.Bold), color = c.base.text, maxLines = 1, softWrap = false)
                        m.control?.let { ctl ->
                            Spacer(Modifier.width(Space.sm))
                            TrafficControlBadge(ctl, Modifier.size(34.dp * grow))
                        }
                    }
                    Text(
                        Phrases.capitalized(Phrases.action(m)),
                        style = MotoType.body.copy(fontSize = MotoType.body.fontSize * grow, lineHeight = MotoType.body.lineHeight * grow),
                        color = c.base.text,
                    )
                    // Όνομα δρόμου ή έξοδος, όταν το ξέρουμε.
                    // Ο δρόμος όπου θα μπεις (ή η έξοδος): έντονα, για να φαίνεται με μια ματιά.
                    Phrases.road(m)?.let {
                        Text(
                            it,
                            style = MotoType.title.copy(fontSize = 19.sp * grow, lineHeight = 23.sp * grow, fontWeight = FontWeight.Bold),
                            color = c.accent, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 300.dp),
                        )
                    }
                }
            }
        }
        // «Έπειτα μετά από 2,8 km ↑»: η κίνηση μετά την επόμενη.
        val nx = s.next
        val af = s.after
        if (!rerouting && nx != null && af != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(stripColorFor(c.base.surface, dark = !colored))
                    .padding(horizontal = sizes.panelPadding + Space.xs, vertical = Space.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    trf("Έπειτα μετά από {0}", formatShortDistance(af.atMeters - nx.atMeters)),
                    // Δεύτερη οδηγία: πιο ήπια από την κύρια (λιγότερο έντονη, γκρι), για να μη «συναγωνίζεται».
                    style = MotoType.title.copy(fontSize = 17.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
                    color = c.base.textMuted,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(Space.sm))
                ManeuverIcon(af.turn, c.accent, Modifier.size(24.dp))
            }
        }
      }
    }
}

/** Χρώμα του χρόνου: πράσινο χωρίς κίνηση, πορτοκαλί με λίγη, κόκκινο με πολλή. */
object TimeColors {
    val FREE = Color(0xFF5FB12E)
    val SLOW = Color(0xFFF5A623)
    val JAM = Color(0xFFE5483B)
    val TRACK = Color(0xFF353541)
    val DONE = Color(0xFFBDBDBD)

    /** delayS: καθυστέρηση από κίνηση στον χρόνο που μένει. */
    fun of(delayS: Double, remainingS: Double): Color = when {
        delayS < 120 -> FREE
        delayS < 600 && delayS < remainingS * 0.25 -> SLOW
        else -> JAM
    }
}

@Composable
private fun TripBar(s: NavState, modifier: Modifier = Modifier, compact: Boolean = false, delayS: Double = 0.0, narrow: Boolean = false, doneBeforeM: Double = 0.0) {
    val c = LocalAppColors.current
    Surface(shape = RoundedCornerShape(Radius.md), color = c.base.surface, border = BorderStroke(1.dp, c.outline), modifier = modifier.then(with(app.motonav.ui.theme.Glass) { Modifier.liquid(Radius.md) })) {
        // Νούμερα και μπάρα μαζί, κεντραρισμένα στο ύψος και στο πλάτος του πινακακιού.
        Column(
            Modifier.fillMaxWidth().then(if (compact) Modifier.fillMaxHeight() else Modifier.padding(vertical = Space.sm)),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Space.xs),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val eta = LocalTime.now().plusSeconds(s.remainingS.toLong()).format(DateTimeFormatter.ofPattern("HH:mm"))
                val time = if (compact) formatDurationShort(s.remainingS) else formatDuration(s.remainingS)
                // Χωρίς λέξεις: μεγαλύτερα νούμερα. Η άφιξη έχει μικρή σημαία μπροστά.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(ImageVector.vectorResource(R.drawable.ic_flag), contentDescription = tr("Άφιξη"), tint = c.base.textMuted, modifier = Modifier.size(if (narrow) 14.dp else 16.dp))
                    Spacer(Modifier.width(3.dp))
                    Stat(eta, "", compact, narrow = narrow)
                }
                Stat(time, "", compact, color = TimeColors.of(delayS, s.remainingS), big = true, narrow = narrow)
                Stat(formatKm(s.remainingM), "", compact, narrow = narrow)
            }
            // Πρόοδος της διαδρομής: γκρι ό,τι πέρασες, σκούρο ό,τι μένει, άσπρη κουκίδα με ▶ εκεί που είσαι.
            // Όλο το ταξίδι, και μετά από «νέα διαδρομή» (όχι μόνο η τρέχουσα διαδρομή).
            val done = doneBeforeM + s.progressM
            val total = done + s.remainingM
            Spacer(Modifier.height(4.dp))
            RouteProgress(if (total > 0) (done / total).toFloat() else 0f, Modifier.fillMaxWidth().height(12.dp).padding(horizontal = Space.md))
        }
    }
}

@Composable
private fun RouteProgress(fraction: Float, modifier: Modifier) {
    Canvas(modifier) {
        val h = 5.dp.toPx()
        val r = size.height / 2
        val y = size.height / 2
        val x = r + (size.width - 2 * r) * fraction.coerceIn(0f, 1f)
        drawRoundRect(TimeColors.TRACK, Offset(0f, y - h / 2), androidx.compose.ui.geometry.Size(size.width, h), androidx.compose.ui.geometry.CornerRadius(h / 2))
        drawRoundRect(TimeColors.DONE, Offset(0f, y - h / 2), androidx.compose.ui.geometry.Size(x, h), androidx.compose.ui.geometry.CornerRadius(h / 2))
        drawCircle(Color.White, r, Offset(x, y))
        // ▶ μέσα στην κουκίδα
        val a = r * 0.5f
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(x - a * 0.6f, y - a)
            lineTo(x + a, y)
            lineTo(x - a * 0.6f, y + a)
            close()
        }
        drawPath(path, Color(0xFF1B1B27))
    }
}

@Composable
private fun Stat(value: String, label: String, compact: Boolean = false, color: Color? = null, big: Boolean = false, narrow: Boolean = false) {
    val c = LocalAppColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        val size = when {
            // Όρθια οθόνη: στενή μπάρα, μικρότερα νούμερα.
            narrow && big -> 25.sp
            narrow -> 19.sp
            compact && big -> 26.sp
            compact -> 21.sp
            big -> MotoType.title.fontSize * 1.2f
            else -> MotoType.title.fontSize
        }
        Text(
            value,
            // Χωρίς τον «αέρα» της γραμματοσειράς πάνω/κάτω, για σωστό κεντράρισμα.
            style = MotoType.title.copy(
                fontSize = size,
                lineHeight = size,
                fontWeight = if (big) FontWeight.Bold else MotoType.title.fontWeight,
                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                    androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                    androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
                ),
            ),
            color = color ?: c.base.text,
            maxLines = 1,
        )
        if (label.isNotEmpty()) {
            Text(
                label,
                style = if (compact) MotoType.label.copy(fontSize = 10.sp, lineHeight = 11.sp) else MotoType.label,
                color = c.base.textMuted,
            )
        }
    }
}

@Composable
private fun DestinationCard(
    session: NavSession,
    here: Location?,
    onAddStop: () -> Unit = {},
    onSave: (String) -> Unit = {},
    spot: app.motonav.spots.Spot? = null,
    fuel: List<FuelOnRouteStop>? = null,
    fuelLoading: Boolean = false,
    fuelFailed: Boolean = false,
    elevation: ElevationProfile? = null,
    /** Λίστες σελιδοδεικτών (όνομα, χρώμα), για το ★. */
    lists: List<Pair<String, Int>> = emptyList(),
    fuelShown: Boolean = false,
    onFuelTap: () -> Unit = {},
    tankRangeKm: Int = 0,
    fuelReservePct: Int = 20,
    onFuelPlan: (List<app.motonav.fuel.FuelOnRouteStop>) -> Unit = {},
    tolls: app.motonav.tolls.Tolls.Summary? = null,
) {
    val c = LocalAppColors.current
    var tollsOpen by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val dest = session.destination ?: return
    var saveOpen by remember(dest) { mutableStateOf(false) }
    var savedAs by remember(dest) { mutableStateOf<String?>(null) }
    // Κάρτα που μαζεύει: μένουν χρόνος/χιλιόμετρα και «Ξεκίνα», για να φαίνεται ο χάρτης.
    var collapsed by remember { mutableStateOf(false) }
    var pickList by remember(dest) { mutableStateOf(false) }
    var newList by remember(dest) { mutableStateOf<String?>(null) }
    var reportOpen by remember(dest) { mutableStateOf(false) }
    var nogoOpen by remember(dest) { mutableStateOf(false) }
    var reportText by remember(dest) { mutableStateOf("") }
    var reportState by remember(dest) { mutableStateOf<String?>(null) }
    val cardScope = rememberCoroutineScope()
    // Ώρες / τηλέφωνο / site από το OpenStreetMap, για μέρη με όνομα.
    var info by remember(dest, session.destinationName) { mutableStateOf<app.motonav.search.PlaceInfo?>(null) }
    LaunchedEffect(dest, session.destinationName) {
        info = app.motonav.search.PlaceInfoLookup.lookup(dest, session.destinationName)
    }
    Box(Modifier.fillMaxWidth()) {
    // Διόδια: μικρή φυσαλίδα «+€7,90» πάνω δεξιά, έξω από την κάρτα. Πάτημα: παραθυράκι από πάνω με κάθε σταθμό.
    if (tolls != null && tolls.tolls.isNotEmpty() && !session.planning && !session.navigating) {
        TollBubble(tolls, tollsOpen, { tollsOpen = it }, Modifier.align(Alignment.TopEnd).offset(y = (-40).dp).padding(end = Space.md))
    }
    Surface(shape = RoundedCornerShape(Radius.lg), color = c.base.surface, border = BorderStroke(1.dp, c.outline), modifier = Modifier.fillMaxWidth().then(with(app.motonav.ui.theme.Glass) { Modifier.liquid(Radius.lg) })) {
        Column(Modifier.padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            // Σταθερό ύψος: στις εναλλαγές (Γρήγορη/Στροφές/…) η κάρτα δεν μικραίνει όσο υπολογίζει.
            // Κάθε κομμάτι κρατάει το μεγαλύτερο ύψος που είχε για αυτόν τον προορισμό.
            val dens = LocalDensity.current
            var infoMin by remember(session.destination) { mutableStateOf(0.dp) }
            var tankLevel by remember(session.destination) { mutableStateOf(1.0) }
            var planOpen by remember(session.destination) { mutableStateOf(false) }
            var midMin by remember(session.destination) { mutableStateOf(0.dp) }
            // Λαβή: πάτημα = μάζεμα / άνοιγμα της κάρτας.
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.sm))
                    .clickable { collapsed = !collapsed }
                    .padding(vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(width = 36.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(c.base.textMuted.copy(alpha = 0.5f)))
            }
            if (spot != null && !session.navigating && !collapsed) SpotPhotoBox(spot)
            val crow = here?.let { Geo.distance(LatLon(it.latitude, it.longitude), dest) }
            val route = session.route
            val err = session.error
            val clipboard = LocalClipboardManager.current
            var copied by remember(dest) { mutableStateOf(false) }
            val coords = String.format(Locale.US, "%.6f, %.6f", dest.lat, dest.lon)

            // Πάνω αριστερά μεγάλα: χρόνος · χιλιόμετρα. Δεξιά ★ και ＋ στάση.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                Column(Modifier.weight(1f)) {
                    when {
                        session.loopPlanning -> Text(tr("Ψάχνω κυκλική βόλτα… (έως 1–2 λεπτά)"), style = MotoType.body, color = c.base.textMuted)
                        session.planning -> Text(
                            when (session.routeType) {
                                RouteType.TWISTY -> tr("Ψάχνω δρόμο με στροφές…")
                                RouteType.DIRT -> tr("Ψάχνω χωματόδρομους…")
                                else -> tr("Υπολογίζω διαδρομή…")
                            },
                            style = MotoType.body,
                            color = c.base.textMuted,
                        )
                        route != null -> {
                            // Ο χρόνος στο χρώμα της κίνησης (πράσινο / πορτοκαλί / κόκκινο), τα χιλιόμετρα λευκά.
                            val delayNow = if (session.trafficKnown) session.trafficDelayS else route.trafficDelayS
                            val time = formatDuration(route.durationS * session.trafficFactor)
                            val km = formatKm(route.lengthM)
                            val big = MotoType.title.copy(fontSize = if (time.length + km.length > 13) 21.sp else 26.sp, lineHeight = 30.sp)
                            Text(
                                androidx.compose.ui.text.buildAnnotatedString {
                                    withStyle(androidx.compose.ui.text.SpanStyle(color = TimeColors.of(delayNow, route.durationS))) { append(time) }
                                    append(" · ")
                                    append(km)
                                },
                                style = big,
                                color = c.base.text,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        err != null -> ErrorText(err)
                        crow != null -> Text(trf("{0} σε ευθεία", formatKm(crow)), style = MotoType.body, color = c.base.textMuted)
                    }
                    // Ο προορισμός ακριβώς κάτω από τον χρόνο, δίπλα στα ★ ＋ (πιο μικρή κάρτα).
                    if (!collapsed) session.destinationName?.let { name ->
                        Text(name, style = MotoType.title.copy(fontSize = 21.sp, lineHeight = 25.sp), color = c.base.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                // Γεμάτο αστέρι = ήδη αποθηκευμένο· περίγραμμα = όχι ακόμα.
                // ★ ＋ (και από κάτω ⊘ ⚑): 48×48 dp, ίδια με τα κουμπιά τύπου διαδρομής, ίδιο κενό ανάμεσα.
                Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                RideIconButton(
                    if (savedAs != null) Icons.Filled.Star else Icons.Outlined.OutlinedStar,
                    if (savedAs != null) tr("Αποθηκευμένο") else tr("Αποθήκευση"),
                    { saveOpen = !saveOpen },
                    kind = if (saveOpen) ButtonKind.PRIMARY else ButtonKind.SECONDARY,
                    size = 48.dp,
                    themeName = "favoriteStar",
                )
                if (!session.followingTrack) RideIconButton(Icons.Filled.Add, tr("Στάση"), onAddStop, size = 48.dp)
                }
            }
            if (!collapsed) {
            // Από κάτω: ο προορισμός με λευκά, και κάτω του οι συντεταγμένες (πάτημα = αντιγραφή), κίνηση, στροφές.
            // Αριστερά (στήλη): συντεταγμένες στη δική τους γραμμή, από κάτω Εναλλακτικές · Κράτα · κίνηση (αναδιπλώνονται).
            // Δεξιά, κλειδωμένα: ⊘ ⚑ ακριβώς κάτω από τα ★ ＋.
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
                modifier = Modifier.heightIn(min = infoMin).onSizeChanged { val d = with(dens) { it.height.toDp() }; if (d > infoMin) infoMin = d },
            ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (copied) "$coords ✓" else coords,
                    style = MotoType.label,
                    color = if (copied) c.accent else c.base.textMuted,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(Radius.sm))
                        .clickable {
                            clipboard.setText(AnnotatedString(coords))
                            copied = true
                        },
                )
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (session.alternativesNone) {
                    Text(tr("⇄ καμία λογική"), style = MotoType.label, color = c.base.textMuted)
                }
                if (session.canAskAlternatives || session.alternativesLoading) {
                    CardChip(if (session.alternativesLoading) "⇄ …" else tr("⇄ Εναλλακτικές"), enabled = !session.alternativesLoading) { session.requestAlternatives() }
                }
                // «Κράτα αυτή»: αν βγεις, σε γυρνάει πάνω της αντί για νέα διαδρομή (για όσους θέλουν τη δική τους).
                // Κρατημένη: το κουμπί μένει, γεμάτο· ξαναπάτημα = ακύρωση.
                if ((!session.followingTrack || session.keptRoute) && !session.navigating && route != null && !session.planning) {
                    if (session.keptRoute) CardChip(tr("📌 Κρατημένη ✕"), selected = true) { session.unkeepRoute() }
                    else CardChip(tr("📌 Κράτα")) { session.keepRoute() }
                }
                // Κοινοποίηση του σημείου (σύνδεσμος χάρτη) σε Viber, Messenger κ.λπ.
                CardChip(tr("↗ Κοινοποίηση")) {
                    val link = String.format(java.util.Locale.US, "https://maps.google.com/?q=%.6f,%.6f", dest.lat, dest.lon)
                    val text = listOfNotNull(session.destinationName, link).joinToString("\n")
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                    runCatching { context.startActivity(Intent.createChooser(send, tr("Κοινοποίηση θέσης")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
                // Έτοιμη διαδρομή (αποθηκευμένη/GPX): ανάποδα, από το τέλος προς την αρχή.
                if (session.followingTrack && !session.keptRoute && !session.navigating) {
                    CardChip(tr("⇅ Ανάποδα")) { session.reverseTrack() }
                }
                if (route != null) {
                    val delay = if (session.trafficKnown) session.trafficDelayS else route.trafficDelayS
                    if (delay >= 60) {
                        Text(trf("+{0}′ κίνηση", (delay / 60).roundToInt()), style = MotoType.label, color = TimeColors.of(delay, route.durationS))
                    } else if (session.trafficKey.isNotBlank() && !session.trafficKnown && route.source != "TomTom") {
                        // Ο χρόνος είναι ακόμα χωρίς κίνηση (έρχεται σε λίγα δευτερόλεπτα από το TomTom).
                        Text(tr("χωρίς κίνηση"), style = MotoType.label, color = c.base.textMuted)
                    }
                    // Χωρίς υψομετρικό, οι κουκκίδες στροφών μένουν εδώ (αλλιώς πάνε στη μέση κάτω από το γράφημα).
                    if (elevation == null) Text("●".repeat(route.twistinessStars) + "○".repeat(5 - route.twistinessStars), style = MotoType.label, color = c.accent)
                }
                }
            }
                // Περιοχή αποφυγής και αναφορά: κουμπάκια ακριβώς κάτω από τα ★ και ＋ (ίδιο πλάτος).
                Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    MiniButton("⊘", tr("Περιοχή αποφυγής"), nogoOpen, icon = R.drawable.ic_block) { nogoOpen = !nogoOpen }
                    MiniButton("⚑", tr("Αναφορά"), reportOpen, icon = R.drawable.ic_flag) { reportOpen = !reportOpen; reportState = null }
                }
            }
            info?.let { inf ->
                inf.hours?.let { Text(it, style = MotoType.label, color = c.base.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    inf.phone?.let { ph ->
                        TextChoice("📞 $ph", selected = false, onClick = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:" + ph.replace(" ", "")))) }
                        })
                    }
                    inf.website?.let { w ->
                        TextChoice("🌐 Site", selected = false, onClick = {
                            val url = if (w.startsWith("http")) w else "https://$w"
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
                        })
                    }
                }
            }
            if (nogoOpen) {
                Text(
                    tr("Περιοχή αποφυγής: οι διαδρομές δεν θα περνάνε από αυτό το σημείο (π.χ. κέντρο, έργα). Σβήνεται με πάτημα πάνω της."),
                    style = MotoType.label,
                    color = c.base.textMuted,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), modifier = Modifier.fillMaxWidth()) {
                    listOf(300 to "300 m", 1000 to "1 km", 3000 to "3 km").forEach { (r, label) ->
                        TextChoice(label, selected = false, onClick = {
                            app.motonav.routing.NoGoAreas.add(dest, r)
                            session.clear()
                        }, modifier = Modifier.weight(1f))
                    }
                }
            }
            if (reportOpen) {
                Text(
                    tr("Λάθος ή κάτι λείπει στον χάρτη εδώ; Γράψ' το και πάει ως σημείωση στο OpenStreetMap (ανώνυμα). Το διορθώνουν εθελοντές."),
                    style = MotoType.label,
                    color = c.base.textMuted,
                )
                androidx.compose.material3.OutlinedTextField(
                    value = reportText,
                    onValueChange = { reportText = it.take(500) },
                    placeholder = { Text(tr("π.χ. Ο δρόμος είναι κλειστός / λείπει βενζινάδικο")) },
                    shape = RoundedCornerShape(Radius.md),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
                    TextChoice(tr("Αποστολή"), selected = true, onClick = {
                        if (reportText.isBlank() || reportState == "…") return@TextChoice
                        reportState = "…"
                        cardScope.launch {
                            val ok = app.motonav.search.OsmNotes.create(dest, reportText.trim())
                            reportState = if (ok) tr("Στάλθηκε. Ευχαριστούμε!") else tr("Δεν στάλθηκε (χωρίς internet;)")
                            if (ok) reportText = ""
                        }
                    })
                    reportState?.let { Text(it, style = MotoType.label, color = c.base.textMuted) }
                }
            }
            // Προφίλ υψομέτρου, βενζίνη, διόδια: κρατάνε τη θέση τους όσο υπολογίζεται νέα διαδρομή.
            Column(
                Modifier.fillMaxWidth().heightIn(min = midMin).onSizeChanged { val d = with(dens) { it.height.toDp() }; if (d > midMin) midMin = d },
                verticalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
            if (route != null && !session.planning) {
                elevation?.let { ElevationChart(it, null, Modifier.fillMaxWidth(), height = 40.dp, middle = route?.let { r ->
                    { Text("●".repeat(r.twistinessStars) + "○".repeat(5 - r.twistinessStars), style = MotoType.label, color = c.accent) }
                }) }
                if (!fuel.isNullOrEmpty()) {
                    val gap = FuelOnRoute.longestGap(fuel, route.lengthM)
                    val text = when {
                        fuel.isEmpty() && fuelLoading -> tr("⛽ ψάχνω βενζινάδικα στη διαδρομή…")
                        fuel.isEmpty() && fuelFailed -> tr("⛽ δεν φόρτωσαν τα βενζινάδικα (server OpenStreetMap)")
                        fuel.isEmpty() -> tr("⛽ κανένα βενζινάδικο στη διαδρομή")
                        else -> trf("⛽ {0} στη διαδρομή · πρώτο σε {1} · μεγαλύτερο κενό {2}", fuel.size, fuelKm(fuel.first().alongM), fuelKm(gap))
                    }
                    // Πάτημα: εμφάνιση/απόκρυψη των βενζινάδικων στον χάρτη.
                    Row(Modifier.fillMaxWidth().clickable(onClick = onFuelTap).padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(themedRes(R.drawable.ic_fuel), contentDescription = null, tint = c.base.textMuted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text.removePrefix("⛽ "),
                        modifier = Modifier.weight(1f),
                        style = MotoType.label.copy(fontWeight = if (fuelShown) FontWeight.Bold else MotoType.label.fontWeight),
                        color = if (gap >= 150_000 && !(fuel.isEmpty() && (fuelLoading || fuelFailed))) c.base.warning else c.base.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    }
                }
            }
            // Σχεδιασμός ανεφοδιασμού (με την αυτονομία από τις Ρυθμίσεις): πού να γεμίσεις.
            if (tankRangeKm > 0 && route != null && fuel != null && !session.planning) {
                val planRes = remember(fuel, route.lengthM, tankRangeKm, fuelReservePct, tankLevel) {
                    app.motonav.fuel.FuelPlan.plan(fuel, route.lengthM, tankRangeKm, fuelReservePct, tankLevel)
                }
                LaunchedEffect(planRes) { onFuelPlan(planRes.stops) }
                val first = planRes.stops.firstOrNull()
                val planText = when {
                    // Βενζινάδικα ακόμα φορτώνουν: όχι ψεύτικη προειδοποίηση.
                    fuelLoading && (fuel.isEmpty() || planRes.shortfallAtM != null) -> tr("Ανεφοδιασμός: ψάχνω βενζινάδικα στη διαδρομή…")
                    planRes.shortfallAtM != null && first == null -> trf("Προσοχή: χωρίς βενζίνη πριν τα {0}", fuelKm(planRes.shortfallAtM))
                    first == null -> tr("Φτάνεις χωρίς ανεφοδιασμό")
                    else -> trf("Γέμισε: {0} σε {1}", first.station.name, fuelKm(first.alongM)) + (if (planRes.stops.size > 1) trf(" · +{0} ακόμα", planRes.stops.size - 1) else "")
                }
                Row(Modifier.fillMaxWidth().clickable { planOpen = !planOpen }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    val warn = planRes.shortfallAtM != null && !fuelLoading
                    Icon(themedRes(R.drawable.ic_fuel), contentDescription = null, tint = if (warn) c.base.warning else c.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(planText, modifier = Modifier.weight(1f), style = MotoType.label.copy(fontWeight = FontWeight.SemiBold), color = if (warn) c.base.warning else c.base.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(if (planOpen) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, tint = c.base.textMuted, modifier = Modifier.size(18.dp))
                }
                if (planOpen) {
                    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                        Text(tr("Πόση βενζίνη έχεις τώρα;"), style = MotoType.label, color = c.base.textMuted)
                        val levels = listOf(1.0 to tr("Γεμάτο"), 0.75 to "¾", 0.5 to "½", 0.25 to "¼")
                        Segmented(levels.map { it.second }, levels.indexOfFirst { it.first == tankLevel }) { tankLevel = levels[it].first }
                        planRes.stops.forEachIndexed { i, st ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("${i + 1}. ${st.station.name}", style = MotoType.label, color = c.base.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(fuelKm(st.alongM), style = MotoType.label, color = c.base.textMuted)
                                TextButton(onClick = { session.addStopNow(st.station.position, st.station.name) }) { Text(tr("Στάση"), style = MotoType.label, color = c.accent) }
                            }
                        }
                        planRes.shortfallAtM?.takeIf { !fuelLoading }?.let { Text(trf("Μετά τα {0} δεν υπάρχει βενζινάδικο μέσα στην αυτονομία σου. Γέμισε πριν ή άλλαξε διαδρομή.", fuelKm(it)), style = MotoType.label, color = c.base.warning) }
                        Text(trf("Αυτονομία {0} km · περιθώριο {1}%", tankRangeKm, fuelReservePct), style = MotoType.label, color = c.base.textMuted)
                    }
                }
            }
            }
            if (saveOpen) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), modifier = Modifier.fillMaxWidth()) {
                    listOf("home" to tr("Σπίτι"), "work" to tr("Δουλειά")).forEach { (kind, label) ->
                        TextChoice(label, selected = savedAs == kind, onClick = { onSave(kind); savedAs = kind; saveOpen = false }, modifier = Modifier.weight(1f))
                    }
                    TextChoice(tr("Σε λίστα…"), selected = pickList || savedAs?.startsWith("fav") == true, onClick = { pickList = !pickList }, modifier = Modifier.weight(1.2f))
                }
                if (pickList) {
                    // Λίστες σελιδοδεικτών: πάτημα = αποθήκευση εκεί· «＋ Νέα» = καινούργια λίστα.
                    val all = (lists.ifEmpty { listOf(app.motonav.search.Place.DEFAULT_LIST to 0) })
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(Space.xs),
                    ) {
                        all.forEach { (name, col) ->
                            TextChoice(if (col != 0) "● $name" else name, selected = false, onClick = {
                                onSave("fav:$name|$col"); savedAs = "fav"; pickList = false; saveOpen = false
                            })
                        }
                        TextChoice(tr("＋ Νέα"), selected = newList != null, onClick = { newList = if (newList == null) "" else null })
                    }
                    newList?.let { nl ->
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.OutlinedTextField(
                                value = nl,
                                onValueChange = { newList = it.take(30) },
                                singleLine = true,
                                placeholder = { Text(tr("Όνομα λίστας")) },
                                shape = RoundedCornerShape(Radius.md),
                                modifier = Modifier.weight(1f),
                            )
                            TextChoice("OK", selected = true, onClick = {
                                val name = nl.trim()
                                if (name.isNotEmpty()) {
                                    val col = BOOKMARK_COLORS[lists.size % BOOKMARK_COLORS.size]
                                    onSave("fav:$name|$col"); savedAs = "fav"; pickList = false; saveOpen = false; newList = null
                                }
                            })
                        }
                    }
                }
            }
            // Στάσεις με τη σειρά: ↑ πιο πριν, ✕ βγάλε.
            session.stops.forEachIndexed { i, stop ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Text(
                        "${i + 1}. ${stop.name ?: tr("Στάση στον χάρτη")}",
                        style = MotoType.label,
                        color = c.base.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (i > 0) TextChoice("↑", selected = false, onClick = { session.moveStopUp(i) })
                    TextChoice("✕", selected = false, onClick = { session.removeStop(i) })
                }
            }

            // Τύπος διαδρομής: μικρά κουμπιά με εικονίδιο, και δεξιά οι αποφυγές.
            if (session.followingTrack) {
                Text(tr("Ακολουθείς έτοιμη διαδρομή. Αν είσαι μακριά, σε πάει πρώτα στο πιο κοντινό σημείο της· αν βγεις, σε ξαναφέρνει πάνω της."), style = MotoType.label, color = c.base.textMuted)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
                    RouteTypeButton(R.drawable.ic_route_fast, tr("Γρήγορη"), session.routeType == RouteType.FASTEST, tr("Γρήγορη")) { session.chooseRouteType(RouteType.FASTEST) }
                    RouteTypeButton(R.drawable.ic_route_twisty, tr("Στροφές"), session.routeType == RouteType.TWISTY, tr("Στροφές")) { session.chooseRouteType(RouteType.TWISTY) }
                    if (!app.motonav.routing.Vehicle.car) RouteTypeButton(R.drawable.ic_route_dirt, tr("Χώμα"), session.routeType == RouteType.DIRT, tr("Χώμα")) { session.chooseRouteType(RouteType.DIRT) }
                    if (session.trafficKey.isNotBlank()) {
                        RouteTypeButton(R.drawable.ic_route_traffic, tr("Κίνηση"), session.routeType == RouteType.TRAFFIC, tr("Κίνηση")) { session.chooseRouteType(RouteType.TRAFFIC) }
                    }
                    Spacer(Modifier.weight(1f))
                    // Αποφυγή: πατημένο = χωρίς. Οι Στροφές/Χώμα αποφεύγουν ήδη αυτοκινητόδρομους.
                    if (session.routeType != RouteType.TWISTY && session.routeType != RouteType.DIRT) {
                        AvoidButton(R.drawable.ic_motorway, tr("Χωρίς αυτοκινητόδρομους"), session.avoidMotorways, tr("Εθνικές")) { session.toggleAvoidMotorways() }
                    }
                    AvoidButton(R.drawable.ic_toll, tr("Χωρίς διόδια"), session.avoidTolls, tr("Διόδια")) { session.toggleAvoidTolls() }
                }
            }

            }
            // Μεγάλο «Ξεκίνα» (ή η ενέργεια που χρειάζεται για να βγει διαδρομή) και ✕ δεξιά.
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
                val primary: Pair<String, () -> Unit>? = when {
                    route != null -> tr("Ξεκίνα") to session::start
                    err?.kind == RoutingException.Kind.NOT_INSTALLED -> tr("Εγκατάσταση BRouter") to { openBRouterInStore(context) }
                    err?.kind == RoutingException.Kind.NO_DATA ->
                        tr("Δεδομένα διαδρομών") to { app.motonav.routing.RoutingData.openOfflineScreen = true }
                    err?.kind == RoutingException.Kind.NO_PROFILE ->
                        tr("Άνοιγμα BRouter") to { openBRouter(context) }
                    err != null && !session.planning -> tr("Ξανά") to session::plan
                    else -> null
                }
                if (primary != null) {
                    // Παρατεταμένο πάτημα στο «Ξεκίνα»: προσομοίωση (βλέπεις τη διαδρομή να «τρέχει» πριν φύγεις).
                    Surface(
                        shape = RoundedCornerShape(Radius.md),
                        color = c.accentFill,
                        contentColor = c.onAccent,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .then(with(app.motonav.ui.theme.Glass) { Modifier.liquid(Radius.md) })
                            .clip(RoundedCornerShape(Radius.md))
                            .combinedClickable(
                                onClick = primary.second,
                                onLongClick = if (route != null) ({
                                    app.motonav.nav.Simulator.speedUp = 1
                                    app.motonav.nav.Simulator.active = true
                                    session.start()
                                }) else null,
                            ),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(primary.first, style = MotoType.title.copy(fontSize = 18.sp), color = c.onAccent)
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                RideIconButton(Icons.Filled.Close, tr("Άκυρο"), session::clear, size = 48.dp, themeName = "close")
            }
        }
    }
    }
}

/** Φυσαλίδα διοδίων «+€7,90»· πάτημα: παραθυράκι από πάνω με κάθε σταθμό και την τιμή του. */
@Composable
internal fun TollBubble(tolls: app.motonav.tolls.Tolls.Summary, open: Boolean, onOpen: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    val el = java.util.Locale("el")
    val money = String.format(el, "+%.2f €", tolls.known).replace(",00 ", " ")
    val label = when {
        tolls.unknown == 0 -> money
        tolls.known > 0 -> "$money+"
        else -> "+? €"
    }
    Box(modifier) {
        Surface(
            onClick = { onOpen(!open) },
            shape = RoundedCornerShape(50),
            color = c.base.surface,
            border = BorderStroke(1.dp, if (open) c.accent else c.outline),
            modifier = Modifier.heightIn(min = 24.dp).semantics { contentDescription = trf("Διόδια {0}", label) },
        ) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(themedRes(R.drawable.ic_toll), contentDescription = null, tint = c.base.success, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(label, style = MotoType.label.copy(fontWeight = FontWeight.SemiBold), color = c.base.text, maxLines = 1)
            }
        }
        if (open) {
            val dens = LocalDensity.current
            androidx.compose.ui.window.Popup(
                alignment = Alignment.BottomEnd,
                offset = with(dens) { androidx.compose.ui.unit.IntOffset(0, -(30.dp).roundToPx()) },
                onDismissRequest = { onOpen(false) },
            ) {
                Surface(
                    shape = RoundedCornerShape(Radius.md),
                    color = c.base.surface,
                    border = BorderStroke(1.dp, c.outline),
                    shadowElevation = 6.dp,
                    modifier = Modifier.widthIn(min = 220.dp, max = 320.dp),
                ) {
                    Column(Modifier.padding(Space.md), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            when {
                                tolls.unknown == 0 -> trf("Διόδια: {0} σταθμοί · {1}", tolls.tolls.size, String.format(el, "€%.2f", tolls.known))
                                tolls.known > 0 -> trf("Διόδια: {0} σταθμοί · τουλάχιστον {1} + {2} άγνωστης τιμής", tolls.tolls.size, String.format(el, "€%.2f", tolls.known), tolls.unknown)
                                else -> trf("Διόδια: {0} σταθμοί · άγνωστη τιμή", tolls.tolls.size)
                            },
                            style = MotoType.label.copy(fontWeight = FontWeight.SemiBold), color = c.base.text,
                        )
                        tolls.tolls.forEach { t ->
                            val st = t.station
                            Row(Modifier.fillMaxWidth()) {
                                Text(
                                    st?.let { "${it.name} · ${it.road}" } ?: t.booth.name.ifBlank { tr("Σταθμός διοδίων") },
                                    style = MotoType.label, color = c.base.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(Space.sm))
                                Text(
                                    t.price?.let { String.format(el, "€%.2f", it) }
                                        ?: (st?.lastKnown?.let { trf("άγνωστη (τελευταία {0})", it) } ?: tr("άγνωστη")),
                                    style = MotoType.label, color = if (t.price == null) c.base.warning else c.base.text,
                                )
                            }
                        }
                        Text(trf("Μοτοσικλέτα, τιμές {0}. Μπορεί να αλλάζουν κάθε 1η Ιανουαρίου.", app.motonav.tolls.Tolls.VALID_FROM_YEAR), style = MotoType.label, color = c.base.textMuted)
                    }
                }
            }
        }
    }
}

/**
 * Μικρό μακρόστενο κουμπάκι της κάρτας (⇄ Εναλλακτικές, 📌 Κράτα, ⇅ Ανάποδα). Φαίνεται 20 dp,
 * αλλά πατιέται σε 48 dp ύψος χωρίς να πιάνει περισσότερο χώρο στην κάρτα.
 */
@Composable
private fun CardChip(text: String, enabled: Boolean = true, selected: Boolean = false, onClick: () -> Unit) {
    val c = LocalAppColors.current
    val touch = 48.dp
    Box(
        Modifier.layout { m, cons ->
            val tp = touch.roundToPx()
            val p = m.measure(cons.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity).let { it.copy(minHeight = tp, maxHeight = tp) })
            val visible = 20.dp.roundToPx()
            layout(p.width, visible) { p.place(0, (visible - tp) / 2) }
        }.clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .height(20.dp)
                .clip(RoundedCornerShape(50))
                .background(if (selected) c.accentFill else c.base.surface2)
                .border(1.dp, c.accent.copy(alpha = 0.7f), RoundedCornerShape(50))
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Λευκά (χρώμα κειμένου) γράμματα: τα κόκκινα πάνω σε σκούρο κόκκινο δεν διαβάζονταν με το γυαλί.
            Text(text, style = MotoType.label.copy(fontWeight = FontWeight.SemiBold), color = if (selected) c.onAccent else c.base.text, maxLines = 1)
        }
    }
}

/** Τύπος διαδρομής: μικρό κουμπί με εικονίδιο· το επιλεγμένο στο χρώμα του θέματος. */
@Composable
internal fun MiniButton(glyph: String, description: String, active: Boolean, width: androidx.compose.ui.unit.Dp = 48.dp, icon: Int? = null, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Surface(
        shape = RoundedCornerShape(Radius.md),
        color = if (active) c.accent else c.base.surface2,
        border = BorderStroke(1.dp, if (active) c.accent else c.outline),
        onClick = onClick,
        modifier = Modifier.size(width = width, height = 48.dp).semantics { contentDescription = description },
    ) {
        Box(contentAlignment = Alignment.Center) {
            // Εικονίδιο (vector) αντί για emoji/σύμβολο: ίδιο σε κάθε κινητό, στο χρώμα του θέματος.
            if (icon != null) Icon(themedRes(icon), contentDescription = null, tint = if (active) c.onAccent else c.base.text, modifier = Modifier.size(24.dp))
            else Text(glyph, style = MotoType.body, color = if (active) c.onAccent else c.base.text)
        }
    }
}

@Composable
internal fun RouteTypeButton(icon: Int, description: String, selected: Boolean, short: String? = null, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Labeled(short) { Surface(
        shape = RoundedCornerShape(Radius.md),
        color = if (selected) c.accentFill else c.base.surface2,
        border = BorderStroke(1.dp, if (selected && !c.glass) c.accent else c.outline),
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .then(with(app.motonav.ui.theme.Glass) { Modifier.liquid(Radius.md) })
            .semantics { contentDescription = description + if (selected) tr(": επιλεγμένη") else "" },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(themedRes(icon), contentDescription = null, tint = if (selected) c.onAccent else c.base.text, modifier = Modifier.size(24.dp))
        }
    } }
}

/** Μικρή ετικέτα κάτω από κουμπί-εικονίδιο (αν είναι ανοιχτές οι ετικέτες στις ρυθμίσεις). */
@Composable
private fun Labeled(short: String?, content: @Composable () -> Unit) {
    if (short == null || !app.motonav.ui.theme.RouteIconPrefs.labels) { content(); return }
    val c = LocalAppColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        content()
        Text(short, style = MotoType.label.copy(fontSize = 12.sp, lineHeight = 13.sp), color = c.base.textMuted, maxLines = 1)
    }
}

/** Κουμπί αποφυγής: σκέτο εικονίδιο. Ενεργό = στο χρώμα του θέματος με διαγώνια γραμμή («χωρίς»). */
/** Walkie-talkie: κράτα πατημένο, μίλα, άφησε. Την 1η φορά ζητάει άδεια για το μικρόφωνο. */
@Composable
private fun TalkButton(size: androidx.compose.ui.unit.Dp, onRecording: (Boolean) -> Unit) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    val recorder = remember { VoiceRecorder(context.applicationContext) }
    var active by remember { mutableStateOf(false) }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val permitted = androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED
    if (GroupLink.voxMode) {
        // Με τη φωνή: πάτημα = κλείσε/άνοιξε το μικρόφωνο. Κόκκινο όταν σε ακούνε τώρα.
        val on = GroupLink.micOn && permitted
        Surface(
            shape = RoundedCornerShape(Radius.md),
            color = if (on) c.accent else c.base.surface2,
            contentColor = if (on) c.onAccent else c.base.textMuted,
            border = BorderStroke(if (on) 2.dp else 1.dp, if (on) c.accent else c.outline),
            onClick = {
                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                if (!permitted) {
                    GroupLink.micOn = true
                    askMic.launch(Manifest.permission.RECORD_AUDIO)
                } else {
                    GroupLink.micOn = !GroupLink.micOn
                }
            },
            modifier = Modifier
                .size(size)
                .semantics { contentDescription = if (on) tr("Κλείσε το μικρόφωνο της παρέας") else tr("Άνοιξε το μικρόφωνο της παρέας") },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(ImageVector.vectorResource(R.drawable.ic_mic), contentDescription = null, modifier = Modifier.size(28.dp))
                if (!on) {
                    Canvas(Modifier.size(30.dp)) {
                        drawLine(c.base.textMuted, Offset(3f, 3f), Offset(this.size.width - 3f, this.size.height - 3f), strokeWidth = 4f, cap = StrokeCap.Round)
                    }
                }
            }
        }
        return
    }
    Surface(
        shape = RoundedCornerShape(Radius.md),
        color = if (active) Tokens.stop else c.accent,
        contentColor = c.onAccent,
        border = BorderStroke(2.dp, if (active) Tokens.stopBorder else c.accent),
        modifier = Modifier
            .size(size)
            .semantics { contentDescription = tr("Κράτα πατημένο για να μιλήσεις στην παρέα") }
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    val ok = androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                        android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (!ok) {
                        askMic.launch(Manifest.permission.RECORD_AUDIO)
                        return@detectTapGestures
                    }
                    if (recorder.start()) {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        active = true
                        onRecording(true)
                        tryAwaitRelease()
                        active = false
                        onRecording(false)
                        recorder.stop()?.let { (bytes, ms) -> GroupLink.sendVoice(bytes, ms) }
                    }
                })
            },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(ImageVector.vectorResource(R.drawable.ic_mic), contentDescription = null, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
internal fun AvoidButton(icon: Int, description: String, avoided: Boolean, short: String? = null, onToggle: () -> Unit) {
    val c = LocalAppColors.current
    Labeled(short) { Surface(
        shape = RoundedCornerShape(Radius.md),
        color = if (avoided) c.accent else c.base.surface2,
        contentColor = if (avoided) c.onAccent else c.base.text,
        border = BorderStroke(1.dp, if (avoided) c.accent else c.outline),
        onClick = onToggle,
        modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = description + if (avoided) tr(": ναι") else tr(": όχι") },
    ) {
        val fg = if (avoided) c.onAccent else c.base.text
        Box(contentAlignment = Alignment.Center) {
            Icon(themedRes(icon), contentDescription = null, tint = fg, modifier = Modifier.size(26.dp))
            if (avoided) {
                Canvas(Modifier.size(30.dp)) {
                    drawLine(c.accent, Offset(2f, 2f), Offset(size.width - 2f, size.height - 2f), strokeWidth = 7f, cap = StrokeCap.Round)
                    drawLine(fg, Offset(2f, 2f), Offset(size.width - 2f, size.height - 2f), strokeWidth = 3.5f, cap = StrokeCap.Round)
                }
            }
        }
    } }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    val c = LocalAppColors.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MotoType.label, color = c.base.text, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.onAccent,
                checkedTrackColor = c.accent,
                uncheckedThumbColor = c.base.textMuted,
                uncheckedTrackColor = c.base.surface3,
                uncheckedBorderColor = c.base.borderInput,
            ),
        )
    }
}

/** Επιλογή σε κάψουλα: ένα κομμάτι ανά επιλογή, το επιλεγμένο στο χρώμα του θέματος. */
@Composable
private fun <T> Segmented(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val c = LocalAppColors.current
    // Εξωτερική γωνία 14dp, κενό 4dp → εσωτερική 10dp: οι καμπύλες είναι ομόκεντρες.
    Surface(shape = RoundedCornerShape(Radius.md), color = c.base.surface2, border = BorderStroke(1.dp, c.outline), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEach { (value, label) ->
                val on = value == selected
                // Box με clickable (όχι Surface onClick, που κρατάει 48 dp): ίδιο κενό 4dp γύρω γύρω.
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(Radius.md - 4.dp))
                        .background(if (on) c.accent else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable { onSelect(value) },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(label, style = MotoType.label, color = if (on) c.onAccent else c.base.text, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorText(e: RoutingException) {
    val c = LocalAppColors.current
    val text = when (e.kind) {
        RoutingException.Kind.NOT_INSTALLED ->
            tr("Για διαδρομές χωρίς internet χρειάζεται η δωρεάν εφαρμογή BRouter.")
        RoutingException.Kind.NO_DATA ->
            tr("Χωρίς internet και χωρίς δεδομένα διαδρομών για εδώ. Κατέβασέ τα μία φορά με Wi‑Fi: «Δεδομένα διαδρομών».")
        RoutingException.Kind.NO_PROFILE ->
            trf("Το BRouter δεν έχει προφίλ αυτοκινήτου (car-fast, car-eco).\n({0})", e.message)
        RoutingException.Kind.NO_FIX -> e.message ?: ""
        RoutingException.Kind.TRAFFIC -> e.message ?: ""
        RoutingException.Kind.SERVER_BUSY ->
            tr("Ο server διαδρομών είναι φορτωμένος (δοκίμασα 3 φορές). Πάτα «Ξανά» σε λίγο, ή κατέβασε τα δεδομένα διαδρομών της χώρας για να βγαίνουν χωρίς server.")
        RoutingException.Kind.OTHER -> trf("Δεν βγήκε διαδρομή: {0}", e.message)
    }
    Text(text, style = MotoType.body, color = c.base.text)
}

@Composable
private fun SpeedBox(speedKmh: Float?, limitKmh: Int? = null) {
    val c = LocalAppColors.current
    val sizes = LocalSizes.current
    val over = limitKmh != null && speedKmh != null && speedKmh > limitKmh + 3
    Box {
        Surface(
            shape = RoundedCornerShape(Radius.md),
            color = c.base.surface,
            border = BorderStroke(if (over) 2.dp else 1.dp, if (over) c.base.danger else c.outline),
            contentColor = c.base.text,
        ) {
            Column(
                modifier = Modifier
                    .size(width = sizes.speedBox * 1.15f, height = sizes.speedBox)
                    .padding(Space.xs),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(speedKmh?.roundToInt()?.toString() ?: "—", style = sizes.speedText, color = if (over) c.base.danger else c.base.text)
                Text("km/h", style = MotoType.label, color = c.base.textMuted)
            }
        }
        // Όριο: σήμα ΚΟΚ πάνω αριστερά στο κουτί της ταχύτητας.
        if (limitKmh != null) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (-6).dp, y = (-10).dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(3.5.dp, Color(0xFFD32F2F), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "$limitKmh",
                    style = MotoType.label.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    color = Color(0xFF111111),
                )
            }
        }
    }
}

@Composable
private fun StatusPill(text: String, onClick: (() -> Unit)? = null) {
    val c = LocalAppColors.current
    val shape = RoundedCornerShape(Radius.md)
    val content: @Composable () -> Unit = {
        Box(Modifier.heightIn(min = 40.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                text,
                style = MotoType.label,
                color = c.base.text,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = Space.md, vertical = Space.sm),
            )
        }
    }
    val bg = c.base.surface.let { if (it.alpha < 0.99f) it else it.copy(alpha = 0.92f) }
    if (onClick != null) {
        Surface(shape = shape, color = bg, border = BorderStroke(1.dp, c.outline), onClick = onClick, modifier = Modifier.fillMaxWidth().then(with(app.motonav.ui.theme.Glass) { Modifier.liquid(Radius.md) })) { content() }
    } else {
        Surface(shape = shape, color = bg, border = BorderStroke(1.dp, c.outline), modifier = Modifier.fillMaxWidth().then(with(app.motonav.ui.theme.Glass) { Modifier.liquid(Radius.md) })) { content() }
    }
}

// ---------------------------------------------------------------- μορφοποίηση

private val el = Locale("el", "GR")

private fun weatherPhraseEn(p: WeatherPoint): String = when {
    p.sky == Sky.STORM -> "storm"
    p.sky == Sky.SNOW -> "snow"
    p.rainProb >= 50 -> "rain"
    p.windKmh >= 45 -> "strong wind"
    p.tempC <= 2 -> "freezing"
    else -> "bad weather"
}

private fun weatherPhrase(p: WeatherPoint): String = when {
    p.sky == Sky.STORM -> tr("καταιγίδα")
    p.sky == Sky.SNOW -> tr("χιόνι")
    p.rainProb >= 50 -> tr("βροχή")
    p.windKmh >= 45 -> tr("δυνατός αέρας")
    p.tempC <= 2 -> tr("παγωνιά")
    else -> tr("κακός καιρός")
}

private fun formatShortDistance(m: Double): String = when {
    m < 1000 -> "${(m / 10.0).roundToInt() * 10} m"
    else -> String.format(el, "%.1f km", m / 1000.0)
}

private fun formatKm(m: Double): String = when {
    m < 1000 -> "${(m / 10.0).roundToInt() * 10} m"
    m < 100_000 -> String.format(el, "%.1f km", m / 1000.0)
    else -> "${(m / 1000.0).roundToInt()} km"
}

private fun formatDurationShort(s: Double): String {
    val min = (s / 60.0).roundToInt().coerceAtLeast(1)
    return if (min < 60) "$min′" else trf("{0}ώ {1}′", min / 60, min % 60)
}

private fun formatDuration(s: Double): String {
    val min = (s / 60.0).roundToInt()
    return when {
        min <= 1 -> tr("1 λεπτό")
        min < 60 -> trf("{0} λεπτά", min)
        else -> trf("{0} ώ {1} λ", min / 60, min % 60)
    }
}

// ---------------------------------------------------------------- χάρτης

/**
 * Βελάκι ακριβώς στο κέντρο της οθόνης. Μηδενίζει το κενό (padding) που αφήνει η προεπισκόπηση
 * διαδρομής για την κάρτα, γιατί στο MapLibre μένει στην κάμερα και «ανεβάζει» το κέντρο.
 */
private const val STOPPED_KMH = 5f

/** Σταματημένος (< 5 km/h): κατεύθυνση από την πυξίδα, γιατί το GPS δεν ξέρει προς τα πού κοιτάς. */
private fun withCompassWhenStopped(loc: Location, compassDeg: Float?): Location {
    val kmh = if (loc.hasSpeed()) loc.speed * 3.6f else 0f
    if (compassDeg == null || kmh >= STOPPED_KMH) return loc
    return Location(loc).apply { bearing = compassDeg }
}

/**
 * Θέση πάνω στη διαδρομή, όσο είσαι κοντά της (< 25 m). Μία ενημέρωση ανά στίγμα GPS,
 * υπολογισμένη εδώ από το ίδιο στίγμα (όχι από την προηγούμενη κατάσταση), για να κυλάει ομαλά.
 * Η κατεύθυνση μένει του GPS όταν κινείσαι (πιο ομαλή από τις γωνίες των τμημάτων).
 */
/** Πού «κόλλησε» το τελευταίο στίγμα πάνω στη διαδρομή: μέτρα από την αρχή, και πότε μετρήθηκε (ώρα GPS). */
class SnapInfo {
    var alongM: Double? = null
    var fixNanos: Long = 0L
    var speedMps: Float = 0f
}

/**
 * Το βελάκι ανάμεσα στα στίγματα (1 ανά δευτερόλεπτο): προχωράει πάνω στη γραμμή με την ταχύτητά σου,
 * από τη στιγμή που μετρήθηκε το στίγμα ως τώρα (έως 1,5″). Έτσι στις στροφές μένει πάνω στον δρόμο
 * (αντί να «κόβει» ευθεία από στίγμα σε στίγμα) και δεν μένει πίσω λόγω καθυστέρησης του GPS.
 */
/** Πού είναι τώρα το βελάκι πάνω στη γραμμή (μέτρα από την αρχή), με την ταχύτητα από το τελευταίο στίγμα. */
internal fun extrapolatedAlong(info: SnapInfo, nowNanos: Long): Double? {
    val along0 = info.alongM ?: return null
    if (info.speedMps < 5.5f) return null // < 20 km/h
    val dt = (nowNanos - info.fixNanos) / 1e9
    if (dt < 0 || dt > 1.5) return null
    return along0 + info.speedMps * dt
}

internal fun extrapolateOnRoute(route: Route, info: SnapInfo, nowNanos: Long, base: Location): Location? {
    val along = (extrapolatedAlong(info, nowNanos) ?: return null).coerceAtMost(route.lengthM)
    val p = route.pointAt(along)
    val ahead = route.pointAt((along + 10.0).coerceAtMost(route.lengthM))
    return Location(base).apply {
        latitude = p.lat
        longitude = p.lon
        if (Geo.distance(p, ahead) > 1.0) bearing = Geo.bearing(p, ahead).toFloat()
    }
}

private fun snapToRoute(loc: Location, st: NavState?, route: Route?, wasSnapped: Boolean = false, info: SnapInfo? = null): Location {
    info?.alongM = null
    if (st == null || route == null || route.points.size < 2) return loc
    val pts = route.points
    val p = LatLon(loc.latitude, loc.longitude)
    val from = (st.segIndex - 3).coerceAtLeast(0)
    val to = (st.segIndex + 80).coerceAtMost(pts.size - 2)
    var bestD = Double.MAX_VALUE
    var bestI = -1
    var bestT = 0.0
    for (i in from..to) {
        val (t, d) = Geo.project(p, pts[i], pts[i + 1])
        if (d < bestD) { bestD = d; bestI = i; bestT = t }
    }
    // Υστέρηση: για να «ξεκολλήσει» θέλει 40 m, για να ξανακολλήσει 25 m (αλλιώς τρεμοπαίζει στο όριο).
    // Με ταχύτητα (> 60 km/h) το GPS «ξεφεύγει» πιο εύκολα στις στροφές: 55 / 35 m.
    val fast = loc.hasSpeed() && loc.speed * 3.6f > 60f
    val limit = if (wasSnapped) (if (fast) 55.0 else 40.0) else (if (fast) 35.0 else 25.0)
    if (bestI < 0 || bestD > limit) return loc
    val a = pts[bestI]
    val b = pts[bestI + 1]
    info?.let {
        it.alongM = route.cumulative[bestI] + bestT * (route.cumulative[bestI + 1] - route.cumulative[bestI])
        it.fixNanos = loc.elapsedRealtimeNanos
        it.speedMps = if (loc.hasSpeed()) loc.speed else 0f
    }
    return Location(loc).apply {
        latitude = a.lat + (b.lat - a.lat) * bestT
        longitude = a.lon + (b.lon - a.lon) * bestT
        val moving = loc.hasSpeed() && loc.speed * 3.6f >= STOPPED_KMH
        if (moving && !loc.hasBearing()) bearing = Geo.bearing(a, b).toFloat()
    }
}

/**
 * Κρατάει το βελάκι ακίνητο όταν στέκεσαι. Κινείσαι μόνο αν 2 συνεχόμενα στίγματα έχουν ≥ 8 km/h με ακρίβεια ≤ 20 m.
 * Σταματημένος: μένει στη θέση του όσο τα νέα στίγματα πέφτουν μέσα σε max(25 m, 2×ακρίβεια).
 */
class PuckFilter {
    private var goodMoving = 0

    fun hold(distFromShownM: Float?, speedKmh: Float?, accuracyM: Float?): Boolean {
        val good = accuracyM == null || accuracyM <= 20f
        goodMoving = if (good && (speedKmh ?: 0f) >= 8f) goodMoving + 1 else 0
        if (distFromShownM == null) return false
        if (goodMoving >= 2) return false
        return distFromShownM < maxOf(25f, (accuracyM ?: 30f) * 2f)
    }
}

/**
 * Ζουμ στην πλοήγηση: πιο μακριά όσο πιο γρήγορα πας, πιο κοντά λίγο πριν τη στροφή.
 * Από 100 km/h και πάνω ([highway]) ανοίγει κι άλλο, για να βλέπεις πιο μακριά στην εθνική,
 * εκτός από τα τελευταία 600 m πριν από έξοδο/στροφή.
 */
internal fun navZoomFor(speedKmh: Float, distToTurnM: Double?, highway: Boolean = false): Double {
    if (highway) {
        val exitClose = distToTurnM != null && distToTurnM < 600.0
        return when {
            exitClose -> 15.3
            speedKmh >= 120f -> 14.2
            else -> 14.6
        }
    }
    val bySpeed = when {
        speedKmh < 35f -> 17.0
        speedKmh < 60f -> 16.5
        speedKmh < 85f -> 15.9
        else -> 15.3
    }
    val nearTurn = distToTurnM != null && distToTurnM < 250.0 && speedKmh < 90f
    return if (nearTurn) maxOf(bySpeed, 16.8) else bySpeed
}

/** «Εθνική» από 100 km/h· βγαίνει κάτω από 90, για να μην αλλάζει πέρα-δώθε γύρω στα 100. */
internal fun highwayMode(wasHighway: Boolean, speedKmh: Float): Boolean =
    if (wasHighway) speedKmh >= 90f else speedKmh >= 100f

/**
 * Πού θέλουμε το βέλος στην πλοήγηση: χαμηλά, στο 80% του ύψους, για περισσότερο ορίζοντα μπροστά.
 * Στο παραθυράκι (PiP) στο 62%: αλλιώς κόβεται στο κάτω μέρος του μικρού παραθύρου.
 */
private val PUCK_AT: Double get() = if (CameraPrefs.pip) 0.62 else 0.80

/** Το πάνω περιθώριο της κάμερας (σε px) που φέρνει το βελάκι στο PUCK_AT. Το διορθώνουμε με μέτρηση (βλ. κάτω). */
private val navTopByHeight = HashMap<Int, Double>()
private fun navTop(map: MapLibreMap): Double = navTopByHeight[puckKey(map.height.toInt())] ?: (map.height * (2 * PUCK_AT - 1))

private fun navPadding(map: MapLibreMap): DoubleArray = doubleArrayOf(0.0, navTop(map), 0.0, 0.0)

/**
 * Με κλίση κάμερας το MapLibre δεν βάζει το βελάκι ακριβώς στο κέντρο του περιθωρίου (στο οριζόντιο έπεφτε τέρμα κάτω).
 * Μετράμε πού φαίνεται στην οθόνη και διορθώνουμε το περιθώριο, έως 3 φορές. Η διόρθωση μένει για αυτό το ύψος οθόνης.
 */
private var puckGen = 0

private fun puckKey(h: Int) = h * (if (CameraPrefs.pip) -1 else 1)

/**
 * verifyOnly: η τιμή είναι ήδη γνωστή· μόνο ελέγχουμε ότι το βέλος φαίνεται (αλλιώς σβήνουμε την τιμή και ξαναμετράμε).
 * Κάθε νέα κλήση ακυρώνει την προηγούμενη (puckGen). Αν αλλάξει το μέγεθος του χάρτη στο μεταξύ, σταματάμε χωρίς αποθήκευση.
 * Στη μνήμη γράφουμε μόνο τιμή που έβγαλε το βέλος όντως στη σωστή θέση.
 */
private fun correctPuckHeight(map: MapLibreMap, top: Double, attempt: Int, verifyOnly: Boolean = false, gen: Int = ++puckGen, startH: Int = map.height.toInt()) {
    if (attempt >= 4) return
    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
        if (gen != puckGen) return@postDelayed
        val lc = map.locationComponent
        if (!lc.isLocationComponentActivated || (lc.cameraMode != CameraMode.TRACKING_GPS && lc.cameraMode != CameraMode.TRACKING)) return@postDelayed
        val loc = lc.lastKnownLocation ?: return@postDelayed
        val hi = map.height.toInt()
        if (hi != startH || hi <= 0) return@postDelayed
        val h = hi.toDouble()
        val y = map.projection.toScreenLocation(LatLng(loc.latitude, loc.longitude)).y.toDouble()
        val off = y.isNaN() || y < 0 || y > h
        if (off) {
            // Δίχτυ ασφαλείας: βέλος εκτός οθόνης → πετάμε την αποθηκευμένη τιμή και ξεκινάμε από την εκτίμηση.
            navTopByHeight.remove(puckKey(hi))
            val fresh = h * (2 * PUCK_AT - 1)
            runCatching { lc.paddingWhileTracking(doubleArrayOf(0.0, fresh, 0.0, 0.0), 0L) }
            correctPuckHeight(map, fresh, attempt + 1, false, gen, startH)
            return@postDelayed
        }
        val err = y - h * PUCK_AT
        if (kotlin.math.abs(err) < h * 0.03) {
            navTopByHeight[puckKey(hi)] = top // σωστή → τη θυμόμαστε
            return@postDelayed
        }
        if (verifyOnly && kotlin.math.abs(err) < h * 0.08) return@postDelayed // αρκετά κοντά, δεν πειράζουμε
        // Το βελάκι μετακινείται περίπου όσο το μισό της αλλαγής του περιθωρίου.
        val next = (top - 2 * err).coerceIn(-h * 0.3, h * 0.8)
        runCatching { lc.paddingWhileTracking(doubleArrayOf(0.0, next, 0.0, 0.0), 300L) }
        correctPuckHeight(map, next, attempt + 1, false, gen, startH)
    }, 500L)
}

/** Το καλεί η MainActivity όταν αλλάζει ο προσανατολισμός, πριν αλλάξει μέγεθος ο χάρτης. */
object RotationBus {
    var beforeResize: (() -> Unit)? = null
}

/** Βορράς πάνω (πάτημα στην πυξίδα) ή η κατεύθυνσή σου πάνω (κανονικά). */
object CameraPrefs {
    var northUp by mutableStateOf(false)
    var powerSave = false
    /** Κλίση στην πλοήγηση (Ρυθμίσεις → Χάρτης): 56°, 40° ή 0 (2D). */
    var navTilt = 56.0
    /** Στο παραθυράκι (picture-in-picture). */
    var pip = false
    /** Η κλίση που θέλουμε τώρα: στο παραθυράκι το πολύ 35°, για να φαίνεται και ο δρόμος μπροστά. */
    fun tiltNow(): Double = if (pip) minOf(navTilt, 35.0) else navTilt
}

/** Η πυξίδα ως κουμπί: πάτημα = βορράς πάνω / ξανά = η κατεύθυνσή σου πάνω. Με βορρά πάνω έχει χρωματιστό δαχτυλίδι. */
@Composable
private fun NorthToggle(size: androidx.compose.ui.unit.Dp, onToggle: () -> Unit, content: @Composable () -> Unit) {
    val c = LocalAppColors.current
    Box(
        Modifier
            .size(size)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .clickable(onClickLabel = if (CameraPrefs.northUp) tr("Η κατεύθυνσή μου πάνω") else tr("Βορράς πάνω"), onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        content()
        if (CameraPrefs.northUp) {
            Box(Modifier.size(size).border(3.dp, c.accent, androidx.compose.foundation.shape.CircleShape))
        }
    }
}

private fun centerOnMe(map: MapLibreMap, navigating: Boolean) {
    val lc = map.locationComponent
    if (!lc.isLocationComponentActivated) return
    map.moveCamera(CameraUpdateFactory.paddingTo(0.0, 0.0, 0.0, 0.0))
    // Ζουμ και κλίση μέσα στην ίδια εντολή: όσο κρατάει η μετάβαση, το MapLibre απορρίπτει
    // ξεχωριστό zoomWhileTracking (γι' αυτό πριν δεν έκανε ζουμ στο «Ξεκίνα»).
    // Πάντα «η κατεύθυνσή σου προς τα πάνω» (TRACKING_GPS): η κατεύθυνση έρχεται από το GPS εν κινήσει
    // και από την πυξίδα όταν είσαι σταματημένος.
    val north = CameraPrefs.northUp
    lc.setCameraMode(
        // Βορράς πάνω: ακολουθεί τη θέση αλλά δεν γυρίζει ο χάρτης (το βελάκι γυρίζει).
        if (north) CameraMode.TRACKING else CameraMode.TRACKING_GPS,
        900L,
        if (navigating) 17.0 else 16.0,
        if (north) 0.0 else null,
        // Λίγο περισσότερη κλίση: φαίνεται πιο μακριά ο δρόμος (ορίζοντας).
        if (navigating) CameraPrefs.tiltNow() else 0.0,
        object : OnLocationCameraTransitionListener {
            override fun onLocationCameraTransitionFinished(cameraMode: Int) {
                // Μετά τη μετάβαση (στη διάρκειά της το MapLibre απορρίπτει αλλαγές).
                if (navigating) {
                    lc.paddingWhileTracking(navPadding(map), 600L)
                    correctPuckHeight(map, navTop(map), 0)
                }
            }
            override fun onLocationCameraTransitionCanceled(cameraMode: Int) = Unit
        },
    )
}

/**
 * Ομαλή μετάβαση του χάρτη: ο στόχος υπολογίζεται με μηδενικά περιθώρια, αλλά ο χάρτης
 * ξαναγυρίζει αμέσως (πριν ζωγραφιστεί καρέ) στη θέση που ήταν, και μετά «πετάει» ως εκεί.
 * Πριν, η αλλαγή των περιθωρίων γινόταν απότομα και φαινόταν ένα τίναγμα πριν από την κίνηση.
 */
internal fun smoothFit(map: MapLibreMap, bounds: LatLngBounds, pads: IntArray, durationMs: Int = 1000) {
    val old = map.cameraPosition
    map.moveCamera(CameraUpdateFactory.paddingTo(0.0, 0.0, 0.0, 0.0))
    val cam = runCatching { map.getCameraForLatLngBounds(bounds, pads, 0.0, 0.0) }.getOrNull()
    map.moveCamera(CameraUpdateFactory.newCameraPosition(old))
    if (cam == null) return
    // Κρατάμε τα περιθώρια του στόχου (χώρος για κάρτες/πάνελ): αλλάζουν μαζί με την κίνηση, χωρίς άλμα.
    val target = CameraPosition.Builder(cam).bearing(0.0).tilt(0.0).build()
    // Μία κίνηση: ισιώνει, γυρίζει και βγαίνει έξω μαζί (ease, όχι «πέταγμα» ψηλά): χωρίς μπαλώματα
    // και χωρίς το ψεύτικο ζουμ που έβγαζε το ίσιωμα σε ξεχωριστό βήμα.
    map.easeCamera(CameraUpdateFactory.newCameraPosition(target), durationMs)
}

/** Ομαλή μετάβαση σε μία θέση (με τα δικά της περιθώρια, που αλλάζουν μαζί με την κίνηση). */
internal fun smoothTo(map: MapLibreMap, target: CameraPosition, durationMs: Int = 900) {
    map.easeCamera(CameraUpdateFactory.newCameraPosition(target), durationMs)
}

private fun fitRoute(map: MapLibreMap, route: Route, landscape: Boolean, density: Float, bottomPanelPx: Int = 0, extra: List<Route> = emptyList()) {
    if (route.points.size < 2) return
    if (map.locationComponent.isLocationComponentActivated) map.locationComponent.cameraMode = CameraMode.NONE
    val bounds = LatLngBounds.Builder().apply {
        route.points.forEach { include(LatLng(it.lat, it.lon)) }
        extra.forEach { r -> r.points.forEach { include(LatLng(it.lat, it.lon)) } }
    }.build()
    // Αφήνουμε χώρο για τα πάνελ: αριστερά στην πλάγια, κάτω στην όρθια.
    val pads = if (landscape) {
        intArrayOf((450 * density).toInt(), (30 * density).toInt(), (110 * density).toInt(), (30 * density).toInt())
    } else {
        // Κάτω: όσο πιάνει η κάρτα (+ λίγο αέρα), αλλά να μένει τουλάχιστον το 35% της οθόνης για τον χάρτη.
        val top = (110 * density).toInt()
        val wanted = if (bottomPanelPx > 0) bottomPanelPx + (70 * density).toInt() else (340 * density).toInt()
        val bottom = wanted.coerceAtMost((map.height * 0.65f).toInt() - top).coerceAtLeast((120 * density).toInt())
        intArrayOf((40 * density).toInt(), top, (40 * density).toInt(), bottom)
    }
    smoothFit(map, bounds, pads)
}

@SuppressLint("MissingPermission")
private const val PUCK_IMAGE = "moto-puck"

/** Τέντωμα του βελακιού ώστε με κλίση κάμερας tiltDeg να φαίνεται με τις σωστές αναλογίες. */
internal fun puckStretch(tiltDeg: Double): Float = (1.0 / kotlin.math.cos(Math.toRadians(tiltDeg.coerceIn(0.0, 70.0)))).toFloat()

private fun showMyLocation(context: Context, map: MapLibreMap, style: Style, c: AppColors, marker: MarkerPrefs, tiltDeg: Double = 0.0) {
    style.addImage(PUCK_IMAGE, PuckArt.bitmap(context, marker, c.accent.toArgb(), puckStretch(tiltDeg)))
    val options = LocationComponentOptions.builder(context)
        // Βελάκι με περίγραμμα (εικόνα στο στυλ του χάρτη), με διακριτική σκιά. Χωρίς κύκλο ακρίβειας.
        .gpsDrawable(R.drawable.puck_arrow)
        .foregroundDrawable(R.drawable.puck_arrow)
        .gpsName(PUCK_IMAGE)
        .foregroundName(PUCK_IMAGE)
        .backgroundDrawable(R.drawable.puck_shadow)
        .backgroundTintColor(c.base.bg.copy(alpha = 0.55f).toArgb())
        .accuracyAlpha(0f)
        // Χωρίς «παλιά θέση» (stale): σταματημένος, χωρίς νέα στίγματα, το βελάκι γινόταν γκρι/αόρατο.
        .enableStaleState(false)
        .minZoomIconScale(0.75f)
        .maxZoomIconScale(1f)
        .elevation(0f)
        .build()
    val lc = map.locationComponent
    if (!lc.isLocationComponentActivated) {
        lc.activateLocationComponent(
            LocationComponentActivationOptions.builder(context, style)
                .locationComponentOptions(options)
                // Τη θέση τη δίνουμε εμείς (forceLocationUpdate) από το ίδιο GPS με την πλοήγηση.
                .useDefaultLocationEngine(false)
                .build()
        )
        lc.isLocationComponentEnabled = true
        lc.renderMode = RenderMode.GPS
    } else {
        lc.applyStyle(options)
    }
}

private fun hasLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

private fun openBRouter(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(BRouterClient.PACKAGE)
    if (intent != null) context.startActivity(intent) else openBRouterInStore(context)
}

private fun openBRouterInStore(context: Context) {
    val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${BRouterClient.PACKAGE}"))
    try {
        context.startActivity(market)
    } catch (_: ActivityNotFoundException) {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=${BRouterClient.PACKAGE}"))
        )
    }
}

// ---------------------------------------------------------------- GPS

data class GpsState(
    val enabled: Boolean = true,
    /** Ζωντανό στίγμα από το GPS. */
    val location: Location? = null,
    /** Τελευταία γνωστή θέση του κινητού, μόνο για να ξεκινήσει ο χάρτης στο σωστό σημείο. */
    val lastKnown: Location? = null,
    val speedKmh: Float? = null,
    /** Δορυφόροι που χρησιμοποιούνται στο στίγμα (GnssStatus). */
    val satellites: Int? = null,
)

/** Στίγμα GPS 1 φορά το δευτερόλεπτο, κατευθείαν από το Android. */
@SuppressLint("MissingPermission")
@Composable
private fun rememberGps(permitted: Boolean, active: Boolean = true): MutableState<GpsState> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(GpsState()) }
    DisposableEffect(permitted, active) {
        if (!active) return@DisposableEffect onDispose { }
        val lm = context.getSystemService(LocationManager::class.java)
        val listener = object : LocationListener {
            override fun onLocationChanged(loc: Location) {
                if (app.motonav.nav.Simulator.active) return // προσομοίωση: το «GPS» το δίνει ο Simulator
                state.value = state.value.copy(
                    enabled = true,
                    location = loc,
                    speedKmh = if (loc.hasSpeed()) loc.speed * 3.6f else null,
                )
            }

            // Άνοιξες/έκλεισες το GPS με την εφαρμογή ανοιχτή: το βλέπουμε αμέσως.
            override fun onProviderEnabled(provider: String) {
                if (provider == LocationManager.GPS_PROVIDER) state.value = state.value.copy(enabled = true)
            }

            override fun onProviderDisabled(provider: String) {
                if (provider == LocationManager.GPS_PROVIDER) state.value = state.value.copy(enabled = false, location = null, speedKmh = null)
            }

            @Deprecated("Android < 10")
            @Suppress("OVERRIDE_DEPRECATION")
            override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
        }
        val gnss = object : android.location.GnssStatus.Callback() {
            override fun onSatelliteStatusChanged(status: android.location.GnssStatus) {
                var used = 0
                for (i in 0 until status.satelliteCount) if (status.usedInFix(i)) used++
                if (state.value.satellites != used) state.value = state.value.copy(satellites = used)
            }

            override fun onStopped() {
                state.value = state.value.copy(satellites = 0)
            }
        }
        if (permitted && lm != null) {
            val last = runCatching {
                listOfNotNull(
                    lm.getLastKnownLocation(LocationManager.GPS_PROVIDER),
                    lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER),
                    lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER),
                ).maxByOrNull { it.time }
            }.getOrNull()
            val enabled = lm.isProviderEnabled(LocationManager.GPS_PROVIDER)
            state.value = state.value.copy(enabled = enabled, lastKnown = last)
            // Γραφόμαστε ΠΑΝΤΑ, και με κλειστό GPS: μόλις ανοίξει, τα στίγματα έρχονται χωρίς να ξανανοίξεις την εφαρμογή.
            runCatching {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, listener, Looper.getMainLooper())
            }
            runCatching { lm.registerGnssStatusCallback(gnss, android.os.Handler(Looper.getMainLooper())) }
        }
        onDispose {
            lm?.removeUpdates(listener)
            runCatching { lm?.unregisterGnssStatusCallback(gnss) }
        }
    }
    return state
}

@Composable
private fun rememberInstruments(location: Location?, active: Boolean = true): Triple<Instruments, () -> Unit, () -> Unit> {
    val context = LocalContext.current
    var value by remember { mutableStateOf(Instruments()) }
    val engine = remember { InstrumentEngine(context.applicationContext) { value = it } }
    DisposableEffect(engine, active) {
        if (!active) return@DisposableEffect onDispose { }
        engine.start()
        onDispose { engine.stop() }
    }
    LaunchedEffect(location) { location?.let(engine::onLocation) }
    return Triple(value, engine::resetMax, engine::resetG)
}

/** true όταν το Android λέει ότι το κινητό ζεσταίνεται (thermal status ≥ MODERATE). Android 10+. */
@Composable
private fun rememberThermalHot(): Boolean {
    val context = LocalContext.current
    var hot by remember { mutableStateOf(false) }
    if (Build.VERSION.SDK_INT >= 29) {
        DisposableEffect(Unit) {
            val pm = context.getSystemService(android.os.PowerManager::class.java)
            val listener = android.os.PowerManager.OnThermalStatusChangedListener { s ->
                hot = s >= android.os.PowerManager.THERMAL_STATUS_MODERATE
            }
            pm?.let {
                hot = it.currentThermalStatus >= android.os.PowerManager.THERMAL_STATUS_MODERATE
                it.addThermalStatusListener(listener)
            }
            onDispose { pm?.removeThermalStatusListener(listener) }
        }
    }
    return hot
}

@Composable
private fun rememberMapViewWithLifecycle(): MapView {
    val context = LocalContext.current
    // Ξεκινά στα 30. Το MapScreen το αλλάζει ανάλογα με την κατάσταση (οδήγηση, ζέστη, μπαταρία).
    val mapView = remember {
        // Γυάλινο στυλ: ο χάρτης σε TextureView, για να θολώνει πίσω από τα πάνελ (Android 12+).
        val glass = app.motonav.ui.theme.Glass.supported &&
            context.getSharedPreferences("glass", android.content.Context.MODE_PRIVATE).getBoolean("on", false)
        app.motonav.ui.theme.Glass.active = glass
        val mv = if (glass) MapView(context, org.maplibre.android.maps.MapLibreMapOptions.createFromAttributes(context).textureMode(true)) else MapView(context)
        mv.apply { onCreate(null); setMaximumFps(30) }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    // Όσο είναι ανοιχτή η σχεδίαση διαδρομής (δικός της χάρτης από πάνω), αυτός εδώ σταματάει.
    val plannerOpen = app.motonav.map.MapBus.plannerOpen
    LaunchedEffect(plannerOpen) {
        app.motonav.ui.theme.Glass.suspended = plannerOpen
        if (plannerOpen) mapView.onPause()
        else if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onResume()
    }
    return mapView
}

private const val KEEP_ON_AFTER_MOVING_MS = 3 * 60_000L

/** Φωτογραφία του μέρους (OpenStreetMap / Wikimedia Commons). Πάτημα: ολόκληρη η εικόνα. */
@Composable
private fun SpotPhotoBox(spot: app.motonav.spots.Spot) {
    val c = LocalAppColors.current
    var state by remember(spot.id) { mutableStateOf<Pair<androidx.compose.ui.graphics.ImageBitmap, app.motonav.spots.PhotoInfo>?>(null) }
    var searching by remember(spot.id) { mutableStateOf(true) }
    var full by remember(spot.id) { mutableStateOf(false) }
    LaunchedEffect(spot.id) {
        state = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val info = app.motonav.spots.SpotPhoto.find(spot) ?: return@runCatching null
                val b = app.motonav.spots.SpotPhoto.bytes(info.url)
                val bmp = android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size) ?: return@runCatching null
                bmp.asImageBitmap() to info
            }.getOrNull()
        }
        searching = false
    }
    val s = state
    when {
        s != null -> {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                androidx.compose.foundation.Image(
                    s.first,
                    contentDescription = spot.name,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(Radius.md))
                        .clickable { full = true },
                )
                Text(
                    (if (s.second.nearby) tr("Φωτογραφία κοντά στο σημείο · ") else "") + s.second.credit,
                    style = MotoType.label.copy(fontSize = 11.sp),
                    color = c.base.textMuted,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
            if (full) {
                androidx.compose.ui.window.Dialog(
                    onDismissRequest = { full = false },
                    properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(androidx.compose.ui.graphics.Color.Black)
                            .clickable { full = false },
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.foundation.Image(
                            s.first,
                            contentDescription = spot.name,
                            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
        searching -> Text(tr("Ψάχνω φωτογραφία…"), style = MotoType.label, color = c.base.textMuted)
        else -> Text(tr("Δεν βρέθηκε φωτογραφία για αυτό το σημείο."), style = MotoType.label, color = c.base.textMuted)
    }
}


/** Drawable της εφαρμογής → το αντίστοιχο εικονίδιο του θέματος (αν υπάρχει), αλλιώς το ίδιο. */
@Composable
internal fun themedRes(res: Int): ImageVector {
    val name = when (res) {
        R.drawable.ic_route_twisty -> "curvedRoad"
        R.drawable.ic_route_dirt -> "mountains"
        R.drawable.ic_route_traffic -> "trafficLight"
        R.drawable.ic_motorway -> "highway"
        R.drawable.ic_toll -> "tollEuro"
        R.drawable.ic_fuel -> "fuel"
        R.drawable.ic_block -> "avoidProhibited"
        R.drawable.ic_flag -> "destinationFlag"
        R.drawable.ic_camera -> "speedCamera"
        R.drawable.ic_cafe -> "coffee"
        R.drawable.ic_bolt -> "lightningAction"
        R.drawable.ic_apps -> "menuGrid"
        R.drawable.ic_zoom_out -> "zoomOut"
        else -> null
    }
    return if (name != null) app.motonav.ui.theme.themedIcon(name, res) else ImageVector.vectorResource(res)
}

/** Κάτω: ο δρόμος όπου βρίσκεσαι τώρα («Ελευθερίου Βενιζέλου», «Α1»). */
@Composable
private fun CurrentStreetPill(name: String, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    Surface(shape = RoundedCornerShape(Radius.md), color = c.base.surface, border = BorderStroke(1.dp, c.outline), modifier = modifier.then(with(app.motonav.ui.theme.Glass) { Modifier.liquid(Radius.md) })) {
        Text(
            name,
            style = MotoType.title.copy(fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
            color = c.base.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = Space.md, vertical = Space.sm),
        )
    }
}


/** Φύλλο πάνω από τον χάρτη με δικό του θόλωμα: σκεπάζει και τα κουμπιά του χάρτη από κάτω, όχι μόνο τον χάρτη. */
@Composable
internal fun GlassSheet(content: @Composable () -> Unit) {
    if (!app.motonav.ui.theme.Glass.active) { content(); return }
    Box(Modifier.fillMaxSize().then(with(app.motonav.ui.theme.Glass) { Modifier.glassHost(drawMap = false, level = 1) })) {
        androidx.compose.runtime.CompositionLocalProvider(app.motonav.ui.theme.Glass.LocalLevel provides 1) { content() }
    }
}
