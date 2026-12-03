package com.kdvc.mobile.ui.professor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import android.content.Intent
import com.kdvc.mobile.attendance.TeacherSessionManager
import com.kdvc.mobile.data.repository.ClassRepository
import com.kdvc.mobile.data.repository.CourseRepository
import com.kdvc.mobile.domain.model.ClassSession
import com.kdvc.mobile.domain.model.Course
import com.kdvc.mobile.export.CsvExporter
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfessorClassDetailsViewModel @Inject constructor(
    private val courseRepository: CourseRepository,
    private val classRepository: ClassRepository,
    private val teacherSessionManager: TeacherSessionManager,
    private val csvExporter: CsvExporter,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val _course = MutableStateFlow<Course?>(null)
    val course: StateFlow<Course?> = _course.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    val session = teacherSessionManager.session

    private val _starting = MutableStateFlow(false)
    val starting: StateFlow<Boolean> = _starting.asStateFlow()

    /** One-shot: navigate to the live session screen. */
    private val _openLive = MutableStateFlow(false)
    val openLive: StateFlow<Boolean> = _openLive.asStateFlow()

    private val _classes = MutableStateFlow<List<ClassSession>>(emptyList())
    val classes: StateFlow<List<ClassSession>> = _classes.asStateFlow()

    lateinit var courseId: String
        private set

    fun load(courseId: String) {
        this.courseId = courseId
        viewModelScope.launch {
            classRepository.observeCourseClasses(courseId).collect {
                _classes.value = it
            }
        }
        viewModelScope.launch {
            _loading.value = true
            try {
                _course.value = courseRepository.getCourse(courseId)
                classRepository.refreshCourseClasses(courseId)
            } catch (e: Exception) {
                _error.value = e.message
            } finally {
                _loading.value = false
            }
        }
    }

    fun addStudentsByEmail(emails: List<String>) {
        viewModelScope.launch {
            try {
                val result = courseRepository.addStudentsBatch(courseId, emails)
                refresh()
                _notice.value = "${result.added.size} aluno(s) adicionado(s)" +
                    if (result.skipped.isEmpty()) "" else
                        ". Ignorados (não são e-mails de aluno @ccc): ${result.skipped.joinToString()}"
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    fun removeStudent(studentId: String) {
        viewModelScope.launch {
            try {
                courseRepository.removeStudent(courseId, studentId)
                refresh()
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    fun releaseStudentDevice(studentId: String) {
        viewModelScope.launch {
            try {
                courseRepository.releaseStudentDevice(courseId, studentId)
                _notice.value = "Troca de celular liberada"
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    fun rotateJoinCode() {
        viewModelScope.launch {
            try {
                courseRepository.rotateJoinCode(courseId)
                refresh()
                _notice.value = "Código de entrada renovado"
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    fun shareJoinCode() {
        val course = _course.value ?: return
        val code = course.joinCode ?: return
        val text = "Entre na disciplina ${course.name} no KDVC com o código: $code"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Compartilhar código").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    /** Creates today's class and opens attendance for it. */
    fun startNewClass(topic: String) {
        if (_starting.value) return
        viewModelScope.launch {
            _starting.value = true
            try {
                teacherSessionManager.startNewClass(courseId, topic.ifBlank { "Aula" })
                classRepository.refreshCourseClasses(courseId)
                _openLive.value = true
            } catch (e: Exception) {
                _error.value = e.message
            } finally {
                _starting.value = false
            }
        }
    }

    fun deleteClass(classId: String) {
        viewModelScope.launch {
            try {
                classRepository.deleteClass(classId)
                classRepository.refreshCourseClasses(courseId)
                refresh()
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    fun reopenClass(classId: String) {
        if (_starting.value) return
        viewModelScope.launch {
            _starting.value = true
            try {
                teacherSessionManager.reopenClass(classId)
                _openLive.value = true
            } catch (e: Exception) {
                _error.value = e.message
            } finally {
                _starting.value = false
            }
        }
    }

    fun consumeOpenLive() {
        _openLive.value = false
    }

    fun updateCourse(name: String, description: String?, picture: String?) {
        viewModelScope.launch {
            try {
                courseRepository.updateCourse(courseId, name, description, picture)
                refresh()
                _notice.value = "Disciplina atualizada"
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    fun deleteCourse(onDeleted: () -> Unit) {
        viewModelScope.launch {
            try {
                courseRepository.deleteCourse(courseId)
                courseRepository.refreshCourses()
                onDeleted()
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    fun markPresent(classId: String, studentId: String) {
        viewModelScope.launch {
            try {
                classRepository.registerAttendance(classId, studentId)
                classRepository.refreshCourseClasses(courseId)
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    fun removeAttendance(classId: String, studentId: String, block: Boolean) {
        viewModelScope.launch {
            try {
                classRepository.removeAttendance(classId, studentId, block)
                classRepository.refreshCourseClasses(courseId)
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    fun exportSummaryCsv(classes: List<ClassSession>) {
        val course = _course.value ?: return
        val csv = csvExporter.buildCourseSummaryCsv(students = course.students, classes = classes)
        csvExporter.shareCsv(
            content = csv,
            filename = "kdvc_${course.name}_resumo.csv",
            title = "Exportar resumo",
        )
    }

    fun exportClassCsv(klass: ClassSession) {
        val course = _course.value ?: return
        val csv = csvExporter.buildAttendanceCsv(students = course.students, klass = klass)
        csvExporter.shareCsv(
            content = csv,
            filename = "kdvc_${course.name}_${klass.date.take(10)}.csv",
            title = "Exportar aula",
        )
    }

    fun refresh() {
        viewModelScope.launch {
            try {
                _course.value = courseRepository.getCourse(courseId)
                courseRepository.refreshCourses()
                classRepository.refreshCourseClasses(courseId)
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
