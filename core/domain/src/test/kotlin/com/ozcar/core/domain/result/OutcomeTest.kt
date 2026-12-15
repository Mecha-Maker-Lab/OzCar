package com.ozcar.core.domain.result

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class OutcomeTest {
    @Test fun `map transforms success and keeps failure`() {
        assertThat(Outcome.Success(2).map { it * 3 }).isEqualTo(Outcome.Success(6))
        val failure: Outcome<Int> = Outcome.Failure(AppError.Offline)
        assertThat(failure.map { it * 3 }).isEqualTo(failure)
    }

    @Test fun `getOrNull`() {
        assertThat(Outcome.Success("x").getOrNull()).isEqualTo("x")
        val failed: Outcome<String> = Outcome.Failure(AppError.RootDenied)
        assertThat(failed.getOrNull()).isNull()
    }
}
