package com.anshuman.tagstash.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import com.anshuman.tagstash.data.utils.ImageDimensions
import java.io.File

internal const val MIN_ZOOM_SCALE = 1.0f
internal const val MAX_ZOOM_SCALE = 5.0f
internal const val DOUBLE_TAP_ZOOM_SCALE = 2.0f
private const val LEFT_EDGE_RATIO = 0.3f
private const val RIGHT_EDGE_RATIO = 0.7f

enum class MediaBoundary {
    FIRST_ITEM,
    LAST_ITEM,
    ONLY_ITEM
}

internal fun resolveBoundaryOnEdgeTap(
    isLeftEdge: Boolean,
    currentIndex: Int,
    itemCount: Int
): MediaBoundary? = when {
    itemCount <= 1 -> MediaBoundary.ONLY_ITEM
    isLeftEdge && currentIndex <= 0 -> MediaBoundary.FIRST_ITEM
    !isLeftEdge && currentIndex >= itemCount - 1 -> MediaBoundary.LAST_ITEM
    else -> null
}

private class TransformSnapshot(
    var scale: Float,
    var offset: Offset,
    var dims: ImageDimensions?,
    var currentIndex: Int,
    var siblingMedia: List<File>,
    var onScaleChange: (Float) -> Unit,
    var onOffsetChange: (Offset) -> Unit,
    var onToggleOverlays: () -> Unit,
    var onNavigateToMedia: (File) -> Unit,
    var onBoundaryHit: (MediaBoundary) -> Unit
)

/**
 * Computes the next scale and clamped offset for a transform gesture frame,
 * anchoring zoom around [centroid] and using the clamped scale delta so the
 * content does not drift when hitting [MIN_ZOOM_SCALE] or [MAX_ZOOM_SCALE].
 *
 * When [dims] is null or invalid (<= 0), falls back to viewport bounds so
 * panning still works for videos or formats whose bounds could not be decoded.
 */
internal fun calculateTransformUpdate(
    currentScale: Float,
    currentOffset: Offset,
    centroid: Offset,
    pan: Offset,
    zoom: Float,
    dims: ImageDimensions?,
    screenWidth: Float,
    screenHeight: Float
): Pair<Float, Offset> {
    if (screenWidth <= 0f || screenHeight <= 0f) {
        return currentScale.coerceIn(MIN_ZOOM_SCALE, MAX_ZOOM_SCALE) to Offset.Zero
    }

    val safeCurrentScale = currentScale.coerceIn(MIN_ZOOM_SCALE, MAX_ZOOM_SCALE)
    val newScale = (safeCurrentScale * zoom).coerceIn(MIN_ZOOM_SCALE, MAX_ZOOM_SCALE)
    if (newScale <= MIN_ZOOM_SCALE) {
        return MIN_ZOOM_SCALE to Offset.Zero
    }

    val zoomChange = newScale / safeCurrentScale
    val center = Offset(screenWidth / 2f, screenHeight / 2f)
    val rawOffset = currentOffset + pan + (centroid - center - currentOffset) * (1f - zoomChange)
    val effectiveDims = dims?.takeIf { it.width > 0 && it.height > 0 }
        ?: ImageDimensions(screenWidth.toInt(), screenHeight.toInt())

    val clampedOffset = clampOffset(rawOffset, newScale, effectiveDims, screenWidth, screenHeight)
    return newScale to clampedOffset
}

/**
 * Shared tap, double-tap, pinch-to-zoom, and drag-to-pan modifier for both
 * image and video viewers. Uses a synchronously updated snapshot so
 * `pointerInput` never restarts mid-gesture and never reads stale state.
 */
internal fun Modifier.mediaViewerGestures(
    file: File,
    scale: Float,
    offset: Offset,
    dims: ImageDimensions?,
    screenWidthPx: Float,
    screenHeightPx: Float,
    currentIndex: Int,
    siblingMedia: List<File>,
    onScaleChange: (Float) -> Unit,
    onOffsetChange: (Offset) -> Unit,
    onToggleOverlays: () -> Unit,
    onNavigateToMedia: (File) -> Unit,
    onBoundaryHit: (MediaBoundary) -> Unit = {}
): Modifier = composed {
    val snapshot = remember(file) {
        TransformSnapshot(
            scale = scale,
            offset = offset,
            dims = dims,
            currentIndex = currentIndex,
            siblingMedia = siblingMedia,
            onScaleChange = onScaleChange,
            onOffsetChange = onOffsetChange,
            onToggleOverlays = onToggleOverlays,
            onNavigateToMedia = onNavigateToMedia,
            onBoundaryHit = onBoundaryHit
        )
    }

    SideEffect {
        snapshot.scale = scale
        snapshot.offset = offset
        snapshot.dims = dims
        snapshot.currentIndex = currentIndex
        snapshot.siblingMedia = siblingMedia
        snapshot.onScaleChange = onScaleChange
        snapshot.onOffsetChange = onOffsetChange
        snapshot.onToggleOverlays = onToggleOverlays
        snapshot.onNavigateToMedia = onNavigateToMedia
        snapshot.onBoundaryHit = onBoundaryHit
    }

    this
        .pointerInput(file, screenWidthPx, screenHeightPx) {
            detectTapGestures(
                onTap = { position ->
                    if (snapshot.scale == MIN_ZOOM_SCALE) {
                        handleSingleTap(position.x, screenWidthPx, snapshot)
                    }
                },
                onDoubleTap = { position ->
                    if (snapshot.scale == MIN_ZOOM_SCALE) {
                        val isCenter = position.x in (screenWidthPx * LEFT_EDGE_RATIO)..(screenWidthPx * RIGHT_EDGE_RATIO)
                        if (isCenter) {
                            snapshot.scale = DOUBLE_TAP_ZOOM_SCALE
                            snapshot.onScaleChange(DOUBLE_TAP_ZOOM_SCALE)
                        }
                    } else {
                        snapshot.scale = MIN_ZOOM_SCALE
                        snapshot.offset = Offset.Zero
                        snapshot.onScaleChange(MIN_ZOOM_SCALE)
                        snapshot.onOffsetChange(Offset.Zero)
                    }
                }
            )
        }
        .pointerInput(file, screenWidthPx, screenHeightPx) {
            detectTransformGestures { centroid, pan, zoom, _ ->
                val (newScale, newOffset) = calculateTransformUpdate(
                    currentScale = snapshot.scale,
                    currentOffset = snapshot.offset,
                    centroid = centroid,
                    pan = pan,
                    zoom = zoom,
                    dims = snapshot.dims,
                    screenWidth = screenWidthPx,
                    screenHeight = screenHeightPx
                )
                snapshot.scale = newScale
                snapshot.offset = newOffset
                snapshot.onScaleChange(newScale)
                snapshot.onOffsetChange(newOffset)
            }
        }
}

private fun handleSingleTap(tapX: Float, screenWidthPx: Float, snapshot: TransformSnapshot) {
    val isLeftEdge = tapX < screenWidthPx * LEFT_EDGE_RATIO
    val isRightEdge = tapX > screenWidthPx * RIGHT_EDGE_RATIO
    if (!isLeftEdge && !isRightEdge) {
        snapshot.onToggleOverlays()
        return
    }

    val boundary = resolveBoundaryOnEdgeTap(
        isLeftEdge = isLeftEdge,
        currentIndex = snapshot.currentIndex,
        itemCount = snapshot.siblingMedia.size
    )
    if (boundary != null) {
        snapshot.onBoundaryHit(boundary)
    } else {
        val targetIndex = if (isLeftEdge) snapshot.currentIndex - 1 else snapshot.currentIndex + 1
        snapshot.onNavigateToMedia(snapshot.siblingMedia[targetIndex])
    }
}
