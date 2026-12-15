package com.ozcar.core.domain.sync

import com.ozcar.core.domain.model.FavoriteApp
import com.ozcar.core.domain.result.AppError
import com.ozcar.core.domain.result.Outcome
import javax.inject.Inject

/**
 * دمج النسخة المحلية مع نسخة Drive:
 * - آخر كتابة تفوز لكل سجل حسب updatedAt (UTC)؛ عند التساوي تفوز النسخة المحلية؛
 * - سجلات الحذف (tombstones) تبقى 30 يومًا ثم تُحذف نهائيًا؛
 * - صيغة أحدث من المدعومة = خطأ يطلب تحديث التطبيق، ولا نلمس البيانات.
 */
class SyncMerger @Inject constructor() {

    fun merge(local: SyncDocument, remote: SyncDocument?, now: Long): Outcome<SyncDocument> {
        if (remote == null) return Outcome.Success(purge(local, now))
        if (remote.formatVersion > SYNC_FORMAT_VERSION) {
            return Outcome.Failure(AppError.SyncFormatTooNew(remote.formatVersion))
        }
        val byId = LinkedHashMap<String, FavoriteApp>()
        (remote.favorites + local.favorites).forEach { record ->
            val existing = byId[record.id]
            if (existing == null || record.updatedAt >= existing.updatedAt) byId[record.id] = record
        }
        val settings = if (remote.settings.updatedAt > local.settings.updatedAt) remote.settings else local.settings
        val merged = SyncDocument(SYNC_FORMAT_VERSION, normalizePositions(byId.values.toList()), settings)
        return Outcome.Success(purge(merged, now))
    }

    /** يحذف سجلات الحذف الأقدم من 30 يومًا. */
    private fun purge(doc: SyncDocument, now: Long): SyncDocument =
        doc.copy(favorites = doc.favorites.filterNot { it.deleted && now - it.updatedAt > TOMBSTONE_TTL_MS })

    /**
     * يعيد ترقيم المواضع الظاهرة 0..n-1 بلا تكرار، مع إبقاء نفس الترتيب النسبي
     * (الموضع ثم تاريخ التعديل ثم المعرّف لثبات النتيجة على كل الأجهزة).
     */
    private fun normalizePositions(records: List<FavoriteApp>): List<FavoriteApp> {
        val (deleted, visible) = records.partition { it.deleted }
        val ordered = visible.sortedWith(compareBy<FavoriteApp>({ it.position }, { it.updatedAt }, { it.id }))
        // إزالة التكرار: نفس التطبيق مضاف من جهازين بمعرفين مختلفين → نُبقي الأحدث
        val seen = HashSet<String>()
        val unique = ordered.sortedByDescending { it.updatedAt }.filter { seen.add(it.packageName) }.toSet()
        val result = ordered.filter { it in unique }.mapIndexed { i, r -> if (r.position == i) r else r.copy(position = i) }
        return result + deleted
    }

    companion object {
        const val TOMBSTONE_TTL_MS = 30L * 24 * 60 * 60 * 1000
    }
}
