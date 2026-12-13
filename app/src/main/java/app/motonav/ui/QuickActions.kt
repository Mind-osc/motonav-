package app.motonav.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Warning
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.motonav.data.DisplayPrefs
import app.motonav.net.OsmNotes
import app.motonav.routing.RoutePoi
import app.motonav.routing.RoutePoiKind
import app.motonav.trips.TripMeter
import app.motonav.trips.TripMeterData
import app.motonav.ui.theme.LocalAppColors
import app.motonav.ui.theme.MotoType
import app.motonav.ui.theme.Radius
import app.motonav.ui.theme.Space
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import app.motonav.i18n.tr

private val ORANGE = Color(0xFFF5A623)
private val BLUE = Color(0xFF3D9BFF)

/** «12,4 km» / «850 m». */
private fun km(m: Double): String =
    if (m < 1000) "${m.toInt()} m" else String.format(Locale("el", "GR"), "%.1f km", m / 1000)

private fun hms(s: Double): String {
    val t = s.toLong().coerceAtLeast(0)
    return String.format(Locale.US, "%d:%02d:%02d", t / 3600, (t / 60) % 60, t % 60)
}

/**
 * Μετρητής ταξιδιού A/B, μικρός: τα 4 βασικά σε 2×2, τα κουμπιά (παύση, μηδενισμός, A↔B) δίπλα στον τίτλο,
 * και «Περισσότερα» για τα υπόλοιπα (χρόνοι στάσης, μέσες, ανάβαση/κατάβαση).
 */
@Composable
fun TripMeterCard(modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    var more by remember { mutableStateOf(false) }
    val useB = TripMeter.showB
    val m: TripMeterData = if (useB) TripMeter.b else TripMeter.a
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            Text(if (useB) "Trip B" else "Trip A", style = MotoType.title.copy(fontWeight = FontWeight.Bold), color = c.base.text)
            if (m.paused) Text(tr("ΠΑΥΣΗ"), style = MotoType.label, color = ORANGE)
            Spacer(Modifier.weight(1f))
            SmallRound(if (m.paused) Glyph.PLAY else Glyph.PAUSE, ORANGE) { TripMeter.togglePause() }
            SmallRound(Glyph.RESET, BLUE) { TripMeter.reset() }
            SmallRound(Glyph.SWAP, BLUE) { TripMeter.swap() }
        }
        val main = listOf(
            tr("ΑΠΟΣΤΑΣΗ") to String.format(Locale("el", "GR"), "%.1f km", m.distanceM / 1000),
            tr("ΧΡΟΝΟΣ ΤΑΞΙΔΙΟΥ") to hms(m.movingS),
            tr("ΜΕΣΗ ΚΙΝΗΣΗΣ") to "${m.avgMovingKmh.toInt()} km/h",
            tr("ΜΕΓ. ΤΑΧΥΤΗΤΑ") to "${m.maxKmh.toInt()} km/h",
        )
        main.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                row.forEach { (label, value) -> StatCell(label, value, Modifier.weight(1f)) }
            }
        }
        if (more) {
            val rest = listOf(
                tr("ΣΥΝΟΛΙΚΟΣ ΧΡΟΝΟΣ") to hms(m.totalS(now)),
                tr("ΔΙΑΡΚΕΙΑ ΣΤΑΣΗΣ") to hms(m.stoppedS(now)),
                tr("ΣΥΝΟΛΙΚΗ ΜΕΣΗ") to "${m.avgTotalKmh(now).toInt()} km/h",
                tr("ΑΝΟΔΟΣ") to "${m.ascentM.toInt()} m",
                tr("ΚΑΤΑΒΑΣΗ") to "${m.descentM.toInt()} m",
            )
            rest.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    row.forEach { (label, value) -> StatCell(label, value, Modifier.weight(1f)) }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Text(
                if (useB) tr("Το Trip B μηδενίζεται μόνο από σένα.") else tr("Το Trip A είναι η τωρινή διαδρομή· ξεκινά μόνο του με το «Ξεκίνα»."),
                style = MotoType.label.copy(fontWeight = FontWeight.Normal), color = c.base.textMuted,
            )
        }
        Text(
            if (more) tr("Λιγότερα ▴") else tr("Περισσότερα ▾"),
            style = MotoType.label, color = c.accent,
            modifier = Modifier.fillMaxWidth().clickable { more = !more }.padding(vertical = Space.xs),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    Surface(shape = RoundedCornerShape(Radius.md), color = c.base.surface2, modifier = modifier) {
        Column(Modifier.padding(horizontal = Space.md, vertical = Space.sm)) {
            Text(label, style = MotoType.label.copy(letterSpacing = 1.sp, fontSize = 11.sp, fontWeight = FontWeight.Normal), color = c.base.textMuted, maxLines = 1)
            Text(value, style = MotoType.title.copy(fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum"), color = c.base.text, maxLines = 1)
        }
    }
}

private enum class Glyph { PAUSE, PLAY, RESET, SWAP, DOT }

/** Εικονίδια ζωγραφισμένα με το ίδιο πάχος και μέγεθος (όλα ίδια οπτικά, κανένα «τεράστιο»). */
@Composable
private fun GlyphIcon(g: Glyph, color: Color, size: androidx.compose.ui.unit.Dp = 24.dp) {
    androidx.compose.foundation.Canvas(Modifier.size(size)) {
        val w = this.size.width
        val sw = w * 0.11f
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
        when (g) {
            Glyph.PAUSE -> {
                drawLine(color, androidx.compose.ui.geometry.Offset(w * 0.36f, w * 0.22f), androidx.compose.ui.geometry.Offset(w * 0.36f, w * 0.78f), sw * 1.3f, androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(color, androidx.compose.ui.geometry.Offset(w * 0.64f, w * 0.22f), androidx.compose.ui.geometry.Offset(w * 0.64f, w * 0.78f), sw * 1.3f, androidx.compose.ui.graphics.StrokeCap.Round)
            }
            Glyph.PLAY -> {
                val p = androidx.compose.ui.graphics.Path().apply { moveTo(w * 0.32f, w * 0.2f); lineTo(w * 0.8f, w * 0.5f); lineTo(w * 0.32f, w * 0.8f); close() }
                drawPath(p, color, style = stroke)
            }
            Glyph.RESET -> {
                drawArc(color, 40f, 290f, false, androidx.compose.ui.geometry.Offset(w * 0.2f, w * 0.2f), androidx.compose.ui.geometry.Size(w * 0.6f, w * 0.6f), style = stroke)
                val p = androidx.compose.ui.graphics.Path().apply { moveTo(w * 0.80f, w * 0.18f); lineTo(w * 0.80f, w * 0.42f); lineTo(w * 0.56f, w * 0.42f) }
                drawPath(p, color, style = stroke)
            }
            Glyph.SWAP -> {
                drawLine(color, androidx.compose.ui.geometry.Offset(w * 0.2f, w * 0.36f), androidx.compose.ui.geometry.Offset(w * 0.8f, w * 0.36f), sw, androidx.compose.ui.graphics.StrokeCap.Round)
                drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(w * 0.64f, w * 0.2f); lineTo(w * 0.8f, w * 0.36f); lineTo(w * 0.64f, w * 0.52f) }, color, style = stroke)
                drawLine(color, androidx.compose.ui.geometry.Offset(w * 0.8f, w * 0.66f), androidx.compose.ui.geometry.Offset(w * 0.2f, w * 0.66f), sw, androidx.compose.ui.graphics.StrokeCap.Round)
                drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(w * 0.36f, w * 0.5f); lineTo(w * 0.2f, w * 0.66f); lineTo(w * 0.36f, w * 0.82f) }, color, style = stroke)
            }
            Glyph.DOT -> drawCircle(color, w * 0.3f)
        }
    }
}

@Composable
private fun SmallRound(glyph: Glyph, color: Color, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Surface(shape = CircleShape, color = c.base.surface2, border = BorderStroke(1.dp, c.outline), onClick = onClick, modifier = Modifier.size(40.dp)) {
        Box(contentAlignment = Alignment.Center) { GlyphIcon(glyph, color, 18.dp) }
    }
}

/** Τετράγωνο ενέργειας: εικονίδιο και μία λέξη. Όλα ίδιο μέγεθος, ίδιο κενό (πλέγμα 3×2). */
@Composable
private fun QuickTile(icon: @Composable () -> Unit, label: String, tint: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Surface(
        shape = RoundedCornerShape(Radius.md),
        color = c.base.surface2,
        border = BorderStroke(1.dp, c.outline.copy(alpha = 0.6f)),
        onClick = onClick,
        modifier = modifier.height(76.dp),
    ) {
        Column(Modifier.padding(Space.xs), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.xs, Alignment.CenterVertically)) {
            Box(Modifier.size(36.dp).background(tint.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) {
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides tint) { icon() }
            }
            Text(label, style = MotoType.label.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp), color = c.base.text, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}

/** Κουμπί με μονόχρωμο εικονίδιο και κείμενο (στο χρώμα του κειμένου, όχι έγχρωμο). */
@Composable
private fun IconTextButton(icon: Int, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Surface(
        shape = RoundedCornerShape(Radius.md),
        color = c.base.surface2,
        border = BorderStroke(1.dp, c.outline),
        onClick = onClick,
        modifier = modifier.height(48.dp),
    ) {
        Row(Modifier.padding(horizontal = Space.sm), horizontalArrangement = Arrangement.spacedBy(Space.sm, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(icon), contentDescription = null, tint = c.base.text, modifier = Modifier.size(20.dp))
            Text(label, style = MotoType.label, color = c.base.text, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}

/** Ομάδα: μικρός τίτλος και από κάτω μία σειρά επιλογών. */
@Composable
private fun Labeled(title: String, content: @Composable () -> Unit) {
    val c = LocalAppColors.current
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Text(title.uppercase(Locale("el", "GR")), style = MotoType.label.copy(letterSpacing = 1.5.sp, fontWeight = FontWeight.Normal, fontSize = 11.sp), color = c.base.textMuted)
        content()
    }
}

@Composable
private fun MIcon(v: androidx.compose.ui.graphics.vector.ImageVector, tint: Color) =
    androidx.compose.material3.Icon(v, null, tint = tint, modifier = Modifier.size(20.dp))

@Composable
private fun SectionTitle(text: String) {
    val c = LocalAppColors.current
    Text(text.uppercase(Locale("el", "GR")), style = MotoType.label.copy(letterSpacing = 1.5.sp, fontWeight = FontWeight.Normal), color = c.base.textMuted, modifier = Modifier.padding(top = Space.sm))
}

/**
 * «Γρήγορες ενέργειες»: πλαϊνή στήλη στο οριζόντιο (ο χάρτης μένει ορατός), από κάτω στο όρθιο.
 * Πάνω ο μετρητής ταξιδιού, μετά πλακίδια, μετά οι διακόπτες που αλλάζεις στον δρόμο.
 */
@Composable
fun QuickActionsPanel(
    landscape: Boolean,
    display: DisplayPrefs,
    onDisplayChange: (DisplayPrefs) -> Unit,
    recording: Boolean,
    recordingPaused: Boolean,
    muted: Boolean,
    onRecord: () -> Unit,
    onMute: () -> Unit,
    onHazard: () -> Unit,
    onMapReport: () -> Unit,
    onSaveHere: () -> Unit,
    onClose: () -> Unit,
    themeMode: app.motonav.ui.theme.ThemeMode = app.motonav.ui.theme.ThemeMode.DARK,
    onTheme: (app.motonav.ui.theme.ThemeMode) -> Unit = {},
    onToggleNorth: () -> Unit = {},
    onShareHere: () -> Unit = {},
) {
    val c = LocalAppColors.current
    val backdrop = if (landscape) Modifier else Modifier
        .background(Color.Black.copy(alpha = if (app.motonav.ui.theme.Glass.active) 0f else 0.35f))
        .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = onClose)
    Box(Modifier.fillMaxSize().then(backdrop)) {
        Surface(
            shape = if (landscape) RoundedCornerShape(Radius.lg) else RoundedCornerShape(topStart = Radius.lg, topEnd = Radius.lg),
            color = c.base.surface,
            border = BorderStroke(1.dp, c.outline),
            modifier = if (landscape) {
                Modifier.align(Alignment.CenterEnd).safeDrawingPadding().padding(Space.sm).width(400.dp).fillMaxHeight()
            } else {
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = 720.dp).safeDrawingPadding()
            },
        ) {
            Column {
                // Επικεφαλίδα: πίσω, τίτλος
                Row(Modifier.padding(Space.md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                    Surface(shape = CircleShape, color = c.base.surface2, onClick = onClose, modifier = Modifier.size(52.dp)) {
                        Box(contentAlignment = Alignment.Center) { Text("‹", fontSize = 34.sp, color = c.base.text, fontWeight = FontWeight.Bold) }
                    }
                    Text(tr("Γρήγορες ενέργειες"), style = MotoType.title.copy(fontWeight = FontWeight.Bold), color = c.base.text, modifier = Modifier.weight(1f))
                    // Αλλαγή διάταξης: κλείνει το μενού και τα στοιχεία της οθόνης σέρνονται με το δάχτυλο.
                    TextChoice(tr("✥ Διάταξη"), false, {
                        app.motonav.ui.LayoutPrefs.editing = true
                        app.motonav.ui.LayoutPrefs.selected = null
                        onClose()
                    })
                }
                HorizontalDivider(color = c.outline.copy(alpha = 0.6f))
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(Space.md),
                    verticalArrangement = Arrangement.spacedBy(Space.md),
                ) {
                    // Τύπος χάρτη, εμφάνιση, κλίση, 3D κτίρια/έδαφος κ.λπ.: στο φύλλο «Επιλογές χάρτη».
                    // Δύο μισά κουμπιά, ίδιο ύψος, ίδιο κενό: Επιλογές χάρτη · Διακόπτες (όλα τα on/off της εφαρμογής).
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        IconTextButton(app.motonav.R.drawable.ic_md_map, tr("Επιλογές χάρτη"), Modifier.weight(1f)) { onClose(); MapOptionsUi.open = true }
                        IconTextButton(app.motonav.R.drawable.ic_md_toggle_on, tr("Διακόπτες"), Modifier.weight(1f)) { onClose(); QuickSwitchesUi.open = true }
                    }
                    // Μετρητής ταξιδιού (μικρός· τα υπόλοιπα με «Περισσότερα»).
                    HorizontalDivider(color = c.outline.copy(alpha = 0.6f))
                    TripMeterCard()
                }
            }
        }
    }
}

/** Στην πλοήγηση: «⛽ 12 km · ☕ 3,4 km …». Πάτημα: στάση εκεί. */
@Composable
fun NextPoisBar(next: List<RoutePoi>, progressM: Double, onPick: (RoutePoi) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    if (next.isEmpty()) {
        // Στην «Αλλαγή διάταξης» φαίνεται πάντα (δείγμα), για να μετακινείται/μεγαλώνει/κρύβεται σαν τα άλλα.
        if (LayoutPrefs.editing) {
            Surface(shape = RoundedCornerShape(Radius.md), color = c.base.surface, border = BorderStroke(1.dp, c.outline), modifier = modifier) {
                Row(Modifier.heightIn(min = 40.dp).padding(horizontal = Space.sm), verticalAlignment = Alignment.CenterVertically) {
                    Text("⛽ ☕ 🍴", fontSize = 16.sp)
                }
            }
        }
        return
    }
    // Όσα δεν χωράνε τα βλέπεις σέρνοντας τη σειρά (πριν, το τελευταίο «στριμωχνόταν» και παραμορφωνόταν).
    Row(modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
        next.forEach { p ->
            Surface(
                shape = RoundedCornerShape(Radius.md),
                color = c.base.surface,
                border = BorderStroke(1.dp, c.outline),
                onClick = { onPick(p) },
            ) {
                Row(Modifier.heightIn(min = 40.dp).padding(horizontal = Space.sm), verticalAlignment = Alignment.CenterVertically) {
                    Text(p.kind.emoji, fontSize = 16.sp)
                    Spacer(Modifier.width(4.dp))
                    Text(km(p.alongM - progressM), style = MotoType.label.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = c.base.text, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/** «Αναφορά χάρτη»: σημείωση στο OpenStreetMap εκεί που είσαι. */
@Composable
fun MapReportSheet(lat: Double?, lon: Double?, onClose: () -> Unit) {
    val c = LocalAppColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var kind by remember { mutableStateOf<OsmNotes.Kind?>(null) }
    var text by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))) {
        Surface(
            shape = RoundedCornerShape(topStart = Radius.lg, topEnd = Radius.lg),
            color = c.base.surface,
            border = BorderStroke(1.dp, c.outline),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().safeDrawingPadding(),
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                Text(tr("Αναφορά χάρτη"), style = MotoType.title.copy(fontWeight = FontWeight.Bold), color = c.base.text)
                Text(
                    tr("Πάει ως σημείωση στο OpenStreetMap, στο σημείο που είσαι. Οι εθελοντές της περιοχής διορθώνουν τον χάρτη, και η διόρθωση έρχεται και στο Streetwolf."),
                    style = MotoType.label.copy(fontWeight = FontWeight.Normal), color = c.base.textMuted,
                )
                if (lat == null || lon == null) {
                    Text(tr("Χρειάζεται στίγμα GPS."), style = MotoType.body, color = c.base.text)
                } else {
                    OsmNotes.Kind.entries.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                            row.forEach { k -> TextChoice(k.label, kind == k, { kind = k }, Modifier.weight(1f)) }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it.take(500) },
                        label = { Text(tr("Λεπτομέρειες (π.χ. όνομα δρόμου), προαιρετικά")) },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    TextChoice(tr("Άκυρο"), false, onClose, Modifier.weight(1f))
                    TextChoice(if (busy) tr("Αποστολή…") else tr("Αποστολή"), kind != null && lat != null, {
                        val k = kind ?: return@TextChoice
                        if (busy || lat == null || lon == null) return@TextChoice
                        busy = true
                        scope.launch {
                            val r = runCatching { OsmNotes.create(lat, lon, k, text) }
                            busy = false
                            val msg = if (r.isSuccess) tr("Ευχαριστούμε! Η σημείωση στάλθηκε στο OpenStreetMap.") else tr("Δεν στάλθηκε (χρειάζεται internet). Δοκίμασε ξανά.")
                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                            if (r.isSuccess) onClose()
                        }
                    }, Modifier.weight(1f))
                }
            }
        }
    }
}
