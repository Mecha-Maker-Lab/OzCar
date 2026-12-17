// اختبارات البنية: تفحص الشيفرة المصدرية لكل الوحدات وتمنع كسر طبقات Clean Architecture
plugins {
    id("ozcar.jvm.library")
}

dependencies {
    testImplementation(libs.konsist)
}

// Konsist يقرأ ملفات المشروع كله، فنعيد التشغيل عند أي تغيير
tasks.withType<Test>().configureEach { outputs.upToDateWhen { false } }
