package com.squats.counter.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.squats.counter.data.AppDb
import com.squats.counter.data.Fmt
import com.squats.counter.data.Repo
import com.squats.counter.data.Settings
import kotlinx.coroutines.launch
import java.time.LocalDate

/** One day: its sets, deleting a set, and adding one that was forgotten. */
@Composable
fun DayDialog(date: LocalDate, s: Settings, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { AppDb.get(context).dao() }
    val sets by remember(date) { dao.observeDay(date.toString()) }.collectAsState(initial = emptyList())
    var reps by remember { mutableIntStateOf(s.reps) }
    val total = sets.sumOf { it.reps }
    val c = MaterialTheme.colorScheme

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(28.dp), color = c.background) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(Fmt.longDate(date), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    "סך הכול ${Fmt.num(total)} · " + if (sets.size == 1) "סדרה אחת" else "${sets.size} סדרות",
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.onSurfaceVariant,
                )
                if (sets.isEmpty()) {
                    Text("אין סדרות ביום הזה.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                } else {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                        itemsIndexed(sets, key = { _, set -> set.id }) { i, set ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("סדרה ${i + 1}", Modifier.weight(1f))
                                Text("${set.reps} חזרות", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                                Text(Fmt.time(set.time), color = c.onSurfaceVariant)
                                IconButton(onClick = { scope.launch { Repo.delete(context, set) } }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "מחיקת הסדרה")
                                }
                            }
                        }
                    }
                }
                HorizontalDivider()
                Text("הוספת סדרה ליום הזה", style = MaterialTheme.typography.titleSmall)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Stepper(reps, 1, { reps = it.coerceIn(1, 500) })
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                        Button(onClick = { scope.launch { Repo.addSet(context, reps, date) } }) { Text("הוספה") }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("סגירה") }
                }
            }
        }
    }
}
