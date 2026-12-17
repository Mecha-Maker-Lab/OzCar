package com.ozcar.core.domain.usecase

import com.google.common.truth.Truth.assertThat
import com.ozcar.core.domain.model.AppLanguage
import com.ozcar.core.domain.model.DarkStyle
import com.ozcar.core.domain.model.InputMethod
import com.ozcar.core.domain.model.ThemeMode
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SettingsUseCasesTest {
    @Test fun `each change stamps settingsUpdatedAt`() = runTest {
        val repo = FakeSettings()
        val clock = FixedClock(42)
        val uc = UpdateSyncedSettingsUseCase(repo, clock)
        uc.language(AppLanguage.ENGLISH)
        assertThat(repo.state.value.language).isEqualTo(AppLanguage.ENGLISH)
        assertThat(repo.state.value.settingsUpdatedAt).isEqualTo(42)
        clock.now = 50
        uc.theme(ThemeMode.DARK)
        uc.darkStyle(DarkStyle.SOFT_BLACK)
        uc.toggleInput(InputMethod.VOICE)
        with(repo.state.value) {
            assertThat(themeMode).isEqualTo(ThemeMode.DARK)
            assertThat(darkStyle).isEqualTo(DarkStyle.SOFT_BLACK)
            assertThat(inputMethods).containsExactly(InputMethod.PHONE_KEYBOARD, InputMethod.VOICE)
            assertThat(settingsUpdatedAt).isEqualTo(50)
        }
    }

    @Test fun `default language follows phone`() {
        assertThat(com.ozcar.core.domain.model.AppSettings().language).isEqualTo(AppLanguage.SYSTEM)
    }
}
