package com.ozcar.core.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.ozcar.core.data.favorites.DataStoreFavoritesRepository
import com.ozcar.core.data.favorites.FavoritesBackup
import com.ozcar.core.domain.model.AppLanguage
import com.ozcar.core.domain.model.FavoriteApp
import com.ozcar.core.domain.model.InputMethod
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class DataStoreReposTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun TestScope.store(name: String) =
        PreferenceDataStoreFactory.create(scope = backgroundScope) { File(tmp.root, "$name.preferences_pb") }

    @Test fun `settings round trip and defaults`() = runTest {
        val repo = DataStoreSettingsRepository(store("s"))
        assertThat(repo.settings.first().language).isEqualTo(AppLanguage.SYSTEM)
        repo.update { it.copy(language = AppLanguage.ARABIC, inputMethods = setOf(InputMethod.PHONE_KEYBOARD, InputMethod.VOICE), lastSyncAt = 7) }
        with(repo.settings.first()) {
            assertThat(language).isEqualTo(AppLanguage.ARABIC)
            assertThat(inputMethods).containsExactly(InputMethod.PHONE_KEYBOARD, InputMethod.VOICE)
            assertThat(lastSyncAt).isEqualTo(7)
        }
        repo.clear()
        assertThat(repo.settings.first().language).isEqualTo(AppLanguage.SYSTEM)
    }

    @Test fun `favorites keep tombstones internally but hide them`() = runTest {
        val repo = DataStoreFavoritesRepository(store("f"), FavoritesBackup(ApplicationProvider.getApplicationContext(), StandardTestDispatcher(testScheduler)))
        repo.replaceAll(listOf(FavoriteApp("b", "p.b", 1, 1), FavoriteApp("a", "p.a", 0, 1), FavoriteApp("x", "p.x", 2, 1, deleted = true)))
        assertThat(repo.favorites.first().map { it.id }).containsExactly("a", "b").inOrder()
        assertThat(repo.allRecords()).hasSize(3)
    }
}
