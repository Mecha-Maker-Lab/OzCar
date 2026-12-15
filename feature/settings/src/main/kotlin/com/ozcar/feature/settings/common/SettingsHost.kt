package com.ozcar.feature.settings.common

/**
 * إجراءات ينفّذها تطبيق :app لأنها تحتاج Activity أو مكتبات خارجية (Google Sign-In، الإعلانات، المشاركة).
 * الميزة لا تعرف التفاصيل؛ تطلب فقط.
 */
interface SettingsHost {
    /** يطلب إذن الوصول إلى مجلد التطبيق المخفي في Drive. يعيد true عند النجاح. */
    suspend fun connectDrive(): Boolean
    fun shareApp()
    fun contact(crashLog: String?)
    fun openMoreApps()
    fun openPrivacyPolicy()
    fun openLicenses()

    /** خيارات خصوصية الإعلانات (نموذج UMP من Google). */
    fun openAdPrivacyOptions()

    /** يعرض الإعلان الاختياري بمكافأة. يعيد true إن شاهده المستخدم حتى النهاية. */
    suspend fun showRewardedAd(): Boolean

    /** يطلب إذن الميكروفون. يعيد true إن مُنح. */
    suspend fun requestMicPermission(): Boolean
    fun hasMicPermission(): Boolean
    val versionName: String
}
