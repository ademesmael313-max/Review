package com.reviewhub.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ReviewEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class ReviewDatabase : RoomDatabase() {
    abstract fun reviewDao(): ReviewDao
}
