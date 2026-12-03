package com.kdvc.mobile.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class Role { TEACHER, STUDENT }

@Serializable
data class UserDto(
    val id: String,
    val name: String,
    val email: String = "",
    val role: Role = Role.STUDENT,
    val enrollmentId: String? = null,
    val displayName: String? = null,
    val profilePicture: String? = null,
)

@Serializable
data class LoginResponse(
    val user: UserDto,
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String? = null,
    val created: Boolean = false,
)

@Serializable
data class RefreshResponse(
    @SerialName("access_token") val accessToken: String,
)

@Serializable
data class GoogleLoginRequest(
    @SerialName("idToken") val idToken: String,
    /** Students' accounts are bound to the first phone that signs in. */
    @SerialName("deviceId") val deviceId: String,
)

@Serializable
data class RefreshRequest(
    @SerialName("refresh_token") val refreshToken: String,
)

@Serializable
data class UpdateUserRequest(
    val name: String? = null,
    val email: String? = null,
    @SerialName("displayName") val displayName: String? = null,
    @SerialName("enrollmentId") val enrollmentId: String? = null,
    @SerialName("profilePicture") val profilePicture: String? = null,
)

@Serializable
data class CourseScheduleDto(
    val id: String? = null,
    @SerialName("dayOfWeek") val dayOfWeek: Int,
    @SerialName("startTime") val startTime: String,
    @SerialName("endTime") val endTime: String,
    val courseId: String? = null,
)

@Serializable
data class StudentCourseDto(
    @SerialName("studentId") val studentId: String,
    @SerialName("studentRole") val studentRole: Role? = null,
    val student: UserDto? = null,
    val courseId: String? = null,
    @SerialName("assignedAt") val assignedAt: String? = null,
)

@Serializable
data class AttendanceDto(
    val id: String? = null,
    @SerialName("classId") val classId: String,
    @SerialName("studentId") val studentId: String,
    val student: UserDto? = null,
    @SerialName("createdAt") val createdAt: String? = null,
)

@Serializable
data class AttendanceBlockDto(
    @SerialName("studentId") val studentId: String,
)

@Serializable
data class ClassDto(
    val id: String,
    val topic: String,
    val date: String,
    @SerialName("courseId") val courseId: String,
    val attendances: List<AttendanceDto> = emptyList(),
    /** Students the teacher removed and blocked from registering again. */
    @SerialName("attendanceBlocks") val attendanceBlocks: List<AttendanceBlockDto> = emptyList(),
    val present: Boolean = false,
    @SerialName("presentCount") val presentCount: Int? = null,
)

@Serializable
data class CourseDto(
    val id: String,
    val name: String,
    val description: String? = null,
    val picture: String? = null,
    @SerialName("joinCode") val joinCode: String? = null,
    @SerialName("teacherId") val teacherId: String,
    val teacher: UserDto? = null,
    val students: List<StudentCourseDto> = emptyList(),
    val schedules: List<CourseScheduleDto> = emptyList(),
    val classes: List<ClassDto> = emptyList(),
    @SerialName("activeClassId") val activeClassId: String? = null,
    @SerialName("lastClassId") val lastClassId: String? = null,
)

@Serializable
data class CourseSchedulePayload(
    @SerialName("dayOfWeek") val dayOfWeek: Int,
    @SerialName("startTime") val startTime: String,
    @SerialName("endTime") val endTime: String,
)

@Serializable
data class CreateCourseRequest(
    val name: String,
    val description: String? = null,
    val picture: String? = null,
    val schedules: List<CourseSchedulePayload>? = null,
    val emails: List<String>? = null,
)

@Serializable
data class UpdateCourseRequest(
    val name: String? = null,
    val description: String? = null,
    val picture: String? = null,
)

@Serializable
data class AddStudentRequest(
    @SerialName("studentId") val studentId: String,
)

@Serializable
data class BatchEnrollRequest(
    val emails: List<String>,
)

@Serializable
data class BatchEnrollResponse(
    val message: String,
    val added: List<String> = emptyList(),
    val skipped: List<String> = emptyList(),
)

@Serializable
data class JoinCourseRequest(
    val code: String,
)

@Serializable
data class RotateJoinCodeResponse(
    @SerialName("joinCode") val joinCode: String? = null,
)

@Serializable
data class CreateClassRequest(
    @SerialName("courseId") val courseId: String,
    val topic: String,
    val date: String,
)

@Serializable
data class UpdateClassRequest(
    val topic: String? = null,
    val date: String? = null,
    @SerialName("courseId") val courseId: String? = null,
)

@Serializable
data class AttendanceRequest(
    @SerialName("studentId") val studentId: String? = null,
    /** Current BLE beacon token as hex; required when a student registers themselves. */
    val token: String? = null,
)

@Serializable
data class AttendanceCodeRequest(
    val code: String,
)

@Serializable
data class BeaconConfigDto(
    @SerialName("classId") val classId: String,
    @SerialName("beaconId") val beaconId: Int,
    /** Base64-encoded HMAC key. */
    val secret: String,
    @SerialName("slotSeconds") val slotSeconds: Int = 30,
    /** Server clock in epoch millis, used to correct the phone's clock. */
    @SerialName("serverTime") val serverTime: Long,
)

@Serializable
data class BeaconResolutionDto(
    @SerialName("classId") val classId: String,
    @SerialName("courseId") val courseId: String,
    val topic: String = "",
    val registered: Boolean = false,
    /** The teacher removed this student's attendance and blocked new registrations. */
    val blocked: Boolean = false,
)

@Serializable
data class ErrorBody(
    val message: String? = null,
    val error: String? = null,
)
