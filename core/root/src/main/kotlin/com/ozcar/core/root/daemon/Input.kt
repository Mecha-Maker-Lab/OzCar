package com.ozcar.core.root.daemon

import android.annotation.SuppressLint
import android.os.SystemClock
import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent
import java.lang.reflect.Method

/**
 * حقن أحداث اللمس والمفاتيح في شاشة محددة بمعرّفها.
 * نستخدم InputManager(Global).injectInputEvent المخفية مع MotionEvent.setDisplayId،
 * وهذا أسرع بكثير من تشغيل أمر `input` لكل حدث.
 */
@SuppressLint("PrivateApi", "DiscouragedPrivateApi")
internal class Input {
    private val manager: Any by lazy {
        runCatching { Class.forName("android.hardware.input.InputManagerGlobal").getMethod("getInstance").invoke(null) }
            .getOrNull()
            ?: android.hardware.input.InputManager::class.java.getDeclaredMethod("getInstance").invoke(null)!!
    }
    private val injectMethod: Method by lazy {
        manager.javaClass.getMethod("injectInputEvent", InputEvent::class.java, Int::class.javaPrimitiveType)
    }
    private val setDisplayId: Method by lazy {
        InputEvent::class.java.getMethod("setDisplayId", Int::class.javaPrimitiveType)
    }

    // وقت بدء الضغط لكل شاشة، لأن أحداث MOVE وUP يجب أن تحمل نفس downTime
    private val downTimes = HashMap<Int, Long>()

    @Synchronized
    fun touch(displayId: Int, action: Int, x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        if (action == MotionEvent.ACTION_DOWN) downTimes[displayId] = now
        val downTime = downTimes[displayId] ?: now
        val event = MotionEvent.obtain(downTime, now, action, x, y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        inject(event, displayId)
        event.recycle()
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) downTimes.remove(displayId)
    }

    fun tap(displayId: Int, x: Float, y: Float) {
        touch(displayId, MotionEvent.ACTION_DOWN, x, y)
        touch(displayId, MotionEvent.ACTION_UP, x, y)
    }

    /** قرص بإصبعين متماثلين أفقيًا حول المركز، على خطوات خلال المدة المطلوبة. */
    @Synchronized
    fun pinch(displayId: Int, cx: Float, cy: Float, startSpan: Float, endSpan: Float, durationMs: Long) {
        val steps = PINCH_STEPS
        val downTime = SystemClock.uptimeMillis()
        val props = Array(2) { i ->
            MotionEvent.PointerProperties().apply {
                id = i
                toolType = MotionEvent.TOOL_TYPE_FINGER
            }
        }
        fun coords(span: Float) = Array(2) { i ->
            MotionEvent.PointerCoords().apply {
                x = cx + (if (i == 0) -span else span) / 2
                y = cy
                pressure = 1f
                size = 1f
            }
        }
        fun send(action: Int, span: Float, count: Int) {
            val e = MotionEvent.obtain(
                downTime, SystemClock.uptimeMillis(), action, count, props, coords(span),
                0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0,
            )
            inject(e, displayId)
            e.recycle()
        }
        send(MotionEvent.ACTION_DOWN, startSpan, 1)
        send(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), startSpan, 2)
        for (i in 1..steps) {
            send(MotionEvent.ACTION_MOVE, startSpan + (endSpan - startSpan) * i / steps, 2)
            SystemClock.sleep(durationMs / steps)
        }
        send(MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), endSpan, 2)
        send(MotionEvent.ACTION_UP, endSpan, 1)
    }

    fun key(displayId: Int, keyCode: Int) {
        val now = SystemClock.uptimeMillis()
        listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP).forEach { action ->
            val e = KeyEvent(now, now, action, keyCode, 0, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0, InputDevice.SOURCE_KEYBOARD)
            inject(e, displayId)
        }
    }

    private fun inject(event: InputEvent, displayId: Int) {
        runCatching {
            setDisplayId.invoke(event, displayId)
            injectMethod.invoke(manager, event, INJECT_ASYNC)
        }
    }

    private companion object {
        const val INJECT_ASYNC = 0
        const val PINCH_STEPS = 8
    }
}
