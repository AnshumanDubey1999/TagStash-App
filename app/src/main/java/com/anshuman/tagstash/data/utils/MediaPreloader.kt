package com.anshuman.tagstash.data.utils

import android.content.Context
import android.util.Log
import coil.ImageLoader
import coil.request.ImageRequest
import coil.size.Precision
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "MediaPreloader"

/**
 * Returns valid sibling indices to preload in priority order:
 * 1st next, 1st previous, 2nd next.
 */
fun computePreloadIndices(currentIndex: Int, size: Int): List<Int> {
    if (size <= 0) return emptyList()
    return listOf(
        currentIndex + 1,
        currentIndex - 1,
        currentIndex + 2
    ).filter { it in 0 until size }
}

/**
 * Builds a deterministic Coil memory cache key that changes if the file is replaced/modified.
 */
fun buildMediaCacheKey(file: File): String = "${file.absolutePath}:${file.lastModified()}"

/**
 * Shared ImageRequest builder used by both active rendering and preloading so
 * cache keys, size, precision, and hardware-bitmap flags match identically.
 */
fun buildMediaImageRequest(
    context: Context,
    file: File,
    viewportWidthPx: Int,
    viewportHeightPx: Int
): ImageRequest {
    val isAvif = file.extension.equals("avif", ignoreCase = true)
    return ImageRequest.Builder(context)
        .data(file)
        .memoryCacheKey(buildMediaCacheKey(file))
        .allowHardware(!isAvif)
        .apply {
            if (viewportWidthPx > 0 && viewportHeightPx > 0) {
                size(viewportWidthPx, viewportHeightPx)
                precision(if (isAvif) Precision.INEXACT else Precision.EXACT)
            }
        }
        .build()
}

/**
 * Removes dimension cache entries outside the active file and preloaded siblings.
 */
fun pruneDimensionCache(
    cache: MutableMap<File, ImageDimensions>,
    activeFile: File,
    siblingMedia: List<File>,
    targetIndices: List<Int>
) {
    val keep = targetIndices
        .mapNotNull { idx -> siblingMedia.getOrNull(idx) }
        .toMutableSet()
    keep.add(activeFile)

    val iterator = cache.iterator()
    while (iterator.hasNext()) {
        if (iterator.next().key !in keep) {
            iterator.remove()
        }
    }
}

/**
 * Sequentially preloads adjacent image siblings into Coil's memory cache and populates
 * [dimensionCache]. Cancels cooperatively when the caller navigates away.
 */
suspend fun preloadAdjacentImages(
    context: Context,
    imageLoader: ImageLoader,
    activeFile: File,
    siblingMedia: List<File>,
    currentIndex: Int,
    viewportWidthPx: Int,
    viewportHeightPx: Int,
    dimensionCache: MutableMap<File, ImageDimensions>
) {
    if (viewportWidthPx <= 0 || viewportHeightPx <= 0) return

    val targetIndices = computePreloadIndices(currentIndex, siblingMedia.size)
    for (idx in targetIndices) {
        val targetFile = siblingMedia[idx]
        if (!isImage(targetFile.name)) continue
        try {
            val request = buildMediaImageRequest(
                context = context,
                file = targetFile,
                viewportWidthPx = viewportWidthPx,
                viewportHeightPx = viewportHeightPx
            )
            imageLoader.execute(request)

            if (!dimensionCache.containsKey(targetFile)) {
                val dims = withContext(Dispatchers.IO) { getImageDimensions(targetFile) }
                dimensionCache[targetFile] = dims
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to preload ${targetFile.name}", e)
        }
    }

    pruneDimensionCache(
        cache = dimensionCache,
        activeFile = activeFile,
        siblingMedia = siblingMedia,
        targetIndices = targetIndices
    )
}
