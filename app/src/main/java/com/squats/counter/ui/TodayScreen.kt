@file:OptIn(ExperimentalMaterial3Api::class)

package com.squats.counter.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.squats.counter.data.AppDb
import com.squats.counter.data.Fmt
import com.squats.counter.data.Prefs
import com.squats.counter.data.Repo
import com.squats.counter.data.Settings
import com.squats.counter.data.Stats
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun TodayScreen(s: Settings, onOpenDay: (LocalDate) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { AppDb.get(context).dao() }
    val today = LocalDate.now()
    val sets by remember(today) { dao.observeDay(today.toString()) }.collectAsState(initial = emptyList())
    val all by remember { dao.observeAllTotals() }.collectAsState(initial = emptyList())
    val map = remember(all) { all.associateBy { it.date } }
    val total = sets.sumOf { it.reps }
    val streak = Stats.currentStreak(map, s.goal, today)

    fun setReps(v: Int) {
        scope.launch {
            Prefs.update(context) { it.copy(reps = v.coerceIn(1, 500)) }
            Repo.refresh(context)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                Fmt.longDate(today),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item { ProgressRing(total, s.goal) }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("${sets.size}", "סדרות היום", Modifier.weight(1f))
                StatTile(
                    if (total >= s.goal) "✓" else Fmt.num(s.goal - total),
                    if (total >= s.goal) "היעד הושג" else "נשארו ליעד",
                    Modifier.weight(1f),
                )
                StatTile(
                    "$streak",
                    if (streak == 1) "יום ברצף" else "ימים ברצף",
                    Modifier.weight(1f),
                )
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("חזרות בסדרה הבאה", style = MaterialTheme.typography.labelLarge)
                    Stepper(s.reps, 1, { setReps(it) }, big = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        s.presets.forEach { p ->
                            FilterChip(
                                selected = p == s.reps,
                                onClick = { setReps(p) },
                                label = { Text("$p") },
                            )
                        }
                    }
                }
            }
        }
        item {
            Button(
                onClick = { scope.launch { Repo.addSet(context, s.reps) } },
                modifier = Modifier.fillMaxWidth().height(60.dp),
            ) {
                Text("סיימתי סדרה של ${s.reps}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
        if (sets.isEmpty()) {
            item {
                Text(
                    "עוד לא נרשמו סדרות היום.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("הסדרות של היום", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { scope.launch { Repo.undoLast(context) } }) { Text("ביטול האחרונה") }
                }
            }
            val ordered = sets.reversed()
            itemsIndexed(ordered, key = { _, set -> set.id }) { i, set ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("סדרה ${ordered.size - i}", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text("${set.reps} חזרות", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text(Fmt.time(set.time), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    IconButton(onClick = { scope.launch { Repo.delete(context, set) } }) {
                        Icon(Icons.Outlined.Delete, contentDescription = "מחיקת הסדרה")
                    }
                }
            }
            item {
                TextButton(onClick = { onOpenDay(today) }) { Text("עריכת היום") }
            }
        }
    }
}

@Composable
fun ProgressRing(total: Int, goal: Int) {
    val c = MaterialTheme.colorScheme
    val target = (total.toFloat() / goal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val progress by animateFloatAsState(target, label = "ring")
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(220.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 18.dp.toPx()
                val inset = stroke / 2
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(
                    color = c.surfaceVariant,
                    startAngle = 0f, sweepAngle = 360f, useCenter = false,
                    topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke),
                )
                if (progress > 0f) {
                    drawArc(
                        color = c.primary,
                        startAngle = -90f, sweepAngle = 360f * progress, useCenter = false,
                        topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Fmt.num(total), fontSize = 56.sp, fontWeight = FontWeight.Bold, color = c.onBackground)
                Text(
                    if (total >= goal) "היעד הושג!" else "מתוך ${Fmt.num(goal)}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.onSurfaceVariant,
                )
            }
        }
    }
}
