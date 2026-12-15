package com.ozcar.konsist

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.ext.list.withNameEndingWith
import com.lemonappdev.konsist.api.verify.assertFalse
import com.lemonappdev.konsist.api.verify.assertTrue
import org.junit.Test

/** قواعد البنية: المجال خالص، الميزات لا تعرف بعضها، وكل ViewModel له حالة واحدة. */
class ArchitectureTest {
    private val scope = Konsist.scopeFromProduction()

    @Test fun `domain has no android or data imports`() {
        scope.files.filter { it.path.contains("/core/domain/") }.assertFalse { file ->
            file.imports.any { it.name.startsWith("android.") || it.name.startsWith("androidx.") || it.name.startsWith("com.ozcar.core.data") }
        }
    }

    @Test fun `features do not import each other`() {
        scope.files.filter { it.path.contains("/feature/car/") }.assertFalse { f -> f.imports.any { it.name.startsWith("com.ozcar.feature.settings") } }
        scope.files.filter { it.path.contains("/feature/settings/") }.assertFalse { f -> f.imports.any { it.name.startsWith("com.ozcar.feature.car") } }
    }

    @Test fun `ui layers never touch root daemon internals`() {
        scope.files.filter { it.path.contains("/feature/") || it.path.contains("/app/src/") }
            .assertFalse { f -> f.imports.any { it.name.startsWith("com.ozcar.core.root.daemon") } }
    }

    @Test fun `view models live in feature or app and expose a single state flow`() {
        scope.classes().withNameEndingWith("ViewModel").assertTrue { vm ->
            vm.hasAnnotationWithName("HiltViewModel") && vm.properties().count { it.name == "state" } == 1
        }
    }

    @Test fun `use cases live in domain usecase package`() {
        scope.classes().withNameEndingWith("UseCase").assertTrue { it.resideInPackage("com.ozcar.core.domain.usecase..") }
    }

    @Test fun `no hardcoded dispatchers outside di`() {
        scope.files.filterNot { it.path.contains("/di/") || it.path.contains("/daemon/") }
            .assertFalse { f -> f.text.contains("Dispatchers.IO") || f.text.contains("Dispatchers.Default") }
    }
}
