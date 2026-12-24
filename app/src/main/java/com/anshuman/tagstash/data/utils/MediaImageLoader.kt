package com.anshuman.tagstash.data.utils

import android.content.Context
import android.os.Build
import coil.ImageLoader
import coil.decode.ImageDecoderDecoder

object MediaImageLoader {

    @Volatile
    private var instance: ImageLoader? = null

    fun getInstance(context: Context): ImageLoader {
        return instance ?: synchronized(this) {
            instance ?: buildImageLoader(context.applicationContext).also { instance = it }
        }
    }

    private fun buildImageLoader(appContext: Context): ImageLoader {
        return ImageLoader.Builder(appContext)
            .components {
                // Register AvifCoderDecoder before ImageDecoderDecoder so high-res AVIF files
                // are handled by the dav1d NDK decoder instead of the platform decoder.
                add(AvifCoderDecoder.Factory())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                }
            }
            .build()
    }
}
