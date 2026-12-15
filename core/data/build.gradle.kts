// طبقة البيانات: DataStore، التطبيقات المثبتة، سجل الأعطال، ومزامنة Google Drive
plugins {
    id("ozcar.android.library")
    id("ozcar.hilt")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.ozcar.core.data"
}

dependencies {
    api(project(":core:domain"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.datastore.preferences)
    implementation(libs.core.ktx)
    implementation(libs.work.runtime)
    implementation(libs.hilt.work)
    ksp(libs.hilt.work.compiler)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.turbine)
    testImplementation(libs.work.testing)
}
