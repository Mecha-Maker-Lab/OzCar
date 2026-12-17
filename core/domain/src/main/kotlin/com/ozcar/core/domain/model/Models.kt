package com.ozcar.core.domain.model

/**
 * تطبيق مفضّل يظهر في شبكة شاشة السيارة.
 * [id] معرّف UUID ثابت للمزامنة، و[updatedAt] بالتوقيت العالمي UTC (ملي ثانية)،
 * و[deleted] علامة حذف ناعم (tombstone) تبقى حتى تراها كل الأجهزة.
 */
data class FavoriteApp(val id: String, val packageName: String, val position: Int, val updatedAt: Long, val deleted: Boolean = false)

/** تطبيق مثبّت على الهاتف ويمكن تشغيله. */
data class InstalledApp(val packageName: String, val label: String)

/** لغة الواجهة؛ تتبع لغة الهاتف افتراضيًا (SYSTEM)، ويمكن فرض العربية أو الإنجليزية. */
enum class AppLanguage(val tag: String) { SYSTEM(""), ARABIC("ar"), ENGLISH("en") }

/** مظهر الهاتف: يتبع النظام افتراضيًا. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** نمط الوضع الداكن: أسود خالص افتراضيًا. */
enum class DarkStyle { PURE_BLACK, SOFT_BLACK }

/** طرق إدخال النص في التطبيق المفتوح على شاشة السيارة. */
enum class InputMethod {
    /** (A) لوحة مفاتيح على شاشة السيارة. */
    CAR_KEYBOARD,

    /** (B) لوحة مفاتيح الهاتف. */
    PHONE_KEYBOARD,

    /** (C) الإدخال الصوتي. */
    VOICE,
}

/** إعدادات المستخدم كاملة. */
data class AppSettings(
    val language: AppLanguage = AppLanguage.SYSTEM,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val darkStyle: DarkStyle = DarkStyle.PURE_BLACK,
    val inputMethods: Set<InputMethod> = setOf(InputMethod.PHONE_KEYBOARD),
    val debugOverlay: Boolean = false,
    val syncEnabled: Boolean = false,
    val lastSyncAt: Long? = null,
    val welcomeSeen: Boolean = false,
    val settingsUpdatedAt: Long = 0L,
)

/** حالة صلاحية root على الهاتف. */
enum class RootState { UNKNOWN, CHECKING, GRANTED, DENIED, UNAVAILABLE }

/**
 * مصدر الصلاحية الفعلي: root كامل، أو Shizuku (صلاحية ADB بلا root).
 * مع Shizuku لا تُعرض التطبيقات المحمية (FLAG_SECURE) ولا تُفعَّل إعدادات مطوّر Android Auto تلقائيًا.
 */
enum class AccessMode { ROOT, SHIZUKU }

/** أبعاد سطح شاشة السيارة كما يرسلها Android Auto. */
data class SurfaceSpec(val width: Int, val height: Int, val dpi: Int)

/** مواصفات الشاشة الافتراضية التي ننشئها فوق سطح السيارة. */
data class DisplaySpec(val width: Int, val height: Int, val dpi: Int, val fps: Int)

/** معلومات طبقة التصحيح (FPS والدقة ومعرّف الشاشة). */
data class DebugInfo(val displayId: Int, val width: Int, val height: Int, val fps: Float)

/** حالة التطبيق المحلية (لا تُزامن): عدّاد الجلسات، مكافأة الإعلانات، الأعطال المتتالية عند البدء. */
data class AppState(
    val sessionCount: Int = 0,
    val adFreeUntil: Long = 0L,
    val consecutiveStartupCrashes: Int = 0,
    val pendingCrashReport: Boolean = false,
    val syncError: SyncErrorKind? = null,
)

/** آخر خطأ مزامنة يُعرض في الإعدادات مع زر تصحيح. */
enum class SyncErrorKind { OFFLINE, AUTH_REVOKED, STORAGE_FULL, UPDATE_REQUIRED, OTHER }

/** سجل عطل محلي: بيانات تقنية فقط، ولا أي نص كتبه المستخدم. */
data class CrashRecord(val timeUtc: Long, val appVersion: String, val device: String, val apiLevel: Int, val lastScreens: List<String>, val stackTrace: String)
