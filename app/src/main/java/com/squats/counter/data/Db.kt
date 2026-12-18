package com.squats.counter.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** One set: the day it belongs to (yyyy-MM-dd), when it was logged, and its reps. */
@Entity(tableName = "sets", indices = [Index("date")])
data class RepSet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val time: Long,
    val reps: Int,
)

/** The sum of one day. */
data class DayTotal(val date: String, val total: Int, val sets: Int)

@Dao
interface SetDao {
    @Insert
    suspend fun insert(set: RepSet): Long

    @Insert
    suspend fun insertAll(sets: List<RepSet>)

    @Delete
    suspend fun delete(set: RepSet)

    @Query("DELETE FROM sets")
    suspend fun clear()

    @Query("SELECT * FROM sets WHERE date = :date ORDER BY time")
    fun observeDay(date: String): Flow<List<RepSet>>

    @Query("SELECT * FROM sets WHERE date = :date ORDER BY time")
    suspend fun day(date: String): List<RepSet>

    @Query("SELECT * FROM sets WHERE date = :date ORDER BY time DESC, id DESC LIMIT 1")
    suspend fun lastOf(date: String): RepSet?

    @Query("SELECT date, SUM(reps) AS total, COUNT(*) AS sets FROM sets WHERE date BETWEEN :from AND :to GROUP BY date ORDER BY date")
    fun observeTotals(from: String, to: String): Flow<List<DayTotal>>

    @Query("SELECT date, SUM(reps) AS total, COUNT(*) AS sets FROM sets WHERE date BETWEEN :from AND :to GROUP BY date ORDER BY date")
    suspend fun totals(from: String, to: String): List<DayTotal>

    @Query("SELECT date, SUM(reps) AS total, COUNT(*) AS sets FROM sets GROUP BY date ORDER BY date")
    fun observeAllTotals(): Flow<List<DayTotal>>

    @Query("SELECT date, SUM(reps) AS total, COUNT(*) AS sets FROM sets GROUP BY date ORDER BY date")
    suspend fun allTotals(): List<DayTotal>

    @Query("SELECT * FROM sets ORDER BY date, time")
    suspend fun all(): List<RepSet>
}

@Database(entities = [RepSet::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): SetDao

    companion object {
        @Volatile
        private var instance: AppDb? = null

        fun get(context: Context): AppDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDb::class.java, "squats.db")
                .build()
                .also { instance = it }
        }
    }
}
