package app.motonav.search

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import app.motonav.geo.LatLon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Πλοήγηση από φωτογραφία (όπως στο iGO): το σημείο όπου τραβήχτηκε, από τα στοιχεία EXIF.
 * Το Android κρύβει την τοποθεσία των φωτογραφιών αν δεν έχουμε την άδεια ACCESS_MEDIA_LOCATION
 * και δεν ζητήσουμε το «πρωτότυπο» αρχείο (MediaStore.setRequireOriginal).
 */
object PhotoLocation {
    suspend fun read(context: Context, uri: Uri): LatLon? = withContext(Dispatchers.IO) {
        val candidates = buildList {
            // Από το «Αρχεία»/«Συλλογή» έρχεται συνήθως έγγραφο· το μετατρέπουμε σε URI της MediaStore.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val media = runCatching { MediaStore.getMediaUri(context, uri) }.getOrNull()
                if (media != null) runCatching { add(MediaStore.setRequireOriginal(media)) }
                runCatching { add(MediaStore.setRequireOriginal(uri)) }
            }
            add(uri)
        }
        for (u in candidates) {
            val ll = runCatching {
                context.contentResolver.openInputStream(u)?.use { ExifInterface(it).latLong }
            }.getOrNull()
            if (ll != null && valid(ll[0], ll[1])) return@withContext LatLon(ll[0], ll[1])
        }
        null
    }

    /** Πολλές εφαρμογές γράφουν 0,0 αντί για «χωρίς τοποθεσία». */
    fun valid(lat: Double, lon: Double): Boolean =
        lat in -90.0..90.0 && lon in -180.0..180.0 && !(kotlin.math.abs(lat) < 1e-6 && kotlin.math.abs(lon) < 1e-6)
}
