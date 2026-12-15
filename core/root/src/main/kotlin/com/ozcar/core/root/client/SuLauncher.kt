package com.ozcar.core.root.client

import android.content.Context
import android.os.Process
import java.io.OutputStream
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * يكتشف مزوّد root (Magisk / KernelSU / APatch كلها توفر أمر `su`) ويشغّل عملية الجذر.
 * نُبقي مدخل su مفتوحًا: إغلاقه (عند موت التطبيق) يُنهي عملية الجذر.
 */
@Singleton
class SuLauncher @Inject constructor() {
    private var process: java.lang.Process? = null
    private var stdin: OutputStream? = null

    /** نتيجة محاولة الحصول على root. */
    enum class Grant { GRANTED, DENIED, MISSING }

    /** أمر su الذي نجح (قد يكون مسارًا كاملًا إن لم يكن في PATH). */
    @Volatile private var suCommand = "su"

    /**
     * يطلب الصلاحية مباشرة بتشغيل `su` (فيظهر حوار مدير root أول مرة) ويتحقق أن المعرّف 0.
     * لا نفحص وجود ملف su قبل ذلك: Magisk الحديث وKernelSU وAPatch يُخفون su عن أي تطبيق
     * لم يُمنح الصلاحية بعد، ففحص الملف يقول "غير موجود" والصلاحية لا تُطلب أبدًا.
     */
    fun requestGrant(): Grant {
        var launched = false
        for (cmd in CANDIDATES) {
            val p = runCatching { ProcessBuilder(cmd, "-c", "id -u").redirectErrorStream(true).start() }.getOrNull() ?: continue
            launched = true
            val ok = runCatching {
                val done = p.waitFor(GRANT_TIMEOUT_SEC, TimeUnit.SECONDS)
                if (!done) p.destroy()
                done && p.exitValue() == 0 && p.inputStream.bufferedReader().readText().trim() == "0"
            }.getOrDefault(false)
            if (ok) {
                suCommand = cmd
                return Grant.GRANTED
            }
        }
        return if (launched) Grant.DENIED else Grant.MISSING
    }

    /** يشغّل RootDaemon من ملف APK نفسه بصلاحية root. */
    fun startDaemon(context: Context): Boolean = runCatching {
        stop()
        val apk = context.applicationInfo.sourceDir
        val authority = "${context.packageName}.rootbridge"
        val uid = Process.myUid()
        val userId = uid / PER_USER_RANGE
        val cmd = "exec env CLASSPATH='$apk' app_process /system/bin --nice-name=ozcar_root " +
            "com.ozcar.core.root.daemon.RootDaemon '$authority' $uid $userId\n"
        val p = ProcessBuilder(suCommand).redirectErrorStream(true).start()
        p.outputStream.write(cmd.toByteArray())
        p.outputStream.flush()
        process = p
        stdin = p.outputStream
        true
    }.getOrDefault(false)

    fun stop() {
        runCatching { stdin?.close() }
        process?.destroy()
        process = null
        stdin = null
    }

    private companion object {
        // "su" عبر PATH أولًا، ثم المسارات المعروفة لـ Magisk وKernelSU وAPatch
        val CANDIDATES = listOf(
            "su",
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/debug_ramdisk/su",
            "/data/adb/ksu/bin/su",
            "/data/adb/ap/bin/su",
        )
        const val GRANT_TIMEOUT_SEC = 30L
        const val PER_USER_RANGE = 100000
    }
}
