package app.motonav.ui

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.motonav.data.DisplayPrefs
import app.motonav.geo.LatLon
import app.motonav.i18n.tr
import app.motonav.i18n.trf
import app.motonav.ui.theme.LocalAppColors
import app.motonav.ui.theme.MotoType
import app.motonav.ui.theme.Radius
import app.motonav.ui.theme.Space
import app.motonav.ui.theme.ThemeMode
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.Style
import org.maplibre.android.snapshotter.MapSnapshotter

/** «Επιλογές χάρτη»: ανοίγει από τις Γρήγορες ενέργειες και από τις Ρυθμίσεις → Χάρτης. */
object MapOptionsUi {
    var open by mutableStateOf(false)

    /** Προεπισκοπήσεις ανά στυλ + θέση (μένουν όσο τρέχει η εφαρμογή). */
    internal val previews = mutableStateMapOf<String, Bitmap>()
}

/**
 * Φύλλο όπως στο Sygic: τύπος χάρτη (με αληθινή εικόνα του χάρτη εκεί που είσαι), εμφάνιση, κλίση,
 * και κάρτες-διακόπτες για ό,τι φαίνεται πάνω στον χάρτη (3D κτίρια, κίνηση, ανάγλυφο, ισοϋψείς, χώμα, 3D έδαφος).
 */
@Composable
fun MapOptionsSheet(
    display: DisplayPrefs,
    onDisplayChange: (DisplayPrefs) -> Unit,
    themeMode: ThemeMode,
    onTheme: (ThemeMode) -> Unit,
    here: LatLon?,
    dark: Boolean,
    ownDark: String,
    ownLight: String,
    landscape: Boolean,
    onClose: () -> Unit,
) {
    val c = LocalAppColors.current
    Box(
        Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = if (app.motonav.ui.theme.Glass.active) 0f else 0.35f))
            .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = onClose),
    ) {
        Surface(
            shape = if (landscape) RoundedCornerShape(Radius.lg) else RoundedCornerShape(topStart = Radius.lg, topEnd = Radius.lg),
            color = c.base.surface,
            border = BorderStroke(1.dp, c.outline),
            modifier = (if (landscape) Modifier.align(Alignment.CenterEnd).safeDrawingPadding().padding(Space.sm).width(420.dp)
            else Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = 760.dp).safeDrawingPadding())
                .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {},
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Επιλογές χάρτη"), style = MotoType.title.copy(fontWeight = FontWeight.Bold), color = c.base.text, modifier = Modifier.weight(1f))
                    Surface(shape = CircleShape, color = c.base.surface2, onClick = onClose, modifier = Modifier.size(48.dp)) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Close, contentDescription = tr("Κλείσιμο"), tint = c.base.text) }
                    }
                }

                // ---- Τύπος χάρτη
                Section(tr("Τύπος χάρτη"))
                val hasKey = display.maptilerKey.isNotBlank()
                val choices = MapStyles.choices.filter { it.id.isEmpty() || hasKey }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                    items(choices, key = { it.id }) { ch ->
                        val url = if (ch.id.isEmpty()) (if (dark) ownDark else ownLight)
                        else MapStyles.urls(ch.id, dark, display.maptilerKey, ownDark).first()
                        Column(Modifier.width(104.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                            CardFrame(selected = display.mapStyle == ch.id, onClick = { onDisplayChange(display.copy(mapStyle = ch.id)) }, modifier = Modifier.size(104.dp)) {
                                StylePreview(url, here)
                            }
                            Text(ch.name, style = MotoType.label.copy(fontWeight = FontWeight.SemiBold), color = c.base.text, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        }
                    }
                }
                if (!hasKey) Text(tr("Για Δορυφορικό, Outdoor, Topo κ.ά. βάλε το δωρεάν κλειδί MapTiler στις Ρυθμίσεις → Χάρτης."), style = MotoType.label, color = c.base.textMuted)

                // ---- Εμφάνιση
                Section(tr("Εμφάνιση"))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    listOf(ThemeMode.DARK to tr("Σκούρο"), ThemeMode.LIGHT to tr("Φωτεινό"), ThemeMode.AUTO to tr("Αυτόματο")).forEach { (mode, label) ->
                        TextChoice(label, themeMode == mode || (mode == ThemeMode.DARK && themeMode == ThemeMode.AMOLED), { onTheme(mode) }, Modifier.weight(1f))
                    }
                }

                // ---- Κλίση χάρτη (στην πλοήγηση)
                Section(tr("Κλίση χάρτη"))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    IllusCard("2D", display.navTilt == 0, { onDisplayChange(display.copy(navTilt = 0)) }, Modifier.weight(1f)) { drawTilt(0f) }
                    IllusCard(tr("3D λίγη"), display.navTilt in 1..49, { onDisplayChange(display.copy(navTilt = 40)) }, Modifier.weight(1f)) { drawTilt(0.5f) }
                    IllusCard("3D", display.navTilt >= 50, { onDisplayChange(display.copy(navTilt = 56)) }, Modifier.weight(1f)) { drawTilt(1f) }
                }

                // ---- Προβολή χάρτη: κάρτες-διακόπτες
                Section(tr("Προβολή χάρτη"))
                val toggles = buildList<Triple<String, Boolean, Pair<() -> Unit, DrawScope.() -> Unit>>> {
                    add(Triple(tr("3D κτίρια"), display.mapBuildings == 2, ({ onDisplayChange(display.copy(mapBuildings = if (display.mapBuildings == 2) 1 else 2)) } to { drawBuildings() })))
                    if (display.tomtomKey.isNotBlank()) add(Triple(tr("Κυκλοφορία"), display.trafficAllRoads, ({ onDisplayChange(display.copy(trafficAllRoads = !display.trafficAllRoads)) } to { drawTraffic() })))
                    add(Triple(tr("Ανάγλυφο"), display.showRelief, ({ onDisplayChange(display.copy(showRelief = !display.showRelief)) } to { drawRelief() })))
                    add(Triple(tr("Ισοϋψείς"), display.showContours, ({ onDisplayChange(display.copy(showContours = !display.showContours)) } to { drawContours() })))
                    add(Triple(tr("Χωματόδρομοι"), display.showDirt, ({ onDisplayChange(display.copy(showDirt = !display.showDirt)) } to { drawDirt() })))
                    if (Engine.HAS_3D) add(Triple(tr("3D έδαφος"), display.terrain3d, ({ onDisplayChange(display.copy(terrain3d = !display.terrain3d)) } to { drawTerrain() })))
                }
                toggles.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        row.forEach { (label, on, actions) -> IllusCard(label, on, actions.first, Modifier.weight(1f), actions.second) }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                if (Engine.HAS_3D && display.terrain3d) {
                    Text(trf("Ύψος βουνών (3D): ×{0}", String.format(java.util.Locale.US, "%.2f", display.terrainHeight).trimEnd('0').trimEnd('.')), style = MotoType.body, color = c.base.text)
                    Text(tr("Το 3D έδαφος φαίνεται όταν γέρνει ο χάρτης (κλίση 3D ή δύο δάχτυλα προς τα πάνω)."), style = MotoType.label, color = c.base.textMuted)
                    Slider(
                        value = display.terrainHeight,
                        onValueChange = { onDisplayChange(display.copy(terrainHeight = (it * 4).toInt() / 4f)) },
                        valueRange = 1f..3f,
                        steps = 7,
                        colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.base.surface3),
                    )
                }
            }
        }
    }
}

@Composable
private fun Section(text: String) {
    Text(text, style = MotoType.label, color = LocalAppColors.current.base.textMuted, modifier = Modifier.padding(top = Space.xs))
}

/** Πλαίσιο κάρτας: στρογγυλεμένο, με παχύ περίγραμμα στο χρώμα της εφαρμογής όταν είναι επιλεγμένο. */
@Composable
private fun CardFrame(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = LocalAppColors.current
    val shape = RoundedCornerShape(Radius.lg)
    Box(
        modifier
            .clip(shape)
            .border(if (selected) 3.dp else 1.dp, if (selected) c.accent else c.outline.copy(alpha = 0.5f), shape)
            .clickable(onClick = onClick),
    ) { content() }
}

/** Κάρτα με εικονογράφηση και όνομα από κάτω (ίδιο μέγεθος όλες, ίδιο κενό). */
@Composable
private fun IllusCard(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, draw: DrawScope.() -> Unit) {
    val c = LocalAppColors.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        CardFrame(selected, onClick, Modifier.fillMaxWidth().aspectRatio(1f)) {
            Canvas(Modifier.fillMaxSize()) { draw() }
        }
        Text(label, style = MotoType.label.copy(fontWeight = FontWeight.SemiBold), color = if (selected) c.base.text else c.base.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/** Αληθινή εικόνα του χάρτη (MapSnapshotter) στο σημείο που είσαι, με αυτό το στυλ. */
@Composable
private fun StylePreview(url: String, here: LatLon?) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val center = here ?: LatLon(37.9755, 23.7349)
    val key = url + "|" + String.format(java.util.Locale.US, "%.3f,%.3f", center.lat, center.lon)
    val bmp = MapOptionsUi.previews[key]
    if (bmp == null) {
        DisposableEffect(key) {
            val px = (104 * density).toInt()
            val opts = MapSnapshotter.Options(px, px)
                .withStyleBuilder(Style.Builder().fromUri(url))
                .withCameraPosition(CameraPosition.Builder().target(LatLng(center.lat, center.lon)).zoom(14.5).build())
                .withLogo(false)
                .withPixelRatio(1f)
            val shot = runCatching { MapSnapshotter(context, opts) }.getOrNull()
            shot?.start({ s -> runCatching { MapOptionsUi.previews[key] = s.bitmap } }, { /* χωρίς internet: μένει το γκρι */ })
            onDispose { runCatching { shot?.cancel() } }
        }
    }
    Box(Modifier.fillMaxSize().background(c.base.surface2), contentAlignment = Alignment.Center) {
        if (bmp != null) Image(bmp.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

// ---------- Εικονογραφήσεις (απλά σχήματα, ίδια παλέτα με τον σκούρο χάρτη) ----------

private val BG = Color(0xFF2A303B)
private val BLOCK = Color(0xFF353C48)
private val ROAD = Color(0xFF5A6474)
private val ROAD_LIGHT = Color(0xFF7D8899)

private fun DrawScope.base() = drawRect(BG)

private fun DrawScope.arrow(cx: Float, cy: Float, w: Float, flat: Float) {
    val h = w * (1.1f - 0.45f * flat)
    drawOval(Color(0x55000000), topLeft = Offset(cx - w * 0.9f, cy - h * 0.55f * (1 - 0.4f * flat)), size = Size(w * 1.8f, h * 1.1f * (1 - 0.4f * flat)))
    val p = Path().apply {
        moveTo(cx, cy - h * 0.6f)
        lineTo(cx + w * 0.55f, cy + h * 0.45f)
        lineTo(cx, cy + h * 0.2f)
        lineTo(cx - w * 0.55f, cy + h * 0.45f)
        close()
    }
    drawPath(p, Color.White)
}

/** Κλίση: 0 = από πάνω (ίσιος δρόμος), 1 = προοπτική (ο δρόμος στενεύει προς τα πάνω, κτίρια στο πλάι). */
private fun DrawScope.drawTilt(t: Float) {
    base()
    val w = size.width
    val h = size.height
    val topHalf = w * (0.16f - 0.12f * t)
    val bottomHalf = w * 0.2f
    if (t > 0f) {
        // κτίρια στο πλάι, με ύψος ανάλογα με την κλίση
        val bh = h * 0.35f * t
        drawRect(BLOCK, topLeft = Offset(0f, h * 0.1f), size = Size(w * 0.22f, h * 0.55f + bh))
        drawRect(BLOCK, topLeft = Offset(w * 0.78f, h * 0.1f), size = Size(w * 0.22f, h * 0.55f + bh))
    } else {
        drawRect(BLOCK, topLeft = Offset(w * 0.05f, h * 0.1f), size = Size(w * 0.2f, h * 0.8f))
        drawRect(BLOCK, topLeft = Offset(w * 0.75f, h * 0.1f), size = Size(w * 0.2f, h * 0.8f))
    }
    val road = Path().apply {
        moveTo(w / 2 - topHalf, 0f); lineTo(w / 2 + topHalf, 0f)
        lineTo(w / 2 + bottomHalf, h); lineTo(w / 2 - bottomHalf, h); close()
    }
    drawPath(road, ROAD)
    drawLine(ROAD_LIGHT, Offset(w / 2, 0f), Offset(w / 2, h), strokeWidth = w * 0.03f)
    arrow(w / 2, h * 0.66f, w * 0.17f, t)
}

private fun DrawScope.drawBuildings() {
    base()
    val w = size.width
    val h = size.height
    drawPath(Path().apply { moveTo(w * 0.55f, h); lineTo(w * 0.95f, h * 0.55f); lineTo(w, h * 0.6f); lineTo(w * 0.7f, h); close() }, ROAD)
    fun block(x: Float, y: Float, bw: Float, bh: Float, d: Float) {
        drawRect(Color(0xFF8A919C), topLeft = Offset(x, y), size = Size(bw, bh))
        drawPath(Path().apply { moveTo(x + bw, y); lineTo(x + bw + d, y + d * 0.6f); lineTo(x + bw + d, y + bh + d * 0.6f); lineTo(x + bw, y + bh); close() }, Color(0xFF5E6570))
        drawPath(Path().apply { moveTo(x, y); lineTo(x + d, y - d * 0.0f + d * 0.6f - d * 0.6f); lineTo(x + bw + d, y + d * 0.6f - d * 0.6f); lineTo(x + bw, y); close() }, Color(0xFFA5ACB6))
    }
    block(w * 0.08f, h * 0.18f, w * 0.26f, h * 0.7f, w * 0.1f)
    block(w * 0.4f, h * 0.38f, w * 0.18f, h * 0.45f, w * 0.08f)
}

private fun DrawScope.drawTraffic() {
    base()
    val w = size.width
    val h = size.height
    drawRect(BLOCK, topLeft = Offset(w * 0.1f, h * 0.1f), size = Size(w * 0.3f, h * 0.25f))
    drawRect(BLOCK, topLeft = Offset(w * 0.55f, h * 0.55f), size = Size(w * 0.35f, h * 0.3f))
    val sw = w * 0.07f
    drawLine(Color(0xFFE5534B), Offset(w * 0.25f, 0f), Offset(w * 0.12f, h), strokeWidth = sw)
    drawLine(Color(0xFFF29A3A), Offset(0f, h * 0.45f), Offset(w, h * 0.38f), strokeWidth = sw)
    drawLine(Color(0xFF4CAF50), Offset(0f, h * 0.78f), Offset(w, h * 0.72f), strokeWidth = sw)
    drawLine(ROAD_LIGHT, Offset(w * 0.7f, 0f), Offset(w * 0.78f, h), strokeWidth = sw * 0.7f)
}

private fun DrawScope.drawRelief() {
    base()
    val w = size.width
    val h = size.height
    val hill = Path().apply {
        moveTo(0f, h); lineTo(0f, h * 0.7f)
        cubicTo(w * 0.2f, h * 0.4f, w * 0.35f, h * 0.25f, w * 0.5f, h * 0.3f)
        cubicTo(w * 0.65f, h * 0.35f, w * 0.8f, h * 0.55f, w, h * 0.45f)
        lineTo(w, h); close()
    }
    drawPath(hill, Brush.linearGradient(listOf(Color(0xFF6B7380), Color(0xFF1C2028)), start = Offset(w * 0.2f, h * 0.2f), end = Offset(w * 0.8f, h)))
    drawPath(Path().apply { moveTo(w * 0.5f, h * 0.3f); cubicTo(w * 0.55f, h * 0.55f, w * 0.5f, h * 0.8f, w * 0.6f, h) }, Color(0x33000000), style = Stroke(w * 0.08f))
}

private fun DrawScope.drawContours() {
    base()
    val w = size.width
    val h = size.height
    for (i in 1..5) {
        val k = i / 5f
        drawOval(Color(0xFFB08968).copy(alpha = 0.35f + 0.1f * i), topLeft = Offset(w * (0.5f - 0.45f * k), h * (0.5f - 0.38f * k)), size = Size(w * 0.9f * k, h * 0.76f * k), style = Stroke(w * 0.018f))
    }
}

private fun DrawScope.drawDirt() {
    drawRect(Color(0xFF2E3B2C))
    val w = size.width
    val h = size.height
    val trail = Path().apply {
        moveTo(w * 0.2f, h)
        cubicTo(w * 0.1f, h * 0.65f, w * 0.85f, h * 0.6f, w * 0.6f, h * 0.35f)
        cubicTo(w * 0.45f, h * 0.2f, w * 0.55f, h * 0.05f, w * 0.7f, 0f)
    }
    drawPath(trail, Color(0xFFA67C52), style = Stroke(w * 0.07f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(w * 0.08f, w * 0.05f))))
}

private fun DrawScope.drawTerrain() {
    drawRect(Color(0xFF2D3540))
    val w = size.width
    val h = size.height
    drawPath(Path().apply { moveTo(0f, h * 0.85f); lineTo(w * 0.35f, h * 0.2f); lineTo(w * 0.7f, h * 0.85f); close() }, Color(0xFF4E7A4E))
    drawPath(Path().apply { moveTo(w * 0.35f, h * 0.2f); lineTo(w * 0.7f, h * 0.85f); lineTo(w * 0.42f, h * 0.85f); close() }, Color(0xFF3B5E3B))
    drawPath(Path().apply { moveTo(w * 0.4f, h * 0.9f); lineTo(w * 0.72f, h * 0.35f); lineTo(w, h * 0.9f); close() }, Color(0xFF5F8F5F))
    drawRect(Color(0xFF26301F), topLeft = Offset(0f, h * 0.85f), size = Size(w, h * 0.15f))
    val road = Path().apply {
        moveTo(w * 0.45f, h)
        cubicTo(w * 0.5f, h * 0.85f, w * 0.75f, h * 0.8f, w * 0.62f, h * 0.65f)
        cubicTo(w * 0.55f, h * 0.55f, w * 0.7f, h * 0.48f, w * 0.72f, h * 0.42f)
    }
    drawPath(road, Color(0xFFB9BEC6), style = Stroke(w * 0.05f, cap = StrokeCap.Round))
}
