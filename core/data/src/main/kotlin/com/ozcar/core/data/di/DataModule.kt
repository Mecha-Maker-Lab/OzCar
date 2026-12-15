package com.ozcar.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.preferencesDataStoreFile
import com.ozcar.core.data.apps.PackageManagerAppsRepository
import com.ozcar.core.data.crash.FileCrashLogRepository
import com.ozcar.core.data.favorites.DataStoreFavoritesRepository
import com.ozcar.core.data.favorites.FavoritesBackup
import com.ozcar.core.data.settings.DataStoreSettingsRepository
import com.ozcar.core.data.state.DataStoreAppStateRepository
import com.ozcar.core.data.sync.DriveApi
import com.ozcar.core.data.sync.DriveSyncRepository
import com.ozcar.core.data.sync.HttpDriveApi
import com.ozcar.core.domain.di.ApplicationScope
import com.ozcar.core.domain.di.DefaultDispatcher
import com.ozcar.core.domain.di.IoDispatcher
import com.ozcar.core.domain.di.MainDispatcher
import com.ozcar.core.domain.repository.AppStateRepository
import com.ozcar.core.domain.repository.CrashLogRepository
import com.ozcar.core.domain.repository.FavoritesRepository
import com.ozcar.core.domain.repository.InstalledAppsRepository
import com.ozcar.core.domain.repository.SettingsRepository
import com.ozcar.core.domain.repository.SyncRepository
import com.ozcar.core.domain.time.Clock
import com.ozcar.core.domain.time.IdGenerator
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.util.UUID
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class SettingsStore

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class FavoritesStore

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class StateStore

/** توفير المخازن والموزّعات ومصادر الوقت والمعرّفات لطبقة البيانات. */
@Module
@InstallIn(SingletonComponent::class)
object DataProvidesModule {
    // المكان الوحيد الذي تُكتب فيه الموزّعات صراحة؛ بقية الشيفرة تحقنها
    @Provides @IoDispatcher fun ioDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides @DefaultDispatcher fun defaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

    @Provides @MainDispatcher fun mainDispatcher(): CoroutineDispatcher = Dispatchers.Main

    @Provides @Singleton @ApplicationScope
    fun appScope(@DefaultDispatcher dispatcher: CoroutineDispatcher): CoroutineScope = CoroutineScope(SupervisorJob() + dispatcher)

    @Provides fun clock(): Clock = Clock { System.currentTimeMillis() }

    @Provides fun ids(): IdGenerator = IdGenerator { UUID.randomUUID().toString() }

    /** الإعدادات: ملف تالف = بدء بالقيم الافتراضية بدل الانهيار. */
    @Provides @Singleton @SettingsStore
    fun settingsStore(@ApplicationContext c: Context): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { c.preferencesDataStoreFile("settings") },
    )

    /** المفضلة: ملف تالف = استعادة من النسخة الاحتياطية المحلية، وإلا البدء من جديد. */
    @Provides @Singleton @FavoritesStore
    fun favoritesStore(@ApplicationContext c: Context, backup: FavoritesBackup): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler {
                backup.readBlocking()?.let { mutablePreferencesOf(DataStoreFavoritesRepository.KEY to it) } ?: emptyPreferences()
            },
            produceFile = { c.preferencesDataStoreFile("favorites") },
        )

    @Provides @Singleton @StateStore
    fun stateStore(@ApplicationContext c: Context): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { c.preferencesDataStoreFile("app_state") },
    )
}

/** ربط واجهات المجال بتنفيذات البيانات. */
@Module
@InstallIn(SingletonComponent::class)
abstract class DataBindsModule {
    @Binds abstract fun settings(impl: DataStoreSettingsRepository): SettingsRepository

    @Binds abstract fun favorites(impl: DataStoreFavoritesRepository): FavoritesRepository

    @Binds abstract fun apps(impl: PackageManagerAppsRepository): InstalledAppsRepository

    @Binds abstract fun state(impl: DataStoreAppStateRepository): AppStateRepository

    @Binds abstract fun crash(impl: FileCrashLogRepository): CrashLogRepository

    @Binds abstract fun sync(impl: DriveSyncRepository): SyncRepository

    @Binds abstract fun drive(impl: HttpDriveApi): DriveApi
}
