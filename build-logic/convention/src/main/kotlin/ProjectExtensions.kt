import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType

/** الوصول إلى كتالوج الإصدارات من داخل إضافات الاتفاقيات. */
internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

/** ثوابت المنصة المشتركة لكل الوحدات. */
internal object Sdk {
    // نترجم على أحدث واجهة مستقرة، ونستهدف متطلب Google Play الحالي، والحد الأدنى Android 10 حسب طلب OzCar
    const val COMPILE = 37
    const val TARGET = 36
    const val MIN = 29
}
