package com.simplegallery.app.data

import android.net.Uri
import android.util.Size
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.request.Options
import coil3.size.pxOrElse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Coil model for a grid thumbnail. Loads through [android.content.ContentResolver.loadThumbnail],
 * which reuses the system's cached thumbnails and handles videos too, so grids stay fast
 * without decoding full-size originals.
 */
data class Thumbnail(val uri: Uri)

class ThumbnailKeyer : Keyer<Thumbnail> {
    override fun key(data: Thumbnail, options: Options): String = "thumb:${data.uri}"
}

class ThumbnailFetcher(
    private val data: Thumbnail,
    private val options: Options,
) : Fetcher {

    override suspend fun fetch(): FetchResult {
        val edge = maxOf(
            options.size.width.pxOrElse { DEFAULT_EDGE },
            options.size.height.pxOrElse { DEFAULT_EDGE },
        ).coerceIn(MIN_EDGE, MAX_EDGE)

        val bitmap = withContext(Dispatchers.IO) {
            options.context.contentResolver.loadThumbnail(data.uri, Size(edge, edge), null)
        }
        return ImageFetchResult(
            image = bitmap.asImage(),
            isSampled = true,
            dataSource = DataSource.DISK,
        )
    }

    class Factory : Fetcher.Factory<Thumbnail> {
        override fun create(data: Thumbnail, options: Options, imageLoader: ImageLoader): Fetcher =
            ThumbnailFetcher(data, options)
    }

    private companion object {
        const val DEFAULT_EDGE = 320
        const val MIN_EDGE = 96
        const val MAX_EDGE = 640
    }
}
