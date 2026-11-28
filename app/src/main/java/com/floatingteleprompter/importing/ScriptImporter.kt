package com.floatingteleprompter.importing

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.IntentCompat
import com.floatingteleprompter.data.repository.ScriptRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface ImportResult {
    data class Imported(val scriptId: Long) : ImportResult
    data object Empty : ImportResult
    data object TooLarge : ImportResult
    data object Unreadable : ImportResult
}

/** Creates scripts from pasted text, .txt files and content shared by other apps. */
interface ScriptImporter {
    suspend fun importText(text: String, subject: String? = null): ImportResult

    suspend fun importFile(uri: Uri): ImportResult

    /** Handles an ACTION_SEND intent (text or a text file); null when [intent] is not a share. */
    suspend fun importShared(intent: Intent): ImportResult?
}

class AndroidScriptImporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scriptRepository: ScriptRepository,
) : ScriptImporter {

    override suspend fun importText(text: String, subject: String?): ImportResult {
        val content = ImportedText.normalize(text)
        return when {
            content.isEmpty() -> ImportResult.Empty
            content.length > ImportedText.MAX_BYTES -> ImportResult.TooLarge
            else -> create(ImportedText.title(subject, fileName = null, content = content), content)
        }
    }

    override suspend fun importFile(uri: Uri): ImportResult {
        val (name, bytes) = withContext(Dispatchers.IO) {
            try {
                displayName(uri) to readAtMost(uri, ImportedText.MAX_BYTES)
            } catch (_: IOException) {
                return@withContext null
            } catch (_: SecurityException) {
                return@withContext null
            }
        } ?: return ImportResult.Unreadable
        if (bytes == null) return ImportResult.TooLarge
        val content = ImportedText.normalize(ImportedText.decode(bytes))
        if (content.isEmpty()) return ImportResult.Empty
        return create(ImportedText.title(subject = null, fileName = name, content = content), content)
    }

    override suspend fun importShared(intent: Intent): ImportResult? {
        if (intent.action != Intent.ACTION_SEND) return null
        intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.let {
            return importText(it.toString(), subject = intent.getStringExtra(Intent.EXTRA_SUBJECT))
        }
        IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let { return importFile(it) }
        return ImportResult.Empty
    }

    private suspend fun create(title: String, content: String): ImportResult =
        ImportResult.Imported(scriptRepository.createScript(title = title, content = content))

    /** The bytes of [uri], or null when it is larger than [maxBytes]. */
    private fun readAtMost(uri: Uri, maxBytes: Int): ByteArray? {
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("No stream for $uri")
        input.use {
            val output = ByteArrayOutputStream()
            val chunk = ByteArray(8 * 1024)
            while (true) {
                val read = it.read(chunk)
                if (read < 0) break
                if (output.size() + read > maxBytes) return null
                output.write(chunk, 0, read)
            }
            return output.toByteArray()
        }
    }

    private fun displayName(uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
}
