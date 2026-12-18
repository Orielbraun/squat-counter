@file:OptIn(ExperimentalMaterial3Api::class)

package com.squats.counter.ui

import android.Manifest
import android.app.TimePickerDialog
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.squats.counter.data.DataIo
import com.squats.counter.data.Fmt
import com.squats.counter.data.Prefs
import com.squats.counter.data.Reminder
import com.squats.counter.data.Repo
import com.squats.counter.data.Rule
import com.squats.counter.data.Settings
import com.squats.counter.reminders.Notifier
import com.squats.counter.reminders.ReminderScheduler
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate

@Composable
fun SettingsScreen(s: Settings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<Reminder?>(null) }
    var importUri by remember { mutableStateOf<Uri?>(null) }
    var presetsText by remember { mutableStateOf(s.presets.joinToString(", ")) }

    fun save(change: (Settings) -> Settings) {
        scope.launch {
            Prefs.update(context, change)
            Repo.refresh(context)
        }
    }

    fun saveReminders(list: List<Reminder>) {
        val sorted = list.sortedBy { it.hour * 60 + it.minute }
        scope.launch {
            Prefs.update(context) { it.copy(reminders = sorted) }
            ReminderScheduler.scheduleAll(context, sorted)
        }
    }

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    fun io(done: String, block: suspend () -> Int) {
        scope.launch {
            try {
                val n = block()
                toast(done.replace("#", Fmt.num(n)))
            } catch (e: Exception) {
                toast("הפעולה נכשלה. נסה קובץ אחר או מיקום אחר.")
            }
        }
    }

    val stamp = LocalDate.now().toString()
    val exportSets = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) io("נשמרו # סדרות") { DataIo.exportSetsCsv(context, uri) }
    }
    val exportDays = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) io("נשמרו # ימים") { DataIo.exportDaysCsv(context, uri, s.goal) }
    }
    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) io("הגיבוי נשמר: # סדרות") { DataIo.exportJson(context, uri, s) }
    }
    val pickImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importUri = uri
    }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) toast("בלי הרשאה להתראות התזכורות לא יופיעו. אפשר להפעיל אותה בהגדרות הטלפון.")
    }

    fun ensureNotifications() {
        if (Build.VERSION.SDK_INT >= 33 && !Notifier.allowed(context)) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Section("יעד ואימון") {
                NumberRow("יעד יומי", s.goal, 5) { v -> save { it.copy(goal = v.coerceIn(5, 5000)) } }
                NumberRow("חזרות בסדרה", s.reps, 1) { v -> save { it.copy(reps = v.coerceIn(1, 500)) } }
                OutlinedTextField(
                    value = presetsText,
                    onValueChange = { text ->
                        presetsText = text
                        val list = Prefs.parsePresets(text)
                        if (list.isNotEmpty()) save { it.copy(presets = list) }
                    },
                    label = { Text("קיצורים למספר חזרות (מופרדים בפסיק)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("השבוע מתחיל ביום", style = MaterialTheme.typography.bodyLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = s.weekStart == 7, onClick = { save { it.copy(weekStart = 7) } }, label = { Text("ראשון") })
                    FilterChip(selected = s.weekStart == 1, onClick = { save { it.copy(weekStart = 1) } }, label = { Text("שני") })
                }
            }
        }

        item {
            Section("ערכת צבעים") {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Palettes.all.forEach { p ->
                        Swatch(p.name, p.swatch, s.theme == p.id) { save { it.copy(theme = p.id) } }
                    }
                    if (Palettes.dynamicAvailable) {
                        Swatch("צבעי הטלפון", MaterialTheme.colorScheme.outline, s.theme == Palettes.DYNAMIC) {
                            save { it.copy(theme = Palettes.DYNAMIC) }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("system" to "לפי הטלפון", "light" to "בהיר", "dark" to "כהה").forEach { (id, name) ->
                        FilterChip(selected = s.mode == id, onClick = { save { it.copy(mode = id) } }, label = { Text(name) })
                    }
                }
                Text(
                    "הווידג'ט משתמש באותה ערכת צבעים.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Section("תזכורות") {
                if (s.reminders.isEmpty()) {
                    Text(
                        "אין תזכורות. הוסף תזכורת שתשלח התראה בשעה שתבחר, למשל אם עוד לא עשית סקוואטים או אם לא הגעת ליעד.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                s.reminders.forEach { r ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clickable { editing = r }) {
                            Text(Fmt.clock(r.hour, r.minute), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(
                                daysText(r.days) + " · " + ruleText(r.rule, r.amount, s.goal),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { editing = r }) { Icon(Icons.Outlined.Edit, contentDescription = "עריכה") }
                        IconButton(onClick = { saveReminders(s.reminders.filter { it.id != r.id }) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "מחיקה")
                        }
                        Switch(
                            checked = r.enabled,
                            onCheckedChange = { on ->
                                if (on) ensureNotifications()
                                saveReminders(s.reminders.map { if (it.id == r.id) it.copy(enabled = on) else it })
                            },
                        )
                    }
                }
                OutlinedButton(onClick = {
                    ensureNotifications()
                    editing = Reminder(
                        id = (s.reminders.maxOfOrNull { it.id } ?: 0) + 1,
                        hour = 20, minute = 0,
                        days = (1..7).toSet(),
                        rule = Rule.BELOW_GOAL,
                        amount = s.goal,
                    )
                }) { Text("הוספת תזכורת") }
                Text(
                    "בסמסונג כדאי לאפשר לאפליקציה לפעול ברקע, כדי שהתזכורות יגיעו בזמן: הגדרות ← אפליקציות ← מונה סקוואטים ← סוללה ← ללא הגבלה.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Section("נתונים וגיבוי") {
                Text(
                    "הקבצים נפתחים ב־Excel, ב־Google Sheets ובאפליקציות אחרות. אפשר לשמור אותם בטלפון או ישר ל־Google Drive.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = { exportSets.launch("squats-sets-$stamp.csv") }, Modifier.fillMaxWidth()) {
                    Text("ייצוא כל הסדרות (CSV)")
                }
                OutlinedButton(onClick = { exportDays.launch("squats-days-$stamp.csv") }, Modifier.fillMaxWidth()) {
                    Text("ייצוא סיכום לפי ימים (CSV)")
                }
                OutlinedButton(onClick = { exportJson.launch("squats-backup-$stamp.json") }, Modifier.fillMaxWidth()) {
                    Text("גיבוי מלא (JSON)")
                }
                OutlinedButton(onClick = { pickImport.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth()) {
                    Text("שחזור מגיבוי או מקובץ סדרות")
                }
            }
        }
    }

    editing?.let { r ->
        ReminderDialog(
            initial = r,
            goal = s.goal,
            onSave = { saved ->
                saveReminders(s.reminders.filter { it.id != saved.id } + saved)
                editing = null
            },
            onDismiss = { editing = null },
        )
    }

    importUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { importUri = null },
            title = { Text("לשחזר מהקובץ?") },
            text = { Text("כל הסדרות שבאפליקציה יוחלפו בסדרות שבקובץ. כדאי לגבות קודם את הנתונים הנוכחיים.") },
            confirmButton = {
                TextButton(onClick = {
                    importUri = null
                    io("שוחזרו # סדרות") { DataIo.import(context, uri) }
                }) { Text("שחזור") }
            },
            dismissButton = { TextButton(onClick = { importUri = null }) { Text("ביטול") } },
        )
    }
}

@Composable
private fun Swatch(name: String, color: androidx.compose.ui.graphics.Color, selected: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(
        Modifier.clickable(onClick = onClick).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.size(44.dp)
                .border(if (selected) 3.dp else 1.dp, if (selected) c.onSurface else c.outline, CircleShape)
                .padding(5.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            name,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

private val weekLetters = listOf(
    DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY,
)

private fun daysText(days: Set<Int>): String = when {
    days.size == 7 || days.isEmpty() -> "כל יום"
    days == setOf(7, 1, 2, 3, 4) -> "ראשון עד חמישי"
    else -> weekLetters.filter { it.value in days }.joinToString(" ") { Fmt.letter(it) }
}

private fun ruleText(rule: Rule, amount: Int, goal: Int): String = when (rule) {
    Rule.NONE -> "אם לא עשיתי בכלל"
    Rule.BELOW_GOAL -> "אם לא הגעתי ליעד ($goal)"
    Rule.BELOW_AMOUNT -> "אם עשיתי פחות מ־$amount"
}

@Composable
private fun ReminderDialog(initial: Reminder, goal: Int, onSave: (Reminder) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = MaterialTheme.colorScheme
    var r by remember { mutableStateOf(initial) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("תזכורת") },
        confirmButton = { TextButton(onClick = { onSave(r.copy(enabled = true)) }) { Text("שמירה") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ביטול") } },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = {
                    TimePickerDialog(context, { _, h, m -> r = r.copy(hour = h, minute = m) }, r.hour, r.minute, true).show()
                }) {
                    Text("שעה: " + Fmt.clock(r.hour, r.minute), style = MaterialTheme.typography.titleMedium)
                }
                Text("באילו ימים", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    weekLetters.forEach { d ->
                        val on = d.value in r.days
                        Box(
                            Modifier.size(34.dp).clip(CircleShape)
                                .background(if (on) c.primary else c.surfaceVariant)
                                .clickable {
                                    val next = if (on) r.days - d.value else r.days + d.value
                                    if (next.isNotEmpty()) r = r.copy(days = next)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(Fmt.letter(d), color = if (on) c.onPrimary else c.onSurface, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text("לשלוח רק", style = MaterialTheme.typography.labelLarge)
                Rule.entries.forEach { rule ->
                    Row(
                        Modifier.fillMaxWidth().clickable { r = r.copy(rule = rule) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = r.rule == rule, onClick = { r = r.copy(rule = rule) })
                        Text(ruleText(rule, r.amount, goal))
                    }
                }
                if (r.rule == Rule.BELOW_AMOUNT) {
                    NumberRow("מספר חזרות", r.amount, 5) { v -> r = r.copy(amount = v.coerceIn(5, 5000)) }
                }
            }
        },
    )
}
