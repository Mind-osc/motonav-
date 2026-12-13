package app.motonav.car

import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Χάρτης στον πίνακα οργάνων: η ίδια πλοήγηση με την κύρια οθόνη (η στροφή πάει εκεί μέσω του Trip). */
class CarClusterScreen(carContext: CarContext) : Screen(carContext) {
    private val renderer = CarMapRenderer(carContext, withOverlay = false)

    init {
        renderer.session = CarBridge.session(carContext, lifecycleScope)
        runCatching { carContext.getCarService(AppManager::class.java).setSurfaceCallback(renderer) }
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                lifecycleScope.launch {
                    while (true) {
                        renderer.update()
                        delay(1000)
                    }
                }
            }

            override fun onDestroy(owner: LifecycleOwner) = renderer.release()
        })
    }

    override fun onGetTemplate(): Template =
        NavigationTemplate.Builder()
            .setActionStrip(ActionStrip.Builder().addAction(Action.Builder().setTitle("Streetwolf").build()).build())
            .build()
}
