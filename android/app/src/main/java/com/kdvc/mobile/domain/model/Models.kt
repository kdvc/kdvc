package com.kdvc.mobile.domain.model

data class User(
    val id: String,
    val name: String,
    val email: String,
    val role: Role,
    val enrollmentId: String? = null,
    val displayName: String? = null,
    val profilePicture: String? = null,
)

enum class Role { TEACHER, STUDENT }

data class Schedule(
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String,
)

data class Attendance(
    val classId: String,
    val studentId: String,
    val createdAt: String? = null,
    val studentName: String? = null,
)

data class ClassSession(
    val id: String,
    val courseId: String,
    val topic: String,
    val date: String,
    val attendances: List<Attendance> = emptyList(),
    val blockedStudentIds: Set<String> = emptySet(),
    val present: Boolean = false,
    val presentCount: Int? = null,
)

data class Course(
    val id: String,
    val name: String,
    val description: String? = null,
    val picture: String? = null,
    val joinCode: String? = null,
    val teacherId: String,
    val students: List<User> = emptyList(),
    val schedules: List<Schedule> = emptyList(),
    val classes: List<ClassSession> = emptyList(),
    val activeClassId: String? = null,
    val lastClassId: String? = null,
)
