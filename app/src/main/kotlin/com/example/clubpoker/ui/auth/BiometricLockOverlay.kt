package com.example.clubpoker.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.clubpoker.R
import com.example.clubpoker.ui.common.PokerPrimaryButton
import com.example.clubpoker.ui.common.PokerSecondaryButton
import com.example.clubpoker.ui.common.PokerSurfaceCard
import com.example.clubpoker.ui.theme.PokerColors

@Composable
fun BiometricLockBackdrop(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(PokerColors.FeltEdge, PokerColors.DeepBg, Color(0xFF040A08)),
                ),
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    )
}

@Composable
fun BiometricLockOverlay(
    state: BiometricLockState,
    onUnlock: () -> Unit,
    onOpenSettings: () -> Unit,
    onSignOut: () -> Unit,
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        BackHandler(enabled = true) {}

        val isAuthenticating = state.status == BiometricLockStatus.AUTHENTICATING
        val isUnsecured = state.status == BiometricLockStatus.DEVICE_UNSECURED

        Box(
            modifier = Modifier
                .fillMaxSize()
                .semantics { testTagsAsResourceId = true }
                .testTag("biometric_lock_overlay")
                .background(
                    Brush.verticalGradient(
                        listOf(PokerColors.FeltEdge, PokerColors.DeepBg, Color(0xFF040A08)),
                    ),
                )
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                PokerSurfaceCard(
                    accentBorder = true,
                    cornerRadius = 20.dp,
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 26.dp),
                    modifier = Modifier.widthIn(max = 420.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isUnsecured) {
                                        PokerColors.CrimsonFold.copy(alpha = 0.18f)
                                    } else {
                                        PokerColors.Gold.copy(alpha = 0.14f)
                                    },
                                )
                                .border(
                                    width = 1.5.dp,
                                    color = if (isUnsecured) {
                                        PokerColors.CrimsonFold.copy(alpha = 0.65f)
                                    } else {
                                        PokerColors.BorderGold
                                    },
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isUnsecured || state.status == BiometricLockStatus.FAILED) {
                                    Icons.Default.Lock
                                } else {
                                    Icons.Default.Fingerprint
                                },
                                contentDescription = stringResource(R.string.biometric_lock_icon_cd),
                                tint = if (isUnsecured) PokerColors.ErrorTint else PokerColors.Gold,
                                modifier = Modifier.size(32.dp),
                            )
                        }

                        Text(
                            text = if (isUnsecured) {
                                stringResource(R.string.biometric_lock_unsecured_title)
                            } else {
                                stringResource(R.string.biometric_lock_title)
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = PokerColors.TextPrimary,
                            textAlign = TextAlign.Center,
                        )

                        Text(
                            text = when {
                                isUnsecured -> stringResource(R.string.biometric_lock_unsecured_body)
                                isAuthenticating -> stringResource(R.string.biometric_lock_authenticating)
                                else -> stringResource(R.string.biometric_lock_subtitle)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = PokerColors.TextMuted,
                            textAlign = TextAlign.Center,
                        )

                        val errorMessage = state.errorMessage
                        if (!errorMessage.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(PokerColors.CrimsonFold.copy(alpha = 0.18f))
                                    .border(
                                        width = 1.dp,
                                        color = PokerColors.CrimsonFold.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PokerColors.ErrorTint,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("biometric_lock_error"),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        if (isUnsecured) {
                            PokerPrimaryButton(
                                text = stringResource(R.string.biometric_settings_button),
                                onClick = onOpenSettings,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("biometric_settings_btn"),
                            )
                            PokerSecondaryButton(
                                text = stringResource(R.string.biometric_try_again_button),
                                onClick = onUnlock,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("biometric_unlock_btn"),
                            )
                        } else {
                            PokerPrimaryButton(
                                text = if (isAuthenticating) {
                                    stringResource(R.string.biometric_verifying_button)
                                } else {
                                    stringResource(R.string.biometric_unlock_button)
                                },
                                onClick = onUnlock,
                                enabled = !isAuthenticating,
                                loading = isAuthenticating,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("biometric_unlock_btn"),
                            )
                        }

                        PokerSecondaryButton(
                            text = stringResource(R.string.biometric_signout_button),
                            onClick = onSignOut,
                            accentColor = PokerColors.ErrorTint,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("biometric_signout_btn"),
                        )

                        Text(
                            text = "Ace Kicker • Protected Session",
                            fontSize = 11.sp,
                            color = PokerColors.TextMuted.copy(alpha = 0.72f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
