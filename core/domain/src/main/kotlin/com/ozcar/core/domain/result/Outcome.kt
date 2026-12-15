package com.ozcar.core.domain.result

/**
 * نتيجة أي عملية تعبر بين الطبقات: نجاح بقيمة أو فشل بنوع خطأ محدد.
 * لا نرمي استثناءات بين الطبقات أبدًا؛ كل طبقة تحوّل استثناءاتها إلى [AppError].
 */
sealed interface Outcome<out T> {
    data class Success<T>(val value: T) : Outcome<T>
    data class Failure(val error: AppError) : Outcome<Nothing>
}

/** أنواع الأخطاء المعروفة في التطبيق، ولكل نوع رسالة وزر تصحيح في الواجهة. */
sealed interface AppError {
    /** لا يوجد مزوّد root على الهاتف. */
    data object RootUnavailable : AppError

    /** رفض المستخدم أو مدير root منح الصلاحية. */
    data object RootDenied : AppError

    /** عملية root (daemon) توقفت أو لم تستجب. */
    data object RootDaemonLost : AppError

    /** تعذّر إنشاء الشاشة الافتراضية. */
    data object DisplayFailed : AppError

    /** التطبيق المطلوب لم يعد مثبتًا. */
    data class AppNotInstalled(val packageName: String) : AppError

    /** تعذّر تشغيل التطبيق على الشاشة الافتراضية. */
    data class LaunchFailed(val packageName: String) : AppError

    /** لا اتصال بالشبكة. */
    data object Offline : AppError

    /** مساحة التخزين ممتلئة (الهاتف أو Drive). */
    data object StorageFull : AppError

    /** أُلغي وصول التطبيق إلى حساب Google. */
    data object AuthRevoked : AppError

    /** ملف المزامنة بصيغة أحدث من هذا الإصدار: يجب تحديث التطبيق. */
    data class SyncFormatTooNew(val remoteVersion: Int) : AppError

    /** وصلنا إلى الحد الأقصى للمفضلة. */
    data class FavoritesLimit(val max: Int) : AppError

    /** خطأ غير متوقع (التفاصيل التقنية في سجل الأعطال المحلي فقط). */
    data class Unexpected(val technical: String) : AppError
}

/** يحوّل قيمة النجاح، ويمرر الفشل كما هو. */
inline fun <T, R> Outcome<T>.map(transform: (T) -> R): Outcome<R> = when (this) {
    is Outcome.Success -> Outcome.Success(transform(value))
    is Outcome.Failure -> this
}

/** القيمة عند النجاح أو null عند الفشل. */
fun <T> Outcome<T>.getOrNull(): T? = (this as? Outcome.Success)?.value
