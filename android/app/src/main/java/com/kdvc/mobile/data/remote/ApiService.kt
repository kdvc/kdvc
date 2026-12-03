package com.kdvc.mobile.data.remote

import com.kdvc.mobile.data.remote.dto.AddStudentRequest
import com.kdvc.mobile.data.remote.dto.AttendanceCodeRequest
import com.kdvc.mobile.data.remote.dto.AttendanceDto
import com.kdvc.mobile.data.remote.dto.AttendanceRequest
import com.kdvc.mobile.data.remote.dto.BatchEnrollRequest
import com.kdvc.mobile.data.remote.dto.BatchEnrollResponse
import com.kdvc.mobile.data.remote.dto.BeaconConfigDto
import com.kdvc.mobile.data.remote.dto.BeaconResolutionDto
import com.kdvc.mobile.data.remote.dto.ClassDto
import com.kdvc.mobile.data.remote.dto.CreateClassRequest
import com.kdvc.mobile.data.remote.dto.CreateCourseRequest
import com.kdvc.mobile.data.remote.dto.CourseDto
import com.kdvc.mobile.data.remote.dto.GoogleLoginRequest
import com.kdvc.mobile.data.remote.dto.JoinCourseRequest
import com.kdvc.mobile.data.remote.dto.LoginResponse
import com.kdvc.mobile.data.remote.dto.RefreshRequest
import com.kdvc.mobile.data.remote.dto.RefreshResponse
import com.kdvc.mobile.data.remote.dto.RotateJoinCodeResponse
import com.kdvc.mobile.data.remote.dto.UpdateClassRequest
import com.kdvc.mobile.data.remote.dto.UpdateCourseRequest
import com.kdvc.mobile.data.remote.dto.UpdateUserRequest
import com.kdvc.mobile.data.remote.dto.UserDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {
    @POST("auth/google/login")
    suspend fun googleLogin(
        @Body body: GoogleLoginRequest,
        @Header("Authorization") bearer: String,
    ): LoginResponse

    @POST("auth/refresh")
    suspend fun refresh(@Body body: RefreshRequest): RefreshResponse

    @GET("auth/me")
    suspend fun me(): UserDto

    @PATCH("users/{id}")
    suspend fun updateUser(
        @Path("id") id: String,
        @Body body: UpdateUserRequest,
    ): UserDto

    @GET("courses")
    suspend fun getCourses(): List<CourseDto>

    @GET("courses/{id}")
    suspend fun getCourse(@Path("id") id: String): CourseDto

    @POST("courses")
    suspend fun createCourse(@Body body: CreateCourseRequest): CourseDto

    @PATCH("courses/{id}")
    suspend fun updateCourse(
        @Path("id") id: String,
        @Body body: UpdateCourseRequest,
    ): CourseDto

    @DELETE("courses/{id}")
    suspend fun deleteCourse(@Path("id") id: String)

    @POST("courses/{id}/students")
    suspend fun addStudent(
        @Path("id") id: String,
        @Body body: AddStudentRequest,
    )

    @POST("courses/{id}/students/batch")
    suspend fun addStudentsBatch(
        @Path("id") id: String,
        @Body body: BatchEnrollRequest,
    ): BatchEnrollResponse

    @GET("courses/{id}/students")
    suspend fun getCourseStudents(@Path("id") id: String): List<UserDto>

    @DELETE("courses/{id}/students/{studentId}")
    suspend fun removeStudent(
        @Path("id") id: String,
        @Path("studentId") studentId: String,
    )

    @DELETE("courses/{id}/students/{studentId}/device")
    suspend fun releaseStudentDevice(
        @Path("id") id: String,
        @Path("studentId") studentId: String,
    )

    @GET("courses/{id}/classes")
    suspend fun getCourseClasses(@Path("id") id: String): List<ClassDto>

    @POST("courses/join")
    suspend fun joinCourseByCode(@Body body: JoinCourseRequest): CourseDto

    @POST("courses/{id}/join-code/rotate")
    suspend fun rotateJoinCode(@Path("id") id: String): RotateJoinCodeResponse

    @POST("classes")
    suspend fun createClass(@Body body: CreateClassRequest): ClassDto

    @GET("classes/{id}")
    suspend fun getClass(@Path("id") id: String): ClassDto

    @PATCH("classes/{id}")
    suspend fun updateClass(
        @Path("id") id: String,
        @Body body: UpdateClassRequest,
    ): ClassDto

    @DELETE("classes/{id}")
    suspend fun deleteClass(@Path("id") id: String)

    @POST("classes/{id}/attendance")
    suspend fun registerAttendance(
        @Path("id") id: String,
        @Body body: AttendanceRequest = AttendanceRequest(),
    ): AttendanceDto

    @POST("classes/{id}/session/start")
    suspend fun startSession(@Path("id") id: String): BeaconConfigDto

    @POST("classes/{id}/session/stop")
    suspend fun stopSession(@Path("id") id: String)

    @GET("beacons/{beaconId}")
    suspend fun resolveBeacon(@Path("beaconId") beaconId: Int): BeaconResolutionDto

    @POST("attendance/code")
    suspend fun registerByCode(@Body body: AttendanceCodeRequest): AttendanceDto

    @DELETE("classes/{id}/attendance/{studentId}")
    suspend fun removeAttendance(
        @Path("id") id: String,
        @Path("studentId") studentId: String,
        @Query("block") block: Boolean,
    )
}
