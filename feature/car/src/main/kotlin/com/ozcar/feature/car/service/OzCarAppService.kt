package com.ozcar.feature.car.service

import android.content.pm.ApplicationInfo
import androidx.car.app.CarAppService
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator
import com.ozcar.feature.car.CarDependencies
import com.ozcar.feature.car.OzCarSession
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * نقطة دخول Android Auto. في نسخة التطوير نقبل أي مضيف (لمحاكي وحدة الرأس DHU)،
 * وفي الإصدار نقبل فقط مضيفي Google الموقّعين المعروفين (قائمة المكتبة الرسمية).
 */
@AndroidEntryPoint
class OzCarAppService : CarAppService() {
    @Inject lateinit var deps: CarDependencies

    override fun createHostValidator(): HostValidator {
        val debuggable = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        return if (debuggable) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            HostValidator.Builder(applicationContext)
                .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
                .build()
        }
    }

    override fun onCreateSession(): Session = OzCarSession(deps)
}
