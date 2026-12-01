package app.motonav.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import app.motonav.i18n.tr

/**
 * «Κέρασέ με έναν καφέ»: ανοίγει τη σελίδα δωρεάς (PayPal.me / Buy Me a Coffee / Revolut κ.λπ.).
 * Ο σύνδεσμος ορίζεται εδώ· αν είναι κενός, το κουμπί δεν φαίνεται.
 */
object Donate {
    const val URL = "https://paypal.me/STAVROSMALAGARDIS"
    const val EMAIL = "eftouxi@gmail.com"
}

/** «Στείλε μου e-mail»: ανοίγει την εφαρμογή e-mail με τη διεύθυνση και θέμα με την έκδοση (για ιδέες και προβλήματα). */
@Composable
fun EmailButton(modifier: Modifier = Modifier.fillMaxWidth()) {
    val context = LocalContext.current
    TextChoice(
        tr("✉  Στείλε μου e-mail"),
        selected = false,
        onClick = {
            val ver = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
            val body = "\n\n—\nStreetwolf $ver · ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} · Android ${android.os.Build.VERSION.RELEASE}"
            val i = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
                .putExtra(Intent.EXTRA_EMAIL, arrayOf(Donate.EMAIL))
                .putExtra(Intent.EXTRA_SUBJECT, "Streetwolf $ver")
                .putExtra(Intent.EXTRA_TEXT, body)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(i) }.onFailure {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("mailto:${Donate.EMAIL}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
        },
        modifier = modifier,
    )
}

@Composable
fun DonateButton(modifier: Modifier = Modifier.fillMaxWidth()) {
    if (Donate.URL.isBlank()) return
    val context = LocalContext.current
    TextChoice(
        tr("☕  Κέρασέ με έναν καφέ"),
        selected = false,
        onClick = {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Donate.URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        },
        modifier = modifier,
    )
}
