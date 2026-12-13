package app.motonav.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.Row
import androidx.car.app.model.SearchTemplate
import androidx.car.app.model.Template
import androidx.lifecycle.lifecycleScope
import app.motonav.geo.Geo
import app.motonav.geo.LatLon
import app.motonav.i18n.tr
import app.motonav.search.OfflineGazetteer
import app.motonav.search.Place
import app.motonav.search.PlaceSearch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Αναζήτηση στο Android Auto: φωνή, και πληκτρολόγιο όταν το αυτοκίνητο είναι σταματημένο. */
class CarSearchScreen(
    carContext: CarContext,
    private val near: () -> LatLon?,
    private val tomtomKey: String,
    private val onPick: (Place) -> Unit,
) : Screen(carContext) {
    private var results: List<Place> = emptyList()
    private var loading = false
    private var job: Job? = null

    private fun run(query: String, thorough: Boolean, wait: Long) {
        job?.cancel()
        if (query.isBlank()) { results = emptyList(); loading = false; invalidate(); return }
        job = lifecycleScope.launch {
            delay(wait)
            loading = true
            invalidate()
            val here = near()
            val online = runCatching { PlaceSearch(tomtomKey).text(query, here, thorough) }.getOrDefault(emptyList())
            results = online.ifEmpty { runCatching { OfflineGazetteer.search(query, here) }.getOrDefault(emptyList()) }.take(CarLimits.list(carContext))
            loading = false
            invalidate()
        }
    }

    override fun onGetTemplate(): Template {
        val list = ItemList.Builder()
        if (!loading && results.isEmpty()) list.setNoItemsMessage(tr("Πες ή γράψε πού πας"))
        val here = near()
        results.forEach { p ->
            list.addItem(
                Row.Builder()
                    .setTitle(p.name)
                    .apply {
                        val d = here?.let { CarText.km(Geo.distance(it, p.latLon)) }
                        val text = listOfNotNull(d, p.detail.takeIf { it.isNotBlank() }).joinToString(" · ")
                        if (text.isNotBlank()) addText(text)
                    }
                    .setOnClickListener { onPick(p) }
                    .build(),
            )
        }
        return SearchTemplate.Builder(object : SearchTemplate.SearchCallback {
            override fun onSearchTextChanged(searchText: String) = run(searchText, thorough = false, wait = 450)
            override fun onSearchSubmitted(searchText: String) = run(searchText, thorough = true, wait = 0)
        })
            .setHeaderAction(Action.BACK)
            .setSearchHint(tr("Πού πάμε;"))
            .setShowKeyboardByDefault(false)
            .setLoading(loading)
            .apply { if (!loading) setItemList(list.build()) }
            .build()
    }
}
