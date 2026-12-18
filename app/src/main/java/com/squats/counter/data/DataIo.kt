package com.squats.counter.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId

/**
 * Export and import. Three formats:
 * - sets CSV: date,time,reps,set_in_day (one row for each set)
 * - days CSV: date,weekday,total_reps,sets,goal,goal_met (one row for each day)
 * - JSON backup: settings, days and every set. The import takes the JSON or the sets CSV.
 */
object DataIo {
    private const val BOM = "\uFEFF" // so that Excel reads the file as UTF-8

    suspend fun exportSetsCsv(context: Context, uri: Uri): Int = withContext(Dispatchers.IO) {
        val sets = AppDb.get(context).dao().all()
        val count = HashMap<String, Int>()
        val sb = StringBuilder(BOM).append("date,time,reps,set_in_day\n")
        sets.forEach { s ->
            val n = (count[s.date] ?: 0) + 1
            count[s.date] = n
            sb.append(s.date).append(',').append(Fmt.time(s.time)).append(',').append(s.reps).append(',').append(n).append('\n')
        }
        write(context, uri, sb.toString())
        sets.size
    }

    suspend fun exportDaysCsv(context: Context, uri: Uri, goal: Int): Int = withContext(Dispatchers.IO) {
        val days = AppDb.get(context).dao().allTotals()
        val sb = StringBuilder(BOM).append("date,weekday,total_reps,sets,goal,goal_met\n")
        days.forEach { d ->
            val weekday = runCatching { LocalDate.parse(d.date).dayOfWeek.name.lowercase() }.getOrDefault("")
            sb.append(d.date).append(',').append(weekday).append(',').append(d.total).append(',').append(d.sets)
                .append(',').append(goal).append(',').append(if (d.total >= goal) "yes" else "no").append('\n')
        }
        write(context, uri, sb.toString())
        days.size
    }

    suspend fun exportJson(context: Context, uri: Uri, s: Settings): Int = withContext(Dispatchers.IO) {
        val dao = AppDb.get(context).dao()
        val sets = dao.all()
        val zone = ZoneId.systemDefault()
        val root = JSONObject()
            .put("app", "squat-counter")
            .put("format_version", 1)
            .put("exported_at", OffsetDateTime.now().toString())
            .put(
                "settings", JSONObject()
                    .put("daily_goal", s.goal)
                    .put("reps_per_set", s.reps)
                    .put("presets", JSONArray(s.presets))
            )
        val days = JSONArray()
        dao.allTotals().forEach { d ->
            days.put(JSONObject().put("date", d.date).put("total_reps", d.total).put("sets", d.sets))
        }
        root.put("days", days)
        val arr = JSONArray()
        sets.forEach { st ->
            arr.put(
                JSONObject()
                    .put("date", st.date)
                    .put("time", Instant.ofEpochMilli(st.time).atZone(zone).toOffsetDateTime().toString())
                    .put("reps", st.reps)
            )
        }
        root.put("sets", arr)
        write(context, uri, root.toString(2))
        sets.size
    }

    /** Replaces all data with the file's. Returns the number of sets read. */
    suspend fun import(context: Context, uri: Uri): Int = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: throw IllegalArgumentException("no file")
        val clean = text.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        val sets: List<RepSet>
        if (clean.startsWith("{")) {
            val root = JSONObject(clean)
            sets = parseJsonSets(root)
            root.optJSONObject("settings")?.let { st ->
                Prefs.update(context) { cur ->
                    cur.copy(
                        goal = st.optInt("daily_goal", cur.goal).coerceIn(1, 5000),
                        reps = st.optInt("reps_per_set", cur.reps).coerceIn(1, 500),
                    )
                }
            }
        } else {
            sets = parseCsv(clean)
        }
        if (sets.isEmpty()) throw IllegalArgumentException("empty")
        val db = AppDb.get(context)
        db.withTransaction {
            db.dao().clear()
            db.dao().insertAll(sets)
        }
        Repo.refresh(context)
        sets.size
    }

    private fun noon(date: LocalDate): Long =
        date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun parseJsonSets(root: JSONObject): List<RepSet> {
        val arr = root.optJSONArray("sets") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val date = runCatching { LocalDate.parse(o.getString("date")) }.getOrNull() ?: return@mapNotNull null
            val reps = o.optInt("reps", 0)
            if (reps <= 0) return@mapNotNull null
            val time = runCatching { OffsetDateTime.parse(o.getString("time")).toInstant().toEpochMilli() }
                .getOrDefault(noon(date))
            RepSet(date = date.toString(), time = time, reps = reps)
        }
    }

    private fun parseCsv(text: String): List<RepSet> {
        val zone = ZoneId.systemDefault()
        return text.lineSequence().mapNotNull { line ->
            val parts = line.split(',').map { it.trim().trim('"') }
            if (parts.size < 3) return@mapNotNull null
            val date = runCatching { LocalDate.parse(parts[0]) }.getOrNull() ?: return@mapNotNull null
            val reps = parts[2].toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
            val time = runCatching { date.atTime(LocalTime.parse(parts[1])).atZone(zone).toInstant().toEpochMilli() }
                .getOrDefault(noon(date))
            RepSet(date = date.toString(), time = time, reps = reps)
        }.toList()
    }

    private fun write(context: Context, uri: Uri, text: String) {
        val out = context.contentResolver.openOutputStream(uri) ?: throw IllegalArgumentException("cannot write")
        out.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }
}
