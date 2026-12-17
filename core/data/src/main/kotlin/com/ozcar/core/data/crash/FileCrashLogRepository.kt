package com.ozcar.core.data.crash

import android.content.Context
import android.os.Build
import com.ozcar.core.domain.di.IoDispatcher
import com.ozcar.core.domain.model.CrashRecord
import com.ozcar.core.domain.repository.CrashLogRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.util.ArrayDeque
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * سجل الأعطال المحلي: بيانات تقنية فقط (التتبع، الإصدار، الجهاز، API، آخر الشاشات).
 * لا يُخزّن أي نص كتبه المستخدم: رسائل الاستثناءات تُحذف ويبقى اسم الصنف وأسطر الشيفرة فقط.
 * نحتفظ بآخر 5 أعطال. التسجيل نفسه متزامن لأنه يحدث لحظة الانهيار.
 */
@Singleton
class FileCrashLogRepository @Inject constructor(
    @ApplicationContext context: Context,
    @IoDispatcher private val io: CoroutineDispatcher,
    @Named("appVersion") private val appVersion: String,
) : CrashLogRepository {
    private val dir = File(context.filesDir, "crashes")
    private val screens = ArrayDeque<String>()

    @Synchronized
    override fun recordScreen(name: String) {
        if (screens.size == MAX_SCREENS) screens.removeFirst()
        screens.addLast(name)
    }

    override fun record(throwable: Throwable) {
        runCatching {
            dir.mkdirs()
            val record = Dto(
                timeUtc = System.currentTimeMillis(),
                appVersion = appVersion,
                device = "${Build.MANUFACTURER} ${Build.MODEL}",
                apiLevel = Build.VERSION.SDK_INT,
                lastScreens = synchronized(this) { screens.toList() },
                stackTrace = sanitizedTrace(throwable),
            )
            File(dir, "crash_${record.timeUtc}.json").writeText(json.encodeToString(record))
            dir.listFiles().orEmpty().sortedByDescending { it.name }.drop(MAX_CRASHES).forEach { it.delete() }
        }
    }

    override suspend fun all(): List<CrashRecord> = withContext(io) {
        dir.listFiles().orEmpty().sortedByDescending { it.name }.mapNotNull { f ->
            runCatching { json.decodeFromString<Dto>(f.readText()) }.getOrNull()?.let {
                CrashRecord(it.timeUtc, it.appVersion, it.device, it.apiLevel, it.lastScreens, it.stackTrace)
            }
        }
    }

    override suspend fun asText(): String = all().joinToString("\n\n---\n\n") { r ->
        "time(UTC ms): ${r.timeUtc}\nversion: ${r.appVersion}\ndevice: ${r.device}\napi: ${r.apiLevel}\n" +
            "screens: ${r.lastScreens.joinToString(" > ")}\n${r.stackTrace}"
    }

    override suspend fun clear() {
        withContext(io) { dir.deleteRecursively() }
    }

    @Serializable
    private data class Dto(
        val timeUtc: Long,
        val appVersion: String,
        val device: String,
        val apiLevel: Int,
        val lastScreens: List<String>,
        val stackTrace: String,
    )

    companion object {
        private const val MAX_CRASHES = 5
        private const val MAX_SCREENS = 8
        private val json = Json { ignoreUnknownKeys = true }

        /** التتبع بلا رسائل الاستثناءات (قد تحتوي نصًا من المستخدم). */
        fun sanitizedTrace(t: Throwable): String {
            val sw = StringWriter()
            var current: Throwable? = t
            val pw = PrintWriter(sw)
            var depth = 0
            while (current != null && depth < MAX_CAUSES) {
                pw.println((if (depth == 0) "" else "Caused by: ") + current.javaClass.name)
                current.stackTrace.take(MAX_FRAMES).forEach { pw.println("\tat $it") }
                current = current.cause
                depth++
            }
            pw.flush()
            return sw.toString()
        }

        private const val MAX_CAUSES = 4
        private const val MAX_FRAMES = 30
    }
}
