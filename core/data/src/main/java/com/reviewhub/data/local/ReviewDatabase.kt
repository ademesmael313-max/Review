package com.reviewhub.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [ReviewEntity::class], version = 2, exportSchema = true)
abstract class ReviewDatabase : RoomDatabase() {
    abstract fun reviewDao(): ReviewDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE reviews ADD COLUMN source TEXT NOT NULL DEFAULT 'GOOGLE'")
                db.execSQL("ALTER TABLE reviews ADD COLUMN locationId TEXT NOT NULL DEFAULT 'location_downtown'")
                db.execSQL("ALTER TABLE reviews ADD COLUMN recommendation TEXT")
                db.execSQL("ALTER TABLE reviews ADD COLUMN handled INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
