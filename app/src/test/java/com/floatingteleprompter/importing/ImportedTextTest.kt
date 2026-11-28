package com.floatingteleprompter.importing

import java.nio.charset.Charset
import org.junit.Assert.assertEquals
import org.junit.Test

class ImportedTextTest {

    @Test
    fun decode_utf8_withAndWithoutBom() {
        val text = "Câmera e ação"
        val utf8 = text.toByteArray(Charsets.UTF_8)

        assertEquals(text, ImportedText.decode(utf8))
        assertEquals(text, ImportedText.decode(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + utf8))
    }

    @Test
    fun decode_fallsBackToWindows1252_forOldWindowsFiles() {
        val text = "Câmera e ação"

        assertEquals(text, ImportedText.decode(text.toByteArray(Charset.forName("windows-1252"))))
    }

    @Test
    fun normalize_unifiesLineBreaksAndTrimsBlankEdges() {
        assertEquals("Linha 1\nLinha 2\n\nLinha 4", ImportedText.normalize("\r\n  Linha 1\r\nLinha 2\r\n\rLinha 4  \n\n"))
    }

    @Test
    fun title_prefersSubject_thenFileName_thenFirstLine() {
        assertEquals("Assunto", ImportedText.title(" Assunto ", "roteiro.txt", "Primeira linha"))
        assertEquals("Roteiro do vídeo", ImportedText.title(null, "Roteiro do vídeo.txt", "Primeira linha"))
        assertEquals("Primeira linha", ImportedText.title("  ", null, "\n\n  Primeira linha\nSegunda"))
        assertEquals("", ImportedText.title(null, null, "   "))
    }

    @Test
    fun title_longFirstLine_isCutAtAWord() {
        val line = "Fala pessoal hoje eu vou mostrar como gravar um vídeo lendo o roteiro sem travar"

        val title = ImportedText.title(null, null, line)

        assertEquals("Fala pessoal hoje eu vou mostrar como gravar um vídeo lendo…", title)
    }
}
