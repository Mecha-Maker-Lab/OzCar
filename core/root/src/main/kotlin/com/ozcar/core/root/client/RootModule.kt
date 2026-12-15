package com.ozcar.core.root.client

import com.ozcar.core.domain.repository.RootGateway
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** ربط واجهة المجال بتنفيذ root. */
@Module
@InstallIn(SingletonComponent::class)
abstract class RootModule {
    @Binds
    abstract fun bindRootGateway(impl: RootClient): RootGateway
}
