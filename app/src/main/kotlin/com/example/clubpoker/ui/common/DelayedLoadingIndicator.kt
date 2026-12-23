package com.example.clubpoker.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.delay

/**
 * Delays showing a blocking cold-load spinner so fast network responses
 * render directly without flashing a progress indicator.
 */
@Composable
fun DelayedLoadingSpinner(
    visible: Boolean,
    modifier: Modifier = Modifier,
    delayMs: Long = 180L,
) {
    var delayElapsed by remember { mutableStateOf(false) }

    LaunchedEffect(visible, delayMs) {
        if (visible) {
            delayElapsed = false
            if (delayMs > 0L) {
                delay(delayMs)
            }
            delayElapsed = true
        } else {
            delayElapsed = false
        }
    }

    AnimatedVisibility(
        visible = visible && delayElapsed,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        CircularProgressIndicator(color = PokerColors.Gold)
    }
}
