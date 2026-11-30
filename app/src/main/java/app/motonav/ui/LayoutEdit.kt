package app.motonav.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.offset
import app.motonav.i18n.tr
import app.motonav.i18n.trf
import app.motonav.ui.theme.LocalAppColors
import app.motonav.ui.theme.MotoType
import app.motonav.ui.theme.Radius
import app.motonav.ui.theme.Space
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * «Αλλαγή διάταξης»: κάθε στοιχείο της οθόνης πλοήγησης (οδηγίες, ταχύτητα, κουμπιά, g, καιρός…) μετακινείται
 * ελεύθερα με το δάχτυλο, μικραίνει/μεγαλώνει και κρύβεται. Αποθηκεύεται χωριστά για όρθιο και πλάγιο κινητό.
 *
 * Κάθε στοιχείο κρατάει μόνο τη μετατόπιση από τη θέση που έχει από προεπιλογή (dp), το μέγεθος (κλίμακα) και
 * αν είναι κρυμμένο — έτσι «Επαναφορά» = τα πάντα στη θέση τους.
 */
data class Placement(val dx: Float = 0f, val dy: Float = 0f, val scale: Float = 1f, val hidden: Boolean = false)

object LayoutPrefs {
    private const val FILE = "layout"
    private var loaded = false
    private var prefs: android.content.SharedPreferences? = null

    /** Θέσεις για όρθιο ("p") και πλάγιο ("l"): "<o>:<id>" → Placement. */
    val placements = mutableStateMapOf<String, Placement>()

    /** Ανοιχτή η επεξεργασία (από τις Γρήγορες ενέργειες → «Αλλαγή διάταξης»). */
    var editing by mutableStateOf(false)
    var selected by mutableStateOf<String?>(null)
    var selectedLabel by mutableStateOf("")

    fun init(c: Context) {
        if (loaded) return
        loaded = true
        prefs = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        runCatching {
            val o = JSONObject(prefs?.getString("all", "{}") ?: "{}")
            o.keys().forEach { k ->
                val p = o.getJSONObject(k)
                placements[k] = Placement(
                    p.optDouble("dx", 0.0).toFloat(), p.optDouble("dy", 0.0).toFloat(),
                    p.optDouble("s", 1.0).toFloat(), p.optBoolean("h", false),
                )
            }
        }
    }

    fun save() {
        val o = JSONObject()
        placements.forEach { (k, p) ->
            if (p != Placement()) o.put(k, JSONObject().put("dx", p.dx).put("dy", p.dy).put("s", p.scale).put("h", p.hidden))
        }
        prefs?.edit()?.putString("all", o.toString())?.apply()
    }

    fun key(id: String, landscape: Boolean) = (if (landscape) "l:" else "p:") + id

    fun get(id: String, landscape: Boolean) = placements[key(id, landscape)] ?: Placement()

    fun update(id: String, landscape: Boolean, f: (Placement) -> Placement) {
        placements[key(id, landscape)] = f(get(id, landscape))
    }

    fun resetAll(landscape: Boolean) {
        placements.keys.filter { it.startsWith(if (landscape) "l:" else "p:") }.forEach { placements.remove(it) }
        save()
    }
}

/**
 * Το στοιχείο `id` μετακινείται/μεγαλώνει/κρύβεται σύμφωνα με τη διάταξη. Στην επεξεργασία: περίγραμμα,
 * σύρσιμο με το δάχτυλο, πάτημα = επιλογή (για μέγεθος και απόκρυψη). Τα κουμπιά του δεν πατιούνται τότε.
 */
fun Modifier.movable(id: String, label: String, yRange: ClosedFloatingPointRange<Float>? = null, xRange: ClosedFloatingPointRange<Float>? = null): Modifier = composed {
    val landscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val p = LayoutPrefs.get(id, landscape)
    val editing = LayoutPrefs.editing
    val c = LocalAppColors.current
    val density = LocalDensity.current
    var m: Modifier = this
    if (p.hidden && !editing) return@composed m.requiredSize(0.dp)
    m = m
        // yRange/xRange (dp): όριο μετακίνησης, π.χ. τα zoom να μένουν μέσα στην οθόνη.
        .offset { IntOffset(((xRange?.let { p.dx.coerceIn(it) } ?: p.dx) * density.density).roundToInt(), ((yRange?.let { p.dy.coerceIn(it) } ?: p.dy) * density.density).roundToInt()) }
        .graphicsLayer {
            scaleX = p.scale
            scaleY = p.scale
            alpha = if (p.hidden) 0.35f else 1f
        }
    if (editing) {
        val sel = LayoutPrefs.selected == id
        // Κρυμμένο: αχνό, με κόκκινο Χ από πάνω, για να φαίνεται ότι είναι κρυμμένο (πάτα το → «Δείξε»).
        if (p.hidden) m = m.drawWithContent {
            drawContent()
            val red = androidx.compose.ui.graphics.Color(0xFFE53935)
            val w = 4.dp.toPx()
            drawLine(red, Offset(0f, 0f), Offset(size.width, size.height), w)
            drawLine(red, Offset(size.width, 0f), Offset(0f, size.height), w)
        }
        m = m
            .border(BorderStroke(if (sel) 3.dp else 1.5.dp, if (sel) c.accent else c.base.text.copy(alpha = 0.7f)), RoundedCornerShape(Radius.md))
            .pointerInput(id, landscape, p.scale) {
                awaitEachGesture {
                    // Πριν από τα κουμπιά του στοιχείου (PointerEventPass.Initial): στην επεξεργασία τίποτα δεν πατιέται.
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    down.consume()
                    LayoutPrefs.selected = id
                    LayoutPrefs.selectedLabel = label
                    var moved = Offset.Zero
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) { ch.consume(); break }
                        val d = ch.positionChange()
                        ch.consume()
                        if (d != Offset.Zero) {
                            moved += d
                            // Η μετακίνηση σε dp (η κλίμακα του στοιχείου επηρεάζει τις συντεταγμένες του αγγίγματος).
                            val k = p.scale / density.density
                            LayoutPrefs.update(id, landscape) {
                                val ny = it.dy + d.y * k
                                val nx = it.dx + d.x * k
                                it.copy(dx = xRange?.let { r -> nx.coerceIn(r) } ?: nx, dy = yRange?.let { r -> ny.coerceIn(r) } ?: ny)
                            }
                        }
                    }
                    if (abs(moved.x) + abs(moved.y) > 0f) LayoutPrefs.save()
                }
            }
    }
    m
}

/** Η μπάρα πάνω στην οθόνη όσο αλλάζεις διάταξη: τι διάλεξες, μέγεθος, απόκρυψη, επαναφορά, τέλος. */
@Composable
fun LayoutEditBar(modifier: Modifier = Modifier) {
    if (!LayoutPrefs.editing) return
    val c = LocalAppColors.current
    val landscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val sel = LayoutPrefs.selected
    val p = sel?.let { LayoutPrefs.get(it, landscape) }
    Surface(
        shape = RoundedCornerShape(Radius.lg),
        color = c.base.surface.copy(alpha = 0.96f),
        border = BorderStroke(2.dp, c.accent),
        modifier = modifier.widthIn(max = 560.dp).padding(Space.sm),
    ) {
        Column(Modifier.padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Text(
                if (sel == null) tr("Αλλαγή διάταξης: σύρε ό,τι θες όπου θες. Πάτα ένα στοιχείο για μέγεθος ή απόκρυψη.")
                else if (p?.hidden == true) trf("{0} · κρυμμένο", LayoutPrefs.selectedLabel)
                else LayoutPrefs.selectedLabel,
                style = MotoType.body, color = c.base.text, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
                if (sel != null && p != null) {
                    EditChip("−") { LayoutPrefs.update(sel, landscape) { it.copy(scale = (it.scale - 0.1f).coerceAtLeast(0.5f)) }; LayoutPrefs.save() }
                    Text("${(p.scale * 100).roundToInt()}%", style = MotoType.label, color = c.base.text)
                    EditChip("＋") { LayoutPrefs.update(sel, landscape) { it.copy(scale = (it.scale + 0.1f).coerceAtMost(1.8f)) }; LayoutPrefs.save() }
                    EditChip(if (p.hidden) tr("Δείξε") else tr("Κρύψε")) { LayoutPrefs.update(sel, landscape) { it.copy(hidden = !it.hidden) }; LayoutPrefs.save() }
                    EditChip(tr("Θέση αρχική")) { LayoutPrefs.update(sel, landscape) { Placement(hidden = it.hidden) }; LayoutPrefs.save() }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                EditChip(tr("Επαναφορά όλων")) { LayoutPrefs.resetAll(landscape); LayoutPrefs.selected = null }
                EditChip(tr("Τέλος"), primary = true) { LayoutPrefs.editing = false; LayoutPrefs.selected = null; LayoutPrefs.save() }
            }
        }
    }
}

@Composable
private fun EditChip(text: String, primary: Boolean = false, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Surface(
        shape = RoundedCornerShape(Radius.md),
        color = if (primary) c.accent else c.base.surface2,
        border = BorderStroke(1.dp, if (primary) c.accent else c.outline),
        onClick = onClick,
        modifier = Modifier.height(40.dp),
    ) {
        Box(Modifier.padding(horizontal = Space.md), contentAlignment = Alignment.Center) {
            Text(text, style = MotoType.label, color = if (primary) c.onAccent else c.base.text, maxLines = 1)
        }
    }
}
