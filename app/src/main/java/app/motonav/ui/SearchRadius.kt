package app.motonav.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.motonav.i18n.tr
import app.motonav.i18n.trf
import app.motonav.search.Category
import app.motonav.geo.LatLon
import app.motonav.ui.theme.LocalAppColors
import app.motonav.ui.theme.MotoType
import app.motonav.ui.theme.Radius
import app.motonav.ui.theme.Space
import org.maplibre.android.location.LocationComponentConstants
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ακτίνα αναζήτησης για κατηγορίες (Φαγητό, Καφές…): κύκλος στον χάρτη και slider.
 * Η ακτίνα θυμάται για την επόμενη φορά.
 */
object SearchRadius {
    /** Βήματα του slider, σε μέτρα. */
    val steps = listOf(500, 1000, 2000, 3000, 5000, 10_000, 15_000, 20_000)

    var meters by mutableIntStateOf(3000)
        private set

    /** Η κατηγορία που ψάχνεις τώρα (στο φύλλο ή στον χάρτη)· null = κανένας κύκλος. */
    var category by mutableStateOf<Category?>(null)

    /** Το κέντρο του κύκλου (εκεί που ήσουν όταν ξεκίνησε η αναζήτηση). */
    var center by mutableStateOf<LatLon?>(null)

    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        meters = context.getSharedPreferences("search_radius", Context.MODE_PRIVATE).getInt("m", 3000)
    }

    fun set(context: Context, m: Int) {
        meters = m
        context.getSharedPreferences("search_radius", Context.MODE_PRIVATE).edit().putInt("m", m).apply()
    }

    fun label(m: Int): String = if (m < 1000) "$m m" else trf("{0} km", (m / 1000.0).let { if (it % 1.0 == 0.0) it.toInt().toString() else String.format(java.util.Locale("el"), "%.1f", it) })

    /** Σημεία του κύκλου (lon, lat), για τον χάρτη και για το «χώρεσέ τον στην οθόνη». */
    fun ring(center: LatLon, m: Int, n: Int = 72): List<Point> {
        val dLat = m / 111_320.0
        val dLon = m / (111_320.0 * cos(center.lat * PI / 180.0))
        return (0..n).map { i ->
            val a = 2 * PI * i / n
            Point.fromLngLat(center.lon + dLon * sin(a), center.lat + dLat * cos(a))
        }
    }
}

/** Λεπτός, ημιδιάφανος κύκλος της ακτίνας στον χάρτη. */
object RadiusCircle {
    private const val SRC = "search-radius"
    private const val L_FILL = "search-radius-fill"
    private const val L_LINE = "search-radius-line"

    fun set(style: Style, center: LatLon?, meters: Int, color: Int) {
        if (style.getSource(SRC) == null) style.addSource(GeoJsonSource(SRC))
        val below = LocationComponentConstants.SHADOW_LAYER
        if (style.getLayer(L_FILL) == null) {
            val f = FillLayer(L_FILL, SRC).withProperties(PropertyFactory.fillColor(color), PropertyFactory.fillOpacity(0.06f))
            if (style.getLayer(below) != null) style.addLayerBelow(f, below) else style.addLayer(f)
            val l = LineLayer(L_LINE, SRC).withProperties(
                PropertyFactory.lineColor(color),
                PropertyFactory.lineWidth(1.6f),
                PropertyFactory.lineOpacity(0.75f),
                PropertyFactory.lineDasharray(arrayOf(3f, 2f)),
            )
            if (style.getLayer(below) != null) style.addLayerBelow(l, below) else style.addLayer(l)
        } else {
            style.getLayer(L_FILL)?.setProperties(PropertyFactory.fillColor(color))
            style.getLayer(L_LINE)?.setProperties(PropertyFactory.lineColor(color))
        }
        val features = if (center == null) emptyList() else listOf(Feature.fromGeometry(Polygon.fromLngLats(listOf(SearchRadius.ring(center, meters)))))
        (style.getSource(SRC) as? GeoJsonSource)?.setGeoJson(FeatureCollection.fromFeatures(features))
    }
}

/** Slider ακτίνας: σέρνεις, και όταν το αφήσεις ξαναψάχνει μέσα στον νέο κύκλο. */
@Composable
fun RadiusSlider(modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val steps = SearchRadius.steps
    val start = steps.indexOfFirst { it >= SearchRadius.meters }.let { if (it < 0) steps.lastIndex else it }
    var pos by remember(SearchRadius.meters) { mutableFloatStateOf(start.toFloat()) }
    val shown = steps[pos.toInt().coerceIn(0, steps.lastIndex)]
    Surface(
        shape = RoundedCornerShape(Radius.lg),
        color = c.base.surface,
        border = BorderStroke(1.dp, c.outline),
        modifier = modifier,
    ) {
        Column(Modifier.padding(horizontal = Space.md, vertical = Space.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                Text(tr("Ακτίνα"), style = MotoType.label, color = c.base.textMuted)
                Text(SearchRadius.label(shown), style = MotoType.label, color = c.accent)
            }
            Slider(
                value = pos,
                onValueChange = { pos = it },
                onValueChangeFinished = { SearchRadius.set(context, steps[pos.toInt().coerceIn(0, steps.lastIndex)]) },
                valueRange = 0f..steps.lastIndex.toFloat(),
                steps = steps.size - 2,
                colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.base.surface2, activeTickColor = c.onAccent.copy(alpha = 0.6f), inactiveTickColor = c.base.textMuted.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
