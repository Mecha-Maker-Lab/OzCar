package com.ozcar.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.ozcar.app.crash.CrashGuard
import com.ozcar.app.crash.Telemetry
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/** نقطة بداية التطبيق: معالج الأعطال، القياس الاختياري، وWorkManager عبر Hilt. */
@HiltAndroidApp
class OzCarApp :
    Application(),
    Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory

    @Inject lateinit var crashGuard: CrashGuard

    @Inject lateinit var telemetry: Telemetry

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        // معالج الأعطال أولًا حتى يلتقط أي عطل أثناء البدء
        crashGuard.install()
        telemetry.init()
        crashGuard.onAppStart()
    }
}
