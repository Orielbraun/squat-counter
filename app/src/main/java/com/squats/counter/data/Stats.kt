package com.squats.counter.data

import java.time.LocalDate
import java.time.YearMonth

enum class Span(val label: String) { WEEK("שבוע"), MONTH("חודש"), YEAR("שנה") }

data class Period(val span: Span, val from: LocalDate, val to: LocalDate, val label: String)

data class PeriodStats(
    val total: Int,
    val sets: Int,
    val activeDays: Int,
    val goalDays: Int,
    val elapsedDays: Int,
    val best: DayTotal?,
) {
    val average: Int get() = if (elapsedDays > 0) total / elapsedDays else 0
}

object Stats {
    /** The week, month or year that is [offset] periods before the one that holds [today]. */
    fun period(span: Span, offset: Int, today: LocalDate, weekStart: Int): Period = when (span) {
        Span.WEEK -> {
            val thisStart = today.minusDays(((today.dayOfWeek.value - weekStart + 7) % 7).toLong())
            val from = thisStart.minusWeeks(offset.toLong())
            val to = from.plusDays(6)
            val label = when {
                offset == 0 -> "השבוע"
                offset == 1 -> "שבוע שעבר"
                from.month == to.month -> "${from.dayOfMonth}–${Fmt.shortDate(to)}"
                else -> "${Fmt.shortDate(from)} – ${Fmt.shortDate(to)}"
            }
            val withYear = if (to.year != today.year && offset > 1) "$label ${to.year}" else label
            Period(span, from, to, withYear)
        }
        Span.MONTH -> {
            val ym = YearMonth.from(today).minusMonths(offset.toLong())
            Period(span, ym.atDay(1), ym.atEndOfMonth(), Fmt.monthYear(ym.year, ym.monthValue))
        }
        Span.YEAR -> {
            val year = today.year - offset
            Period(span, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31), "$year")
        }
    }

    fun statsOf(period: Period, map: Map<String, DayTotal>, goal: Int, today: LocalDate): PeriodStats {
        val end = if (period.to.isAfter(today)) today else period.to
        var total = 0
        var sets = 0
        var active = 0
        var goalDays = 0
        var elapsed = 0
        var best: DayTotal? = null
        var d = period.from
        while (!d.isAfter(end)) {
            elapsed++
            map[d.toString()]?.let { t ->
                total += t.total
                sets += t.sets
                if (t.total > 0) active++
                if (t.total >= goal) goalDays++
                if (best == null || t.total > best!!.total) best = t
            }
            d = d.plusDays(1)
        }
        return PeriodStats(total, sets, active, goalDays, elapsed, best)
    }

    /** Days in a row, up to today, on which the goal was met. Today counts only once it is met. */
    fun currentStreak(map: Map<String, DayTotal>, goal: Int, today: LocalDate): Int {
        fun ok(d: LocalDate) = (map[d.toString()]?.total ?: 0) >= goal
        var d = if (ok(today)) today else today.minusDays(1)
        var n = 0
        while (ok(d) && n < 20000) {
            n++
            d = d.minusDays(1)
        }
        return n
    }

    fun bestStreak(all: List<DayTotal>, goal: Int): Int {
        var best = 0
        var run = 0
        var prev: LocalDate? = null
        for (t in all.sortedBy { it.date }) {
            val d = runCatching { LocalDate.parse(t.date) }.getOrNull() ?: continue
            if (t.total >= goal) {
                run = if (prev != null && prev.plusDays(1) == d) run + 1 else 1
                prev = d
                if (run > best) best = run
            } else {
                run = 0
                prev = null
            }
        }
        return best
    }
}
