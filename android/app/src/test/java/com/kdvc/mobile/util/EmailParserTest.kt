package com.kdvc.mobile.util

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class EmailParserTest {

    @Test
    fun `extracts emails from plain list`() {
        val text = """
            aluno1@ccc.ufcg.edu.br
            aluno2@ccc.ufcg.edu.br
        """.trimIndent()
        assertThat(parseEmailsFromText(text))
            .containsExactly("aluno1@ccc.ufcg.edu.br", "aluno2@ccc.ufcg.edu.br")
            .inOrder()
    }

    @Test
    fun `extracts emails from csv content`() {
        val text = "id,nome,email\n1,Ana,ANA.SILVA@ccc.ufcg.edu.br\n2,Bruno,bruno@ccc.ufcg.edu.br"
        assertThat(parseEmailsFromText(text))
            .containsExactly("ana.silva@ccc.ufcg.edu.br", "bruno@ccc.ufcg.edu.br")
    }

    @Test
    fun `deduplicates and lowercases`() {
        val text = "A@ccc.ufcg.edu.br a@ccc.ufcg.edu.br A@ccc.ufcg.edu.br"
        assertThat(parseEmailsFromText(text)).containsExactly("a@ccc.ufcg.edu.br")
    }

    @Test
    fun `returns empty list when no emails`() {
        assertThat(parseEmailsFromText("sem e-mails aqui")).isEmpty()
    }
}
