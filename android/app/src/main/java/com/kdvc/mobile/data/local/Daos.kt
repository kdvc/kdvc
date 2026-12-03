package com.kdvc.mobile.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import kotlinx.coroutines.flow.Flow

data class CourseWithRelations(
    @Embedded val course: CourseEntity,
    @Relation(parentColumn = "id", entityColumn = "courseId")
    val schedules: List<ScheduleEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = androidx.room.Junction(
            value = CourseStudentCrossRef::class,
            parentColumn = "courseId",
            entityColumn = "studentId",
        ),
    )
    val students: List<StudentEntity>,
)

data class ClassWithRelations(
    @Embedded val klass: ClassEntity,
    @Relation(parentColumn = "id", entityColumn = "classId")
    val attendances: List<AttendanceEntity>,
)

class Converters {
    @TypeConverter
    fun fromBool(value: Boolean): Int = if (value) 1 else 0

    @TypeConverter
    fun toBool(value: Int): Boolean = value != 0
}

@Dao
interface AppDao {
    @Transaction
    @Query("SELECT * FROM courses WHERE isTeacherView = 1 ORDER BY name")
    fun observeTeacherCourses(): Flow<List<CourseWithRelations>>

    @Transaction
    @Query("SELECT * FROM courses WHERE isTeacherView = 0 ORDER BY name")
    fun observeStudentCourses(): Flow<List<CourseWithRelations>>

    @Transaction
    @Query("SELECT * FROM courses WHERE id = :id")
    fun observeCourse(id: String): Flow<CourseWithRelations?>

    @Transaction
    @Query("SELECT * FROM courses WHERE id = :id")
    suspend fun getCourse(id: String): CourseWithRelations?

    @Query("DELETE FROM courses")
    suspend fun clearCourses()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCourse(course: CourseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchedules(schedules: List<ScheduleEntity>)

    @Query("DELETE FROM schedules WHERE courseId = :courseId")
    suspend fun deleteSchedules(courseId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudents(students: List<StudentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEnrollments(refs: List<CourseStudentCrossRef>)

    @Query("DELETE FROM course_student WHERE courseId = :courseId")
    suspend fun deleteEnrollments(courseId: String)

    @Transaction
    suspend fun replaceCourse(
        course: CourseEntity,
        schedules: List<ScheduleEntity>,
        students: List<StudentEntity>,
        refs: List<CourseStudentCrossRef>,
    ) {
        upsertCourse(course)
        deleteSchedules(course.id)
        upsertSchedules(schedules)
        upsertStudents(students)
        deleteEnrollments(course.id)
        upsertEnrollments(refs)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertClasses(classes: List<ClassEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendances(attendances: List<AttendanceEntity>)

    @Query("DELETE FROM classes WHERE courseId = :courseId")
    suspend fun deleteClasses(courseId: String)

    @Query("DELETE FROM attendances WHERE classId IN (SELECT id FROM classes WHERE courseId = :courseId)")
    suspend fun deleteAttendancesForCourse(courseId: String)

    @Transaction
    suspend fun replaceCourseClasses(
        courseId: String,
        classes: List<ClassEntity>,
        attendances: List<AttendanceEntity>,
    ) {
        deleteAttendancesForCourse(courseId)
        deleteClasses(courseId)
        upsertClasses(classes)
        upsertAttendances(attendances)
    }

    @Transaction
    @Query("SELECT * FROM classes WHERE courseId = :courseId ORDER BY date DESC")
    fun observeClasses(courseId: String): Flow<List<ClassWithRelations>>

    @Transaction
    @Query("SELECT * FROM classes WHERE courseId = :courseId ORDER BY date DESC")
    suspend fun getClasses(courseId: String): List<ClassWithRelations>
}
