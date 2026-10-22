package com.kdvc.mobile.data.repository

import com.kdvc.mobile.data.local.DatabaseProvider
import com.kdvc.mobile.data.remote.ApiClient
import com.kdvc.mobile.data.remote.apiCall
import com.kdvc.mobile.data.remote.dto.AttendanceCodeRequest
import com.kdvc.mobile.data.remote.dto.AttendanceRequest
import com.kdvc.mobile.data.remote.dto.BeaconConfigDto
import com.kdvc.mobile.data.remote.dto.BeaconResolutionDto
import com.kdvc.mobile.data.remote.dto.CreateClassRequest
import com.kdvc.mobile.data.remote.dto.UpdateClassRequest
import com.kdvc.mobile.data.remote.dto.toDomain
import com.kdvc.mobile.domain.model.Attendance
import com.kdvc.mobile.domain.model.ClassSession
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class ClassRepository @Inject constructor(
    private val apiClient: ApiClient,
    private val databaseProvider: DatabaseProvider,
) {
    private val dao get() = databaseProvider.database.dao()

    suspend fun getClass(classId: String): ClassSession = apiCall {
        apiClient.api.getClass(classId).toDomain()
    }

    suspend fun getCourseClasses(courseId: String): List<ClassSession> = apiCall {
        apiClient.api.getCourseClasses(courseId).map { it.toDomain() }
    }

    suspend fun createClass(courseId: String, topic: String, date: Instant = Instant.now()): ClassSession =
        apiCall {
            apiClient.api.createClass(
                CreateClassRequest(
                    courseId = courseId,
                    topic = topic,
                    date = date.toString(),
                ),
            ).toDomain()
        }

    suspend fun updateClass(classId: String, topic: String?, date: String?): ClassSession = apiCall {
        apiClient.api.updateClass(
            id = classId,
            body = UpdateClassRequest(topic = topic, date = date),
        ).toDomain()
    }

    suspend fun deleteClass(classId: String) = apiCall { apiClient.api.deleteClass(classId) }

    /** Teacher marks a student present (this also lifts a block). */
    suspend fun registerAttendance(classId: String, studentId: String): ClassSession =
        apiCall {
            apiClient.api.registerAttendance(
                id = classId,
                body = AttendanceRequest(studentId = studentId),
            )
            getClass(classId)
        }

    /** Student registers themselves with the token heard from the teacher's beacon. */
    suspend fun registerWithToken(classId: String, token: String) = apiCall {
        apiClient.api.registerAttendance(
            id = classId,
            body = AttendanceRequest(token = token),
        )
    }

    /** Student registers with the 6-digit code shown on the teacher's screen. */
    suspend fun registerWithCode(code: String) = apiCall {
        apiClient.api.registerByCode(AttendanceCodeRequest(code))
    }

    suspend fun startSession(classId: String): BeaconConfigDto = apiCall {
        apiClient.api.startSession(classId)
    }

    suspend fun stopSession(classId: String) = apiCall { apiClient.api.stopSession(classId) }

    suspend fun resolveBeacon(beaconId: Int): BeaconResolutionDto = apiCall {
        apiClient.api.resolveBeacon(beaconId)
    }

    /** With [block], the student can't register again in this class until marked present. */
    suspend fun removeAttendance(classId: String, studentId: String, block: Boolean): ClassSession = apiCall {
        apiClient.api.removeAttendance(classId, studentId, block)
        getClass(classId)
    }

    suspend fun refreshCourseClasses(courseId: String) {
        val dtos = apiCall { apiClient.api.getCourseClasses(courseId) }
        dao.replaceCourseClasses(
            courseId = courseId,
            classes = dtos.map { it.toEntity() },
            attendances = dtos.flatMap { it.attendanceEntities() },
        )
    }

    fun observeCourseClasses(courseId: String): Flow<List<ClassSession>> =
        dao.observeClasses(courseId).map { list ->
            list.map { it.toDomain() }
        }
}

fun com.kdvc.mobile.data.local.ClassWithRelations.toDomain() = ClassSession(
    id = klass.id,
    courseId = klass.courseId,
    topic = klass.topic,
    date = klass.date,
    attendances = attendances.map {
        Attendance(
            classId = it.classId,
            studentId = it.studentId,
            createdAt = it.createdAt,
        )
    },
    blockedStudentIds = klass.blockedStudentIds.split(',').filter { it.isNotEmpty() }.toSet(),
    present = klass.presentForMe,
    presentCount = attendances.size,
)
