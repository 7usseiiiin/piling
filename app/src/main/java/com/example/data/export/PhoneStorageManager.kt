package com.example.data.export

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.local.SavedFileEntity
import com.example.ui.theme.stringsFor
import java.io.File
import java.io.FileOutputStream

data class StoredFileResult(
  val fileEntity: SavedFileEntity,
  val shareUri: Uri,
  val savedToDownloads: Boolean,
  val savedToTreeFolder: Boolean = false,
)

class PhoneStorageManager(private val context: Context) {
  private fun exportsDir(): File = File(context.filesDir, "exports").apply { mkdirs() }
  private fun cacheReportsDir(): File = File(context.cacheDir, "reports").apply { mkdirs() }

  private fun sanitizeFileName(raw: String): String {
    val cleaned =
      raw.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().trim('.').replace(Regex("\\s+"), " ")
    return if (cleaned.isBlank()) "file" else cleaned.take(120)
  }

  fun hasLegacyWritePermission(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      true
    } else {
      ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
        PackageManager.PERMISSION_GRANTED
    }
  }

  fun hasPersistedFolderPermission(treeUriString: String): Boolean {
    if (treeUriString.isBlank()) return false
    val uri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return false
    return context.contentResolver.persistedUriPermissions.any {
      it.uri == uri && it.isWritePermission
    }
  }

  fun hasExplicitStorageGrant(treeUriString: String): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      hasPersistedFolderPermission(treeUriString)
    } else {
      hasLegacyWritePermission() || hasPersistedFolderPermission(treeUriString)
    }
  }

  fun getFolderDisplayName(treeUriString: String, language: String = "ar"): String {
    if (treeUriString.isBlank()) return "Downloads/PilingNotes"
    val fallback = stringsFor(language)["Phone folder"]
    val uri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return fallback
    val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull().orEmpty()
    val clean = docId.substringAfter(':', docId).trim('/')
    return if (clean.isNotBlank()) clean else fallback
  }

  fun saveBytesToPhoneStorage(
    bytes: ByteArray,
    fileName: String,
    mimeType: String,
    title: String,
    fileType: String,
    block: String,
    row: Int,
    treeUriString: String = "",
    overwriteExisting: Boolean = false,
  ): StoredFileResult {
    // 1. Save a durable copy inside app private exports folder for instant offline access & sharing
    val safeName = sanitizeFileName(fileName)
    val internalFile = File(exportsDir(), safeName)
    FileOutputStream(internalFile).use { it.write(bytes) }
    val providerUri =
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", internalFile)

    var publicUriString = providerUri.toString()
    var savedDownloads = false
    var savedTree = false

    // 2. Write into user-granted phone folder (via SAF OpenDocumentTree) if permission is granted
    if (treeUriString.isNotBlank() && hasPersistedFolderPermission(treeUriString)) {
      writeToTreeFolder(treeUriString, safeName, mimeType, bytes)?.let { treeFileUri ->
        publicUriString = treeFileUri.toString()
        savedTree = true
      }
    }

    // 3. Also write to public Pictures/PilingNotes (for images -> Gallery) or Downloads/PilingNotes
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val mediaUri =
        if (mimeType.startsWith("image/")) {
          writeToMediaStoreImages(bytes, safeName, mimeType)
        } else {
          writeToMediaStoreDownloads(bytes, safeName, mimeType, overwriteExisting)
        }
      mediaUri?.let {
        if (!savedTree) publicUriString = it.toString()
        savedDownloads = true
      }
    } else if (hasLegacyWritePermission()) {
      val dirName =
        if (mimeType.startsWith("image/")) Environment.DIRECTORY_PICTURES
        else Environment.DIRECTORY_DOWNLOADS
      writeToLegacyPublicDir(bytes, safeName, dirName)?.let { fileUri ->
        if (!savedTree) publicUriString = fileUri.toString()
        savedDownloads = true
      }
    }

    val entity =
      SavedFileEntity(
        title = title,
        fileName = safeName,
        fileType = fileType,
        block = block,
        row = row,
        localPath = internalFile.absolutePath,
        contentUri = publicUriString,
        sizeBytes = bytes.size.toLong(),
        createdAt = System.currentTimeMillis(),
      )
    return StoredFileResult(
      fileEntity = entity,
      shareUri = providerUri,
      savedToDownloads = savedDownloads,
      savedToTreeFolder = savedTree,
    )
  }

  fun saveAutoBackupToPhone(
    bytes: ByteArray,
    block: String,
    row: Int,
    treeUriString: String,
    formattedTime: String,
    language: String = "ar",
  ): StoredFileResult {
    return saveBytesToPhoneStorage(
      bytes = bytes,
      fileName = "PilingNotes_AutoBackup.json",
      mimeType = "application/json",
      title = stringsFor(language).format("Automatic backup (%s)", formattedTime),
      fileType = "AUTO_BACKUP",
      block = block,
      row = row,
      treeUriString = treeUriString,
      overwriteExisting = true,
    )
  }

  private fun writeToTreeFolder(
    treeUriString: String,
    fileName: String,
    mimeType: String,
    bytes: ByteArray,
  ): Uri? {
    return runCatching {
      val treeUri = Uri.parse(treeUriString)
      val resolver = context.contentResolver
      val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
      val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
      val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)

      var existingDocUri: Uri? = null
      resolver.query(
        childrenUri,
        arrayOf(
          DocumentsContract.Document.COLUMN_DOCUMENT_ID,
          DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        ),
        null,
        null,
        null,
      )?.use { cursor ->
        val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
        val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        while (cursor.moveToNext()) {
          if (idIdx >= 0 && nameIdx >= 0 && cursor.getString(nameIdx) == fileName) {
            val docId = cursor.getString(idIdx)
            existingDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            break
          }
        }
      }

      if (existingDocUri != null) {
        val wroteWt =
          runCatching {
            resolver.openOutputStream(existingDocUri!!, "wt")?.use { out -> out.write(bytes) }
              ?: error("no stream")
          }.isSuccess
        val wrote =
          wroteWt ||
            runCatching {
              resolver.openOutputStream(existingDocUri!!, "w")?.use { out -> out.write(bytes) }
                ?: error("no stream")
            }.isSuccess
        if (wrote) return@runCatching existingDocUri
      }

      val newName =
        if (existingDocUri != null) {
          val stem = fileName.substringBeforeLast('.', fileName)
          val ext = fileName.substringAfterLast('.', "")
          if (ext.isEmpty()) "${stem}_${System.currentTimeMillis()}"
          else "${stem}_${System.currentTimeMillis()}.$ext"
        } else {
          fileName
        }
      val createdUri =
        DocumentsContract.createDocument(resolver, parentDocUri, mimeType, newName)
          ?: return@runCatching null
      val createdOk =
        runCatching {
          resolver.openOutputStream(createdUri, "wt")?.use { out -> out.write(bytes) }
            ?: error("no stream")
        }.isSuccess ||
          runCatching {
            resolver.openOutputStream(createdUri)?.use { out -> out.write(bytes) }
              ?: error("no stream")
          }.isSuccess
      if (!createdOk) {
        runCatching { DocumentsContract.deleteDocument(resolver, createdUri) }
        return@runCatching null
      }
      createdUri
    }.getOrNull()
  }

  private fun writeToMediaStoreDownloads(
    bytes: ByteArray,
    fileName: String,
    mimeType: String,
    overwriteExisting: Boolean,
  ): Uri? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    return runCatching {
      val resolver = context.contentResolver
      val values =
        ContentValues().apply {
          put(MediaStore.Downloads.DISPLAY_NAME, fileName)
          put(MediaStore.Downloads.MIME_TYPE, mimeType)
          put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/PilingNotes")
          put(MediaStore.Downloads.IS_PENDING, 1)
        }
      val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        ?: return@runCatching null
      val wrote =
        runCatching {
          resolver.openOutputStream(itemUri)?.use { out -> out.write(bytes) } ?: error("no stream")
        }.isSuccess
      if (!wrote) {
        runCatching { resolver.delete(itemUri, null, null) }
        return@runCatching null
      }
      values.clear()
      values.put(MediaStore.Downloads.IS_PENDING, 0)
      resolver.update(itemUri, values, null, null)

      if (overwriteExisting) {
        // Remove older auto-backup rows only after the new one is safely written
        val newId = runCatching { ContentUris.parseId(itemUri) }.getOrDefault(-1L)
        runCatching {
          resolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Downloads._ID),
            "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.RELATIVE_PATH} LIKE ?",
            arrayOf(fileName, "%PilingNotes%"),
            null,
          )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
            while (cursor.moveToNext()) {
              val id = cursor.getLong(idCol)
              if (id == newId) continue
              val old = ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id)
              runCatching { resolver.delete(old, null, null) }
            }
          }
        }
      }
      itemUri
    }.getOrNull()
  }

  private fun writeToMediaStoreImages(
    bytes: ByteArray,
    fileName: String,
    mimeType: String,
  ): Uri? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    return runCatching {
      val resolver = context.contentResolver
      val values =
        ContentValues().apply {
          put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
          put(MediaStore.Images.Media.MIME_TYPE, mimeType)
          put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PilingNotes")
          put(MediaStore.Images.Media.IS_PENDING, 1)
        }
      val itemUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: return@runCatching null
      val wrote =
        runCatching {
          resolver.openOutputStream(itemUri)?.use { out -> out.write(bytes) } ?: error("no stream")
        }.isSuccess
      if (!wrote) {
        runCatching { resolver.delete(itemUri, null, null) }
        return@runCatching null
      }
      values.clear()
      values.put(MediaStore.Images.Media.IS_PENDING, 0)
      resolver.update(itemUri, values, null, null)
      itemUri
    }.getOrNull()
  }

  @Suppress("DEPRECATION")
  private fun writeToLegacyPublicDir(bytes: ByteArray, fileName: String, baseDirType: String): Uri? {
    return runCatching {
      val baseDir = Environment.getExternalStoragePublicDirectory(baseDirType)
      val appDir = File(baseDir, "PilingNotes").apply { mkdirs() }
      val target = File(appDir, fileName)
      FileOutputStream(target).use { it.write(bytes) }
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target)
    }.getOrNull()
  }

  fun writeBytesToSafUri(uri: Uri, bytes: ByteArray) {
    context.contentResolver.openOutputStream(uri)?.use { out -> out.write(bytes) }
      ?: throw IllegalStateException("Unable to open the selected save path")
  }

  fun readBytesFromUri(uri: Uri): ByteArray {
    return context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
      ?: throw IllegalStateException("Unable to read the selected file")
  }

  fun writeTempShareFile(bytes: ByteArray, fileName: String): Uri {
    val file = File(cacheReportsDir(), fileName)
    FileOutputStream(file).use { it.write(bytes) }
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
  }

  fun shareFileUri(uri: Uri, mimeType: String, title: String) {
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    val chooser = Intent.createChooser(intent, title).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    context.startActivity(chooser)
  }

  fun openStoredFile(entity: SavedFileEntity, mimeType: String) {
    val localFile = File(entity.localPath)
    val uri =
      if (localFile.exists()) {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", localFile)
      } else {
        Uri.parse(entity.contentUri)
      }
    val intent =
      Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mimeType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    runCatching { context.startActivity(intent) }
      .onFailure { shareFileUri(uri, mimeType, entity.title) }
  }

  fun shareStoredFile(entity: SavedFileEntity, mimeType: String) {
    val localFile = File(entity.localPath)
    val uri =
      if (localFile.exists()) {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", localFile)
      } else {
        Uri.parse(entity.contentUri)
      }
    shareFileUri(uri, mimeType, entity.title)
  }

  fun deleteInternalFile(localPath: String) {
    runCatching {
      val f = File(localPath)
      if (f.exists()) f.delete()
    }
  }
}
