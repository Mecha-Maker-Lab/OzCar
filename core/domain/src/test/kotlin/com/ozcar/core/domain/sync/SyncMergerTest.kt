package com.ozcar.core.domain.sync

import com.google.common.truth.Truth.assertThat
import com.ozcar.core.domain.model.AppSettings
import com.ozcar.core.domain.result.AppError
import com.ozcar.core.domain.result.Outcome
import com.ozcar.core.domain.usecase.fav
import org.junit.Test

class SyncMergerTest {
    private val merger = SyncMerger()
    private val day = 24L * 60 * 60 * 1000
    private fun settings(at: Long, theme: String = "SYSTEM") = SyncedSettings.from(AppSettings()).copy(themeMode = theme, updatedAt = at)
    private fun doc(vararg f: com.ozcar.core.domain.model.FavoriteApp, s: SyncedSettings = settings(0), v: Int = SYNC_FORMAT_VERSION) =
        SyncDocument(v, f.toList(), s)

    private fun Outcome<SyncDocument>.ok() = (this as Outcome.Success).value

    @Test fun `no remote keeps local`() {
        val local = doc(fav("a", "p.a", 0))
        assertThat(merger.merge(local, null, 0).ok()).isEqualTo(local)
    }

    @Test fun `newer record wins, local wins ties`() {
        val local = doc(fav("a", "p.a", 0, updated = 10), fav("b", "p.b", 1, updated = 5))
        val remote = doc(fav("a", "p.a", 0, updated = 20, deleted = true), fav("b", "p.b", 1, updated = 5, deleted = true))
        val merged = merger.merge(local, remote, 30).ok()
        assertThat(merged.favorites.single { it.id == "a" }.deleted).isTrue()
        assertThat(merged.favorites.single { it.id == "b" }.deleted).isFalse()
    }

    @Test fun `settings last write wins`() {
        val merged = merger.merge(doc(s = settings(10, "LIGHT")), doc(s = settings(20, "DARK")), 30).ok()
        assertThat(merged.settings.themeMode).isEqualTo("DARK")
        val tie = merger.merge(doc(s = settings(10, "LIGHT")), doc(s = settings(10, "DARK")), 30).ok()
        assertThat(tie.settings.themeMode).isEqualTo("LIGHT")
    }

    @Test fun `union of devices renumbers positions and dedupes same package`() {
        val local = doc(fav("a", "p.a", 0, 1), fav("x1", "p.x", 1, 5))
        val remote = doc(fav("b", "p.b", 0, 2), fav("x2", "p.x", 1, 9))
        val visible = merger.merge(local, remote, 10).ok().favorites.filterNot { it.deleted }
        assertThat(visible.map { it.position }).containsExactly(0, 1, 2).inOrder()
        assertThat(visible.map { it.packageName }).containsNoDuplicates()
        assertThat(visible.single { it.packageName == "p.x" }.id).isEqualTo("x2")
    }

    @Test fun `old tombstones purged after 30 days`() {
        val now = 100 * day
        val local = doc(fav("old", "p.o", 0, now - 31 * day, deleted = true), fav("new", "p.n", 0, now - day, deleted = true))
        val merged = merger.merge(local, doc(), now).ok()
        assertThat(merged.favorites.map { it.id }).containsExactly("new")
    }

    @Test fun `newer format refuses to merge`() {
        val result = merger.merge(doc(), doc(v = SYNC_FORMAT_VERSION + 1), 0)
        assertThat(result).isEqualTo(Outcome.Failure(AppError.SyncFormatTooNew(SYNC_FORMAT_VERSION + 1)))
    }
}
