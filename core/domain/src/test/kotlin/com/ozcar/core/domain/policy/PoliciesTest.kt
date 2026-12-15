package com.ozcar.core.domain.policy

import com.google.common.truth.Truth.assertThat
import com.ozcar.core.domain.model.InputMethod.CAR_KEYBOARD
import com.ozcar.core.domain.model.InputMethod.PHONE_KEYBOARD
import com.ozcar.core.domain.model.InputMethod.VOICE
import kotlin.random.Random
import org.junit.Test

class PoliciesTest {
    @Test fun `input method valid sets`() {
        assertThat(InputMethodRules.isValid(setOf(CAR_KEYBOARD))).isTrue()
        assertThat(InputMethodRules.isValid(setOf(PHONE_KEYBOARD, VOICE))).isTrue()
        assertThat(InputMethodRules.isValid(setOf(CAR_KEYBOARD, VOICE))).isFalse()
        assertThat(InputMethodRules.isValid(emptySet())).isFalse()
        assertThat(InputMethodRules.isValid(setOf(CAR_KEYBOARD, PHONE_KEYBOARD, VOICE))).isFalse()
    }

    @Test fun `toggle keeps rules`() {
        assertThat(InputMethodRules.toggle(setOf(PHONE_KEYBOARD), CAR_KEYBOARD)).containsExactly(CAR_KEYBOARD)
        assertThat(InputMethodRules.toggle(setOf(CAR_KEYBOARD), VOICE)).containsExactly(VOICE)
        assertThat(InputMethodRules.toggle(setOf(PHONE_KEYBOARD), VOICE)).containsExactly(PHONE_KEYBOARD, VOICE)
        assertThat(InputMethodRules.toggle(setOf(PHONE_KEYBOARD, VOICE), VOICE)).containsExactly(PHONE_KEYBOARD)
        // لا يمكن إلغاء آخر طريقة
        assertThat(InputMethodRules.toggle(setOf(VOICE), VOICE)).containsExactly(VOICE)
    }

    @Test fun `favorites policy`() {
        assertThat(FavoritesPolicy(null).canAdd(10_000)).isTrue()
        assertThat(FavoritesPolicy(4).canAdd(3)).isTrue()
        assertThat(FavoritesPolicy(4).canAdd(4)).isFalse()
    }

    @Test fun `ads never in first session, reward window, or safe mode`() {
        val p = AdPolicy()
        assertThat(p.shouldShowAds(1, 0, 100, false)).isFalse()
        assertThat(p.shouldShowAds(2, 0, 100, false)).isTrue()
        assertThat(p.shouldShowAds(2, 200, 100, false)).isFalse()
        assertThat(p.shouldShowAds(2, 100, 100, false)).isTrue()
        assertThat(p.shouldShowAds(5, 0, 100, true)).isFalse()
        assertThat(AdPolicy.REWARD_AD_FREE_MS).isEqualTo(86_400_000L)
    }

    @Test fun `safe mode after two crashes`() {
        assertThat(SafeModePolicy.isSafeMode(1)).isFalse()
        assertThat(SafeModePolicy.isSafeMode(2)).isTrue()
    }

    @Test fun `stream watchdog`() {
        assertThat(StreamWatchdog.evaluate(true, true, true)).isEqualTo(StreamHealth.OK)
        assertThat(StreamWatchdog.evaluate(false, true, true)).isEqualTo(StreamHealth.STREAM_LOST)
        assertThat(StreamWatchdog.evaluate(true, false, true)).isEqualTo(StreamHealth.STREAM_LOST)
        assertThat(StreamWatchdog.evaluate(true, true, false)).isEqualTo(StreamHealth.APP_STOPPED)
    }

    @Test fun `parental gate numbers in range and answer check`() {
        val gate = ParentalGate(Random(7))
        repeat(50) {
            val q = gate.next()
            assertThat(q.a).isIn(11..39)
            assertThat(q.b).isIn(11..39)
            assertThat(q.isCorrect(" ${q.a + q.b} ")).isTrue()
            assertThat(q.isCorrect("${q.a + q.b + 1}")).isFalse()
            assertThat(q.isCorrect("abc")).isFalse()
        }
    }
}
