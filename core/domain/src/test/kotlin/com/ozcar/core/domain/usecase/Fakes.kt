package com.ozcar.core.domain.usecase

import com.ozcar.core.domain.model.AppSettings
import com.ozcar.core.domain.model.FavoriteApp
import com.ozcar.core.domain.model.InstalledApp
import com.ozcar.core.domain.repository.FavoritesRepository
import com.ozcar.core.domain.repository.InstalledAppsRepository
import com.ozcar.core.domain.repository.SettingsRepository
import com.ozcar.core.domain.result.Outcome
import com.ozcar.core.domain.time.Clock
import com.ozcar.core.domain.time.IdGenerator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

// مخازن مزيفة في الذاكرة لاختبار حالات الاستخدام بلا Android
class FakeFavorites(initial: List<FavoriteApp> = emptyList()) : FavoritesRepository {
    val records = MutableStateFlow(initial)
    override val favorites: Flow<List<FavoriteApp>> = records.map { r -> r.filterNot { it.deleted }.sortedBy { it.position } }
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

class FakeInstalled(vararg apps: InstalledApp) : InstalledAppsRepository {
    val apps = apps.toList()
    override suspend fun launchableApps() = apps
    override suspend fun isInstalled(packageName: String) = apps.any { it.packageName == packageName }
}

class FakeSettings : SettingsRepository {
    val state = MutableStateFlow(AppSettings())
    override val settings: Flow<AppSettings> = state
    override suspend fun update(transform: (AppSettings) -> AppSettings): Outcome<Unit> {
        state.value = transform(state.value)
        return Outcome.Success(Unit)
    }
    override suspend fun clear(): Outcome<Unit> {
        state.value = AppSettings()
        return Outcome.Success(Unit)
    }
}

class FixedClock(var now: Long = 1_000L) : Clock {
    override fun nowUtcMillis() = now
}

class SeqIds : IdGenerator {
    private var n = 0
    override fun newId() = "id-${++n}"
}

fun fav(id: String, pkg: String, pos: Int, updated: Long = 0L, deleted: Boolean = false) = FavoriteApp(id, pkg, pos, updated, deleted)
