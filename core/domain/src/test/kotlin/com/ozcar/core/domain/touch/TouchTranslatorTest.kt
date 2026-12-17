package com.ozcar.core.domain.touch

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TouchTranslatorTest {
    // سطح السيارة 800×480 وشاشة افتراضية بضعف الحجم
    private val t = TouchTranslator(800, 480, 1600, 960)

    @Test fun `click scales to display coordinates`() {
        assertThat(t.onClick(100f, 50f)).containsExactly(TouchCommand.Tap(200f, 100f))
    }

    @Test fun `scroll starts drag from last tap anchor and moves opposite to distance`() {
        t.onClick(100f, 100f)
        val first = t.onScroll(10f, 0f)
        assertThat(first).containsExactly(TouchCommand.Down(200f, 200f), TouchCommand.Move(180f, 200f)).inOrder()
        assertThat(t.isDragging).isTrue()
        assertThat(t.onScroll(0f, -5f)).containsExactly(TouchCommand.Move(180f, 210f))
        assertThat(t.endDrag()).containsExactly(TouchCommand.Up(180f, 210f))
        assertThat(t.endDrag()).isEmpty()
    }

    @Test fun `scroll without tap starts at center`() {
        assertThat(t.onScroll(0f, 0f).first()).isEqualTo(TouchCommand.Down(800f, 480f))
    }

    @Test fun `coordinates are clamped inside display`() {
        t.onClick(0f, 0f)
        val moves = t.onScroll(10_000f, 10_000f)
        assertThat(moves.last()).isEqualTo(TouchCommand.Move(0f, 0f))
        assertThat(t.onClick(5_000f, 5_000f)).contains(TouchCommand.Tap(1599f, 959f))
    }

    @Test fun `click during drag lifts finger first`() {
        t.onScroll(1f, 1f)
        val out = t.onClick(10f, 10f)
        assertThat(out.first()).isInstanceOf(TouchCommand.Up::class.java)
        assertThat(out.last()).isEqualTo(TouchCommand.Tap(20f, 20f))
    }

    @Test fun `fling ends with up`() {
        val out = t.onFling(1000f, 0f)
        assertThat(out.first()).isInstanceOf(TouchCommand.Down::class.java)
        assertThat(out.last()).isInstanceOf(TouchCommand.Up::class.java)
        assertThat(out.filterIsInstance<TouchCommand.Move>()).hasSize(4)
        assertThat(t.isDragging).isFalse()
    }

    @Test fun `scale produces pinch and ignores tiny factors`() {
        assertThat(t.onScale(100f, 100f, 1.005f)).isEmpty()
        assertThat(t.onScale(100f, 100f, 0f)).isEmpty()
        val pinch = t.onScale(100f, 100f, 2f).single() as TouchCommand.Pinch
        assertThat(pinch.endSpan).isEqualTo(pinch.startSpan * 2f)
        assertThat(pinch.centerX).isEqualTo(200f)
    }
}
