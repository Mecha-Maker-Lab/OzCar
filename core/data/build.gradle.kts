// طبقة البيانات: DataStore، التطبيقات المثبتة، سجل الأعطال، ومزامنة Google Drive
plugins {
    id("ozcar.android.library")
    id("ozcar.hilt")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kover)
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

// بوابة التغطية: 70% على الأقل لطبقة البيانات (نستثني ربط Hilt والشبكة الحقيقية)
kover {
    currentProject {
        createVariant("ozcar") { add("debug") }
    }
    reports {
        filters {
            excludes {
                classes(
                    "*.di.*",
                    "hilt_aggregated_deps.*",
                    "*_AssistedFactory_Impl*",
                    "*_Factory*",
                    "*_HiltModules*",
                    "*Hilt_*",
                    "*.HttpDriveApi*",
                    "*.AppIconLoader*",
                    "*.PackageManagerAppsRepository*",
                )
            }
        }
        variant("ozcar") {
            verify { rule { minBound(70) } }
        }
    }
}
