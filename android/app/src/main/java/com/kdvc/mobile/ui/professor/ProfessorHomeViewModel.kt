package com.kdvc.mobile.ui.professor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kdvc.mobile.attendance.TeacherSession
import com.kdvc.mobile.attendance.TeacherSessionManager
import com.kdvc.mobile.data.repository.AuthRepository
import com.kdvc.mobile.data.repository.CourseRepository
import com.kdvc.mobile.domain.model.Course
import com.kdvc.mobile.domain.model.Schedule
import com.kdvc.mobile.domain.model.User
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfessorHomeViewModel @Inject constructor(
    private val courseRepository: CourseRepository,
    private val authRepository: AuthRepository,
    private val teacherSessionManager: TeacherSessionManager,
) : ViewModel() {

    val courses: StateFlow<List<Course>> = courseRepository.observeTeacherCourses()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val session: StateFlow<TeacherSession?> = teacherSessionManager.session

    val currentUser: StateFlow<User?> = authRepository.sessionFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _refreshing.value = true
            try {
                courseRepository.refreshCourses()
            } catch (e: Exception) {
                _error.value = e.message
            } finally {
                _refreshing.value = false
            }
        }
    }

    fun createCourse(
        name: String,
        description: String?,
        picture: String?,
        schedules: List<Schedule>,
        emails: List<String>,
    ) {
        viewModelScope.launch {
            try {
                courseRepository.createCourse(name, description, picture, schedules, emails)
                courseRepository.refreshCourses()
                _notice.value = "Disciplina criada"
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    fun saveProfile(
        displayName: String?,
        enrollmentId: String?,
        profilePicture: String?,
        onDone: (User) -> Unit,
    ) {
        viewModelScope.launch {
            try {
                val updated = authRepository.updateProfile(
                    displayName = displayName,
                    enrollmentId = enrollmentId,
                    profilePicture = profilePicture,
                )
                onDone(updated)
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    fun consumeError() {
        _error.value = null
    }

    fun consumeNotice() {
        _notice.value = null
    }
}
