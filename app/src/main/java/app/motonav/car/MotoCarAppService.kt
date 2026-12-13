package app.motonav.car

import android.content.Intent
import androidx.car.app.CarAppService
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SessionInfo
import androidx.car.app.validation.HostValidator
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

/** Είσοδος του Android Auto. Προσωπική χρήση (όχι Play Store): δεχόμαστε όλους τους hosts. */
class MotoCarAppService : CarAppService() {
    override fun createHostValidator(): HostValidator = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR

    override fun onCreateSession(sessionInfo: SessionInfo): Session =
        if (sessionInfo.displayType == SessionInfo.DISPLAY_TYPE_CLUSTER) ClusterSession() else MainSession()

    /** Η κύρια οθόνη του αυτοκινήτου. */
    private class MainSession : Session() {
        private var screen: CarNavScreen? = null

        init {
            lifecycle.addObserver(object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) { CarBridge.carVisible = true }
                override fun onStop(owner: LifecycleOwner) { CarBridge.carVisible = false }
                override fun onDestroy(owner: LifecycleOwner) { CarBridge.carVisible = true }
            })
        }

        override fun onCreateScreen(intent: Intent): Screen =
            CarNavScreen(carContext).also { screen = it; it.handleIntent(intent) }

        override fun onNewIntent(intent: Intent) {
            screen?.handleIntent(intent)
        }
    }

    /** Ο πίνακας οργάνων (όπου το αυτοκίνητο τον δίνει): μόνο ο χάρτης της ίδιας πλοήγησης. */
    private class ClusterSession : Session() {
        override fun onCreateScreen(intent: Intent): Screen = CarClusterScreen(carContext)
    }
}
