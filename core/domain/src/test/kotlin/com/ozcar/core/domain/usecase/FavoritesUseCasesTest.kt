package com.ozcar.core.domain.usecase

import com.google.common.truth.Truth.assertThat
import com.ozcar.core.domain.model.InstalledApp
import com.ozcar.core.domain.policy.FavoritesPolicy
import com.ozcar.core.domain.result.AppError
import com.ozcar.core.domain.result.Outcome
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class FavoritesUseCasesTest {
    private val maps = InstalledApp("com.maps", "خرائط")
    private val music = InstalledApp("com.music", "Music")
    private val radio = InstalledApp("com.radio", "الإذاعة")
    private val installed = FakeInstalled(maps, music, radio)
    private val clock = FixedClock(5_000)
    private val ids = SeqIds()

    private fun add(repo: FakeFavorites, max: Int? = null) = AddFavoriteUseCase(repo, installed, FavoritesPolicy(max), clock, ids)

    @Test fun `add appends at end with new id and timestamp`() = runTest {
        val repo = FakeFavorites()
        assertThat(add(repo)("com.maps")).isEqualTo(Outcome.Success(Unit))
        assertThat(add(repo)("com.music")).isEqualTo(Outcome.Success(Unit))
        val list = repo.favorites.first()
        assertThat(list.map { it.packageName }).containsExactly("com.maps", "com.music").inOrder()
        assertThat(list.map { it.position }).containsExactly(0, 1).inOrder()
        assertThat(list.first().updatedAt).isEqualTo(5_000)
    }

    @Test fun `add ignores duplicates`() = runTest {
        val repo = FakeFavorites(listOf(fav("a", "com.maps", 0)))
        add(repo)("com.maps")
        assertThat(repo.records.value).hasSize(1)
    }

    @Test fun `add rejects app that is not installed`() = runTest {
        val result = add(FakeFavorites())("com.ghost")
        assertThat(result).isEqualTo(Outcome.Failure(AppError.AppNotInstalled("com.ghost")))
    }

    @Test fun `add respects limit`() = runTest {
        val repo = FakeFavorites(listOf(fav("a", "com.maps", 0)))
        assertThat(add(repo, max = 1)("com.music")).isEqualTo(Outcome.Failure(AppError.FavoritesLimit(1)))
    }

    @Test fun `add revives tombstone with same id`() = runTest {
        val repo = FakeFavorites(listOf(fav("old", "com.maps", 0, deleted = true)))
        add(repo)("com.maps")
        assertThat(repo.records.value).containsExactly(fav("old", "com.maps", 0, 5_000))
    }

    @Test fun `remove soft deletes and renumbers, restore puts it back`() = runTest {
        val repo = FakeFavorites(listOf(fav("a", "com.maps", 0), fav("b", "com.music", 1), fav("c", "com.radio", 2)))
        val removed = RemoveFavoriteUseCase(repo, clock)("a")
        val item = (removed as Outcome.Success).value!!
        assertThat(repo.favorites.first().map { it.id to it.position }).containsExactly("b" to 0, "c" to 1).inOrder()
        assertThat(repo.records.value.single { it.id == "a" }.deleted).isTrue()

        RestoreFavoriteUseCase(repo, clock)(item)
        assertThat(repo.favorites.first().map { it.id }).containsExactly("a", "b", "c").inOrder()
        assertThat(repo.records.value).hasSize(3)
    }

    @Test fun `remove unknown id returns null`() = runTest {
        val repo = FakeFavorites()
        assertThat(RemoveFavoriteUseCase(repo, clock)("x")).isEqualTo(Outcome.Success(null))
    }

    @Test fun `move reorders and ignores invalid indices`() = runTest {
        val repo = FakeFavorites(listOf(fav("a", "com.maps", 0), fav("b", "com.music", 1), fav("c", "com.radio", 2)))
        val move = MoveFavoriteUseCase(repo, clock)
        move(2, 0)
        assertThat(repo.favorites.first().map { it.id }).containsExactly("c", "a", "b").inOrder()
        move(0, 9)
        move(1, 1)
        assertThat(repo.favorites.first().map { it.id }).containsExactly("c", "a", "b").inOrder()
    }

    @Test fun `observe attaches labels and null for uninstalled`() = runTest {
        val repo = FakeFavorites(listOf(fav("a", "com.maps", 0), fav("z", "com.gone", 1)))
        val entries = ObserveFavoritesUseCase(repo, installed)().first()
        assertThat(entries.map { it.label }).containsExactly("خرائط", null).inOrder()
    }

    @Test fun `search normalizes arabic and sorts`() = runTest {
        val search = SearchInstalledAppsUseCase(installed)
        assertThat(search("الاذاعه").map { it.packageName }).containsExactly("com.radio")
        assertThat(search("").map { it.label }).containsExactly("Music", "الإذاعة", "خرائط").inOrder()
    }
}
