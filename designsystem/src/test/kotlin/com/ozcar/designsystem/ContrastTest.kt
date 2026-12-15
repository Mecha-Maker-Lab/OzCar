package com.ozcar.designsystem

import androidx.compose.ui.graphics.Color
import com.google.common.truth.Truth.assertWithMessage
import com.ozcar.designsystem.theme.LightOzColors
import com.ozcar.designsystem.theme.OzColors
import com.ozcar.designsystem.theme.PureBlackOzColors
import com.ozcar.designsystem.theme.SoftBlackOzColors
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.junit.Test

/**
 * كل زوج نص/خلفية مستخدم يحقق WCAG AA (4.5:1 للنص، 3:1 للحدود والأيقونات)،
 * وألوان الحالات تبقى مميزة لمن لديهم عمى ألوان (أحمر/أخضر).
 */
class ContrastTest {
    private val themes = mapOf("light" to LightOzColors, "pureBlack" to PureBlackOzColors, "softBlack" to SoftBlackOzColors)

    private fun lin(c: Float) = if (c <= 0.03928f) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    private fun lum(c: Color) = 0.2126 * lin(c.red) + 0.7152 * lin(c.green) + 0.0722 * lin(c.blue)
    private fun ratio(a: Color, b: Color): Double {
        val l1 = lum(a)
        val l2 = lum(b)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    private fun textPairs(c: OzColors) = listOf(
        "ink/background" to (c.ink to c.background), "ink/surface" to (c.ink to c.surface),
        "inkMuted/background" to (c.inkMuted to c.background), "inkMuted/surface" to (c.inkMuted to c.surface),
        "ink/surfaceMuted" to (c.ink to c.surfaceMuted), "onAccent/accent" to (c.onAccent to c.accent),
        "success/background" to (c.success to c.background), "warning/background" to (c.warning to c.background),
        "error/background" to (c.error to c.background), "error/surface" to (c.error to c.surface),
        "info/background" to (c.info to c.background), "ink/hovered" to (c.ink to c.hovered), "ink/selected" to (c.ink to c.selected),
    )

    @Test fun `text pairs pass AA in every theme`() {
        themes.forEach { (name, c) ->
            textPairs(c).forEach { (pair, colors) ->
                assertWithMessage("$name $pair").that(ratio(colors.first, colors.second)).isAtLeast(4.5)
            }
        }
    }

    @Test fun `borders, accent and focus pass 3 to 1`() {
        themes.forEach { (name, c) ->
            listOf("border" to c.border, "accent" to c.accent, "focus" to c.focus).forEach { (n, col) ->
                assertWithMessage("$name $n").that(ratio(col, c.background)).isAtLeast(3.0)
            }
        }
    }

    // محاكاة عمى الأخضر (Deuteranopia) بمصفوفة Machado 2009
    private fun deutan(c: Color): Triple<Double, Double, Double> {
        val r = c.red.toDouble()
        val g = c.green.toDouble()
        val b = c.blue.toDouble()
        return Triple(0.367 * r + 0.861 * g - 0.228 * b, 0.280 * r + 0.673 * g + 0.047 * b, -0.012 * r + 0.043 * g + 0.969 * b)
    }

    @Test fun `success and error stay distinguishable for color blind users`() {
        themes.forEach { (name, c) ->
            val s = deutan(c.success)
            val e = deutan(c.error)
            val distance = abs(s.first - e.first) + abs(s.second - e.second) + abs(s.third - e.third)
            assertWithMessage("$name success vs error").that(distance).isAtLeast(0.15)
        }
    }
}
