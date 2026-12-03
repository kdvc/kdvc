package com.kdvc.mobile.export

import com.kdvc.mobile.domain.model.ClassSession
import com.kdvc.mobile.domain.model.User

object CsvBuilder {
    fun buildCourseSummaryCsv(students: List<User>, classes: List<ClassSession>): String {
        val header = "matricula,nome,presencas,aulas,percentual"
        if (students.isEmpty()) return "\uFEFF$header"
        val rows = students.map { student ->
            val total = classes.size
            val presents = classes.count { klass ->
                klass.attendances.any { it.studentId == student.id }
            }
            val percentage = if (total > 0) "%.1f".format(presents * 100.0 / total) else "0.0"
            "${student.enrollmentId ?: "N/A"},${student.name},$presents,$total,$percentage%"
        }
        return "\uFEFF" + (listOf(header) + rows).joinToString("\n")
    }

    fun buildAttendanceCsv(students: List<User>, klass: ClassSession): String {
        val header = "matricula,nome,status,data"
        if (students.isEmpty()) return "\uFEFF$header"
        val rows = students.map { student ->
            val attendance = klass.attendances.find { it.studentId == student.id }
            val status = if (attendance != null) "Presente" else "Ausente"
            "${student.enrollmentId ?: "N/A"},${student.name},$status,${attendance?.createdAt ?: ""}"
        }
        return "\uFEFF" + (listOf(header) + rows).joinToString("\n")
    }
}
