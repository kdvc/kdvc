package com.kdvc.mobile.ui.student

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kdvc.mobile.data.repository.AuthRepository
import com.kdvc.mobile.data.repository.ClassRepository
import com.kdvc.mobile.data.repository.CourseRepository
import com.kdvc.mobile.domain.model.ClassSession
import com.kdvc.mobile.domain.model.Course
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class StudentClassDetailsViewModel @Inject constructor(
    private val courseRepository: CourseRepository,
    private val classRepository: ClassRepository,
    authRepository: AuthRepository,
) : ViewModel() {

    /** Highlights the student's own row in a class's attendance list. */
    val myId: StateFlow<String?> = authRepository.sessionFlow
        .map { it?.id }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _course = MutableStateFlow<Course?>(null)
    val course: StateFlow<Course?> = _course.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun load(courseId: String) {
        viewModelScope.launch {
            _loading.value = true
            try {
                val fresh = courseRepository.getCourse(courseId)
                _course.value = fresh
                classRepository.refreshCourseClasses(courseId)
            } catch (e: Exception) {
                _error.value = e.message
            } finally {
                _loading.value = false
            }
        }
    }

    val classes: List<ClassSession>
        get() = _course.value?.classes.orEmpty().sortedByDescending { it.date }

    fun consumeError() {
        _error.value = null
    }
}
