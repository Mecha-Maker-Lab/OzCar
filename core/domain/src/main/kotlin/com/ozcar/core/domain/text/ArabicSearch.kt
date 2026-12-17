package com.ozcar.core.domain.text

/**
 * تطبيع النص العربي للبحث: حذف التشكيل والتطويل، وتوحيد الهمزات والألف والتاء المربوطة والياء،
 * فيجد "احمد" كلمة "أحمد" و"مدرسه" كلمة "مدرسة". مع تجاهل حالة الأحرف اللاتينية.
 */
object ArabicSearch {
    private val diacritics = Regex("[\\u064B-\\u065F\\u0670\\u0640]")

    fun normalize(text: String): String {
        val noMarks = diacritics.replace(text, "")
        val sb = StringBuilder(noMarks.length)
        for (ch in noMarks) {
            sb.append(
                when (ch) {
                    'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                    'ة' -> 'ه'
                    'ى', 'ئ' -> 'ي'
                    'ؤ' -> 'و'
                    else -> ch.lowercaseChar()
                },
            )
        }
        return sb.toString().trim()
    }

    fun matches(candidate: String, query: String): Boolean {
        val q = normalize(query)
        return q.isEmpty() || normalize(candidate).contains(q)
    }
}
