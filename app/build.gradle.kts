// وحدة التطبيق: تجمع الوحدات، وتضيف شاشة البداية والإعلانات وربط Drive والتوقيع
import java.util.Properties

plugins {
    id("ozcar.android.application")
    id("ozcar.android.compose")
    id("ozcar.hilt")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.oss.licenses)
}

// Firebase اختياري: لا نفعّل إضافاته إلا إن وضع المستخدم ملف google-services.json
if (file("google-services.json").exists()) {
    apply(plugin = libs.plugins.google.services.get().pluginId)
    apply(plugin = libs.plugins.crashlytics.get().pluginId)
}

// أسرار التوقيع: من متغيرات البيئة أولًا، ثم من ملف .env في جذر المشروع (لا يُرفع إلى git أبدًا)
val dotEnv: Map<String, String> = rootProject.file(".env").takeIf { it.exists() }?.let { f ->
    Properties().apply { f.inputStream().use { load(it) } }.entries.associate { (k, v) -> k.toString() to v.toString().trim().removeSurrounding("\"") }
} ?: emptyMap()

fun secret(name: String): String? = System.getenv(name)?.takeIf { it.isNotBlank() } ?: dotEnv[name]?.takeIf { it.isNotBlank() }

// معرّفات AdMob: معرّفات الاختبار الرسمية من Google افتراضيًا حتى يضع المستخدم معرّفاته
val admobAppId = secret("OZCAR_ADMOB_APP_ID") ?: "ca-app-pub-3940256099942544~3347511713"
val admobBanner = secret("OZCAR_ADMOB_BANNER_ID") ?: "ca-app-pub-3940256099942544/9214589741"
val admobRewarded = secret("OZCAR_ADMOB_REWARDED_ID") ?: "ca-app-pub-3940256099942544/5224354917"

android {
    namespace = "com.ozcar.app"

    defaultConfig {
        // اسم التطبيق ومعرّف الحزمة ثابتان بعد الإصدار الأول ولا يتغيران أبدًا
        applicationId = "com.ozcar.app"
        versionCode = 3
        versionName = "1.0.2"
        manifestPlaceholders["admobAppId"] = admobAppId
        buildConfigField("String", "ADMOB_BANNER_ID", "\"$admobBanner\"")
        buildConfigField("String", "ADMOB_REWARDED_ID", "\"$admobRewarded\"")
        buildConfigField("String", "PRIVACY_URL", "\"https://mecha-maker-lab.github.io/OzCar/privacy/ozcar/\"")
        buildConfigField("String", "CONTACT_EMAIL", "\"${secret("OZCAR_CONTACT_EMAIL").orEmpty()}\"")
        buildConfigField("String", "MORE_APPS_URL", "\"https://github.com/Mecha-Maker-Lab\"")
        buildConfigField("String", "ISSUES_URL", "\"https://github.com/Mecha-Maker-Lab/OzCar/issues\"")
        buildConfigField("String", "DOWNLOAD_URL", "\"https://github.com/Mecha-Maker-Lab/OzCar/releases/latest\"")
    }

    // نكهة واحدة: full (خارج المتجر، root). نكهة play أُلغيت بقرار المستخدم، والبنية جاهزة لإضافتها لاحقًا
    flavorDimensions += "distribution"
    productFlavors {
        create("full") {
            dimension = "distribution"
            applicationIdSuffix = ".full"
        }
    }

    signingConfigs {
        create("release") {
            val path = secret("OZCAR_KEYSTORE_PATH")
            if (path != null && file(path).exists()) {
                storeFile = file(path)
                storePassword = secret("OZCAR_KEYSTORE_PASSWORD")
                keyAlias = secret("OZCAR_KEY_ALIAS") ?: "upload"
                keyPassword = secret("OZCAR_KEY_PASSWORD") ?: secret("OZCAR_KEYSTORE_PASSWORD")
                storeType = "PKCS12"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val release = signingConfigs.getByName("release")
            if (release.storeFile != null) signingConfig = release
        }
    }

    // لغتان فقط: نحذف موارد اللغات الأخرى من المكتبات
    androidResources {
        localeFilters += setOf("ar", "en")
    }

    buildFeatures {
        buildConfig = true
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "DebugProbesKt.bin")
    }
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:root"))
    implementation(project(":designsystem"))
    implementation(project(":feature:car"))
    implementation(project(":feature:settings"))

    implementation(libs.core.ktx)
    implementation(libs.appcompat)
    implementation(libs.activity.compose)
    implementation(libs.splashscreen)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.process)
    implementation(libs.navigation.compose)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.hilt.work)
    ksp(libs.hilt.work.compiler)
    implementation(libs.work.runtime)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.play.ads)
    implementation(libs.ump)
    implementation(libs.play.auth)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.crashlytics)
    implementation(libs.firebase.analytics)
    implementation(libs.oss.licenses)
    implementation(libs.profileinstaller)

    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
