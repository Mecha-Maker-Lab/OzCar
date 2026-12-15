package com.ozcar.core.data.state

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.ozcar.core.data.settings.enumOrNull
import com.ozcar.core.domain.model.SyncErrorKind
import com.ozcar.core.data.di.StateStore
import com.ozcar.core.domain.model.AppState
import com.ozcar.core.domain.repository.AppStateRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** حالة التطبيق المحلية في DataStore منفصل عن الإعدادات (لا تُزامن). */
@Singleton
class DataStoreAppStateRepository @Inject constructor(
    @StateStore private val store: DataStore<Preferences>,
) : AppStateRepository {

    override val state: Flow<AppState> = store.data.map { p ->
        AppState(
            sessionCount = p[SESSIONS] ?: 0,
            adFreeUntil = p[AD_FREE] ?: 0L,
            consecutiveStartupCrashes = p[CRASHES] ?: 0,
            pendingCrashReport = p[PENDING_REPORT] ?: false,
            syncError = enumOrNull<SyncErrorKind>(p[SYNC_ERROR]),
        )
    }

    override suspend fun update(transform: (AppState) -> AppState) {
        store.edit { p ->
            val current = AppState(
                p[SESSIONS] ?: 0,
                p[AD_FREE] ?: 0L,
                p[CRASHES] ?: 0,
                p[PENDING_REPORT] ?: false,
                enumOrNull<SyncErrorKind>(p[SYNC_ERROR]),
            )
            val next = transform(current)
            p[SESSIONS] = next.sessionCount
            p[AD_FREE] = next.adFreeUntil
            p[CRASHES] = next.consecutiveStartupCrashes
            p[PENDING_REPORT] = next.pendingCrashReport
            next.syncError?.let { p[SYNC_ERROR] = it.name } ?: p.remove(SYNC_ERROR)
        }
    }

    private companion object {
        val SESSIONS = intPreferencesKey("session_count")
        val AD_FREE = longPreferencesKey("ad_free_until")
        val CRASHES = intPreferencesKey("startup_crashes")
        val PENDING_REPORT = booleanPreferencesKey("pending_crash_report")
        val SYNC_ERROR = stringPreferencesKey("sync_error")
    }
}
