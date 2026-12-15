package com.ozcar.core.data.favorites

import android.content.Context
import com.ozcar.core.domain.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** نسخة احتياطية محلية من المفضلة لاستعادتها عند تلف ملف DataStore. */
@Singleton
class FavoritesBackup @Inject constructor(
    @ApplicationContext context: Context,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    private val file = File(context.filesDir, "favorites_backup.json")

    suspend fun save(json: String) = withContext(io) {
        runCatching {
            val tmp = File(file.path + ".tmp")
            tmp.writeText(json)
            tmp.renameTo(file)
        }
    }

    /** يُستدعى من معالج التلف (متزامن لأنه داخل DataStore). */
    fun readBlocking(): String? = runCatching { file.takeIf { it.exists() }?.readText() }.getOrNull()

    suspend fun delete() = withContext(io) { file.delete() }
}
