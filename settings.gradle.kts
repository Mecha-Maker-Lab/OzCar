// إعدادات المشروع: مصادر الإضافات والمكتبات، والوحدات المضمَّنة
pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    // نمنع الوحدات من تعريف مستودعات خاصة بها
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "OzCar"
//TMP include(":app")
include(":core:domain")
//TMP include(":core:data")
include(":core:root")
//TMP include(":designsystem")
//TMP include(":feature:car")
//TMP include(":feature:settings")
//TMP include(":konsist")
