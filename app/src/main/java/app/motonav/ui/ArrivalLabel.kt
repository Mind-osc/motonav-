package app.motonav.ui

import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

/** Μόλις φτάσεις: η διεύθυνση του προορισμού (π.χ. «Συγγρού 256») κάτω από την κουκκίδα σου. */
object ArrivalLabel {
    private const val SRC = "arrival-label"
    private const val LAYER = "arrival-label-text"

    fun set(style: Style, lat: Double?, lon: Double?, text: String?, textColor: Int, halo: Int) {
        if (style.getSource(SRC) == null) style.addSource(GeoJsonSource(SRC))
        if (style.getLayer(LAYER) == null) {
            style.addLayer(
                SymbolLayer(LAYER, SRC).withProperties(
                    PropertyFactory.textField(Expression.get("t")),
                    PropertyFactory.textFont(arrayOf("Noto Sans Bold")),
                    PropertyFactory.textSize(15f),
                    // Κάτω από το βελάκι (≈ 63 dp), όχι πάνω του.
                    PropertyFactory.textAnchor(Property.TEXT_ANCHOR_TOP),
                    PropertyFactory.textOffset(arrayOf(0f, 2.4f)),
                    PropertyFactory.textMaxWidth(14f),
                    PropertyFactory.textAllowOverlap(true),
                    PropertyFactory.textIgnorePlacement(true),
                    PropertyFactory.textHaloWidth(2f),
                ),
            )
        }
        style.getLayer(LAYER)?.setProperties(PropertyFactory.textColor(textColor), PropertyFactory.textHaloColor(halo))
        val fc = if (lat == null || lon == null || text.isNullOrBlank()) FeatureCollection.fromFeatures(emptyList())
        else FeatureCollection.fromFeatures(listOf(Feature.fromGeometry(Point.fromLngLat(lon, lat)).apply { addStringProperty("t", text) }))
        (style.getSource(SRC) as? GeoJsonSource)?.setGeoJson(fc)
    }
}
