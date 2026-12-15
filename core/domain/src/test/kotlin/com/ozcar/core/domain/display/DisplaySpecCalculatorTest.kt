package com.ozcar.core.domain.display

import com.google.common.truth.Truth.assertThat
import com.ozcar.core.domain.model.DisplaySpec
import com.ozcar.core.domain.model.SurfaceSpec
import org.junit.Assert.assertThrows
import org.junit.Test

class DisplaySpecCalculatorTest {
    private val calc = DisplaySpecCalculator()

    @Test fun `typical car screen is kept`() {
        assertThat(calc.calculate(SurfaceSpec(1280, 720, 160))).isEqualTo(DisplaySpec(1280, 720, 160, 30))
    }

    @Test fun `portrait surface becomes landscape`() {
        val spec = calc.calculate(SurfaceSpec(720, 1280, 160))
        assertThat(spec.width).isGreaterThan(spec.height)
    }

    @Test fun `large screens are capped at 1920 keeping ratio and scaling dpi`() {
        val spec = calc.calculate(SurfaceSpec(3840, 1080, 320))
        assertThat(spec.width).isEqualTo(1920)
        assertThat(spec.height).isEqualTo(540)
        assertThat(spec.dpi).isEqualTo(160)
    }

    @Test fun `dimensions are even and dpi clamped`() {
        val spec = calc.calculate(SurfaceSpec(801, 481, 50))
        assertThat(spec.width % 2).isEqualTo(0)
        assertThat(spec.height % 2).isEqualTo(0)
        assertThat(spec.dpi).isEqualTo(DisplaySpecCalculator.MIN_DPI)
        assertThat(calc.calculate(SurfaceSpec(800, 480, 900)).dpi).isEqualTo(DisplaySpecCalculator.MAX_DPI)
    }

    @Test fun `empty surface rejected`() {
        assertThrows(IllegalArgumentException::class.java) { calc.calculate(SurfaceSpec(0, 480, 160)) }
    }
}
