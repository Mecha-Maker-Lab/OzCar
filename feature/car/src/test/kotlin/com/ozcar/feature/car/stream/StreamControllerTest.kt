package com.ozcar.feature.car.stream

import com.google.common.truth.Truth.assertThat
import com.ozcar.core.domain.display.DisplaySpecCalculator
import com.ozcar.core.domain.model.AppSettings
import com.ozcar.core.domain.model.DisplaySpec
import com.ozcar.core.domain.model.RootState
import com.ozcar.core.domain.repository.RootGateway
import com.ozcar.core.domain.repository.SettingsRepository
import com.ozcar.core.domain.result.AppError
import com.ozcar.core.domain.result.Outcome
import com.ozcar.core.domain.touch.NavKey
import com.ozcar.core.domain.touch.TouchCommand
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

// بوابة root مزيفة تسجّل كل ما يُطلب منها
private class FakeRoot : RootGateway {
    override val state = MutableStateFlow(RootState.GRANTED)
    var ensure: Outcome<Unit> = Outcome.Success(Unit)
    var launchResult: Outcome<Unit> = Outcome.Success(Unit)
    var alive = true
    val log = mutableListOf<String>()
    val injected = mutableListOf<TouchCommand>()
    var lastSpec: DisplaySpec? = null
    var lastImeLocal: Boolean? = null

    override suspend fun ensureRunning() = ensure
    override suspend fun createDisplay(surface: Any, spec: DisplaySpec, imeOnDisplay: Boolean): Outcome<Int> {
        lastSpec = spec
        lastImeLocal = imeOnDisplay
        log += "create"
        return Outcome.Success(7)
    }
    override suspend fun releaseDisplay(displayId: Int): Outcome<Unit> {
        log += "release:$displayId"
        return Outcome.Success(Unit)
    }
    override suspend fun launch(packageName: String, displayId: Int): Outcome<Unit> {
        log += "launch:$packageName@$displayId"
        return launchResult
    }
    override suspend fun inject(displayId: Int, command: TouchCommand): Outcome<Unit> {
        injected += command
        return Outcome.Success(Unit)
    }
    override suspend fun moveToPhone(packageName: String, displayId: Int): Outcome<Unit> {
        log += "toPhone:$packageName"
        return Outcome.Success(Unit)
    }
    override suspend fun isProcessAlive(packageName: String) = alive
    override suspend fun pasteText(displayId: Int, text: String): Outcome<Unit> {
        log += "paste:$text"
        return Outcome.Success(Unit)
    }
    override suspend fun enableAndroidAutoDeveloperSettings(): Outcome<Unit> = Outcome.Success(Unit)
    override suspend fun exemptFromBatteryOptimization(packageName: String): Outcome<Unit> = Outcome.Success(Unit)
    override suspend fun grantOverlayPermission(packageName: String): Outcome<Unit> {
        log += "overlay"
        return Outcome.Success(Unit)
    }
}

private class FakeSettings(s: AppSettings = AppSettings()) : SettingsRepository {
    override val settings = MutableStateFlow(s)
    override suspend fun update(transform: (AppSettings) -> AppSettings): Outcome<Unit> = Outcome.Success(Unit)
    override suspend fun clear(): Outcome<Unit> = Outcome.Success(Unit)
}

@OptIn(ExperimentalCoroutinesApi::class)
class StreamControllerTest {
    private val root = FakeRoot()

    private fun TestScope.controller(settings: AppSettings = AppSettings()) =
        StreamController(root, FakeSettings(settings), DisplaySpecCalculator(), backgroundScope, "com.ozcar.app.full")

    @Test fun `open before surface waits, then starts on surface`() = runTest {
        val c = controller()
        c.open("com.maps")
        runCurrent()
        assertThat(root.log).isEmpty()
        c.onSurfaceAvailable(Any(), 800, 480, 160)
        runCurrent()
        assertThat(root.log).containsExactly("create", "launch:com.maps@7").inOrder()
        assertThat(c.state.value.phase).isEqualTo(StreamPhase.RUNNING)
        assertThat(root.lastSpec).isEqualTo(DisplaySpec(800, 480, 160, 30))
        assertThat(root.lastImeLocal).isFalse()
    }

    @Test fun `car keyboard puts ime on the virtual display and overlay is granted when enabled`() = runTest {
        val c = controller(AppSettings(inputMethods = setOf(com.ozcar.core.domain.model.InputMethod.CAR_KEYBOARD), debugOverlay = true))
        c.onSurfaceAvailable(Any(), 800, 480, 160)
        c.open("com.maps")
        runCurrent()
        assertThat(root.lastImeLocal).isTrue()
        assertThat(root.log).contains("overlay")
    }

    @Test fun `root failure shows error`() = runTest {
        root.ensure = Outcome.Failure(AppError.RootDenied)
        val c = controller()
        c.onSurfaceAvailable(Any(), 800, 480, 160)
        c.open("com.maps")
        runCurrent()
        assertThat(c.state.value.phase).isEqualTo(StreamPhase.ERROR)
        assertThat(c.state.value.error).isEqualTo(AppError.RootDenied)
    }

    @Test fun `launch failure shows error`() = runTest {
        root.launchResult = Outcome.Failure(AppError.LaunchFailed("com.maps"))
        val c = controller()
        c.onSurfaceAvailable(Any(), 800, 480, 160)
        c.open("com.maps")
        runCurrent()
        assertThat(c.state.value.error).isEqualTo(AppError.LaunchFailed("com.maps"))
    }

    @Test fun `touches are injected in order and drag ends after idle`() = runTest {
        val c = controller()
        c.onSurfaceAvailable(Any(), 800, 480, 160)
        c.open("com.maps")
        runCurrent()
        c.onClick(10f, 10f)
        c.onScroll(5f, 0f)
        runCurrent()
        assertThat(root.injected.map { it::class.simpleName }).containsExactly("Tap", "Down", "Move").inOrder()
        advanceTimeBy(130)
        runCurrent()
        assertThat(root.injected.last()).isInstanceOf(TouchCommand.Up::class.java)
        c.nav(NavKey.BACK)
        runCurrent()
        assertThat(root.injected.last()).isEqualTo(TouchCommand.Key(NavKey.BACK))
    }

    @Test fun `touches ignored when not running`() = runTest {
        val c = controller()
        c.onClick(1f, 1f)
        runCurrent()
        assertThat(root.injected).isEmpty()
    }

    @Test fun `watchdog detects stopped app and restart relaunches`() = runTest {
        val c = controller()
        c.onSurfaceAvailable(Any(), 800, 480, 160)
        c.open("com.maps")
        runCurrent()
        root.alive = false
        advanceTimeBy(StreamController.WATCHDOG_INTERVAL_MS + 1)
        runCurrent()
        assertThat(c.state.value.phase).isEqualTo(StreamPhase.APP_STOPPED)
        root.alive = true
        root.log.clear()
        c.restart()
        runCurrent()
        assertThat(root.log).containsExactly("release:7", "create", "launch:com.maps@7").inOrder()
        assertThat(c.state.value.phase).isEqualTo(StreamPhase.RUNNING)
    }

    @Test fun `surface loss shows stream lost`() = runTest {
        val c = controller()
        c.onSurfaceAvailable(Any(), 800, 480, 160)
        c.open("com.maps")
        runCurrent()
        c.onSurfaceDestroyed()
        runCurrent()
        assertThat(c.state.value.phase).isEqualTo(StreamPhase.STREAM_LOST)
        assertThat(root.log.last()).isEqualTo("release:7")
    }

    @Test fun `disconnect moves app back to phone then releases`() = runTest {
        val c = controller()
        c.onSurfaceAvailable(Any(), 800, 480, 160)
        c.open("com.maps")
        runCurrent()
        c.onDisconnect()
        assertThat(root.log.takeLast(2)).containsExactly("toPhone:com.maps", "release:7").inOrder()
        assertThat(c.state.value.phase).isEqualTo(StreamPhase.IDLE)
    }

    @Test fun `recents are unique, newest first, capped`() = runTest {
        val c = controller()
        (1..10).forEach { c.open("p$it") }
        c.open("p5")
        assertThat(c.state.value.recents.first()).isEqualTo("p5")
        assertThat(c.state.value.recents).hasSize(StreamController.MAX_RECENTS)
        assertThat(c.state.value.recents).containsNoDuplicates()
    }

    @Test fun `paste ignores blank text`() = runTest {
        val c = controller()
        c.onSurfaceAvailable(Any(), 800, 480, 160)
        c.open("com.maps")
        runCurrent()
        c.pasteText("  ")
        c.pasteText("مرحبا")
        runCurrent()
        assertThat(root.log.filter { it.startsWith("paste") }).containsExactly("paste:مرحبا")
    }
}
