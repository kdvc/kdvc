package com.kdvc.mobile.ui.student

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kdvc.mobile.attendance.ActiveClass
import com.kdvc.mobile.attendance.ScanStatus
import com.kdvc.mobile.attendance.StudentAttendanceManager
import com.kdvc.mobile.data.repository.AuthRepository
import com.kdvc.mobile.data.repository.ClassRepository
import com.kdvc.mobile.data.repository.CourseRepository
import com.kdvc.mobile.domain.model.Course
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
class StudentHomeViewModel @Inject constructor(
    private val courseRepository: CourseRepository,
    private val classRepository: ClassRepository,
    private val authRepository: AuthRepository,
    private val attendanceManager: StudentAttendanceManager,
) : ViewModel() {

    val courses: StateFlow<List<Course>> = courseRepository.observeStudentCourses()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeClasses: StateFlow<Map<String, ActiveClass>> = attendanceManager.activeClasses

    val registeredIds: StateFlow<Set<String>> = attendanceManager.registeredIds

    val blockedIds: StateFlow<Set<String>> = attendanceManager.blockedIds

    val scanStatus: StateFlow<ScanStatus> = attendanceManager.status

    /** CourseIds with a presence request in flight. */
    private val _registering = MutableStateFlow<Set<String>>(emptySet())
    val registering: StateFlow<Set<String>> = _registering.asStateFlow()

    private val _codeBusy = MutableStateFlow(false)
    val codeBusy: StateFlow<Boolean> = _codeBusy.asStateFlow()

    private val _codeSucceeded = MutableStateFlow(false)
    val codeSucceeded: StateFlow<Boolean> = _codeSucceeded.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    val currentUser: StateFlow<User?> = authRepository.sessionFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _joining = MutableStateFlow(false)
    val joining: StateFlow<Boolean> = _joining.asStateFlow()

    private val _joinSucceeded = MutableStateFlow(false)
    val joinSucceeded: StateFlow<Boolean> = _joinSucceeded.asStateFlow()

    init {
        refresh()
    }

    fun joinByCode(code: String) {
        if (_joining.value) return
        viewModelScope.launch {
            _joining.value = true
            try {
                courseRepository.joinByCode(code.trim())
                courseRepository.refreshCourses()
                _joinSucceeded.value = true
            } catch (e: Exception) {
                _error.value = e.message
            } finally {
                _joining.value = false
            }
        }
    }

    fun consumeJoinSucceeded() {
        _joinSucceeded.value = false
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

    /** Scanning follows screen visibility, so a backgrounded app doesn't drain battery. */
    fun onVisible() = attendanceManager.start()

    fun onHidden() = attendanceManager.stop()

    fun registerPresence(courseId: String) {
        if (courseId in _registering.value) return
        viewModelScope.launch {
            _registering.value += courseId
            try {
                attendanceManager.registerPresence(courseId)
                _notice.value = "Presença registrada"
                classRepository.refreshCourseClasses(courseId)
            } catch (e: Exception) {
                _error.value = e.message
            } finally {
                _registering.value -= courseId
            }
        }
    }

    fun registerByCode(code: String) {
        if (_codeBusy.value) return
        viewModelScope.launch {
            _codeBusy.value = true
            try {
                attendanceManager.registerByCode(code)
                _codeSucceeded.value = true
                _notice.value = "Presença registrada"
            } catch (e: Exception) {
                _error.value = e.message
            } finally {
                _codeBusy.value = false
            }
        }
    }

    fun consumeCodeSucceeded() {
        _codeSucceeded.value = false
    }

    fun consumeNotice() {
        _notice.value = null
    }

    fun consumeError() {
        _error.value = null
    }

    fun saveEnrollmentId(enrollmentId: String, onDone: (User) -> Unit) {
        saveProfile(displayName = null, enrollmentId = enrollmentId, profilePicture = null, onDone = onDone)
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
}
