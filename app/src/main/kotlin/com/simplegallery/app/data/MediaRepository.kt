package com.simplegallery.app.data

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.BaseColumns
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import android.provider.MediaStore.MediaColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

/** Reads photos and videos straight from MediaStore. Nothing is copied or cached on disk. */
class MediaRepository(context: Context) {

    private val resolver = context.applicationContext.contentResolver

    /**
     * Every photo and video, newest first. With [trashed] false (the default) trashed and
     * pending items are excluded; with [trashed] true only items in the trash are returned,
     * each with its [Media.expiresMillis].
     */
    suspend fun loadAll(trashed: Boolean = false): List<Media> = withContext(Dispatchers.IO) {
        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val projection = arrayOf(
            BaseColumns._ID,
            MediaColumns.DISPLAY_NAME,
            MediaColumns.MIME_TYPE,
            FileColumns.MEDIA_TYPE,
            MediaColumns.DATE_TAKEN,
            MediaColumns.DATE_MODIFIED,
            MediaColumns.DATE_ADDED,
            MediaColumns.SIZE,
            MediaColumns.WIDTH,
            MediaColumns.HEIGHT,
            MediaColumns.DURATION,
            MediaColumns.BUCKET_ID,
            MediaColumns.BUCKET_DISPLAY_NAME,
            MediaColumns.RELATIVE_PATH,
            MediaColumns.DATE_EXPIRES,
            MediaColumns.IS_FAVORITE,
        )
        val selection = "${FileColumns.MEDIA_TYPE} IN " +
            "(${FileColumns.MEDIA_TYPE_IMAGE}, ${FileColumns.MEDIA_TYPE_VIDEO})"

        val imagesUri = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val videoUri = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val result = ArrayList<Media>()

        val args = Bundle().apply {
            putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
            if (trashed) putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
        }
        resolver.query(collection, projection, args, null)?.use { c ->
            val idCol = c.getColumnIndexOrThrow(BaseColumns._ID)
            val nameCol = c.getColumnIndexOrThrow(MediaColumns.DISPLAY_NAME)
            val mimeCol = c.getColumnIndexOrThrow(MediaColumns.MIME_TYPE)
            val typeCol = c.getColumnIndexOrThrow(FileColumns.MEDIA_TYPE)
            val takenCol = c.getColumnIndexOrThrow(MediaColumns.DATE_TAKEN)
            val modifiedCol = c.getColumnIndexOrThrow(MediaColumns.DATE_MODIFIED)
            val addedCol = c.getColumnIndexOrThrow(MediaColumns.DATE_ADDED)
            val sizeCol = c.getColumnIndexOrThrow(MediaColumns.SIZE)
            val widthCol = c.getColumnIndexOrThrow(MediaColumns.WIDTH)
            val heightCol = c.getColumnIndexOrThrow(MediaColumns.HEIGHT)
            val durationCol = c.getColumnIndexOrThrow(MediaColumns.DURATION)
            val bucketIdCol = c.getColumnIndexOrThrow(MediaColumns.BUCKET_ID)
            val bucketNameCol = c.getColumnIndexOrThrow(MediaColumns.BUCKET_DISPLAY_NAME)
            val pathCol = c.getColumnIndexOrThrow(MediaColumns.RELATIVE_PATH)
            val expiresCol = c.getColumnIndexOrThrow(MediaColumns.DATE_EXPIRES)
            val favoriteCol = c.getColumnIndexOrThrow(MediaColumns.IS_FAVORITE)

            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val isVideo = c.getInt(typeCol) == FileColumns.MEDIA_TYPE_VIDEO
                val taken = c.getLong(takenCol)
                val modifiedSec = c.getLong(modifiedCol)
                val addedSec = c.getLong(addedCol)
                val date = when {
                    taken > 0 -> taken
                    modifiedSec > 0 -> modifiedSec * 1000
                    else -> addedSec * 1000
                }
                result += Media(
                    id = id,
                    uri = ContentUris.withAppendedId(if (isVideo) videoUri else imagesUri, id),
                    name = c.getString(nameCol).orEmpty(),
                    mimeType = c.getString(mimeCol).orEmpty(),
                    isVideo = isVideo,
                    dateMillis = date,
                    sizeBytes = c.getLong(sizeCol),
                    width = c.getInt(widthCol),
                    height = c.getInt(heightCol),
                    durationMs = c.getLong(durationCol),
                    bucketId = c.getLong(bucketIdCol),
                    bucketName = c.getString(bucketNameCol) ?: "Unknown",
                    relativePath = c.getString(pathCol).orEmpty(),
                    expiresMillis = if (trashed) c.getLong(expiresCol) * 1000 else 0,
                    isFavorite = c.getInt(favoriteCol) == 1,
                )
            }
        }
        result.sortWith(compareByDescending<Media> { it.dateMillis }.thenByDescending { it.id })
        result
    }

    /** Emits whenever anything in MediaStore changes (photos taken, files deleted, ...). */
    fun changes(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        resolver.registerContentObserver(Uri.parse("content://media"), true, observer)
        awaitClose { resolver.unregisterContentObserver(observer) }
    }

    companion object {
        /**
         * Groups media into folder albums, newest album first, with "Camera" pinned to the top.
         * A Favorites album leads the list whenever anything is marked as a favorite.
         */
        fun buildAlbums(media: List<Media>): List<Album> {
            val favorites = media.filter { it.isFavorite }
            val favoritesAlbum = favorites.firstOrNull()?.let { Album(Album.FAVORITES_ID, "Favorites", favorites.size, it) }
            return listOfNotNull(favoritesAlbum) + folderAlbums(media)
        }

        private fun folderAlbums(media: List<Media>): List<Album> =
            media.groupBy { it.bucketId }
                .map { (bucketId, items) ->
                    Album(bucketId, items.first().bucketName, items.size, items.first())
                }
                .sortedWith(
                    compareByDescending<Album> { it.name.equals("Camera", ignoreCase = true) }
                        .thenByDescending { it.cover.dateMillis },
                )
    }
}
