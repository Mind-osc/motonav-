package app.motonav.ui

import androidx.compose.foundation.layout.safeDrawing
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.findRootCoordinates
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
data class Placement(
    val dx: Float = 0f,
    val dy: Float = 0f,
    val scale: Float = 1f,
    val hidden: Boolean = false,
    /** Για στοιχεία με «αυτόματη» θέση (π.χ. g): μετακινήθηκε με το χέρι, άρα το dy είναι σταθερό από πάνω. */
    val pinned: Boolean = false,
    /** Κλειδωμένο: δεν μετακινείται στην αλλαγή διάταξης (μόνο μέγεθος/απόκρυψη). */
    val locked: Boolean = false,
    /** Ομάδα κουμπιών: κάθετα (true) ή οριζόντια (false). null = όπως είναι από προεπιλογή. */
    val vertical: Boolean? = null,
)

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

    /** Στοιχεία που γυρίζουν κάθετα/οριζόντια: id → πώς είναι τώρα από προεπιλογή (το δίνει η οθόνη). */
    val rotatable = mutableStateMapOf<String, Boolean>()

    /** Κάθετα ή οριζόντια, για ομάδα κουμπιών με προεπιλογή [default]. */
    fun vertical(id: String, landscape: Boolean, default: Boolean): Boolean {
        if (rotatable[id] != default) rotatable[id] = default
        return get(id, landscape).vertical ?: default
    }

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
                    p.optBoolean("pin", false), p.optBoolean("lock", false),
                    if (p.has("v")) p.optBoolean("v") else null,
                )
            }
        }
    }

    fun save() {
        val o = JSONObject()
        placements.forEach { (k, p) ->
            if (p != Placement()) o.put(k, JSONObject().put("dx", p.dx).put("dy", p.dy).put("s", p.scale).put("h", p.hidden).put("pin", p.pinned).put("lock", p.locked).apply { p.vertical?.let { v -> put("v", v) } })
        }
        prefs?.edit()?.putString("all", o.toString())?.apply()
    }

    /** Πού είναι τώρα κάθε στοιχείο στην οθόνη (px, ορατά σχήματα) — για να μην πέφτει το ένα πάνω στο άλλο. */
    val shapes = HashMap<String, List<androidx.compose.ui.geometry.Rect>>()
    /** Κρυμμένα (στην αλλαγή διάταξης): έχουν σχήμα για τα όρια της οθόνης, αλλά δεν είναι εμπόδιο για τα άλλα. */
    val hiddenIds = HashSet<String>()
    var screen = androidx.compose.ui.geometry.Rect.Zero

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
fun Modifier.movable(
    id: String,
    label: String,
    yRange: ClosedFloatingPointRange<Float>? = null,
    xRange: ClosedFloatingPointRange<Float>? = null,
    /** Το ορατό σχήμα σε τοπικά px, αν δεν είναι όλο το κουτί (π.χ. g: κουτάκι + λεπτή λωρίδα). */
    parts: ((androidx.compose.ui.unit.IntSize) -> List<androidx.compose.ui.geometry.Rect>)? = null,
    /**
     * Αυτόματη κάθετη θέση (dp) όσο δεν το έχεις μετακινήσει. Μόλις το σύρεις, η θέση «κλειδώνει» (σταθερή
     * απόσταση από πάνω) και δεν αλλάζει πια με το τι άλλο έχει η οθόνη.
     */
    autoDy: Float? = null,
    /** Όπως το [autoDy], για την οριζόντια θέση (dp, αρνητικό = προς τα αριστερά). */
    autoDx: Float? = null,
): Modifier = composed {
    val landscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val p = LayoutPrefs.get(id, landscape)
    val editing = LayoutPrefs.editing
    val c = LocalAppColors.current
    val density = LocalDensity.current
    // Ασφαλής περιοχή (μπάρα ειδοποιήσεων, κάτω μπάρα, κάμερα): τα στοιχεία δεν μπαίνουν από κάτω τους.
    val safe = androidx.compose.foundation.layout.WindowInsets.safeDrawing
    val layoutDir = androidx.compose.ui.platform.LocalLayoutDirection.current
    val safeL = safe.getLeft(density, layoutDir).toFloat()
    val safeT = safe.getTop(density).toFloat()
    val safeR = safe.getRight(density, layoutDir).toFloat()
    val safeB = safe.getBottom(density).toFloat()
    val auto by androidx.compose.runtime.rememberUpdatedState(autoDy)
    fun effDy(pl: Placement) = auto?.takeIf { !pl.pinned } ?: pl.dy
    val autoX by androidx.compose.runtime.rememberUpdatedState(autoDx)
    fun effDx(pl: Placement) = autoX?.takeIf { !pl.pinned } ?: pl.dx
    var m: Modifier = this
    androidx.compose.runtime.DisposableEffect(id) { onDispose { LayoutPrefs.shapes.remove(id); LayoutPrefs.hiddenIds.remove(id) } }
    if (p.hidden && !editing) {
        LayoutPrefs.shapes.remove(id)
        // Μέγεθος 0 και καθόλου σχέδιο: κάποια στοιχεία (π.χ. g) ζωγραφίζουν με σταθερά dp, έξω από το κουτί τους.
        return@composed m.requiredSize(0.dp).drawWithContent { }
    }
    m = m
        // yRange/xRange (dp): όριο μετακίνησης, π.χ. τα zoom να μένουν μέσα στην οθόνη.
        .offset { IntOffset(((xRange?.let { effDx(p).coerceIn(it) } ?: effDx(p)) * density.density).roundToInt(), ((yRange?.let { effDy(p).coerceIn(it) } ?: effDy(p)) * density.density).roundToInt()) }
        .graphicsLayer {
            scaleX = p.scale
            scaleY = p.scale
            alpha = if (p.hidden) 0.35f else 1f
        }
        // Η θέση του στην οθόνη (μετά τη μετατόπιση και την κλίμακα). Τα κρυμμένα δεν είναι εμπόδιο.
        .onGloballyPositioned { co ->
            if (p.hidden) LayoutPrefs.hiddenIds.add(id) else LayoutPrefs.hiddenIds.remove(id)
            val root = co.findRootCoordinates()
            LayoutPrefs.screen = androidx.compose.ui.geometry.Rect(safeL, safeT, root.size.width - safeR, root.size.height - safeB)
            val local = parts?.invoke(co.size) ?: listOf(androidx.compose.ui.geometry.Rect(0f, 0f, co.size.width.toFloat(), co.size.height.toFloat()))
            LayoutPrefs.shapes[id] = local.map { r ->
                val a = co.localToRoot(r.topLeft)
                val b = co.localToRoot(r.bottomRight)
                androidx.compose.ui.geometry.Rect(minOf(a.x, b.x), minOf(a.y, b.y), maxOf(a.x, b.x), maxOf(a.y, b.y))
            }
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
                    val gap = Space.sm.toPx()
                    // Όσα ήδη ακουμπάνε στην αρχή (παλιές διατάξεις) δεν μπλοκάρουν: να μπορεί να ξεφύγει.
                    val start = LayoutPrefs.shapes[id].orEmpty()
                    val obstacles = LayoutPrefs.shapes.filterKeys { it != id && it !in LayoutPrefs.hiddenIds }.values.flatten()
                        .map { it.inflate(gap) }
                        .filter { o -> start.none { it.overlaps(o) } }
                    var shift = Offset.Zero // πόσο (px οθόνης) έχει μετακινηθεί από την αρχή του συρσίματος
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) { ch.consume(); break }
                        val d = ch.positionChange()
                        ch.consume()
                        if (d != Offset.Zero && !LayoutPrefs.get(id, landscape).locked) {
                            moved += d
                            // Σε px οθόνης (η κλίμακα του στοιχείου επηρεάζει τις συντεταγμένες του αγγίγματος).
                            val want = Offset(d.x * p.scale, d.y * p.scale)
                            // Πρώτα οριζόντια, μετά κάθετα: έτσι «γλιστράει» γύρω από τα άλλα αντί να κολλάει.
                            val sx = slide(start, shift, Offset(want.x, 0f), obstacles, LayoutPrefs.screen)
                            val sy = slide(start, shift + Offset(sx, 0f), Offset(0f, want.y), obstacles, LayoutPrefs.screen)
                            val k = 1f / density.density
                            val before = LayoutPrefs.get(id, landscape).let { it.copy(dx = effDx(it), dy = effDy(it)) }
                            LayoutPrefs.update(id, landscape) { old ->
                                // Πρώτο σύρσιμο στοιχείου με αυτόματη θέση: ξεκινάμε από εκεί που φαίνεται τώρα.
                                val it = if ((auto != null || autoX != null) && !old.pinned) old.copy(dx = autoX ?: old.dx, dy = auto ?: old.dy, pinned = true) else old
                                val ny = it.dy + sy * k
                                val nx = it.dx + sx * k
                                it.copy(dx = xRange?.let { r -> nx.coerceIn(r) } ?: nx, dy = yRange?.let { r -> ny.coerceIn(r) } ?: ny)
                            }
                            // Μόνο η μετακίνηση που έγινε πραγματικά (μετά τα όρια xRange/yRange) — αλλιώς ο λογαριασμός «ξεφεύγει».
                            val after = LayoutPrefs.get(id, landscape)
                            shift += Offset((after.dx - before.dx) * density.density, (after.dy - before.dy) * density.density)
                        }
                    }
                    if (abs(moved.x) + abs(moved.y) > 0f) LayoutPrefs.save()
                }
            }
    }
    m
}

/**
 * Πόσο μπορεί να μετακινηθεί το σχήμα (start + already) κατά `step` (μόνο σε έναν άξονα) χωρίς να μπει σε εμπόδιο
 * ή να βγει από την οθόνη. Επιστρέφει την επιτρεπτή μετακίνηση στον άξονα αυτό: σταματάει ακριβώς στην άκρη (με το κενό).
 */
internal fun slide(
    start: List<androidx.compose.ui.geometry.Rect>,
    already: Offset,
    step: Offset,
    obstacles: List<androidx.compose.ui.geometry.Rect>,
    screen: androidx.compose.ui.geometry.Rect,
): Float {
    val horizontal = step.x != 0f
    var amount = if (horizontal) step.x else step.y
    if (amount == 0f || start.isEmpty()) return amount
    val cur = start.map { it.translate(already) }
    for (r in cur) {
        // Άκρες οθόνης.
        if (screen.width > 0f) {
            amount = if (horizontal) {
                if (amount > 0) minOf(amount, maxOf(0f, screen.right - r.right)) else maxOf(amount, minOf(0f, screen.left - r.left))
            } else {
                if (amount > 0) minOf(amount, maxOf(0f, screen.bottom - r.bottom)) else maxOf(amount, minOf(0f, screen.top - r.top))
            }
        }
        for (o in obstacles) {
            if (horizontal) {
                // Μόνο ό,τι είναι στην ίδια «λωρίδα» ύψους.
                if (r.bottom <= o.top || r.top >= o.bottom) continue
                if (amount > 0 && o.left >= r.right) amount = minOf(amount, o.left - r.right)
                if (amount < 0 && o.right <= r.left) amount = maxOf(amount, o.right - r.left)
            } else {
                if (r.right <= o.left || r.left >= o.right) continue
                if (amount > 0 && o.top >= r.bottom) amount = minOf(amount, o.top - r.bottom)
                if (amount < 0 && o.bottom <= r.top) amount = maxOf(amount, o.bottom - r.top)
            }
        }
    }
    return amount
}

/** Η μπάρα πάνω στην οθόνη όσο αλλάζεις διάταξη: τι διάλεξες, μέγεθος, απόκρυψη, επαναφορά, τέλος. */
@Composable
fun LayoutEditBar(modifier: Modifier = Modifier) {
    if (!LayoutPrefs.editing) return
    val c = LocalAppColors.current
    val landscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val sel = LayoutPrefs.selected
    val p = sel?.let { LayoutPrefs.get(it, landscape) }
    var confirmReset by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(Radius.lg),
        color = c.base.surface.let { if (it.alpha < 0.99f) it else it.copy(alpha = 0.96f) },
        border = BorderStroke(2.dp, c.accent),
        modifier = modifier.widthIn(max = 640.dp).padding(Space.sm),
    ) {
        Column(Modifier.padding(horizontal = Space.md, vertical = Space.sm), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text(
                if (sel == null) tr("Αλλαγή διάταξης: σύρε ό,τι θες όπου θες. Πάτα ένα στοιχείο για μέγεθος ή απόκρυψη.")
                else if (p?.hidden == true) trf("{0} · κρυμμένο", LayoutPrefs.selectedLabel)
                else LayoutPrefs.selectedLabel,
                style = MotoType.label, color = c.base.text, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            // Μία σειρά (αν χωράει): στοιχεία του επιλεγμένου, μετά «Τέλος». Το «Επαναφορά όλων» θέλει 2ο πάτημα.
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                if (sel != null && p != null) {
                    EditChip("−") { LayoutPrefs.update(sel, landscape) { it.copy(scale = (it.scale - 0.1f).coerceAtLeast(0.5f)) }; LayoutPrefs.save() }
                    Box(Modifier.height(48.dp), contentAlignment = Alignment.Center) { Text("${(p.scale * 100).roundToInt()}%", style = MotoType.label, color = c.base.text) }
                    EditChip("＋") { LayoutPrefs.update(sel, landscape) { it.copy(scale = (it.scale + 0.1f).coerceAtMost(1.8f)) }; LayoutPrefs.save() }
                    EditChip(if (p.hidden) tr("Δείξε") else tr("Κρύψε")) { LayoutPrefs.update(sel, landscape) { it.copy(hidden = !it.hidden) }; LayoutPrefs.save() }
                    EditChip(if (p.locked) tr("Ξεκλείδωσε") else tr("Κλείδωσε")) { LayoutPrefs.update(sel, landscape) { it.copy(locked = !it.locked) }; LayoutPrefs.save() }
                    LayoutPrefs.rotatable[sel]?.let { def ->
                        EditChip("⟳ " + tr("Περιστροφή")) {
                            LayoutPrefs.update(sel, landscape) { it.copy(vertical = !(it.vertical ?: def), dx = 0f, dy = 0f) }
                            LayoutPrefs.save()
                        }
                    }
                    EditChip(tr("Αρχική θέση")) { LayoutPrefs.update(sel, landscape) { if (it.locked) it else Placement(hidden = it.hidden) }; LayoutPrefs.save() }
                } else {
                    EditChip(if (confirmReset) tr("Όλα στην αρχή; Πάτα ξανά") else tr("Επαναφορά όλων")) {
                        if (confirmReset) { LayoutPrefs.resetAll(landscape); LayoutPrefs.selected = null; confirmReset = false } else confirmReset = true
                    }
                }
                EditChip(tr("Τέλος"), primary = true) { LayoutPrefs.editing = false; LayoutPrefs.selected = null; LayoutPrefs.save() }
            }
        }
    }
}

/** Η μπάρα πάει στην αντίθετη μεριά από το επιλεγμένο στοιχείο (να μην το κρύβει): πάνω ή κάτω. */
fun layoutBarAtTop(): Boolean {
    val sel = LayoutPrefs.selected ?: return false
    val r = LayoutPrefs.shapes[sel]?.firstOrNull() ?: return false
    val scr = LayoutPrefs.screen
    return r.center.y > scr.center.y
}

@Composable
private fun EditChip(text: String, primary: Boolean = false, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Surface(
        shape = RoundedCornerShape(Radius.md),
        color = if (primary) c.accentFill else c.base.surface2,
        border = BorderStroke(1.dp, if (primary) c.accent else c.outline),
        onClick = onClick,
        modifier = Modifier.height(48.dp),
    ) {
        Box(Modifier.padding(horizontal = Space.md), contentAlignment = Alignment.Center) {
            Text(text, style = MotoType.label, color = if (primary) c.onAccent else c.base.text, maxLines = 1)
        }
    }
}
