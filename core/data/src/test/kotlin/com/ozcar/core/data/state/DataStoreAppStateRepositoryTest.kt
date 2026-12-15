package com.ozcar.core.data.state

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.google.common.truth.Truth.assertThat
import com.ozcar.core.domain.model.SyncErrorKind
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataStoreAppStateRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun `state round trip including sync error`() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) { File(tmp.root, "state.preferences_pb") }
        val repo = DataStoreAppStateRepository(store)
        with(repo.state.first()) {
            assertThat(sessionCount).isEqualTo(0)
            assertThat(syncError).isNull()
        }
        repo.update {
            it.copy(sessionCount = 3, adFreeUntil = 99, consecutiveStartupCrashes = 2, pendingCrashReport = true, syncError = SyncErrorKind.entries.first())
        }
        with(repo.state.first()) {
            assertThat(sessionCount).isEqualTo(3)
            assertThat(adFreeUntil).isEqualTo(99)
            assertThat(consecutiveStartupCrashes).isEqualTo(2)
            assertThat(pendingCrashReport).isTrue()
            assertThat(syncError).isEqualTo(SyncErrorKind.entries.first())
        }
        repo.update { it.copy(syncError = null) }
        assertThat(repo.state.first().syncError).isNull()
        assertThat(repo.state.first().sessionCount).isEqualTo(3)
    }
}
