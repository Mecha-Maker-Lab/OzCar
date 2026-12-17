package com.ozcar.core.root.daemon

import android.annotation.SuppressLint
import android.content.AttributionSource
import android.os.Binder
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Process

/**
 * تسليم Binder عملية الجذر إلى التطبيق عبر ContentProvider الخاص به (غير المُصدَّر).
 * عملية root تستطيع الوصول إليه لأن uid 0 يتجاوز فحص التصدير. تواقيع call() تختلف:
 * Android 10: (pkg, authority, method, arg, extras)
 * Android 11: (pkg, featureId, authority, method, arg, extras)
 * Android 12+: (AttributionSource, authority, method, arg, extras)
 */
@SuppressLint("PrivateApi")
internal object BinderHandoff {
    const val METHOD_ATTACH = "attach"
    const val KEY_BINDER = "binder"
    const val KEY_APP_TOKEN = "app_token"

    /** يرسل [binder] ويعيد Binder رمزيًا من التطبيق لمراقبة موته، أو null عند الفشل. */
    fun send(authority: String, userId: Int, binder: IBinder): IBinder? {
        val am = Class.forName("android.app.ActivityManager").getMethod("getService").invoke(null)!!
        val token = Binder()
        val getExternal = am.javaClass.getMethod(
            "getContentProviderExternal",
            String::class.java,
            Int::class.javaPrimitiveType,
            IBinder::class.java,
            String::class.java,
        )
        val holder = getExternal.invoke(am, authority, userId, token, "ozcar") ?: return null
        val provider = holder.javaClass.getField("provider").get(holder) ?: return null
        try {
            val extras = Bundle().apply { putBinder(KEY_BINDER, binder) }
            val result = call(provider, authority, extras)
            return result?.getBinder(KEY_APP_TOKEN)
        } finally {
            release(am, authority, token, userId)
        }
    }

    private fun call(provider: Any, authority: String, extras: Bundle): Bundle? {
        val method = provider.javaClass.methods.first { it.name == "call" && it.parameterTypes.last() == Bundle::class.java }
        val shell = SystemContext.SHELL_PACKAGE
        val args: Array<Any?> = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                arrayOf(AttributionSource.Builder(Process.myUid()).setPackageName(shell).build(), authority, METHOD_ATTACH, null, extras)

            method.parameterCount == PARAMS_ANDROID_11 -> arrayOf(shell, null, authority, METHOD_ATTACH, null, extras)

            else -> arrayOf(shell, authority, METHOD_ATTACH, null, extras)
        }
        return method.invoke(provider, *args) as? Bundle
    }

    private fun release(am: Any, authority: String, token: IBinder, userId: Int) {
        runCatching {
            val m = am.javaClass.methods.firstOrNull { it.name == "removeContentProviderExternalAsUser" }
            if (m != null) {
                m.invoke(am, authority, token, userId)
            } else {
                am.javaClass.getMethod("removeContentProviderExternal", String::class.java, IBinder::class.java)
                    .invoke(am, authority, token)
            }
        }
    }

    private const val PARAMS_ANDROID_11 = 6
}
