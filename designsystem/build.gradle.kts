// نظام تصميم عائلة MMLab لتطبيق OzCar: الرموز (ألوان، خطوط، أشكال، حركة) والمكوّنات المشتركة
plugins {
    id("ozcar.android.library")
    id("ozcar.android.compose")
}

android {
    namespace = "com.ozcar.designsystem"
}

dependencies {
    implementation(libs.core.ktx)
}
