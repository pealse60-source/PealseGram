package com.pealsegram.app.data.media

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import com.pealsegram.app.data.settings.AppSettings
import com.pealsegram.app.domain.model.MessageContentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Local media cache and autoload policy. Files live in app-private storage so
 * Ghost Mode can wipe them together with the archive.
 */
class MediaRepository(private val context: Context) {

    private val mediaDir: File
        get() = File(context.filesDir, "media").apply { if (!exists()) mkdirs() }

    fun directory(): File = mediaDir

    suspend fun importUri(uri: Uri, preferredName: String? = null): File? =
        withContext(Dispatchers.IO) {
            runCatching {
                val extension = preferredName
                    ?.substringAfterLast('.', "")
                    ?.takeIf { it.isNotBlank() }
                    ?: uri.lastPathSegment?.substringAfterLast('.', "")?.takeIf { it.length <= 5 }
                    ?: "bin"
                val file = File(mediaDir, "media_${System.currentTimeMillis()}.$extension")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    file.outputStream().use { output -> input.copyTo(output) }
                } ?: return@runCatching null
                file
            }.getOrNull()
        }

    suspend fun saveBytes(bytes: ByteArray, extension: String): File? =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(mediaDir, "voice_${System.currentTimeMillis()}.$extension")
                file.writeBytes(bytes)
                file
            }.getOrNull()
        }

    fun fileOf(path: String?): File? = path?.let { File(it).takeIf(File::exists) }

    fun canAutoload(settings: AppSettings, type: MessageContentType): Boolean {
        val allowed = when (type) {
            MessageContentType.PHOTO -> settings.autoloadPhotos
            MessageContentType.VIDEO -> settings.autoloadVideos
            MessageContentType.VOICE -> settings.autoloadVoice
            else -> false
        }
        if (!allowed) return false
        if (!settings.autoloadWifiOnly) return true
        return isOnWifi()
    }

    private fun isOnWifi(): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    suspend fun cacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        mediaDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    suspend fun clearOlderThan(days: Int): Int = withContext(Dispatchers.IO) {
        if (days <= 0) return@withContext 0
        val cutoff = System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L
        var removed = 0
        mediaDir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoff) {
                if (file.delete()) removed++
            }
        }
        removed
    }

    suspend fun clearAll(): Int = withContext(Dispatchers.IO) {
        PealseImageLoader.clear(context)
        var removed = 0
        mediaDir.listFiles()?.forEach { file -> if (file.delete()) removed++ }
        removed
    }
}
