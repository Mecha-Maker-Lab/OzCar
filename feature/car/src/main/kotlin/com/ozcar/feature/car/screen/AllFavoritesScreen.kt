package com.ozcar.feature.car.screen

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import com.ozcar.core.domain.usecase.FavoriteEntry
import com.ozcar.feature.car.R

/** قائمة كل المفضلة عندما يتجاوز عددها حد الشبكة الذي تسمح به السيارة (المفضلة بلا حد في نسخة full). */
class AllFavoritesScreen(
    carContext: CarContext,
    private val entries: List<FavoriteEntry>,
    private val onOpen: (String) -> Unit,
) : Screen(carContext) {
    override fun onGetTemplate(): Template {
        val items = ItemList.Builder()
        entries.forEach { e ->
            items.addItem(
                Row.Builder().setTitle(e.label.orEmpty()).setOnClickListener {
                    screenManager.pop()
                    onOpen(e.favorite.packageName)
                }.build(),
            )
        }
        return ListTemplate.Builder()
            .setHeader(Header.Builder().setTitle(carContext.getString(R.string.car_all_apps)).setStartHeaderAction(Action.BACK).build())
            .setSingleList(items.build())
            .build()
    }
}
