package com.lifeos.vault.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        RecordEntity::class,
        OrderItemEntity::class,
        MonthlySummaryEntity::class,
        RecordFtsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun lifeOsDao(): LifeOsDao

    companion object {
        private const val DB_NAME = "lifeos_vault_core.db"

        fun create(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DB_NAME
            )
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .addCallback(object : Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        runCatching { db.query("PRAGMA synchronous = NORMAL;").close() }
                        runCatching { db.query("PRAGMA temp_store = MEMORY;").close() }
                        runCatching { db.query("PRAGMA mmap_size = 268435456;").close() }
                    }
                })
                .build()
        }
    }
}
