package com.ozcar.feature.car.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import com.ozcar.feature.car.R

/**
 * خدمة أمامية بعمر جلسة السيارة: تمنع النظام (وخاصة One UI) من قتل عملية OzCar
 * وعملية root أثناء البث. لا تعمل إلا أثناء اتصال Android Auto.
 */
class StreamForegroundService : LifecycleService() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(), type)
        return START_NOT_STICKY
    }

    private fun notification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.car_notification_channel), NotificationManager.IMPORTANCE_MIN),
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(com.ozcar.designsystem.R.drawable.ic_directions_car)
            .setContentTitle(getString(R.string.car_app_name))
            .setContentText(getString(R.string.car_notification_text))
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "car_session"
        private const val NOTIFICATION_ID = 7

        fun start(context: Context) = runCatching {
            ContextCompat.startForegroundService(context, Intent(context, StreamForegroundService::class.java))
        }

        fun stop(context: Context) = context.stopService(Intent(context, StreamForegroundService::class.java))
    }
}
