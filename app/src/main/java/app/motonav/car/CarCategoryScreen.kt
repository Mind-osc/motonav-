package app.motonav.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.lifecycleScope
import app.motonav.geo.Geo
import app.motonav.geo.LatLon
import app.motonav.i18n.tr
import app.motonav.search.Category
import app.motonav.search.OfflineGazetteer
import app.motonav.search.Place
import app.motonav.search.PlaceSearch
import kotlinx.coroutines.launch

/** «Κοντά μου» στο Android Auto: πρώτα η κατηγορία, μετά τα πιο κοντινά. */
class CarCategoryScreen(
    carContext: CarContext,
    private val near: () -> LatLon?,
    private val tomtomKey: String,
    private val onPick: (Place) -> Unit,
) : Screen(carContext) {
    override fun onGetTemplate(): Template {
        val list = ItemList.Builder()
        CATS.take(CarLimits.list(carContext)).forEach { cat ->
            list.addItem(
                Row.Builder().setTitle(cat.label).setBrowsable(true)
                    .setOnClickListener { screenManager.push(Results(carContext, cat)) }
                    .build(),
            )
        }
        return ListTemplate.Builder().setTitle(tr("Κοντά μου")).setHeaderAction(Action.BACK).setSingleList(list.build()).build()
    }

    private inner class Results(carContext: CarContext, private val cat: Category) : Screen(carContext) {
        private var places: List<Place>? = null

        init {
            lifecycleScope.launch {
                val here = near()
                places = if (here == null) emptyList() else {
                    val online = runCatching { PlaceSearch(tomtomKey).category(cat, here, RADIUS) }.getOrDefault(emptyList())
                    online.ifEmpty { runCatching { OfflineGazetteer.category(cat, here, RADIUS) }.getOrDefault(emptyList()) }
                        .sortedBy { Geo.distance(here, it.latLon) }
                        .take(CarLimits.list(carContext))
                }
                invalidate()
            }
        }

        override fun onGetTemplate(): Template {
            val t = ListTemplate.Builder().setTitle(cat.label).setHeaderAction(Action.BACK)
            val list = places ?: return t.setLoading(true).build()
            val here = near()
            val b = ItemList.Builder()
            if (list.isEmpty()) b.setNoItemsMessage(if (here == null) tr("Ψάχνω σήμα GPS…") else tr("Δεν βρέθηκε τίποτα κοντά"))
            list.forEach { p ->
                b.addItem(
                    Row.Builder().setTitle(p.name)
                        .apply {
                            val d = here?.let { CarText.km(Geo.distance(it, p.latLon)) }
                            val text = listOfNotNull(d, p.detail.takeIf { it.isNotBlank() }).joinToString(" · ")
                            if (text.isNotBlank()) addText(text)
                        }
                        .setOnClickListener { onPick(p) }
                        .build(),
                )
            }
            return t.setSingleList(b.build()).build()
        }
    }

    private companion object {
        const val RADIUS = 10_000
        val CATS = listOf(Category.FUEL, Category.CAFE, Category.FOOD, Category.GARAGE, Category.MOTO, Category.LODGING, Category.VIEW, Category.WATER, Category.WASH)
    }
}
