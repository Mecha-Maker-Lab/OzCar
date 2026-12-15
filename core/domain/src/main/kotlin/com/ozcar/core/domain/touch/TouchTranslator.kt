package com.ozcar.core.domain.touch

import kotlin.math.abs

/**
 * يترجم إيماءات سطح Android Auto (نقر، تمرير، قذف، قرص) إلى أوامر لمس كاملة للشاشة الافتراضية.
 *
 * لماذا: مكتبة السيارة لا تعطي أحداث لمس خام (DOWN/MOVE/UP)، بل إيماءات جاهزة.
 * التمرير يصل كفروق متتالية بلا موضع بداية، لذا نبدأ السحب من "نقطة ارتكاز":
 * آخر نقرة إن وُجدت، وإلا منتصف الشاشة. ثم نحرك إصبعًا افتراضيًا ونرفعه عند التوقف.
 *
 * الكائن غير آمن للخيوط المتعددة: يُستدعى دائمًا من خيط واحد (خيط السيارة الرئيسي).
 */
class TouchTranslator(
    private val surfaceWidth: Int,
    private val surfaceHeight: Int,
    private val displayWidth: Int,
    private val displayHeight: Int,
) {
    private val scaleX = displayWidth.toFloat() / surfaceWidth
    private val scaleY = displayHeight.toFloat() / surfaceHeight

    private var anchorX = displayWidth / 2f
    private var anchorY = displayHeight / 2f
    private var dragging = false
    private var fingerX = 0f
    private var fingerY = 0f

    /** هل هناك سحب جارٍ لم يُرفع إصبعه بعد؟ */
    val isDragging: Boolean get() = dragging

    /** نقرة: ننهي أي سحب جارٍ أولًا، ثم ننقر ونحفظ الموضع كنقطة ارتكاز للتمرير التالي. */
    fun onClick(x: Float, y: Float): List<TouchCommand> {
        val out = endDrag().toMutableList()
        val dx = clampX(x * scaleX)
        val dy = clampY(y * scaleY)
        anchorX = dx
        anchorY = dy
        out += TouchCommand.Tap(dx, dy)
        return out
    }

    /**
     * تمرير: الفرق [distanceX]/[distanceY] بمعنى GestureDetector (السابق ناقص الحالي)،
     * لذا يتحرك الإصبع بعكس الإشارة.
     */
    fun onScroll(distanceX: Float, distanceY: Float): List<TouchCommand> {
        val out = mutableListOf<TouchCommand>()
        if (!dragging) {
            dragging = true
            fingerX = anchorX
            fingerY = anchorY
            out += TouchCommand.Down(fingerX, fingerY)
        }
        fingerX = clampX(fingerX - distanceX * scaleX)
        fingerY = clampY(fingerY - distanceY * scaleY)
        out += TouchCommand.Move(fingerX, fingerY)
        return out
    }

    /**
     * قذف: نكمل حركة الإصبع باتجاه السرعة لمسافة قصيرة ثم نرفعه بسرعة،
     * فيرى التطبيق قذفًا حقيقيًا. إن لم يكن هناك سحب نبدأ واحدًا من نقطة الارتكاز.
     */
    fun onFling(velocityX: Float, velocityY: Float): List<TouchCommand> {
        val out = mutableListOf<TouchCommand>()
        if (!dragging) {
            dragging = true
            fingerX = anchorX
            fingerY = anchorY
            out += TouchCommand.Down(fingerX, fingerY)
        }
        val steps = FLING_STEPS
        val totalX = velocityX * scaleX * FLING_SECONDS
        val totalY = velocityY * scaleY * FLING_SECONDS
        repeat(steps) {
            fingerX = clampX(fingerX + totalX / steps)
            fingerY = clampY(fingerY + totalY / steps)
            out += TouchCommand.Move(fingerX, fingerY)
        }
        out += endDrag()
        return out
    }

    /** قرص للتكبير/التصغير حول نقطة التركيز. معامل أقل من 1 = تصغير. */
    fun onScale(focusX: Float, focusY: Float, scaleFactor: Float): List<TouchCommand> {
        if (scaleFactor <= 0f || abs(scaleFactor - 1f) < MIN_SCALE_DELTA) return emptyList()
        val out = endDrag().toMutableList()
        val cx = clampX(focusX * scaleX)
        val cy = clampY(focusY * scaleY)
        val start = PINCH_BASE_SPAN * minOf(scaleX, scaleY)
        out += TouchCommand.Pinch(cx, cy, start, start * scaleFactor, PINCH_DURATION_MS)
        return out
    }

    /** يرفع الإصبع إن كان هناك سحب جارٍ (يُستدعى بعد توقف التمرير لفترة قصيرة). */
    fun endDrag(): List<TouchCommand> {
        if (!dragging) return emptyList()
        dragging = false
        anchorX = fingerX
        anchorY = fingerY
        return listOf(TouchCommand.Up(fingerX, fingerY))
    }

    private fun clampX(v: Float) = v.coerceIn(0f, (displayWidth - 1).toFloat())
    private fun clampY(v: Float) = v.coerceIn(0f, (displayHeight - 1).toFloat())

    companion object {
        /** مدة السكون التي بعدها نعتبر التمرير انتهى ونرفع الإصبع. */
        const val DRAG_IDLE_TIMEOUT_MS = 120L
        private const val FLING_STEPS = 4
        private const val FLING_SECONDS = 0.08f
        private const val MIN_SCALE_DELTA = 0.01f
        private const val PINCH_BASE_SPAN = 300f
        private const val PINCH_DURATION_MS = 160L
    }
}
