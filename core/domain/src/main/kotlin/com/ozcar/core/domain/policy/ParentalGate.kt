package com.ozcar.core.domain.policy

import kotlin.random.Random

/** سؤال البوابة الأبوية: جمع عددين صغيرين قبل أي إجراء يخرج من التطبيق. */
data class GateQuestion(val a: Int, val b: Int) {
    val answer: Int get() = a + b
    fun isCorrect(input: String): Boolean = input.trim().toIntOrNull() == answer
}

/** يولّد أسئلة البوابة؛ المولّد العشوائي قابل للحقن من أجل الاختبار. */
class ParentalGate(private val random: Random = Random.Default) {
    fun next(): GateQuestion = GateQuestion(random.nextInt(MIN, MAX), random.nextInt(MIN, MAX))

    private companion object {
        const val MIN = 11
        const val MAX = 40
    }
}
