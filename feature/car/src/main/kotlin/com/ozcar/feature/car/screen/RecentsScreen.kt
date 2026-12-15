package com.ozcar.feature.car.screen

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.lifecycleScope
import com.ozcar.feature.car.CarDependencies
import com.ozcar.feature.car.R
import com.ozcar.feature.car.stream.StreamController
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** التطبيقات التي فُتحت في هذه الرحلة؛ اختيار أحدها ينقله إلى الشاشة الافتراضية. */
class RecentsScreen(
    carContext: CarContext,
    private val deps: CarDependencies,
    private val controller: StreamController,
) : Screen(carContext) {
    private var labels: Map<String, String> = emptyMap()

    init {
        lifecycleScope.launch {
            labels = deps.observeFavorites().first().associate { it.favorite.packageName to (it.label ?: it.favorite.packageName) }
            invalidate()
        }
    }

    override fun onGetTemplate(): Template {
        val recents = controller.state.value.recents
        val items = ItemList.Builder().setNoItemsMessage(carContext.getString(R.string.car_recents_empty))
        recents.forEach { pkg ->
            items.addItem(
                Row.Builder().setTitle(labels[pkg] ?: pkg).setOnClickListener {
                    controller.open(pkg)
                    screenManager.pop()
                }.build(),
            )
        }
        return ListTemplate.Builder()
            .setHeader(Header.Builder().setTitle(carContext.getString(R.string.car_recents)).setStartHeaderAction(Action.BACK).build())
            .setSingleList(items.build())
            .build()
    }

}
