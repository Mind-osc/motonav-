package app.motonav.car

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.car.app.CarContext
import androidx.car.app.notification.CarAppExtender
import androidx.car.app.notification.CarPendingIntent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.motonav.R
import app.motonav.i18n.tr
import app.motonav.nav.Phrases
import app.motonav.routing.Maneuver

/**
 * Ειδοποίηση στροφής στην οθόνη του αυτοκινήτου όταν βλέπεις άλλη εφαρμογή (μουσική, τηλέφωνο):
 * βγαίνει μία φορά για κάθε νέα στροφή και ξανά λίγο πριν φτάσεις σε αυτήν.
 */
class CarTurnNotifier(private val car: CarContext) {
    private var lastKey: Any? = null
    private var nearShown = false
    private var shown = false

    init {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = car.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, tr("Στροφές στο αυτοκίνητο"), NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null) })
        }
    }

    fun update(visible: Boolean, next: Maneuver?, distM: Double?) {
        if (visible || next == null || distM == null) { clear(); return }
        if (ContextCompat.checkSelfPermission(car, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED && Build.VERSION.SDK_INT >= 33) return
        val key = next.atMeters
        val newTurn = key != lastKey
        if (newTurn) { lastKey = key; nearShown = false }
        val near = distM < NEAR_M
        val alert = newTurn || (near && !nearShown)
        if (near) nearShown = true
        val title = CarText.km(distM)
        val text = listOfNotNull(Phrases.action(next).replaceFirstChar { it.uppercase() }, Phrases.road(next)).joinToString(" · ")
        val arrow = CarArt.arrow(next.turn, next.exit)
        val open = CarPendingIntent.getCarApp(car, 0, Intent(Intent.ACTION_VIEW).setComponent(ComponentName(car, MotoCarAppService::class.java)), 0)
        val n = NotificationCompat.Builder(car, CHANNEL)
            .setSmallIcon(R.drawable.ic_car_place)
            .setContentTitle(title)
            .setContentText(text)
            .setLargeIcon(arrow)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setOngoing(true)
            .setOnlyAlertOnce(!alert)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .extend(
                CarAppExtender.Builder()
                    .setContentTitle(title)
                    .setContentText(text)
                    .setLargeIcon(arrow)
                    .setSmallIcon(R.drawable.ic_car_place)
                    .setContentIntent(open)
                    .setImportance(if (alert) NotificationManagerCompat.IMPORTANCE_HIGH else NotificationManagerCompat.IMPORTANCE_LOW)
                    .build(),
            )
            .build()
        runCatching { NotificationManagerCompat.from(car).notify(ID, n) }
        shown = true
    }

    fun clear() {
        if (!shown) return
        shown = false
        lastKey = null
        runCatching { NotificationManagerCompat.from(car).cancel(ID) }
    }

    private companion object {
        const val CHANNEL = "car_turns"
        const val ID = 7301
        const val NEAR_M = 300.0
    }
}
