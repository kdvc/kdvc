package com.kdvc.mobile.data.remote.dto

import com.google.common.truth.Truth.assertThat
import com.kdvc.mobile.data.remote.apiJson
import kotlinx.serialization.decodeFromString
import org.junit.Test

class DtoParsingTest {

    @Test
    fun `login response parses snake_case tokens`() {
        val json = """
            {
              "user": {
                "id": "u1",
                "name": "Ana",
                "email": "ana@ccc.ufcg.edu.br",
                "role": "STUDENT",
                "enrollmentId": "123"
              },
              "access_token": "at-123",
              "refresh_token": "rt-456",
              "created": true
            }
        """.trimIndent()
        val response = apiJson.decodeFromString<LoginResponse>(json)
        assertThat(response.accessToken).isEqualTo("at-123")
        assertThat(response.refreshToken).isEqualTo("rt-456")
        assertThat(response.user.role).isEqualTo(Role.STUDENT)
        assertThat(response.user.enrollmentId).isEqualTo("123")
    }

    @Test
    fun `course parses activeClassId and nested students`() {
        val json = """
            {
              "id": "c1",
              "name": "Cálculo 1",
              "teacherId": "t1",
              "activeClassId": null,
              "lastClassId": "class-9",
              "schedules": [
                {"dayOfWeek": 1, "startTime": "08:00", "endTime": "10:00"}
              ],
              "students": [
                {
                  "studentId": "s1",
                  "student": {
                    "id": "s1",
                    "name": "Ana",
                    "email": "ana@ccc.ufcg.edu.br",
                    "role": "STUDENT"
                  }
                }
              ]
            }
        """.trimIndent()
        val course = apiJson.decodeFromString<CourseDto>(json)
        assertThat(course.activeClassId).isNull()
        assertThat(course.lastClassId).isEqualTo("class-9")
        assertThat(course.schedules.single().dayOfWeek).isEqualTo(1)
        assertThat(course.students.single().student?.name).isEqualTo("Ana")
    }

    @Test
    fun `unknown fields are ignored`() {
        val json = """
            {"id":"x","name":"N","email":"e@ccc.ufcg.edu.br","role":"TEACHER","totallyUnknown":42}
        """.trimIndent()
        val user = apiJson.decodeFromString<UserDto>(json)
        assertThat(user.role).isEqualTo(Role.TEACHER)
    }
}
