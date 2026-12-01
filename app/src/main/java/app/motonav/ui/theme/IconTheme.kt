package app.motonav.ui.theme

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.motonav.R

/**
 * Γραμματοσειρά της εφαρμογής: 0 = του κινητού, 1..10 = Inter, Manrope κ.λπ. Τα εικονίδια μένουν πάντα τα εργοστασιακά.
 * Ελληνικά έχουν μόνο Inter και Manrope· οι άλλες εφαρμόζονται μόνο όταν η εφαρμογή είναι στα αγγλικά.
 * (Οι αριθμοί μένουν ίδιοι με τα παλιά θέματα, για να κρατηθεί η επιλογή που είχες.)
 */
object IconTheme {
    class Pack(val name: String, val font: Int?, val fontName: String?, val greek: Boolean, val variable: Boolean = true)

    val packs = listOf(
        Pack("Του κινητού", null, null, true),
        Pack("Premium Duotone", R.font.inter, "Inter", true),
        Pack("Linear Minimal", R.font.manrope, "Manrope", true),
        Pack("Solid Modern", R.font.plus_jakarta_sans, "Plus Jakarta Sans", false),
        Pack("Soft Rounded", R.font.nunito_sans, "Nunito Sans", false),
        Pack("Neo Tech", R.font.space_grotesk, "Space Grotesk", false),
        Pack("Glass Morphic", R.font.outfit, "Outfit", false),
        Pack("Cyberpunk Neon", R.font.rajdhani_semibold, "Rajdhani", false, variable = false),
        Pack("Luxury Titanium", R.font.dm_sans, "DM Sans", false),
        Pack("Adventure Rally", R.font.barlow_condensed_semibold, "Barlow Condensed", false, variable = false),
        Pack("Retro Digital", R.font.ibm_plex_mono_medium, "IBM Plex Mono", false, variable = false),
    )

    var current by mutableIntStateOf(0)
        private set

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("icon_theme", Context.MODE_PRIVATE)
    fun init(c: Context) { current = prefs(c).getInt("theme", 0).coerceIn(0, packs.lastIndex) }
    fun set(c: Context, i: Int) {
        current = i.coerceIn(0, packs.lastIndex)
        prefs(c).edit().putInt("theme", current).apply()
    }

    private val families = HashMap<Int, FontFamily>()

    @OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
    private fun family(res: Int, variable: Boolean): FontFamily = families.getOrPut(res) {
        if (!variable) return@getOrPut FontFamily(Font(res))
        // Μεταβλητή γραμματοσειρά: ίδιο αρχείο, βάρος από τον άξονα wght.
        FontFamily(
            listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold).map { w ->
                Font(res, w, variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)))
            },
        )
    }

    /** Η γραμματοσειρά του θέματος (null = του συστήματος), μόνο αν καλύπτει τη γλώσσα της εφαρμογής. */
    val fontFamily: FontFamily?
        get() {
            val p = packs[current]
            val res = p.font ?: return null
            if (!p.greek && !app.motonav.i18n.Lang.english) return null
            return family(res, p.variable)
        }
}

/** Τα εικονίδια είναι πάντα τα εργοστασιακά· το όνομα κρατιέται μόνο για συμβατότητα. */
@Composable
fun themedIcon(@Suppress("UNUSED_PARAMETER") name: String, classic: ImageVector): ImageVector = classic

@Composable
fun themedIcon(@Suppress("UNUSED_PARAMETER") name: String, classicRes: Int): ImageVector = ImageVector.vectorResource(classicRes)
