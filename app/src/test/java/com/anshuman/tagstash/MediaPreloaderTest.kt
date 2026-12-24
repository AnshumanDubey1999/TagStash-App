package com.anshuman.tagstash

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import coil.size.Precision
import coil.size.Size
import kotlinx.coroutines.runBlocking
import com.anshuman.tagstash.data.utils.ImageDimensions
import com.anshuman.tagstash.data.utils.buildMediaCacheKey
import com.anshuman.tagstash.data.utils.buildMediaImageRequest
import com.anshuman.tagstash.data.utils.computePreloadIndices
import com.anshuman.tagstash.data.utils.pruneDimensionCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MediaPreloaderTest {

    @Test
    fun testComputePreloadIndices() {
        // Start of list (size 10)
        assertEquals(listOf(1, 2), computePreloadIndices(0, 10))

        // Middle of list (size 10): 1st next, 1st prev, 2nd next
        assertEquals(listOf(6, 4, 7), computePreloadIndices(5, 10))

        // Near end of list (size 10)
        assertEquals(listOf(9, 7), computePreloadIndices(8, 10))

        // End of list (size 10)
        assertEquals(listOf(8), computePreloadIndices(9, 10))

        // Single item list (size 1)
        assertEquals(emptyList<Int>(), computePreloadIndices(0, 1))

        // Empty list (size 0)
        assertEquals(emptyList<Int>(), computePreloadIndices(0, 0))
    }

    @Test
    fun testPruneDimensionCacheRetainsOnlyActiveAndTargets() {
        val f0 = File("/tmp/0.jpg")
        val f1 = File("/tmp/1.jpg")
        val f2 = File("/tmp/2.jpg")
        val f3 = File("/tmp/3.jpg")
        val f4 = File("/tmp/4.jpg")
        val stale = File("/tmp/stale.jpg")
        val siblings = listOf(f0, f1, f2, f3, f4)
        val dims = ImageDimensions(100, 100)

        val cache = mutableMapOf(
            f0 to dims,
            f1 to dims,
            f2 to dims,
            f3 to dims,
            f4 to dims,
            stale to dims
        )

        val targets = computePreloadIndices(currentIndex = 2, size = siblings.size) // [3, 1, 4]
        pruneDimensionCache(cache, activeFile = f2, siblingMedia = siblings, targetIndices = targets)

        assertEquals(setOf(f1, f2, f3, f4), cache.keys)
        assertFalse(cache.containsKey(f0))
        assertFalse(cache.containsKey(stale))
    }

    @Test
    fun testBuildMediaImageRequestParityAndAvifConfig() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val jpg = File("/tmp/photo.jpg")
        val avif = File("/tmp/photo.avif")

        val activeJpg = buildMediaImageRequest(context, jpg, viewportWidthPx = 1080, viewportHeightPx = 1920)
        val preloadJpg = buildMediaImageRequest(context, jpg, viewportWidthPx = 1080, viewportHeightPx = 1920)
        assertEquals(activeJpg.memoryCacheKey, preloadJpg.memoryCacheKey)
        assertEquals(buildMediaCacheKey(jpg), activeJpg.memoryCacheKey?.key)
        assertEquals(activeJpg.allowHardware, preloadJpg.allowHardware)
        assertTrue(activeJpg.allowHardware)
        assertEquals(Precision.EXACT, activeJpg.precision)
        assertEquals(Size(1080, 1920), runBlocking { activeJpg.sizeResolver.size() })

        val activeAvif = buildMediaImageRequest(context, avif, viewportWidthPx = 1080, viewportHeightPx = 1920)
        val preloadAvif = buildMediaImageRequest(context, avif, viewportWidthPx = 1080, viewportHeightPx = 1920)
        assertEquals(activeAvif.memoryCacheKey, preloadAvif.memoryCacheKey)
        assertEquals(activeAvif.allowHardware, preloadAvif.allowHardware)
        assertFalse(activeAvif.allowHardware)
        assertEquals(Precision.INEXACT, activeAvif.precision)
        assertEquals(Precision.INEXACT, preloadAvif.precision)
    }

    @Test
    fun testBuildMediaImageRequestWithoutViewportDoesNotForceZeroSize() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val jpg = File("/tmp/photo.jpg")

        val request = buildMediaImageRequest(context, jpg, viewportWidthPx = 0, viewportHeightPx = 0)
        assertEquals(buildMediaCacheKey(jpg), request.memoryCacheKey?.key)
        assertTrue(request.allowHardware)
    }
}
