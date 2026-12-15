package com.ozcar.core.root.daemon

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.hardware.display.VirtualDisplayConfig
import android.os.Build
import android.os.Process
import android.view.Surface
import androidx.annotation.RequiresApi
import java.util.concurrent.ConcurrentHashMap

/**
 * إنشاء الشاشات الافتراضية بصلاحية root.
 *
 * لماذا root: الشاشة "آمنة" (تعرض محتوى FLAG_SECURE) و"موثوقة" (تقبل لوحة مفاتيح محلية)
 * تحتاج أذونات نظام (CAPTURE_SECURE_VIDEO_OUTPUT وADD_TRUSTED_DISPLAY) لا يملكها تطبيق عادي.
 * الشاشة عامة (PUBLIC) كي تستطيع التطبيقات فتح أنشطتها الداخلية عليها،
 * وبمحتواها فقط (OWN_CONTENT_ONLY) فلا تعكس شاشة الهاتف، وبلا زخارف النظام فلا تظهر الإشعارات.
 */
@SuppressLint("PrivateApi", "DiscouragedPrivateApi", "WrongConstant")
internal class Displays {
    private val active = ConcurrentHashMap<Int, VirtualDisplay>()

    private val displayManager: DisplayManager by lazy {
        DisplayManager::class.java.getDeclaredConstructor(Context::class.java)
            .apply { isAccessible = true }
            .newInstance(SystemContext.context)
    }

    fun create(surface: Surface, name: String, width: Int, height: Int, dpi: Int, fps: Int): Int {
        val flags = flags()
        // أندرويد 14+: نطلب معدل تحديث 30 إطارًا لتقليل الحرارة والبطارية
        val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val config = VirtualDisplayConfig.Builder(name, width, height, dpi)
                .setSurface(surface)
                .setFlags(flags)
                .setRequestedRefreshRate(fps.toFloat())
                .build()
            createWithConfig(config) ?: displayManager.createVirtualDisplay(name, width, height, dpi, surface, flags)
        } else {
            displayManager.createVirtualDisplay(name, width, height, dpi, surface, flags)
        } ?: return INVALID
        val id = display.display.displayId
        active[id] = display
        return id
    }

    fun release(displayId: Int) {
        active.remove(displayId)?.release()
    }

    fun releaseAll() {
        active.keys.toList().forEach(::release)
    }

    fun exists(displayId: Int) = active.containsKey(displayId)

    /** ينشئ الشاشة بالإعداد الكامل (لمعدل التحديث) عبر انعكاس لأن التوقيع اختلف بين الإصدارات. */
    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun createWithConfig(config: VirtualDisplayConfig): VirtualDisplay? {
        val method = DisplayManager::class.java.methods.firstOrNull {
            it.name == "createVirtualDisplay" && it.parameterTypes.firstOrNull() == VirtualDisplayConfig::class.java
        } ?: return null
        val args = arrayOfNulls<Any>(method.parameterCount).also { it[0] = config }
        return runCatching { method.invoke(displayManager, *args) as? VirtualDisplay }.getOrNull()
    }

    /**
     * مع root: شاشة آمنة (تعرض FLAG_SECURE) وموثوقة من Android 11.
     * مع Shizuku (صلاحية shell): لا يُسمح بالشاشة الآمنة، والموثوقة متاحة من Android 13 فقط
     * (نفس ما يفعله scrcpy)، فتظهر التطبيقات المحمية سوداء.
     */
    private fun flags(): Int {
        val root = Process.myUid() == Process.ROOT_UID
        var f = FLAG_PUBLIC or FLAG_OWN_CONTENT_ONLY or FLAG_SUPPORTS_TOUCH
        if (root) f = f or FLAG_SECURE
        val trustedFrom = if (root) Build.VERSION_CODES.R else Build.VERSION_CODES.TIRAMISU
        if (Build.VERSION.SDK_INT >= trustedFrom) f = f or FLAG_TRUSTED or FLAG_OWN_DISPLAY_GROUP
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) f = f or FLAG_ALWAYS_UNLOCKED or FLAG_TOUCH_FEEDBACK_DISABLED
        return f
    }

    companion object {
        const val INVALID = -1

        // قيم أعلام VirtualDisplay (بعضها مخفي في SDK العام)
        private const val FLAG_PUBLIC = 1
        private const val FLAG_SECURE = 1 shl 2
        private const val FLAG_OWN_CONTENT_ONLY = 1 shl 3
        private const val FLAG_SUPPORTS_TOUCH = 1 shl 6
        private const val FLAG_TRUSTED = 1 shl 10
        private const val FLAG_OWN_DISPLAY_GROUP = 1 shl 11
        private const val FLAG_ALWAYS_UNLOCKED = 1 shl 12
        private const val FLAG_TOUCH_FEEDBACK_DISABLED = 1 shl 13
    }
}
