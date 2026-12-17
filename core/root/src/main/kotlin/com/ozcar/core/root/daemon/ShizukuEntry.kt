package com.ozcar.core.root.daemon

import android.content.Context
import android.os.Parcel
import kotlin.system.exitProcess

/**
 * نقطة دخول العملية المميّزة عبر Shizuku (بديل root).
 * Shizuku يشغّل هذا الصنف بـ app_process بصلاحية ADB (shell)، ويمرّر Context تطبيقنا،
 * ثم يسلّم الـ Binder للتطبيق عبر ServiceConnection. نفس الخدمة ونفس فحص المتصل كما في root.
 */
internal class ShizukuEntry(context: Context) : RootService(context.applicationInfo.uid, { exitProcess(0) }) {

    /** Shizuku يرسل هذا الرمز عند فك الربط: نحرّر الشاشات وننهي العملية. */
    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        if (code == TRANSACTION_DESTROY) {
            releaseAll()
            exitProcess(0)
        }
        return super.onTransact(code, data, reply, flags)
    }

    private companion object {
        // ShizukuApiConstants.USER_SERVICE_TRANSACTION_destroy
        const val TRANSACTION_DESTROY = 16777115
    }
}
