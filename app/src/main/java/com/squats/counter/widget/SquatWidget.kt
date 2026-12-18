package com.squats.counter.widget

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.squats.counter.MainActivity
import com.squats.counter.data.AppDb
import com.squats.counter.data.DayTotal
import com.squats.counter.data.Fmt
import com.squats.counter.data.Prefs
import com.squats.counter.data.RepSet
import com.squats.counter.data.Repo
import com.squats.counter.data.Settings
import com.squats.counter.ui.Palettes
import java.time.LocalDate

class SquatWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val dao = AppDb.get(context).dao()
        val firstSettings = Prefs.get(context)
        val firstDay = LocalDate.now()
        val firstSets = dao.day(firstDay.toString())
        val firstWeek = dao.totals(firstDay.minusDays(6).toString(), firstDay.toString())

        provideContent {
            val settingsFlow = remember { Prefs.flow(context) }
            val s by settingsFlow.collectAsState(initial = firstSettings)
            val day = LocalDate.now()
            val key = day.toString()
            val setsFlow = remember(key) { dao.observeDay(key) }
            val weekFlow = remember(key) { dao.observeTotals(day.minusDays(6).toString(), key) }
            val sets by setsFlow.collectAsState(initial = if (day == firstDay) firstSets else emptyList())
            val week by weekFlow.collectAsState(initial = if (day == firstDay) firstWeek else emptyList())

            GlanceTheme {
                val c = colorsFor(s)
                CompositionLocalProvider(LocalW provides c) { Body(s, sets, week, day) }
            }
        }
    }
}

/** The widget's own colors, from the app's color theme. */
class WColors(
    val background: ColorProvider, val onBackground: ColorProvider, val onSurfaceVariant: ColorProvider,
    val primary: ColorProvider, val onPrimary: ColorProvider, val surfaceVariant: ColorProvider,
    val primaryContainer: ColorProvider,
)

private val LocalW = staticCompositionLocalOf<WColors?> { null }

@Composable
private fun colorsFor(s: Settings): WColors {
    if (s.theme == Palettes.DYNAMIC && Palettes.dynamicAvailable) {
        val g = GlanceTheme.colors
        return WColors(g.background, g.onBackground, g.onSurfaceVariant, g.primary, g.onPrimary, g.surfaceVariant, g.primaryContainer)
    }
    val p = Palettes.find(s.theme)
    val day = if (s.mode == "dark") p.dark else p.light
    val night = if (s.mode == "light") p.light else p.dark
    fun pick(f: (ColorScheme) -> Color): ColorProvider = DayNightColorProvider(day = f(day), night = f(night))
    return WColors(
        pick { it.background }, pick { it.onBackground }, pick { it.onSurfaceVariant },
        pick { it.primary }, pick { it.onPrimary }, pick { it.surfaceVariant }, pick { it.primaryContainer },
    )
}

class SquatWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SquatWidget()
}

val StepKey = ActionParameters.Key<Int>("step")

class AddSetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        Repo.addSet(context, Prefs.get(context).reps)
    }
}

class UndoAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        Repo.undoLast(context)
    }
}

class StepAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val step = parameters[StepKey] ?: 0
        Prefs.update(context) { it.copy(reps = (it.reps + step).coerceIn(1, 500)) }
        Repo.refresh(context)
    }
}

@Composable
private fun Body(s: Settings, sets: List<RepSet>, week: List<DayTotal>, today: LocalDate) {
    val size = LocalSize.current
    val c = LocalW.current ?: return
    val total = sets.sumOf { it.reps }
    val wide = size.width >= 230.dp
    val high = size.height >= 190.dp
    val low = size.height < 130.dp
    val progress = (total.toFloat() / s.goal.coerceAtLeast(1)).coerceIn(0f, 1f)

    Column(
        modifier = GlanceModifier.fillMaxSize().background(c.background).cornerRadius(24.dp)
            .padding(horizontal = 14.dp, vertical = if (low) 8.dp else 14.dp),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                if (!low) {
                    Text(
                        "סקוואטים היום",
                        style = TextStyle(color = c.onSurfaceVariant, fontSize = 13.sp),
                        maxLines = 1,
                    )
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        Fmt.num(total),
                        style = TextStyle(color = c.onBackground, fontSize = if (low) 24.sp else 32.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                    Text(
                        " / ${Fmt.num(s.goal)}",
                        style = TextStyle(color = c.onSurfaceVariant, fontSize = 14.sp),
                        maxLines = 1,
                        modifier = GlanceModifier.padding(bottom = 4.dp),
                    )
                }
            }
            if (wide) {
                Text(
                    if (sets.size == 1) "סדרה אחת" else "${sets.size} סדרות",
                    style = TextStyle(color = c.onSurfaceVariant, fontSize = 13.sp),
                    maxLines = 1,
                )
            }
        }

        Spacer(GlanceModifier.height(if (low) 4.dp else 8.dp))
        LinearProgressIndicator(
            progress = progress,
            modifier = GlanceModifier.fillMaxWidth().height(8.dp),
            color = c.primary,
            backgroundColor = c.surfaceVariant,
        )

        if (high) {
            Spacer(GlanceModifier.height(10.dp))
            val barArea = (size.height.value - 205f).coerceIn(18f, 90f)
            WeekBars(week, s.goal, today, barArea, GlanceModifier.fillMaxWidth().defaultWeight())
        } else {
            Spacer(GlanceModifier.defaultWeight())
        }

        Spacer(GlanceModifier.height(if (low) 4.dp else 8.dp))
        val buttonHeight = if (low) 34 else 40
        if (wide) {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Pill("−", actionRunCallback<StepAction>(actionParametersOf(StepKey to -1)), c.surfaceVariant, c.onBackground, GlanceModifier.width(40.dp), buttonHeight)
                Text(
                    "${s.reps}",
                    style = TextStyle(color = c.onBackground, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                    modifier = GlanceModifier.width(40.dp),
                    maxLines = 1,
                )
                Pill("+", actionRunCallback<StepAction>(actionParametersOf(StepKey to 1)), c.surfaceVariant, c.onBackground, GlanceModifier.width(40.dp), buttonHeight)
                Spacer(GlanceModifier.width(8.dp))
                Pill("סיימתי סדרה", actionRunCallback<AddSetAction>(), c.primary, c.onPrimary, GlanceModifier.defaultWeight(), buttonHeight)
                Spacer(GlanceModifier.width(8.dp))
                Pill("↶", actionRunCallback<UndoAction>(), c.surfaceVariant, c.onBackground, GlanceModifier.width(44.dp), buttonHeight)
            }
        } else {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Pill("+${s.reps}", actionRunCallback<AddSetAction>(), c.primary, c.onPrimary, GlanceModifier.defaultWeight(), buttonHeight)
                Spacer(GlanceModifier.width(6.dp))
                Pill("↶", actionRunCallback<UndoAction>(), c.surfaceVariant, c.onBackground, GlanceModifier.width(40.dp), buttonHeight)
            }
        }
    }
}

@Composable
private fun Pill(text: String, action: Action, bg: ColorProvider, fg: ColorProvider, modifier: GlanceModifier, height: Int) {
    Box(
        modifier = modifier.height(height.dp).background(bg).cornerRadius((height / 2).dp).clickable(action),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = TextStyle(color = fg, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
            maxLines = 1,
        )
    }
}

@Composable
private fun WeekBars(week: List<DayTotal>, goal: Int, today: LocalDate, barArea: Float, modifier: GlanceModifier) {
    val c = LocalW.current ?: return
    val map = week.associateBy { it.date }
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val values = days.map { map[it.toString()]?.total ?: 0 }
    val max = maxOf(goal, values.maxOrNull() ?: 0, 1)
    Row(modifier = modifier, verticalAlignment = Alignment.Bottom) {
        days.forEachIndexed { i, d ->
            val v = values[i]
            val h = (barArea * v / max).coerceAtLeast(4f)
            Column(
                modifier = GlanceModifier.defaultWeight().fillMaxHeight().padding(horizontal = 3.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = GlanceModifier.fillMaxWidth().height(h.dp)
                        .background(if (d == today) c.primary else if (v >= goal) c.primaryContainer else c.surfaceVariant)
                        .cornerRadius(4.dp),
                ) {}
                Text(
                    Fmt.letter(d.dayOfWeek),
                    style = TextStyle(
                        color = if (d == today) c.onBackground else c.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontWeight = if (d == today) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}
