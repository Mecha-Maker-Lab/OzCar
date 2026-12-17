package com.ozcar.feature.settings

import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import com.ozcar.core.domain.model.AppLanguage
import com.ozcar.core.domain.model.FavoriteApp
import com.ozcar.core.domain.model.InputMethod
import com.ozcar.core.domain.model.InstalledApp
import com.ozcar.core.domain.model.SyncErrorKind
import com.ozcar.core.domain.policy.AdPolicy
import com.ozcar.core.domain.policy.FavoritesPolicy
import com.ozcar.core.domain.result.AppError
import com.ozcar.core.domain.result.Outcome
import com.ozcar.core.domain.time.Clock
import com.ozcar.core.domain.usecase.AddFavoriteUseCase
import com.ozcar.core.domain.usecase.MoveFavoriteUseCase
import com.ozcar.core.domain.usecase.ObserveFavoritesUseCase
import com.ozcar.core.domain.usecase.RemoveFavoriteUseCase
import com.ozcar.core.domain.usecase.RestoreFavoriteUseCase
import com.ozcar.core.domain.usecase.SearchInstalledAppsUseCase
import com.ozcar.core.domain.usecase.UpdateSyncedSettingsUseCase
import com.ozcar.feature.settings.favorites.FavoritesEffect
import com.ozcar.feature.settings.favorites.FavoritesEvent
import com.ozcar.feature.settings.favorites.FavoritesUiState
import com.ozcar.feature.settings.favorites.FavoritesViewModel
import com.ozcar.feature.settings.picker.AppPickerViewModel
import com.ozcar.feature.settings.picker.PickerEvent
import com.ozcar.feature.settings.settings.ActionResult
import com.ozcar.feature.settings.settings.SettingsEvent
import com.ozcar.feature.settings.settings.SettingsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelsTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val clock = Clock { 1_000L }
    private val apps = listOf(InstalledApp("com.maps", "خرائط"), InstalledApp("com.music", "Music"))

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    // --- المفضلة ---
    private fun favoritesVm(repo: FakeFavoritesRepo, root: FakeRootGateway = FakeRootGateway(), sync: FakeSync = FakeSync()): FavoritesViewModel {
        val installed = FakeInstalledRepo(apps)
        return FavoritesViewModel(
            ObserveFavoritesUseCase(repo, installed),
            root,
            MoveFavoriteUseCase(repo, clock),
            RemoveFavoriteUseCase(repo, clock),
            RestoreFavoriteUseCase(repo, clock),
            sync,
        )
    }

    @Test fun `favorites ready with labels, remove emits undo effect, undo restores`() = runTest(dispatcher) {
        val repo = FakeFavoritesRepo(listOf(FavoriteApp("a", "com.maps", 0, 0), FavoriteApp("b", "com.music", 1, 0)))
        val sync = FakeSync()
        val vm = favoritesVm(repo, sync = sync)
        backgroundScope.launch { vm.state.collect {} }
        val ready = vm.state.value as FavoritesUiState.Ready
        assertThat(ready.items.map { it.label }).containsExactly("خرائط", "Music").inOrder()

        val effects = mutableListOf<FavoritesEffect>()
        backgroundScope.launch { vm.effect.collect { effects += it } }
        vm.onEvent(FavoritesEvent.Remove("a"))
        assertThat((vm.state.value as FavoritesUiState.Ready).items.map { it.id }).containsExactly("b")
        assertThat(effects).containsExactly(FavoritesEffect.Removed("خرائط"))
        vm.onEvent(FavoritesEvent.Undo)
        assertThat((vm.state.value as FavoritesUiState.Ready).items.map { it.id }).containsExactly("a", "b").inOrder()
        vm.onEvent(FavoritesEvent.Move(1, 0))
        assertThat((vm.state.value as FavoritesUiState.Ready).items.map { it.id }).containsExactly("b", "a").inOrder()
        assertThat(sync.scheduled).isEqualTo(3)
    }

    // --- اختيار التطبيقات ---
    @Test fun `picker searches with saved query and marks added`() = runTest(dispatcher) {
        val repo = FakeFavoritesRepo()
        val installed = FakeInstalledRepo(apps)
        val saved = SavedStateHandle()
        val vm = AppPickerViewModel(
            saved,
            SearchInstalledAppsUseCase(installed),
            AddFavoriteUseCase(repo, installed, FavoritesPolicy(null), clock) { "id1" },
            repo,
            FakeSync(),
        )
        backgroundScope.launch { vm.state.collect {} }
        advanceTimeBy(200)
        assertThat(vm.state.value.items).hasSize(2)
        vm.onEvent(PickerEvent.Query("خرايط"))
        advanceTimeBy(200)
        assertThat(saved.get<String>("query")).isEqualTo("خرايط")
        assertThat(vm.state.value.items.map { it.app.packageName }).containsExactly("com.maps")
        vm.onEvent(PickerEvent.Add("com.maps"))
        assertThat(vm.state.value.items.single().added).isTrue()
    }

    // --- الإعدادات ---
    private class SettingsDeps {
        val settings = FakeSettingsRepo()
        val appState = FakeAppStateRepo()
        val favorites = FakeFavoritesRepo(listOf(FavoriteApp("a", "com.maps", 0, 0)))
        val root = FakeRootGateway()
        val sync = FakeSync()
        val crash = FakeCrashLog()
    }

    private fun settingsVm(d: SettingsDeps) = SettingsViewModel(
        d.settings,
        d.appState,
        d.favorites,
        d.root,
        d.sync,
        d.crash,
        UpdateSyncedSettingsUseCase(d.settings, clock),
        clock,
    )

    @Test fun `settings changes, root actions and reward`() = runTest(dispatcher) {
        val d = SettingsDeps()
        val vm = settingsVm(d)
        backgroundScope.launch { vm.state.collect {} }
        vm.onEvent(SettingsEvent.Language(AppLanguage.ENGLISH))
        vm.onEvent(SettingsEvent.ToggleInput(InputMethod.CAR_KEYBOARD))
        assertThat(vm.state.value.settings.language).isEqualTo(AppLanguage.ENGLISH)
        assertThat(vm.state.value.settings.inputMethods).containsExactly(InputMethod.CAR_KEYBOARD)
        assertThat(vm.state.value.languageTag).isEqualTo("en")

        vm.onEvent(SettingsEvent.GrantRoot)
        d.root.aaDev = Outcome.Failure(AppError.Unexpected("no keys"))
        vm.onEvent(SettingsEvent.EnableAndroidAutoDev)
        vm.onEvent(SettingsEvent.ExemptBattery("com.ozcar.app.full"))
        vm.onEvent(SettingsEvent.DebugOverlay(true, "com.ozcar.app.full"))
        assertThat(d.root.calls).containsExactly("ensure", "aa", "battery:com.ozcar.app.full", "overlay").inOrder()
        assertThat(vm.state.value.transient.aaDev).isEqualTo(ActionResult.FAILED)
        assertThat(vm.state.value.transient.battery).isEqualTo(ActionResult.DONE)
        assertThat(vm.state.value.settings.debugOverlay).isTrue()

        vm.onEvent(SettingsEvent.RewardEarned)
        assertThat(d.appState.state.value.adFreeUntil).isEqualTo(1_000L + AdPolicy.REWARD_AD_FREE_MS)
        assertThat(vm.state.value.adFree).isTrue()
    }

    @Test fun `sync toggle syncs, disabling clears error, clear data with drive`() = runTest(dispatcher) {
        val d = SettingsDeps()
        val vm = settingsVm(d)
        backgroundScope.launch { vm.state.collect {} }
        vm.onEvent(SettingsEvent.SyncEnabled(true))
        assertThat(d.sync.syncs).isEqualTo(1)
        vm.onEvent(SettingsEvent.Theme(com.ozcar.core.domain.model.ThemeMode.DARK))
        assertThat(d.sync.scheduled).isEqualTo(1)
        d.appState.update { it.copy(syncError = SyncErrorKind.OFFLINE) }
        vm.onEvent(SettingsEvent.SyncEnabled(false))
        assertThat(d.appState.state.value.syncError).isNull()

        vm.onEvent(SettingsEvent.ClearData(includeDrive = true))
        assertThat(d.sync.deletes).isEqualTo(1)
        assertThat(d.favorites.favorites.first()).isEmpty()
        assertThat(d.crash.cleared).isTrue()
        assertThat(vm.state.value.transient.cleared).isTrue()
        assertThat(vm.crashLogText()).isEqualTo("trace")
    }
}
