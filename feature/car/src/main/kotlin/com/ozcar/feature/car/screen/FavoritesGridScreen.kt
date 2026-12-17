package com.ozcar.feature.car.screen

import android.graphics.Bitmap
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Template
import androidx.lifecycle.lifecycleScope
import com.ozcar.core.domain.usecase.FavoriteEntry
import com.ozcar.designsystem.R as DsR
import com.ozcar.feature.car.CarDependencies
import com.ozcar.feature.car.R
import com.ozcar.feature.car.stream.StreamController
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * شاشة السيارة الرئيسية: شبكة أيقونات التطبيقات المفضلة بالترتيب الذي اختاره المستخدم.
 * تتبع الوضع النهاري/الليلي لـ Android Auto تلقائيًا (القوالب الرسمية). الشريط العلوي: إعدادات سريعة.
 */
class FavoritesGridScreen(carContext: CarContext, private val deps: CarDependencies, private val controller: StreamController) : Screen(carContext) {
    private var entries: List<FavoriteEntry>? = null
    private val icons = HashMap<String, Bitmap>()

    init {
        lifecycleScope.launch {
            deps.observeFavorites().collectLatest { list ->
                entries = list.filter { it.label != null }
                invalidate()
                list.forEach { e ->
                    if (e.favorite.packageName !in icons) {
                        deps.icons.load(e.favorite.packageName)?.let { icons[e.favorite.packageName] = it }
                    }
                }
                invalidate()
            }
        }
    }

    override fun onGetTemplate(): Template {
        val actions = ActionStrip.Builder()
            .addAction(
                carContext.iconAction(DsR.drawable.ic_tune, R.string.car_quick_settings) {
                    screenManager.push(QuickSettingsScreen(carContext, deps, controller))
                },
            )
            .build()
        val list = entries
        if (list == null) {
            return GridTemplate.Builder().setHeader(header()).setLoading(true).setActionStrip(actions).build()
        }
        if (list.isEmpty()) {
            return MessageTemplate.Builder(carContext.getString(R.string.car_empty_message))
                .setTitle(carContext.getString(R.string.car_empty_title))
                .setIcon(carContext.icon(DsR.drawable.ic_apps))
                .setActionStrip(actions)
                .build()
        }
        val limit = carContext.getCarService(ConstraintManager::class.java)
            .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_GRID)
        val overflow = list.size > limit
        val visible = if (overflow) list.take(limit - 1) else list
        val items = ItemList.Builder()
        visible.forEach { e -> items.addItem(gridItem(e)) }
        if (overflow) {
            items.addItem(
                GridItem.Builder()
                    .setTitle(carContext.getString(R.string.car_all_apps))
                    .setImage(carContext.icon(DsR.drawable.ic_apps))
                    .setOnClickListener { screenManager.push(AllFavoritesScreen(carContext, list, ::openApp)) }
                    .build(),
            )
        }
        return GridTemplate.Builder()
            .setHeader(header())
            .setSingleList(items.build())
            .setActionStrip(actions)
            .build()
    }

    private fun header() = Header.Builder().setTitle(carContext.getString(R.string.car_favorites_title)).build()

    private fun gridItem(e: FavoriteEntry): GridItem {
        val pkg = e.favorite.packageName
        val bitmap = icons[pkg]
        val builder = GridItem.Builder().setTitle(e.label.orEmpty()).setOnClickListener { openApp(pkg) }
        return if (bitmap != null) builder.setImage(bitmapIcon(bitmap), GridItem.IMAGE_TYPE_LARGE).build() else builder.setLoading(true).build()
    }

    private fun openApp(packageName: String) {
        deps.crashLog.recordScreen("car:stream")
        controller.open(packageName)
        screenManager.push(StreamScreen(carContext, deps, controller))
    }
}
