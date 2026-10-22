package com.kdvc.mobile.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Database(
    entities = [
        CourseEntity::class,
        ScheduleEntity::class,
        StudentEntity::class,
        CourseStudentCrossRef::class,
        ClassEntity::class,
        AttendanceEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        fun create(@ApplicationContext context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "kdvc.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}

@Singleton
class DatabaseProvider @Inject constructor(
    @ApplicationContext context: Context,
) {
    val database: AppDatabase = AppDatabase.create(context)
}
