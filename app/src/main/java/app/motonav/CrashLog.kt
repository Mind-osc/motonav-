package app.motonav

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Καταγραφή σφαλμάτων για διάγνωση. Δεν στέλνει τίποτα μόνο του.
 * - Σφάλμα Kotlin/Java: γράφει το stack trace στο files/crash.txt πριν κλείσει η εφαρμογή.
 * - Σφάλμα μέσα στον χάρτη (native) ή «δεν αποκρίνεται» (ANR): το Android 11+ μας λέει στο επόμενο άνοιγμα γιατί έκλεισε.
 * Στο επόμενο άνοιγμα η εφαρμογή δείχνει το κείμενο με «Αντιγραφή» / «Αποστολή».
 */
object CrashLog {
    private const val FILE = "crash.txt"
    private const val PREFS = "crashlog"

    /** Το κείμενο να δείξουμε (null = τίποτα). */
    var pending: String? = null
        private set

    /** Τελευταία γεγονότα (π.χ. «γύρισμα σε πλάγιο»), μπαίνουν στην αναφορά. */
    private val trail = ArrayDeque<String>()

    @Synchronized
    fun note(event: String) {
        val t = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
        trail.addLast("$t $event")
        while (trail.size > 30) trail.removeFirst()
        // Και σε αρχείο: αν κρασάρει ο χάρτης (native), η μνήμη χάνεται, το αρχείο μένει.
        dir?.let { d -> runCatching { File(d, TRAIL).writeText(trailText()) } }
    }

    private const val TRAIL = "crash-trail.txt"
    private var dir: File? = null

    @Synchronized
    private fun trailText(): String = trail.joinToString("\n")

    fun install(ctx: Context) {
        val app = ctx.applicationContext
        dir = app.filesDir
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            runCatching {
                val sw = java.io.StringWriter()
                e.printStackTrace(java.io.PrintWriter(sw))
                File(app.filesDir, FILE).writeText(
                    header(app) +
                        "Τύπος: σφάλμα Java/Kotlin (νήμα ${thread.name})\n\n" +
                        sw.toString().take(12_000) +
                        "\n\nΤελευταία γεγονότα:\n" + trailText(),
                )
            }
            previous?.uncaughtException(thread, e)
        }
        runCatching { load(app) }
    }

    private fun header(ctx: Context): String {
        val ver = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull()
        val t = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        return "Streetwolf $ver · ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\nΏρα: $t\n"
    }

    private fun load(ctx: Context) {
        val f = File(ctx.filesDir, FILE)
        val parts = mutableListOf<String>()
        if (f.exists()) {
            parts += f.readText()
            f.delete()
        }
        // Android 11+: γιατί έκλεισε η προηγούμενη φορά (πιάνει και σφάλματα του χάρτη και κολλήματα).
        if (Build.VERSION.SDK_INT >= 30) {
            val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val seen = prefs.getLong("lastExit", 0L)
            val am = ctx.getSystemService(ActivityManager::class.java)
            val exits = runCatching { am.getHistoricalProcessExitReasons(null, 0, 5) }.getOrNull().orEmpty()
            val newest = exits.maxOfOrNull { it.timestamp } ?: 0L
            if (seen == 0L) {
                // Πρώτη φορά με αυτή τη λειτουργία: δεν δείχνουμε παλιά κλεισίματα.
                prefs.edit().putLong("lastExit", newest).apply()
            } else {
                exits.filter { it.timestamp > seen }
                    .filter { it.reason == ApplicationExitInfo.REASON_CRASH_NATIVE || it.reason == ApplicationExitInfo.REASON_ANR || (it.reason == ApplicationExitInfo.REASON_CRASH && parts.isEmpty()) }
                    .sortedByDescending { it.timestamp }
                    .take(1)
                    .forEach { parts += describe(ctx, it) }
                if (newest > seen) prefs.edit().putLong("lastExit", newest).apply()
            }
        }
        val oldTrail = File(ctx.filesDir, TRAIL)
        if (parts.isNotEmpty() && oldTrail.exists() && parts.none { it.contains("Τελευταία γεγονότα") }) {
            parts += "Τελευταία γεγονότα:\n" + oldTrail.readText()
        }
        oldTrail.delete()
        pending = parts.takeIf { it.isNotEmpty() }?.joinToString("\n\n— — —\n\n")
    }

    @androidx.annotation.RequiresApi(30)
    private fun describe(ctx: Context, e: ApplicationExitInfo): String {
        val kind = when (e.reason) {
            ApplicationExitInfo.REASON_CRASH_NATIVE -> "σφάλμα μέσα στον χάρτη (native)"
            ApplicationExitInfo.REASON_ANR -> "δεν αποκρινόταν (ANR)"
            ApplicationExitInfo.REASON_CRASH -> "σφάλμα Java/Kotlin"
            else -> "κωδικός ${e.reason}"
        }
        val t = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(e.timestamp))
        val sb = StringBuilder(header(ctx))
        sb.append("Έκλεισε: $t\nΤύπος: $kind\nΠεριγραφή: ${e.description}\nΜνήμη: ${e.pss / 1024} MB\n")
        // Για ANR το Android δίνει κείμενο με όλα τα νήματα· κρατάμε την αρχή (το κύριο νήμα).
        if (e.reason == ApplicationExitInfo.REASON_ANR) {
            runCatching {
                e.traceInputStream?.bufferedReader()?.use { r -> sb.append("\n").append(r.readText().take(10_000)) }
            }
        }
        // Για native δίνει tombstone (δυαδικό)· βγάζουμε τα αναγνώσιμα κομμάτια (ονόματα συναρτήσεων/βιβλιοθηκών).
        if (e.reason == ApplicationExitInfo.REASON_CRASH_NATIVE) {
            runCatching {
                val bytes = e.traceInputStream?.use { it.readBytes() } ?: return@runCatching
                val strings = Regex("[\\x20-\\x7E]{6,}").findAll(String(bytes, Charsets.ISO_8859_1))
                    .map { it.value }
                    .filter { it.contains(".so") || it.contains("::") || it.contains("SIG") || it.contains("Abort") || it.contains("mbgl") || it.contains("maplibre") }
                    .distinct().take(60).joinToString("\n")
                sb.append("\n").append(strings.take(8_000))
            }
        }
        return sb.toString()
    }

    fun clear() { pending = null }
}
