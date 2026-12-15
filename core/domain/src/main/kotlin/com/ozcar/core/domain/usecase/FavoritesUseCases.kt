package com.ozcar.core.domain.usecase

import com.ozcar.core.domain.model.FavoriteApp
import com.ozcar.core.domain.model.InstalledApp
import com.ozcar.core.domain.policy.FavoritesPolicy
import com.ozcar.core.domain.repository.FavoritesRepository
import com.ozcar.core.domain.repository.InstalledAppsRepository
import com.ozcar.core.domain.result.AppError
import com.ozcar.core.domain.result.Outcome
import com.ozcar.core.domain.text.ArabicSearch
import com.ozcar.core.domain.time.Clock
import com.ozcar.core.domain.time.IdGenerator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

/** مفضّلة جاهزة للعرض: السجل مع اسم التطبيق إن كان ما زال مثبتًا. */
data class FavoriteEntry(val favorite: FavoriteApp, val label: String?)

/** يراقب المفضلة الظاهرة بالترتيب، مع أسماء التطبيقات المثبتة. */
class ObserveFavoritesUseCase @Inject constructor(
    private val favorites: FavoritesRepository,
    private val installed: InstalledAppsRepository,
) {
    operator fun invoke(): Flow<List<FavoriteEntry>> =
        combine(favorites.favorites, flow { emit(installed.launchableApps()) }) { favs, apps ->
            val labels = apps.associate { it.packageName to it.label }
            favs.map { FavoriteEntry(it, labels[it.packageName]) }
        }
}

/** يبحث في التطبيقات المثبتة (يتجاهل التشكيل ويطبّع الهمزات)، مرتبة أبجديًا. */
class SearchInstalledAppsUseCase @Inject constructor(private val installed: InstalledAppsRepository) {
    suspend operator fun invoke(query: String): List<InstalledApp> =
        installed.launchableApps().filter { ArabicSearch.matches(it.label, query) }.sortedBy { it.label.lowercase() }
}

/**
 * يضيف تطبيقًا إلى نهاية المفضلة. إن كان محذوفًا ناعمًا من قبل نعيد إحياء سجله نفسه
 * (نفس المعرّف) حتى لا تتكرر السجلات بين الأجهزة.
 */
class AddFavoriteUseCase @Inject constructor(
    private val repo: FavoritesRepository,
    private val installed: InstalledAppsRepository,
    private val policy: FavoritesPolicy,
    private val clock: Clock,
    private val ids: IdGenerator,
) {
    suspend operator fun invoke(packageName: String): Outcome<Unit> {
        if (!installed.isInstalled(packageName)) return Outcome.Failure(AppError.AppNotInstalled(packageName))
        val all = repo.allRecords()
        val visible = all.filterNot { it.deleted }
        if (visible.any { it.packageName == packageName }) return Outcome.Success(Unit)
        if (!policy.canAdd(visible.size)) return Outcome.Failure(AppError.FavoritesLimit(policy.maxFavorites ?: 0))
        val now = clock.nowUtcMillis()
        val revived = all.firstOrNull { it.deleted && it.packageName == packageName }
        val record = revived?.copy(deleted = false, position = visible.size, updatedAt = now)
            ?: FavoriteApp(ids.newId(), packageName, visible.size, now)
        val rest = all.filterNot { it.id == record.id }
        return repo.replaceAll(rest + record)
    }
}

/** يحذف مفضّلة حذفًا ناعمًا ويعيد ترقيم الباقي. يعيد السجل المحذوف لدعم "تراجع". */
class RemoveFavoriteUseCase @Inject constructor(
    private val repo: FavoritesRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(id: String): Outcome<FavoriteApp?> {
        val now = clock.nowUtcMillis()
        val all = repo.allRecords()
        val target = all.firstOrNull { it.id == id && !it.deleted } ?: return Outcome.Success(null)
        val visible = all.filter { !it.deleted && it.id != id }.sortedBy { it.position }
            .mapIndexed { i, r -> if (r.position == i) r else r.copy(position = i, updatedAt = now) }
        val tombstones = all.filter { it.deleted } + target.copy(deleted = true, updatedAt = now)
        return when (val r = repo.replaceAll(visible + tombstones.distinctBy { it.id })) {
            is Outcome.Success -> Outcome.Success(target)
            is Outcome.Failure -> r
        }
    }
}

/** يعيد مفضّلة محذوفة إلى موضعها السابق (زر "تراجع"). */
class RestoreFavoriteUseCase @Inject constructor(
    private val repo: FavoritesRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(removed: FavoriteApp): Outcome<Unit> {
        val now = clock.nowUtcMillis()
        val all = repo.allRecords().filterNot { it.id == removed.id }
        val visible = all.filterNot { it.deleted }.sortedBy { it.position }.toMutableList()
        val index = removed.position.coerceIn(0, visible.size)
        visible.add(index, removed.copy(deleted = false, updatedAt = now))
        val renumbered = visible.mapIndexed { i, r -> if (r.position == i) r else r.copy(position = i, updatedAt = now) }
        return repo.replaceAll(renumbered + all.filter { it.deleted })
    }
}

/** ينقل مفضّلة من موضع إلى آخر (إعادة الترتيب). */
class MoveFavoriteUseCase @Inject constructor(
    private val repo: FavoritesRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(from: Int, to: Int): Outcome<Unit> {
        val all = repo.allRecords()
        val visible = all.filterNot { it.deleted }.sortedBy { it.position }.toMutableList()
        if (from !in visible.indices || to !in visible.indices || from == to) return Outcome.Success(Unit)
        visible.add(to, visible.removeAt(from))
        val now = clock.nowUtcMillis()
        val renumbered = visible.mapIndexed { i, r -> if (r.position == i) r else r.copy(position = i, updatedAt = now) }
        return repo.replaceAll(renumbered + all.filter { it.deleted })
    }
}
