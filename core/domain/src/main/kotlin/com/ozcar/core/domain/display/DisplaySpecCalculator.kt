package com.ozcar.core.domain.display

import com.ozcar.core.domain.model.DisplaySpec
import com.ozcar.core.domain.model.SurfaceSpec
import javax.inject.Inject

/**
 * يحسب أبعاد الشاشة الافتراضية من سطح السيارة بملف أداء "متوازن":
 * - أفقي دائمًا (العرض ≥ الارتفاع)؛
 * - نحد الضلع الأطول بـ 1920 بكسل لتقليل الحرارة واستهلاك البطارية، مع الحفاظ على النسبة؛
 * - كثافة البكسل تتغير بنفس النسبة كي يبقى حجم العناصر كما هو؛
 * - 30 إطارًا في الثانية.
 */
class DisplaySpecCalculator @Inject constructor() {

    fun calculate(surface: SurfaceSpec): DisplaySpec {
        require(surface.width > 0 && surface.height > 0) { "surface must be non-empty" }
        val landscapeW = maxOf(surface.width, surface.height)
        val landscapeH = minOf(surface.width, surface.height)
        val factor = if (landscapeW > MAX_LONG_SIDE) MAX_LONG_SIDE.toFloat() / landscapeW else 1f
        // أبعاد زوجية لأن بعض مشفرات الصورة ترفض الأبعاد الفردية
        val w = even((landscapeW * factor).toInt())
        val h = even((landscapeH * factor).toInt())
        val dpi = (surface.dpi * factor).toInt().coerceIn(MIN_DPI, MAX_DPI)
        return DisplaySpec(width = w, height = h, dpi = dpi, fps = TARGET_FPS)
    }

    private fun even(v: Int) = (v - v % 2).coerceAtLeast(2)

    companion object {
        const val TARGET_FPS = 30
        const val MAX_LONG_SIDE = 1920
        const val MIN_DPI = 120
        const val MAX_DPI = 480
    }
}
