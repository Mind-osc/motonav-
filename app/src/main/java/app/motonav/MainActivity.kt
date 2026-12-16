package app.motonav

import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.lifecycle.lifecycleScope
import app.motonav.nav.NavBus
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import app.motonav.data.DisplayPrefs
import app.motonav.data.SettingsRepo
import app.motonav.ui.SettingsScreen
import app.motonav.ui.TripLogScreen
import app.motonav.geo.LatLon
import app.motonav.ui.MapScreen
import app.motonav.ui.theme.MotoTheme
import app.motonav.ui.theme.ThemeMode
import app.motonav.ui.theme.rememberAutoDark
import app.motonav.ui.theme.ThemeSettings
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import org.maplibre.android.MapLibre

class MainActivity : ComponentActivity() {
    /** Μικρό παράθυρο πάνω από άλλες εφαρμογές (picture-in-picture). */
    private var inPip by mutableStateOf(false)

    private fun pipParams(auto: Boolean): PictureInPictureParams =
        PictureInPictureParams.Builder().setAspectRatio(Rational(3, 4)).apply {
            if (Build.VERSION.SDK_INT >= 31) {
                setAutoEnterEnabled(auto)
                setSeamlessResizeEnabled(false)
            }
        }.build()

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Android 12+: μπαίνει μόνο του (setAutoEnterEnabled). Παλιότερα: εδώ.
        if (Build.VERSION.SDK_INT < 31 && NavBus.navigating.value) {
            runCatching { enterPictureInPictureMode(pipParams(false)) }
        }
    }

    private var lastOrientation = -1

    override fun onConfigurationChanged(newConfig: Configuration) {
        // Πριν ο χάρτης πάρει το νέο μέγεθος: κλίση στο 0 (ελαφρύ πρώτο καρέ, αλλιώς πάγωμα 3–5″ με 56°).
        if (lastOrientation != -1 && newConfig.orientation != lastOrientation) app.motonav.ui.RotationBus.beforeResize?.invoke()
        lastOrientation = newConfig.orientation
        super.onConfigurationChanged(newConfig)
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
    }

    /** Άνοιξε από QR/link παρέας: δείχνουμε την οθόνη της παρέας. */
    private var openGroup by mutableStateOf(false)

    private fun handleLink(intent: android.content.Intent?) {
        val data = intent?.data?.toString() ?: return
        if (data.startsWith("motonav://join")) {
            app.motonav.group.GroupLink.join(data)
            openGroup = true
        }
    }

    /** Χειριστήριο τιμονιού: τα πλήκτρα του γίνονται ενέργειες στον χάρτη (Ρυθμίσεις → Χειριστήριο τιμονιού). */
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        val handled = app.motonav.nav.KeyBus.onKey(event) { text ->
            kotlinx.coroutines.MainScope().launch { SettingsRepo(applicationContext).saveKeyMap(text) }
        }
        return handled || super.dispatchKeyEvent(event)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleLink(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Μετρητής καρέ (διάγνωση γυαλιού): ο χρόνος κάθε καρέ από το Android, μαζί με τον χρόνο της κάρτας γραφικών.
        window.addOnFrameMetricsAvailableListener({ _, m, _ ->
            if (app.motonav.ui.theme.Glass.meter) {
                val gpu = if (android.os.Build.VERSION.SDK_INT >= 31) m.getMetric(android.view.FrameMetrics.GPU_DURATION) else 0L
                val tot = m.getMetric(android.view.FrameMetrics.TOTAL_DURATION)
                runOnUiThread { app.motonav.ui.theme.Glass.onFrame(tot, gpu) }
            }
        }, android.os.Handler(android.os.Looper.getMainLooper()))
        super.onCreate(savedInstanceState)
        lastOrientation = resources.configuration.orientation
        app.motonav.group.GroupLink.init(applicationContext)
        handleLink(intent)
        if (Build.VERSION.SDK_INT >= 31) {
            lifecycleScope.launch {
                NavBus.navigating.collect { nav -> runCatching { setPictureInPictureParams(pipParams(nav)) } }
            }
        }
        enableEdgeToEdge()
        // Η οθόνη μένει αναμμένη μόνο στην πλοήγηση ή όταν κινείσαι (το ρυθμίζει ο χάρτης).
        MapLibre.getInstance(this)
        app.motonav.search.OfflineGazetteer.init(applicationContext)
        app.motonav.search.OfflineCross.init(applicationContext)
        app.motonav.trips.TripMeter.init(applicationContext)
        app.motonav.data.ImportedPois.init(applicationContext)
        app.motonav.routing.NoGoAreas.init(applicationContext)
        app.motonav.safety.FallPrefs.init(applicationContext)
        app.motonav.ui.theme.IconTheme.init(applicationContext)
        val repo = SettingsRepo(applicationContext)
        // Μόνο σε debug build (για τα screenshots του README από emulator): ρυθμίσεις από το intent.
        val shot = if (BuildConfig.DEBUG) intent?.extras?.takeIf { it.containsKey("sw_shot") } else null
        if (shot != null) app.motonav.ui.Onboarding.markDone(applicationContext)
        shot?.getString("sw_lang")?.let { app.motonav.i18n.Lang.set(applicationContext, if (it == "en") app.motonav.i18n.Lang.ENGLISH else app.motonav.i18n.Lang.GREEK) }

        setContent {
            val settings by repo.theme.collectAsStateWithLifecycle(initialValue = ThemeSettings())
            val display by repo.display.collectAsStateWithLifecycle(initialValue = DisplayPrefs())
            val scope = rememberCoroutineScope()
            var showSettings by rememberSaveable { mutableStateOf(false) }
            var showAppearance by rememberSaveable { mutableStateOf(false) }
            var showTrips by rememberSaveable { mutableStateOf(false) }
            var showOffline by rememberSaveable { mutableStateOf(false) }
            // Από την κάρτα διαδρομής («Δεδομένα διαδρομών»).
            androidx.compose.runtime.LaunchedEffect(app.motonav.routing.RoutingData.openOfflineScreen) {
                if (app.motonav.routing.RoutingData.openOfflineScreen) {
                    showOffline = true
                    app.motonav.routing.RoutingData.openOfflineScreen = false
                }
            }
            var showMarker by rememberSaveable { mutableStateOf(false) }
            var showGroup by rememberSaveable { mutableStateOf(false) }
            var showBookmarks by rememberSaveable { mutableStateOf(false) }
            var showPlanner by rememberSaveable { mutableStateOf(false) }
            var plannerEdit by rememberSaveable { mutableStateOf<String?>(null) }
            var settingsPage by rememberSaveable { mutableStateOf("main") }
            val ctxApp = this@MainActivity
            var offlineNext by remember { mutableStateOf<(() -> Unit)?>(null) }
            var showOnboarding by rememberSaveable { mutableStateOf(shot == null && app.motonav.ui.Onboarding.shouldShow(ctxApp)) }
            if (shot != null) androidx.compose.runtime.LaunchedEffect(Unit) {
                // Δύο φορές: η εφαρμογή γράφει κι αυτή τις ρυθμίσεις στο ξεκίνημα και μπορεί να τις ξαναγράψει.
                repeat(3) { n ->
                    if (n > 0) kotlinx.coroutines.delay(4000)
                    val t = repo.theme.first()
                    val d = repo.display.first()
                    repo.save(t.copy(accentPreset = shot.getInt("sw_accent", t.accentPreset), mode = shot.getString("sw_mode")?.let { ThemeMode.valueOf(it) } ?: t.mode))
                    repo.saveDisplay(d.copy(
                        tankRangeKm = shot.getInt("sw_range", 0),
                        mapPoiCats = shot.getString("sw_pois")?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
                        mapStyle = shot.getString("sw_style") ?: "",
                    ))
                    if (n == 0) shot.getString("sw_settings")?.let { settingsPage = it; showSettings = true }
                }
                shot.getString("sw_dest")?.split(',')?.takeIf { it.size >= 2 }?.let { parts ->
                    repeat(120) {
                        val sess = app.motonav.car.CarBridge.phoneSession
                        if (sess != null) { kotlinx.coroutines.delay(3000); sess.pick(LatLon(parts[0].toDouble(), parts[1].toDouble()), parts.getOrNull(2)); return@LaunchedEffect }
                        kotlinx.coroutines.delay(500)
                    }
                }
            }
            if (openGroup) { showGroup = true; openGroup = false }
            val marker by repo.marker.collectAsStateWithLifecycle(initialValue = app.motonav.ui.MarkerPrefs())
            var shownTrack by remember { mutableStateOf<List<LatLon>?>(null) }

            val autoDark = rememberAutoDark(
                enabled = settings.mode == ThemeMode.AUTO &&
                    androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateAsState().value
                        .isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED),
            )
            // Κρύβουμε τη γραμμή του κινητού στον χάρτη (φαίνεται για λίγο αν σύρεις από πάνω).
            val overlay = showSettings || showAppearance || showTrips || showOffline || showMarker || showGroup || showBookmarks || showPlanner
            app.motonav.nav.KeyBus.overlay = overlay
            androidx.compose.runtime.LaunchedEffect(display.keyMap) { app.motonav.nav.KeyBus.load(display.keyMap) }
            // Και σε κάθε περιστροφή: το Android ξαναδείχνει τη γραμμή του και έπεφτε πάνω στη δική μας.
            val orientation = androidx.compose.ui.platform.LocalConfiguration.current.orientation
            androidx.compose.runtime.LaunchedEffect(display.customStatus, overlay, inPip, orientation) {
                val ctl = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                ctl.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (display.customStatus && !overlay && !inPip) {
                    ctl.hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
                    // Ξανά μετά το τέλος της περιστροφής, γιατί τότε την ξαναβγάζει.
                    kotlinx.coroutines.delay(600)
                    ctl.hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
                } else ctl.show(androidx.core.view.WindowInsetsCompat.Type.statusBars())
            }
            // Μέγεθος όλου του UI (Ρυθμίσεις → Στον χάρτη): μεγαλώνει/μικραίνει κουμπιά και κείμενα, όχι τον χάρτη.
            val baseDensity = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(baseDensity.density * display.uiScale, baseDensity.fontScale),
            ) {
            MotoTheme(settings, autoDark) {
                val glassDensity = androidx.compose.ui.platform.LocalDensity.current.density
                androidx.compose.runtime.LaunchedEffect(settings.glassLiquid, settings.glass) {
                    app.motonav.ui.theme.Glass.liquid = settings.glass && settings.glassLiquid
                }
                androidx.compose.runtime.LaunchedEffect(settings.glassFrost, glassDensity) {
                    app.motonav.ui.theme.Glass.blurPx = app.motonav.ui.theme.Glass.blurFor(settings.glassFrost, glassDensity)
                }
                var crashText by remember { mutableStateOf(CrashLog.pending) }
                crashText?.let { txt ->
                    val ctx = androidx.compose.ui.platform.LocalContext.current
                    val clip = androidx.compose.ui.platform.LocalClipboardManager.current
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { CrashLog.clear(); crashText = null },
                        title = { androidx.compose.material3.Text(app.motonav.i18n.tr("Η εφαρμογή έκλεισε απρόσμενα")) },
                        text = {
                            androidx.compose.foundation.layout.Column {
                                androidx.compose.material3.Text(app.motonav.i18n.tr("Στείλε μου αυτό το κείμενο για να βρούμε τι έφταιξε."))
                                androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
                                androidx.compose.foundation.layout.Box(
                                    Modifier.heightIn(max = 320.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()),
                                ) {
                                    androidx.compose.material3.Text(txt, fontSize = androidx.compose.ui.unit.TextUnit(10f, androidx.compose.ui.unit.TextUnitType.Sp), fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                                }
                            }
                        },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = {
                                val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                                    .putExtra(android.content.Intent.EXTRA_SUBJECT, "Streetwolf crash")
                                    .putExtra(android.content.Intent.EXTRA_TEXT, txt)
                                runCatching { ctx.startActivity(android.content.Intent.createChooser(send, null)) }
                            }) { androidx.compose.material3.Text(app.motonav.i18n.tr("Αποστολή")) }
                        },
                        dismissButton = {
                            androidx.compose.foundation.layout.Row {
                                androidx.compose.material3.TextButton(onClick = { clip.setText(androidx.compose.ui.text.AnnotatedString(txt)) }) {
                                    androidx.compose.material3.Text(app.motonav.i18n.tr("Αντιγραφή"))
                                }
                                androidx.compose.material3.TextButton(onClick = { CrashLog.clear(); crashText = null }) {
                                    androidx.compose.material3.Text(app.motonav.i18n.tr("Κλείσιμο"))
                                }
                            }
                        },
                    )
                }
                Box(Modifier.fillMaxSize()) {
                    // Ο χάρτης μένει πάντα ζωντανός από κάτω, για να μη ξαναφορτώνει.
                    MapScreen(
                        display = display,
                        onOpenSettings = { settingsPage = "main"; showSettings = true },
                        onOpenOffline = { showOffline = true },
                        shownTrack = shownTrack,
                        onClearTrack = { shownTrack = null },
                        pip = inPip,
                    )
                    // Γυάλινο στυλ: οι οθόνες πάνω από τον χάρτη παίρνουν θολό, κορεσμένο χάρτη από πίσω.
                    Box(Modifier.fillMaxSize().then(with(app.motonav.ui.theme.Glass) { Modifier.glassHost(drawMap = false, hasContent = !inPip && (showSettings || showGroup || showBookmarks || showPlanner || showOffline || showTrips || showOnboarding || offlineNext != null), level = 1) })) {
                    androidx.compose.runtime.CompositionLocalProvider(app.motonav.ui.theme.Glass.LocalLevel provides 1) {
                    if (showSettings && !inPip) { app.motonav.ui.Covered(showGroup || showBookmarks || showPlanner || showOffline || showTrips || showOnboarding || offlineNext != null) {
                        SettingsScreen(
                            display = display,
                            onDisplayChange = { d -> scope.launch { repo.saveDisplay(d) } },
                            theme = settings,
                            onThemeChange = { t -> scope.launch { repo.save(t) } },
                            marker = marker,
                            onMarkerChange = { m -> scope.launch { repo.saveMarker(m) } },
                            onOpenTrips = { showTrips = true },
                            onOpenOffline = { showOffline = true },
                            onOpenGroup = { showGroup = true },
                            onOpenBookmarks = { showBookmarks = true },
                            onOpenPlanner = { plannerEdit = null; showPlanner = true },
                            onOpenOnboarding = { showOnboarding = true },
                            page = settingsPage,
                            onPage = { settingsPage = it },
                            onOpenMapOptions = { showSettings = false; app.motonav.ui.MapOptionsUi.open = true },
                            onBack = { showSettings = false },
                        )
                    } }
                    if (showGroup && !inPip) { app.motonav.ui.Covered(showBookmarks || showPlanner || showOffline || showTrips || showOnboarding || offlineNext != null) {
                        val ctx = this@MainActivity
                        app.motonav.ui.GroupScreen(
                            onScan = {
                                runCatching {
                                    val opts = com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions.Builder()
                                        .setBarcodeFormats(com.google.mlkit.vision.barcode.common.Barcode.FORMAT_QR_CODE)
                                        .build()
                                    com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(ctx, opts).startScan()
                                        .addOnSuccessListener { b -> b.rawValue?.let { app.motonav.group.GroupLink.join(it) } }
                                }
                            },
                            onBack = { showGroup = false },
                        )
                    } }
                    if (showBookmarks && !inPip) { app.motonav.ui.Covered(showPlanner || showOffline || showTrips || showOnboarding || offlineNext != null) {
                        app.motonav.ui.BookmarksScreen(
                            onGo = { p ->
                                app.motonav.car.CarBridge.phoneSession?.pick(p.latLon, p.name)
                                showBookmarks = false
                                showSettings = false
                            },
                            onBack = { showBookmarks = false },
                            onFollowRoute = { r ->
                                val pts = app.motonav.trips.SavedRoutes.points(applicationContext, r.id)
                                if (pts.size >= 2) app.motonav.car.CarBridge.phoneSession?.followTrack(pts, r.name)
                                showBookmarks = false
                                showSettings = false
                            },
                            onEditRoute = { r -> plannerEdit = r.id; showPlanner = true; showBookmarks = false },
                        )
                    } }
                    if (showPlanner && !inPip) { app.motonav.ui.Covered(showOffline || showTrips || showOnboarding || offlineNext != null) {
                        androidx.compose.runtime.key(plannerEdit) {
                            app.motonav.ui.PlannerScreen(
                                tomtomKey = display.tomtomKey,
                                editId = plannerEdit,
                                onStart = { pts, name ->
                                    app.motonav.car.CarBridge.phoneSession?.followTrack(pts, name)
                                    showPlanner = false
                                    showSettings = false
                                },
                                onOpenOffline = { showOffline = true },
                                onBack = { showPlanner = false },
                            )
                        }
                    } }
                    if (showOffline && !inPip) { app.motonav.ui.Covered(showTrips || showOnboarding || offlineNext != null) {
                        app.motonav.ui.OfflineMapsScreen(onBack = { showOffline = false })
                    } }
                    if (showTrips && !inPip) { app.motonav.ui.Covered(showOnboarding || offlineNext != null) {
                        TripLogScreen(
                            onShowOnMap = { pts ->
                                shownTrack = pts
                                showTrips = false
                                showSettings = false
                            },
                            onBack = { showTrips = false },
                        )
                    } }
                    // Οδηγός πρώτης χρήσης (νέα εγκατάσταση ή από τις Ρυθμίσεις).
                    if (showOnboarding && !inPip) { app.motonav.ui.Covered(offlineNext != null) {
                        BackHandler { showOnboarding = false; app.motonav.ui.Onboarding.markDone(ctxApp) }
                        app.motonav.ui.OnboardingScreen(
                            display = display,
                            theme = settings,
                            onDisplay = { d -> scope.launch { repo.saveDisplay(d) } },
                            onTheme = { t -> scope.launch { repo.save(t) } },
                            onOpenOffline = { next -> offlineNext = next },
                            onDone = { showOnboarding = false; app.motonav.ui.Onboarding.markDone(ctxApp) },
                        )
                    } }
                    // Χάρτες ανοιγμένοι από τον οδηγό: από πάνω του, με «Επόμενο» που συνεχίζει τον οδηγό.
                    offlineNext?.let { next ->
                        BackHandler { offlineNext = null }
                        if (!inPip) app.motonav.ui.OfflineMapsScreen(
                            onBack = { offlineNext = null },
                            onContinue = { offlineNext = null; next() },
                        )
                    }
                    // «Τι νέο υπάρχει» μία φορά μετά από ενημέρωση.
                    if (!inPip && !showOnboarding) app.motonav.ui.WhatsNewOverlay()
                    // Πιθανή πτώση: πάνω από όλα (και στο παραθυράκι).
                    app.motonav.ui.FallAlertOverlay()
                    }
                    }
                }
                BackHandler(enabled = showSettings && !showAppearance && !showTrips && !showOffline && !showMarker && !showGroup && !showBookmarks && !showPlanner) {
                    if (settingsPage in setOf("keys", "backup", "about")) settingsPage = "more" else showSettings = false
                }
                BackHandler(enabled = showGroup) { showGroup = false }
                BackHandler(enabled = showBookmarks) { showBookmarks = false }
                BackHandler(enabled = showPlanner && !showOffline) { showPlanner = false }
                BackHandler(enabled = showOffline) { showOffline = false }
                BackHandler(enabled = showTrips) { showTrips = false }
            }
            }
        }
    }
}
