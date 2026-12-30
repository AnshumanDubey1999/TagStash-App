package com.anshuman.tagstash.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LastPage
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.io.File

internal const val BOUNDARY_WARNING_DURATION_MS = 1500L
private val EDGE_GLOW_WIDTH = 72.dp
private const val CARD_SURFACE_ALPHA = 0.92f
private const val CARD_BORDER_ALPHA = 0.45f
private const val EDGE_GLOW_ALPHA = 0.45f

internal fun boundaryWarningMessage(boundary: MediaBoundary): String = when (boundary) {
    MediaBoundary.FIRST_ITEM -> "Already at the first item"
    MediaBoundary.LAST_ITEM -> "Already at the last item"
    MediaBoundary.ONLY_ITEM -> "Only item in this list"
}

private fun boundaryWarningIcon(boundary: MediaBoundary): ImageVector = when (boundary) {
    MediaBoundary.FIRST_ITEM -> Icons.Default.FirstPage
    MediaBoundary.LAST_ITEM -> Icons.AutoMirrored.Filled.LastPage
    MediaBoundary.ONLY_ITEM -> Icons.Default.Info
}

@Stable
internal class BoundaryWarningState {
    var currentBoundary by mutableStateOf<MediaBoundary?>(null)
        private set
    internal var triggerCount by mutableIntStateOf(0)
        private set

    fun show(boundary: MediaBoundary) {
        currentBoundary = boundary
        triggerCount++
    }

    fun clear() {
        currentBoundary = null
    }
}

@Composable
internal fun rememberBoundaryWarningState(activeFile: File): BoundaryWarningState {
    val state = remember { BoundaryWarningState() }

    LaunchedEffect(activeFile) {
        state.clear()
    }

    LaunchedEffect(state.triggerCount) {
        if (state.currentBoundary != null) {
            delay(BOUNDARY_WARNING_DURATION_MS)
            state.clear()
        }
    }

    return state
}

@Composable
internal fun MediaBoundaryWarningPill(
    state: BoundaryWarningState,
    showBottomControls: Boolean,
    modifier: Modifier = Modifier
) {
    val bottomPadding = if (showBottomControls) 132.dp else 32.dp
    var displayedBoundary by remember { mutableStateOf(MediaBoundary.FIRST_ITEM) }
    val activeBoundary = state.currentBoundary
    if (activeBoundary != null) {
        displayedBoundary = activeBoundary
    }
    val visible = activeBoundary != null
    val cardShape = RoundedCornerShape(14.dp)
    val glowColor = MaterialTheme.colorScheme.primary.copy(alpha = EDGE_GLOW_ALPHA)

    Box(modifier = modifier.fillMaxSize()) {
        val showLeftGlow = visible && (displayedBoundary == MediaBoundary.FIRST_ITEM || displayedBoundary == MediaBoundary.ONLY_ITEM)
        val showRightGlow = visible && (displayedBoundary == MediaBoundary.LAST_ITEM || displayedBoundary == MediaBoundary.ONLY_ITEM)

        AnimatedVisibility(
            visible = showLeftGlow,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            Box(
                modifier = Modifier
                    .width(EDGE_GLOW_WIDTH)
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(glowColor, Color.Transparent)
                        )
                    )
            )
        }

        AnimatedVisibility(
            visible = showRightGlow,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Box(
                modifier = Modifier
                    .width(EDGE_GLOW_WIDTH)
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, glowColor)
                        )
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = bottomPadding)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .shadow(elevation = 8.dp, shape = cardShape)
                    .background(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = CARD_SURFACE_ALPHA),
                        shape = cardShape
                    )
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = CARD_BORDER_ALPHA),
                        shape = cardShape
                    )
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = boundaryWarningIcon(displayedBoundary),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = boundaryWarningMessage(displayedBoundary),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
