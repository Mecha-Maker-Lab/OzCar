package com.ozcar.core.root.daemon

import android.annotation.SuppressLint
import android.os.Build

/**
 * أين تظهر لوحة المفاتيح: على شاشة السيارة (محلية) أو على الهاتف (احتياطية).
 * الواجهة مخفية وتغيّر اسمها بين Android 10/11 و12+، لذا نستدعيها بالانعكاس.
 */
@SuppressLint("PrivateApi")
internal object WindowPolicy {
    private const val IME_POLICY_LOCAL = 0
    private const val IME_POLICY_FALLBACK = 1

    fun setImeOnDisplay(displayId: Int, local: Boolean): Boolean = runCatching {
        val wm = Class.forName("android.view.WindowManagerGlobal").getMethod("getWindowManagerService").invoke(null)!!
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            wm.javaClass.getMethod("setDisplayImePolicy", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                .invoke(wm, displayId, if (local) IME_POLICY_LOCAL else IME_POLICY_FALLBACK)
        } else {
            wm.javaClass.getMethod("setShouldShowIme", Int::class.javaPrimitiveType, Boolean::class.javaPrimitiveType)
                .invoke(wm, displayId, local)
        }
        true
    }.getOrDefault(false)
}
