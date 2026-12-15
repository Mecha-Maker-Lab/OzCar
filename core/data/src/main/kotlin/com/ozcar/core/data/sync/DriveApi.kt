package com.ozcar.core.data.sync

/** ملف في مجلد التطبيق المخفي (appDataFolder) في Drive الخاص بالمستخدم. */
data class RemoteFile(val id: String, val name: String)

/** أنواع أعطال Drive التي نحوّلها إلى أخطاء مجال مفهومة. */
class DriveException(val kind: Kind, message: String? = null) : Exception(message) {
    enum class Kind { AUTH, QUOTA, NETWORK, OTHER }
}

/**
 * عمليات Drive التي تحتاجها المزامنة فقط. تنفيذ حقيقي عبر REST، وتنفيذ وهمي في الاختبارات
 * يحاكي التعارض وانقطاع الشبكة وامتلاء المساحة وسحب الإذن.
 */
interface DriveApi {
    suspend fun list(): List<RemoteFile>
    suspend fun download(id: String): ByteArray
    suspend fun upload(name: String, bytes: ByteArray): RemoteFile
    suspend fun delete(id: String)
}

/** يوفّر رمز وصول Google لنطاق drive.appdata. null = لا إذن (سُحب أو لم يُمنح). */
fun interface AccessTokenProvider {
    suspend fun token(): String?
}
