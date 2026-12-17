package com.ozcar.feature.settings.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ozcar.core.domain.model.AccessMode
import com.ozcar.core.domain.model.AppLanguage
import com.ozcar.core.domain.model.AppSettings
import com.ozcar.core.domain.model.AppState
import com.ozcar.core.domain.model.DarkStyle
import com.ozcar.core.domain.model.InputMethod
import com.ozcar.core.domain.model.RootState
import com.ozcar.core.domain.model.ThemeMode
import com.ozcar.core.domain.policy.AdPolicy
import com.ozcar.core.domain.repository.AppStateRepository
import com.ozcar.core.domain.repository.CrashLogRepository
import com.ozcar.core.domain.repository.FavoritesRepository
import com.ozcar.core.domain.repository.RootGateway
import com.ozcar.core.domain.repository.SettingsRepository
import com.ozcar.core.domain.repository.SyncRepository
import com.ozcar.core.domain.result.Outcome
import com.ozcar.core.domain.time.Clock
import com.ozcar.core.domain.usecase.UpdateSyncedSettingsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** نتيجة إجراء لمرة واحدة يُعرض أسفل زره. */
enum class ActionResult { NONE, RUNNING, DONE, FAILED }

/** حالات مؤقتة لا تُحفظ (نتائج الأزرار). */
data class SettingsTransient(
    val aaDev: ActionResult = ActionResult.NONE,
    val battery: ActionResult = ActionResult.NONE,
    val syncing: Boolean = false,
    val rewardUnavailable: Boolean = false,
    val cleared: Boolean = false,
)

/** حالة شاشة الإعدادات كاملة. */
data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val appState: AppState = AppState(),
    val rootState: RootState = RootState.UNKNOWN,
    val accessMode: AccessMode? = null,
    val transient: SettingsTransient = SettingsTransient(),
    val now: Long = 0L,
) {
    val adFree: Boolean get() = appState.adFreeUntil > now

    /** وسم اللغة الفعلي للتنسيق: المختارة أو لغة الهاتف. */
    val languageTag: String
        get() = settings.language.tag.ifEmpty { if (java.util.Locale.getDefault().language == "ar") "ar" else "en" }
}

sealed interface SettingsEvent {
    data class Language(val value: AppLanguage) : SettingsEvent
    data class Theme(val value: ThemeMode) : SettingsEvent
    data class Dark(val value: DarkStyle) : SettingsEvent
    data class ToggleInput(val method: InputMethod) : SettingsEvent
    data class DebugOverlay(val enabled: Boolean, val packageName: String) : SettingsEvent
    data object GrantRoot : SettingsEvent
    data object EnableAndroidAutoDev : SettingsEvent
    data class ExemptBattery(val packageName: String) : SettingsEvent
    data class SyncEnabled(val enabled: Boolean) : SettingsEvent
    data object SyncNow : SettingsEvent
    data object RewardEarned : SettingsEvent
    data object RewardUnavailable : SettingsEvent
    data class ClearData(val includeDrive: Boolean) : SettingsEvent
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepo: SettingsRepository,
    private val appStateRepo: AppStateRepository,
    private val favorites: FavoritesRepository,
    private val root: RootGateway,
    private val sync: SyncRepository,
    private val crashLog: CrashLogRepository,
    private val updateSettings: UpdateSyncedSettingsUseCase,
    private val clock: Clock,
) : ViewModel() {

    private val transient = MutableStateFlow(SettingsTransient())

    val state: StateFlow<SettingsUiState> =
        combine(settingsRepo.settings, appStateRepo.state, root.state, root.mode, transient) { s, a, r, m, t ->
            SettingsUiState(s, a, r, m, t, clock.nowUtcMillis())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), SettingsUiState())

    fun onEvent(event: SettingsEvent) {
        viewModelScope.launch { handle(event) }
    }

    /** نص سجل الأعطال (بيانات تقنية فقط) لإرفاقه برسالة التواصل إن وافق المستخدم. */
    suspend fun crashLogText(): String = crashLog.asText()

    // كل حدث يُعالج في دالة واحدة؛ تغييرات الإعدادات المتزامنة تجدول مزامنة مؤجلة
    @Suppress("CyclomaticComplexMethod")
    private suspend fun handle(event: SettingsEvent) {
        when (event) {
            is SettingsEvent.Language -> synced(updateSettings.language(event.value))

            is SettingsEvent.Theme -> synced(updateSettings.theme(event.value))

            is SettingsEvent.Dark -> synced(updateSettings.darkStyle(event.value))

            is SettingsEvent.ToggleInput -> synced(updateSettings.toggleInput(event.method))

            is SettingsEvent.DebugOverlay -> {
                // طبقة التصحيح تحتاج إذن الرسم فوق التطبيقات، نمنحه عبر root
                if (event.enabled) root.grantOverlayPermission(event.packageName)
                settingsRepo.update { it.copy(debugOverlay = event.enabled) }
            }

            SettingsEvent.GrantRoot -> root.ensureRunning()

            SettingsEvent.EnableAndroidAutoDev -> runAction({ copy(aaDev = it) }) { root.enableAndroidAutoDeveloperSettings() }

            is SettingsEvent.ExemptBattery -> runAction({ copy(battery = it) }) { root.exemptFromBatteryOptimization(event.packageName) }

            is SettingsEvent.SyncEnabled -> {
                settingsRepo.update { it.copy(syncEnabled = event.enabled) }
                if (event.enabled) syncNow() else appStateRepo.update { it.copy(syncError = null) }
            }

            SettingsEvent.SyncNow -> syncNow()

            SettingsEvent.RewardEarned -> {
                val until = clock.nowUtcMillis() + AdPolicy.REWARD_AD_FREE_MS
                appStateRepo.update { it.copy(adFreeUntil = until) }
                transient.update { it.copy(rewardUnavailable = false) }
            }

            SettingsEvent.RewardUnavailable -> transient.update { it.copy(rewardUnavailable = true) }

            is SettingsEvent.ClearData -> clearData(event.includeDrive)
        }
    }

    private fun synced(result: Outcome<Unit>) {
        if (result is Outcome.Success && state.value.settings.syncEnabled) sync.scheduleDebounced()
    }

    private suspend fun runAction(set: SettingsTransient.(ActionResult) -> SettingsTransient, block: suspend () -> Outcome<Unit>) {
        transient.update { it.set(ActionResult.RUNNING) }
        val result = if (block() is Outcome.Success) ActionResult.DONE else ActionResult.FAILED
        transient.update { it.set(result) }
    }

    private suspend fun syncNow() {
        transient.update { it.copy(syncing = true) }
        sync.syncNow()
        transient.update { it.copy(syncing = false) }
    }

    // المسح: من Drive أولًا (إن طُلب) ثم محليًا، حتى لا تعود البيانات بالمزامنة
    private suspend fun clearData(includeDrive: Boolean) {
        if (includeDrive) sync.deleteRemote()
        favorites.clear()
        settingsRepo.clear()
        crashLog.clear()
        appStateRepo.update { it.copy(syncError = null) }
        transient.update { it.copy(cleared = true) }
    }

    private companion object {
        const val STOP_TIMEOUT = 5_000L
    }
}
