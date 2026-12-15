package com.ozcar.feature.settings

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import com.github.takahirom.roborazzi.captureRoboImage
import com.ozcar.core.domain.model.AppSettings
import com.ozcar.core.domain.model.InstalledApp
import com.ozcar.core.domain.model.RootState
import com.ozcar.core.domain.model.SyncErrorKind
import com.ozcar.designsystem.theme.OzTheme
import com.ozcar.feature.settings.common.SettingsHost
import com.ozcar.feature.settings.favorites.FavoriteItem
import com.ozcar.feature.settings.favorites.FavoritesScreen
import com.ozcar.feature.settings.favorites.FavoritesUiState
import com.ozcar.feature.settings.picker.AppPickerScreen
import com.ozcar.feature.settings.picker.PickerItem
import com.ozcar.feature.settings.picker.PickerUiState
import com.ozcar.feature.settings.settings.SettingsScreen
import com.ozcar.feature.settings.settings.SettingsUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// لقطات مرجعية: عربي/إنجليزي × فاتح/أسود خالص/أسود ناعم، وخط 200%، وجهاز لوحي
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private object NoHost : SettingsHost {
        override suspend fun connectDrive() = false
        override fun shareApp() = Unit
        override fun contact(crashLog: String?) = Unit
        override fun openMoreApps() = Unit
        override fun openPrivacyPolicy() = Unit
        override fun openLicenses() = Unit
        override fun openAdPrivacyOptions() = Unit
        override suspend fun showRewardedAd() = false
        override suspend fun requestMicPermission() = false
        override fun hasMicPermission() = false
        override val versionName = "1.0.0"
    }

    private val favorites = FavoritesUiState.Ready(
        listOf(
            FavoriteItem("1", "com.maps", "خرائط Google"),
            FavoriteItem("2", "com.music", "Spotify"),
            FavoriteItem("3", "com.gone", null),
        ),
        RootState.DENIED,
    )

    private fun shot(name: String, dark: Boolean = false, soft: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent {
            // مانيفست اختبار المكتبة بلا supportsRtl، فنفرض الاتجاه كما في التطبيق الحقيقي
            val rtl = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language == "ar"
            val dir = if (rtl) androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides dir) {
                OzTheme(dark = dark, softBlack = soft, reducedMotion = true) { content() }
            }
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onRoot() = onNode(androidx.compose.ui.test.isRoot())

    @Composable private fun home(state: FavoritesUiState) = FavoritesScreen(state, SnackbarHostState(), { null }, {}, {}, {}, {})

    @Composable private fun settings() = SettingsScreen(
        SettingsUiState(
            AppSettings(syncEnabled = true, lastSyncAt = 0),
            com.ozcar.core.domain.model.AppState(syncError = SyncErrorKind.AUTH_REVOKED),
            RootState.GRANTED,
            now = 120_000,
        ),
        NoHost,
        {},
        { "" },
        {},
    )

    @Test
    @Config(qualifiers = "+ar-ldrtl")
    fun home_ar_light() = shot("home_ar_light") { home(favorites) }

    @Test
    @Config(qualifiers = "+ar-ldrtl")
    fun home_ar_pureBlack() = shot("home_ar_pureBlack", dark = true) { home(favorites) }

    @Test
    @Config(qualifiers = "+ar-ldrtl")
    fun home_ar_softBlack() = shot("home_ar_softBlack", dark = true, soft = true) { home(favorites) }

    @Test
    @Config(qualifiers = "+en")
    fun home_en_light() = shot("home_en_light") { home(favorites) }

    @Test
    @Config(qualifiers = "+ar-ldrtl")
    fun home_empty_ar() = shot("home_empty_ar") { home(FavoritesUiState.Ready(emptyList(), RootState.GRANTED)) }

    @Test
    @Config(qualifiers = "+ar-ldrtl")
    fun home_error_ar_dark() = shot("home_error_ar_dark", dark = true) { home(FavoritesUiState.Error) }

    @Test
    @Config(qualifiers = "+ar-ldrtl")
    fun settings_ar_light() = shot("settings_ar_light") { settings() }

    @Test
    @Config(qualifiers = "+en")
    fun settings_en_pureBlack() = shot("settings_en_pureBlack", dark = true) { settings() }

    @Test
    @Config(qualifiers = "+ar-ldrtl", fontScale = 2.0f)
    fun settings_ar_font200() = shot("settings_ar_font200") { settings() }

    @Test
    @Config(qualifiers = "+ar-ldrtl-w1280dp-h800dp-land-mdpi")
    fun settings_ar_tablet() = shot("settings_ar_tablet") { settings() }

    @Test
    @Config(qualifiers = "+en")
    fun picker_en_light() = shot("picker_en_light") {
        AppPickerScreen(
            PickerUiState(
                "ma",
                loading = false,
                items = listOf(PickerItem(InstalledApp("com.maps", "Maps"), true), PickerItem(InstalledApp("com.mail", "Mail"), false)),
            ),
            { null },
            {},
            {},
        )
    }
}
