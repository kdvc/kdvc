package com.kdvc.mobile.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kdvc.mobile.attendance.StudentAttendanceManager
import com.kdvc.mobile.attendance.TeacherSessionManager
import com.kdvc.mobile.data.repository.AuthRepository
import com.kdvc.mobile.domain.model.Role
import com.kdvc.mobile.domain.model.User
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SessionState {
    data object Loading : SessionState
    data object LoggedOut : SessionState
    data class LoggedIn(val user: User) : SessionState
}

@HiltViewModel
class SessionViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val studentAttendanceManager: StudentAttendanceManager,
    private val teacherSessionManager: TeacherSessionManager,
) : ViewModel() {

    private val _state = MutableStateFlow<SessionState>(SessionState.Loading)
    val state: StateFlow<SessionState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val user = authRepository.restoreSession()
            applySession(user)
        }
    }

    fun onLoggedIn(user: User) {
        applySession(user)
    }

    fun onProfileUpdated(user: User) {
        _state.value = SessionState.LoggedIn(user)
    }

    fun logout() {
        viewModelScope.launch {
            teacherSessionManager.stopSession()
            studentAttendanceManager.reset()
            authRepository.logout()
            _state.value = SessionState.LoggedOut
        }
    }

    private fun applySession(user: User?) {
        if (user == null) {
            _state.value = SessionState.LoggedOut
            return
        }
        _state.value = SessionState.LoggedIn(user)
        // Student scanning is driven by the home screen's visibility.
        if (user.role != Role.STUDENT) studentAttendanceManager.reset()
    }
}
