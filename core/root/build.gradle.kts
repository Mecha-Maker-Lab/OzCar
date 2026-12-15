// وحدة الصلاحيات: عملية تعمل بصلاحية root (عبر su) أو صلاحية ADB (عبر Shizuku)، وعميل يتواصل معها عبر Binder
plugins {
    id("ozcar.android.library")
    id("ozcar.hilt")
}

android {
    namespace = "com.ozcar.core.root"
    buildFeatures { aidl = true }
    defaultConfig { consumerProguardFiles("consumer-rules.pro") }
}

dependencies {
    implementation(project(":core:domain"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.core.ktx)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
}

// هذه الوحدة تعمل داخل الخادم الخفي بصلاحية root فقط؛ تُختبر يدويًا على جهاز حقيقي (انظر README)
tasks.withType<Test>().configureEach { failOnNoDiscoveredTests = false }
