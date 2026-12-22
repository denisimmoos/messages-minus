package com.redpantyhose.messages_minus.data

import java.util.Locale

/**
 * The calendars the app renders dates in (#363). There is no setting:
 * [forLanguage] gives a Persian phone Jalali and an Arabic one Hijri.
 *
 * [icuKeyword] is the CLDR calendar keyword handed to android.icu. It is null
 * for Gregorian on purpose: that path stays on the platform java.time
 * formatter, which is the only one testable off-device.
 */
enum class CalendarSystem(val icuKeyword: String?) {
    GREGORIAN(null),
    PERSIAN("persian"),
    HIJRI_UMALQURA("islamic-umalqura");

    companion object {
        /** The local calendar a language expects to read its dates in. */
        fun forLanguage(locale: Locale = Locale.getDefault()): CalendarSystem = when (locale.language) {
            "fa" -> PERSIAN
            "ar" -> HIJRI_UMALQURA
            else -> GREGORIAN
        }
    }
}
