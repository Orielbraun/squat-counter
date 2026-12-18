package com.squats.counter.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/** Hebrew names of days and months, written out so they never depend on the phone's language files. */
object Fmt {
    val months = listOf(
        "ינואר", "פברואר", "מרץ", "אפריל", "מאי", "יוני",
        "יולי", "אוגוסט", "ספטמבר", "אוקטובר", "נובמבר", "דצמבר",
    )

    private val dayNames = mapOf(
        DayOfWeek.SUNDAY to "ראשון", DayOfWeek.MONDAY to "שני", DayOfWeek.TUESDAY to "שלישי",
        DayOfWeek.WEDNESDAY to "רביעי", DayOfWeek.THURSDAY to "חמישי", DayOfWeek.FRIDAY to "שישי",
        DayOfWeek.SATURDAY to "שבת",
    )

    private val dayLetters = mapOf(
        DayOfWeek.SUNDAY to "א", DayOfWeek.MONDAY to "ב", DayOfWeek.TUESDAY to "ג",
        DayOfWeek.WEDNESDAY to "ד", DayOfWeek.THURSDAY to "ה", DayOfWeek.FRIDAY to "ו",
        DayOfWeek.SATURDAY to "ש",
    )

    fun letter(day: DayOfWeek): String = dayLetters.getValue(day)

    fun dayName(day: DayOfWeek): String = dayNames.getValue(day)

    /** "יום שישי, 18 בדצמבר" */
    fun longDate(d: LocalDate): String {
        val name = if (d.dayOfWeek == DayOfWeek.SATURDAY) "שבת" else "יום ${dayName(d.dayOfWeek)}"
        return "$name, ${shortDate(d)}"
    }

    /** "18 בדצמבר" */
    fun shortDate(d: LocalDate): String = "${d.dayOfMonth} ב${months[d.monthValue - 1]}"

    fun monthYear(year: Int, month: Int): String = "${months[month - 1]} $year"

    fun time(ms: Long): String {
        val t = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalTime()
        return String.format(Locale.US, "%02d:%02d", t.hour, t.minute)
    }

    fun clock(hour: Int, minute: Int): String = String.format(Locale.US, "%02d:%02d", hour, minute)

    fun num(n: Int): String = String.format(Locale.US, "%,d", n)

    /** The 7 days of a week in order, starting at weekStart (1 = Monday ... 7 = Sunday). */
    fun weekOrder(weekStart: Int): List<DayOfWeek> = (0 until 7).map { DayOfWeek.of((weekStart - 1 + it) % 7 + 1) }
}
