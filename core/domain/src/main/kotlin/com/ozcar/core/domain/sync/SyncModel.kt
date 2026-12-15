package com.ozcar.core.domain.sync

import com.ozcar.core.domain.model.AppSettings
import com.ozcar.core.domain.model.FavoriteApp

/**
 * محتوى ملف المزامنة في Google Drive للمستخدم.
 * [formatVersion] يسمح بتطوير الصيغة: الإصدارات الأحدث تبقى متوافقة مع القديمة،
 * والإصدار القديم من التطبيق الذي يقابل صيغة أحدث يطلب التحديث بدل إفساد البيانات.
 */
data class SyncDocument(
    val formatVersion: Int,
    val favorites: List<FavoriteApp>,
    val settings: SyncedSettings,
)

/**
 * الإعدادات التي تُزامن (لا تشمل حالة الجلسة أو الشراء أو ما يخص الجهاز).
 * تُعامل كسجل واحد بتاريخ تعديل واحد [updatedAt].
 */
data class SyncedSettings(
    val language: String,
    val themeMode: String,
    val darkStyle: String,
    val inputMethods: Set<String>,
    val updatedAt: Long,
) {
    companion object {
        fun from(s: AppSettings) = SyncedSettings(
            language = s.language.name,
            themeMode = s.themeMode.name,
            darkStyle = s.darkStyle.name,
            inputMethods = s.inputMethods.map { it.name }.toSet(),
            updatedAt = s.settingsUpdatedAt,
        )
    }
}

/** إصدار صيغة المزامنة الذي يفهمه هذا الإصدار من التطبيق. */
const val SYNC_FORMAT_VERSION = 1
