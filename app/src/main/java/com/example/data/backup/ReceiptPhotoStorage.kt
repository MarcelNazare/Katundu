package com.example.data.backup

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ReceiptPhotoStorage {
  suspend fun copyUriToAppStorage(context: Context, uri: Uri): String? =
    withContext(Dispatchers.IO) {
      runCatching {
        val dir = File(context.filesDir, "receipts").apply { if (!exists()) mkdirs() }
        val dest = File(dir, "rcp_${UUID.randomUUID()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
          dest.outputStream().use { out ->
            input.copyTo(out)
            out.flush()
          }
        } ?: return@withContext null
        dest.absolutePath
      }.getOrNull()
    }

  suspend fun deleteReceiptFile(path: String?) {
    if (path.isNullOrBlank()) return
    withContext(Dispatchers.IO) {
      runCatching {
        val file = File(path)
        if (file.exists()) {
          file.delete()
        }
      }
    }
  }
}
