package com.floatingteleprompter.testing

import android.content.Intent
import android.net.Uri
import com.floatingteleprompter.importing.ImportResult
import com.floatingteleprompter.importing.ScriptImporter

class FakeScriptImporter(private val repository: FakeScriptRepository) : ScriptImporter {

    val importedTexts = mutableListOf<String>()

    override suspend fun importText(text: String, subject: String?): ImportResult {
        importedTexts += text
        return ImportResult.Imported(repository.createScript(title = "Importado", content = text))
    }

    override suspend fun importFile(uri: Uri): ImportResult = ImportResult.Unreadable

    override suspend fun importShared(intent: Intent): ImportResult? = null
}
