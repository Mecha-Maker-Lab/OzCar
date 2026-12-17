package com.ozcar.core.domain.policy

import com.ozcar.core.domain.model.InputMethod
import javax.inject.Inject

/**
 * قواعد طرق الإدخال: يختار المستخدم واحدة من (A) لوحة السيارة، (B) لوحة الهاتف، (C) الصوت،
 * والاستثناء الوحيد المسموح هو (B) و(C) معًا. المجموعة الفارغة غير مسموحة.
 */
object InputMethodRules {
    fun isValid(methods: Set<InputMethod>): Boolean = when (methods.size) {
        1 -> true
        2 -> methods == setOf(InputMethod.PHONE_KEYBOARD, InputMethod.VOICE)
        else -> false
    }

    /**
     * يطبّق تبديل طريقة مع الحفاظ على صلاحية المجموعة:
     * تفعيل A يلغي الباقي، وتفعيل B أو C يلغي A، ولا نسمح بإلغاء آخر طريقة.
     */
    fun toggle(current: Set<InputMethod>, method: InputMethod): Set<InputMethod> {
        val next = when {
            method in current -> current - method
            method == InputMethod.CAR_KEYBOARD -> setOf(InputMethod.CAR_KEYBOARD)
            else -> (current - InputMethod.CAR_KEYBOARD) + method
        }
        return if (isValid(next)) next else current
    }
}

/** حد المفضلة: null = بلا حد (نسخة full). جاهز لطبقة مجانية/مدفوعة لاحقًا. */
data class FavoritesPolicy(val maxFavorites: Int?) {
    fun canAdd(currentCount: Int): Boolean = maxFavorites == null || currentCount < maxFavorites
}

/**
 * متى تظهر الإعلانات (على شاشات الهاتف فقط، وليس على شاشة السيارة أبدًا):
 * لا إعلانات في الجلسة الأولى، ولا في الوضع الآمن، ولا خلال فترة المكافأة الخالية من الإعلانات.
 */
class AdPolicy @Inject constructor() {
    fun shouldShowAds(sessionCount: Int, adFreeUntil: Long, now: Long, safeMode: Boolean): Boolean =
        sessionCount >= FIRST_AD_SESSION && now >= adFreeUntil && !safeMode

    companion object {
        const val FIRST_AD_SESSION = 2

        /** مكافأة الإعلان الاختياري: 24 ساعة بلا إعلانات شريطية. */
        const val REWARD_AD_FREE_MS = 24L * 60 * 60 * 1000
    }
}

/** الوضع الآمن: بعد عطلين متتاليين عند البدء نوقف الإعلانات والمزامنة مؤقتًا. */
object SafeModePolicy {
    const val CRASH_THRESHOLD = 2
    fun isSafeMode(consecutiveStartupCrashes: Int): Boolean = consecutiveStartupCrashes >= CRASH_THRESHOLD
}

/** حالة البث على شاشة السيارة. */
enum class StreamHealth { OK, APP_STOPPED, STREAM_LOST }

/** يقرر صحة البث من إشارات المراقبة، ليعرض رسالة "إعادة التشغيل" عند الحاجة. */
object StreamWatchdog {
    fun evaluate(surfaceAvailable: Boolean, displayAlive: Boolean, processAlive: Boolean): StreamHealth = when {
        !surfaceAvailable || !displayAlive -> StreamHealth.STREAM_LOST
        !processAlive -> StreamHealth.APP_STOPPED
        else -> StreamHealth.OK
    }
}
