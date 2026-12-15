package com.ozcar.feature.car

import com.ozcar.core.data.apps.AppIconLoader
import com.ozcar.core.domain.di.ApplicationScope
import com.ozcar.core.domain.display.DisplaySpecCalculator
import com.ozcar.core.domain.repository.CrashLogRepository
import com.ozcar.core.domain.repository.RootGateway
import com.ozcar.core.domain.repository.SettingsRepository
import com.ozcar.core.domain.usecase.ObserveFavoritesUseCase
import com.ozcar.core.domain.usecase.UpdateSyncedSettingsUseCase
import kotlinx.coroutines.CoroutineScope
import javax.inject.Inject

/**
 * كل ما تحتاجه جلسة السيارة في مكان واحد. شاشات مكتبة السيارة لا تدعم الحقن مباشرة،
 * فتُمرَّر هذه الحزمة إليها من الخدمة المحقونة.
 */
class CarDependencies @Inject constructor(
    val root: RootGateway,
    val settings: SettingsRepository,
    val updateSettings: UpdateSyncedSettingsUseCase,
    val observeFavorites: ObserveFavoritesUseCase,
    val icons: AppIconLoader,
    val calculator: DisplaySpecCalculator,
    val crashLog: CrashLogRepository,
    @ApplicationScope val appScope: CoroutineScope,
)
