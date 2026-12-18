package com.squats.counter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import com.squats.counter.data.Prefs
import com.squats.counter.data.Settings
import com.squats.counter.reminders.ReminderScheduler
import com.squats.counter.ui.AppTheme
import com.squats.counter.ui.DayDialog
import com.squats.counter.ui.HistoryScreen
import com.squats.counter.ui.SettingsScreen
import com.squats.counter.ui.TodayScreen
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { App() }
    }
}

private class Tab(val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("היום", Icons.Filled.Home),
    Tab("היסטוריה", Icons.Filled.DateRange),
    Tab("הגדרות", Icons.Filled.Settings),
)

@Composable
fun App() {
    val context = LocalContext.current
    val flow = remember { Prefs.flow(context) }
    val loaded: Settings? by flow.collectAsState(initial = null)
    val s = loaded ?: return

    LaunchedEffect(Unit) { ReminderScheduler.scheduleAll(context, s.reminders) }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var openDay by remember { mutableStateOf<LocalDate?>(null) }

    AppTheme(s) {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    tabs.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            icon = { Icon(t.icon, contentDescription = null) },
                            label = { Text(t.label) },
                        )
                    }
                }
            },
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize()) {
                when (tab) {
                    0 -> TodayScreen(s) { openDay = it }
                    1 -> HistoryScreen(s) { openDay = it }
                    else -> SettingsScreen(s)
                }
            }
        }
        openDay?.let { day -> DayDialog(day, s) { openDay = null } }
    }
}
