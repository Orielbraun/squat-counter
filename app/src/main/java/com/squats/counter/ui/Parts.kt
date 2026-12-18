package com.squats.counter.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

/** A number with − and + beside it. */
@Composable
fun Stepper(value: Int, step: Int, onChange: (Int) -> Unit, big: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(onClick = { onChange(value - step) }) {
            Text("−", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            "$value",
            modifier = Modifier.widthIn(min = if (big) 110.dp else 60.dp),
            textAlign = TextAlign.Center,
            style = if (big) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        FilledTonalIconButton(onClick = { onChange(value + step) }) {
            Icon(Icons.Filled.Add, contentDescription = "הוספה")
        }
    }
}

@Composable
fun NumberRow(title: String, value: Int, step: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Stepper(value, step, onChange)
    }
}

/** A small tile: a value and its name. */
@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
    }
}

/**
 * Bars on one base line, with a dashed goal line. Time runs left to right,
 * so the chart is drawn left to right in every language.
 */
@Composable
fun BarChart(values: List<Int>, labels: List<String>, highlight: Int, goal: Int?, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val max = maxOf(values.maxOrNull() ?: 0, goal ?: 0, 1)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier) {
            Canvas(Modifier.fillMaxWidth().height(170.dp)) {
                val n = values.size.coerceAtLeast(1)
                val slot = size.width / n
                val barWidth = slot * if (n > 14) 0.7f else 0.6f
                val radius = (barWidth / 2).coerceAtMost(8.dp.toPx())
                values.forEachIndexed { i, v ->
                    val h = if (v > 0) (size.height * v / max).coerceAtLeast(4.dp.toPx()) else 3.dp.toPx()
                    val x = slot * i + (slot - barWidth) / 2
                    val color = when {
                        i == highlight -> c.primary
                        goal != null && v >= goal -> c.primary.copy(alpha = 0.7f)
                        v > 0 -> c.primary.copy(alpha = 0.4f)
                        else -> c.outline.copy(alpha = 0.35f)
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, size.height - h),
                        size = Size(barWidth, h),
                        cornerRadius = CornerRadius(radius, radius),
                    )
                }
                if (goal != null && goal > 0) {
                    val y = size.height - size.height * goal / max
                    drawLine(
                        color = c.onSurfaceVariant,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                labels.forEachIndexed { i, label ->
                    Text(
                        label,
                        modifier = Modifier.weight(1f).wrapContentWidth(unbounded = true),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (i == highlight) FontWeight.Bold else FontWeight.Normal,
                        color = if (i == highlight) c.onSurface else c.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
