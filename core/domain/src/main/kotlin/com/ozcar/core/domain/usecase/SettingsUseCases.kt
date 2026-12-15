package com.ozcar.core.domain.usecase

import com.ozcar.core.domain.model.AppLanguage
import com.ozcar.core.domain.model.AppSettings
import com.ozcar.core.domain.model.DarkStyle
import com.ozcar.core.domain.model.InputMethod
import com.ozcar.core.domain.model.ThemeMode
import com.ozcar.core.domain.policy.InputMethodRules
import com.ozcar.core.domain.repository.SettingsRepository
import com.ozcar.core.domain.result.Outcome
import com.ozcar.core.domain.time.Clock
import javax.inject.Inject

/**
 * يعدّل الإعدادات التي تُزامن، ويحدّث تاريخ التعديل UTC حتى يفوز التغيير الأحدث بين الأجهزة.
 */
class UpdateSyncedSettingsUseCase @Inject constructor(
    private val repo: SettingsRepository,
    private val clock: Clock,
) {
    suspend fun language(value: AppLanguage) = edit { it.copy(language = value) }
    suspend fun theme(value: ThemeMode) = edit { it.copy(themeMode = value) }
    suspend fun darkStyle(value: DarkStyle) = edit { it.copy(darkStyle = value) }

    /** يبدّل طريقة إدخال مع الالتزام بالقواعد (A وحدها، أو B/C، أو B+C). */
    suspend fun toggleInput(method: InputMethod) = edit {
        it.copy(inputMethods = InputMethodRules.toggle(it.inputMethods, method))
    }

    private suspend fun edit(transform: (AppSettings) -> AppSettings): Outcome<Unit> {
        val now = clock.nowUtcMillis()
        return repo.update { transform(it).copy(settingsUpdatedAt = now) }
    }
}
