package app.motonav.ui.theme

import android.os.Build
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.runtime.remember

/**
 * «Γυάλινο στυλ» (δοκιμαστικό), όπως το γυαλί της Apple: πίσω από κάθε πάνελ ο χάρτης θολώνει ΚΑΙ ο κορεσμός
 * ανεβαίνει στο 180% (αλλιώς το θόλωμα ξεπλένει τα χρώματα σε γκρι), και στην άκρη μια λεπτή φωτεινή γραμμή 1 px.
 *
 * Πώς: ο χάρτης (TextureView, για να «φωτογραφίζεται») γράφεται σε ένα GraphicsLayer και ζωγραφίζεται από τον
 * glassHost. Ο glassHost ζωγραφίζει: καθαρό χάρτη → θολό+κορεσμένο χάρτη ΜΟΝΟ όπου υπάρχει UI (μάσκα από το ίδιο
 * το UI) → το UI από πάνω, με ημιδιάφανα χρώματα. Έτσι δεν αλλάζει κανένα κουμπί/πάνελ ένα-ένα.
 * Android 12+ (RenderEffect). Σε παλιότερα: μόνο ημιδιάφανο, χωρίς θόλωμα.
 */
object Glass {
    /** Ο χάρτης, όπως τον γράφει ο glassSource. */
    var mapLayer by mutableStateOf<GraphicsLayer?>(null)
    /** Ανοιχτό το γυάλινο στυλ ΚΑΙ ο χάρτης φτιάχτηκε σε TextureView (αλλάζει μετά από επανεκκίνηση). */
    var active by mutableStateOf(false)
    /** Θόλωμα σε px. */
    var blurPx by mutableFloatStateOf(40f)
    /** Διάγνωση: θόλωμα πίσω από τα πάνελ (κλειστό = μόνο ημιδιάφανα, για να μετρήσουμε τι κοστίζει). */
    var blurOn by mutableStateOf(true)

    // ---------- Μετρητής καρέ (διάγνωση): από το ίδιο το Android (FrameMetrics), μαζί με τον χρόνο της κάρτας γραφικών ----------
    var meter by mutableStateOf(false)
    var meterText by mutableStateOf("")
    private val frameTimes = ArrayDeque<Long>()
    private var worstMs = 0f; private var gpuSum = 0f; private var totSum = 0f; private var count = 0; private var jank = 0; private var lastShow = 0L
    fun onFrame(totalNs: Long, gpuNs: Long) {
        val now = System.nanoTime()
        frameTimes.addLast(now)
        while (frameTimes.isNotEmpty() && now - frameTimes.first() > 1_000_000_000L) frameTimes.removeFirst()
        val tot = totalNs / 1e6f
        worstMs = maxOf(worstMs, tot); totSum += tot; gpuSum += gpuNs / 1e6f; count++
        if (tot > 50f) jank++
        if (now - lastShow > 1_000_000_000L && count > 0) {
            meterText = "${frameTimes.size} fps · μέσο ${"%.0f".format(totSum / count)} ms · χειρότερο ${"%.0f".format(worstMs)} ms · GPU ${"%.0f".format(gpuSum / count)} ms · κολλήματα ${jank}"
            lastShow = now; worstMs = 0f; gpuSum = 0f; totSum = 0f; count = 0; jank = 0
        }
    }

    /** Π.χ. όσο είναι ανοιχτή η σχεδίαση διαδρομής (δικός της χάρτης): χωρίς θόλωμα από τον κύριο χάρτη. */
    var suspended by mutableStateOf(false)

    /** Προσωρινά χωρίς θόλωμα (π.χ. 3D ανάγλυφο ή όσο σέρνεις τον χάρτη): τα πάνελ μένουν ημιδιάφανα. */
    var paused by mutableStateOf(false)

    val supported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    // ---------- Liquid glass: διάθλαση στις άκρες (AGSL, Android 13+) ----------
    /** Διακόπτης «Liquid glass» (πάνω στο γυάλινο στυλ). */
    var liquid by mutableStateOf(false)
    val liquidSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    /** Τα στοιχεία που λυγίζουν τον χάρτη στις άκρες τους: θέση στην οθόνη (px) και γωνία (px). */
    private val rects = mutableStateMapOf<Any, Triple<Rect, Float, Int>>()

    /**
     * Σε ποιο «επίπεδο» είναι ένα στοιχείο: 0 = πάνω στον χάρτη, 1 = σε οθόνη/φύλλο από πάνω (αναζήτηση, ρυθμίσεις).
     * Κάθε θόλωμα λυγίζει μόνο τα δικά του στοιχεία: αλλιώς τα κρυμμένα κουμπιά του χάρτη άφηναν «σκιές» στην αναζήτηση.
     */
    val LocalLevel = androidx.compose.runtime.staticCompositionLocalOf { 0 }
    const val MAX_RECTS = 24
    /** Οθόνη κρυμμένη κάτω από άλλη (βλ. Covered): τα γυαλιά της δεν λυγίζουν τον χάρτη, αλλιώς αφήνουν «σκιές». */
    val LocalHidden = androidx.compose.runtime.compositionLocalOf { false }

    /** Σε κουμπιά/πάνελ: «εδώ είναι γυαλί με αυτή τη γωνία». */
    fun Modifier.liquid(corner: Dp): Modifier = composed {
        if (!active || !liquid || !liquidSupported) return@composed this
        val key = remember { Any() }
        val r = with(LocalDensity.current) { corner.toPx() }
        val level = LocalLevel.current
        DisposableEffect(key) { onDispose { rects.remove(key) } }
        if (LocalHidden.current) {
            androidx.compose.runtime.SideEffect { rects.remove(key) }
            return@composed this
        }
        onGloballyPositioned { lc -> rects[key] = Triple(lc.boundsInRoot(), r, level) }
    }

    private const val AGSL = """
        uniform shader content;
        uniform float4 rects[24];
        uniform float radii[24];
        uniform float count;
        uniform float bezel;
        uniform float strength;
        float sdRR(float2 p, float2 b, float r) { float2 q = abs(p) - b + r; return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r; }
        half4 main(float2 xy) {
            for (int i = 0; i < 24; i++) {
                if (float(i) >= count) break;
                float4 R = rects[i];
                float2 c = (R.xy + R.zw) * 0.5;
                float2 hb = (R.zw - R.xy) * 0.5;
                float rr = min(radii[i], min(hb.x, hb.y));
                float2 p = xy - c;
                float d = -sdRR(p, hb, rr);
                if (d < 0.0) continue;
                float b = min(bezel, 0.3 * min(hb.x, hb.y));
                float t = clamp(d / b, 0.0, 1.0);
                if (t >= 1.0) return content.eval(xy);
                float e = 0.5;
                float2 g = float2(sdRR(p + float2(e, 0.0), hb, rr) - sdRR(p - float2(e, 0.0), hb, rr),
                                  sdRR(p + float2(0.0, e), hb, rr) - sdRR(p - float2(0.0, e), hb, rr));
                float slope = min(1.6, pow(1.0 - t, 3.0) * pow(max(1e-4, 1.0 - pow(1.0 - t, 4.0)), -0.75));
                float2 n = normalize(g + 1e-5);
                half4 col = content.eval(xy + n * slope * strength * b);
                // Η γυάλινη ακμή: φως από πάνω-αριστερά, μόνο στο χείλος.
                float spec = max(0.0, dot(-n, normalize(float2(-0.6, -0.8)))) * (1.0 - t) * 0.35;
                return half4(min(col.rgb + half3(spec), half3(1.0)), col.a);
            }
            return content.eval(xy);
        }
    """

    private fun liquidEffect(inner: android.graphics.RenderEffect, density: Float, level: Int): android.graphics.RenderEffect? {
        if (!liquidSupported || rects.isEmpty()) return null
        // Αν ο shader δεν φορτώσει σε κάποιο κινητό: απλό γυαλί, όχι κόλλημα.
        return runCatching { liquidChain(inner, density, level) }.getOrNull()
    }

    private fun liquidChain(inner: android.graphics.RenderEffect, density: Float, level: Int): android.graphics.RenderEffect {
        val sh = android.graphics.RuntimeShader(AGSL)
        val list = rects.values.filter { it.third == level }.take(MAX_RECTS)
        val rr = FloatArray(MAX_RECTS * 4)
        val rad = FloatArray(MAX_RECTS)
        list.forEachIndexed { i, (r, c, _) -> rr[i * 4] = r.left / DOWN; rr[i * 4 + 1] = r.top / DOWN; rr[i * 4 + 2] = r.right / DOWN; rr[i * 4 + 3] = r.bottom / DOWN; rad[i] = c / DOWN }
        sh.setFloatUniform("rects", rr)
        sh.setFloatUniform("radii", rad)
        sh.setFloatUniform("count", list.size.toFloat())
        sh.setFloatUniform("bezel", 7f * density)
        sh.setFloatUniform("strength", 0.55f)
        return android.graphics.RenderEffect.createChainEffect(android.graphics.RenderEffect.createRuntimeShaderEffect(sh, "content"), inner)
    }

    /** Κορεσμός όπως στην Apple. */
    const val SATURATION = 1.8f

    /** Η μάσκα: κάθε pixel του UI που δεν είναι εντελώς διάφανο → θολός χάρτης από κάτω. */
    private val alphaBoost = ColorMatrix(
        floatArrayOf(
            0f, 0f, 0f, 0f, 0f,
            0f, 0f, 0f, 0f, 0f,
            0f, 0f, 0f, 0f, 0f,
            0f, 0f, 0f, 4f, 0f,
        ),
    )

    private fun effect(r: Float, density: Float, level: Int) = run {
        val cm = android.graphics.ColorMatrix().apply { setSaturation(SATURATION) }
        val base = android.graphics.RenderEffect.createColorFilterEffect(
            android.graphics.ColorMatrixColorFilter(cm),
            android.graphics.RenderEffect.createBlurEffect(r.coerceAtLeast(1f), r.coerceAtLeast(1f), android.graphics.Shader.TileMode.CLAMP),
        )
        (if (liquid) liquidEffect(base, density, level) ?: base else base).asComposeRenderEffect()
    }

    /** Στον χάρτη: τον γράφει στο mapLayer και ΔΕΝ τον ζωγραφίζει (τον ζωγραφίζει ο glassHost από κάτω). */
    fun Modifier.glassSource(): Modifier = composed {
        if (!active || !supported) return@composed this
        val layer = rememberGraphicsLayer()
        DisposableEffect(layer) {
            mapLayer = layer
            onDispose { if (mapLayer === layer) mapLayer = null }
        }
        drawWithContent { layer.record { this@drawWithContent.drawContent() } }
    }

    /**
     * Στο κοντέινερ του UI. drawMap = true μόνο στο κάτω-κάτω (MapScreen): ζωγραφίζει και τον καθαρό χάρτη.
     */
    /** Το θόλωμα γίνεται σε 1/4 της ανάλυσης (16× λιγότερα pixels) και μεγαλώνει πάλι: ίδια όψη, πολύ πιο γρήγορο. */
    private const val DOWN = 4f
    private val PAUSED_BG = Color(0xF0181A20)

    fun Modifier.glassHost(drawMap: Boolean, hasContent: Boolean = true, level: Int = 0): Modifier = composed {
        val src = mapLayer
        if (!active || !supported || src == null) return@composed this
        // Χωρίς τίποτα από πάνω (π.χ. καμία οθόνη ανοιχτή) ή με το θόλωμα κλειστό: καμία δουλειά για την κάρτα γραφικών.
        if (!blurOn || !hasContent) return@composed if (drawMap) this.drawWithContent { drawLayer(src); drawContent() } else this
        val ui = rememberGraphicsLayer()
        val small = rememberGraphicsLayer()
        val blur = rememberGraphicsLayer()
        val mask = rememberGraphicsLayer()
        val out = rememberGraphicsLayer()
        drawWithContent {
            if (drawMap) drawLayer(src)
            if (suspended) { drawContent(); return@drawWithContent }
            ui.record { this@drawWithContent.drawContent() }
            // Χωρίς θόλωμα (3D έδαφος, βαρύ για την κάρτα γραφικών): κάτω από τα πάνελ σκούρο συμπαγές χρώμα
            // αντί για θολό χάρτη, ώστε να μη γίνονται διάφανα.
            if (paused) {
                mask.colorFilter = ColorFilter.colorMatrix(alphaBoost)
                mask.blendMode = BlendMode.DstIn
                mask.record { drawLayer(ui) }
                out.compositingStrategy = CompositingStrategy.Offscreen
                out.record { drawRect(PAUSED_BG); drawLayer(mask) }
                drawLayer(out)
                drawLayer(ui)
                return@drawWithContent
            }
            val sw = (size.width / DOWN).toInt().coerceAtLeast(1)
            val shh = (size.height / DOWN).toInt().coerceAtLeast(1)
            // Ο χάρτης μικρός, θολός και κορεσμένος (+ διάθλαση στις άκρες).
            small.renderEffect = effectCached(blurPx / DOWN, density / DOWN, level)
            small.record(androidx.compose.ui.unit.IntSize(sw, shh)) {
                scale(1f / DOWN, 1f / DOWN, pivot = androidx.compose.ui.geometry.Offset.Zero) { drawLayer(src) }
            }
            blur.record { scale(DOWN, DOWN, pivot = androidx.compose.ui.geometry.Offset.Zero) { drawLayer(small) } }
            mask.colorFilter = ColorFilter.colorMatrix(alphaBoost)
            mask.blendMode = BlendMode.DstIn
            mask.record { drawLayer(ui) }
            out.compositingStrategy = CompositingStrategy.Offscreen
            out.record { drawLayer(blur); drawLayer(mask) }
            drawLayer(out)
            drawLayer(ui)
        }
    }

    // Το εφέ φτιάχνεται ξανά μόνο όταν αλλάξει κάτι (θόλωμα, liquid, θέσεις κουμπιών), όχι σε κάθε καρέ.
    private val cacheKey = HashMap<Int, Any?>()
    private val cached = HashMap<Int, androidx.compose.ui.graphics.RenderEffect>()
    private fun effectCached(r: Float, density: Float, level: Int): androidx.compose.ui.graphics.RenderEffect {
        val key = listOf(r, density, liquid, if (liquid) rects.values.filter { it.third == level }.toList() else null)
        val c = cached[level]
        if (c != null && key == cacheKey[level]) return c
        return effect(r, density, level).also { cached[level] = it; cacheKey[level] = key }
    }

    /** Ημιδιάφανη παλέτα: σκούρο γυαλί ή frosted (θαμπό, πιο φωτεινό). frost 0..1. */
    fun palette(b: BasePalette, frosted: Boolean, frost: Float): BasePalette {
        val f = frost.coerceIn(0f, 1f)
        val tint = if (frosted) Color(0xFF9AA0AE).copy(alpha = 0.22f + 0.28f * f) else Color(0xFF07080B).copy(alpha = 0.30f + 0.40f * f)
        val lift = Color.White
        return b.copy(
            bg = tint.copy(alpha = (tint.alpha + 0.12f).coerceAtMost(0.92f)),
            surface = tint,
            surface2 = lift.copy(alpha = 0.08f).compositeOver(tint).copy(alpha = (tint.alpha + 0.06f).coerceAtMost(0.95f)),
            surface3 = lift.copy(alpha = 0.14f).compositeOver(tint).copy(alpha = (tint.alpha + 0.10f).coerceAtMost(0.97f)),
            // Η «γυάλινη ακμή»: λεπτή φωτεινή γραμμή.
            border = Color.White.copy(alpha = 0.18f),
            borderInput = Color.White.copy(alpha = 0.28f),
            text = if (b.isDark) b.text else Color(0xFFF5F6F8),
            textMuted = if (b.isDark) b.textMuted else Color(0xFFC9CDD6),
            isDark = true,
        )
    }

    /** Θόλωμα σε px από το «frosted» (0..1): 12–60 px. */
    fun blurFor(frost: Float, density: Float) = (6f + 24f * frost.coerceIn(0f, 1f)) * density
}
