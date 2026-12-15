package com.ozcar.core.data.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.ozcar.core.domain.di.IoDispatcher
import com.ozcar.core.domain.model.InstalledApp
import com.ozcar.core.domain.repository.InstalledAppsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** التطبيقات القابلة للتشغيل من مشغّل الهاتف، باستثناء OzCar نفسه. */
@Singleton
class PackageManagerAppsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val io: CoroutineDispatcher,
) : InstalledAppsRepository {

    override suspend fun launchableApps(): List<InstalledApp> = withContext(io) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { (pkg, _) -> pkg != context.packageName }
            .distinctBy { it.first }
            .map { (pkg, label) -> InstalledApp(pkg, label) }
    }

    override suspend fun isInstalled(packageName: String): Boolean = withContext(io) {
        context.packageManager.getLaunchIntentForPackage(packageName) != null
    }
}
