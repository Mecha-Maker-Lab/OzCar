package com.ozcar.core.root.client

import android.content.Context
import android.os.Process
import java.io.File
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

    /** هل يوجد ملف su في أحد المسارات المعروفة أو في PATH؟ */
    fun isSuPresent(): Boolean {
        val path = System.getenv("PATH").orEmpty().split(':') + KNOWN_DIRS
        return path.any { File(it, "su").exists() }
    }

    /** يطلب الصلاحية (يظهر حوار مدير root أول مرة) ويتحقق أن المعرّف 0. */
    fun requestGrant(): Boolean = runCatching {
        val p = ProcessBuilder("su", "-c", "id -u").redirectErrorStream(true).start()
        val done = p.waitFor(GRANT_TIMEOUT_SEC, TimeUnit.SECONDS)
        if (!done) p.destroy()
        done && p.exitValue() == 0 && p.inputStream.bufferedReader().readText().trim() == "0"
    }.getOrDefault(false)

    /** يشغّل RootDaemon من ملف APK نفسه بصلاحية root. */
    fun startDaemon(context: Context): Boolean = runCatching {
        stop()
        val apk = context.applicationInfo.sourceDir
        val authority = "${context.packageName}.rootbridge"
        val uid = Process.myUid()
        val userId = uid / PER_USER_RANGE
        val cmd = "exec env CLASSPATH='$apk' app_process /system/bin --nice-name=ozcar_root " +
            "com.ozcar.core.root.daemon.RootDaemon '$authority' $uid $userId\n"
        val p = ProcessBuilder("su").redirectErrorStream(true).start()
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
        val KNOWN_DIRS = listOf("/system/bin", "/system/xbin", "/sbin", "/debug_ramdisk", "/data/adb/ksu/bin", "/data/adb/ap/bin")
        const val GRANT_TIMEOUT_SEC = 30L
        const val PER_USER_RANGE = 100000
    }
}
