package com.squats.counter.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

/** When a reminder is sent. */
enum class Rule { NONE, BELOW_GOAL, BELOW_AMOUNT }

/** days: DayOfWeek values, 1 = Monday ... 7 = Sunday. */
data class Reminder(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val days: Set<Int>,
    val rule: Rule,
    val amount: Int,
    val enabled: Boolean = true,
)

data class Settings(
    val goal: Int = 100,
    val reps: Int = 15,
    val presets: List<Int> = listOf(10, 15, 20),
    val theme: String = "lime",
    val mode: String = "system",
    /** 7 = the week starts on Sunday, 1 = on Monday. */
    val weekStart: Int = 7,
    val reminders: List<Reminder> = emptyList(),
)

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

object Prefs {
    private val GOAL = intPreferencesKey("goal")
    private val REPS = intPreferencesKey("reps")
    private val PRESETS = stringPreferencesKey("presets")
    private val THEME = stringPreferencesKey("theme")
    private val MODE = stringPreferencesKey("mode")
    private val WEEK_START = intPreferencesKey("week_start")
    private val REMINDERS = stringPreferencesKey("reminders")

    private fun read(p: Preferences): Settings {
        val d = Settings()
        return Settings(
            goal = p[GOAL] ?: d.goal,
            reps = p[REPS] ?: d.reps,
            presets = p[PRESETS]?.let { parsePresets(it) }?.takeIf { it.isNotEmpty() } ?: d.presets,
            theme = p[THEME] ?: d.theme,
            mode = p[MODE] ?: d.mode,
            weekStart = p[WEEK_START] ?: d.weekStart,
            reminders = p[REMINDERS]?.let { remindersFromJson(it) } ?: emptyList(),
        )
    }

    private fun write(p: MutablePreferences, s: Settings) {
        p[GOAL] = s.goal
        p[REPS] = s.reps
        p[PRESETS] = s.presets.joinToString(",")
        p[THEME] = s.theme
        p[MODE] = s.mode
        p[WEEK_START] = s.weekStart
        p[REMINDERS] = remindersToJson(s.reminders)
    }

    fun flow(context: Context): Flow<Settings> = context.dataStore.data.map { read(it) }

    suspend fun get(context: Context): Settings = flow(context).first()

    suspend fun update(context: Context, change: (Settings) -> Settings) {
        context.dataStore.edit { p -> write(p, change(read(p))) }
    }

    fun parsePresets(text: String): List<Int> =
        text.split(',', ' ', ';').mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..500 }.distinct().take(5)

    private fun remindersToJson(list: List<Reminder>): String {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("hour", r.hour)
                    .put("minute", r.minute)
                    .put("days", JSONArray(r.days.sorted()))
                    .put("rule", r.rule.name)
                    .put("amount", r.amount)
                    .put("enabled", r.enabled)
            )
        }
        return arr.toString()
    }

    private fun remindersFromJson(text: String): List<Reminder> = try {
        val arr = JSONArray(text)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val days = o.getJSONArray("days")
            Reminder(
                id = o.getInt("id"),
                hour = o.getInt("hour"),
                minute = o.getInt("minute"),
                days = (0 until days.length()).map { days.getInt(it) }.toSet(),
                rule = runCatching { Rule.valueOf(o.getString("rule")) }.getOrDefault(Rule.NONE),
                amount = o.optInt("amount", 100),
                enabled = o.optBoolean("enabled", true),
            )
        }
    } catch (e: Exception) {
        emptyList()
    }
}
