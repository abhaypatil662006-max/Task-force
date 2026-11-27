package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class LivePinConverters {
    @TypeConverter
    fun fromPriority(priority: TaskPriority): String = priority.name

    @TypeConverter
    fun toPriority(value: String): TaskPriority =
        runCatching { TaskPriority.valueOf(value) }.getOrDefault(TaskPriority.HIGH)

    @TypeConverter
    fun fromCategory(category: TaskCategory): String = category.name

    @TypeConverter
    fun toCategory(value: String): TaskCategory =
        runCatching { TaskCategory.valueOf(value) }.getOrDefault(TaskCategory.PERSONAL)
}

@Database(
    entities = [ReminderTaskEntity::class, SubTaskEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(LivePinConverters::class)
abstract class LivePinDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao

    companion object {
        @Volatile
        private var INSTANCE: LivePinDatabase? = null

        fun getInstance(context: Context): LivePinDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LivePinDatabase::class.java,
                    "livepin_reminders.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
