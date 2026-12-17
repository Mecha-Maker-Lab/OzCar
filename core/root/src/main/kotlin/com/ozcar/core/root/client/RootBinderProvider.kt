package com.ozcar.core.root.client

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.Process

/**
 * يستقبل Binder عملية الجذر. لا يقبل إلا متصلًا بـ uid 0 (root)، ويعيد Binder رمزيًا
 * تراقبه عملية الجذر لتُغلق نفسها إذا مات التطبيق. لا يوفّر أي بيانات.
 */
class RootBinderProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (Binder.getCallingUid() != ROOT_UID || method != METHOD_ATTACH) return null
        val binder = extras?.getBinder(KEY_BINDER) ?: return null
        RootConnection.attach(binder)
        return Bundle().apply { putBinder(KEY_APP_TOKEN, RootConnection.appToken) }
    }

    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?): Int = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?): Int = 0

    internal companion object {
        const val METHOD_ATTACH = "attach"
        const val KEY_BINDER = "binder"
        const val KEY_APP_TOKEN = "app_token"
        val ROOT_UID = Process.ROOT_UID
    }
}
