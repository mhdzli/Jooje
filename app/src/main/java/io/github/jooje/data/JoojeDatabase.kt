package io.github.jooje.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [Baby::class, Event::class, Growth::class],
    version = 1,
    exportSchema = true,
)
abstract class JoojeDatabase : RoomDatabase() {
    abstract fun babyDao(): BabyDao
    abstract fun eventDao(): EventDao
    abstract fun growthDao(): GrowthDao
    abstract fun backupDao(): BackupDao

    companion object {
        @Volatile private var instance: JoojeDatabase? = null

        fun get(context: Context): JoojeDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    JoojeDatabase::class.java,
                    "jooje.db",
                ).build().also { instance = it }
            }
    }
}
