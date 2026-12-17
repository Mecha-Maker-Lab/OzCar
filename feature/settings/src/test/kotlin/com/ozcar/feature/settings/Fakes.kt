package com.ozcar.feature.settings

import com.ozcar.core.domain.model.AppSettings
import com.ozcar.core.domain.model.AppState
import com.ozcar.core.domain.model.CrashRecord
import com.ozcar.core.domain.model.DisplaySpec
import com.ozcar.core.domain.model.FavoriteApp
import com.ozcar.core.domain.model.InstalledApp
import com.ozcar.core.domain.model.RootState
import com.ozcar.core.domain.repository.AppStateRepository
import com.ozcar.core.domain.repository.CrashLogRepository
import com.ozcar.core.domain.repository.FavoritesRepository
import com.ozcar.core.domain.repository.InstalledAppsRepository
import com.ozcar.core.domain.repository.RootGateway
import com.ozcar.core.domain.repository.SettingsRepository
import com.ozcar.core.domain.repository.SyncRepository
import com.ozcar.core.domain.result.AppError
import com.ozcar.core.domain.result.Outcome
import com.ozcar.core.domain.touch.TouchCommand
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

// مخازن مزيفة لاختبار ViewModels بلا Android
class FakeSettingsRepo : SettingsRepository {
    override val settings = MutableStateFlow(AppSettings())
    override suspend fun update(transform: (AppSettings) -> AppSettings): Outcome<Unit> {
        settings.value = transform(settings.value)
        return Outcome.Success(Unit)
    }
    override suspend fun clear(): Outcome<Unit> {
        settings.value = AppSettings()
        return Outcome.Success(Unit)
    }
}

class FakeAppStateRepo : AppStateRepository {
    override val state = MutableStateFlow(AppState())
    override suspend fun update(transform: (AppState) -> AppState) {
        state.value = transform(state.value)
    }
}

class FakeFavoritesRepo(initial: List<FavoriteApp> = emptyList()) : FavoritesRepository {
    val records = MutableStateFlow(initial)
    override val favorites = records.map { r -> r.filterNot { it.deleted }.sortedBy { it.position } }
    override suspend fun allRecords() = records.value
    override suspend fun replaceAll(records: List<FavoriteApp>): Outcome<Unit> {
        this.records.value = records
        return Outcome.Success(Unit)
    }
    override suspend fun clear(): Outcome<Unit> {
        records.value = emptyList()
        return Outcome.Success(Unit)
    }
}

class FakeInstalledRepo(private val apps: List<InstalledApp>) : InstalledAppsRepository {
    override suspend fun launchableApps() = apps
    override suspend fun isInstalled(packageName: String) = apps.any { it.packageName == packageName }
}

class FakeSync : SyncRepository {
    var syncs = 0
    var deletes = 0
    var scheduled = 0
    override suspend fun syncNow(): Outcome<Unit> {
        syncs++
        return Outcome.Success(Unit)
    }
    override suspend fun deleteRemote(): Outcome<Unit> {
        deletes++
        return Outcome.Success(Unit)
    }
    override fun scheduleDebounced() {
        scheduled++
    }
}

class FakeCrashLog : CrashLogRepository {
    var cleared = false
    override fun recordScreen(name: String) = Unit
    override fun record(throwable: Throwable) = Unit
    override suspend fun all(): List<CrashRecord> = emptyList()
    override suspend fun asText() = "trace"
    override suspend fun clear() {
        cleared = true
    }
}

class FakeRootGateway : RootGateway {
    override val state = MutableStateFlow(RootState.UNKNOWN)
    var aaDev: Outcome<Unit> = Outcome.Success(Unit)
    val calls = mutableListOf<String>()
    override suspend fun ensureRunning(): Outcome<Unit> {
        calls += "ensure"
        state.value = RootState.GRANTED
        return Outcome.Success(Unit)
    }
    override suspend fun createDisplay(surface: Any, spec: DisplaySpec, imeOnDisplay: Boolean): Outcome<Int> = Outcome.Failure(AppError.DisplayFailed)
    override suspend fun releaseDisplay(displayId: Int): Outcome<Unit> = Outcome.Success(Unit)
    override suspend fun launch(packageName: String, displayId: Int): Outcome<Unit> = Outcome.Success(Unit)
    override suspend fun inject(displayId: Int, command: TouchCommand): Outcome<Unit> = Outcome.Success(Unit)
    override suspend fun moveToPhone(packageName: String, displayId: Int): Outcome<Unit> = Outcome.Success(Unit)
    override suspend fun isProcessAlive(packageName: String) = true
    override suspend fun pasteText(displayId: Int, text: String): Outcome<Unit> = Outcome.Success(Unit)
    override suspend fun enableAndroidAutoDeveloperSettings(): Outcome<Unit> {
        calls += "aa"
        return aaDev
    }
    override suspend fun exemptFromBatteryOptimization(packageName: String): Outcome<Unit> {
        calls += "battery:$packageName"
        return Outcome.Success(Unit)
    }
    override suspend fun grantOverlayPermission(packageName: String): Outcome<Unit> {
        calls += "overlay"
        return Outcome.Success(Unit)
    }
}
