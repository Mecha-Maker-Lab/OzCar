package com.ozcar.core.domain.touch

/** أوامر الإدخال التي تُحقن في الشاشة الافتراضية، بإحداثيات الشاشة الافتراضية نفسها. */
sealed interface TouchCommand {
    data class Tap(val x: Float, val y: Float) : TouchCommand
    data class Down(val x: Float, val y: Float) : TouchCommand
    data class Move(val x: Float, val y: Float) : TouchCommand
    data class Up(val x: Float, val y: Float) : TouchCommand

    /** قرص بإصبعين حول نقطة: من مسافة إلى أخرى. */
    data class Pinch(
        val centerX: Float,
        val centerY: Float,
        val startSpan: Float,
        val endSpan: Float,
        val durationMs: Long,
    ) : TouchCommand

    data class Key(val key: NavKey) : TouchCommand
}

/** مفاتيح التنقل المعروضة في شريط السيارة. */
enum class NavKey { BACK, HOME, RECENTS, ENTER, DEL }
