package com.kdvc.mobile.data.repository

import com.kdvc.mobile.data.local.AttendanceEntity
import com.kdvc.mobile.data.local.ClassEntity
import com.kdvc.mobile.data.local.CourseEntity
import com.kdvc.mobile.data.local.CourseStudentCrossRef
import com.kdvc.mobile.data.local.CourseWithRelations
import com.kdvc.mobile.data.local.ScheduleEntity
import com.kdvc.mobile.data.local.StudentEntity
import com.kdvc.mobile.data.remote.dto.ClassDto
import com.kdvc.mobile.data.remote.dto.CourseDto
import com.kdvc.mobile.domain.model.Course
import com.kdvc.mobile.domain.model.Role
import com.kdvc.mobile.domain.model.Schedule
import com.kdvc.mobile.domain.model.User

fun CourseWithRelations.toDomain() = Course(
    id = course.id,
    name = course.name,
    description = course.description,
    picture = course.picture,
    teacherId = course.teacherId,
    students = students.map { it.toDomain() },
    schedules = schedules.map { it.toDomain() },
    classes = emptyList(),
    activeClassId = course.activeClassId,
    lastClassId = course.lastClassId,
)

fun StudentEntity.toDomain() = User(
    id = id,
    name = name,
    email = email,
    role = Role.STUDENT,
    enrollmentId = enrollmentId,
    displayName = displayName,
    profilePicture = profilePicture,
)

fun ScheduleEntity.toDomain() = Schedule(
    dayOfWeek = dayOfWeek,
    startTime = startTime,
    endTime = endTime,
)

fun CourseDto.toEntity(isTeacherView: Boolean) = CourseEntity(
    id = id,
    name = name,
    description = description,
    picture = picture,
    teacherId = teacherId,
    activeClassId = activeClassId,
    lastClassId = lastClassId,
    isTeacherView = isTeacherView,
)

fun CourseDto.scheduleEntities() = schedules.map {
    ScheduleEntity(
        courseId = id,
        dayOfWeek = it.dayOfWeek,
        startTime = it.startTime,
        endTime = it.endTime,
    )
}

fun CourseDto.studentEntities() = students.mapNotNull { sc ->
    sc.student?.let {
        StudentEntity(
            id = it.id,
            name = it.name,
            email = it.email,
            enrollmentId = it.enrollmentId,
            displayName = it.displayName,
            profilePicture = it.profilePicture,
        )
    }
}

fun CourseDto.enrollmentRefs() = students.map {
    CourseStudentCrossRef(courseId = id, studentId = it.studentId)
}

fun ClassDto.toEntity() = ClassEntity(
    id = id,
    courseId = courseId,
    topic = topic,
    date = date,
    presentForMe = present,
    blockedStudentIds = attendanceBlocks.joinToString(",") { it.studentId },
)

fun ClassDto.attendanceEntities() = attendances.map {
    AttendanceEntity(
        classId = id,
        studentId = it.studentId,
        createdAt = it.createdAt,
    )
}
