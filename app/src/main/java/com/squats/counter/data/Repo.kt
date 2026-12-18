package com.squats.counter.data

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.squats.counter.widget.SquatWidget
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Every change to the sets goes through here, so that the widget always follows. */
object Repo {
    suspend fun addSet(context: Context, reps: Int, date: LocalDate = LocalDate.now()) {
        val time = if (date == LocalDate.now()) {
            System.currentTimeMillis()
        } else {
            date.atTime(LocalTime.now()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }
        AppDb.get(context).dao().insert(RepSet(date = date.toString(), time = time, reps = reps.coerceIn(1, 1000)))
        refresh(context)
    }

    suspend fun undoLast(context: Context): Boolean {
        val dao = AppDb.get(context).dao()
        val last = dao.lastOf(LocalDate.now().toString()) ?: return false
        dao.delete(last)
        refresh(context)
        return true
    }

    suspend fun delete(context: Context, set: RepSet) {
        AppDb.get(context).dao().delete(set)
        refresh(context)
    }

    suspend fun refresh(context: Context) {
        try {
            SquatWidget().updateAll(context)
        } catch (e: Exception) {
            // No widget on the home screen: nothing to update.
        }
    }
}
