package com.ozcar.core.data.favorites

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.ozcar.core.data.di.FavoritesStore
import com.ozcar.core.data.settings.safeWrite
import com.ozcar.core.domain.model.FavoriteApp
import com.ozcar.core.domain.repository.FavoritesRepository
import com.ozcar.core.domain.result.Outcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * المفضلة مخزنة كقائمة JSON واحدة في DataStore: عددها صغير، والاستبدال الكامل ذري.
 * بعد كل كتابة ناجحة نحدّث نسخة احتياطية محلية تُستعاد إذا تلف الملف.
 */
@Singleton
class DataStoreFavoritesRepository @Inject constructor(
    @FavoritesStore private val store: DataStore<Preferences>,
    private val backup: FavoritesBackup,
) : FavoritesRepository {

    override val favorites: Flow<List<FavoriteApp>> =
        store.data.map { p -> decode(p[KEY]).filterNot { it.deleted }.sortedBy { it.position } }

    override suspend fun allRecords(): List<FavoriteApp> = decode(store.data.first()[KEY])

    override suspend fun replaceAll(records: List<FavoriteApp>): Outcome<Unit> {
        val json = encode(records)
        val result = safeWrite { store.edit { it[KEY] = json } }
        if (result is Outcome.Success) backup.save(json)
        return result
    }

    override suspend fun clear(): Outcome<Unit> {
        backup.delete()
        return safeWrite { store.edit { it.remove(KEY) } }
    }

    @Serializable
    internal data class Dto(
        val id: String,
        val packageName: String,
        val position: Int,
        val updatedAt: Long,
        val deleted: Boolean = false,
    )

    internal companion object {
        val KEY = stringPreferencesKey("favorites_json")
        private val json = Json { ignoreUnknownKeys = true }

        fun encode(records: List<FavoriteApp>): String =
            json.encodeToString(records.map { Dto(it.id, it.packageName, it.position, it.updatedAt, it.deleted) })

        /** فك JSON بأمان: نص تالف = قائمة فارغة بدل الانهيار. */
        fun decode(raw: String?): List<FavoriteApp> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching { json.decodeFromString<List<Dto>>(raw) }.getOrDefault(emptyList())
                .map { FavoriteApp(it.id, it.packageName, it.position, it.updatedAt, it.deleted) }
        }
    }
}
