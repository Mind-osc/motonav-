package app.motonav.safety

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Ανίχνευση πιθανής πτώσης (κλειστό από προεπιλογή):
 *  1. κινιόσουν (≥ [MOVING_KMH] στα τελευταία 30″),
 *  2. απότομο χτύπημα: επιτάχυνση ≥ [IMPACT_G] (το κινητό στη βάση δέχεται κραδασμούς ~1–3 g),
 *  3. μετά ακινησία: ταχύτητα < [STILL_KMH] για [STILL_MS].
 * Τότε [alarm] = true → η οθόνη δείχνει αντίστροφη μέτρηση· αν δεν την ακυρώσεις, στέλνεται SMS.
 * Καθαρή λογική (χωρίς Android), για να ελέγχεται με τεστ.
 */
class FallLogic(
    private val impactG: Double = IMPACT_G,
    private val movingKmh: Double = MOVING_KMH,
    private val stillKmh: Double = STILL_KMH,
    private val stillMs: Long = STILL_MS,
) {
    private var lastMovingAt = Long.MIN_VALUE
    private var impactAt = Long.MIN_VALUE
    private var stillSince = Long.MIN_VALUE

    /** Επιστρέφει true τη στιγμή που πρέπει να σημάνει συναγερμός. */
    fun onSpeed(t: Long, kmh: Double): Boolean {
        if (kmh >= movingKmh) { lastMovingAt = t; stillSince = Long.MIN_VALUE }
        if (impactAt == Long.MIN_VALUE) return false
        if (t - impactAt > 60_000) { impactAt = Long.MIN_VALUE; return false } // πέρασε 1′: δεν ήταν πτώση
        if (kmh < stillKmh) {
            if (stillSince == Long.MIN_VALUE) stillSince = t
            if (t - stillSince >= stillMs) { impactAt = Long.MIN_VALUE; stillSince = Long.MIN_VALUE; return true }
        } else if (kmh >= movingKmh) {
            impactAt = Long.MIN_VALUE // συνεχίζεις να κινείσαι: απλώς λακκούβα
        }
        return false
    }

    fun onAccelG(t: Long, g: Double) {
        if (g >= impactG && lastMovingAt != Long.MIN_VALUE && t - lastMovingAt <= 30_000) {
            impactAt = t
            stillSince = Long.MIN_VALUE
        }
    }

    companion object {
        const val IMPACT_G = 4.0
        const val MOVING_KMH = 20.0
        const val STILL_KMH = 3.0
        const val STILL_MS = 15_000L
    }
}

/** Το κοινό σημείο: οι αισθητήρες στέλνουν εδώ, η οθόνη διαβάζει το [alarm]. */
object FallDetector {
    var enabled = false
    private val logic = FallLogic()

    /** true: δείξε την αντίστροφη μέτρηση. */
    var alarm by mutableStateOf(false)

    fun onAccel(t: Long, xyz: FloatArray) {
        if (!enabled || alarm) return
        val g = kotlin.math.sqrt((xyz[0] * xyz[0] + xyz[1] * xyz[1] + xyz[2] * xyz[2]).toDouble()) / 9.81
        logic.onAccelG(t, g)
    }

    fun onSpeed(t: Long, kmh: Double) {
        if (!enabled || alarm) return
        if (logic.onSpeed(t, kmh)) alarm = true
    }

    /** Δοκιμή από τις ρυθμίσεις: δείχνει την αντίστροφη μέτρηση χωρίς να στείλει SMS. */
    var testMode by mutableStateOf(false)
    fun test() { testMode = true; alarm = true }

    /** Τελευταία θέση (για το SMS). */
    @Volatile var lastLat = Double.NaN
    @Volatile var lastLon = Double.NaN
    @Volatile var lastAcc = 0f
}

/** Ρυθμίσεις: ανοιχτό/κλειστό και έως 2 τηλέφωνα. Μένουν μόνο στο κινητό. */
object FallPrefs {
    private fun p(c: android.content.Context) = c.applicationContext.getSharedPreferences("fall_alert", android.content.Context.MODE_PRIVATE)
    fun enabled(c: android.content.Context) = p(c).getBoolean("on", false)
    fun phones(c: android.content.Context): List<String> = (p(c).getString("phones", "") ?: "").split(";").map { it.trim() }.filter { it.isNotEmpty() }
    fun set(c: android.content.Context, on: Boolean, phones: List<String>) {
        p(c).edit().putBoolean("on", on).putString("phones", phones.joinToString(";")).apply()
        FallDetector.enabled = on && phones.isNotEmpty()
    }
    fun init(c: android.content.Context) { FallDetector.enabled = enabled(c) && phones(c).isNotEmpty() }
}

/** Στέλνει SMS με τη θέση. Επιστρέφει σε πόσους στάλθηκε. */
object FallSms {
    fun send(c: android.content.Context): Int {
        val phones = FallPrefs.phones(c)
        if (phones.isEmpty()) return 0
        val lat = FallDetector.lastLat
        val lon = FallDetector.lastLon
        val where = if (lat.isNaN()) app.motonav.i18n.tr("θέση άγνωστη")
            else "https://maps.google.com/?q=%.6f,%.6f (±%d m)".format(java.util.Locale.US, lat, lon, FallDetector.lastAcc.toInt())
        val time = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date())
        val text = app.motonav.i18n.trf("Streetwolf: πιθανή πτώση με μηχανή στις {0}. Δεν απάντησα. Θέση: {1}", time, where)
        val sms = if (android.os.Build.VERSION.SDK_INT >= 31) c.getSystemService(android.telephony.SmsManager::class.java)
            else @Suppress("DEPRECATION") android.telephony.SmsManager.getDefault()
        var n = 0
        for (ph in phones) {
            runCatching { sms.sendMultipartTextMessage(ph, null, sms.divideMessage(text), null, null); n++ }
        }
        return n
    }
}
