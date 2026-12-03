package com.kdvc.mobile.data.repository

import com.kdvc.mobile.data.local.DatabaseProvider
import com.kdvc.mobile.data.preferences.TokenManager
import com.kdvc.mobile.data.remote.ApiClient
import com.kdvc.mobile.data.remote.apiCall
import com.kdvc.mobile.data.remote.dto.AddStudentRequest
import com.kdvc.mobile.data.remote.dto.BatchEnrollRequest
import com.kdvc.mobile.data.remote.dto.BatchEnrollResponse
import com.kdvc.mobile.data.remote.dto.CreateCourseRequest
import com.kdvc.mobile.data.remote.dto.CourseSchedulePayload
import com.kdvc.mobile.data.remote.dto.JoinCourseRequest
import com.kdvc.mobile.data.remote.dto.UpdateCourseRequest
import com.kdvc.mobile.data.remote.dto.toDomain
import com.kdvc.mobile.domain.model.Course
import com.kdvc.mobile.domain.model.Role
import com.kdvc.mobile.domain.model.Schedule
import com.kdvc.mobile.domain.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CourseRepository @Inject constructor(
    private val apiClient: ApiClient,
    private val databaseProvider: DatabaseProvider,
    private val tokenManager: TokenManager,
) {
    private val dao get() = databaseProvider.database.dao()

    fun observeTeacherCourses(): Flow<List<Course>> =
        dao.observeTeacherCourses().map { list -> list.map { it.toDomain() } }

    fun observeStudentCourses(): Flow<List<Course>> =
        dao.observeStudentCourses().map { list -> list.map { it.toDomain() } }

    fun observeCourse(id: String): Flow<Course?> =
        dao.observeCourse(id).map { it?.toDomain() }

    suspend fun refreshCourses() {
        val user = tokenManager.sessionFlow.first()
        val asTeacher = user?.role == Role.TEACHER
        val dtos = apiCall { apiClient.api.getCourses() }
        for (dto in dtos) {
            dao.replaceCourse(
                course = dto.toEntity(isTeacherView = asTeacher),
                schedules = dto.scheduleEntities(),
                students = dto.studentEntities(),
                refs = dto.enrollmentRefs(),
            )
        }
    }

    suspend fun clearCache() {
        dao.clearCourses()
    }

    suspend fun getCourse(id: String): Course = apiCall {
        apiClient.api.getCourse(id).toDomain()
    }

    suspend fun createCourse(
        name: String,
        description: String?,
        picture: String?,
        schedules: List<Schedule>,
        studentEmails: List<String>,
    ): Course = apiCall {
        val payload = schedules.map {
            CourseSchedulePayload(dayOfWeek = it.dayOfWeek, startTime = it.startTime, endTime = it.endTime)
        }
        apiClient.api.createCourse(
            CreateCourseRequest(
                name = name,
                description = description,
                picture = picture,
                schedules = payload.ifEmpty { null },
                emails = studentEmails.ifEmpty { null },
            ),
        ).toDomain()
    }

    suspend fun updateCourse(id: String, name: String?, description: String?, picture: String?): Course =
        apiCall {
            apiClient.api.updateCourse(
                id = id,
                body = UpdateCourseRequest(name = name, description = description, picture = picture),
            ).toDomain()
        }

    suspend fun deleteCourse(id: String) = apiCall { apiClient.api.deleteCourse(id) }

    suspend fun addStudent(courseId: String, studentId: String) = apiCall {
        apiClient.api.addStudent(courseId, AddStudentRequest(studentId = studentId))
    }

    suspend fun addStudentsBatch(courseId: String, emails: List<String>): BatchEnrollResponse = apiCall {
        apiClient.api.addStudentsBatch(courseId, BatchEnrollRequest(emails = emails))
    }

    suspend fun getCourseStudents(courseId: String): List<User> = apiCall {
        apiClient.api.getCourseStudents(courseId).map { it.toDomain() }
    }

    suspend fun removeStudent(courseId: String, studentId: String) = apiCall {
        apiClient.api.removeStudent(courseId, studentId)
    }

    suspend fun releaseStudentDevice(courseId: String, studentId: String) = apiCall {
        apiClient.api.releaseStudentDevice(courseId, studentId)
    }

    suspend fun joinByCode(code: String): Course = apiCall {
        apiClient.api.joinCourseByCode(JoinCourseRequest(code = code)).toDomain()
    }

    suspend fun rotateJoinCode(courseId: String): String? = apiCall {
        apiClient.api.rotateJoinCode(courseId).joinCode
    }
}
