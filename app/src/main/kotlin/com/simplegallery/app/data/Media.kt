package com.simplegallery.app.data

import android.net.Uri

/** One photo or video from MediaStore. [uri] is an Images or Video content URI. */
data class Media(
    val id: Long,
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val isVideo: Boolean,
    /** Capture time in epoch millis (date taken, else last modified, else date added). */
    val dateMillis: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val bucketId: Long,
    val bucketName: String,
    val relativePath: String,
    /** For trashed items: when MediaStore deletes it for good, in epoch millis. 0 otherwise. */
    val expiresMillis: Long = 0,
    /** MediaStore's shared favorite flag, also seen by other gallery apps. */
    val isFavorite: Boolean = false,
)

/**
 * A device folder ("bucket") that contains media, or the virtual Favorites album
 * ([bucketId] == [FAVORITES_ID]). [cover] is its newest item.
 */
data class Album(
    val bucketId: Long,
    val name: String,
    val count: Int,
    val cover: Media,
) {
    companion object {
        /** Pseudo bucket id for the Favorites album; never a real MediaStore bucket id. */
        const val FAVORITES_ID = Long.MIN_VALUE
    }
}

/** The items of album [bucketId], including the virtual Favorites album; null means everything. */
fun List<Media>.inAlbum(bucketId: Long?): List<Media> = when (bucketId) {
    null -> this
    Album.FAVORITES_ID -> filter { it.isFavorite }
    else -> filter { it.bucketId == bucketId }
}
