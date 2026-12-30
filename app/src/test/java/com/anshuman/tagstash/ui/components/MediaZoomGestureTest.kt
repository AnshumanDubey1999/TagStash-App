package com.anshuman.tagstash.ui.components

import androidx.compose.ui.geometry.Offset
import com.anshuman.tagstash.data.utils.ImageDimensions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaZoomGestureTest {

    private val screenWidth = 1080f
    private val screenHeight = 1920f
    private val center = Offset(screenWidth / 2f, screenHeight / 2f)

    @Test
    fun testPinchAccumulatesAcrossMultipleFrames() {
        val dims = ImageDimensions(1080, 1920)
        var scale = 1.0f
        var offset = Offset.Zero

        // Simulate 5 consecutive small pinch frames (~1.15x each -> ~2.01x total)
        repeat(5) {
            val result = calculateTransformUpdate(
                currentScale = scale,
                currentOffset = offset,
                centroid = center,
                pan = Offset.Zero,
                zoom = 1.15f,
                dims = dims,
                screenWidth = screenWidth,
                screenHeight = screenHeight
            )
            scale = result.first
            offset = result.second
        }

        assertTrue("Expected scale to accumulate near 2.01x, was $scale", scale in 1.99f..2.03f)
        assertEquals(Offset.Zero, offset)
    }

    @Test
    fun testPinchZoomsTowardCentroid() {
        val dims = ImageDimensions(1080, 1920)
        // Pinch to the right of screen center
        val centroid = Offset(center.x + 200f, center.y)

        val (newScale, newOffset) = calculateTransformUpdate(
            currentScale = 1.0f,
            currentOffset = Offset.Zero,
            centroid = centroid,
            pan = Offset.Zero,
            zoom = 2.0f,
            dims = dims,
            screenWidth = screenWidth,
            screenHeight = screenHeight
        )

        assertEquals(2.0f, newScale, 0.001f)
        // Point +200 from center shifts -200 to stay anchored under the pinch centroid
        assertEquals(-200f, newOffset.x, 0.01f)
        assertEquals(0f, newOffset.y, 0.01f)
    }

    @Test
    fun testClampedAtMaxScaleDoesNotDrift() {
        val dims = ImageDimensions(1080, 1920)
        val initialOffset = Offset(100f, -150f)
        val offCenterCentroid = Offset(center.x + 250f, center.y + 300f)

        val (newScale, newOffset) = calculateTransformUpdate(
            currentScale = MAX_ZOOM_SCALE,
            currentOffset = initialOffset,
            centroid = offCenterCentroid,
            pan = Offset.Zero,
            zoom = 1.5f,
            dims = dims,
            screenWidth = screenWidth,
            screenHeight = screenHeight
        )

        assertEquals(MAX_ZOOM_SCALE, newScale, 0.001f)
        assertEquals(initialOffset.x, newOffset.x, 0.01f)
        assertEquals(initialOffset.y, newOffset.y, 0.01f)
    }

    @Test
    fun testZoomOutToMinResetsOffsetToZero() {
        val dims = ImageDimensions(1080, 1920)

        val (newScale, newOffset) = calculateTransformUpdate(
            currentScale = 1.5f,
            currentOffset = Offset(200f, 300f),
            centroid = center,
            pan = Offset(50f, 50f),
            zoom = 0.5f,
            dims = dims,
            screenWidth = screenWidth,
            screenHeight = screenHeight
        )

        assertEquals(MIN_ZOOM_SCALE, newScale, 0.001f)
        assertEquals(Offset.Zero, newOffset)
    }

    @Test
    fun testDragWhileZoomedUpdatesAndClampsOffset() {
        val dims = ImageDimensions(1080, 1920)

        val (newScale, newOffset) = calculateTransformUpdate(
            currentScale = 2.0f,
            currentOffset = Offset.Zero,
            centroid = center,
            pan = Offset(300f, -500f),
            zoom = 1.0f,
            dims = dims,
            screenWidth = screenWidth,
            screenHeight = screenHeight
        )

        assertEquals(2.0f, newScale, 0.001f)
        assertEquals(300f, newOffset.x, 0.01f)
        assertEquals(-500f, newOffset.y, 0.01f)

        // Dragging past maxX (540f) and maxY (960f) clamps
        val (_, clamped) = calculateTransformUpdate(
            currentScale = 2.0f,
            currentOffset = newOffset,
            centroid = center,
            pan = Offset(800f, -1200f),
            zoom = 1.0f,
            dims = dims,
            screenWidth = screenWidth,
            screenHeight = screenHeight
        )
        assertEquals(540f, clamped.x, 0.01f)
        assertEquals(-960f, clamped.y, 0.01f)
    }

    @Test
    fun testFallbackToViewportBoundsWhenDimsNullOrInvalid() {
        val (scaleNull, offsetNull) = calculateTransformUpdate(
            currentScale = 2.0f,
            currentOffset = Offset.Zero,
            centroid = center,
            pan = Offset(200f, -300f),
            zoom = 1.0f,
            dims = null,
            screenWidth = screenWidth,
            screenHeight = screenHeight
        )
        assertEquals(2.0f, scaleNull, 0.001f)
        assertEquals(200f, offsetNull.x, 0.01f)
        assertEquals(-300f, offsetNull.y, 0.01f)

        val (scaleInvalid, offsetInvalid) = calculateTransformUpdate(
            currentScale = 2.0f,
            currentOffset = Offset.Zero,
            centroid = center,
            pan = Offset(200f, -300f),
            zoom = 1.0f,
            dims = ImageDimensions(-1, -1),
            screenWidth = screenWidth,
            screenHeight = screenHeight
        )
        assertEquals(2.0f, scaleInvalid, 0.001f)
        assertEquals(200f, offsetInvalid.x, 0.01f)
        assertEquals(-300f, offsetInvalid.y, 0.01f)
    }

    @Test
    fun testResolveBoundaryOnEdgeTap() {
        // Single or empty list always hits ONLY_ITEM
        assertEquals(MediaBoundary.ONLY_ITEM, resolveBoundaryOnEdgeTap(isLeftEdge = true, currentIndex = 0, itemCount = 1))
        assertEquals(MediaBoundary.ONLY_ITEM, resolveBoundaryOnEdgeTap(isLeftEdge = false, currentIndex = 0, itemCount = 1))
        assertEquals(MediaBoundary.ONLY_ITEM, resolveBoundaryOnEdgeTap(isLeftEdge = true, currentIndex = 0, itemCount = 0))

        // Multi-item boundaries
        assertEquals(MediaBoundary.FIRST_ITEM, resolveBoundaryOnEdgeTap(isLeftEdge = true, currentIndex = 0, itemCount = 3))
        assertNull(resolveBoundaryOnEdgeTap(isLeftEdge = false, currentIndex = 0, itemCount = 3))
        assertNull(resolveBoundaryOnEdgeTap(isLeftEdge = true, currentIndex = 1, itemCount = 3))
        assertNull(resolveBoundaryOnEdgeTap(isLeftEdge = false, currentIndex = 1, itemCount = 3))
        assertNull(resolveBoundaryOnEdgeTap(isLeftEdge = true, currentIndex = 2, itemCount = 3))
        assertEquals(MediaBoundary.LAST_ITEM, resolveBoundaryOnEdgeTap(isLeftEdge = false, currentIndex = 2, itemCount = 3))
    }

    @Test
    fun testBoundaryWarningMessages() {
        assertEquals("Already at the first item", boundaryWarningMessage(MediaBoundary.FIRST_ITEM))
        assertEquals("Already at the last item", boundaryWarningMessage(MediaBoundary.LAST_ITEM))
        assertEquals("Only item in this list", boundaryWarningMessage(MediaBoundary.ONLY_ITEM))
    }
}
