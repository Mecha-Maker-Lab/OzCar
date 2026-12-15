package com.ozcar.core.domain.time

/** مصدر الوقت بالتوقيت العالمي UTC؛ يُحقن ليسهل اختبار الزمن. */
fun interface Clock {
    fun nowUtcMillis(): Long
}

/** مولّد معرّفات UUID للسجلات القابلة للمزامنة. */
fun interface IdGenerator {
    fun newId(): String
}
