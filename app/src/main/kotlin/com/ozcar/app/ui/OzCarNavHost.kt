package com.ozcar.app.ui

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.ozcar.feature.settings.common.SettingsHost
import com.ozcar.feature.settings.favorites.FavoritesRoute
import com.ozcar.feature.settings.picker.AppPickerRoute
import com.ozcar.feature.settings.settings.SettingsRoute
import kotlinx.serialization.Serializable

// مسارات التنقل الآمنة النوع
@Serializable data object HomeRoute

@Serializable data object PickerRoute

@Serializable data object SettingsDest

/** خريطة التنقل على الهاتف: المفضلة ← اختيار تطبيق، المفضلة ← الإعدادات. */
@Composable
fun OzCarNavHost(
    nav: NavHostController,
    host: SettingsHost,
    iconLoader: suspend (String) -> Bitmap?,
    banner: @Composable () -> Unit,
) {
    NavHost(nav, startDestination = HomeRoute) {
        composable<HomeRoute> {
            FavoritesRoute(
                hiltViewModel(),
                iconLoader,
                onAdd = { nav.navigate(PickerRoute) { launchSingleTop = true } },
                onOpenSettings = { nav.navigate(SettingsDest) { launchSingleTop = true } },
                banner = banner,
            )
        }
        composable<PickerRoute> { AppPickerRoute(hiltViewModel(), iconLoader, onBack = { nav.popBackStack() }) }
        composable<SettingsDest> { SettingsRoute(hiltViewModel(), host, onBack = { nav.popBackStack() }) }
    }
}
