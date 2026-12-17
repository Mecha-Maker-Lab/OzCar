package com.ozcar.core.root.daemon

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.ComponentName
import java.lang.reflect.Method

/**
 * إدارة المهام: تشغيل تطبيق على شاشة محددة ونقل مهمته بين الشاشات.
 * التواقيع المخفية اختلفت بين Android 10 و11 و12+، لذا نختار الدالة المتاحة بالانعكاس.
 */
@SuppressLint("PrivateApi")
internal object Tasks {
    private val atm: Any? by lazy {
        runCatching { Class.forName("android.app.ActivityTaskManager").getMethod("getService").invoke(null) }.getOrNull()
    }

    /** يشغّل التطبيق؛ إن كانت مهمته موجودة ننقلها بدل إنشاء نسخة ثانية. */
    fun launch(component: String, displayId: Int): Boolean {
        val packageName = component.substringBefore('/')
        val task = findTask(packageName)
        if (task != null && move(task, displayId)) return true
        val result = Shell.run("am", "start", "--display", displayId.toString(), "-n", component)
        return result.code == 0 && !result.out.contains("Error")
    }

    fun moveToDisplay(packageName: String, displayId: Int): Boolean {
        val task = findTask(packageName) ?: return false
        return move(task, displayId)
    }

    private fun findTask(packageName: String): ActivityManager.RunningTaskInfo? {
        val service = atm ?: return null
        val getTasks = service.javaClass.methods.firstOrNull { it.name == "getTasks" } ?: return null
        val args = buildArgs(getTasks)

        @Suppress("UNCHECKED_CAST")
        val tasks = runCatching { getTasks.invoke(service, *args) as List<ActivityManager.RunningTaskInfo> }.getOrNull()
        return tasks?.firstOrNull { info ->
            (info.baseActivity ?: info.topActivity)?.packageName == packageName
        }
    }

    /** يبني معاملات getTasks حسب التوقيع: الحد الأقصى، ثم قيم منطقية false، ثم شاشة غير محددة (-1). */
    private fun buildArgs(method: Method): Array<Any?> = method.parameterTypes.mapIndexed { i, type ->
        when {
            i == 0 -> MAX_TASKS
            type == Boolean::class.javaPrimitiveType -> false
            type == Int::class.javaPrimitiveType -> -1
            else -> null
        }
    }.toTypedArray()

    private fun move(task: ActivityManager.RunningTaskInfo, displayId: Int): Boolean {
        val service = atm ?: return false
        val int = Int::class.javaPrimitiveType
        return runCatching {
            val modern = service.javaClass.methods.firstOrNull { it.name == "moveRootTaskToDisplay" }
            if (modern != null) {
                modern.invoke(service, task.taskId, displayId)
            } else {
                // Android 10/11: النقل بمعرّف "المكدّس" لا المهمة
                val stackId = runCatching { task.javaClass.getField("stackId").getInt(task) }.getOrDefault(task.taskId)
                service.javaClass.getMethod("moveStackToDisplay", int, int).invoke(service, stackId, displayId)
            }
            true
        }.getOrDefault(false)
    }

    fun isProcessAlive(packageName: String): Boolean = Shell.run("pidof", packageName).out.isNotBlank()

    /** يعيد اسم المكوّن إن كان النص بصيغة "حزمة/نشاط" صحيحة. */
    fun isValidComponent(component: String): Boolean = ComponentName.unflattenFromString(component) != null

    private const val MAX_TASKS = 100
}
