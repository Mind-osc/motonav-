package app.motonav.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.motonav.data.DisplayPrefs
import app.motonav.i18n.tr
import app.motonav.ui.theme.LocalAppColors
import app.motonav.ui.theme.MotoType
import app.motonav.ui.theme.Radius
import app.motonav.ui.theme.Space

/** «Διακόπτες»: όλα τα on/off της εφαρμογής σε μία λίστα (από τις Γρήγορες ενέργειες). */
object QuickSwitchesUi {
    var open by mutableStateOf(false)
}

private class Sw(val label: String, val on: Boolean, val set: (Boolean) -> DisplayPrefs)

@Composable
fun QuickSwitchesSheet(
    display: DisplayPrefs,
    onDisplayChange: (DisplayPrefs) -> Unit,
    muted: Boolean,
    onMute: () -> Unit,
    landscape: Boolean,
    onClose: () -> Unit,
) {
    val c = LocalAppColors.current
    val d = display
    val groups = listOf(
        tr("Φωνή και ειδοποιήσεις") to listOf(
            Sw(tr("Κάμερες στον χάρτη"), d.showCameras) { d.copy(showCameras = it) },
            Sw(tr("Φωνή για κάμερες"), d.cameraVoice) { d.copy(cameraVoice = it) },
            Sw(tr("Φωνή για όριο και καιρό"), d.speedVoice) { d.copy(speedVoice = it) },
            Sw(tr("Παλλόμενες άκρες οθόνης"), d.edgeWarnings) { d.copy(edgeWarnings = it) },
            Sw(tr("Φωτισμός όταν περνάς το όριο"), d.overspeedGlow) { d.copy(overspeedGlow = it) },
            Sw(tr("Καρό σημαία πάνω από 120 km/h"), d.flagOver120) { d.copy(flagOver120 = it) },
            Sw(tr("Βενζινάδικα στη διαδρομή"), d.showFuel) { d.copy(showFuel = it) },
        ),
        tr("Οθόνη") to listOf(
            Sw(tr("Κλισιόμετρο"), d.showLean) { d.copy(showLean = it) },
            Sw(tr("Πυξίδα"), d.showCompass) { d.copy(showCompass = it) },
            Sw(tr("Υψόμετρο"), d.showAltitude) { d.copy(showAltitude = it) },
            Sw(tr("Μετρητής g"), d.showGMeter) { d.copy(showGMeter = it) },
            Sw(tr("Κουμπιά zoom ＋ / −"), d.zoomButtons) { d.copy(zoomButtons = it) },
            Sw(tr("Όνομα δρόμου όπου είσαι"), d.showStreetName) { d.copy(showStreetName = it) },
            Sw(tr("Χρώμα ταμπέλας ανά δρόμο"), d.roadColors) { d.copy(roadColors = it) },
            Sw(tr("Δική μας ώρα και μπαταρία"), d.customStatus) { d.copy(customStatus = it) },
            Sw(tr("Μεγάλα γράμματα οργάνων"), d.readableGauges) { d.copy(readableGauges = it) },
            Sw(tr("Ετικέτες στα εικονίδια διαδρομής"), d.routeIconLabels) { d.copy(routeIconLabels = it) },
        ),
        tr("Χάρτης") to listOf(
            Sw(tr("Κίνηση στη διαδρομή"), d.showTraffic) { d.copy(showTraffic = it) },
            Sw(tr("Κίνηση σε όλους τους δρόμους"), d.trafficAllRoads) { d.copy(trafficAllRoads = it) },
            Sw(tr("Ανάγλυφο βουνών"), d.showRelief) { d.copy(showRelief = it) },
            Sw(tr("Ισοϋψείς"), d.showContours) { d.copy(showContours = it) },
            Sw(tr("Χωματόδρομοι"), d.showDirt) { d.copy(showDirt = it) },
            Sw(tr("Μέρη για μηχανόβιους"), d.showSpots) { d.copy(showSpots = it) },
        ) + (if (Engine.HAS_3D) listOf(Sw(tr("3D έδαφος"), d.terrain3d) { d.copy(terrain3d = it) }) else emptyList()) + listOf(
            Sw(tr("Χρώμα κλίσης στη γραμμή"), d.slopeColors) { d.copy(slopeColors = it) },
            Sw(tr("Ονόματα και με λατινικά"), d.mapLatinNames) { d.copy(mapLatinNames = it) },
        ),
        tr("Διαδρομές") to listOf(
            Sw(tr("Εναλλακτικές διαδρομές"), d.showAlternatives) { d.copy(showAlternatives = it) },
            Sw(tr("Πολλές στροφές"), d.moreCurves) { d.copy(moreCurves = it) },
            Sw(tr("Αυτοκίνητο"), d.car) { d.copy(car = it) },
            Sw(tr("Χωρίς πλοία"), d.avoidFerries) { d.copy(avoidFerries = it) },
            Sw(tr("Χωρίς κύριους δρόμους"), d.avoidMain) { d.copy(avoidMain = it) },
            Sw(tr("Χωρίς πολύ στενούς δρόμους"), d.avoidNarrow) { d.copy(avoidNarrow = it) },
            Sw(tr("Χωρίς χωματόδρομους"), d.avoidUnpaved) { d.copy(avoidUnpaved = it) },
        ),
        tr("Σύστημα") to listOf(
            Sw(tr("Εξοικονόμηση ενέργειας"), d.powerSave) { d.copy(powerSave = it) },
            Sw(tr("Λιγότερη κίνηση"), d.reduceMotion) { d.copy(reduceMotion = it) },
            Sw(tr("Πληκτρολόγιο με το άνοιγμα αναζήτησης"), d.searchKeyboard) { d.copy(searchKeyboard = it) },
        ),
    )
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
            Column(Modifier.verticalScroll(rememberScrollState()).padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Διακόπτες"), style = MotoType.title.copy(fontWeight = FontWeight.Bold), color = c.base.text, modifier = Modifier.weight(1f))
                    Surface(shape = CircleShape, color = c.base.surface2, onClick = onClose, modifier = Modifier.size(48.dp)) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Close, contentDescription = tr("Κλείσιμο"), tint = c.base.text) }
                    }
                }
                SwitchRow(tr("Φωνή πλοήγησης"), null, !muted, compact = true) { onMute() }
                groups.forEach { (title, items) ->
                    Text(title, style = MotoType.label, color = c.base.textMuted, modifier = Modifier.padding(top = Space.sm))
                    Surface(shape = RoundedCornerShape(Radius.lg), color = c.base.surface2) {
                        Column {
                            items.forEach { s -> SwitchRow(s.label, null, s.on, compact = true) { onDisplayChange(s.set(it)) } }
                        }
                    }
                }
            }
        }
    }
}
