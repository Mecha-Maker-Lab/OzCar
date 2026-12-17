package com.ozcar.core.root.daemon

import android.os.IBinder
import android.os.Looper
import kotlin.system.exitProcess

/**
 * نقطة دخول عملية الجذر. يشغّلها التطبيق بالأمر:
 * `su -c "CLASSPATH=<apk> app_process /system/bin com.ozcar.core.root.daemon.RootDaemon <authority> <uid> <userId>"`
 *
 * الدورة: نجهّز Looper → ننشئ الخدمة → نسلّم الـ Binder للتطبيق → ننتظر.
 * تنتهي العملية تلقائيًا إذا مات التطبيق (موت الـ Binder) أو أُغلق مدخل su (انقطاع الأنبوب)،
 * فلا تبقى عملية root يتيمة تعمل في الخلفية.
 */
object RootDaemon {
    @JvmStatic
    fun main(args: Array<String>) {
        if (args.size < ARGS) {
            System.err.println("usage: RootDaemon <authority> <uid> <userId>")
            exitProcess(2)
        }
        val authority = args[0]
        val uid = args[1].toInt()
        val userId = args[2].toInt()

        @Suppress("DEPRECATION")
        Looper.prepareMainLooper()

        lateinit var service: RootService
        val exit = {
            runCatching { service.releaseAll() }
            exitProcess(0)
        }
        service = RootService(uid) { exit() }

        val appToken = runCatching { BinderHandoff.send(authority, userId, service) }.getOrNull()
        if (appToken == null) {
            System.err.println("handoff failed")
            exitProcess(1)
        }
        appToken.linkToDeath(IBinder.DeathRecipient { exit() }, 0)
        watchStdin(exit)
        println("ready")
        Looper.loop()
    }

    /** عند إغلاق مدخل su (قُتل التطبيق) ننهي العملية. */
    private fun watchStdin(exit: () -> Unit) {
        Thread {
            runCatching { while (System.`in`.read() != -1) Unit }
            exit()
        }.apply { isDaemon = true }.start()
    }

    private const val ARGS = 3
}
