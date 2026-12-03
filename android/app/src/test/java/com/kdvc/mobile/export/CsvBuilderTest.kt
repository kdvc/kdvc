package com.kdvc.mobile.export

import com.google.common.truth.Truth.assertThat
import com.kdvc.mobile.domain.model.Attendance
import com.kdvc.mobile.domain.model.ClassSession
import com.kdvc.mobile.domain.model.Role
import com.kdvc.mobile.domain.model.User
import org.junit.Test

class CsvBuilderTest {

    private val students = listOf(
        User(id = "s1", name = "Ana", email = "ana@ccc.ufcg.edu.br", role = Role.STUDENT, enrollmentId = "123"),
        User(id = "s2", name = "Bruno", email = "bruno@ccc.ufcg.edu.br", role = Role.STUDENT, enrollmentId = null),
    )

    private val classes = listOf(
        ClassSession(
            id = "c1",
            courseId = "course-1",
            topic = "Aula 1",
            date = "2026-01-10T10:00:00Z",
            attendances = listOf(Attendance(classId = "c1", studentId = "s1")),
        ),
        ClassSession(
            id = "c2",
            courseId = "course-1",
            topic = "Aula 2",
            date = "2026-01-12T10:00:00Z",
            attendances = emptyList(),
        ),
    )

    @Test
    fun `summary csv has header and percentages`() {
        val csv = CsvBuilder.buildCourseSummaryCsv(students, classes)
        val lines = csv.removePrefix("\uFEFF").lines()
        assertThat(lines[0]).isEqualTo("matricula,nome,presencas,aulas,percentual")
        assertThat(lines[1]).isEqualTo("123,Ana,1,2,50.0%")
        assertThat(lines[2]).isEqualTo("N/A,Bruno,0,2,0.0%")
    }

    @Test
    fun `attendance csv marks present and absent`() {
        val csv = CsvBuilder.buildAttendanceCsv(students, classes[0])
        val lines = csv.removePrefix("\uFEFF").lines()
        assertThat(lines[0]).isEqualTo("matricula,nome,status,data")
        assertThat(lines[1]).contains("Ana,Presente")
        assertThat(lines[2]).contains("Bruno,Ausente")
    }

    @Test
    fun `empty students only produce header`() {
        assertThat(CsvBuilder.buildCourseSummaryCsv(emptyList(), classes))
            .isEqualTo("\uFEFFmatricula,nome,presencas,aulas,percentual")
        assertThat(CsvBuilder.buildAttendanceCsv(emptyList(), classes[0]))
            .isEqualTo("\uFEFFmatricula,nome,status,data")
    }
}
