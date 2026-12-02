package app.motonav.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.motonav.data.DisplayPrefs
import app.motonav.i18n.tr
import app.motonav.ui.theme.LocalAppColors
import app.motonav.ui.theme.MotoType
import app.motonav.ui.theme.Radius
import app.motonav.ui.theme.Space
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.FillExtrusionLayer
import org.maplibre.android.style.layers.PropertyFactory

/**
 * Στυλ χάρτη. "" = ο δικός μας (OpenFreeMap, δουλεύει και χωρίς internet με τους κατεβασμένους χάρτες).
 * Τα υπόλοιπα είναι οι έτοιμοι χάρτες του MapTiler, με το κλειδί του χρήστη (δωρεάν όριο του MapTiler).
 * Για κάθε στυλ δοκιμάζουμε με τη σειρά: νέα έκδοση (v4) → παλιά (v2) → ανοιχτή παραλλαγή → ο δικός μας.
 */
object MapStyles {
    class Choice(val id: String, val name: String, val note: String, val light: List<String>, val dark: List<String> = emptyList())

    val choices = listOf(
        Choice("", "Streetwolf", tr("Ο δικός μας· δουλεύει και χωρίς internet"), emptyList()),
        Choice("hybrid", tr("Δορυφορικός με δρόμους"), tr("Δορυφόρος με δρόμους και ονόματα από πάνω"), listOf("hybrid-v4", "hybrid")),
        Choice("satellite", tr("Δορυφορικός"), tr("Σκέτη δορυφορική εικόνα"), listOf("satellite-v4", "satellite")),
        Choice("streets", "Streets", tr("Δρόμοι, 3D κτίρια"), listOf("streets-v4", "streets-v2"), listOf("streets-v4-dark", "streets-v2-dark")),
        Choice("outdoor", "Outdoor", tr("Βουνό: κορυφές, μονοπάτια, ισοϋψείς"), listOf("outdoor-v4", "outdoor-v2"), listOf("outdoor-v4-dark", "outdoor-v2-dark")),
        Choice("topo", "Topo", tr("Τοπογραφικός με ανάγλυφο"), listOf("topo-v4", "topo-v2"), listOf("topo-v4-dark", "topo-v2-dark")),
        Choice("winter", "Winter", tr("Χειμερινός: πίστες, χιόνι"), listOf("winter-v4", "winter-v2"), listOf("winter-v4-dark", "winter-v2-dark")),
        Choice("base", "Base", tr("Λιτός, λίγα χρώματα"), listOf("base-v4", "basic-v2"), listOf("base-v4-dark", "basic-v2-dark")),
        Choice("bright", "Bright", tr("Έντονη αντίθεση"), listOf("bright-v4", "bright-v2"), listOf("bright-v4-dark", "bright-v2-dark")),
        Choice("toner", "Toner", tr("Ασπρόμαυρος"), listOf("toner-v4", "toner-v2")),
        Choice("dataviz", "Dataviz", tr("Ουδέτερος, γκρι"), listOf("dataviz-v4", "dataviz"), listOf("dataviz-v4-dark", "dataviz-dark")),
        Choice("landscape", "Landscape", tr("Φύση και έδαφος"), listOf("landscape-v4", "landscape")),
        Choice("ocean", "Ocean", tr("Θάλασσα και βυθός"), listOf("ocean")),
        Choice("aquarelle", "Aquarelle", tr("Σαν ακουαρέλα"), listOf("aquarelle-v4", "aquarelle")),
    )

    /** Οι διευθύνσεις που δοκιμάζονται με τη σειρά· η τελευταία είναι πάντα ο δικός μας χάρτης. */
    fun urls(id: String, dark: Boolean, key: String, fallback: String): List<String> {
        val ch = choices.firstOrNull { it.id == id }
        val k = key.trim()
        if (ch == null || ch.id.isEmpty() || k.isEmpty()) return listOf(fallback)
        val ids = (if (dark) ch.dark + ch.light else ch.light).distinct()
        return ids.map { "https://api.maptiler.com/maps/$it/style.json?key=$k" } + fallback
    }

    /**
     * 3D κτίρια στον σκούρο χάρτη μας (όπως στο φωτεινό liberty): ίδια πηγή OpenMapTiles,
     * ύψος από ζουμ 15→16, σκούρο γκρι ώστε να ξεχωρίζουν χωρίς να φωνάζουν.
     */
    fun addDarkBuildings3d(style: Style) {
        if (style.getLayer("building-3d") != null || style.getSource("openmaptiles") == null) return
        val layer = FillExtrusionLayer("building-3d", "openmaptiles").withSourceLayer("building").withProperties(
            PropertyFactory.fillExtrusionColor("#2B3038"),
            PropertyFactory.fillExtrusionOpacity(0.85f),
            PropertyFactory.fillExtrusionHeight(
                Expression.interpolate(Expression.linear(), Expression.zoom(),
                    Expression.stop(15, Expression.literal(0)),
                    Expression.stop(16, Expression.coalesce(Expression.get("render_height"), Expression.literal(6)))),
            ),
            PropertyFactory.fillExtrusionBase(
                Expression.interpolate(Expression.linear(), Expression.zoom(),
                    Expression.stop(15, Expression.literal(0)),
                    Expression.stop(16, Expression.coalesce(Expression.get("render_min_height"), Expression.literal(0)))),
            ),
        )
        layer.minZoom = 14f
        if (style.getLayer("building") != null) style.addLayerAbove(layer, "building") else style.addLayer(layer)
    }
}

/** Ρυθμίσεις → Χάρτης: επιλογή στυλ. Χωρίς κλειδί MapTiler μένει μόνο ο δικός μας. */
@Composable
fun MapStylePicker(display: DisplayPrefs, onDisplayChange: (DisplayPrefs) -> Unit) {
    val c = LocalAppColors.current
    val hasKey = display.maptilerKey.isNotBlank()
    Text(tr("Στυλ χάρτη"), style = MotoType.title, color = c.base.text)
    Text(
        if (hasKey) tr("Οι χάρτες MapTiler θέλουν internet. Χωρίς σύνδεση γυρίζει μόνο του στον δικό μας.")
        else tr("Για τους χάρτες MapTiler βάλε το δωρεάν κλειδί MapTiler πιο κάτω (Ισοϋψείς)."),
        style = MotoType.label,
        color = c.base.textMuted,
    )
    Surface(shape = RoundedCornerShape(Radius.lg), color = c.base.surface, border = BorderStroke(1.dp, c.outline), modifier = Modifier.fillMaxWidth()) {
        Column {
            MapStyles.choices.forEach { ch ->
                val enabled = ch.id.isEmpty() || hasKey
                val sel = display.mapStyle == ch.id || (!hasKey && ch.id.isEmpty())
                Surface(
                    color = if (sel) c.accent.copy(alpha = 0.14f) else c.base.surface,
                    enabled = enabled,
                    onClick = { onDisplayChange(display.copy(mapStyle = ch.id)) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.heightIn(min = 52.dp).padding(horizontal = Space.sm), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = sel, onClick = null, enabled = enabled, colors = RadioButtonDefaults.colors(selectedColor = c.accent))
                        Column(Modifier.weight(1f).padding(start = Space.xs)) {
                            Text(ch.name, style = MotoType.body, color = if (enabled) c.base.text else c.base.textMuted)
                            Text(ch.note, style = MotoType.label, color = c.base.textMuted, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
