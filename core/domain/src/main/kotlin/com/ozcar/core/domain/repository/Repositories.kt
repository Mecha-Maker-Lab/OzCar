package com.ozcar.core.domain.repository

import com.ozcar.core.domain.model.AccessMode
import com.ozcar.core.domain.model.AppSettings
import com.ozcar.core.domain.model.DisplaySpec
import com.ozcar.core.domain.model.FavoriteApp
import com.ozcar.core.domain.model.InstalledApp
import com.ozcar.core.domain.model.RootState
import com.ozcar.core.domain.result.Outcome
import com.ozcar.core.domain.touch.TouchCommand
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** مخزن الإعدادات (DataStore في طبقة البيانات). */
interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun update(transform: (AppSettings) -> AppSettings): Outcome<Unit>
    suspend fun clear(): Outcome<Unit>
}

/** مخزن المفضلة، مع سجلات الحذف الناعم للمزامنة. */
interface FavoritesRepository {
    /** المفضلة الظاهرة (بلا المحذوفة) مرتبة حسب الموضع. */
    val favorites: Flow<List<FavoriteApp>>

    /** كل السجلات بما فيها المحذوفة (للمزامنة). */
    suspend fun allRecords(): List<FavoriteApp>

    /** يستبدل كل السجلات دفعة واحدة (كتابة ذرية). */
    suspend fun replaceAll(records: List<FavoriteApp>): Outcome<Unit>

    suspend fun clear(): Outcome<Unit>
}

/** التطبيقات المثبتة القابلة للتشغيل. */
interface InstalledAppsRepository {
    suspend fun launchableApps(): List<InstalledApp>
    suspend fun isInstalled(packageName: String): Boolean
}

/**
 * بوابة العمليات المميّزة: كل ما يحتاج صلاحية root أو Shizuku يمر من هنا.
 * التطبيق في طبقة البيانات/الجذر عبر عملية منفصلة تعمل بـ app_process.
 */
interface RootGateway {
    val state: Flow<RootState>

    /** مصدر الصلاحية الحالي، أو null قبل منحها. */
    val mode: Flow<AccessMode?> get() = flowOf(null)

    /** يطلب الصلاحية ويشغّل عملية الجذر إن لم تكن تعمل. */
    suspend fun ensureRunning(): Outcome<Unit>

    /** ينشئ شاشة افتراضية آمنة تعرض على السطح المعطى (يُمرَّر من طبقة السيارة كـ Any لتبقى الطبقة خالصة). */
    suspend fun createDisplay(surface: Any, spec: DisplaySpec, imeOnDisplay: Boolean): Outcome<Int>

    suspend fun releaseDisplay(displayId: Int): Outcome<Unit>

    suspend fun launch(packageName: String, displayId: Int): Outcome<Unit>

    suspend fun inject(displayId: Int, command: TouchCommand): Outcome<Unit>

    /** ينقل مهمة التطبيق إلى الشاشة الرئيسية للهاتف. */
    suspend fun moveToPhone(packageName: String, displayId: Int): Outcome<Unit>

    suspend fun isProcessAlive(packageName: String): Boolean

    /** يلصق نصًا في الحقل المركّز على الشاشة (للإدخال الصوتي ولوحة مفاتيح السيارة). */
    suspend fun pasteText(displayId: Int, text: String): Outcome<Unit>

    /** يفعّل إعدادات مطوّر Android Auto و"مصادر غير معروفة". */
    suspend fun enableAndroidAutoDeveloperSettings(): Outcome<Unit>

    /** يستثني التطبيق من تحسين البطارية ومن قتل الخلفية (One UI). */
    suspend fun exemptFromBatteryOptimization(packageName: String): Outcome<Unit>

    /** يمنح OzCar إذن الرسم فوق التطبيقات لطبقة التصحيح. */
    suspend fun grantOverlayPermission(packageName: String): Outcome<Unit>
}

/** حالة التطبيق المحلية. */
interface AppStateRepository {
    val state: Flow<com.ozcar.core.domain.model.AppState>
    suspend fun update(transform: (com.ozcar.core.domain.model.AppState) -> com.ozcar.core.domain.model.AppState)
}

/** سجل الأعطال المحلي (آخر 5 أعطال). */
interface CrashLogRepository {
    fun recordScreen(name: String)
    fun record(throwable: Throwable)
    suspend fun all(): List<com.ozcar.core.domain.model.CrashRecord>
    suspend fun asText(): String
    suspend fun clear()
}

/** المزامنة الاختيارية مع Google Drive الخاص بالمستخدم. */
interface SyncRepository {
    /** مزامنة كاملة: تنزيل، دمج، حفظ محلي، رفع. */
    suspend fun syncNow(): Outcome<Unit>

    /** يحذف كل ملفات OzCar من مجلد التطبيق المخفي في Drive. */
    suspend fun deleteRemote(): Outcome<Unit>

    /** يجدول مزامنة مؤجلة قليلًا بعد كل تغيير (مع شرط الشبكة). */
    fun scheduleDebounced()
}
