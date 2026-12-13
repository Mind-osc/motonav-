package app.motonav.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.motonav.data.DisplayPrefs
import app.motonav.ui.theme.LocalAppColors
import app.motonav.ui.theme.IconTheme
import app.motonav.ui.theme.MotoType
import app.motonav.ui.theme.Radius
import app.motonav.ui.theme.Space
import app.motonav.ui.theme.Touch
import app.motonav.i18n.tr
import app.motonav.i18n.trf

/** S11 Ρυθμίσεις. */
@Composable
fun SettingsScreen(
    display: DisplayPrefs,
    onDisplayChange: (DisplayPrefs) -> Unit,
    onOpenAppearance: () -> Unit = {},
    onOpenTrips: () -> Unit,
    onOpenOffline: () -> Unit = {},
    onOpenMarker: () -> Unit = {},
    onOpenGroup: () -> Unit = {},
    onOpenBookmarks: () -> Unit = {},
    onOpenPlanner: () -> Unit = {},
    onOpenOnboarding: () -> Unit = {},
    theme: app.motonav.ui.theme.ThemeSettings = app.motonav.ui.theme.ThemeSettings(),
    onThemeChange: (app.motonav.ui.theme.ThemeSettings) -> Unit = {},
    marker: MarkerPrefs = MarkerPrefs(),
    onMarkerChange: (MarkerPrefs) -> Unit = {},
    /** Ποια σελίδα: "main", "look", "map", "gauges", "cameras", "about". */
    page: String = "main",
    onPage: (String) -> Unit = {},
    /** «Επιλογές χάρτη»: κλείνουν οι Ρυθμίσεις και ανοίγει το φύλλο πάνω στον χάρτη (βλέπεις τις αλλαγές αμέσως). */
    onOpenMapOptions: () -> Unit = {},
    onBack: () -> Unit,
) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    val version = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: ""

    Box(
        Modifier
            .fillMaxSize()
            .background(c.base.bg)
    ) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            // Παλιές σελίδες («look», «map»…) ανοίγουν την αντίστοιχη ενότητα της ενιαίας λίστας.
            val sectionOf = mapOf("look" to "look", "map" to "map", "gauges" to "gauges", "cameras" to "alerts", "voice" to "voice", "fall" to "safety", "more" to "more")
            val sub = page in setOf("keys", "backup", "about")
            val titles = mapOf(
                "about" to tr("Πηγές και άδειες"),
                "backup" to tr("Αντίγραφο ασφαλείας"),
                "keys" to tr("Χειριστήριο τιμονιού"),
            )
            // Τίτλος και «Πίσω» μένουν πάντα πάνω· κυλάει μόνο το περιεχόμενο.
            Box(Modifier.padding(start = Space.lg, end = Space.lg, top = Space.lg, bottom = Space.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RideIconButton(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    if (!sub) tr("Πίσω στον χάρτη") else tr("Πίσω στις ρυθμίσεις"),
                    { if (!sub) onBack() else onPage("more") },
                    size = Touch.min,
                )
                Spacer(Modifier.width(Space.lg))
                Text(titles[page] ?: tr("Ρυθμίσεις"), style = MotoType.street, color = c.base.text)
            }
            }
            var open by androidx.compose.runtime.saveable.rememberSaveable(page) { mutableStateOf(sectionOf[page]) }
            val settingsScroll = rememberScrollState()
            var query by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(settingsScroll)
                    .padding(start = Space.lg, end = Space.lg, bottom = Space.lg),
                verticalArrangement = Arrangement.spacedBy(Space.md),
            ) {

            when (page) {
                "backup" -> BackupPage()
                "keys" -> KeysPage()
                "about" -> AboutPage()
                else -> {
                    SettingsSearch(query) { query = it }
                    // Μία λίστα με πτυσσόμενες ενότητες· ανοιχτή μία κάθε φορά. Με αναζήτηση: όσες ταιριάζουν, ανοιχτές.
                    val sections = listOf(
                        SettingsSection("look", tr("Εμφάνιση"), tr("Θέμα, χρώμα, βέλος, γραμμή, γραμματοσειρά, μέγεθος"),
                            tr("Θέμα Χρώμα εφαρμογής Βέλος Γραμμή διαδρομής Γραμματοσειρά Μέγεθος κουμπιών Μεγάλα γράμματα οργάνων Λιγότερη κίνηση Χρώμα ταμπέλας Δική μας ώρα και μπαταρία Πληκτρολόγιο")) {
                            LookSection(display, onDisplayChange, theme, onThemeChange, marker, onMarkerChange)
                        },
                        SettingsSection("map", tr("Χάρτης"), tr("Στυλ χάρτη, δορυφορικός, χωρίς internet, ανάγλυφο, ισοϋψείς"),
                            tr("Στυλ χάρτη Δορυφορικός MapTiler Streets Outdoor Topo Winter Σημεία ενδιαφέροντος Φαγητό Καφέ Μαγαζιά Φαρμακεία ATM Πάρκινγκ Τουαλέτες Χάρτες χωρίς internet Ονόματα και με λατινικά Εξοικονόμηση ενέργειας Κλίση χάρτη Χωματόδρομοι Μέρη για μηχανόβιους Ανάγλυφο Ισοϋψείς MapTiler Δικά σου σημεία Κτίρια")) {
                            MapSection(display, onDisplayChange, onOpenOffline, onOpenMapOptions)
                        },
                        SettingsSection("routes", tr("Διαδρομές"), tr("Εναλλακτικές, στροφές, αποφυγές, σχεδίαση"),
                            tr("Σχεδίαση διαδρομής Ετικέτες στα εικονίδια διαδρομής Εναλλακτικές διαδρομές Αυτοκίνητο Πολλές στροφές Αποφυγή πλοίων κύριων στενών χωματόδρομων Περιοχές αποφυγής")) {
                            RoutesSection(display, onDisplayChange, onOpenPlanner)
                        },
                        SettingsSection("traffic", tr("Κίνηση"), tr("Κλειδί TomTom, κίνηση στη διαδρομή και στους δρόμους"),
                            tr("Live κίνηση TomTom κλειδί Κίνηση πάνω στη διαδρομή Κίνηση σε όλους τους δρόμους")) {
                            TrafficSection(display, onDisplayChange)
                        },
                        SettingsSection("gauges", tr("Όργανα"), tr("Κλισιόμετρο, πυξίδα, υψόμετρο, g"),
                            tr("Κλισιόμετρο Πυξίδα Υψόμετρο Επιτάχυνση 0–100 Μεγάλα γράμματα οργάνων")) {
                            GaugesSection(display, onDisplayChange)
                        },
                        SettingsSection("alerts", tr("Ειδοποιήσεις"), tr("Κάμερες, άκρες οθόνης, όριο, βενζίνη, ανεφοδιασμός"),
                            tr("Κάμερες στον χάρτη Φωνή για κάμερες Παλλόμενες άκρες οθόνης Φωτισμός όριο Φωνή για όριο και καιρό Καρό σημαία Βενζινάδικα Ανεφοδιασμός Αυτονομία ρεζερβουάρ")) {
                            AlertsSection(display, onDisplayChange)
                        },
                        SettingsSection("voice", tr("Φωνή πλοήγησης"), tr("Φωνές ElevenLabs ή η φωνή του κινητού"),
                            tr("Φωνή πλοήγησης ElevenLabs φωνή του κινητού ένταση ταχύτητα")) { VoicePage() },
                        SettingsSection("safety", tr("Ασφάλεια και παρέα"), tr("Ειδοποίηση πτώσης, παρέα"),
                            tr("Ειδοποίηση πτώσης SMS Παρέα walkie-talkie")) {
                            Group { LinkRow(tr("Παρέα"), tr("Βλέπετε ο ένας τον άλλον στον χάρτη · walkie-talkie"), onOpenGroup) }
                            FallSettingsPage()
                        },
                        SettingsSection("mine", tr("Τα δικά μου"), tr("Ημερολόγιο διαδρομών, σελιδοδείκτες"),
                            tr("Ημερολόγιο διαδρομών Σελιδοδείκτες και διαδρομές GPX KML")) {
                            Group {
                                LinkRow(tr("Ημερολόγιο διαδρομών"), tr("Καταγραφή με παύση, χιλιόμετρα, κλίσεις, GPX"), onOpenTrips)
                                LinkRow(tr("Σελιδοδείκτες και διαδρομές"), tr("Λίστες μερών με χρώματα, αποθηκευμένες διαδρομές, GPX/KML"), onOpenBookmarks)
                            }
                        },
                        SettingsSection("more", tr("Περισσότερα"), tr("Οδηγός, γλώσσα, τιμόνι, αντίγραφο, άδειες"),
                            tr("Οδηγός ρύθμισης Γλώσσα Χειριστήριο τιμονιού Αντίγραφο ασφαλείας Πηγές και άδειες")) {
                            LanguagePicker()
                            Group {
                                LinkRow(tr("Οδηγός ρύθμισης"), tr("Διάταξη οθόνης, χρώματα, χάρτες χωρίς internet, φωνή: βήμα βήμα"), onOpenOnboarding)
                                LinkRow(tr("Χειριστήριο τιμονιού"), tr("Κουμπιά Bluetooth στο τιμόνι: ζουμ, κέντρο, φωνή, αναφορά"), { onPage("keys") })
                                LinkRow(tr("Αντίγραφο ασφαλείας"), tr("Όλα σε ένα αρχείο, επαναφορά με ένα πάτημα"), { onPage("backup") })
                                LinkRow(tr("Πηγές και άδειες"), tr("Από πού έρχονται χάρτες, διαδρομές, κίνηση"), { onPage("about") })
                            }
                        },
                    )
                    val q = SettingsSearchText.norm(query)
                    val shown = if (q.isBlank()) sections else sections.filter { SettingsSearchText.norm(it.title + " " + it.subtitle + " " + it.keywords).contains(q) }
                    if (shown.isEmpty()) Text(tr("Δεν βρέθηκε ρύθμιση. Δοκίμασε άλλη λέξη."), style = MotoType.label, color = c.base.textMuted)
                    shown.forEach { s ->
                        CollapsibleGroup(s.title, s.subtitle, open = q.isNotBlank() || open == s.id, onToggle = { open = if (open == s.id) null else s.id }, scroll = if (q.isBlank()) settingsScroll else null) {
                            s.content()
                        }
                    }
                }
            }

            if (!sub) {
                Spacer(Modifier.heightIn(min = Space.sm))
                EmailButton()
                DonateButton()
                var history by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                TextChoice(tr("Τι νέο υπάρχει"), selected = false, onClick = { history = true }, modifier = Modifier.fillMaxWidth())
                if (history) WhatsNewHistoryDialog { history = false }
                val updScope = androidx.compose.runtime.rememberCoroutineScope()
                var checking by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
                val avail = app.motonav.update.Updater.available
                if (avail != null) {
                    TextChoice(
                        app.motonav.update.Updater.downloading ?: trf("Νέα έκδοση {0} · Εγκατάσταση", avail.tag),
                        selected = true,
                        onClick = { updScope.launch { app.motonav.update.Updater.install(context) } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    app.motonav.update.Updater.error?.let { Text(it, style = MotoType.label, color = c.base.warning) }
                } else {
                    TextChoice(
                        checking ?: tr("Έλεγχος για νέα έκδοση"),
                        selected = false,
                        onClick = {
                            checking = tr("Ελέγχω…")
                            updScope.launch {
                                val has = app.motonav.update.Updater.check(context, force = true)
                                checking = if (has) null else (app.motonav.update.Updater.error ?: tr("Έχεις την τελευταία έκδοση"))
                                // Βρέθηκε: κατέβασέ τη αμέσως (με APK) και άνοιξε την εγκατάσταση.
                                if (has && app.motonav.update.Updater.available?.apkUrl != null) app.motonav.update.Updater.install(context)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Text(trf("Streetwolf {0} · δωρεάν, open source", version), style = MotoType.label, color = c.base.textMuted)
            Spacer(Modifier.heightIn(min = Space.xxl))
        }
        }
    }
}

@Composable
private fun LookSection(
    display: DisplayPrefs,
    onDisplayChange: (DisplayPrefs) -> Unit,
    theme: app.motonav.ui.theme.ThemeSettings,
    onThemeChange: (app.motonav.ui.theme.ThemeSettings) -> Unit,
    marker: MarkerPrefs,
    onMarkerChange: (MarkerPrefs) -> Unit,
) {
    val c = LocalAppColors.current
    // Όλη η εμφάνιση σε ένα σημείο: ζωντανή προεπισκόπηση πάνω, από κάτω υποενότητες (ανοιχτή μία κάθε φορά).
    var sub by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var version by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    fun toggle(id: String) { sub = if (sub == id) null else id }
    MarkerPreview(marker, version, accentButton = true)
    val modeName = mapOf(
        app.motonav.ui.theme.ThemeMode.DARK to tr("Σκούρο"), app.motonav.ui.theme.ThemeMode.AMOLED to tr("Μαύρο"),
        app.motonav.ui.theme.ThemeMode.LIGHT to tr("Ανοιχτό"), app.motonav.ui.theme.ThemeMode.AUTO to tr("Αυτόματο"),
    )[theme.mode]
    SubGroup(tr("Θέμα"), modeName, sub == "theme", { toggle("theme") }) { ThemeModeControls(theme, onThemeChange) }
    SubGroup(
        tr("Γυάλινο στυλ"),
        if (!theme.glass) tr("Κλειστό") else if (theme.glassFrosted) tr("Frosted") else tr("Σκούρο γυαλί"),
        sub == "glass", { toggle("glass") },
    ) { GlassControls(theme, onThemeChange) }
    SubGroup(tr("Χρώμα εφαρμογής"), if (theme.accentPreset == app.motonav.ui.theme.ThemeSettings.CUSTOM) tr("Δικό μου") else app.motonav.ui.theme.Tokens.accents.getOrNull(theme.accentPreset)?.name, sub == "accent", { toggle("accent") }) {
        AccentControls(theme, onThemeChange)
    }
    SubGroup(tr("Βέλος"), marker.shape.label, sub == "arrow", { toggle("arrow") }) { ArrowControls(marker, onMarkerChange, version) { version++ } }
    SubGroup(tr("Γραμμή διαδρομής"), null, sub == "line", { toggle("line") }) { LineControls(marker, onMarkerChange) }
    SubGroup(tr("Γραμματοσειρά"), IconTheme.packs.getOrNull(IconTheme.current)?.fontName ?: tr("Του κινητού"), sub == "font", { toggle("font") }) { IconThemePicker() }
    SubGroup(tr("Μέγεθος και ανάγνωση"), trf("{0}%", (display.uiScale * 100).toInt()), sub == "size", { toggle("size") }) {
        FieldLabel(trf("Μέγεθος κουμπιών και κειμένων: {0}%", (display.uiScale * 100).toInt()))
        androidx.compose.material3.Slider(
            value = display.uiScale,
            onValueChange = { onDisplayChange(display.copy(uiScale = (it * 20).toInt() / 20f)) },
            valueRange = 0.75f..1.4f,
            steps = 12,
            colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.base.surface3),
        )
        InnerSwitch(tr("Μεγάλα γράμματα οργάνων"), tr("Πυξίδα, g, υψόμετρο και όριο κάμερας πιο ευανάγνωστα· η διάταξή σου δεν αλλάζει"), display.readableGauges) {
            onDisplayChange(display.copy(readableGauges = it))
        }
        InnerSwitch(tr("Λιγότερη κίνηση"), tr("Χωρίς παλμό στις άκρες, στην κάμερα και στη μπαταρία"), display.reduceMotion) {
            onDisplayChange(display.copy(reduceMotion = it))
        }
    }
    SubGroup(tr("Οθόνη"), null, sub == "screen", { toggle("screen") }) {
        InnerSwitch(tr("Χρώμα ταμπέλας ανά δρόμο"), tr("Πράσινη: αυτοκινητόδρομος · Μπλε: εθνική/κύρια · Πορτοκαλί: χώμα · Μπορντό: τελευταία στροφή/άφιξη"), display.roadColors) {
            onDisplayChange(display.copy(roadColors = it))
        }
        InnerSwitch(tr("Δική μας ώρα και μπαταρία"), tr("Πάνω πάνω, αντί για τη γραμμή του κινητού (σύρε από πάνω για να τη δεις)"), display.customStatus) {
            onDisplayChange(display.copy(customStatus = it))
        }
        InnerSwitch(tr("Πληκτρολόγιο με το άνοιγμα αναζήτησης"), tr("Ανοιχτό: βγαίνει αμέσως · Κλειστό: μόνο όταν πατήσεις εκεί που γράφεις"), display.searchKeyboard) {
            onDisplayChange(display.copy(searchKeyboard = it))
        }
        InnerSwitch(tr("Κουμπιά zoom ＋ / −"), tr("Πάνω στον χάρτη, για ζουμ χωρίς δύο δάχτυλα"), display.zoomButtons) {
            onDisplayChange(display.copy(zoomButtons = it))
        }
        InnerSwitch(tr("Χρώμα κλίσης στη γραμμή"), tr("Κίτρινο 4–7 %, πορτοκαλί 7–10 %, κόκκινο > 10 %"), display.slopeColors) {
            onDisplayChange(display.copy(slopeColors = it))
        }
    }
}

@Composable
private fun MapSection(display: DisplayPrefs, onDisplayChange: (DisplayPrefs) -> Unit, onOpenOffline: () -> Unit, onOpenMapOptions: () -> Unit = {}) {
    val c = LocalAppColors.current
                    Group {
                        LinkRow(tr("Επιλογές χάρτη"), tr("Τύπος χάρτη με προεπισκόπηση, κλίση, 3D κτίρια, 3D έδαφος"), onOpenMapOptions)
                    }
                    MapStylePicker(display, onDisplayChange)
                    Group {
                        LinkRow(tr("Χάρτες χωρίς internet"), tr("Κατέβασε χάρτες και δεδομένα διαδρομών"), onOpenOffline)
                    }
                    Group {
                        SwitchRow(tr("Ονόματα και με λατινικά"), tr("«IONIAS ΙΩΝΙΑΣ». Κλειστό: μόνο ελληνικά όπου υπάρχουν, πιο καθαρός χάρτης"), display.mapLatinNames) {
                            onDisplayChange(display.copy(mapLatinNames = it))
                        }
                        SwitchRow(tr("Εξοικονόμηση ενέργειας"), tr("Λιγότερο ζέσταμα και μπαταρία: πιο αργή ανανέωση χάρτη, χωρίς ανάγλυφο, ισοϋψείς και 3D κτίρια"), display.powerSave) {
                            onDisplayChange(display.copy(powerSave = it))
                        }
                        Column(Modifier.padding(horizontal = Space.lg, vertical = Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                            Text(tr("Κλίση χάρτη στην πλοήγηση"), style = MotoType.body, color = c.base.text)
                            val tiltSel = when { display.navTilt >= 50 -> 0; display.navTilt > 0 -> 1; else -> 2 }
                            Segmented(listOf(tr("Κανονική"), tr("Λιγότερη"), "2D"), tiltSel) { i ->
                                onDisplayChange(display.copy(navTilt = listOf(56, 40, 0)[i]))
                            }
                            Text(
                                listOf(tr("Βλέπεις πιο μακριά μπροστά."), tr("Λιγότερο γερτός, πιο εύκολος στη ματιά."), tr("Επίπεδος, από πάνω."))[tiltSel],
                                style = MotoType.label, color = c.base.textMuted,
                            )
                        }
                        Column(Modifier.padding(horizontal = Space.lg, vertical = Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                            Text(tr("Κτίρια στον χάρτη"), style = MotoType.body, color = c.base.text)
                            val bSel = when (display.mapBuildings) { 0 -> 2; 1 -> 1; else -> 0 }
                            Segmented(listOf("3D", tr("Επίπεδα"), tr("Κρυφά")), bSel) { i ->
                                onDisplayChange(display.copy(mapBuildings = listOf(2, 1, 0)[i]))
                            }
                        }
                    }
                    Group {
                        SwitchRow(tr("Χωματόδρομοι"), tr("Καφέ διακεκομμένη γραμμή, από ζουμ 10"), display.showDirt) {
                            onDisplayChange(display.copy(showDirt = it))
                        }
                        SwitchRow(tr("Μέρη για μηχανόβιους"), tr("Από ζουμ 11· διάλεξε από κάτω ποια"), display.showSpots) {
                            onDisplayChange(display.copy(showSpots = it))
                        }
                    }
                    if (display.showSpots) {
                        var spotsOpen by remember { mutableStateOf(false) }
                        val shownCount = app.motonav.spots.SpotKind.entries.count { it.name !in display.hiddenSpots }
                        SubGroup(tr("Ποια μέρη για μηχανόβιους"), trf("{0} από {1}", shownCount, app.motonav.spots.SpotKind.entries.size), spotsOpen, { spotsOpen = !spotsOpen }) {
                            app.motonav.spots.SpotKind.entries.forEach { k ->
                                val on = k.name !in display.hiddenSpots
                                InnerSwitch("${k.emoji} ${k.label}", null, on) {
                                    onDisplayChange(display.copy(hiddenSpots = if (on) display.hiddenSpots + k.name else display.hiddenSpots - k.name))
                                }
                            }
                        }
                    }
                    run {
                        var poiOpen by remember { mutableStateOf(false) }
                        SubGroup(tr("Σημεία ενδιαφέροντος στον χάρτη"), if (display.mapPoiCats.isEmpty()) tr("κλειστά") else trf("{0} από {1}", display.mapPoiCats.size, MapPois.cats.size), poiOpen, { poiOpen = !poiOpen }) {
                            Text(tr("Από ζουμ γειτονιάς, μόνο στον δικό μας χάρτη, και χωρίς internet. Στην πλοήγηση κρύβονται."), style = MotoType.label, color = c.base.textMuted)
                            MapPois.cats.forEach { cat ->
                                val on = cat.id in display.mapPoiCats
                                InnerSwitch(cat.label, null, on) {
                                    onDisplayChange(display.copy(mapPoiCats = if (on) display.mapPoiCats - cat.id else display.mapPoiCats + cat.id))
                                }
                            }
                        }
                    }
                    run {
                        var ownOpen by remember { mutableStateOf(false) }
                        SubGroup(tr("Δικά σου σημεία"), trf("{0} αρχεία", app.motonav.data.ImportedPois.collections.size), ownOpen, { ownOpen = !ownOpen }) {
                            ImportedPoisSection()
                        }
                    }
                    Group {
                        SwitchRow(tr("Ανάγλυφο βουνών"), tr("Σκίαση στα βουνά και κορυφές με υψόμετρο"), display.showRelief) {
                            onDisplayChange(display.copy(showRelief = it))
                        }
                        if (Engine.HAS_3D) SwitchRow(tr("3D έδαφος"), tr("Βουνά με ύψος όταν γέρνει ο χάρτης· κλείσ' το αν δεις πρόβλημα"), display.terrain3d) {
                            onDisplayChange(display.copy(terrain3d = it))
                        }
                        if (Engine.HAS_3D && display.terrain3d) Column(Modifier.padding(horizontal = Space.lg, vertical = Space.md)) {
                            Text(trf("Ύψος βουνών (3D): ×{0}", String.format(java.util.Locale.US, "%.2f", display.terrainHeight).trimEnd('0').trimEnd('.')), style = MotoType.body, color = c.base.text)
                            Text(tr("Φαίνεται όταν γέρνει ο χάρτης. ×1 = πραγματικό ύψος."), style = MotoType.label, color = c.base.textMuted)
                            androidx.compose.material3.Slider(
                                value = display.terrainHeight,
                                onValueChange = { onDisplayChange(display.copy(terrainHeight = (it * 4).toInt() / 4f)) },
                                valueRange = 1f..3f,
                                steps = 7,
                                colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.base.surface3),
                            )
                        }
                    }
            Group {
                Column(Modifier.padding(horizontal = Space.lg, vertical = Space.md), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Text(
                        tr("Δωρεάν κλειδί από cloud.maptiler.com (API keys). Μένει μόνο σε αυτό το κινητό."),
                        style = MotoType.label,
                        color = c.base.textMuted,
                    )
                    KeyField(display.maptilerKey) { onDisplayChange(display.copy(maptilerKey = it)) }
                    Text(
                        if (display.maptilerKey.isBlank()) tr("Χωρίς κλειδί: μόνο σκίαση και κορυφές.")
                        else tr("Με κλειδί: ισοϋψείς κάθε 10–100 m με υψόμετρο, από ζουμ 11."),
                        style = MotoType.label,
                        color = if (display.maptilerKey.isBlank()) c.base.textMuted else c.base.success,
                    )
                }
                SwitchRow(tr("Ισοϋψείς στον χάρτη"), null, display.showContours) {
                    onDisplayChange(display.copy(showContours = it))
                }
            }
}

@Composable
private fun RoutesSection(display: DisplayPrefs, onDisplayChange: (DisplayPrefs) -> Unit, onOpenPlanner: () -> Unit) {
                    Group {
                        LinkRow(tr("Σχεδίαση διαδρομής"), tr("Φτιάξε διαδρομή στον χάρτη σημείο-σημείο, με εναλλακτικές, και κράτα την για όποτε θες"), onOpenPlanner)
                    }
                    Group {
                        SwitchRow(tr("Ετικέτες στα εικονίδια διαδρομής"), tr("«Γρήγορη», «Στροφές», «Διόδια»… κάτω από τα εικονίδια. Κλειστό: μόνο εικονίδια"), display.routeIconLabels) {
                            onDisplayChange(display.copy(routeIconLabels = it))
                        }
                        SwitchRow(tr("Εναλλακτικές διαδρομές"), tr("Έως 4 λογικές, με «+3′» δίπλα. Κάτω από 5 km ή κλειστό εδώ: κουμπί «⇄ Εναλλακτικές» στην κάρτα."), display.showAlternatives) {
                            onDisplayChange(display.copy(showAlternatives = it))
                        }
                        SwitchRow(tr("Αυτοκίνητο"), tr("Διαδρομές και κίνηση για αυτοκίνητο· κρύβει το «Χώμα» και το κλισιόμετρο"), display.car) {
                            onDisplayChange(display.copy(car = it))
                        }
                        SwitchRow(tr("Πολλές στροφές"), tr("Ο τύπος «Στροφές» ψάχνει πιο στριφτούς δρόμους, και με μεγαλύτερη παράκαμψη (έως 2× χρόνο)"), display.moreCurves) {
                            onDisplayChange(display.copy(moreCurves = it))
                        }
                    }
                    var avoidOpen by remember { mutableStateOf(false) }
                    val avoidCount = listOf(display.avoidFerries, display.avoidMain, display.avoidNarrow, display.avoidUnpaved).count { it } + if (app.motonav.routing.NoGoAreas.list.isNotEmpty()) 1 else 0
                    SubGroup(tr("Αποφυγές"), if (avoidCount == 0) tr("καμία") else trf("{0} ενεργές", avoidCount), avoidOpen, { avoidOpen = !avoidOpen }) {
                        Text(tr("Αυτοκινητόδρομοι και διόδια: με τα κουμπιά στην κάρτα της διαδρομής."), style = MotoType.label, color = LocalAppColors.current.base.textMuted)
                        // Αποφυγές (όπως στο Kurviger).
                        InnerSwitch(tr("Πλοία"), tr("Χωρίς φέρι στη διαδρομή"), display.avoidFerries) {
                            onDisplayChange(display.copy(avoidFerries = it))
                        }
                        InnerSwitch(tr("Κύριοι δρόμοι"), tr("Λιγότερες εθνικές και κύριες οδούς (λιγότερη κίνηση)"), display.avoidMain) {
                            onDisplayChange(display.copy(avoidMain = it))
                        }
                        InnerSwitch(tr("Πολύ στενοί δρόμοι"), tr("Λιγότερα αγροτικά, δρομάκια εξυπηρέτησης και πεζόδρομους"), display.avoidNarrow) {
                            onDisplayChange(display.copy(avoidNarrow = it))
                        }
                        InnerSwitch(tr("Χωματόδρομοι"), tr("Όσο γίνεται χωρίς χώμα και χαλίκι (όχι στον τύπο «Χώμα»)"), display.avoidUnpaved) {
                            onDisplayChange(display.copy(avoidUnpaved = it))
                        }
                        val nogoCount = app.motonav.routing.NoGoAreas.list.size
                        Text(
                            if (nogoCount == 0) tr("Περιοχές αποφυγής: καμία. Τις βάζεις με το ⊘ στην κάρτα της διαδρομής.")
                            else trf("Περιοχές αποφυγής: {0} (κόκκινοι κύκλοι στον χάρτη, πάτημα = σβήσιμο).", nogoCount),
                            style = MotoType.label, color = LocalAppColors.current.base.textMuted,
                        )
                        if (nogoCount > 0) TextButton(onClick = { app.motonav.routing.NoGoAreas.clear() }) {
                            Text(tr("Σβήσε όλες τις περιοχές αποφυγής"), style = MotoType.label, color = LocalAppColors.current.accent)
                        }
                    }
}

@Composable
private fun TrafficSection(display: DisplayPrefs, onDisplayChange: (DisplayPrefs) -> Unit) {
    val c = LocalAppColors.current
            Group {
                Column(Modifier.padding(horizontal = Space.lg, vertical = Space.md), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Text(
                        tr("Δωρεάν κλειδί από my.tomtom.com/keys («My first API key»). Μένει μόνο σε αυτό το κινητό."),
                        style = MotoType.label,
                        color = c.base.textMuted,
                    )
                    KeyField(display.tomtomKey) { onDisplayChange(display.copy(tomtomKey = it)) }
                    Text(
                        if (display.tomtomKey.isBlank()) tr("Χωρίς κλειδί: διαδρομές χωρίς internet, χρόνος χωρίς κίνηση.")
                        else tr("Με κλειδί: «Χωρίς κίνηση» διαδρομή, χρόνος άφιξης με κίνηση, χρώματα στους δρόμους."),
                        style = MotoType.label,
                        color = if (display.tomtomKey.isBlank()) c.base.textMuted else c.base.success,
                    )
                }
                SwitchRow(tr("Κίνηση πάνω στη διαδρομή"), tr("Πορτοκαλί και κόκκινο όπου έχει μποτιλιάρισμα"), display.showTraffic) {
                    onDisplayChange(display.copy(showTraffic = it))
                }
                SwitchRow(tr("Κίνηση σε όλους τους δρόμους"), tr("Γραμμές κίνησης του TomTom σε όλο τον χάρτη (θέλει κλειδί)"), display.trafficAllRoads) {
                    onDisplayChange(display.copy(trafficAllRoads = it))
                }
            }
}

@Composable
private fun GaugesSection(display: DisplayPrefs, onDisplayChange: (DisplayPrefs) -> Unit) {
                    Group {
                        SwitchRow(tr("Κλισιόμετρο"), tr("Πάτημα πάνω του: μηδενισμός μέγιστων"), display.showLean) {
                            onDisplayChange(display.copy(showLean = it))
                        }
                        SwitchRow(tr("Πυξίδα"), null, display.showCompass) { onDisplayChange(display.copy(showCompass = it)) }
                        SwitchRow(tr("Υψόμετρο"), null, display.showAltitude) { onDisplayChange(display.copy(showAltitude = it)) }
                        SwitchRow(tr("Επιτάχυνση (g) και 0–100"), tr("Λωρίδα στη δεξιά άκρη: πράσινο γκάζι, κόκκινο φρένο. Πάτημα στο κουτάκι: μηδενισμός"), display.showGMeter) {
                            onDisplayChange(display.copy(showGMeter = it))
                        }
                        SwitchRow(tr("Μεγάλα γράμματα οργάνων"), tr("Πυξίδα, g, υψόμετρο και όριο κάμερας πιο ευανάγνωστα· η διάταξή σου δεν αλλάζει"), display.readableGauges) {
                            onDisplayChange(display.copy(readableGauges = it))
                        }
                    }
}

@Composable
private fun AlertsSection(display: DisplayPrefs, onDisplayChange: (DisplayPrefs) -> Unit) {
            Group {
                SwitchRow(tr("Κάμερες στον χάρτη"), tr("Κίτρινη μπάρα 300 m πριν από κάμερα μπροστά σου"), display.showCameras) {
                    onDisplayChange(display.copy(showCameras = it))
                }
                SwitchRow(tr("Φωνή για κάμερες"), tr("«Κάμερα σε 300 μέτρα, όριο 50»"), display.cameraVoice) {
                    onDisplayChange(display.copy(cameraVoice = it))
                }
                InfoRow(tr("Από πού"), tr("OpenStreetMap (όσες έχουν καταχωριστεί) και όσες σημειώνεις εσύ με το κουμπί κάμερας"))
            }
            Group {
                SwitchRow(tr("Παλλόμενες άκρες οθόνης"), tr("Κόκκινο πάνω: πέρασες το όριο · πορτοκαλί: κίνδυνος μπροστά · κίτρινο: κάμερα"), display.edgeWarnings) {
                    onDisplayChange(display.copy(edgeWarnings = it))
                }
                if (display.edgeWarnings) {
                    SwitchRow(tr("Φωτισμός όταν περνάς το όριο"), tr("Το κόκκινο πάνω στην οθόνη· κλείσ' το αν σε ενοχλεί (μένει το κόκκινο νούμερο)"), display.overspeedGlow) {
                        onDisplayChange(display.copy(overspeedGlow = it))
                    }
                }
                SwitchRow(tr("Φωνή για όριο και καιρό"), tr("«Όριο 50» όταν το περνάς, «Βροχή σε 8 χιλιόμετρα»"), display.speedVoice) {
                    onDisplayChange(display.copy(speedVoice = it))
                }
                SwitchRow(tr("Καρό σημαία πάνω από 120 km/h"), tr("Άσπρα-μαύρα τετραγωνάκια στο πάνω μέρος της οθόνης"), display.flagOver120) {
                    onDisplayChange(display.copy(flagOver120 = it))
                }
                SwitchRow(tr("Όνομα δρόμου όπου είσαι"), tr("Στην πλοήγηση, κάτω στην οθόνη"), display.showStreetName) {
                    onDisplayChange(display.copy(showStreetName = it))
                }
                SwitchRow(tr("Βενζινάδικα στη διαδρομή"), tr("Επόμενο βενζινάδικο στην πλοήγηση και μεγαλύτερο κενό χωρίς βενζίνη"), display.showFuel) {
                    onDisplayChange(display.copy(showFuel = it))
                }
            }
            Group {
                // Μεταφέρθηκε από τις Γρήγορες ενέργειες: το ρυθμίζεις μία φορά.
                Column(Modifier.padding(horizontal = Space.lg, vertical = Space.md), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Text(tr("Επόμενα στη διαδρομή"), style = MotoType.body, color = LocalAppColors.current.base.text)
                    Text(tr("Τι να δείχνει στην πλοήγηση, με την απόσταση ως το επόμενο (και χωρίς internet)."), style = MotoType.label, color = LocalAppColors.current.base.textMuted)
                    app.motonav.routing.RoutePoiKind.entries.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                            row.forEach { k ->
                                val on = k.name in display.nextPois
                                TextChoice("${k.emoji} ${k.label}", on, {
                                    onDisplayChange(display.copy(nextPois = if (on) display.nextPois - k.name else display.nextPois + k.name))
                                }, Modifier.weight(1f))
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            Group {
                Column(Modifier.padding(horizontal = Space.lg, vertical = Space.md), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Text(tr("Σχεδιασμός ανεφοδιασμού"), style = MotoType.body, color = LocalAppColors.current.base.text)
                    Text(tr("Βάλε πόσα km βγάζει η μηχανή σου με γεμάτο ρεζερβουάρ. Στην κάρτα της διαδρομής θα σου λέει πού να γεμίσεις. Κενό = κλειστό."), style = MotoType.label, color = LocalAppColors.current.base.textMuted)
                    var rangeText by remember(display.tankRangeKm) { mutableStateOf(if (display.tankRangeKm > 0) display.tankRangeKm.toString() else "") }
                    OutlinedTextField(
                        value = rangeText,
                        onValueChange = { t ->
                            rangeText = t.filter { it.isDigit() }.take(4)
                            onDisplayChange(display.copy(tankRangeKm = rangeText.toIntOrNull() ?: 0))
                        },
                        singleLine = true,
                        label = { Text(tr("Αυτονομία (km)"), style = MotoType.label) },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                        textStyle = MotoType.body.copy(color = LocalAppColors.current.base.text),
                        shape = RoundedCornerShape(Radius.md),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = LocalAppColors.current.accent, unfocusedBorderColor = LocalAppColors.current.base.borderInput, cursorColor = LocalAppColors.current.accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(tr("Περιθώριο ασφαλείας"), style = MotoType.label, color = LocalAppColors.current.base.textMuted)
                    val reserves = listOf(10, 15, 20, 30)
                    Segmented(reserves.map { "$it%" }, reserves.indexOf(display.fuelReservePct).coerceAtLeast(0)) { onDisplayChange(display.copy(fuelReservePct = reserves[it])) }
                    Text(tr("Π.χ. 20%: με 300 km αυτονομία σε στέλνει να γεμίσεις πριν τα 240 km."), style = MotoType.label, color = LocalAppColors.current.base.textMuted)
                }
            }
            Group {
                InfoRow(tr("Βενζινάδικα · OpenStreetMap (τελευταία φορά)"), app.motonav.fuel.FuelDiag.osm)
                InfoRow(tr("Βενζινάδικα · TomTom (τελευταία φορά)"), app.motonav.fuel.FuelDiag.tomtom)
                InfoRow(tr("Βενζινάδικα · αποτέλεσμα"), app.motonav.fuel.FuelDiag.result)
            }
}

@Composable
private fun AboutPage() {
            Group {
                InfoRow(tr("Άδεια εφαρμογής"), tr("GPLv3, με εξαίρεση για Google Play services και Firebase. Ανοιχτός κώδικας: github.com/Mind-osc/motonav-"))
                InfoRow(tr("Δεδομένα χάρτη"), tr("© OpenStreetMap contributors, άδεια ODbL"))
                InfoRow(tr("Πλακίδια χάρτη"), "OpenFreeMap")
                InfoRow(tr("Ισοϋψείς"), tr("© MapTiler, με δικό σου κλειδί"))
                InfoRow(tr("Στυλ χάρτη MapTiler"), tr("Streets, Outdoor, Topo, δορυφορικός κ.ά.: © MapTiler © OpenStreetMap contributors, με δικό σου κλειδί"))
                InfoRow(tr("Ανάγλυφο"), tr("Terrain Tiles (Mapzen, AWS Open Data), SRTM/NASA κ.ά."))
                InfoRow(tr("Απεικόνιση χάρτη"), "MapLibre Native (BSD)")
                InfoRow(tr("Διαδρομές"), tr("BRouter (MIT), μέσα στην εφαρμογή, χωρίς internet· με internet και ο server brouter.de"))
                InfoRow(tr("Αναζήτηση"), tr("Photon (komoot) και Overpass API, από OpenStreetMap"))
                InfoRow(tr("Σημεία ενδιαφέροντος"), "OpenStreetMap")
                InfoRow(tr("Σημεία 4GPS"), tr("© 4GPS · pois.4gps.gr · forum.4gps.gr. Βενζινάδικα, κάμερες κ.ά. όταν τα εισάγεις, με την άδεια του 4GPS. Ευχαριστούμε!"))
                InfoRow(tr("Καιρός"), "Open-Meteo")
                InfoRow(tr("Γραμματοσειρές"), tr("Γραμματοσειρές Inter, Manrope, Plus Jakarta Sans, Nunito Sans, Space Grotesk, Outfit, Rajdhani, DM Sans, Barlow Condensed, IBM Plex Mono: SIL Open Font License 1.1"))
                InfoRow(tr("Κίνηση"), tr("TomTom Routing και Traffic API, με δικό σου κλειδί"))
            }
}

@Composable
internal fun Group(content: @Composable () -> Unit) {
    val c = LocalAppColors.current
    Surface(shape = RoundedCornerShape(Radius.lg), color = c.base.surface, border = BorderStroke(1.dp, c.outline), modifier = Modifier.fillMaxWidth().then(with(app.motonav.ui.theme.Glass) { Modifier.liquid(Radius.lg) })) {
        Column { content() }
    }
}

@Composable
internal fun LinkRow(title: String, subtitle: String, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Surface(color = c.base.surface, onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .heightIn(min = 64.dp)
                .padding(horizontal = Space.lg, vertical = Space.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MotoType.body, color = c.base.text)
                Text(subtitle, style = MotoType.label, color = c.base.textMuted)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.base.textMuted)
        }
    }
}

@Composable
internal fun SwitchRow(title: String, subtitle: String?, checked: Boolean, compact: Boolean = false, onChange: (Boolean) -> Unit) {
    val c = LocalAppColors.current
    Surface(color = c.base.surface, onClick = { onChange(!checked) }, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .heightIn(min = if (compact) 54.dp else 64.dp)
                .padding(horizontal = Space.lg, vertical = if (compact) Space.xs else Space.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MotoType.body, color = c.base.text)
                if (subtitle != null) Text(subtitle, style = MotoType.label, color = c.base.textMuted)
            }
            Switch(
                checked = checked,
                onCheckedChange = onChange,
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
}

/** Πεδίο για κλειδί API: κρυμμένο, με «Δείξε». */
@Composable
internal fun KeyField(value: String, onChange: (String) -> Unit) {
    val c = LocalAppColors.current
    var keyText by remember { mutableStateOf(value) }
    var reveal by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = keyText,
        onValueChange = {
            keyText = it
            onChange(it.trim())
        },
        singleLine = true,
        placeholder = { Text(tr("Επικόλλησε εδώ το κλειδί"), style = MotoType.body, color = c.base.textMuted) },
        visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            TextButton(onClick = { reveal = !reveal }) {
                Text(if (reveal) tr("Κρύψε") else tr("Δείξε"), style = MotoType.label, color = c.accent)
            }
        },
        textStyle = MotoType.body.copy(color = c.base.text),
        shape = RoundedCornerShape(Radius.md),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.accent,
            unfocusedBorderColor = c.base.borderInput,
            cursorColor = c.accent,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun InfoRow(title: String, value: String) {
    val c = LocalAppColors.current
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.sm)) {
        Text(title, style = MotoType.label, color = c.base.textMuted)
        Text(value, style = MotoType.body, color = c.base.text)
    }
}


/** Ρυθμίσεις → Χάρτης: «Δικά σου σημεία» (εισαγωγή αρχείων POI, εμφάνιση/απόκρυψη, διαγραφή). */
@androidx.compose.runtime.Composable
private fun ImportedPoisSection() {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var busy by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            var cats = 0
            var pts = 0
            var failed = 0
            uris.forEach { u ->
                val r = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching { app.motonav.data.ImportedPois.import(context, u) }.getOrNull()
                }
                if (r == null || r.second == 0) failed++ else { cats += r.first; pts += r.second }
            }
            busy = false
            val msg = when {
                pts > 0 -> trf("Μπήκαν {0} σημεία σε {1} κατηγορί", pts, cats) + (if (cats == 1) tr("α") else tr("ες")) + (if (failed > 0) trf(" · {0} αρχεία χωρίς σημεία", failed) else "")
                else -> tr("Δεν βρέθηκαν σημεία. Δέχεται GPX, KML/KMZ, CSV, OV2, GeoJSON ή ZIP με αυτά.")
            }
            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
        }
    }
    val c = LocalAppColors.current
    Text(
        tr("Αρχεία σημείων από άλλες πηγές (4GPS, Garmin, TomTom, Google My Maps). Βγαίνουν στην αναζήτηση και στα «επόμενα στη διαδρομή». Ο διακόπτης τα δείχνει και στον χάρτη. Σημεία 4GPS: pois.4gps.gr"),
        style = MotoType.label, color = c.base.textMuted,
    )
    app.motonav.data.ImportedPois.collections.forEach { col ->
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text((if (col.cameras) "📷 " else "") + col.name, style = MotoType.body, color = c.base.text, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(
                    trf("{0} σημεία · ", col.count) + when {
                        col.cameras -> if (col.visible) tr("με ειδοποίηση") else tr("χωρίς ειδοποίηση")
                        else -> if (col.visible) tr("στον χάρτη") else tr("μόνο στην αναζήτηση")
                    },
                    style = MotoType.label, color = c.base.textMuted,
                )
            }
            Switch(
                checked = col.visible,
                onCheckedChange = { app.motonav.data.ImportedPois.setVisible(col.id, it) },
                colors = SwitchDefaults.colors(checkedThumbColor = c.onAccent, checkedTrackColor = c.accent, uncheckedThumbColor = c.base.textMuted, uncheckedTrackColor = c.base.surface3, uncheckedBorderColor = c.base.borderInput),
            )
            androidx.compose.material3.IconButton(onClick = { app.motonav.data.ImportedPois.delete(col.id) }) {
                Icon(Icons.Filled.Delete, tr("Διαγραφή"), tint = c.base.textMuted)
            }
        }
    }
    TextButton(onClick = { if (!busy) pick.launch(arrayOf("*/*")) }) {
        Text(if (busy) tr("Εισαγωγή…") else tr("+ Εισαγωγή σημείων (GPX, KML, CSV, OV2, ZIP)"), style = MotoType.body, color = c.accent)
    }
}

/** Γλώσσα / Language: δύο λεπτά κουμπιά, «Ελληνικά | English», χωρίς άλλο κείμενο. */
@Composable
internal fun LanguagePicker() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val c = LocalAppColors.current
    val en = app.motonav.i18n.Lang.english
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md)).background(c.base.surface2),
    ) {
        listOf(false to "Ελληνικά", true to "English").forEach { (isEn, label) ->
            val sel = en == isEn
            Box(
                Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(RoundedCornerShape(Radius.md))
                    .background(if (sel) c.accent else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable {
                        val m = if (isEn) app.motonav.i18n.Lang.ENGLISH else app.motonav.i18n.Lang.GREEK
                        // Αλλάζει όλη η εφαρμογή μαζί: ξανανοίγει.
                        if (app.motonav.i18n.Lang.set(context, m)) app.motonav.data.Backup.restart(context)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MotoType.label, color = if (sel) c.onAccent else c.base.text)
            }
        }
    }
}

/** Μία ενότητα της λίστας ρυθμίσεων: τίτλος, υπότιτλος, λέξεις για την αναζήτηση, περιεχόμενο. */
internal class SettingsSection(
    val id: String,
    val title: String,
    val subtitle: String,
    val keywords: String,
    val content: @Composable () -> Unit,
)

/** Αναζήτηση χωρίς τόνους και κεφαλαία: «ξεκουραστη» βρίσκει «Ξεκούραστη ματιά». */
internal object SettingsSearchText {
    fun norm(s: String): String =
        java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace('ς', 'σ')
            .trim()
}

/** Πτυσσόμενη ενότητα (▸ κλειστή, ▾ ανοιχτή), όπως στα χρώματα. */
@Composable
internal fun CollapsibleGroup(
    title: String,
    subtitle: String?,
    open: Boolean,
    onToggle: () -> Unit,
    scroll: androidx.compose.foundation.ScrollState? = null,
    content: @Composable () -> Unit,
) {
    val c = LocalAppColors.current
    // Όταν ανοίγει, η σελίδα πάει εκεί (αφού κλείσει η προηγούμενη), για να φαίνεται χωρίς scroll.
    var y by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val dens = androidx.compose.ui.platform.LocalDensity.current.density
    LaunchedEffect(open) {
        if (open && scroll != null) {
            kotlinx.coroutines.delay(380)
            scroll.animateScrollTo((y - 8 * dens).toInt().coerceAtLeast(0))
        }
    }
    // Ανοιχτή ενότητα = ένα ενιαίο πλαίσιο (τίτλος + περιεχόμενο) με σκούρη απόχρωση του χρώματος της εφαρμογής
    // και περίγραμμα στο χρώμα: φαίνεται αμέσως ποια είναι ανοιχτή, ακόμα κι όταν κοιτάς πιο πάνω ή πιο κάτω.
    val tint = androidx.compose.ui.graphics.lerp(c.base.surface, c.accent, if (c.base.isDark) 0.12f else 0.08f)
    Surface(
        shape = RoundedCornerShape(Radius.lg),
        color = if (open) tint else c.base.surface,
        border = BorderStroke(if (open) 2.dp else 1.dp, if (open) c.accent else c.outline),
        modifier = Modifier.fillMaxWidth().onGloballyPositioned { y = it.positionInParent().y },
    ) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .heightIn(min = 56.dp)
                    .padding(horizontal = Space.lg, vertical = Space.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Λωρίδα στο χρώμα αριστερά από τον τίτλο της ανοιχτής ενότητας.
                if (open) Box(Modifier.padding(end = Space.sm).width(4.dp).height(22.dp).clip(RoundedCornerShape(2.dp)).background(c.accent))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MotoType.title, color = if (open) c.accent else c.base.text)
                    if (subtitle != null && !open) Text(subtitle, style = MotoType.label, color = c.base.textMuted, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                Icon(
                    if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    if (open) tr("Κλείσιμο") else tr("Άνοιγμα"),
                    tint = if (open) c.accent else c.base.textMuted,
                )
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = open,
                enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
                exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut(),
            ) {
                Column(
                    Modifier.padding(start = Space.sm, end = Space.sm, bottom = Space.sm),
                    verticalArrangement = Arrangement.spacedBy(Space.sm),
                ) { content() }
            }
        }
    }
}

/** Πεδίο αναζήτησης ρυθμίσεων. */
@Composable
internal fun SettingsSearch(query: String, onQuery: (String) -> Unit) {
    val c = LocalAppColors.current
    OutlinedTextField(
        value = query,
        onValueChange = onQuery,
        singleLine = true,
        leadingIcon = { Icon(Icons.Filled.Search, null, tint = c.base.textMuted) },
        trailingIcon = {
            if (query.isNotEmpty()) TextButton(onClick = { onQuery("") }) {
                Text("✕", style = MotoType.body, color = c.base.textMuted)
            }
        },
        placeholder = { Text(tr("Βρες ρύθμιση…"), style = MotoType.body, color = c.base.textMuted) },
        textStyle = MotoType.body.copy(color = c.base.text),
        shape = RoundedCornerShape(Radius.md),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.accent,
            unfocusedBorderColor = c.base.borderInput,
            cursorColor = c.accent,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Κουμπί πολλών θέσεων σε μία γραμμή (ίσα κομμάτια, κείμενο σε μία γραμμή). Ίδιο παντού στις ρυθμίσεις. */
@Composable
internal fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val c = LocalAppColors.current
    Surface(shape = RoundedCornerShape(Radius.md), color = c.base.surface2, border = BorderStroke(1.dp, c.outline), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            options.forEachIndexed { i, o ->
                val on = i == selected
                // Box αντί για Surface(onClick): το Surface κρατάει 48 dp ελάχιστο και χαλάει το ίσο κενό γύρω γύρω.
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(33.dp)
                        .clip(RoundedCornerShape(Radius.md - 3.dp))
                        .background(if (on) c.accent else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable { onSelect(i) },
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                        Text(
                            o,
                            style = MotoType.label.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                            color = if (on) c.onAccent else c.base.text,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** Υπομενού μέσα σε ενότητα: γραμμή με τίτλο, σύνοψη και ▾· ανοίγει από κάτω. */
@Composable
internal fun SubGroup(title: String, summary: String?, open: Boolean, onToggle: () -> Unit, content: @Composable () -> Unit) {
    val c = LocalAppColors.current
    Surface(
        shape = RoundedCornerShape(Radius.md),
        color = c.base.surface,
        border = BorderStroke(1.dp, if (open) c.accent.copy(alpha = 0.7f) else c.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onToggle).heightIn(min = 52.dp).padding(horizontal = Space.lg, vertical = Space.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MotoType.body, color = c.base.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                if (summary != null && !open) Text(summary, style = MotoType.label, color = c.base.textMuted, maxLines = 1, modifier = Modifier.padding(start = Space.sm))
                Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, if (open) tr("Κλείσιμο") else tr("Άνοιγμα"), tint = if (open) c.accent else c.base.textMuted)
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = open,
                enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
                exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut(),
            ) {
                Column(Modifier.padding(start = Space.lg, end = Space.lg, bottom = Space.md), verticalArrangement = Arrangement.spacedBy(Space.sm)) { content() }
            }
        }
    }
}

/** Διακόπτης μέσα σε υπομενού: χωρίς δικό του φόντο/εσοχή, ίδιο ύψος παντού. */
@Composable
internal fun InnerSwitch(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalAppColors.current
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = Space.sm)) {
            Text(title, style = MotoType.body, color = c.base.text)
            if (subtitle != null) Text(subtitle, style = MotoType.label, color = c.base.textMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = c.onAccent, checkedTrackColor = c.accent, uncheckedThumbColor = c.base.textMuted, uncheckedTrackColor = c.base.surface3, uncheckedBorderColor = c.base.borderInput),
        )
    }
}
