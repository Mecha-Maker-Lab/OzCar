package com.ozcar.app.di

import com.ozcar.app.BuildConfig
import com.ozcar.app.auth.DriveAuth
import com.ozcar.core.data.sync.AccessTokenProvider
import com.ozcar.core.domain.policy.FavoritesPolicy
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Named

/** ما يقدّمه التطبيق لبقية الوحدات: رقم الإصدار، حد المفضلة، ورمز الوصول إلى Drive. */
@Module
@InstallIn(SingletonComponent::class)
object AppProvidesModule {
    @Provides
    @Named("appVersion")
    fun appVersion(): String = BuildConfig.VERSION_NAME

    // نسخة full: مفضلة بلا حد
    @Provides
    fun favoritesPolicy(): FavoritesPolicy = FavoritesPolicy(maxFavorites = null)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class AppBindsModule {
    @Binds
    abstract fun accessToken(impl: DriveAuth): AccessTokenProvider
}
