package app.motonav.ui

import android.annotation.SuppressLint
import android.location.LocationManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import app.motonav.geo.Geo
import app.motonav.geo.LatLon
import app.motonav.i18n.tr
import app.motonav.i18n.trf
import app.motonav.routing.Alternatives
import app.motonav.routing.BRouterClient
import app.motonav.routing.ElevationProfile
import app.motonav.routing.Route
import app.motonav.routing.RouteType
import app.motonav.routing.RoutingData
import app.motonav.search.Place
import app.motonav.search.PlaceSearch
import app.motonav.trips.SavedRoutes
import app.motonav.ui.theme.LocalAppColors
import app.motonav.ui.theme.MotoType
import app.motonav.ui.theme.Radius
import app.motonav.ui.theme.Space
import app.motonav.ui.theme.Touch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import java.util.Locale
import kotlin.math.roundToInt

/** Ένα σημείο που πάτησες (ή βρήκες με αναζήτηση). */
private data class PlanPoint(val pos: LatLon, val name: String? = null)

/** Ένα κομμάτι ανάμεσα σε δύο σημεία: οι επιλογές του και ποια διάλεξες. */
private data class PlanLeg(val options: List<Route>, val chosen: Int = 0) {
    val route: Route get() = options[chosen.coerceIn(0, options.lastIndex)]
}

private const val SRC_LINE = "plan-line"
private const val SRC_OPT = "plan-opt"
private const val SRC_OPT_LABEL = "plan-opt-label"
private const val SRC_PTS = "plan-pts"
private const val SRC_GAP = "plan-gap"
private const val L_GAP = "plan-gap-line"
private const val L_LINE_CASING = "plan-line-casing"
private const val L_LINE = "plan-line-main"
private const val L_OPT = "plan-opt-line"
private const val L_OPT_LABEL = "plan-opt-bubble"
private const val L_PTS = "plan-pts-circle"
private const val L_PTS_NUM = "plan-pts-num"

/**
 * Σχεδίαση διαδρομής «από το σπίτι»: πατάς σημεία στον χάρτη (ή τα βρίσκεις με αναζήτηση), κάθε καινούργιο
 * κομμάτι βγάζει εναλλακτικές για να διαλέξεις, κάτω φαίνεται το σύνολο. Την αποθηκεύεις με όνομα και την
 * ξεκινάς όποτε θες (από τις Ρυθμίσεις ή από τα Αγαπημένα → Διαδρομές).
 */
@SuppressLint("MissingPermission")
@Composable
fun PlannerScreen(
    tomtomKey: String = "",
    editId: String? = null,
    onStart: (List<LatLon>, String) -> Unit,
    onOpenOffline: () -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val router = remember { BRouterClient(context) }

    var points by remember { mutableStateOf<List<PlanPoint>>(emptyList()) }
    var legs by remember { mutableStateOf<List<PlanLeg>>(emptyList()) }
    /** Το κομμάτι που δείχνει τις επιλογές του (το τελευταίο που μπήκε, ή όποιο πάτησες στη λίστα). */
    var activeLeg by remember { mutableStateOf<Int?>(null) }
    var type by remember { mutableStateOf(RouteType.FASTEST) }
    var avoidMotorways by remember { mutableStateOf(false) }
    var avoidTolls by remember { mutableStateOf(false) }
    var planTolls by remember { mutableStateOf<app.motonav.tolls.Tolls.Summary?>(null) }
    var tollsOpen by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    var savedId by remember { mutableStateOf(editId) }
    var name by remember { mutableStateOf("") }
    var showSave by remember { mutableStateOf(false) }
    var showOpen by remember { mutableStateOf(false) }
    var selectedPoint by remember { mutableStateOf<Int?>(null) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Place>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var panelH by remember { mutableStateOf(0) }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    var savedMsg by remember { mutableStateOf<String?>(null) }
    var showLegs by remember { mutableStateOf(false) }

    val totalM = legs.sumOf { it.route.lengthM }
    val totalS = legs.sumOf { it.route.durationS }
    val ascent = legs.sumOf { ElevationProfile.of(it.route)?.ascentM ?: 0.0 }

    fun here(): LatLon? = runCatching {
        val lm = context.getSystemService(LocationManager::class.java)
        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.FUSED_PROVIDER)
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }?.let { LatLon(it.latitude, it.longitude) }
    }.getOrNull()

    suspend fun options(a: LatLon, b: LatLon): List<Route> {
        val main = router.route(listOf(a, b), null, avoidMotorways, type, avoidTolls)
        val raw = runCatching { router.alternatives(listOf(a, b), null, avoidMotorways, type, avoidTolls) }.getOrDefault(emptyList())
        return listOf(main) + Alternatives.build(main, raw, max = 3).map { it.route }
    }

    fun fitAll() {
        val m = map ?: return
        val all = points.map { it.pos } + legs.flatMap { l -> l.options.flatMap { r -> r.points.filterIndexed { i, _ -> i % 10 == 0 } } }
        if (all.isEmpty()) return
        if (all.size == 1) {
            m.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(all[0].lat, all[0].lon), 13.0), 600)
            return
        }
        val b = LatLngBounds.Builder().apply { all.forEach { include(LatLng(it.lat, it.lon)) } }.build()
        val pad = with(density) { 48.dp.roundToPx() }
        val top = with(density) { 150.dp.roundToPx() }
        runCatching { m.animateCamera(CameraUpdateFactory.newLatLngBounds(b, pad, top, pad, panelH + pad), 700) }
    }

    /** Ξαναϋπολογίζει τα κομμάτια indexes (π.χ. μετά από αλλαγή τύπου ή σβήσιμο σημείου). */
    fun recompute(indexes: List<Int>, show: Int? = null) {
        job?.cancel()
        error = null
        if (indexes.isEmpty()) { fitAll(); return }
        busy = true
        job = scope.launch {
            try {
                for (i in indexes) {
                    val a = points.getOrNull(i)?.pos ?: continue
                    val b = points.getOrNull(i + 1)?.pos ?: continue
                    val opts = options(a, b)
                    legs = legs.toMutableList().also { l -> if (i < l.size) l[i] = PlanLeg(opts) else l += PlanLeg(opts) }
                }
                activeLeg = show?.takeIf { legs.getOrNull(it)?.options?.size ?: 0 > 1 }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: tr("Δεν βγήκε διαδρομή")
            } finally {
                busy = false
            }
            fitAll()
        }
    }

    fun addPoint(p: LatLon, n: String? = null) {
        if (busy) return
        selectedPoint = null
        points = points + PlanPoint(p, n)
        if (points.size >= 2) {
            legs = legs.take(points.size - 2)
            recompute(listOf(points.size - 2), show = points.size - 2)
        } else fitAll()
    }

    fun removePoint(i: Int) {
        if (busy || i !in points.indices) return
        selectedPoint = null
        activeLeg = null
        val newPts = points.toMutableList().also { it.removeAt(i) }
        val newLegs = legs.toMutableList()
        val redo = mutableListOf<Int>()
        when {
            newPts.size < 2 -> newLegs.clear()
            i == 0 -> newLegs.removeAt(0)
            i == points.lastIndex -> newLegs.removeAt(newLegs.lastIndex)
            else -> { newLegs.removeAt(i); newLegs.removeAt(i - 1); redo += i - 1 }
        }
        points = newPts
        // κενή θέση για το ενωμένο κομμάτι: μπαίνει προσωρινά το προηγούμενο, ξαναϋπολογίζεται αμέσως
        legs = if (redo.isNotEmpty()) newLegs.toMutableList().also { it.add(redo[0], legs[i - 1]) } else newLegs
        recompute(redo)
    }

    fun loadSaved(id: String) {
        val plan = SavedRoutes.plan(context, id) ?: return
        savedId = id
        name = SavedRoutes.list.firstOrNull { it.id == id }?.name ?: ""
        val opts = plan.second.split("|")
        type = runCatching { RouteType.valueOf(opts[0]) }.getOrDefault(RouteType.FASTEST)
        avoidMotorways = opts.getOrNull(1) == "m"
        avoidTolls = opts.getOrNull(2) == "t"
        points = plan.first.map { PlanPoint(it.first, it.second) }
        legs = emptyList()
        activeLeg = null
        recompute(points.indices.toList().dropLast(1))
    }

    // Διόδια στη διαδρομή (μοτοσικλέτα): όλα τα κομμάτια μαζί, μόλις τελειώσει ο υπολογισμός.
    LaunchedEffect(legs, avoidTolls, busy) {
        planTolls = null
        tollsOpen = false
        if (busy || legs.isEmpty() || avoidTolls || app.motonav.routing.Vehicle.car) return@LaunchedEffect
        kotlinx.coroutines.delay(800)
        val pts = ArrayList<LatLon>()
        legs.filter { it.options.isNotEmpty() }.forEach { l -> val p = l.route.points; pts.addAll(if (pts.isEmpty()) p else p.drop(1)) }
        if (pts.size < 2) return@LaunchedEffect
        val cum = DoubleArray(pts.size)
        for (i in 1 until pts.size) cum[i] = cum[i - 1] + Geo.distance(pts[i - 1], pts[i])
        val whole = app.motonav.routing.Route(pts, pts.map { null }, cum, emptyList(), 0.0)
        planTolls = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                app.motonav.tolls.Tolls.along(whole, app.motonav.tolls.Tolls.parse(app.motonav.net.Overpass.query(app.motonav.tolls.Tolls.query(whole), 60_000)))
            }.getOrNull()
        }
    }

    LaunchedEffect(Unit) {
        SavedRoutes.load(context)
        if (editId != null) loadSaved(editId)
    }

    // ---------------------------------------------------------------- χάρτης
    // TextureView: ζωγραφίζεται μέσα στην οθόνη και δεν «παγώνει» πάνω από τον κύριο χάρτη (που σταματάει όσο είμαστε εδώ).
    val mapView = remember {
        MapView(context, org.maplibre.android.maps.MapLibreMapOptions.createFromAttributes(context).textureMode(true)).apply {
            onCreate(null)
            // Ίδιο όριο με τον κύριο χάρτη: χωρίς αυτό ζωγραφίζει στα 120 και «κολλάει» 2–3″ στο σύρσιμο.
            setMaximumFps(30)
        }
    }
    DisposableEffect(Unit) {
        app.motonav.map.MapBus.plannerOpen = true
        onDispose { app.motonav.map.MapBus.plannerOpen = false }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(obs)
        mapView.onStart(); mapView.onResume()
        onDispose {
            lifecycle.removeObserver(obs)
            mapView.onPause(); mapView.onStop(); mapView.onDestroy()
        }
    }

    // Οι λειτουργίες που καλεί ο χάρτης (πάντα οι τωρινές).
    val onTap = remember { mutableStateOf<(LatLng, android.graphics.PointF) -> Unit>({ _, _ -> }) }
    onTap.value = { ll, pt ->
        val m = map
        val r = with(density) { 18.dp.toPx() }
        val box = android.graphics.RectF(pt.x - r, pt.y - r, pt.x + r, pt.y + r)
        val pHit = m?.queryRenderedFeatures(box, L_PTS)?.firstOrNull()?.getNumberProperty("i")?.toInt()
        val oHit = m?.queryRenderedFeatures(box, L_OPT, L_OPT_LABEL)?.firstOrNull()?.getNumberProperty("o")?.toInt()
        val al = activeLeg
        when {
            pHit != null -> selectedPoint = if (selectedPoint == pHit) null else pHit
            oHit != null && al != null -> {
                legs = legs.toMutableList().also { it[al] = it[al].copy(chosen = oHit) }
            }
            else -> addPoint(LatLon(ll.latitude, ll.longitude))
        }
    }

    Box(Modifier.fillMaxSize().background(c.base.bg)) {
        AndroidView(
            factory = {
                mapView.also { mv ->
                    mv.getMapAsync { m ->
                        m.uiSettings.isCompassEnabled = false
                        m.uiSettings.isRotateGesturesEnabled = false
                        m.uiSettings.isTiltGesturesEnabled = false
                        m.uiSettings.isAttributionEnabled = false
                        m.uiSettings.isLogoEnabled = false
                        val start = here()
                        val v = app.motonav.map.MapBus.visible
                        m.cameraPosition = when {
                            start != null -> CameraPosition.Builder().target(LatLng(start.lat, start.lon)).zoom(11.0).build()
                            v != null -> CameraPosition.Builder().target(LatLng((v[0] + v[2]) / 2, (v[1] + v[3]) / 2)).zoom(10.0).build()
                            else -> CameraPosition.Builder().target(LatLng(38.3, 23.6)).zoom(6.0).build()
                        }
                        m.addOnMapClickListener { ll ->
                            onTap.value(ll, m.projection.toScreenLocation(ll))
                            true
                        }
                        map = m
                    }
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        LaunchedEffect(map, c.base.isDark) {
            val m = map ?: return@LaunchedEffect
            style = null
            val url = if (c.base.isDark) "https://tiles.openfreemap.org/styles/dark" else "https://tiles.openfreemap.org/styles/liberty"
            m.setStyle(Style.Builder().fromUri(url)) { s ->
                if (c.base.isDark) MapContrast.apply(s)
                Terrain.apply(s, c.base.isDark, false, "", false, true)
                MapLabels.apply(s, false, app.motonav.i18n.Lang.english)
                installPlanLayers(s, c.accent.toArgb(), c.base.surface.toArgb(), c.base.text.toArgb(), if (c.base.isDark) 0xFF8A8F99.toInt() else 0xFF7A7F88.toInt())
                style = s
            }
        }
        LaunchedEffect(style, points, legs, activeLeg, selectedPoint) {
            val s = style ?: return@LaunchedEffect
            drawPlan(s, points.map { it.pos }, legs, activeLeg, selectedPoint)
        }

        // ---------------------------------------------------------------- πάνω: τίτλος + αναζήτηση
        Column(
            Modifier.fillMaxWidth().safeDrawingPadding().padding(horizontal = Space.md, vertical = Space.sm),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RideIconButton(Icons.AutoMirrored.Filled.ArrowBack, tr("Πίσω"), onBack, size = 48.dp)
                Spacer(Modifier.width(Space.sm))
                Surface(
                    shape = RoundedCornerShape(Radius.lg),
                    color = c.base.surface,
                    border = BorderStroke(1.dp, c.outline),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Box(Modifier.padding(horizontal = Space.md), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) Text(tr("Αναζήτηση σημείου…"), style = MotoType.body, color = c.base.textMuted)
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MotoType.body.copy(color = c.base.text),
                            cursorBrush = SolidColor(c.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                searching = true
                                scope.launch {
                                    val near = map?.cameraPosition?.target?.let { LatLon(it.latitude, it.longitude) }
                                    results = runCatching { PlaceSearch(tomtomKey).text(query, near, thorough = true) }.getOrDefault(emptyList())
                                    searching = false
                                }
                            }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Spacer(Modifier.width(Space.sm))
                SmallChip(tr("Άνοιγμα"), c.base.surface) { showOpen = !showOpen }
            }
            // αναζήτηση όσο γράφεις (μισό δευτερόλεπτο μετά το τελευταίο γράμμα)
            LaunchedEffect(query) {
                if (query.trim().length < 3) { results = emptyList(); return@LaunchedEffect }
                delay(500)
                searching = true
                val near = map?.cameraPosition?.target?.let { LatLon(it.latitude, it.longitude) }
                val ps = PlaceSearch(tomtomKey)
                results = runCatching { ps.text(query, near) }.getOrDefault(emptyList())
                searching = false
                if (results.isEmpty() && !RoutingData.online(context)) {
                    error = tr("Δεν βρέθηκε τίποτα χωρίς internet. Βρίσκω μόνο μέρη στην Ελλάδα και στις χώρες που έχεις κατεβάσει (Ρυθμίσεις → Χάρτης → Χάρτες χωρίς internet → Άλλες χώρες). Αλλιώς: ψάξ' το με internet και πάτα ★, ή πάτα κατευθείαν στον χάρτη.")
                }
                // Με internet αλλά βγήκαν μόνο τα «χωρίς internet»: να φαίνεται γιατί.
                if (results.isNotEmpty() && results.all { it.detail.contains(tr("χωρίς internet")) } && RoutingData.online(context)) {
                    error = ps.lastError?.let { trf("Η αναζήτηση online απέτυχε: {0}", it) }
                }
            }
            if (results.isNotEmpty() || searching) {
                Surface(shape = RoundedCornerShape(Radius.lg), color = c.base.surface, border = BorderStroke(1.dp, c.outline)) {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                        if (searching && results.isEmpty()) item {
                            Text(tr("Ψάχνω…"), style = MotoType.label, color = c.base.textMuted, modifier = Modifier.padding(Space.md))
                        }
                        itemsIndexed(results.take(8)) { _, p ->
                            Column(
                                Modifier.fillMaxWidth().clickable {
                                    addPoint(p.latLon, p.name)
                                    query = ""
                                    results = emptyList()
                                }.padding(horizontal = Space.md, vertical = Space.sm),
                            ) {
                                Text(p.name, style = MotoType.body, color = c.base.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (p.detail.isNotBlank()) Text(p.detail, style = MotoType.label, color = c.base.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            if (showOpen) {
                val mine = SavedRoutes.list.filter { SavedRoutes.hasPlan(context, it.id) }
                Surface(shape = RoundedCornerShape(Radius.lg), color = c.base.surface, border = BorderStroke(1.dp, c.outline)) {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 300.dp)) {
                        item {
                            Text(tr("Οι διαδρομές σου (από τον editor)"), style = MotoType.label, color = c.base.textMuted, modifier = Modifier.padding(Space.md))
                        }
                        if (mine.isEmpty()) item {
                            Text(tr("Δεν έχεις αποθηκεύσει ακόμα."), style = MotoType.body, color = c.base.text, modifier = Modifier.padding(horizontal = Space.md, vertical = Space.sm))
                        }
                        itemsIndexed(mine) { _, r ->
                            Row(
                                Modifier.fillMaxWidth().clickable { showOpen = false; loadSaved(r.id) }.padding(horizontal = Space.md, vertical = Space.sm),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(r.name, style = MotoType.body, color = c.base.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(km(r.lengthM), style = MotoType.label, color = c.base.textMuted)
                            }
                        }
                    }
                }
            }
        }

        // ---------------------------------------------------------------- κάτω: λιτό πινακάκι
        Surface(
            shape = RoundedCornerShape(topStart = Radius.lg, topEnd = Radius.lg),
            color = c.base.surface,
            border = BorderStroke(1.dp, c.outline),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { panelH = it.height },
        ) {
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Space.lg, vertical = Space.md),
                verticalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                // Σύνολο (πάτημα: τα κομμάτια ένα-ένα)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.sm)).clickable(enabled = legs.size >= 2) { showLegs = !showLegs },
                ) {
                    Text(if (legs.isEmpty()) "0 km" else km(totalM), style = MotoType.title.copy(fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold), color = c.base.text)
                    if (legs.isNotEmpty()) {
                        Spacer(Modifier.width(Space.md))
                        Text(dur(totalS), style = MotoType.title, color = c.accent)
                        if (ascent >= 10) {
                            Spacer(Modifier.width(Space.md))
                            Text("↑ ${ascent.roundToInt()} m", style = MotoType.label, color = c.base.textMuted)
                        }
                    }
                    // Διόδια όλης της διαδρομής, όπως στην κάρτα προορισμού (πάτημα: κάθε σταθμός με την τιμή του).
                    planTolls?.takeIf { it.tolls.isNotEmpty() && !busy }?.let { t ->
                        Spacer(Modifier.width(Space.md))
                        TollBubble(t, tollsOpen, { tollsOpen = it })
                    }
                    Spacer(Modifier.weight(1f))
                    when {
                        busy -> Text(tr("Υπολογίζω…"), style = MotoType.label, color = c.base.textMuted)
                        legs.size >= 2 -> Surface(
                            shape = RoundedCornerShape(50),
                            color = if (showLegs) c.accent else c.base.surface2,
                            border = BorderStroke(1.dp, if (showLegs) c.accent else c.outline),
                            onClick = { showLegs = !showLegs },
                        ) {
                            Text(
                                trf("{0} κομμάτια", legs.size) + if (showLegs) "  ▴" else "  ▾",
                                style = MotoType.label,
                                color = if (showLegs) c.onAccent else c.base.text,
                                modifier = Modifier.padding(horizontal = Space.md, vertical = 6.dp),
                            )
                        }
                    }
                }
                if (points.size < 2) {
                    Text(
                        if (points.isEmpty()) tr("Πάτα στον χάρτη το σημείο εκκίνησης.")
                        else tr("Πάτα το επόμενο σημείο: βγαίνουν εναλλακτικές για να διαλέξεις."),
                        style = MotoType.label.copy(fontWeight = FontWeight.Normal),
                        color = c.base.textMuted,
                    )
                }
                error?.let { Text(it, style = MotoType.label, color = c.accent) }

                // Σημείο που πάτησες: σβήσιμο
                selectedPoint?.let { sp ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Text(
                            trf("Σημείο {0}", sp + 1) + (points.getOrNull(sp)?.name?.let { " · $it" } ?: ""),
                            style = MotoType.body, color = c.base.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        SmallChip(tr("Σβήσε"), c.accent, textColor = c.onAccent) { removePoint(sp) }
                        SmallChip("✕", c.base.surface2) { selectedPoint = null }
                    }
                }

                // Τα κομμάτια ένα-ένα (πάτημα = οι εναλλακτικές του στον χάρτη)
                if (showLegs && legs.size >= 2) {
                    Column(Modifier.heightIn(max = 132.dp).verticalScroll(rememberScrollState())) {
                        legs.forEachIndexed { i, l ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.sm))
                                    .clickable { activeLeg = if (activeLeg == i) null else i }
                                    .background(if (activeLeg == i) c.base.surface2 else androidx.compose.ui.graphics.Color.Transparent)
                                    .padding(vertical = 3.dp, horizontal = Space.xs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("${i + 1} → ${i + 2}", style = MotoType.label, color = c.accent, modifier = Modifier.width(56.dp))
                                Text(points.getOrNull(i + 1)?.name ?: "", style = MotoType.label.copy(fontWeight = FontWeight.Normal), color = c.base.textMuted,
                                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(km(l.route.lengthM) + " · " + dur(l.route.durationS), style = MotoType.label, color = c.base.text)
                            }
                        }
                    }
                }

                // Τύπος (όπως στην κάρτα διαδρομής) και αποφυγές
                Row(horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    fun setType(t: RouteType) { if (type != t && !busy) { type = t; activeLeg = null; recompute(legs.indices.toList()) } }
                    RouteTypeButton(app.motonav.R.drawable.ic_route_fast, tr("Γρήγορη"), type == RouteType.FASTEST, tr("Γρήγορη")) { setType(RouteType.FASTEST) }
                    RouteTypeButton(app.motonav.R.drawable.ic_route_twisty, tr("Στροφές"), type == RouteType.TWISTY, tr("Στροφές")) { setType(RouteType.TWISTY) }
                    if (!app.motonav.routing.Vehicle.car) RouteTypeButton(app.motonav.R.drawable.ic_route_dirt, tr("Χώμα"), type == RouteType.DIRT, tr("Χώμα")) { setType(RouteType.DIRT) }
                    Spacer(Modifier.weight(1f))
                    AvoidButton(app.motonav.R.drawable.ic_motorway, tr("Χωρίς αυτοκινητόδρομους"), avoidMotorways, tr("Εθνικές")) {
                        if (!busy) { avoidMotorways = !avoidMotorways; activeLeg = null; recompute(legs.indices.toList()) }
                    }
                    AvoidButton(app.motonav.R.drawable.ic_toll, tr("Χωρίς διόδια"), avoidTolls, tr("Διόδια")) {
                        if (!busy) { avoidTolls = !avoidTolls; activeLeg = null; recompute(legs.indices.toList()) }
                    }
                }

                // Εργαλεία: μόνο εικονίδια
                Row(horizontalArrangement = Arrangement.spacedBy(Space.xs), modifier = Modifier.fillMaxWidth()) {
                    ToolButton(Icons.Filled.LocationOn, tr("Από εδώ"), Modifier.weight(1f)) {
                        val h = here()
                        if (h == null) error = tr("Δεν ξέρω ακόμα πού είσαι (άνοιξε το GPS).")
                        else if (points.isEmpty()) addPoint(h, tr("Η θέση σου"))
                        else if (!busy) {
                            points = listOf(PlanPoint(h, tr("Η θέση σου"))) + points
                            legs = if (legs.isEmpty()) emptyList() else listOf(legs[0]) + legs
                            recompute(listOf(0), show = 0)
                        }
                    }
                    ToolButton(null, tr("↶ Αναίρεση"), Modifier.weight(1f), glyph = "↶", enabled = points.isNotEmpty()) { removePoint(points.lastIndex) }
                    ToolButton(Icons.Filled.Refresh, tr("Κυκλική (πίσω στην αρχή)"), Modifier.weight(1f), enabled = points.size >= 2) {
                        addPoint(points.first().pos, points.first().name)
                    }
                    ToolButton(null, tr("Ανάποδα"), Modifier.weight(1f), glyph = "⇅", enabled = points.size >= 2) {
                        if (!busy) {
                            points = points.reversed(); legs = emptyList(); activeLeg = null
                            recompute(points.indices.toList().dropLast(1))
                        }
                    }
                    ToolButton(null, tr("Όλη η διαδρομή"), Modifier.weight(1f), glyph = "⤢", enabled = points.isNotEmpty()) { fitAll() }
                    ToolButton(Icons.Filled.Delete, tr("Καθάρισμα"), Modifier.weight(1f), enabled = points.isNotEmpty()) {
                        job?.cancel(); busy = false
                        points = emptyList(); legs = emptyList(); activeLeg = null; selectedPoint = null; savedId = null; name = ""; error = null
                    }
                }

                // Χωρίς internet: δεδομένα διαδρομών για όσα τετράγωνα περνάει
                val line = remember(legs) { legs.flatMap { it.route.points } }
                val sample = remember(line) { if (line.size < 2) emptyList() else line.filterIndexed { i, _ -> i % 20 == 0 } + line.last() }
                if (sample.size >= 2 && !RoutingData.covers(context, sample)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("Για χωρίς internet λείπουν δεδομένα διαδρομών σε μέρος της."), style = MotoType.label.copy(fontWeight = FontWeight.Normal),
                            color = c.base.textMuted, modifier = Modifier.weight(1f))
                        SmallChip(tr("Κατέβασε"), c.base.surface2) {
                            val missing = RoutingData.tilesFor(sample).filterNot { RoutingData.has(context, it) }
                            if (missing.isNotEmpty()) RoutingData.download(context, missing)
                            onOpenOffline()
                        }
                    }
                }

                savedMsg?.let { Text(it, style = MotoType.label, color = c.accent) }

                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
                    ToolButton(Icons.Filled.Star, tr("Αποθήκευση"), Modifier.size(Touch.min), enabled = legs.isNotEmpty() && !busy) { showSave = true }
                    SmallChip(tr("Ξεκίνα"), c.accent, textColor = c.onAccent, modifier = Modifier.weight(1f), height = Touch.min) {
                        if (legs.isNotEmpty() && !busy) onStart(line, name.ifBlank { tr("Η διαδρομή μου") })
                    }
                }
            }
        }

        if (showSave) {
            androidx.compose.ui.window.Dialog(onDismissRequest = { showSave = false }) {
                Surface(shape = RoundedCornerShape(Radius.lg), color = c.base.surface) {
                    Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                        Text(tr("Όνομα διαδρομής"), style = MotoType.title, color = c.base.text)
                        Surface(shape = RoundedCornerShape(Radius.md), color = c.base.surface2, border = BorderStroke(1.dp, c.outline)) {
                            Box(Modifier.fillMaxWidth().padding(Space.md)) {
                                if (name.isEmpty()) Text(tr("π.χ. Βόλτα στην Πάρνηθα"), style = MotoType.body, color = c.base.textMuted)
                                BasicTextField(name, { name = it.take(40) }, singleLine = true, textStyle = MotoType.body.copy(color = c.base.text),
                                    cursorBrush = SolidColor(c.accent), modifier = Modifier.fillMaxWidth())
                            }
                        }
                        Text(trf("{0} · {1} · {2} σημεία", km(totalM), dur(totalS), points.size), style = MotoType.label, color = c.base.textMuted)
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                            SmallChip(tr("Άκυρο"), c.base.surface2, modifier = Modifier.weight(1f), height = Touch.min) { showSave = false }
                            SmallChip(tr("Αποθήκευση"), c.accent, textColor = c.onAccent, modifier = Modifier.weight(1f), height = Touch.min) {
                                val all = legs.flatMap { it.route.points }
                                val ele = legs.flatMap { it.route.elevations }
                                val r = SavedRoutes.savePlanned(
                                    context, name.ifBlank { tr("Η διαδρομή μου") }, all, ele, totalM,
                                    points.map { it.pos to it.name }, type.name + "|" + (if (avoidMotorways) "m" else "") + "|" + (if (avoidTolls) "t" else ""), replaceId = savedId,
                                )
                                if (r != null) {
                                    savedId = r.id
                                    name = r.name
                                    savedMsg = trf("Αποθηκεύτηκε: «{0}». Τη βρίσκεις στα Αγαπημένα → Διαδρομές, και εδώ στο «Άνοιγμα».", r.name)
                                }
                                showSave = false
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- βοηθητικά

private val el = Locale("el", "GR")

private fun km(m: Double): String = when {
    m < 1000 -> "${(m / 10.0).roundToInt() * 10} m"
    m < 100_000 -> String.format(el, "%.1f km", m / 1000.0)
    else -> "${(m / 1000.0).roundToInt()} km"
}

private fun dur(s: Double): String {
    val min = (s / 60.0).roundToInt().coerceAtLeast(1)
    return if (min < 60) "$min′" else trf("{0}ώ {1}′", min / 60, min % 60)
}

/** Τετράγωνο κουμπί με εικονίδιο (ή σύμβολο), όπως τα κουμπιά της κάρτας διαδρομής. */
@Composable
private fun ToolButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    description: String,
    modifier: Modifier = Modifier,
    glyph: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val c = LocalAppColors.current
    val fg = if (enabled) c.base.text else c.base.textMuted.copy(alpha = 0.5f)
    Surface(
        shape = RoundedCornerShape(Radius.md),
        color = c.base.surface2,
        border = BorderStroke(1.dp, c.outline),
        onClick = { if (enabled) onClick() },
        modifier = modifier.height(44.dp).semantics { contentDescription = description },
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (icon != null) androidx.compose.material3.Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
            else Text(glyph ?: "", style = MotoType.title, color = fg)
        }
    }
}

@Composable
private fun SmallChip(
    text: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    textColor: androidx.compose.ui.graphics.Color = LocalAppColors.current.base.text,
    height: androidx.compose.ui.unit.Dp = 40.dp,
    onClick: () -> Unit,
) {
    val c = LocalAppColors.current
    Surface(
        shape = RoundedCornerShape(Radius.md),
        color = color,
        border = BorderStroke(1.dp, c.outline.copy(alpha = 0.6f)),
        onClick = onClick,
        modifier = modifier.height(height),
    ) {
        Box(Modifier.padding(horizontal = Space.md), contentAlignment = Alignment.Center) {
            Text(text, style = MotoType.label, color = textColor, maxLines = 1)
        }
    }
}

private fun installPlanLayers(s: Style, accent: Int, surface: Int, text: Int, alt: Int) {
    if (s.getSource(SRC_LINE) == null) s.addSource(GeoJsonSource(SRC_LINE))
    if (s.getSource(SRC_OPT) == null) s.addSource(GeoJsonSource(SRC_OPT))
    if (s.getSource(SRC_OPT_LABEL) == null) s.addSource(GeoJsonSource(SRC_OPT_LABEL))
    if (s.getSource(SRC_PTS) == null) s.addSource(GeoJsonSource(SRC_PTS))
    if (s.getSource(SRC_GAP) == null) s.addSource(GeoJsonSource(SRC_GAP))
    // Όπου δεν υπάρχει δρόμος ως το σημείο: διακεκομμένη.
    s.addLayer(
        LineLayer(L_GAP, SRC_GAP).withProperties(
            PropertyFactory.lineColor(accent),
            PropertyFactory.lineWidth(4f),
            PropertyFactory.lineDasharray(arrayOf(1.2f, 1.2f)),
        ),
    )
    s.addLayer(
        LineLayer(L_OPT, SRC_OPT).withProperties(
            PropertyFactory.lineColor(alt),
            PropertyFactory.lineWidth(9f),
            PropertyFactory.lineOpacity(0.85f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    s.addLayer(
        LineLayer(L_LINE_CASING, SRC_LINE).withProperties(
            PropertyFactory.lineColor(0xFF000000.toInt()),
            PropertyFactory.lineWidth(10f),
            PropertyFactory.lineOpacity(0.5f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    s.addLayer(
        LineLayer(L_LINE, SRC_LINE).withProperties(
            PropertyFactory.lineColor(accent),
            PropertyFactory.lineWidth(6f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    s.addLayer(
        SymbolLayer(L_OPT_LABEL, SRC_OPT_LABEL).withProperties(
            PropertyFactory.textField(Expression.get("label")),
            PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
            PropertyFactory.textSize(14f),
            PropertyFactory.textColor(text),
            PropertyFactory.textHaloColor(surface),
            PropertyFactory.textHaloWidth(3f),
            PropertyFactory.textAllowOverlap(true),
            PropertyFactory.textIgnorePlacement(true),
        ),
    )
    s.addLayer(
        CircleLayer(L_PTS, SRC_PTS).withProperties(
            PropertyFactory.circleRadius(Expression.switchCase(Expression.get("sel"), Expression.literal(15f), Expression.literal(12f))),
            PropertyFactory.circleColor(Expression.switchCase(Expression.get("first"), Expression.color(0xFF2E9E5B.toInt()), Expression.color(accent))),
            PropertyFactory.circleStrokeColor(0xFFFFFFFF.toInt()),
            PropertyFactory.circleStrokeWidth(Expression.switchCase(Expression.get("sel"), Expression.literal(4f), Expression.literal(2.5f))),
        ),
    )
    s.addLayer(
        SymbolLayer(L_PTS_NUM, SRC_PTS).withProperties(
            PropertyFactory.textField(Expression.get("n")),
            PropertyFactory.textFont(arrayOf("Noto Sans Bold")),
            PropertyFactory.textSize(13f),
            PropertyFactory.textColor(0xFFFFFFFF.toInt()),
            PropertyFactory.textAllowOverlap(true),
            PropertyFactory.textIgnorePlacement(true),
        ),
    )
}

private fun line(r: Route): LineString = LineString.fromLngLats(r.points.map { Point.fromLngLat(it.lon, it.lat) })

private fun drawPlan(s: Style, pts: List<LatLon>, legs: List<PlanLeg>, active: Int?, selected: Int?) {
    (s.getSource(SRC_LINE) as? GeoJsonSource)?.setGeoJson(
        FeatureCollection.fromFeatures(legs.filter { it.options.isNotEmpty() }.map { Feature.fromGeometry(line(it.route)) }),
    )
    // Κενά ανάμεσα στο σημείο που πάτησες και στο πού ξεκινάει/τελειώνει ο δρόμος (> 30 m).
    (s.getSource(SRC_GAP) as? GeoJsonSource)?.setGeoJson(
        FeatureCollection.fromFeatures(legs.withIndex().filter { it.value.options.isNotEmpty() }.flatMap { (i, l) ->
            val r = l.route
            listOfNotNull(pts.getOrNull(i)?.let { it to r.points.first() }, pts.getOrNull(i + 1)?.let { r.points.last() to it })
                .filter { (a, b) -> Geo.distance(a, b) > 30.0 }
                .map { (a, b) -> Feature.fromGeometry(LineString.fromLngLats(listOf(Point.fromLngLat(a.lon, a.lat), Point.fromLngLat(b.lon, b.lat)))) }
        }),
    )
    val leg = active?.let { legs.getOrNull(it) }
    val others = leg?.options?.withIndex()?.filter { it.index != leg.chosen }.orEmpty()
    (s.getSource(SRC_OPT) as? GeoJsonSource)?.setGeoJson(
        FeatureCollection.fromFeatures(others.map { (i, r) -> Feature.fromGeometry(line(r)).apply { addNumberProperty("o", i) } }),
    )
    (s.getSource(SRC_OPT_LABEL) as? GeoJsonSource)?.setGeoJson(
        FeatureCollection.fromFeatures(others.mapNotNull { (i, r) ->
            val main = leg?.options?.firstOrNull() ?: return@mapNotNull null
            val at = r.pointAt(r.lengthM * 0.5)
            val d = Alternatives.deltaLabel(r.durationS, main.durationS)
            Feature.fromGeometry(Point.fromLngLat(at.lon, at.lat)).apply {
                addNumberProperty("o", i)
                addStringProperty("label", (if (d.isBlank()) "" else "$d · ") + km(r.lengthM))
            }
        }),
    )
    // κυκλική: το τελευταίο σημείο πάνω στο πρώτο δεν ξαναζωγραφίζεται
    val loopEnd = pts.size >= 3 && Geo.distance(pts.first(), pts.last()) < 5
    (s.getSource(SRC_PTS) as? GeoJsonSource)?.setGeoJson(
        FeatureCollection.fromFeatures(pts.mapIndexedNotNull { i, p ->
            if (loopEnd && i == pts.lastIndex) return@mapIndexedNotNull null
            Feature.fromGeometry(Point.fromLngLat(p.lon, p.lat)).apply {
                addNumberProperty("i", i)
                addStringProperty("n", "${i + 1}")
                addBooleanProperty("first", i == 0)
                addBooleanProperty("sel", i == selected)
            }
        }),
    )
}
