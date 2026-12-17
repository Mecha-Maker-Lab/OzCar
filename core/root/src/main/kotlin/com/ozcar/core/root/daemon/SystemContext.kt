package com.ozcar.core.root.daemon

import android.annotation.SuppressLint
import android.content.AttributionSource
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.Process
import androidx.annotation.RequiresApi

/**
 * سياق نظام داخل عملية الجذر: عملية app_process لا تملك Context، لذا ننشئ ActivityThread
 * ونأخذ سياق النظام منه، ثم نغلّفه باسم حزمة "com.android.shell" الذي تقبله خدمات النظام.
 * هذا نفس الأسلوب المعروف في أدوات مثل scrcpy.
 */
@SuppressLint("PrivateApi", "DiscouragedPrivateApi")
internal object SystemContext {
    const val SHELL_PACKAGE = "com.android.shell"

    val base: Context by lazy {
        val activityThread = Class.forName("android.app.ActivityThread")
        // داخل عملية Shizuku يوجد ActivityThread جاهز: نستخدمه بدل إنشاء آخر يستبدله
        val existing = runCatching { activityThread.getMethod("currentActivityThread").invoke(null) }.getOrNull()
        val thread = existing ?: activityThread.getDeclaredConstructor().apply { isAccessible = true }.newInstance().also {
            activityThread.getDeclaredField("sCurrentActivityThread").apply { isAccessible = true }.set(null, it)
        }
        val getSystemContext = activityThread.getDeclaredMethod("getSystemContext").apply { isAccessible = true }
        getSystemContext.invoke(thread) as Context
    }

    val context: Context by lazy { ShellContext(base) }

    /** سياق بهوية shell: اسم الحزمة ومصدر الإسناد اللذان تتحقق منهما بعض الخدمات. */
    private class ShellContext(base: Context) : ContextWrapper(base) {
        override fun getPackageName(): String = SHELL_PACKAGE
        override fun getOpPackageName(): String = SHELL_PACKAGE

        @RequiresApi(Build.VERSION_CODES.S)
        override fun getAttributionSource(): AttributionSource = AttributionSource.Builder(Process.myUid()).setPackageName(SHELL_PACKAGE).build()

        override fun getApplicationContext(): Context = this
    }
}
