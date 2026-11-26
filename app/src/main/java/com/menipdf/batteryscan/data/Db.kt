package com.menipdf.batteryscan.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction

/** צילום מצב אחד של הסוללה (נלקח כל ~15 דקות). */
@Entity(tableName = "snapshots")
data class Snapshot(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ts: Long,
    val level: Int,
    val charging: Boolean,
)

/** צריכה מצטברת (mAh) של פריט אחד בצילום מסוים. itemKey = "uid:10123" או "cat:Screen". */
@Entity(tableName = "samples", indices = [Index("snapshotId")])
data class Sample(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val snapshotId: Long,
    val itemKey: String,
    val mah: Double,
)

@Dao
abstract class ScanDao {
    @Insert
    abstract suspend fun insertSnapshot(s: Snapshot): Long

    @Insert
    abstract suspend fun insertSamples(list: List<Sample>)

    @Query("SELECT * FROM snapshots ORDER BY ts")
    abstract suspend fun snapshots(): List<Snapshot>

    @Query("SELECT * FROM samples ORDER BY snapshotId")
    abstract suspend fun samples(): List<Sample>

    @Query("DELETE FROM samples")
    abstract suspend fun clearSamples()

    @Query("DELETE FROM snapshots")
    abstract suspend fun clearSnapshots()

    @Transaction
    open suspend fun insertAll(s: Snapshot, entries: Map<String, Double>) {
        val id = insertSnapshot(s)
        insertSamples(entries.map { Sample(snapshotId = id, itemKey = it.key, mah = it.value) })
    }

    @Transaction
    open suspend fun clearAll() {
        clearSamples()
        clearSnapshots()
    }
}

@Database(entities = [Snapshot::class, Sample::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): ScanDao

    companion object {
        @Volatile
        private var inst: AppDb? = null

        fun get(ctx: Context): AppDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, AppDb::class.java, "scan.db")
                .build()
                .also { inst = it }
        }
    }
}
