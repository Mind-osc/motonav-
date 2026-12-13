package app.motonav.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import app.motonav.i18n.tr
import org.maplibre.android.location.LocationComponentConstants
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer

/**
 * Σημεία ενδιαφέροντος από τα ίδια τα πλακίδια του χάρτη (OpenMapTiles, layer «poi»):
 * φαγητό, καφέ, μαγαζιά, φαρμακεία… όπως στον χάρτη Streets. Δουλεύουν και χωρίς internet
 * με τους κατεβασμένους χάρτες. Κάθε κατηγορία ανοίγει/κλείνει χωριστά (Ρυθμίσεις → Χάρτης).
 */
object MapPois {
    class Cat(val id: String, val label: String, val classes: List<String>, val color: Int, val path: String, val minZoom: Float = 15f)

    val cats = listOf(
        Cat("food", tr("Φαγητό"), listOf("restaurant", "fast_food", "food_court"), 0xFFFF8A3D.toInt(),
            "M11,9H9V2H7v7H5V2H3v7c0,2.12 1.66,3.84 3.75,3.97V22h2.5v-9.03C11.34,12.84 13,11.12 13,9V2h-2V9zM16,6v8h2.5v8H21V2C18.24,2 16,4.24 16,6z"),
        Cat("cafe", tr("Καφέ και μπαρ"), listOf("cafe", "bar", "pub", "ice_cream", "beer", "biergarten"), 0xFFC09A78.toInt(),
            "M20,3H4v10c0,2.21 1.79,4 4,4h6c2.21,0 4,-1.79 4,-4v-3h2c1.11,0 2,-0.9 2,-2V5C22,3.89 21.11,3 20,3zM20,8h-2V5h2V8zM4,19h16v2H4V19z"),
        Cat("shop", tr("Μαγαζιά και σούπερ μάρκετ"), listOf("shop", "grocery", "convenience", "bakery", "butcher", "clothing_store", "hardware", "mobile_phone", "alcohol_shop", "florist", "furniture", "jewelry", "shoe", "department_store", "mall"), 0xFF4DABF7.toInt(),
            "M7,18c-1.1,0 -1.99,0.9 -1.99,2S5.9,22 7,22s2,-0.9 2,-2 -0.9,-2 -2,-2zM1,2v2h2l3.6,7.59 -1.35,2.45c-0.16,0.28 -0.25,0.61 -0.25,0.96 0,1.1 0.9,2 2,2h12v-2H7.42c-0.14,0 -0.25,-0.11 -0.25,-0.25l0.03,-0.12 0.9,-1.63h7.45c0.75,0 1.41,-0.41 1.75,-1.03l3.58,-6.49C21.25,4.82 20.95,4 20.27,4H5.21l-0.94,-2H1zM17,18c-1.1,0 -1.99,0.9 -1.99,2s0.89,2 1.99,2 2,-0.9 2,-2 -0.9,-2 -2,-2z"),
        Cat("health", tr("Φαρμακεία και υγεία"), listOf("pharmacy", "hospital", "doctors", "dentist", "clinic"), 0xFF51CF66.toInt(),
            "M19,3H5c-1.1,0 -1.99,0.9 -1.99,2L3,19c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V5c0,-1.1 -0.9,-2 -2,-2zM18,14h-4v4h-4v-4H6v-4h4V6h4v4h4v4z", 14f),
        Cat("money", tr("Τράπεζες και ATM"), listOf("bank", "atm"), 0xFF20C997.toInt(),
            "M11,17h2v-1h1c0.55,0 1,-0.45 1,-1v-3c0,-0.55 -0.45,-1 -1,-1h-3v-1h4V8h-2V7h-2v1h-1c-0.55,0 -1,0.45 -1,1v3c0,0.55 0.45,1 1,1h3v1H9v2h2v1zM20,4H4c-1.11,0 -1.99,0.89 -1.99,2L2,18c0,1.11 0.89,2 2,2h16c1.11,0 2,-0.89 2,-2V6c0,-1.11 -0.89,-2 -2,-2zM20,18H4V6h16v12z"),
        Cat("parking", tr("Πάρκινγκ"), listOf("parking", "motorcycle_parking", "bicycle_parking"), 0xFF748FFC.toInt(),
            "M13,3H6v18h4v-6h3c3.31,0 6,-2.69 6,-6s-2.69,-6 -6,-6zM13.2,11H10V7h3.2c1.1,0 2,0.9 2,2s-0.9,2 -2,2z"),
        Cat("toilets", tr("Τουαλέτες"), listOf("toilets"), 0xFF90A4AE.toInt(),
            "M5.5,22v-7.5H4V9c0,-1.1 0.9,-2 2,-2h3c1.1,0 2,0.9 2,2v5.5H9.5V22h-4zM18,22v-6h3l-2.54,-7.63C18.18,7.55 17.42,7 16.56,7h-0.12c-0.86,0 -1.63,0.55 -1.9,1.37L12,16h3v6h3zM7.5,6c1.11,0 2,-0.89 2,-2s-0.89,-2 -2,-2 -2,0.89 -2,2 0.89,2 2,2zM16.5,6c1.11,0 2,-0.89 2,-2s-0.89,-2 -2,-2 -2,0.89 -2,2 0.89,2 2,2z"),
        Cat("lodging", tr("Διαμονή"), listOf("lodging", "campsite"), 0xFFC77DFF.toInt(),
            "M7,13c1.66,0 3,-1.34 3,-3S8.66,7 7,7s-3,1.34 -3,3 1.34,3 3,3zM19,7h-8v7H3V5H1v15h2v-3h18v3h2v-9c0,-2.21 -1.79,-4 -4,-4z", 14f),
        Cat("sights", tr("Αξιοθέατα και μουσεία"), listOf("museum", "attraction", "monument", "castle", "art_gallery", "theatre", "archaeological_site"), 0xFFF06595.toInt(),
            "M4,10v7h3v-7H4zM10,10v7h3v-7h-3zM2,22h19v-3H2v3zM16,10v7h3v-7h-3zM11.5,1L2,6v2h19V6l-9.5,-5z", 14f),
    )

    /** Σαν τον Streets: μόνο το σύμβολο στο χρώμα της κατηγορίας, με λεπτό σκούρο περίγραμμα για να διαβάζεται. */
    private fun icon(cat: Cat, density: Float, halo: Int): Bitmap {
        val size = (18 * density).toInt()
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        runCatching {
            val path = androidx.core.graphics.PathParser.createPathFromPathData(cat.path)
            val pad = 1.5f * density
            val k = (size - pad * 2) / 24f
            cv.save()
            cv.translate(pad, pad)
            cv.scale(k, k)
            cv.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = halo
                style = Paint.Style.STROKE
                strokeWidth = 2.2f * density / k
                strokeJoin = Paint.Join.ROUND
            })
            cv.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cat.color })
            cv.restore()
        }
        return bmp
    }

    /** Βάζει/ενημερώνει τα layers. Μόνο στους δικούς μας χάρτες (πηγή «openmaptiles»)· οι MapTiler έχουν δικά τους. */
    fun apply(style: Style, shown: Set<String>, density: Float, textColor: Int, haloColor: Int, navigating: Boolean) {
        if (style.getSource("openmaptiles") == null) return
        cats.forEach { cat ->
            val id = "moto-poi-" + cat.id
            val img = "moto-poi-ico-" + cat.id
            style.addImage(img, icon(cat, density, haloColor))
            if (style.getLayer(id) == null) {
                val layer = SymbolLayer(id, "openmaptiles").withSourceLayer("poi").withProperties(
                    PropertyFactory.iconImage(img),
                    PropertyFactory.iconSize(Expression.interpolate(Expression.linear(), Expression.zoom(), Expression.stop(14, 0.85f), Expression.stop(17, 1.1f))),
                    PropertyFactory.iconAllowOverlap(false),
                    PropertyFactory.textField(Expression.step(Expression.zoom(), Expression.literal(""), Expression.stop(16, Expression.coalesce(Expression.get("name:el"), Expression.get("name"))))),
                    PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
                    PropertyFactory.textSize(11f),
                    PropertyFactory.textOffset(arrayOf(0f, 1.0f)),
                    PropertyFactory.textAnchor(Property.TEXT_ANCHOR_TOP),
                    PropertyFactory.textOptional(true),
                    PropertyFactory.textMaxWidth(8f),
                    PropertyFactory.textColor(textColor),
                    PropertyFactory.textHaloColor(haloColor),
                    PropertyFactory.textHaloWidth(1.2f),
                )
                // Μόνο οι κλάσεις της κατηγορίας (ένα == ανά κλάση· το match με πίνακα έπιανε όλα τα σημεία).
                layer.setFilter(Expression.any(*cat.classes.map { Expression.eq(Expression.get("class"), Expression.literal(it)) }.toTypedArray()))
                layer.minZoom = cat.minZoom
                val below = LocationComponentConstants.SHADOW_LAYER
                if (style.getLayer(below) != null) style.addLayerBelow(layer, below) else style.addLayer(layer)
            }
            style.getLayer(id)?.setProperties(
                // Και στην πλοήγηση (όπως στο Sygic): πατιούνται για στάση ή νέα διαδρομή.
                PropertyFactory.visibility(if (cat.id in shown) Property.VISIBLE else Property.NONE),
                PropertyFactory.textColor(textColor),
                PropertyFactory.textHaloColor(haloColor),
            )
        }
    }
}
