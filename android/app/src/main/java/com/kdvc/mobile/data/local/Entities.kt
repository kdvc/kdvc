package com.kdvc.mobile.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "courses")
data class CourseEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String?,
    val picture: String?,
    val teacherId: String,
    val activeClassId: String?,
    val lastClassId: String?,
    val isTeacherView: Boolean,
)

@Entity(
    tableName = "schedules",
    primaryKeys = ["courseId", "dayOfWeek", "startTime", "endTime"],
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ScheduleEntity(
    val courseId: String,
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String,
)

@Entity(tableName = "students")
data class StudentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val email: String,
    val enrollmentId: String?,
    val displayName: String?,
    val profilePicture: String?,
)

@Entity(
    tableName = "course_student",
    primaryKeys = ["courseId", "studentId"],
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("studentId")],
)
data class CourseStudentCrossRef(
    val courseId: String,
    val studentId: String,
)

@Entity(
    tableName = "classes",
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("courseId")],
)
data class ClassEntity(
    @PrimaryKey val id: String,
    val courseId: String,
    val topic: String,
    val date: String,
    val presentForMe: Boolean,
    /** Comma-separated ids of students blocked from registering in this class. */
    val blockedStudentIds: String,
)

@Entity(
    tableName = "attendances",
    primaryKeys = ["classId", "studentId"],
    foreignKeys = [
        ForeignKey(
            entity = ClassEntity::class,
            parentColumns = ["id"],
            childColumns = ["classId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("studentId")],
)
data class AttendanceEntity(
    val classId: String,
    val studentId: String,
    val createdAt: String?,
)
