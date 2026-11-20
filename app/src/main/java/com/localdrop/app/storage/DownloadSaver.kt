package com.localdrop.app.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

object DownloadSaver {

    data class SavedTarget(
        val outputStream: OutputStream,
        val uri: Uri?,
        val finalize: () -> Unit
    )

    fun openDownloadStream(
        context: Context,
        fileName: String,
        relativeSubFolder: String = ""
    ): SavedTarget {
        val cleanSub = relativeSubFolder
            .replace("\\", "/")
            .trim('/')

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val relativePath = if (cleanSub.isEmpty()) {
                Environment.DIRECTORY_DOWNLOADS
            } else {
                "${Environment.DIRECTORY_DOWNLOADS}/$cleanSub"
            }

            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Não foi possível criar arquivo em Download")

            val stream = resolver.openOutputStream(uri)
                ?: throw IllegalStateException("Não foi possível abrir fluxo de escrita")

            SavedTarget(
                outputStream = stream,
                uri = uri,
                finalize = {
                    val done = ContentValues().apply {
                        put(MediaStore.Downloads.IS_PENDING, 0)
                    }
                    resolver.update(uri, done, null, null)
                }
            )
        } else {
            @Suppress("DEPRECATION")
            val baseDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val targetDir = if (cleanSub.isEmpty()) baseDir else File(baseDir, cleanSub)
            if (!targetDir.exists()) targetDir.mkdirs()

            val outFile = File(targetDir, fileName)
            val stream = FileOutputStream(outFile)
            SavedTarget(
                outputStream = stream,
                uri = Uri.fromFile(outFile),
                finalize = {}
            )
        }
    }
}
