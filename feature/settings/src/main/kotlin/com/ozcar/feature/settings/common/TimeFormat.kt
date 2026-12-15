package com.ozcar.feature.settings.common

import android.content.res.Resources
import android.icu.text.DateFormat
import android.icu.util.IslamicCalendar
import android.icu.util.ULocale
import com.ozcar.feature.settings.R
import java.util.Date
import java.util.Locale

/**
 * تنسيق الأوقات: نسبي حتى 24 ساعة ("منذ 5 دقائق")، ثم تاريخ ميلادي وتحته هجري للعربية.
 * الأرقام لاتينية دائمًا (نظام الأرقام latn).
 */
object TimeFormat {
    private const val MINUTE = 60_000L
    private const val HOUR = 60 * MINUTE
    private const val DAY = 24 * HOUR

    fun relative(res: Resources, then: Long, now: Long, language: String): String {
        val diff = (now - then).coerceAtLeast(0)
        return when {
            diff < MINUTE -> res.getString(R.string.sync_just_now)
            diff < HOUR -> (diff / MINUTE).toInt().let { res.getQuantityString(R.plurals.minutes_ago, it, it.toString()) }
            diff < DAY -> (diff / HOUR).toInt().let { res.getQuantityString(R.plurals.hours_ago, it, it.toString()) }
            else -> absolute(then, language)
        }
    }

    /** تاريخ كامل: ميلادي، ثم هجري بين قوسين في العربية. */
    fun absolute(time: Long, language: String): String {
        val locale = ULocale("$language@numbers=latn")
        val gregorian = DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(time))
        if (language != "ar") return gregorian
        val hijriLocale = ULocale("ar@calendar=islamic-umalqura;numbers=latn")
        val fmt = DateFormat.getDateInstance(IslamicCalendar(hijriLocale), DateFormat.MEDIUM, hijriLocale)
        return "$gregorian (${fmt.format(Date(time))})"
    }

    /** الساعة فقط (لنهاية المكافأة)، بأرقام لاتينية. */
    fun timeOfDay(time: Long, language: String): String =
        DateFormat.getTimeInstance(DateFormat.SHORT, ULocale("$language@numbers=latn")).format(Date(time))

    /** رقم بأرقام لاتينية دائمًا. */
    fun number(value: Int): String = String.format(Locale.ROOT, "%d", value)
}
