package com.ozcar.feature.car.screen

import android.graphics.Bitmap
import androidx.car.app.CarContext
import androidx.car.app.model.Action
import androidx.car.app.model.CarIcon
import androidx.core.graphics.drawable.IconCompat
import com.ozcar.core.domain.result.AppError
import com.ozcar.feature.car.R

/** أيقونة سيارة من مورد متجه (يلوّنها المضيف حسب الوضع النهاري/الليلي). */
internal fun CarContext.icon(res: Int): CarIcon = CarIcon.Builder(IconCompat.createWithResource(this, res)).build()

/** أيقونة سيارة من صورة نقطية (أيقونات التطبيقات بألوانها الأصلية). */
internal fun bitmapIcon(bitmap: Bitmap): CarIcon = CarIcon.Builder(IconCompat.createWithBitmap(bitmap)).build()

/** زر بأيقونة ووصف للقارئ الصوتي. */
internal fun CarContext.iconAction(res: Int, label: Int, onClick: () -> Unit): Action =
    Action.Builder()
        .setIcon(icon(res))
        .setTitle(getString(label))
        .setOnClickListener(onClick)
        .build()

/** نص الخطأ المناسب لكل نوع خطأ. */
internal fun CarContext.errorText(error: AppError?): String = getString(
    when (error) {
        AppError.RootUnavailable -> R.string.car_error_root_unavailable
        AppError.RootDenied -> R.string.car_error_root_denied
        AppError.RootDaemonLost -> R.string.car_error_daemon
        AppError.DisplayFailed -> R.string.car_error_display
        is AppError.LaunchFailed -> R.string.car_error_launch
        is AppError.AppNotInstalled -> R.string.car_error_not_installed
        else -> R.string.car_error_generic
    },
)
