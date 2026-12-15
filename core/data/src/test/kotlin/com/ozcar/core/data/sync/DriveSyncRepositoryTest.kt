package com.ozcar.core.data.sync

import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.ozcar.core.domain.model.AppSettings
import com.ozcar.core.domain.model.AppState
import com.ozcar.core.domain.model.FavoriteApp
import com.ozcar.core.domain.model.SyncErrorKind
import com.ozcar.core.domain.model.ThemeMode
import com.ozcar.core.domain.repository.AppStateRepository
import com.ozcar.core.domain.repository.FavoritesRepository
import com.ozcar.core.domain.repository.SettingsRepository
import com.ozcar.core.domain.result.AppError
import com.ozcar.core.domain.result.Outcome
import com.ozcar.core.domain.sync.SYNC_FORMAT_VERSION
import com.ozcar.core.domain.sync.SyncDocument
import com.ozcar.core.domain.sync.SyncMerger
import com.ozcar.core.domain.sync.SyncedSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DriveSyncRepositoryTest {
    private val settingsState = MutableStateFlow(AppSettings(syncEnabled = true, settingsUpdatedAt = 10))
    private val records = MutableStateFlow(listOf(FavoriteApp("a", "p.a", 0, 10)))
    private val appStateFlow = MutableStateFlow(AppState())
    private val drive = FakeDrive()
    private var now = 1_000L

    private val settings = object : SettingsRepository {
        override val settings = settingsState
        override suspend fun update(transform: (AppSettings) -> AppSettings): Outcome<Unit> {
            settingsState.value = transform(settingsState.value)
            return Outcome.Success(Unit)
        }
        override suspend fun clear(): Outcome<Unit> = Outcome.Success(Unit)
    }
    private val favorites = object : FavoritesRepository {
        override val favorites = records.map { r -> r.filterNot { it.deleted } }
        override suspend fun allRecords() = records.value
        override suspend fun replaceAll(records: List<FavoriteApp>): Outcome<Unit> {
            this@DriveSyncRepositoryTest.records.value = records
            return Outcome.Success(Unit)
        }
        override suspend fun clear(): Outcome<Unit> = Outcome.Success(Unit)
    }
    private val appState = object : AppStateRepository {
        override val state = appStateFlow
        override suspend fun update(transform: (AppState) -> AppState) {
            appStateFlow.value = transform(appStateFlow.value)
        }
    }
    private val repo = DriveSyncRepository(
        drive,
        settings,
        favorites,
        SyncMerger(),
        { now },
        SyncScheduler(ApplicationProvider.getApplicationContext()),
        appState,
    )

    private fun putRemote(time: Long, doc: SyncDocument) {
        drive.files["r$time"] = SyncCodec.fileName(time) to SyncCodec.encode(doc)
    }

    @Test fun `first sync uploads local and records time`() = runTest {
        assertThat(repo.syncNow()).isEqualTo(Outcome.Success(Unit))
        assertThat(drive.files).hasSize(1)
        val uploaded = SyncCodec.decode(drive.files.values.single().second)
        assertThat(uploaded.favorites.map { it.packageName }).containsExactly("p.a")
        assertThat(settingsState.value.lastSyncAt).isEqualTo(1_000L)
        assertThat(appStateFlow.value.syncError).isNull()
    }

    @Test fun `conflict merges newer remote records and settings`() = runTest {
        val remoteSettings = SyncedSettings.from(AppSettings(themeMode = ThemeMode.DARK)).copy(updatedAt = 50)
        putRemote(
            500,
            SyncDocument(SYNC_FORMAT_VERSION, listOf(FavoriteApp("a", "p.a", 0, 20, deleted = true), FavoriteApp("b", "p.b", 0, 20)), remoteSettings),
        )
        repo.syncNow()
        assertThat(records.value.filterNot { it.deleted }.map { it.id }).containsExactly("b")
        assertThat(settingsState.value.themeMode).isEqualTo(ThemeMode.DARK)
    }

    @Test fun `keeps latest plus three previous`() = runTest {
        listOf(100L, 200L, 300L, 400L, 500L).forEach { putRemote(it, SyncDocument(SYNC_FORMAT_VERSION, emptyList(), SyncedSettings.from(AppSettings()))) }
        repo.syncNow()
        assertThat(drive.files.values.map { it.first }).containsExactly(
            SyncCodec.fileName(300),
            SyncCodec.fileName(400),
            SyncCodec.fileName(500),
            SyncCodec.fileName(1_000),
        )
    }

    @Test fun `offline, quota and revoked map to errors and keep local data`() = runTest {
        val before = records.value
        mapOf(
            DriveException.Kind.NETWORK to (AppError.Offline to SyncErrorKind.OFFLINE),
            DriveException.Kind.QUOTA to (AppError.StorageFull to SyncErrorKind.STORAGE_FULL),
            DriveException.Kind.AUTH to (AppError.AuthRevoked to SyncErrorKind.AUTH_REVOKED),
        ).forEach { (kind, expected) ->
            drive.failWith = kind
            assertThat(repo.syncNow()).isEqualTo(Outcome.Failure(expected.first))
            assertThat(appStateFlow.value.syncError).isEqualTo(expected.second)
            assertThat(records.value).isEqualTo(before)
        }
    }

    @Test fun `newer remote format asks for update and does not touch data`() = runTest {
        putRemote(500, SyncDocument(SYNC_FORMAT_VERSION + 1, emptyList(), SyncedSettings.from(AppSettings())))
        val before = records.value
        assertThat(repo.syncNow()).isEqualTo(Outcome.Failure(AppError.SyncFormatTooNew(SYNC_FORMAT_VERSION + 1)))
        assertThat(appStateFlow.value.syncError).isEqualTo(SyncErrorKind.UPDATE_REQUIRED)
        assertThat(records.value).isEqualTo(before)
    }

    @Test fun `upload failure keeps merged data locally`() = runTest {
        putRemote(500, SyncDocument(SYNC_FORMAT_VERSION, listOf(FavoriteApp("b", "p.b", 1, 20)), SyncedSettings.from(AppSettings())))
        drive.failUploadWith = DriveException.Kind.NETWORK
        assertThat(repo.syncNow()).isEqualTo(Outcome.Failure(AppError.Offline))
        assertThat(records.value.map { it.id }).containsExactly("a", "b")
    }

    @Test fun `disabled sync does nothing and delete removes only our files`() = runTest {
        drive.files["other"] = "notes.txt" to ByteArray(0)
        putRemote(100, SyncDocument(SYNC_FORMAT_VERSION, emptyList(), SyncedSettings.from(AppSettings())))
        settingsState.value = settingsState.value.copy(syncEnabled = false)
        repo.syncNow()
        assertThat(drive.files).hasSize(2)
        repo.deleteRemote()
        assertThat(drive.files.keys).containsExactly("other")
    }

    @Test fun `corrupt remote file is reported, not crashed`() = runTest {
        drive.files["bad"] = SyncCodec.fileName(900) to byteArrayOf(1, 2, 3)
        assertThat(repo.syncNow()).isInstanceOf(Outcome.Failure::class.java)
        assertThat(appStateFlow.value.syncError).isEqualTo(SyncErrorKind.OTHER)
    }
}
