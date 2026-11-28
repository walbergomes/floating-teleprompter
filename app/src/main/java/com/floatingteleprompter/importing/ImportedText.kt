package com.floatingteleprompter.importing

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/** Pure rules for turning imported bytes or text into a script. */
object ImportedText {

    /** Larger files are refused: a teleprompter script is a few KB, and the editor must stay responsive. */
    const val MAX_BYTES = 1_000_000

    private const val TITLE_MAX_LENGTH = 60
    private val utf8Bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())

    /** UTF-8 (with or without BOM); files that are not valid UTF-8 are read as Windows-1252 (old Windows .txt). */
    fun decode(bytes: ByteArray): String {
        val content = if (bytes.size >= 3 && bytes.copyOfRange(0, 3).contentEquals(utf8Bom)) {
            bytes.copyOfRange(3, bytes.size)
        } else {
            bytes
        }
        return try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(content))
                .toString()
        } catch (_: CharacterCodingException) {
            String(content, Charset.forName("windows-1252"))
        }
    }

    /** Unix line breaks and no blank lines or spaces around the text. */
    fun normalize(text: String): String = text.replace("\r\n", "\n").replace('\r', '\n').trim()

    /** The shared subject, else the file name without extension, else the first line of the text. */
    fun title(subject: String?, fileName: String?, content: String): String {
        subject?.trim()?.takeIf { it.isNotEmpty() }?.let { return it.shorten() }
        fileName?.substringBeforeLast('.')?.trim()?.takeIf { it.isNotEmpty() }?.let { return it.shorten() }
        val firstLine = content.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: return ""
        return firstLine.shorten()
    }

    private fun String.shorten(): String {
        if (length <= TITLE_MAX_LENGTH) return this
        val cut = take(TITLE_MAX_LENGTH)
        val atWord = cut.substringBeforeLast(' ').takeIf { it.isNotBlank() } ?: cut
        return atWord.trimEnd() + "…"
    }
}
