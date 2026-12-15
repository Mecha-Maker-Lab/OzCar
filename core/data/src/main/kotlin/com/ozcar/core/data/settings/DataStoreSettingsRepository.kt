package com.ozcar.core.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.ozcar.core.data.di.SettingsStore
import com.ozcar.core.domain.model.AppLanguage
import com.ozcar.core.domain.model.AppSettings
import com.ozcar.core.domain.model.DarkStyle
import com.ozcar.core.domain.model.InputMethod
import com.ozcar.core.domain.model.ThemeMode
import com.ozcar.core.domain.policy.InputMethodRules
import com.ozcar.core.domain.repository.SettingsRepository
import com.ozcar.core.domain.result.AppError
import com.ozcar.core.domain.result.Outcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * الإعدادات في Preferences DataStore. القيم غير المعروفة (من إصدار أحدث مثلًا) تعود للافتراضي
 * بدل أن تُسقط التطبيق، والكتابة ذرية دائمًا (DataStore يكتب ملفًا مؤقتًا ثم يستبدله).
 */
@Singleton
class DataStoreSettingsRepository @Inject constructor(
    @SettingsStore private val store: DataStore<Preferences>,
) : SettingsRepository {

    override val settings: Flow<AppSettings> = store.data
        .catch { if (it is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw it }
        .map(::read)

    override suspend fun update(transform: (AppSettings) -> AppSettings): Outcome<Unit> = safeWrite {
        store.edit { prefs -> write(prefs, transform(read(prefs))) }
    }

    override suspend fun clear(): Outcome<Unit> = safeWrite { store.edit { it.clear() } }

    private fun read(p: Preferences): AppSettings {
        val defaults = AppSettings()
        val inputs = p[Keys.INPUTS]?.mapNotNull { enumOrNull<InputMethod>(it) }?.toSet()
        return AppSettings(
            language = enumOrNull<AppLanguage>(p[Keys.LANGUAGE]) ?: defaults.language,
            themeMode = enumOrNull<ThemeMode>(p[Keys.THEME]) ?: defaults.themeMode,
            darkStyle = enumOrNull<DarkStyle>(p[Keys.DARK_STYLE]) ?: defaults.darkStyle,
            inputMethods = inputs?.takeIf(InputMethodRules::isValid) ?: defaults.inputMethods,
            debugOverlay = p[Keys.DEBUG_OVERLAY] ?: defaults.debugOverlay,
            syncEnabled = p[Keys.SYNC] ?: defaults.syncEnabled,
            lastSyncAt = p[Keys.LAST_SYNC],
            welcomeSeen = p[Keys.WELCOME] ?: defaults.welcomeSeen,
            settingsUpdatedAt = p[Keys.UPDATED] ?: 0L,
        )
    }

    private fun write(p: androidx.datastore.preferences.core.MutablePreferences, s: AppSettings) {
        p[Keys.LANGUAGE] = s.language.name
        p[Keys.THEME] = s.themeMode.name
        p[Keys.DARK_STYLE] = s.darkStyle.name
        p[Keys.INPUTS] = s.inputMethods.map { it.name }.toSet()
        p[Keys.DEBUG_OVERLAY] = s.debugOverlay
        p[Keys.SYNC] = s.syncEnabled
        if (s.lastSyncAt != null) p[Keys.LAST_SYNC] = s.lastSyncAt!! else p.remove(Keys.LAST_SYNC)
        p[Keys.WELCOME] = s.welcomeSeen
        p[Keys.UPDATED] = s.settingsUpdatedAt
    }

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME = stringPreferencesKey("theme")
        val DARK_STYLE = stringPreferencesKey("dark_style")
        val INPUTS = stringSetPreferencesKey("input_methods")
        val DEBUG_OVERLAY = booleanPreferencesKey("debug_overlay")
        val SYNC = booleanPreferencesKey("sync_enabled")
        val LAST_SYNC = longPreferencesKey("last_sync")
        val WELCOME = booleanPreferencesKey("welcome_seen")
        val UPDATED = longPreferencesKey("settings_updated_at")
    }
}

/** يحوّل نصًا إلى قيمة تعداد، أو null إن لم يكن معروفًا. */
internal inline fun <reified E : Enum<E>> enumOrNull(name: String?): E? =
    name?.let { n -> enumValues<E>().firstOrNull { it.name == n } }

/** يحوّل أخطاء الكتابة إلى أنواع أخطاء المجال (امتلاء التخزين خصوصًا). */
internal suspend fun safeWrite(block: suspend () -> Unit): Outcome<Unit> = try {
    block()
    Outcome.Success(Unit)
} catch (e: IOException) {
    if (e.message?.contains("ENOSPC") == true || e.message?.contains("No space") == true) {
        Outcome.Failure(AppError.StorageFull)
    } else {
        Outcome.Failure(AppError.Unexpected("io"))
    }
}
