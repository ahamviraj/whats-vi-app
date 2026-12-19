package com.ahamviraj.whatsapp.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal data class OutgoingMedia(
    val file: File,
    val mimeType: String,
    val fileName: String
)

internal suspend fun prepareOutgoingMedia(
    context: Context,
    uri: Uri
): OutgoingMedia? = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val displayName = resolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null
    )?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }?.takeIf { it.isNotBlank() } ?: "attachment"
    val mimeType = resolver.getType(uri)
        ?: MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(displayName.substringAfterLast('.', "").lowercase())
        ?: "application/octet-stream"
    val safeName = displayName
        .replace(Regex("[^A-Za-z0-9._-]"), "_")
        .takeLast(96)
        .ifBlank { "attachment" }
    val dir = File(context.cacheDir, OUTGOING_DIR).apply { mkdirs() }
    val file = File(dir, "${System.currentTimeMillis()}_$safeName")
    try {
        resolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        } ?: return@withContext null
        if (file.length() <= 0L) {
            file.delete()
            return@withContext null
        }
        OutgoingMedia(file = file, mimeType = mimeType, fileName = displayName)
    } catch (t: Throwable) {
        file.delete()
        null
    }
}

internal fun newVoiceRecordingFile(context: Context): File {
    val dir = File(context.cacheDir, OUTGOING_DIR).apply { mkdirs() }
    return File(dir, "voice_${System.currentTimeMillis()}.m4a")
}

internal fun openLocalFile(context: Context, path: String, mimeType: String) {
    val file = File(path)
    if (!file.isFile) return
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.files",
        file
    )
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, mimeType.ifBlank { "application/octet-stream" })
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(intent, "Open file"))
}

private const val OUTGOING_DIR = "outgoing"
