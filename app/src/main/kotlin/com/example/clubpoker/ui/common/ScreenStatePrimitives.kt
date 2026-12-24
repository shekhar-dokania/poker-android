package com.example.clubpoker.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.clubpoker.ui.theme.PokerColors

/**
 * Canonical 6-state UI model shared across screens for consistent
 * loading, empty, error, offline, disabled, and content rendering.
 */
enum class ScreenStateKind(val testTag: String) {
    LOADING("state_loading"),
    EMPTY("state_empty"),
    ERROR("state_error"),
    OFFLINE("state_offline"),
    DISABLED("state_disabled"),
    CONTENT("state_content"),
}

sealed interface UiScreenState<out T> {
    data object Loading : UiScreenState<Nothing>

    data class Empty(
        val title: String,
        val message: String,
        val ctaLabel: String? = null,
    ) : UiScreenState<Nothing>

    data class Error(
        val title: String = "Something Went Wrong",
        val message: String,
        val retryLabel: String = "Retry",
    ) : UiScreenState<Nothing>

    data class Offline(
        val title: String = "You're Offline",
        val message: String = "Check your internet connection and try again.",
        val retryLabel: String = "Retry",
    ) : UiScreenState<Nothing>

    data class Disabled(
        val title: String,
        val message: String,
        val badgeLabel: String? = null,
        val ctaLabel: String? = null,
    ) : UiScreenState<Nothing>

    data class Content<T>(val data: T) : UiScreenState<T>
}

/**
 * Pure priority resolver for screen state:
 * DISABLED > CONTENT (preserving SWR cached content when available) >
 * LOADING > OFFLINE > ERROR > EMPTY.
 */
fun resolveScreenStateKind(
    isLoading: Boolean,
    isOffline: Boolean,
    isDisabled: Boolean,
    errorMessage: String?,
    hasContent: Boolean,
): ScreenStateKind = when {
    isDisabled -> ScreenStateKind.DISABLED
    hasContent -> ScreenStateKind.CONTENT
    isLoading -> ScreenStateKind.LOADING
    isOffline -> ScreenStateKind.OFFLINE
    !errorMessage.isNullOrBlank() -> ScreenStateKind.ERROR
    else -> ScreenStateKind.EMPTY
}

/**
 * Reusable card for EMPTY, ERROR, OFFLINE, and DISABLED screen states.
 * Guarantees >= 48dp touch targets on action buttons, WCAG 2.2 AA contrast,
 * and canonical `state_*` semantic test tags.
 */
@Composable
fun PokerStateCard(
    kind: ScreenStateKind,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    badgeLabel: String? = null,
    retryLabel: String? = null,
    onRetry: (() -> Unit)? = null,
    ctaLabel: String? = null,
    onCta: (() -> Unit)? = null,
    retryTestTag: String = "state_retry_btn",
    ctaTestTag: String = "state_cta_btn",
) {
    val resolvedIcon = icon ?: when (kind) {
        ScreenStateKind.ERROR -> Icons.Default.ErrorOutline
        ScreenStateKind.OFFLINE -> Icons.Default.CloudOff
        ScreenStateKind.DISABLED -> Icons.Default.Lock
        else -> Icons.Default.Inbox
    }

    val accentColor = when (kind) {
        ScreenStateKind.ERROR -> PokerColors.ErrorTint
        ScreenStateKind.OFFLINE -> PokerColors.SignalFair
        ScreenStateKind.DISABLED -> PokerColors.TextMuted
        else -> PokerColors.Gold
    }

    val borderColor = when (kind) {
        ScreenStateKind.ERROR -> PokerColors.CrimsonFold.copy(alpha = 0.65f)
        ScreenStateKind.OFFLINE -> PokerColors.SignalFair.copy(alpha = 0.45f)
        ScreenStateKind.DISABLED -> PokerColors.SurfaceElevated
        else -> PokerColors.SurfaceElevated
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .testTag(kind.testTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = resolvedIcon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (!badgeLabel.isNullOrBlank()) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentColor,
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = PokerColors.TextPrimary,
                    )
                }
            }

            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = PokerColors.TextMuted,
                textAlign = TextAlign.Start,
            )

            val showRetry = onRetry != null && !retryLabel.isNullOrBlank()
            val showCta = onCta != null && !ctaLabel.isNullOrBlank()
            if (showRetry || showCta) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showRetry) {
                        OutlinedButton(
                            onClick = onRetry,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(retryTestTag),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = retryLabel,
                                color = accentColor,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    if (showCta) {
                        Button(
                            onClick = onCta,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PokerColors.EmeraldAction,
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(ctaTestTag),
                        ) {
                            Text(
                                text = ctaLabel,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Host composable that renders the canonical 6-state UI model cleanly.
 */
@Composable
fun <T> PokerScreenStateHost(
    state: UiScreenState<T>,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    onCta: (() -> Unit)? = null,
    content: @Composable (T) -> Unit,
) {
    when (state) {
        is UiScreenState.Loading -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(vertical = 36.dp)
                    .testTag(ScreenStateKind.LOADING.testTag),
                contentAlignment = Alignment.Center,
            ) {
                DelayedLoadingSpinner(visible = true)
            }
        }

        is UiScreenState.Empty -> {
            PokerStateCard(
                kind = ScreenStateKind.EMPTY,
                title = state.title,
                message = state.message,
                ctaLabel = state.ctaLabel,
                onCta = onCta,
                modifier = modifier,
            )
        }

        is UiScreenState.Error -> {
            PokerStateCard(
                kind = ScreenStateKind.ERROR,
                title = state.title,
                message = state.message,
                retryLabel = state.retryLabel,
                onRetry = onRetry,
                modifier = modifier,
            )
        }

        is UiScreenState.Offline -> {
            PokerStateCard(
                kind = ScreenStateKind.OFFLINE,
                title = state.title,
                message = state.message,
                retryLabel = state.retryLabel,
                onRetry = onRetry,
                modifier = modifier,
            )
        }

        is UiScreenState.Disabled -> {
            PokerStateCard(
                kind = ScreenStateKind.DISABLED,
                title = state.title,
                message = state.message,
                badgeLabel = state.badgeLabel,
                ctaLabel = state.ctaLabel,
                onCta = onCta,
                modifier = modifier,
            )
        }

        is UiScreenState.Content -> {
            Box(modifier = modifier.testTag(ScreenStateKind.CONTENT.testTag)) {
                content(state.data)
            }
        }
    }
}
