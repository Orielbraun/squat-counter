@file:OptIn(ExperimentalMaterial3Api::class)

package com.squats.counter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.squats.counter.data.AppDb
import com.squats.counter.data.DayTotal
import com.squats.counter.data.Fmt
import com.squats.counter.data.Period
import com.squats.counter.data.Settings
import com.squats.counter.data.Span
import com.squats.counter.data.Stats
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

@Composable
fun HistoryScreen(s: Settings, onOpenDay: (LocalDate) -> Unit) {
    val context = LocalContext.current
    val dao = remember { AppDb.get(context).dao() }
    val all by remember { dao.observeAllTotals() }.collectAsState(initial = emptyList())
    val map = remember(all) { all.associateBy { it.date } }
    var span by rememberSaveable { mutableStateOf(Span.WEEK) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val today = LocalDate.now()
    val period = Stats.period(span, offset, today, s.weekStart)
    val stats = Stats.statsOf(period, map, s.goal, today)
    val before = Stats.statsOf(Stats.period(span, offset + 1, today, s.weekStart), map, s.goal, today)
    val firstDate = all.firstOrNull()?.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val canGoBack = firstDate != null && period.from.isAfter(firstDate)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("${Stats.currentStreak(map, s.goal, today)}", "רצף ימים ביעד", Modifier.weight(1f))
                StatTile("${Stats.bestStreak(all, s.goal)}", "שיא רצף", Modifier.weight(1f))
                StatTile(Fmt.num(all.sumOf { it.total }), "סך הכול מאז ההתחלה", Modifier.weight(1f))
            }
        }
        item {
            TabRow(selectedTabIndex = span.ordinal) {
                Span.entries.forEach { sp ->
                    Tab(
                        selected = span == sp,
                        onClick = { span = sp; offset = 0 },
                        text = { Text(sp.label) },
                    )
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { offset++ }, enabled = canGoBack) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "התקופה הקודמת")
                }
                Text(
                    period.label,
                    Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(onClick = { offset-- }, enabled = offset > 0) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "התקופה הבאה")
                }
            }
        }
        item { Summary(span, stats, before, s.goal) }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Chart(period, map, s.goal, today)
                }
            }
        }
        if (span == Span.MONTH) {
            item { MonthGrid(YearMonth.from(period.from), map, s.goal, s.weekStart, today, onOpenDay) }
        }
        val days = daysOf(period, map, today)
        if (days.isNotEmpty()) {
            item {
                Text("ימים", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            items(days, key = { it.date }) { d -> DayRow(d, s.goal, onOpenDay) }
        } else {
            item {
                Text(
                    "אין נתונים בתקופה הזאת.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

private fun daysOf(period: Period, map: Map<String, DayTotal>, today: LocalDate): List<DayTotal> {
    val out = ArrayList<DayTotal>()
    var d = if (period.to.isAfter(today)) today else period.to
    while (!d.isBefore(period.from)) {
        map[d.toString()]?.let { out.add(it) }
        d = d.minusDays(1)
    }
    return out
}

@Composable
private fun Summary(span: Span, st: com.squats.counter.data.PeriodStats, before: com.squats.counter.data.PeriodStats, goal: Int) {
    val change = if (before.total > 0) ((st.total - before.total) * 100f / before.total).roundToInt() else null
    val previous = when (span) {
        Span.WEEK -> "מהשבוע הקודם"
        Span.MONTH -> "מהחודש הקודם"
        Span.YEAR -> "מהשנה הקודמת"
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(Fmt.num(st.total), "סקוואטים", Modifier.weight(1f))
            StatTile(Fmt.num(st.average), "ממוצע ליום", Modifier.weight(1f))
            StatTile(Fmt.num(st.sets), "סדרות", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("${st.goalDays}/${st.elapsedDays}", "ימים ביעד ($goal)", Modifier.weight(1f))
            StatTile(
                st.best?.let { Fmt.num(it.total) } ?: "—",
                st.best?.let { "שיא: " + Fmt.shortDate(LocalDate.parse(it.date)) } ?: "יום שיא",
                Modifier.weight(1f),
            )
            StatTile(
                when {
                    change == null -> "—"
                    change > 0 -> "+$change%"
                    else -> "$change%"
                },
                previous,
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun Chart(period: Period, map: Map<String, DayTotal>, goal: Int, today: LocalDate) {
    when (period.span) {
        Span.WEEK -> {
            val days = (0 until 7).map { period.from.plusDays(it.toLong()) }
            BarChart(
                values = days.map { map[it.toString()]?.total ?: 0 },
                labels = days.map { Fmt.letter(it.dayOfWeek) },
                highlight = days.indexOf(today),
                goal = goal,
            )
        }
        Span.MONTH -> {
            val len = period.to.dayOfMonth
            val days = (0 until len).map { period.from.plusDays(it.toLong()) }
            val marks = setOf(1, 5, 10, 15, 20, 25) + if (len - 25 >= 4) setOf(len) else emptySet()
            BarChart(
                values = days.map { map[it.toString()]?.total ?: 0 },
                labels = days.map { if (it.dayOfMonth in marks) "${it.dayOfMonth}" else "" },
                highlight = days.indexOf(today),
                goal = goal,
            )
        }
        Span.YEAR -> {
            val year = period.from.year
            val values = (1..12).map { m ->
                val ym = YearMonth.of(year, m)
                (1..ym.lengthOfMonth()).sumOf { d -> map[ym.atDay(d).toString()]?.total ?: 0 }
            }
            BarChart(
                values = values,
                labels = (1..12).map { "$it" },
                highlight = if (today.year == year) today.monthValue - 1 else -1,
                goal = null,
            )
            Text(
                "סך הכול לכל חודש",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

/** A calendar of the month. The deeper the color, the closer the day came to the goal. */
@Composable
private fun MonthGrid(
    ym: YearMonth, map: Map<String, DayTotal>, goal: Int, weekStart: Int, today: LocalDate,
    onOpenDay: (LocalDate) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val order = Fmt.weekOrder(weekStart)
    val first = ym.atDay(1)
    val lead = (first.dayOfWeek.value - weekStart + 7) % 7
    val cells: List<LocalDate?> = List(lead) { null } + (1..ym.lengthOfMonth()).map { ym.atDay(it) }
    val rows = cells.chunked(7)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = c.surfaceVariant),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth()) {
                order.forEach { d ->
                    Text(
                        Fmt.letter(d),
                        Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                        color = c.onSurfaceVariant,
                    )
                }
            }
            rows.forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    (0 until 7).forEach { i ->
                        val day = row.getOrNull(i)
                        Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp)) {
                            if (day != null) {
                                val v = map[day.toString()]?.total ?: 0
                                val share = (v.toFloat() / goal.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val future = day.isAfter(today)
                                val fill = if (v > 0) c.primary.copy(alpha = 0.25f + 0.75f * share) else c.background
                                val ink = if (v > 0 && share > 0.55f) c.onPrimary else c.onSurface
                                var m = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)).background(fill)
                                if (day == today) m = m.border(2.dp, c.onSurface, RoundedCornerShape(8.dp))
                                if (!future) m = m.clickable { onOpenDay(day) }
                                Box(m, contentAlignment = Alignment.Center) {
                                    Text(
                                        "${day.dayOfMonth}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (future) c.onSurfaceVariant.copy(alpha = 0.5f) else ink,
                                        fontWeight = if (v >= goal) FontWeight.Bold else FontWeight.Normal,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayRow(d: DayTotal, goal: Int, onOpenDay: (LocalDate) -> Unit) {
    val date = LocalDate.parse(d.date)
    val c = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onOpenDay(date) },
        colors = CardDefaults.cardColors(containerColor = c.surfaceVariant),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Fmt.longDate(date), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    if (d.sets == 1) "סדרה אחת" else "${d.sets} סדרות",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.onSurfaceVariant,
                )
            }
            Text(Fmt.num(d.total), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (d.total >= goal) {
                Text(
                    " ✓",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
