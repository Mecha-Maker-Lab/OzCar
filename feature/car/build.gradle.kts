// ميزة شاشة السيارة: خدمة Car App، شبكة المفضلة، والبث عبر شاشة افتراضية مع اللمس الكامل
plugins {
    id("ozcar.android.library")
    id("ozcar.hilt")
}

android {
    namespace = "com.ozcar.feature.car"
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":designsystem"))
    implementation(libs.car.app)
    implementation(libs.car.app.projected)
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.service)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.car.app.testing)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.turbine)
}
