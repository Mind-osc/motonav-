package app.motonav.ui

import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.motonav.i18n.tr
import app.motonav.i18n.trf
import app.motonav.safety.FallDetector
import app.motonav.safety.FallPrefs
import app.motonav.safety.FallSms
import app.motonav.ui.theme.LocalAppColors
import app.motonav.ui.theme.MotoType
import app.motonav.ui.theme.Space
import kotlinx.coroutines.delay

private const val COUNTDOWN_S = 30

/** Πάνω από όλα: «Έπεσες;» με αντίστροφη μέτρηση, ήχο και δόνηση. Χωρίς απάντηση → SMS με τη θέση. */
@Composable
fun FallAlertOverlay() {
    if (!FallDetector.alarm) return
    val context = LocalContext.current
    var left by remember { mutableIntStateOf(COUNTDOWN_S) }
    var result by remember { mutableStateOf<String?>(null) }
    val test = FallDetector.testMode
    fun close() { FallDetector.alarm = false; FallDetector.testMode = false }
    fun sendNow() {
        if (test) { result = tr("Δοκιμή: δεν στάλθηκε τίποτα. Κανονικά θα έφευγε SMS με τη θέση σου."); return }
        val n = runCatching { FallSms.send(context) }.getOrDefault(0)
        result = if (n > 0) trf("Στάλθηκε SMS με τη θέση σου σε {0} επαφή(ές).", n) else tr("Δεν στάλθηκε SMS (άδεια ή τηλέφωνα;).")
    }
    LaunchedEffect(Unit) {
        val tone = runCatching { ToneGenerator(AudioManager.STREAM_ALARM, 100) }.getOrNull()
        val vib = runCatching { context.getSystemService(android.os.Vibrator::class.java) }.getOrNull()
        while (left > 0 && result == null && FallDetector.alarm) {
            runCatching { tone?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 400) }
            runCatching { vib?.vibrate(android.os.VibrationEffect.createOneShot(400, 255)) }
            delay(1000)
            left--
        }
        tone?.release()
        if (left == 0 && result == null && FallDetector.alarm) sendNow()
    }
    Surface(color = Color(0xFFB71C1C), modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.lg, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(if (test) tr("Δοκιμή: Έπεσες;") else tr("Έπεσες;"), style = MotoType.street.copy(fontSize = 40.sp), color = Color.White)
            if (result == null) {
                Text("$left", style = MotoType.speed.copy(fontSize = 96.sp, lineHeight = 96.sp), color = Color.White)
                Text(tr("Αν δεν πατήσεις τίποτα, στέλνω SMS με τη θέση σου στις επαφές ασφαλείας."), style = MotoType.body, color = Color.White)
                TextChoice(tr("Είμαι καλά"), selected = true, onClick = { close() }, modifier = Modifier.fillMaxWidth().height(96.dp))
                TextChoice(tr("Στείλε τώρα"), selected = false, onClick = { sendNow() }, modifier = Modifier.fillMaxWidth())
            } else {
                Text(result!!, style = MotoType.title, color = Color.White)
                TextChoice(tr("Κλείσιμο"), selected = true, onClick = { close() }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/** Ρυθμίσεις → Ειδοποίηση πτώσης. */
@Composable
fun FallSettingsPage() {
    val c = LocalAppColors.current
    val context = LocalContext.current
    var on by remember { mutableStateOf(FallPrefs.enabled(context)) }
    val saved = remember { FallPrefs.phones(context) }
    var p1 by remember { mutableStateOf(saved.getOrElse(0) { "" }) }
    var p2 by remember { mutableStateOf(saved.getOrElse(1) { "" }) }
    fun save(enable: Boolean = on) = FallPrefs.set(context, enable, listOf(p1, p2))
    val askSms = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        on = granted; save(granted)
    }
    Group {
        SwitchRow(
            tr("Ειδοποίηση πτώσης"),
            tr("Απότομο χτύπημα και μετά ακινησία: 30″ αντίστροφη μέτρηση με ήχο, και αν δεν απαντήσεις, SMS με τη θέση σου"),
            on,
        ) { want ->
            if (want && ContextCompat.checkSelfPermission(context, android.Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
                askSms.launch(android.Manifest.permission.SEND_SMS)
            } else { on = want; save(want) }
        }
    }
    Group {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Text(tr("Επαφές ασφαλείας (τηλέφωνο)"), style = MotoType.body, color = c.base.text)
            OutlinedTextField(p1, { p1 = it; save() }, label = { Text(tr("Τηλέφωνο 1")) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(p2, { p2 = it; save() }, label = { Text(tr("Τηλέφωνο 2 (προαιρετικό)")) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
            Text(
                tr("Δουλεύει όσο είναι ανοιχτή η εφαρμογή ή πλοηγείσαι. Τα τηλέφωνα μένουν μόνο στο κινητό σου. Δεν αντικαθιστά το 112."),
                style = MotoType.label, color = c.base.textMuted,
            )
            TextChoice(tr("Δοκιμή (χωρίς SMS)"), selected = false, onClick = { FallDetector.test() }, modifier = Modifier.fillMaxWidth())
        }
    }
}
