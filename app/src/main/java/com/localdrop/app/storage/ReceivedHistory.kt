package com.localdrop.app.storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import android.widget.Toast

data class ReceivedFileItem(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val sizeBytes: Long,
    val uri: Uri?
) {
    val isApk: Boolean
        get() = name.lowercase().endsWith(".apk")
}

object FileOpener {
    fun openFile(context: Context, item: ReceivedFileItem) {
        val uri = item.uri
        if (uri == null) {
            Toast.makeText(context, "Arquivo salvo na pasta Download", Toast.LENGTH_SHORT).show()
            return
        }

        val ext = item.name.substringAfterLast('.', "").lowercase()
        val mime = when (ext) {
            "apk" -> "application/vnd.android.package-archive"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
        }

        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(
                context,
                "Nenhum app encontrado para abrir ${item.name} (salvo em Download)",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
