package com.ozcar.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ozcar.app.crash.CrashGuard
import com.ozcar.core.domain.model.AppSettings
import com.ozcar.core.domain.policy.AdPolicy
import com.ozcar.core.domain.repository.AppStateRepository
import com.ozcar.core.domain.repository.RootGateway
import com.ozcar.core.domain.repository.SettingsRepository
import com.ozcar.core.domain.time.Clock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** حالة الغلاف العام: الإعدادات، الوضع الآمن، وهل تظهر الإعلانات. */
data class MainUiState(val settings: AppSettings, val safeMode: Boolean, val showAds: Boolean)

@HiltViewModel
class MainViewModel @Inject constructor(
    private val settingsRepo: SettingsRepository,
    appState: AppStateRepository,
    crashGuard: CrashGuard,
    adPolicy: AdPolicy,
    clock: Clock,
    private val root: RootGateway,
) : ViewModel() {

    /** null حتى تُقرأ الإعدادات أول مرة (تبقى شاشة البداية ظاهرة حتى ذلك). */
    val state: StateFlow<MainUiState?> =
        combine(settingsRepo.settings, appState.state, crashGuard.safeMode.filterNotNull()) { s, a, safe ->
            MainUiState(s, safe, adPolicy.shouldShowAds(a.sessionCount, a.adFreeUntil, clock.nowUtcMillis(), safe))
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun welcomeDone() {
        viewModelScope.launch { settingsRepo.update { it.copy(welcomeSeen = true) } }
    }

    /** فحص root بصمت عند فتح التطبيق إن كان مُنح سابقًا (لا يطلب نافذة جديدة إن رُفض). */
    fun warmUpRoot() {
        viewModelScope.launch { root.ensureRunning() }
    }
}
