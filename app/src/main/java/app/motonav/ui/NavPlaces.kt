package app.motonav.ui

import org.maplibre.android.location.LocationComponentConstants
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer

/**
 * Στην πλοήγηση: τα ονόματα των οικισμών (πόλη, κωμόπολη, χωριό, οικισμός) μεγάλα και έντονα, πάνω στην περιοχή,
 * για να βλέπεις ποιο χωριό περνάς δεξιά/αριστερά. Μόνο στους δικούς μας χάρτες (πηγή «openmaptiles»).
 * Είναι πάνω από τα ονόματα του στυλ, άρα κερδίζει τη θέση όταν πέφτουν το ένα πάνω στο άλλο.
 */
object NavPlaces {
    private const val LAYER = "moto-nav-places"
    private val CLASSES = listOf("city", "town", "village", "hamlet", "suburb")

    fun apply(style: Style, navigating: Boolean, dark: Boolean, english: Boolean) {
        if (style.getSource("openmaptiles") == null) return
        val existing = style.getLayer(LAYER) as? SymbolLayer
        val layer = existing ?: SymbolLayer(LAYER, "openmaptiles").apply {
            sourceLayer = "place"
            minZoom = 10f
            setFilter(Expression.any(*CLASSES.map { Expression.eq(Expression.get("class"), Expression.literal(it)) }.toTypedArray()))
            setProperties(
                PropertyFactory.textFont(arrayOf("Noto Sans Bold")),
                PropertyFactory.textSize(
                    Expression.match(
                        Expression.get("class"),
                        Expression.literal(15f),
                        Expression.stop("city", 21f),
                        Expression.stop("town", 19f),
                        Expression.stop("village", 17f),
                    )
                ),
                PropertyFactory.textMaxWidth(8f),
                PropertyFactory.textLetterSpacing(0.03f),
                PropertyFactory.textPadding(6f),
                // Μεγαλύτερα μέρη πρώτα, όταν δεν χωράνε όλα.
                PropertyFactory.symbolSortKey(
                    Expression.match(
                        Expression.get("class"),
                        Expression.literal(5),
                        Expression.stop("city", 1),
                        Expression.stop("town", 2),
                        Expression.stop("village", 3),
                        Expression.stop("suburb", 4),
                    )
                ),
            )
            // Πάνω από όλα τα ονόματα και τα κτίρια του στυλ (αλλιώς χάνει από τα δικά τους ονόματα και κρύβεται
            // πίσω από τα 3D κτίρια), κάτω από τη γραμμή της διαδρομής και το βελάκι.
            val below = listOf("moto-route-casing", "moto-route", LocationComponentConstants.SHADOW_LAYER)
                .firstOrNull { style.getLayer(it) != null }
            if (below != null) style.addLayerBelow(this, below) else style.addLayer(this)
        }
        layer.setProperties(
            PropertyFactory.textField(
                if (english) Expression.coalesce(Expression.get("name:en"), Expression.get("name:latin"), Expression.get("name"))
                else Expression.coalesce(Expression.get("name:el"), Expression.get("name:nonlatin"), Expression.get("name"))
            ),
            PropertyFactory.textColor(android.graphics.Color.parseColor(if (dark) "#F2F2F5" else "#16161C")),
            PropertyFactory.textHaloColor(android.graphics.Color.parseColor(if (dark) "#07080B" else "#FFFFFF")),
            PropertyFactory.textHaloWidth(2.2f),
            PropertyFactory.visibility(if (navigating) Property.VISIBLE else Property.NONE),
        )
    }
}
