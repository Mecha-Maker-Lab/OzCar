package com.ozcar.core.root.daemon

import java.io.File

/**
 * تعديلات النظام بصلاحية root.
 *
 * إعدادات مطور Android Auto: لا توجد واجهة رسمية، والمفاتيح الداخلية غير موثقة وتتغير.
 * لذلك لا نخترع مفاتيح؛ نفعّل فقط المفاتيح المنطقية الموجودة فعلًا في ملف تفضيلات Android Auto
 * والتي يدل اسمها على "مصادر غير معروفة" أو "وضع المطور"، ثم نعيد تشغيل Android Auto.
 * إن لم نجدها نعيد false فيُرشد التطبيق المستخدم للتفعيل اليدوي.
 */
internal object SystemTweaks {
    private const val GEARHEAD = "com.google.android.projection.gearhead"
    private val prefsDir = File("/data/data/$GEARHEAD/shared_prefs")
    private val targetKey = Regex("""<boolean name="([^"]*(?:unknown_sources|developer_mode)[^"]*)" value="(true|false)" />""")

    fun enableAndroidAutoDeveloperSettings(): Boolean {
        val files = prefsDir.listFiles { f -> f.extension == "xml" }.orEmpty()
        var found = false
        Shell.run("am", "force-stop", GEARHEAD)
        files.forEach { file ->
            val text = runCatching { file.readText() }.getOrNull() ?: return@forEach
            if (!targetKey.containsMatchIn(text)) return@forEach
            found = true
            val updated = targetKey.replace(text) { m -> """<boolean name="${m.groupValues[1]}" value="true" />""" }
            if (updated != text) writePreservingOwner(file, updated)
        }
        return found
    }

    /** يكتب الملف ثم يعيد المالك والصلاحيات وسياق SELinux كما كانت كي يقرأه Android Auto. */
    private fun writePreservingOwner(file: File, content: String) {
        val owner = Shell.run("stat", "-c", "%u:%g", file.path).out.trim()
        val tmp = File(file.path + ".ozcar.tmp")
        tmp.writeText(content)
        tmp.renameTo(file)
        if (owner.isNotEmpty()) Shell.run("chown", owner, file.path)
        Shell.run("chmod", "660", file.path)
        Shell.run("restorecon", file.path)
    }

    /** يستثني التطبيق من Doze ومن قيود الخلفية (مهم على Samsung One UI). */
    fun exemptFromBatteryOptimization(packageName: String): Boolean {
        val idle = Shell.run("dumpsys", "deviceidle", "whitelist", "+$packageName")
        Shell.run("cmd", "appops", "set", packageName, "RUN_IN_BACKGROUND", "allow")
        Shell.run("cmd", "appops", "set", packageName, "RUN_ANY_IN_BACKGROUND", "allow")
        return idle.code == 0
    }

    /** يمنح إذن الرسم فوق التطبيقات (لطبقة التصحيح على شاشة السيارة فقط). */
    fun grantOverlay(packageName: String): Boolean =
        Shell.run("appops", "set", packageName, "SYSTEM_ALERT_WINDOW", "allow").code == 0
}
