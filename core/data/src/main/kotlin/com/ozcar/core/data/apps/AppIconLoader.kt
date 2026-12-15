package com.ozcar.core.data.apps

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap
import com.ozcar.core.domain.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** يحمّل أيقونات التطبيقات كصور نقطية بحجم ثابت، مع ذاكرة مؤقتة صغيرة. */
@Singleton
class AppIconLoader @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    private val cache = LruCache<String, Bitmap>(CACHE_SIZE)

    suspend fun load(packageName: String, sizePx: Int = DEFAULT_SIZE_PX): Bitmap? = withContext(io) {
        val key = "$packageName@$sizePx"
        cache.get(key) ?: runCatching {
            context.packageManager.getApplicationIcon(packageName).toBitmap(sizePx, sizePx)
        }.getOrNull()?.also { cache.put(key, it) }
    }

    private companion object {
        const val CACHE_SIZE = 64
        const val DEFAULT_SIZE_PX = 128
    }
}
