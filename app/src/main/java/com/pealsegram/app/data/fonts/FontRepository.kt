package com.pealsegram.app.data.fonts

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import com.pealsegram.app.data.local.dao.FontDao
import com.pealsegram.app.data.local.entity.FontEntity
import com.pealsegram.app.data.local.toDomain
import com.pealsegram.app.domain.model.FontInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

class FontRepository(
    private val context: Context,
    private val fontDao: FontDao
) {
    val fonts: Flow<List<FontInfo>> =
        fontDao.observeAll().map { list -> list.map { it.toDomain() } }

    private val fontDir: File
        get() = File(context.filesDir, "fonts").apply { if (!exists()) mkdirs() }

    val supportedExtensions = setOf("ttf", "otf")

    suspend fun import(uri: Uri, displayName: String): Result<FontInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val extension = displayName.substringAfterLast('.', "ttf").lowercase()
                require(extension in supportedExtensions) { "Поддерживаются только TTF и OTF" }
                val safeId = "font_${System.currentTimeMillis()}"
                val target = File(fontDir, "$safeId.$extension")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                } ?: error("Не удалось открыть файл шрифта")

                // Validate before persisting.
                Typeface.createFromFile(target)
                val entity = FontEntity(
                    id = safeId,
                    displayName = displayName.substringBeforeLast('.').ifBlank { "Custom font" },
                    path = target.absolutePath,
                    addedAt = System.currentTimeMillis(),
                    isSelected = false
                )
                fontDao.upsert(entity)
                entity.toDomain()
            }
        }

    fun loadTypeface(path: String): Typeface? = runCatching {
        Typeface.createFromFile(File(path))
    }.getOrNull()

    suspend fun selectedTypeface(): Typeface? {
        val entity = fontDao.selected() ?: return null
        return loadTypeface(entity.path)
    }

    suspend fun select(id: String) = fontDao.select(id)

    suspend fun delete(id: String) {
        val entity = fontDao.selected()
        if (entity?.id == id) {
            // Keep settings in sync by clearing the selection in the UI layer.
        }
        fontDao.delete(id)
    }
}
