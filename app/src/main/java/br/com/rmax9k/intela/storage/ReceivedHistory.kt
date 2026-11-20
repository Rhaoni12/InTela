package br.com.rmax9k.intela.storage

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import android.widget.Toast

data class ReceivedFileItem(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val sizeBytes: Long,
    val uri: Uri? = null,
    val isFolder: Boolean = false,
    val folderRelativePath: String = "",
    val fileCount: Int = 1
) {
    val isApk: Boolean
        get() = !isFolder && name.lowercase().endsWith(".apk")
}

object FileOpener {

    fun openItem(context: Context, item: ReceivedFileItem) {
        if (item.isFolder) {
            openFolderInFileManager(context, item.folderRelativePath)
        } else {
            openFile(context, item)
        }
    }

    private fun openFolderInFileManager(context: Context, folderRelativePath: String) {
        val cleanFolder = folderRelativePath.trim('/')
        val docId = if (cleanFolder.isEmpty()) "primary:Download" else "primary:Download/$cleanFolder"
        val folderUri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", docId)

        val intents = listOf(
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(folderUri, DocumentsContract.Document.MIME_TYPE_DIR)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            },
            Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )

        for (intent in intents) {
            try {
                context.startActivity(Intent.createChooser(intent, "Abrir pasta com"))
                return
            } catch (_: Exception) {
            }
        }

        Toast.makeText(
            context,
            "Pasta salva em Download/$cleanFolder",
            Toast.LENGTH_LONG
        ).show()
    }

    private fun openFile(context: Context, item: ReceivedFileItem) {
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
