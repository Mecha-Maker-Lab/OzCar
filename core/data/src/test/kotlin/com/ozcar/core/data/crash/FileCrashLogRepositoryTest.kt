package com.ozcar.core.data.crash

import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FileCrashLogRepositoryTest {
    private fun TestScope.repo() = FileCrashLogRepository(
        ApplicationProvider.getApplicationContext(),
        StandardTestDispatcher(testScheduler),
        "1.0.0",
    )

    @Test fun `record keeps trace without exception messages`() = runTest {
        val repo = repo()
        repo.clear()
        repo.recordScreen("home")
        repo.recordScreen("settings")
        repo.record(IllegalStateException("كلمة سرية من المستخدم", RuntimeException("سر آخر")))
        val all = repo.all()
        assertThat(all).hasSize(1)
        with(all.single()) {
            assertThat(appVersion).isEqualTo("1.0.0")
            assertThat(lastScreens).containsExactly("home", "settings").inOrder()
            assertThat(stackTrace).contains("java.lang.IllegalStateException")
            assertThat(stackTrace).contains("Caused by: java.lang.RuntimeException")
            assertThat(stackTrace).doesNotContain("سر")
        }
        val text = repo.asText()
        assertThat(text).contains("home > settings")
        assertThat(text).doesNotContain("سر")
    }

    @Test fun `keeps last five crashes and clears`() = runTest {
        val repo = repo()
        repo.clear()
        repeat(7) {
            repo.record(RuntimeException())
            Thread.sleep(2) // أسماء الملفات تعتمد على الوقت بالملّي ثانية
        }
        assertThat(repo.all()).hasSize(5)
        repo.clear()
        assertThat(repo.all()).isEmpty()
        assertThat(repo.asText()).isEmpty()
    }

    @Test fun `last screens capped at eight`() = runTest {
        val repo = repo()
        repo.clear()
        repeat(12) { repo.recordScreen("s$it") }
        repo.record(RuntimeException())
        assertThat(repo.all().single().lastScreens).hasSize(8)
        assertThat(repo.all().single().lastScreens.first()).isEqualTo("s4")
    }
}
