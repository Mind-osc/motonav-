package app.motonav.ui

import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer

/**
 * Γλώσσα στα ονόματα του χάρτη (δρόμοι, πόλεις).
 * Το στυλ του OpenFreeMap γράφει «λατινικά + τοπικό» («IONIAS ΙΩΝΙΑΣ»): διπλός θόρυβος, ειδικά με κλίση 3D.
 * - ελληνικά: το ελληνικό όνομα όπου υπάρχει, αλλιώς το τοπικό (στο εξωτερικό: όπως είναι εκεί)
 * - αγγλικά: το αγγλικό/λατινικό όνομα, αλλιώς το τοπικό
 * - latin = true: αφήνουμε το στυλ όπως είναι (και τα δύο)
 * Αλλάζουμε μόνο layers του στυλ που διαβάζουν ονόματα (όχι τα δικά μας, που δεν έχουν name:latin).
 */
object MapLabels {
    // Ανά στυλ (κύριος χάρτης, σχεδίαση διαδρομής): τα αρχικά expressions, για να γυρίσουμε σε «και τα δύο».
    private val originals = java.util.WeakHashMap<Style, HashMap<String, Expression>>()

    fun apply(style: Style, latin: Boolean, english: Boolean) {
        val original = originals.getOrPut(style) { HashMap() }
        for (layer in style.layers) {
            val sym = layer as? SymbolLayer ?: continue
            val id = sym.id
            val cur = runCatching { sym.textField.expression }.getOrNull()
            val orig = original[id] ?: cur?.takeIf { isNameExpr(it) }?.also { original[id] = it } ?: continue
            val next = when {
                latin -> orig
                english -> Expression.coalesce(
                    Expression.get("name:en"), Expression.get("name_en"), Expression.get("name:latin"), Expression.get("name"),
                )
                else -> Expression.coalesce(Expression.get("name:el"), Expression.get("name:nonlatin"), Expression.get("name"))
            }
            runCatching { sym.setProperties(PropertyFactory.textField(next)) }
        }
    }

    private fun isNameExpr(e: Expression): Boolean {
        val s = e.toString()
        return "name:latin" in s || "name_en" in s || "name_int" in s
    }
}
