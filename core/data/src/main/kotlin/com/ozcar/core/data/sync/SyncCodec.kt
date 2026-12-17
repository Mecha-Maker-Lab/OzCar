package com.ozcar.core.data.sync

import com.ozcar.core.domain.model.FavoriteApp
import com.ozcar.core.domain.sync.SyncDocument
import com.ozcar.core.domain.sync.SyncedSettings
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * ترميز ملف المزامنة: JSON مضغوط بـ gzip. الحقول المجهولة (من صيغة أحدث متوافقة) تُتجاهل،
 * و[formatVersion] يُقرأ دائمًا أولًا ليقرر التطبيق إن كان يفهم الصيغة.
 */
object SyncCodec {
    const val PREFIX = "ozcar_sync_"
    const val SUFFIX = ".json.gz"
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun fileName(timeUtc: Long) = "$PREFIX${timeUtc.toString().padStart(TIME_DIGITS, '0')}$SUFFIX"

    fun encode(doc: SyncDocument): ByteArray {
        val dto = Dto(
            formatVersion = doc.formatVersion,
            favorites = doc.favorites.map { FavDto(it.id, it.packageName, it.position, it.updatedAt, it.deleted) },
            settings = doc.settings.let { SetDto(it.language, it.themeMode, it.darkStyle, it.inputMethods.toList(), it.updatedAt) },
        )
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(json.encodeToString(dto).toByteArray()) }
        return out.toByteArray()
    }

    fun decode(bytes: ByteArray): SyncDocument {
        val text = GZIPInputStream(ByteArrayInputStream(bytes)).use { String(it.readBytes()) }
        val dto = json.decodeFromString<Dto>(text)
        return SyncDocument(
            formatVersion = dto.formatVersion,
            favorites = dto.favorites.map { FavoriteApp(it.id, it.packageName, it.position, it.updatedAt, it.deleted) },
            settings = SyncedSettings(
                dto.settings.language,
                dto.settings.themeMode,
                dto.settings.darkStyle,
                dto.settings.inputMethods.toSet(),
                dto.settings.updatedAt,
            ),
        )
    }

    @Serializable
    private data class Dto(val formatVersion: Int, val favorites: List<FavDto> = emptyList(), val settings: SetDto)

    @Serializable
    private data class FavDto(val id: String, val packageName: String, val position: Int, val updatedAt: Long, val deleted: Boolean = false)

    @Serializable
    private data class SetDto(
        val language: String,
        val themeMode: String,
        val darkStyle: String,
        val inputMethods: List<String> = emptyList(),
        val updatedAt: Long = 0L,
    )

    private const val TIME_DIGITS = 15
}
