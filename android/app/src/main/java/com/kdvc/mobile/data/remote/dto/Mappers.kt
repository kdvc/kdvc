package com.kdvc.mobile.data.remote.dto

import com.kdvc.mobile.domain.model.Attendance
import com.kdvc.mobile.domain.model.ClassSession
import com.kdvc.mobile.domain.model.Course
import com.kdvc.mobile.domain.model.Schedule
import com.kdvc.mobile.domain.model.User

fun UserDto.toDomain() = User(
    id = id,
    name = name,
    email = email,
    role = when (role) {
        Role.TEACHER -> com.kdvc.mobile.domain.model.Role.TEACHER
        Role.STUDENT -> com.kdvc.mobile.domain.model.Role.STUDENT
    },
    enrollmentId = enrollmentId,
    displayName = displayName,
    profilePicture = profilePicture,
)

fun CourseScheduleDto.toDomain() = Schedule(
    dayOfWeek = dayOfWeek,
    startTime = startTime,
    endTime = endTime,
)

fun AttendanceDto.toDomain() = Attendance(
    classId = classId,
    studentId = studentId,
    createdAt = createdAt,
    studentName = student?.displayName ?: student?.name,
)

fun ClassDto.toDomain() = ClassSession(
    id = id,
    courseId = courseId,
    topic = topic,
    date = date,
    attendances = attendances.map { it.toDomain() },
    blockedStudentIds = attendanceBlocks.map { it.studentId }.toSet(),
    present = present,
    presentCount = presentCount,
)

fun CourseDto.toDomain() = Course(
    id = id,
    name = name,
    description = description,
    picture = picture,
    joinCode = joinCode,
    teacherId = teacherId,
    students = students.mapNotNull { it.student?.toDomain() },
    schedules = schedules.map { it.toDomain() },
    classes = classes.map { it.toDomain() },
    activeClassId = activeClassId,
    lastClassId = lastClassId,
)
