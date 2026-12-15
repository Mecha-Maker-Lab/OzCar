package com.ozcar.core.data.sync

import com.ozcar.core.data.settings.enumOrNull
import com.ozcar.core.domain.model.AppLanguage
import com.ozcar.core.domain.model.DarkStyle
import com.ozcar.core.domain.model.InputMethod
import com.ozcar.core.domain.model.SyncErrorKind
import com.ozcar.core.domain.model.ThemeMode
import com.ozcar.core.domain.policy.InputMethodRules
import com.ozcar.core.domain.repository.AppStateRepository
import com.ozcar.core.domain.repository.FavoritesRepository
import com.ozcar.core.domain.repository.SettingsRepository
import com.ozcar.core.domain.repository.SyncRepository
import com.ozcar.core.domain.result.AppError
import com.ozcar.core.domain.result.Outcome
import com.ozcar.core.domain.sync.SYNC_FORMAT_VERSION
import com.ozcar.core.domain.sync.SyncDocument
import com.ozcar.core.domain.sync.SyncMerger
import com.ozcar.core.domain.sync.SyncedSettings
import com.ozcar.core.domain.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * المزامنة مع Drive: تنزيل أحدث نسخة ← دمج (آخر كتابة تفوز) ← حفظ محلي ← رفع نسخة جديدة،
 * ثم الإبقاء على أحدث نسخة + 3 سابقة للاستعادة. البيانات المحلية لا تُمس عند أي خطأ.
 */
@Singleton
class DriveSyncRepository @Inject constructor(
    private val drive: DriveApi,
    private val settings: SettingsRepository,
    private val favorites: FavoritesRepository,
    private val merger: SyncMerger,
    private val clock: Clock,
    private val scheduler: SyncScheduler,
    private val appState: AppStateRepository,
) : SyncRepository {
    private val lock = Mutex()

    override suspend fun syncNow(): Outcome<Unit> = lock.withLock {
        if (!settings.settings.first().syncEnabled) return Outcome.Success(Unit)
        val result = guard { performSync() }
        appState.update { it.copy(syncError = (result as? Outcome.Failure)?.error?.toKind()) }
        result
    }

    private fun AppError.toKind(): SyncErrorKind = when (this) {
        AppError.Offline -> SyncErrorKind.OFFLINE
        AppError.AuthRevoked -> SyncErrorKind.AUTH_REVOKED
        AppError.StorageFull -> SyncErrorKind.STORAGE_FULL
        is AppError.SyncFormatTooNew -> SyncErrorKind.UPDATE_REQUIRED
        else -> SyncErrorKind.OTHER
    }

    private suspend fun performSync(): Outcome<Unit> {
        val now = clock.nowUtcMillis()
        val localSettings = settings.settings.first()
        val local = SyncDocument(SYNC_FORMAT_VERSION, favorites.allRecords(), SyncedSettings.from(localSettings))
        val files = drive.list().filter { it.name.startsWith(SyncCodec.PREFIX) }.sortedByDescending { it.name }
        val remote = files.firstOrNull()?.let { SyncCodec.decode(drive.download(it.id)) }

        val merged = when (val r = merger.merge(local, remote, now)) {
            is Outcome.Failure -> return r
            is Outcome.Success -> r.value
        }
        // الحفظ المحلي أولًا: إن فشل الرفع بعدها تبقى البيانات المدمجة محفوظة وتُرفع لاحقًا
        val saved = favorites.replaceAll(merged.favorites)
        if (saved is Outcome.Failure) return saved
        if (merged.settings.updatedAt > localSettings.settingsUpdatedAt) applySettings(merged.settings)

        drive.upload(SyncCodec.fileName(now), SyncCodec.encode(merged))
        files.drop(KEEP_PREVIOUS).forEach { runCatching { drive.delete(it.id) } }
        settings.update { it.copy(lastSyncAt = now) }
        return Outcome.Success(Unit)
    }

    private suspend fun applySettings(s: SyncedSettings) {
        settings.update { cur ->
            val inputs = s.inputMethods.mapNotNull { enumOrNull<InputMethod>(it) }.toSet()
            cur.copy(
                language = enumOrNull<AppLanguage>(s.language) ?: cur.language,
                themeMode = enumOrNull<ThemeMode>(s.themeMode) ?: cur.themeMode,
                darkStyle = enumOrNull<DarkStyle>(s.darkStyle) ?: cur.darkStyle,
                inputMethods = inputs.takeIf(InputMethodRules::isValid) ?: cur.inputMethods,
                settingsUpdatedAt = s.updatedAt,
            )
        }
    }

    override suspend fun deleteRemote(): Outcome<Unit> = lock.withLock {
        guard {
            drive.list().filter { it.name.startsWith(SyncCodec.PREFIX) }.forEach { drive.delete(it.id) }
            Outcome.Success(Unit)
        }
    }

    override fun scheduleDebounced() = scheduler.scheduleDebounced()

    /** يحوّل أعطال Drive والملفات التالفة إلى أخطاء مجال. */
    private suspend fun guard(block: suspend () -> Outcome<Unit>): Outcome<Unit> = try {
        block()
    } catch (e: DriveException) {
        Outcome.Failure(
            when (e.kind) {
                DriveException.Kind.AUTH -> AppError.AuthRevoked
                DriveException.Kind.QUOTA -> AppError.StorageFull
                DriveException.Kind.NETWORK -> AppError.Offline
                DriveException.Kind.OTHER -> AppError.Unexpected("drive")
            },
        )
    } catch (e: kotlinx.serialization.SerializationException) {
        Outcome.Failure(AppError.Unexpected("sync-format"))
    } catch (e: java.io.IOException) {
        Outcome.Failure(AppError.Unexpected("sync-io"))
    }

    private companion object {
        /** قبل الرفع: نُبقي 3 نسخ سابقة، فيصبح المجموع 4 (الأحدث + 3). */
        const val KEEP_PREVIOUS = 3
    }
}
