package com.simplegallery.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.crossfade
import com.simplegallery.app.data.ThumbnailFetcher
import com.simplegallery.app.data.ThumbnailKeyer

class GalleryApp : Application(), SingletonImageLoader.Factory {
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(ThumbnailKeyer())
                add(ThumbnailFetcher.Factory())
            }
            .crossfade(true)
            .build()
}
