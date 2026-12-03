package com.kdvc.mobile.ui.professor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kdvc.mobile.attendance.TeacherSessionManager
import com.kdvc.mobile.data.repository.CourseRepository
import com.kdvc.mobile.domain.model.User
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LiveSessionViewModel @Inject constructor(
    private val sessionManager: TeacherSessionManager,
    private val courseRepository: CourseRepository,
) : ViewModel() {

    val session = sessionManager.session

    /** Collecting this is what keeps the live attendance polling on. */
    val liveClass = sessionManager.liveClass
    val code = sessionManager.code
    val advertiseState = sessionManager.advertiseState

    private val _students = MutableStateFlow<List<User>>(emptyList())
    val students: StateFlow<List<User>> = _students.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        viewModelScope.launch {
            session.filterNotNull().map { it.courseId }.distinctUntilChanged().collect { courseId ->
                try {
                    _students.value = courseRepository.getCourse(courseId).students
                } catch (e: Exception) {
                    _error.value = e.message
                }
            }
        }
    }

    fun markPresent(studentId: String) {
        viewModelScope.launch {
            try {
                sessionManager.markPresent(studentId)
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    fun removeAttendance(studentId: String, block: Boolean) {
        viewModelScope.launch {
            try {
                sessionManager.removeAttendance(studentId, block)
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    fun updateTopic(topic: String) {
        viewModelScope.launch {
            try {
                sessionManager.updateTopic(topic)
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    fun stop() {
        sessionManager.stopSession()
    }

    fun consumeError() {
        _error.value = null
    }
}
