// طبقة المجال: Kotlin خالص بلا أي اعتماد على Android
plugins {
    id("ozcar.jvm.library")
}
dependencies {
    implementation(libs.kotlinx.coroutines.core)
    implementation("javax.inject:javax.inject:1")
}
