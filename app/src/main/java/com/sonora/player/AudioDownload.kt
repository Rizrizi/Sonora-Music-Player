package com.sonora.player

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.MimeTypeMap

/**
 * Queues direct audio files from sources that explicitly permit downloading.
 * It intentionally does not resolve or extract protected streaming-service media.
 */
object AudioDownload {
    fun enqueue(context: Context, rawUrl: String, requestedName: String = ""): Result<Long> = runCatching {
        val uri = Uri.parse(rawUrl.trim())
        require(uri.scheme == "https") { "Use a secure HTTPS direct audio-file URL." }
        val host = uri.host.orEmpty().lowercase()
        require(host.isNotBlank()) { "The URL is not valid." }
        require(!host.endsWith("spotify.com") && !host.endsWith("youtube.com") && host != "youtu.be") {
            "Use a direct download link from a source that permits saving audio."
        }
        val pathName = uri.lastPathSegment.orEmpty().substringBefore('?').ifBlank { "sonora_audio" }
        val requested = requestedName.trim().ifBlank { pathName }
        val safeName = requested.replace(Regex("[^A-Za-z0-9._ -]"), "_").take(100).ifBlank { "sonora_audio" }
        val extension = safeName.substringAfterLast('.', "").lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "audio/mpeg"
        require(mime.startsWith("audio/") || extension in setOf("m4a", "mp4", "aac", "ogg", "opus", "flac", "wav")) {
            "The filename must use an audio format such as MP3, M4A, FLAC or WAV."
        }
        val request = DownloadManager.Request(uri)
            .setTitle(safeName)
            .setDescription("Saving audio to Sonora's Music folder")
            .setMimeType(mime)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_MUSIC, safeName)
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        manager.enqueue(request)
    }
}
