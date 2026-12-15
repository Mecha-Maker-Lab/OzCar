package com.ozcar.core.root.client

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.ozcar.core.root.daemon.ShizukuEntry
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

/**
 * البديل عن root: Shizuku يمنح التطبيق صلاحية ADB (shell) بلا root.
 * يشغّل المستخدم Shizuku مرة بعد كل إعادة تشغيل للجوال (عبر Wireless debugging)،
 * ونحن نطلب إذنه ثم نشغّل [ShizukuEntry] في عملية منفصلة ونستلم الـ Binder منها.
 */
@Singleton
class ShizukuLauncher @Inject constructor() {
    enum class Status { NOT_RUNNING, NEEDS_PERMISSION, READY }

    private var args: Shizuku.UserServiceArgs? = null

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (binder != null && binder.pingBinder()) RootConnection.attach(binder)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            RootConnection.clear()
        }
    }

    /** حالة Shizuku. ننتظر قليلًا لأن Shizuku يسلّم الـ Binder بعد بدء التطبيق بلحظات. */
    suspend fun status(): Status {
        val alive = Shizuku.pingBinder() || withTimeoutOrNull(BINDER_WAIT_MS) { awaitBinder() } == true
        return when {
            !alive || Shizuku.isPreV11() -> Status.NOT_RUNNING
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> Status.READY
            else -> Status.NEEDS_PERMISSION
        }
    }

    private suspend fun awaitBinder(): Boolean = suspendCancellableCoroutine { cont ->
        val listener = object : Shizuku.OnBinderReceivedListener {
            override fun onBinderReceived() {
                Shizuku.removeBinderReceivedListener(this)
                if (cont.isActive) cont.resume(true)
            }
        }
        Shizuku.addBinderReceivedListenerSticky(listener)
        cont.invokeOnCancellation { Shizuku.removeBinderReceivedListener(listener) }
    }

    /** يُظهر نافذة إذن Shizuku وينتظر قرار المستخدم. */
    suspend fun requestPermission(): Boolean {
        if (Shizuku.shouldShowRequestPermissionRationale()) return false // رُفض نهائيًا: يُمنح من تطبيق Shizuku
        return withTimeoutOrNull(PERMISSION_WAIT_MS) {
            suspendCancellableCoroutine { cont ->
                val listener = object : Shizuku.OnRequestPermissionResultListener {
                    override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                        if (requestCode != REQUEST_CODE) return
                        Shizuku.removeRequestPermissionResultListener(this)
                        if (cont.isActive) cont.resume(grantResult == PackageManager.PERMISSION_GRANTED)
                    }
                }
                Shizuku.addRequestPermissionResultListener(listener)
                cont.invokeOnCancellation { Shizuku.removeRequestPermissionResultListener(listener) }
                Shizuku.requestPermission(REQUEST_CODE)
            }
        } ?: false
    }

    /** يشغّل العملية المميّزة عبر Shizuku؛ الـ Binder يصل إلى [RootConnection]. */
    fun start(context: Context): Boolean = runCatching {
        stop()
        val versionCode = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode.toInt()
        val a = Shizuku.UserServiceArgs(ComponentName(context.packageName, ShizukuEntry::class.java.name))
            .daemon(false)
            .processNameSuffix(PROCESS_SUFFIX)
            .version(versionCode)
        args = a
        Shizuku.bindUserService(a, connection)
        true
    }.getOrDefault(false)

    fun stop() {
        val a = args ?: return
        runCatching { Shizuku.unbindUserService(a, connection, true) }
        args = null
    }

    private companion object {
        const val REQUEST_CODE = 7301
        const val PROCESS_SUFFIX = "ozcar"
        const val BINDER_WAIT_MS = 2_000L
        const val PERMISSION_WAIT_MS = 60_000L
    }
}
