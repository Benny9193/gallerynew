package com.simplegallery.app.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Copies picked files (from Google Photos, Google Drive, OneDrive or any other document
 * provider) into MediaStore so they show up in the gallery as the "Imported" album.
 *
 * The app only needs permission to read other apps' media: creating its own entries under
 * Pictures/ and Movies/ is always allowed on Android 10+.
 */
class Importer(context: Context) {

    private val resolver = context.applicationContext.contentResolver
    private var counter = 1

    /** Returns how many of [sources] were copied. Failures are logged and skipped. */
    suspend fun import(sources: List<Uri>): Int = withContext(Dispatchers.IO) {
        sources.count { source ->
            try {
                copyOne(source)
                true
            } catch (e: Exception) {
                Log.w(TAG, "Import failed for $source", e)
                false
            }
        }
    }

    private fun copyOne(source: Uri) {
        val mime = resolver.getType(source) ?: "image/jpeg"
        val isVideo = mime.startsWith("video/")
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: if (isVideo) "mp4" else "jpg"
        // The system photo picker reports bare ids ("1000000049.jpg") as names; give those a readable one.
        val name = displayName(source)?.takeUnless { it.substringBeforeLast('.').all(Char::isDigit) }
            ?: "${if (isVideo) "VID" else "IMG"}_${STAMP.format(java.time.LocalDateTime.now())}_${counter++}.$extension"

        val collection = if (isVideo) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        // Photos and videos share one folder so they form a single "Imported" album
        // (MediaStore accepts videos under Pictures/).
        val folder = Environment.DIRECTORY_PICTURES
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "$folder/$ALBUM")
            // Hidden from other apps until the copy finishes.
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val target = resolver.insert(collection, values) ?: error("MediaStore refused the insert")
        try {
            resolver.openInputStream(source).use { input ->
                resolver.openOutputStream(target).use { output ->
                    requireNotNull(input) { "Cannot open source" }.copyTo(requireNotNull(output) { "Cannot open target" })
                }
            }
            // Publishing triggers a scan, which reads the capture date from EXIF/video metadata.
            resolver.update(target, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            resolver.delete(target, null, null)
            throw e
        }
    }

    private fun displayName(uri: Uri): String? =
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.takeIf { it.isNotBlank() } else null
        }

    companion object {
        /** Folder name, and so album name, that imported files land in. */
        const val ALBUM = "Imported"
        private const val TAG = "Importer"
        private val STAMP = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")
    }
}
