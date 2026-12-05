package app.motonav.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.motonav.data.DisplayPrefs
import app.motonav.i18n.tr
import app.motonav.i18n.trf
import app.motonav.nav.VoiceGuide
import app.motonav.ui.theme.LocalAppColors
import app.motonav.ui.theme.MotoType
import app.motonav.ui.theme.Radius
import app.motonav.ui.theme.Space
import app.motonav.ui.theme.ThemeMode
import app.motonav.ui.theme.ThemeSettings
import app.motonav.ui.theme.Tokens

/**
 * Οδηγός πρώτης χρήσης: λίγα βήματα ώστε η εφαρμογή να είναι στημένη σωστά από την αρχή
 * (λιγότερα «δεν βρίσκει χωρίς internet», «συλλαβίζει η φωνή», «πού αλλάζω το σπίτι»).
 * Φαίνεται μόνο σε νέα εγκατάσταση· ξανά από Ρυθμίσεις → «Οδηγός ρύθμισης».
 */
object Onboarding {
    private const val PREFS = "onboarding"

    /** true = να δείξουμε τον οδηγό. Όσοι είχαν ήδη την εφαρμογή (αναβάθμιση) δεν τον βλέπουν αυτόματα. */
    fun shouldShow(c: Context): Boolean {
        val p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (p.contains("done")) return !p.getBoolean("done", true)
        val info = runCatching { c.packageManager.getPackageInfo(c.packageName, 0) }.getOrNull()
        val fresh = info != null && info.firstInstallTime == info.lastUpdateTime
        p.edit().putBoolean("done", !fresh).apply()
        return fresh
    }

    fun markDone(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("done", true).apply()
}

/** Έτοιμες διατάξεις: τι φαίνεται στην οθόνη πλοήγησης. Μετά αλλάζουν όλα από «Αλλαγή διάταξης». */
enum class LayoutPreset(val title: String, val desc: String) {
    MINIMAL(tr("Μίνιμαλ"), tr("Μόνο τα απαραίτητα: οδηγία, ταχύτητα, άφιξη. Καθαρός χάρτης.")),
    CLASSIC(tr("Κλασική"), tr("Οδηγία, ταχύτητα με πυξίδα, υψόμετρο, κάμερες, βενζίνη.")),
    PRO(tr("Pro"), tr("Όλα: κλίση, επιτάχυνση g, 0–100, κουμπιά zoom."));

    fun apply(d: DisplayPrefs): DisplayPrefs = when (this) {
        MINIMAL -> d.copy(showLean = false, showCompass = true, showAltitude = false, showGMeter = false, showSpots = false, zoomButtons = false)
        CLASSIC -> d.copy(showLean = false, showCompass = true, showAltitude = true, showGMeter = false, showSpots = false, zoomButtons = false)
        // Τα «μέρη για μηχανόβιους» (εικονίδια στον χάρτη) τα ανοίγεις μόνος σου: καθαρός χάρτης στην πρώτη εγκατάσταση.
        PRO -> d.copy(showLean = true, showCompass = true, showAltitude = true, showGMeter = true, showSpots = false, zoomButtons = true)
    }
}

@Composable
fun OnboardingScreen(
    display: DisplayPrefs,
    theme: ThemeSettings,
    onDisplay: (DisplayPrefs) -> Unit,
    onTheme: (ThemeSettings) -> Unit,
    /** Ανοίγει τους χάρτες πάνω από τον οδηγό· το όρισμα πάει στο επόμενο βήμα («Επόμενο» στους χάρτες). */
    onOpenOffline: (next: () -> Unit) -> Unit,
    onDone: () -> Unit,
) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    val steps = 5
    val voice = remember { VoiceGuide(context) }
    DisposableEffect(Unit) { onDispose { voice.shutdown() } }

    Surface(color = c.base.bg, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            // Πρόοδος: κουκκίδες.
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(steps) { i ->
                    Box(Modifier.size(if (i == step) 12.dp else 8.dp).clip(CircleShape).background(if (i <= step) c.accent else c.outline))
                }
                Spacer(Modifier.weight(1f))
                Text(tr("Παράλειψη"), style = MotoType.label, color = c.base.textMuted, modifier = Modifier.clip(RoundedCornerShape(Radius.sm)).clickable { onDone() }.padding(Space.sm))
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                when (step) {
                    0 -> {
                        Text(tr("Καλώς ήρθες στο Streetwolf"), style = MotoType.street, color = c.base.text)
                        Text(tr("Πλοήγηση για μηχανή, δωρεάν. Σε 1 λεπτό τη στήνουμε όπως σου ταιριάζει."), style = MotoType.body, color = c.base.textMuted)
                        LanguagePicker()
                    }
                    1 -> {
                        Text(tr("Πώς θέλεις την οθόνη;"), style = MotoType.title, color = c.base.text)
                        Text(tr("Διάλεξε μια αρχή. Μετά σέρνεις, μικραίνεις ή κρύβεις ό,τι θες από Γρήγορες ενέργειες → «Αλλαγή διάταξης»."), style = MotoType.label, color = c.base.textMuted)
                        LayoutPreset.entries.forEach { p ->
                            val sel = p.apply(display) == display
                            Surface(
                                shape = RoundedCornerShape(Radius.lg),
                                color = c.base.surface,
                                border = BorderStroke(if (sel) 3.dp else 1.dp, if (sel) c.accent else c.outline),
                                onClick = { onDisplay(p.apply(display)) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(Modifier.padding(Space.md), horizontalArrangement = Arrangement.spacedBy(Space.md), verticalAlignment = Alignment.CenterVertically) {
                                    LayoutSketch(p, Modifier.widthIn(max = 120.dp).fillMaxWidth().aspectRatio(0.56f))
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                                        Text(p.title, style = MotoType.title, color = c.base.text)
                                        Text(p.desc, style = MotoType.label, color = c.base.textMuted)
                                    }
                                }
                            }
                        }
                        SwitchRow(tr("Ξεκούραστη ματιά"), tr("Μεγαλύτερα γράμματα σε πυξίδα, g, υψόμετρο και όριο κάμερας"), display.readableGauges) {
                            onDisplay(display.copy(readableGauges = it))
                        }
                    }
                    2 -> {
                        Text(tr("Χρώματα"), style = MotoType.title, color = c.base.text)
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                            listOf(ThemeMode.DARK to tr("Σκούρο"), ThemeMode.LIGHT to tr("Φωτεινό"), ThemeMode.AUTO to tr("Αυτόματο")).forEach { (m, label) ->
                                TextChoice(label, theme.mode == m, { onTheme(theme.copy(mode = m)) }, Modifier.weight(1f))
                            }
                        }
                        Text(tr("Χρώμα έμφασης (κουμπιά, διαδρομή, βέλος)"), style = MotoType.label, color = c.base.textMuted)
                        Tokens.accents.chunked(5).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                                row.forEachIndexed { _, a ->
                                    val idx = Tokens.accents.indexOf(a)
                                    val col = if (c.base.isDark) a.dark else a.light
                                    val sel = theme.accentPreset == idx
                                    Box(
                                        Modifier.size(48.dp).clip(CircleShape).background(col)
                                            .clickable { onTheme(theme.copy(accentPreset = idx)) },
                                        contentAlignment = Alignment.Center,
                                    ) { if (sel) Box(Modifier.size(16.dp).clip(CircleShape).background(c.base.bg)) }
                                }
                            }
                        }
                        Text(tr("Δικό σου χρώμα, χρώμα βέλους και γραμμής: Ρυθμίσεις → Εμφάνιση."), style = MotoType.label, color = c.base.textMuted)
                    }
                    3 -> {
                        Text(tr("Χωρίς internet"), style = MotoType.title, color = c.base.text)
                        Text(
                            tr("Κατέβασε τη χώρα σου με Wi‑Fi: χάρτης, διαδρομές και αναζήτηση δουλεύουν και χωρίς σήμα. Χωρίς internet βρίσκει δρόμους, πόλεις και ΤΚ· οι αριθμοί σπιτιών θέλουν internet."),
                            style = MotoType.body, color = c.base.textMuted,
                        )
                        TextChoice(tr("Κατέβασε χώρα"), selected = true, onClick = { onOpenOffline { step++ } }, modifier = Modifier.fillMaxWidth())
                        Text(tr("Ή αργότερα: Ρυθμίσεις → Χάρτης → Χάρτες χωρίς internet."), style = MotoType.label, color = c.base.textMuted)
                    }
                    else -> {
                        Text(tr("Φωνή"), style = MotoType.title, color = c.base.text)
                        Text(tr("Πάτα «Άκουσέ τη». Αν ακούγεται καθαρά, είσαι έτοιμος. Αν συλλαβίζει ή δεν ακούγεται, λείπει η ελληνική φωνή από το κινητό."), style = MotoType.body, color = c.base.textMuted)
                        TextChoice(tr("Άκουσέ τη"), selected = false, onClick = { voice.say(tr("Σε 300 μέτρα, στρίψε δεξιά στη Λεωφόρο Συγγρού.")) }, modifier = Modifier.fillMaxWidth())
                        TextChoice(tr("Συλλαβίζει: άνοιξε τη ρύθμιση φωνής του κινητού"), selected = false, onClick = {
                            runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }, modifier = Modifier.fillMaxWidth())
                        Text(tr("Εκεί: Μηχανή → Google → ⚙ → Εγκατάσταση δεδομένων φωνής → Ελληνικά."), style = MotoType.label, color = c.base.textMuted)
                        Spacer(Modifier.height(Space.sm))
                        Text(tr("Σπίτι και Δουλειά"), style = MotoType.title, color = c.base.text)
                        Text(tr("Ψάξε τη διεύθυνση, πάτα το αποτέλεσμα και μετά «Σπίτι». Για αλλαγή: κράτα πατημένο το «Σπίτι» στην αναζήτηση."), style = MotoType.label, color = c.base.textMuted)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                if (step > 0) TextChoice(tr("Πίσω"), selected = false, onClick = { step-- }, modifier = Modifier.weight(1f))
                TextChoice(
                    if (step < steps - 1) tr("Επόμενο") else tr("Έτοιμο"),
                    selected = true,
                    onClick = { if (step < steps - 1) step++ else onDone() },
                    modifier = Modifier.weight(1f),
                )
            }
            Text(trf("{0} από {1}", step + 1, steps), style = MotoType.label, color = c.base.textMuted, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

/** Σκίτσο της οθόνης πλοήγησης για κάθε διάταξη (όχι στιγμιότυπο: ζωγραφίζεται, ίδιο σε κάθε θέμα). */
@Composable
private fun LayoutSketch(p: LayoutPreset, modifier: Modifier) {
    val c = LocalAppColors.current
    val map = if (c.base.isDark) Color(0xFF1C1F26) else Color(0xFFE6E8EC)
    val box = c.base.surface3
    val acc = c.accent
    Canvas(modifier.clip(RoundedCornerShape(Radius.md))) {
        val w = size.width
        val h = size.height
        drawRect(map)
        // δρόμοι
        drawLine(c.outline, Offset(w * 0.1f, h), Offset(w * 0.55f, h * 0.35f), strokeWidth = w * 0.03f)
        drawLine(acc, Offset(w * 0.5f, h * 0.78f), Offset(w * 0.55f, h * 0.35f), strokeWidth = w * 0.05f)
        // βέλος
        drawCircle(acc, w * 0.05f, Offset(w * 0.5f, h * 0.8f))
        val r = CornerRadius(w * 0.04f)
        // κάρτα οδηγίας
        drawRoundRect(box, Offset(w * 0.05f, h * 0.04f), Size(w * 0.62f, h * 0.15f), r)
        // κάρτα άφιξης
        drawRoundRect(box, Offset(w * 0.05f, h * 0.88f), Size(w * 0.62f, h * 0.08f), r)
        // ταχύτητα/πυξίδα
        drawRoundRect(box, Offset(w * 0.72f, h * 0.84f), Size(w * 0.23f, h * 0.12f), r)
        if (p != LayoutPreset.MINIMAL) {
            drawRoundRect(box, Offset(w * 0.72f, h * 0.04f), Size(w * 0.23f, h * 0.06f), r) // κουμπιά
            drawRoundRect(box, Offset(w * 0.05f, h * 0.21f), Size(w * 0.4f, h * 0.05f), r) // βενζίνη
        }
        if (p == LayoutPreset.PRO) {
            drawRoundRect(box, Offset(w * 0.78f, h * 0.2f), Size(w * 0.17f, h * 0.1f), r) // g
            drawRect(acc.copy(alpha = 0.7f), Offset(w * 0.92f, h * 0.3f), Size(w * 0.03f, h * 0.45f)) // λωρίδα g
            drawRoundRect(box, Offset(w * 0.72f, h * 0.5f), Size(w * 0.16f, h * 0.18f), r) // zoom
            drawRoundRect(box, Offset(w * 0.05f, h * 0.72f), Size(w * 0.2f, h * 0.12f), r) // κλίση
        }
    }
}
