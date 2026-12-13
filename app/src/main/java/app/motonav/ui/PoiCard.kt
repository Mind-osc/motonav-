package app.motonav.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.motonav.geo.Geo
import app.motonav.geo.LatLon
import app.motonav.i18n.tr
import app.motonav.ui.theme.LocalAppColors
import app.motonav.ui.theme.MotoType
import app.motonav.ui.theme.Radius
import app.motonav.ui.theme.Space
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.Point
import java.util.Locale

/** Ένα σημείο του χάρτη που πάτησες (καφέ, φαρμακείο, βενζινάδικο…). */
data class TappedPoi(val name: String, val kind: String, val latLon: LatLon, val color: Int, val path: String)

object PoiTap {
    private const val FUEL_PATH = "M19.77,7.23l0.01,-0.01 -3.72,-3.72L15,4.56l2.11,2.11c-0.94,0.36 -1.61,1.26 -1.61,2.33 0,1.38 1.12,2.5 2.5,2.5 0.36,0 0.69,-0.08 1,-0.21v7.21c0,0.55 -0.45,1 -1,1s-1,-0.45 -1,-1L17,14c0,-1.1 -0.9,-2 -2,-2h-1L14,5c0,-1.1 -0.9,-2 -2,-2L6,3c-1.1,0 -2,0.9 -2,2v16h10v-7.5h1.5v5c0,1.38 1.12,2.5 2.5,2.5s2.5,-1.12 2.5,-2.5L20.5,9c0,-0.69 -0.28,-1.32 -0.73,-1.77zM12,10L6,10L6,5h6v5zM18,10c-0.55,0 -1,-0.45 -1,-1s0.45,-1 1,-1 1,0.45 1,1 -0.45,1 -1,1z"
    private const val PIN_PATH = "M12,2C8.13,2 5,5.13 5,9c0,5.25 7,13 7,13s7,-7.75 7,-13c0,-3.87 -3.13,-7 -7,-7zM12,11.5c-1.38,0 -2.5,-1.12 -2.5,-2.5s1.12,-2.5 2.5,-2.5 2.5,1.12 2.5,2.5 -1.12,2.5 -2.5,2.5z"

    /** Ποιο σημείο είναι κάτω από το δάχτυλο: εικονίδια κατηγοριών του χάρτη και βενζινάδικα της διαδρομής. */
    fun hit(map: MapLibreMap, rect: android.graphics.RectF): TappedPoi? {
        val style = map.style ?: return null
        val poiLayers = MapPois.cats.map { "moto-poi-" + it.id }.filter { style.getLayer(it) != null }
        if (poiLayers.isNotEmpty()) {
            map.queryRenderedFeatures(rect, *poiLayers.toTypedArray()).firstOrNull()?.let { f ->
                val g = f.geometry() as? Point ?: return@let
                val cls = f.getStringProperty("class") ?: ""
                val cat = MapPois.cats.firstOrNull { cls in it.classes }
                val name = f.getStringProperty("name:el") ?: f.getStringProperty("name") ?: cat?.label ?: return@let
                return TappedPoi(name, cat?.label ?: "", LatLon(g.latitude(), g.longitude()), cat?.color ?: 0xFF9AA0A6.toInt(), cat?.path ?: PIN_PATH)
            }
        }
        if (style.getLayer(FuelLayer.LAYER) != null) {
            map.queryRenderedFeatures(rect, FuelLayer.LAYER).firstOrNull()?.let { f ->
                val g = f.geometry() as? Point ?: return@let
                val name = f.getStringProperty("name")?.takeIf { it.isNotBlank() }
                    ?: f.getStringProperty("label")?.takeIf { it.isNotBlank() } ?: tr("Βενζινάδικο")
                return TappedPoi(name, tr("Βενζινάδικο"), LatLon(g.latitude(), g.longitude()), 0xFF5FB12E.toInt(), FUEL_PATH)
            }
        }
        return null
    }

    private const val SRC = "moto-poi-selected"
    private const val LAYER = "moto-poi-selected-layer"
    private const val IMG = "moto-poi-selected-img"

    /** Το σημείο που διάλεξες μεγαλώνει πάνω στον χάρτη (σκούρο τετράγωνο με το εικονίδιο, όπως στο Sygic). */
    fun highlight(style: Style, poi: TappedPoi?, density: Float) {
        if (style.getSource(SRC) == null) style.addSource(GeoJsonSource(SRC))
        if (style.getLayer(LAYER) == null) {
            style.addLayer(SymbolLayer(LAYER, SRC).withProperties(
                PropertyFactory.iconImage(IMG),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.iconAnchor(org.maplibre.android.style.layers.Property.ICON_ANCHOR_BOTTOM),
            ))
        }
        val src = style.getSource(SRC) as? GeoJsonSource ?: return
        if (poi == null) {
            src.setGeoJson(org.maplibre.geojson.FeatureCollection.fromFeatures(emptyList()))
            return
        }
        style.addImage(IMG, badge(poi, density))
        src.setGeoJson(Feature.fromGeometry(Point.fromLngLat(poi.latLon.lon, poi.latLon.lat)))
        runCatching { style.getLayer(LAYER)?.let { l -> style.removeLayer(l); style.addLayer(l) } }
    }

    private fun badge(poi: TappedPoi, density: Float): Bitmap {
        val size = (52 * density).toInt()
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = 12 * density
        p.color = 0xF015171C.toInt()
        cv.drawRoundRect(android.graphics.RectF(density, density, size - density, size - density), r, r, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.5f * density
        p.color = 0x55FFFFFF
        cv.drawRoundRect(android.graphics.RectF(density, density, size - density, size - density), r, r, p)
        runCatching {
            val path = androidx.core.graphics.PathParser.createPathFromPathData(poi.path)
            val k = size * 0.6f / 24f
            cv.save()
            cv.translate(size / 2f - 12f * k, size / 2f - 12f * k)
            cv.scale(k, k)
            cv.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = poi.color })
            cv.restore()
        }
        return bmp
    }
}

/**
 * Κάρτα για σημείο του χάρτη: τι είναι, πόσο μακριά, διεύθυνση.
 * Χωρίς πλοήγηση: «Λήψη οδηγιών». Σε πλοήγηση: «Προσθήκη ενδιάμεσης στάσης» ή «Αρχή νέας διαδρομής».
 */
@Composable
fun PoiCard(
    poi: TappedPoi,
    here: LatLon?,
    navigating: Boolean,
    onDirections: () -> Unit,
    onAddStop: () -> Unit,
    onNewRoute: () -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalAppColors.current
    var address by remember(poi) { mutableStateOf<String?>(null) }
    LaunchedEffect(poi) { address = runCatching { app.motonav.search.PlaceSearch().reverse(poi.latLon) }.getOrNull() }
    Surface(
        shape = RoundedCornerShape(topStart = Radius.lg, topEnd = Radius.lg),
        // Σχεδόν αδιαφανής (και θολός χάρτης από πίσω): να μη φαίνονται από κάτω πυξίδα και κουμπιά.
        color = c.base.surface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, c.outline),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                val path = remember(poi.path) { runCatching { androidx.core.graphics.PathParser.createPathFromPathData(poi.path).asComposePath() }.getOrNull() }
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    if (path != null) ComposeCanvas(Modifier.size(36.dp)) {
                        val k = size.width / 24f
                        scale(k, k, pivot = androidx.compose.ui.geometry.Offset.Zero) { drawPath(path, Color(poi.color)) }
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(poi.name, style = MotoType.title.copy(fontWeight = FontWeight.Bold), color = c.base.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val dist = here?.let { distanceText(Geo.distance(it, poi.latLon)) }
                    val sub = listOfNotNull(dist, address ?: poi.kind.takeIf { it.isNotBlank() }).joinToString(" · ")
                    if (sub.isNotBlank()) Text(sub, style = MotoType.label, color = c.base.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Surface(shape = CircleShape, color = c.base.surface2, onClick = onClose, modifier = Modifier.size(48.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Close, contentDescription = tr("Κλείσιμο"), tint = c.base.text) }
                }
            }
            if (navigating) {
                TextChoice(tr("Προσθήκη ενδιάμεσης στάσης"), false, onAddStop, Modifier.fillMaxWidth())
                TextChoice(tr("Αρχή νέας διαδρομής"), false, onNewRoute, Modifier.fillMaxWidth())
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
                    TextChoice(tr("Λήψη οδηγιών"), true, onDirections, Modifier.weight(1f))
                    TextChoice("☆", false, onSave)
                }
            }
        }
    }
}

private fun distanceText(m: Double): String =
    if (m < 1000) "${(m / 10).toInt() * 10} m" else String.format(Locale("el", "GR"), "%.1f km", m / 1000)
