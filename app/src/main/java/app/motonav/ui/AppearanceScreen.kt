package app.motonav.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import app.motonav.ui.theme.Contrast
import app.motonav.ui.theme.LocalAppColors
import app.motonav.ui.theme.MotoType
import app.motonav.ui.theme.Radius
import app.motonav.ui.theme.Space
import app.motonav.ui.theme.ThemeMode
import app.motonav.ui.theme.ThemeSettings
import app.motonav.ui.theme.Tokens
import app.motonav.ui.theme.Touch
import app.motonav.i18n.tr

/** Θέμα: σκούρο / μαύρο / ανοιχτό / αυτόματο, ως ένα ενιαίο κουμπί τεσσάρων θέσεων. */
@Composable
internal fun ThemeModeControls(settings: ThemeSettings, onChange: (ThemeSettings) -> Unit) {
    val c = LocalAppColors.current
    val modes = listOf(ThemeMode.DARK to tr("Σκούρο"), ThemeMode.AMOLED to tr("Μαύρο"), ThemeMode.LIGHT to tr("Ανοιχτό"), ThemeMode.AUTO to tr("Αυτόματο"))
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Segmented(modes.map { it.second }, modes.indexOfFirst { it.first == settings.mode }) { onChange(settings.copy(mode = modes[it].first)) }
        Text(
            when (settings.mode) {
                ThemeMode.AMOLED -> tr("Καθαρό μαύρο: σε οθόνες OLED τρώει λιγότερη μπαταρία.")
                ThemeMode.AUTO -> tr("Μέρα ανοιχτό, νύχτα και τούνελ σκούρο.")
                ThemeMode.LIGHT -> tr("Για πολύ ήλιο.")
                else -> tr("Για κάθε ώρα· ξεκούραστο τη νύχτα.")
            },
            style = MotoType.label,
            color = c.base.textMuted,
        )
    }
}

/**
 * Γυάλινο στυλ (δοκιμαστικό): όλο το περιβάλλον ημιδιάφανο, με θολό χάρτη από πίσω και κορεσμό 180% (όπως στην Apple)
 * και λεπτή φωτεινή ακμή. Σκούρο γυαλί ή frosted, και πόσο θαμπό με slider.
 */
@Composable
internal fun GlassControls(settings: ThemeSettings, onChange: (ThemeSettings) -> Unit) {
    val c = LocalAppColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    // Ο χάρτης γίνεται TextureView μόνο όταν ξεκινάει η εφαρμογή: μετά την αλλαγή του διακόπτη θέλει επανεκκίνηση.
    val needsRestart = app.motonav.ui.theme.Glass.supported && settings.glass != app.motonav.ui.theme.Glass.active
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        SwitchRow(tr("Γυάλινο στυλ"), tr("Ημιδιάφανα πάνελ, με θολό και ζωντανό χάρτη από πίσω"), settings.glass) { onChange(settings.copy(glass = it)) }
        if (settings.glass) {
            Segmented(listOf(tr("Σκούρο γυαλί"), tr("Frosted")), if (settings.glassFrosted) 1 else 0) { onChange(settings.copy(glassFrosted = it == 1)) }
            Text(tr("Πόσο θαμπό") + " · ${(settings.glassFrost * 100).toInt()}%", style = MotoType.label, color = c.base.text)
            var v by remember(settings.glassFrost) { mutableStateOf(settings.glassFrost) }
            Slider(
                value = v,
                onValueChange = { v = it },
                onValueChangeFinished = { onChange(settings.copy(glassFrost = v)) },
                valueRange = 0f..1f,
                modifier = Modifier.height(Touch.min),
                colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.base.surface3),
            )
        }
        if (settings.glass) {
            SwitchRow(
                tr("Liquid glass"),
                if (app.motonav.ui.theme.Glass.liquidSupported) tr("Ο χάρτης λυγίζει στις άκρες των κουμπιών και των πάνελ, σαν πραγματικό γυαλί, με φως στο χείλος")
                else tr("Θέλει Android 13 ή νεότερο."),
                settings.glassLiquid && app.motonav.ui.theme.Glass.liquidSupported,
            ) { if (app.motonav.ui.theme.Glass.liquidSupported) onChange(settings.copy(glassLiquid = it)) }
        }
        // Διάγνωση: για να βρούμε τι κάνει την εφαρμογή αργή με το γυαλί (δεν αποθηκεύονται).
        SwitchRow(tr("Μετρητής καρέ (διάγνωση)"), tr("Πάνω στον χάρτη: καρέ το δευτερόλεπτο, χρόνος, κάρτα γραφικών, κολλήματα"), app.motonav.ui.theme.Glass.meter) { app.motonav.ui.theme.Glass.meter = it }
        if (settings.glass) SwitchRow(tr("Θόλωμα (διάγνωση)"), tr("Κλειστό: τα πάνελ μένουν ημιδιάφανα χωρίς θόλωμα"), app.motonav.ui.theme.Glass.blurOn) { app.motonav.ui.theme.Glass.blurOn = it }
        if (!app.motonav.ui.theme.Glass.supported) {
            Text(tr("Το θόλωμα θέλει Android 12 ή νεότερο. Εδώ τα πάνελ γίνονται μόνο ημιδιάφανα."), style = MotoType.label, color = c.base.textMuted)
        }
        if (needsRestart) {
            Text(tr("Για το θόλωμα του χάρτη χρειάζεται επανεκκίνηση της εφαρμογής."), style = MotoType.label, color = c.base.warning)
            TextChoice(tr("Επανεκκίνηση τώρα"), selected = true, onClick = {
                (context as? android.app.Activity)?.let { a ->
                    a.startActivity(android.content.Intent(a, a::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK))
                    Runtime.getRuntime().exit(0)
                }
            }, modifier = Modifier.fillMaxWidth())
        }
        Text(tr("Στον ήλιο τα ημιδιάφανα πάνελ διαβάζονται πιο δύσκολα, και το θόλωμα τρώει λίγο παραπάνω μπαταρία."), style = MotoType.label, color = c.base.textMuted)
    }
}

/** Χρώμα εφαρμογής: 9 έτοιμα + δικό σου από τον κύκλο χρωμάτων. */
@Composable
internal fun AccentControls(settings: ThemeSettings, onChange: (ThemeSettings) -> Unit) {
    val c = LocalAppColors.current
    var wheelOpen by remember { mutableStateOf(false) }
    if (wheelOpen) ColorWheelDialog(
        if (settings.customColor != 0) settings.customColor else null,
        onPick = { onChange(settings.copy(accentPreset = ThemeSettings.CUSTOM, customColor = it)); wheelOpen = false },
        onDismiss = { wheelOpen = false },
    )
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            (Tokens.accents.indices.toList() + ThemeSettings.CUSTOM).forEach { index ->
                val selected = settings.accentPreset == index
                if (index == ThemeSettings.CUSTOM) {
                    CustomSwatch(selected, Modifier.size(40.dp)) { wheelOpen = true }
                } else {
                    val p = Tokens.accents[index]
                    val color = if (c.base.isDark) p.dark else p.light
                    ColorSwatch(color = color, selected = selected, description = p.name, onClick = { onChange(settings.copy(accentPreset = index)) }, modifier = Modifier.size(40.dp)) {
                        if (selected) Icon(Icons.Filled.Check, null, Modifier.size(20.dp), tint = Contrast.onColor(color))
                    }
                }
            }
        }
        val name = if (settings.accentPreset == ThemeSettings.CUSTOM) tr("Δικό μου") else Tokens.accents.getOrNull(settings.accentPreset)?.name ?: ""
        Text(name, style = MotoType.label, color = c.base.text)
        if (settings.accentPreset == ThemeSettings.CUSTOM && c.accentAdjusted) {
            Text(tr("Το χρώμα φωτίστηκε λίγο για να φαίνεται και στον ήλιο."), style = MotoType.label, color = c.base.textMuted)
        }
        Text(tr("Το κόκκινο για υπέρβαση ορίου και κινδύνους μένει πάντα κόκκινο."), style = MotoType.label, color = c.base.textMuted)
    }
}

@Composable
private fun CustomSwatch(selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val rainbow = Brush.sweepGradient(
        listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
    )
    val c = LocalAppColors.current
    ColorSwatch(
        color = Color.Transparent,
        selected = selected,
        description = tr("Δικό μου χρώμα"),
        onClick = onClick,
        modifier = modifier,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(rainbow),
            contentAlignment = Alignment.Center,
        ) {
            Surface(shape = RoundedCornerShape(50), color = c.base.bg.copy(alpha = 0.7f)) {
                Icon(
                    if (selected) Icons.Filled.Check else Icons.Filled.Edit,
                    contentDescription = null,
                    tint = c.base.text,
                    modifier = Modifier.padding(3.dp).size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun HueSlider(hue: Float, onHue: (Float) -> Unit) {
    val c = LocalAppColors.current
    val rainbow = Brush.horizontalGradient(
        (0..6).map { Color.hsv(it * 60f % 360f, 0.6f, 0.97f) }
    )
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(16.dp)
                .background(rainbow, RoundedCornerShape(Radius.sm))
        )
        Slider(
            value = hue,
            onValueChange = onHue,
            valueRange = 0f..359f,
            modifier = Modifier.height(Touch.min),
            colors = SliderDefaults.colors(
                thumbColor = c.accent,
                activeTrackColor = c.accent,
                inactiveTrackColor = c.base.surface3,
            ),
        )
    }
}
