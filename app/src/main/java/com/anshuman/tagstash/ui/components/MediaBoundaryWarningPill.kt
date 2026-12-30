package com.anshuman.tagstash.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.io.File

internal const val BOUNDARY_WARNING_DURATION_MS = 1500L

internal fun boundaryWarningMessage(boundary: MediaBoundary): String = when (boundary) {
    MediaBoundary.FIRST_ITEM -> "Already at the first item"
    MediaBoundary.LAST_ITEM -> "Already at the last item"
    MediaBoundary.ONLY_ITEM -> "Only item in this list"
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
    var displayedMessage by remember { mutableStateOf("") }
    val boundary = state.currentBoundary
    if (boundary != null) {
        displayedMessage = boundaryWarningMessage(boundary)
    }

    AnimatedVisibility(
        visible = boundary != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = bottomPadding)
    ) {
        Box(
            modifier = Modifier
                .background(
                    color = Color.Black.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(50)
                )
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50)
                )
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Text(
                text = displayedMessage,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
