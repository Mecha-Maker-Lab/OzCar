package com.ozcar.core.root.daemon

import android.os.Binder
import android.view.Surface
import com.ozcar.core.root.IOzRootService

/**
 * تنفيذ واجهة العملية المميّزة (root أو Shizuku). كل استدعاء يتحقق أن المتصل هو تطبيق OzCar نفسه (نفس uid)،
 * فلا يستطيع أي تطبيق آخر استخدام صلاحية root حتى لو حصل على هذا الـ Binder.
 */
internal open class RootService(private val allowedUid: Int, private val onShutdown: () -> Unit) : IOzRootService.Stub() {
    private val displays = Displays()
    private val input = Input()

    private fun checkCaller() {
        if (Binder.getCallingUid() != allowedUid) throw SecurityException("caller not allowed")
    }

    override fun createDisplay(surface: Surface, name: String, width: Int, height: Int, dpi: Int, fps: Int, imeLocal: Boolean): Int {
        checkCaller()
        val id = displays.create(surface, name, width, height, dpi, fps)
        if (id != Displays.INVALID) WindowPolicy.setImeOnDisplay(id, imeLocal)
        return id
    }

    override fun releaseDisplay(displayId: Int) {
        checkCaller()
        displays.release(displayId)
    }

    override fun launch(component: String, displayId: Int): Boolean {
        checkCaller()
        return Tasks.isValidComponent(component) && Tasks.launch(component, displayId)
    }

    override fun touch(displayId: Int, action: Int, x: Float, y: Float) {
        checkCaller()
        input.touch(displayId, action, x, y)
    }

    override fun tap(displayId: Int, x: Float, y: Float) {
        checkCaller()
        input.tap(displayId, x, y)
    }

    override fun pinch(displayId: Int, cx: Float, cy: Float, startSpan: Float, endSpan: Float, durationMs: Long) {
        checkCaller()
        input.pinch(displayId, cx, cy, startSpan, endSpan, durationMs.coerceIn(MIN_PINCH_MS, MAX_PINCH_MS))
    }

    override fun key(displayId: Int, keyCode: Int) {
        checkCaller()
        input.key(displayId, keyCode)
    }

    override fun moveTaskToDisplay(packageName: String, toDisplayId: Int): Boolean {
        checkCaller()
        return Tasks.moveToDisplay(packageName, toDisplayId)
    }

    override fun isProcessAlive(packageName: String): Boolean {
        checkCaller()
        return Tasks.isProcessAlive(packageName)
    }

    override fun enableAndroidAutoDeveloperSettings(): Boolean {
        checkCaller()
        return SystemTweaks.enableAndroidAutoDeveloperSettings()
    }

    override fun exemptFromBatteryOptimization(packageName: String): Boolean {
        checkCaller()
        return SystemTweaks.exemptFromBatteryOptimization(packageName)
    }

    override fun grantOverlayPermission(packageName: String): Boolean {
        checkCaller()
        return SystemTweaks.grantOverlay(packageName)
    }

    override fun shutdown() {
        checkCaller()
        releaseAll()
        onShutdown()
    }

    fun releaseAll() = displays.releaseAll()

    private companion object {
        const val MIN_PINCH_MS = 50L
        const val MAX_PINCH_MS = 1000L
    }
}
