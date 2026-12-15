package com.ozcar.core.data.sync

import com.ozcar.core.domain.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import javax.inject.Inject

/**
 * Drive REST v3 مباشرة عبر HttpURLConnection (بلا مكتبة عميل ثقيلة).
 * كل الملفات داخل appDataFolder: مخفية عن المستخدم ولا يراها أي تطبيق آخر.
 */
class HttpDriveApi @Inject constructor(
    private val tokens: AccessTokenProvider,
    @IoDispatcher private val io: CoroutineDispatcher,
) : DriveApi {

    override suspend fun list(): List<RemoteFile> = withContext(io) {
        val q = URLEncoder.encode("name contains '${SyncCodec.PREFIX}' and trashed = false", "UTF-8")
        val body = request("GET", "$FILES?spaces=appDataFolder&fields=files(id,name)&orderBy=name%20desc&pageSize=50&q=$q")
        json.decodeFromString<FileList>(String(body)).files.map { RemoteFile(it.id, it.name) }
    }

    override suspend fun download(id: String): ByteArray = withContext(io) { request("GET", "$FILES/$id?alt=media") }

    override suspend fun upload(name: String, bytes: ByteArray): RemoteFile = withContext(io) {
        val boundary = "ozcar-" + UUID.randomUUID()
        val meta = """{"name":"$name","parents":["appDataFolder"]}"""
        val payload = buildString {
            append("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n")
            append("--$boundary\r\nContent-Type: application/gzip\r\n\r\n")
        }.toByteArray() + bytes + "\r\n--$boundary--\r\n".toByteArray()
        val body = request("POST", "$UPLOAD?uploadType=multipart&fields=id,name", payload, "multipart/related; boundary=$boundary")
        json.decodeFromString<FileDto>(String(body)).let { RemoteFile(it.id, it.name) }
    }

    override suspend fun delete(id: String) {
        withContext(io) { request("DELETE", "$FILES/$id") }
    }

    /** طلب HTTPS مع رمز الوصول، وتحويل رموز الحالة إلى أنواع [DriveException]. */
    private suspend fun request(method: String, url: String, body: ByteArray? = null, contentType: String? = null): ByteArray {
        val token = tokens.token() ?: throw DriveException(DriveException.Kind.AUTH)
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", contentType)
            }
        }
        try {
            body?.let { b -> conn.outputStream.use { it.write(b) } }
            val code = conn.responseCode
            if (code in HTTP_OK_RANGE) return conn.inputStream.use { it.readBytes() }
            val error = conn.errorStream?.use { String(it.readBytes()) }.orEmpty()
            throw when {
                code == HTTP_UNAUTHORIZED -> DriveException(DriveException.Kind.AUTH)
                code == HTTP_FORBIDDEN && error.contains("storageQuotaExceeded") -> DriveException(DriveException.Kind.QUOTA)
                code == HTTP_FORBIDDEN -> DriveException(DriveException.Kind.AUTH)
                else -> DriveException(DriveException.Kind.OTHER, "http $code")
            }
        } catch (e: IOException) {
            throw DriveException(DriveException.Kind.NETWORK, e.javaClass.simpleName)
        } finally {
            conn.disconnect()
        }
    }

    @Serializable private data class FileDto(val id: String, val name: String)

    @Serializable private data class FileList(val files: List<FileDto> = emptyList())

    private companion object {
        const val FILES = "https://www.googleapis.com/drive/v3/files"
        const val UPLOAD = "https://www.googleapis.com/upload/drive/v3/files"
        const val TIMEOUT_MS = 20_000
        const val HTTP_UNAUTHORIZED = 401
        const val HTTP_FORBIDDEN = 403
        val HTTP_OK_RANGE = 200..299
        val json = Json { ignoreUnknownKeys = true }
    }
}
