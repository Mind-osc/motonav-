package app.motonav.ui

import android.graphics.Color as AColor
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.PropertyValue

/**
 * Περισσότερη αντίθεση στον σκούρο χάρτη (στυλ «dark» του OpenFreeMap, βασισμένο στο Dark Matter),
 * για να φαίνονται δρόμοι και ονόματα πάνω στη μηχανή.
 *
 * Το αρχικό στυλ ζωγραφίζει τους μεγάλους δρόμους «κούφιους» (γκρι περίγραμμα, σχεδόν μαύρο εσωτερικό)
 * και τους μικρούς σχεδόν μαύρους. Εδώ: γεμάτοι γκρι δρόμοι, πιο ανοιχτοί όσο μεγαλύτεροι,
 * με σκούρο περίγραμμα, και ανοιχτά ονόματα με μαύρο περίγραμμα.
 *
 * Αλλάζουμε τα layers με το όνομά τους (από το style.json του OpenFreeMap) και με τη γενική
 * Layer.setProperties, χωρίς να βασιζόμαστε στον τύπο του αντικειμένου.
 */
object MapContrast {
    private fun c(hex: String) = AColor.parseColor(hex)

    private val roads: Map<String, Array<PropertyValue<*>>> = mapOf(
        "background" to arrayOf(PropertyFactory.backgroundColor(c("#07080B"))),
        "highway_path" to arrayOf(PropertyFactory.lineColor(c("#454A53")), PropertyFactory.lineOpacity(1f)),
        "highway_minor" to arrayOf(PropertyFactory.lineColor(c("#5A606B")), PropertyFactory.lineOpacity(1f)),
        "highway_major_subtle" to arrayOf(PropertyFactory.lineColor(c("#555B66"))),
        "highway_major_casing" to arrayOf(PropertyFactory.lineColor(c("#1B1D22")), PropertyFactory.lineOpacity(1f)),
        "highway_major_inner" to arrayOf(PropertyFactory.lineColor(c("#878D98"))),
        "highway_motorway_subtle" to arrayOf(PropertyFactory.lineColor(c("#6A707B"))),
        "highway_motorway_casing" to arrayOf(PropertyFactory.lineColor(c("#1B1D22")), PropertyFactory.lineOpacity(1f)),
        "highway_motorway_inner" to arrayOf(PropertyFactory.lineColor(c("#A6ACB6"))),
        "railway" to arrayOf(PropertyFactory.lineColor(c("#3A3E46"))),
        "railway_minor" to arrayOf(PropertyFactory.lineColor(c("#3A3E46"))),
        "railway_transit" to arrayOf(PropertyFactory.lineColor(c("#3A3E46"))),
    )

    private val labels = listOf(
        "water_name", "highway_name_other", "highway_name_motorway", "place_other", "place_suburb",
        "place_village", "place_town", "place_city", "place_city_large", "place_state",
        "place_country_other", "place_country_minor", "place_country_major",
    )

    fun apply(style: Style) {
        for ((id, props) in roads) {
            runCatching { style.getLayer(id)?.setProperties(*props) }
        }
        runCatching { ramps(style) }
        runCatching { railsUnderRoads(style) }
        for (id in labels) {
            runCatching {
                style.getLayer(id)?.setProperties(
                    PropertyFactory.textColor(c(if (id.startsWith("highway")) "#E3E6EB" else "#C9CDD4")),
                    PropertyFactory.textHaloColor(c("#07080B")),
                    PropertyFactory.textHaloWidth(1.6f),
                )
            }
        }
    }

    /**
     * Οι ράμπες (motorway_link, ramp=1) είναι στην κατηγορία «motorway» και έβγαιναν πιο ανοιχτές,
     * σαν μπάλωμα πάνω στον δρόμο όπου ενώνονται. Εδώ: στο χρώμα των κύριων δρόμων.
     */
    private fun ramps(style: Style) {
        val ramp = Expression.eq(Expression.get("ramp"), Expression.literal(1))
        // Στρογγυλό τέλος στις ράμπες = «κουκκίδα» με περίγραμμα πάνω στον δρόμο που ενώνονται. Ίσιο τέλος, όπως το περίγραμμα.
        for (id in listOf("highway_motorway_inner", "highway_motorway_subtle")) {
            (style.getLayer(id) as? LineLayer)?.setProperties(PropertyFactory.lineCap(Property.LINE_CAP_BUTT))
        }
        (style.getLayer("highway_motorway_inner") as? LineLayer)?.setProperties(
            PropertyFactory.lineColor(Expression.switchCase(ramp, Expression.color(c("#878D98")), Expression.color(c("#A6ACB6")))),
        )
        (style.getLayer("highway_motorway_subtle") as? LineLayer)?.setProperties(
            PropertyFactory.lineColor(Expression.switchCase(ramp, Expression.color(c("#555B66")), Expression.color(c("#6A707B")))),
        )
    }

    private val RAILS = listOf("railway_transit", "railway_transit_dashline", "railway_minor", "railway_minor_dashline", "railway", "railway_dashline")

    /**
     * Το σκούρο στυλ δεν ξεχωρίζει γέφυρες: οι γραμμές του τρένου ζωγραφίζονταν πάνω από όλους τους δρόμους,
     * και πάνω από γέφυρες όπως η A1 στην Αυλώνος. Εδώ πάνε κάτω από τους δρόμους, και μόνο οι σιδηροδρομικές
     * γέφυρες (brunnel=bridge) ξαναζωγραφίζονται από πάνω.
     */
    private fun railsUnderRoads(style: Style) {
        val below = listOf("highway_path", "highway_minor", "highway_major_casing").firstOrNull { style.getLayer(it) != null } ?: return
        for (id in RAILS) {
            val l = style.getLayer(id) as? LineLayer ?: continue
            if (style.getLayer("moto-$id-bridge") != null) continue
            // Αντίγραφο μόνο για τις γέφυρες τρένου, στη θέση του (πάνω από τους δρόμους).
            val copy = LineLayer("moto-$id-bridge", l.sourceId).apply {
                sourceLayer = l.sourceLayer
                minZoom = l.minZoom
                maxZoom = l.maxZoom
                val base = l.filter
                val bridge = Expression.eq(Expression.get("brunnel"), Expression.literal("bridge"))
                setFilter(if (base != null) Expression.all(base, bridge) else bridge)
                setProperties(
                    PropertyFactory.lineColor(l.lineColor.expression ?: Expression.color(l.lineColorAsInt)),
                    PropertyFactory.lineWidth(l.lineWidth.expression ?: Expression.literal(l.lineWidth.value ?: 1f)),
                )
                l.lineDasharray.value?.let { setProperties(PropertyFactory.lineDasharray(it)) }
                l.lineDasharray.expression?.let { setProperties(PropertyFactory.lineDasharray(it)) }
            }
            style.addLayerAbove(copy, id)
            // Το αρχικό, χωρίς τις γέφυρες, κάτω από τους δρόμους.
            val notBridge = Expression.neq(Expression.get("brunnel"), Expression.literal("bridge"))
            l.setFilter(l.filter?.let { Expression.all(it, notBridge) } ?: notBridge)
            style.removeLayer(l)
            style.addLayerBelow(l, below)
        }
    }

    /** Το πρώτο layer με ονόματα. Ό,τι μπαίνει «κάτω» από αυτό δεν σκεπάζει τα ονόματα. */
    fun firstLabelLayerId(style: Style): String? =
        labels.firstOrNull { style.getLayer(it) != null }
}
