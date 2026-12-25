package com.example.clubpoker.ui.table

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.ui.draw.rotate
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.clubpoker.ui.common.PokerHairlineDivider
import com.example.clubpoker.ui.common.PokerPillTone
import com.example.clubpoker.ui.common.PokerSheetDragHandle
import com.example.clubpoker.ui.common.PokerStatusPill
import com.example.clubpoker.ui.common.pokerOutlinedTextFieldColors
import com.example.clubpoker.ui.common.tabularNumbers
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Floating bottom-edge thumb-zone chat entry point:
 * - Tap opens the compact one-handed chat sheet.
 * - Long-press or swipe up toggles the zero-modal quick-reaction bar.
 * - Horizontal drag past center snaps between bottom-right and bottom-left.
 * - Displays unread badge and auto-fading incoming text preview pill (unless muted).
 */
@Composable
internal fun FloatingChatOverlay(
    bottomPadding: Dp,
    onLeft: Boolean,
    unreadCount: Int,
    chatMuted: Boolean,
    previewMessage: ChatFeedItem?,
    chatOpen: Boolean,
    hapticsEnabled: Boolean,
    showQuickGreet: Boolean = false,
    onSnapSide: (Boolean) -> Unit,
    onOpenChat: () -> Unit,
    onDismissPreview: () -> Unit,
    onSendReaction: (PresetReaction) -> Unit,
    onSendQuickGreet: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var quickReactExpanded by remember { mutableStateOf(false) }
    var rawDragOffsetX by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    val latestOnLeft by rememberUpdatedState(onLeft)
    val latestQuickExpanded by rememberUpdatedState(quickReactExpanded)
    val latestHaptics by rememberUpdatedState(hapticsEnabled)

    LaunchedEffect(chatOpen) {
        if (chatOpen) {
            quickReactExpanded = false
        }
    }

    val animatedDragX by animateFloatAsState(
        targetValue = if (isDragging) rawDragOffsetX else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 520f),
        label = "chatFabSnapOffset",
    )

    val fabSizeDp = 46.dp
    val edgePaddingDp = 12.dp
    val swipeUpPx = with(density) { 28.dp.toPx() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .zIndex(45f),
    ) {
        val maxContainerWidthPx = with(density) { maxWidth.toPx() }
        val maxHorizontalTravelPx = with(density) {
            (maxWidth - fabSizeDp - edgePaddingDp * 2).coerceAtLeast(120.dp).toPx()
        }
        val snapThresholdPx = maxOf(with(density) { 80.dp.toPx() }, maxHorizontalTravelPx * 0.45f)

        // Tap-outside backdrop ONLY when the quick-reaction bar is expanded so felt touches pass through otherwise.
        if (quickReactExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { quickReactExpanded = false }
                    },
            )
        }

        Column(
            modifier = Modifier
                .align(if (onLeft) Alignment.BottomStart else Alignment.BottomEnd)
                .padding(start = edgePaddingDp, end = edgePaddingDp, bottom = bottomPadding),
            horizontalAlignment = if (onLeft) Alignment.Start else Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // 1. Zero-Modal 1-Thumb Quick-Reaction Tray
            AnimatedVisibility(
                visible = quickReactExpanded,
                enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.88f, animationSpec = tween(160)) + expandVertically(expandFrom = Alignment.Bottom),
                exit = fadeOut(tween(110)) + scaleOut(targetScale = 0.90f, animationSpec = tween(110)) + shrinkVertically(shrinkTowards = Alignment.Bottom),
            ) {
                QuickReactionBar(
                    hapticsEnabled = hapticsEnabled,
                    onSelect = { reaction ->
                        onSendReaction(reaction)
                        quickReactExpanded = false
                    },
                )
            }

            // 2. Bottom Row: Floating Preview Pill + Chat FAB
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val showPreview = previewMessage != null && !chatMuted && !chatOpen && !quickReactExpanded
                val showGreetChip = showQuickGreet && !showPreview && !chatOpen && !quickReactExpanded

                if (!onLeft) {
                    AnimatedVisibility(
                        visible = showGreetChip,
                        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = tween(180)),
                        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.94f, animationSpec = tween(150)),
                    ) {
                        QuickGreetChip(
                            onClick = {
                                if (hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSendQuickGreet()
                            },
                        )
                    }
                    AnimatedVisibility(
                        visible = showPreview,
                        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = tween(180)),
                        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.94f, animationSpec = tween(150)),
                    ) {
                        if (previewMessage != null) {
                            ChatPreviewPill(
                                message = previewMessage,
                                onTap = {
                                    onDismissPreview()
                                    onOpenChat()
                                },
                                onDismiss = onDismissPreview,
                            )
                        }
                    }
                }

                // Floating Chat FAB with Tap / Long-Press / Swipe-Up / Horizontal Snap-Drag
                val badgeScale by animateFloatAsState(
                    targetValue = if (unreadCount > 0 && !chatMuted) 1f else 0f,
                    animationSpec = spring(dampingRatio = 0.62f, stiffness = 480f),
                    label = "chatUnreadBadgeScale",
                )

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = if (isDragging) rawDragOffsetX.roundToInt() else animatedDragX.roundToInt(),
                                y = 0,
                            )
                        }
                        .pointerInput(maxContainerWidthPx) {
                            val touchSlop = viewConfiguration.touchSlop
                            val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val pointerId = down.id
                                var totalDx = 0f
                                var totalDy = 0f
                                var longPressTriggered = false
                                var gestureMode = 0 // 0=undecided, 1=horizontalDrag, 2=swipeUpTriggered

                                val timedOut = withTimeoutOrNull(longPressTimeoutMs) {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                        if (!change.pressed) {
                                            // Clean tap released inside touchSlop before long-press
                                            change.consume()
                                            if (latestQuickExpanded) {
                                                quickReactExpanded = false
                                            } else {
                                                onOpenChat()
                                            }
                                            return@withTimeoutOrNull false
                                        }
                                        val delta = change.positionChange()
                                        totalDx += delta.x
                                        totalDy += delta.y
                                        if (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop) {
                                            return@withTimeoutOrNull true
                                        }
                                    }
                                    false
                                }

                                if (timedOut == null) {
                                    // Long-press fired
                                    longPressTriggered = true
                                    if (latestHaptics) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    quickReactExpanded = !latestQuickExpanded
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == pointerId }
                                        if (change == null || !change.pressed) break
                                        change.consume()
                                    }
                                } else if (timedOut == true && !longPressTriggered) {
                                    // Movement exceeded touchSlop: track drag or swipe up
                                    isDragging = true
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == pointerId }
                                        if (change == null || !change.pressed) {
                                            if (gestureMode == 1) {
                                                val movedLeftToRight = !latestOnLeft && totalDx < -snapThresholdPx
                                                val movedRightToLeft = latestOnLeft && totalDx > snapThresholdPx
                                                if (movedLeftToRight || movedRightToLeft) {
                                                    val targetLeft = !latestOnLeft
                                                    if (latestHaptics) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                    onSnapSide(targetLeft)
                                                }
                                            }
                                            rawDragOffsetX = 0f
                                            isDragging = false
                                            break
                                        }
                                        val delta = change.positionChange()
                                        totalDx += delta.x
                                        totalDy += delta.y
                                        change.consume()

                                        if (gestureMode == 0) {
                                            if (totalDy < -swipeUpPx && abs(totalDy) > abs(totalDx) * 1.25f) {
                                                gestureMode = 2
                                                isDragging = false
                                                rawDragOffsetX = 0f
                                                if (!latestQuickExpanded) {
                                                    if (latestHaptics) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    }
                                                    quickReactExpanded = true
                                                }
                                            } else if (abs(totalDx) > touchSlop) {
                                                gestureMode = 1
                                                quickReactExpanded = false
                                            }
                                        }

                                        if (gestureMode == 1) {
                                            val clamped = if (latestOnLeft) {
                                                totalDx.coerceIn(-20f, maxHorizontalTravelPx)
                                            } else {
                                                totalDx.coerceIn(-maxHorizontalTravelPx, 20f)
                                            }
                                            rawDragOffsetX = clamped
                                        }
                                    }
                                }
                            }
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .size(fabSizeDp)
                            .shadow(elevation = 8.dp, shape = CircleShape, clip = false)
                            .clip(CircleShape)
                            .background(PokerColors.SheetBg.copy(alpha = 0.94f))
                            .border(
                                width = 1.4.dp,
                                color = if (quickReactExpanded) Color.White else PokerColors.BorderGold,
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (chatMuted) Icons.Default.NotificationsOff else Icons.AutoMirrored.Filled.Chat,
                            contentDescription = "Table Chat",
                            tint = if (chatMuted) PokerColors.TextMuted else PokerColors.Gold,
                            modifier = Modifier.size(21.dp),
                        )
                    }

                    if (unreadCount > 0 && !chatMuted) {
                        val badgeLabel = if (unreadCount > 9) "9+" else unreadCount.toString()
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 3.dp, y = (-3).dp)
                                .scale(badgeScale)
                                .heightIn(min = 18.dp)
                                .widthIn(min = 18.dp)
                                .clip(CircleShape)
                                .background(PokerColors.CrimsonFold)
                                .border(1.dp, PokerColors.Gold, CircleShape)
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = badgeLabel,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }

                if (onLeft) {
                    AnimatedVisibility(
                        visible = showGreetChip,
                        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = tween(180)),
                        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.94f, animationSpec = tween(150)),
                    ) {
                        QuickGreetChip(
                            onClick = {
                                if (hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSendQuickGreet()
                            },
                        )
                    }
                    AnimatedVisibility(
                        visible = showPreview,
                        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = tween(180)),
                        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.94f, animationSpec = tween(150)),
                    ) {
                        if (previewMessage != null) {
                            ChatPreviewPill(
                                message = previewMessage,
                                onTap = {
                                    onDismissPreview()
                                    onOpenChat()
                                },
                                onDismiss = onDismissPreview,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickGreetChip(
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = PokerColors.SheetBg.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, PokerColors.BorderGold),
        shadowElevation = 6.dp,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = "Say Hi 👋",
            color = PokerColors.GoldBright,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun QuickReactionBar(
    hapticsEnabled: Boolean,
    onSelect: (PresetReaction) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = PokerColors.SheetBg.copy(alpha = 0.96f),
        border = BorderStroke(1.1.dp, PokerColors.BorderGold),
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 328.dp)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PresetReaction.entries.filterNot { it.isAnimatedSticker }.forEach { reaction ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(PokerColors.SurfaceElevated)
                        .border(1.dp, PokerColors.BorderGold.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                        .clickable {
                            if (hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onSelect(reaction)
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = reaction.label,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

internal fun isEmojiOnlyText(raw: String): Boolean {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return false
    var i = 0
    var graphemeCount = 0
    while (i < trimmed.length) {
        val cp = trimmed.codePointAt(i)
        val charCount = Character.charCount(cp)
        val isEmojiLike = when {
            cp == 0xFE0F || cp == 0x200D -> true
            cp in 0x1F300..0x1FAFF -> true
            cp in 0x2600..0x27BF -> true
            cp in 0x1F1E6..0x1F1FF -> true
            else -> false
        }
        if (!isEmojiLike) return false
        if (cp != 0xFE0F && cp != 0x200D) {
            graphemeCount++
            if (graphemeCount > 3) return false
        }
        i += charCount
    }
    return graphemeCount > 0
}

@Composable
private fun ChatPreviewPill(
    message: ChatFeedItem,
    onTap: () -> Unit,
    onDismiss: () -> Unit,
) {
    var swipeDelta by remember(message.id) { mutableFloatStateOf(0f) }
    val isEmoji = remember(message.text) { isEmojiOnlyText(message.text) }
    val isSticker = remember(message.text) { PresetReaction.fromLabel(message.text)?.isAnimatedSticker == true }

    val dragModifier = Modifier
        .widthIn(max = 220.dp)
        .clickable(onClick = onTap)
        .pointerInput(message.id) {
            detectHorizontalDragGestures(
                onDragEnd = {
                    if (abs(swipeDelta) > 40f) {
                        onDismiss()
                    }
                    swipeDelta = 0f
                },
                onDragCancel = { swipeDelta = 0f },
            ) { _, dragAmount ->
                swipeDelta += dragAmount
                if (abs(swipeDelta) > 64f) {
                    onDismiss()
                }
            }
        }

    if (isEmoji || isSticker) {
        Row(
            modifier = dragModifier.padding(horizontal = 6.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message.senderName,
                color = PokerColors.Gold,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Text(
                text = message.text,
                color = Color.White,
                fontSize = if (isEmoji) 18.sp else 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    } else {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = PokerColors.SheetBg.copy(alpha = 0.90f),
            border = BorderStroke(0.75.dp, PokerColors.BorderSubtle),
            shadowElevation = 8.dp,
            modifier = dragModifier,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(PokerColors.Gold, CircleShape),
                )
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = PokerColors.Gold, fontWeight = FontWeight.SemiBold)) {
                            append("${message.senderName}: ")
                        }
                        withStyle(SpanStyle(color = Color.White.copy(alpha = 0.95f), fontWeight = FontWeight.Normal)) {
                            append(message.text)
                        }
                    },
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Compact thumb-first table chat drawer (~46% height) keeping the live felt visible above.
 * Layout order top -> bottom places compose bar & quick-send chips closest to the thumb.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OneHandedChatSheet(
    messages: List<ChatFeedItem>,
    heroUserId: Long,
    isHeroTurn: Boolean,
    chatMuted: Boolean,
    hapticsEnabled: Boolean,
    blockedCount: Int = 0,
    contextualPhrases: List<String> = BANTER_PHRASES,
    recentEmojis: List<String> = emptyList(),
    onRecordEmoji: (String) -> Unit = {},
    onToggleMute: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onSendText: (String) -> Unit,
    onSendReaction: (PresetReaction) -> Unit,
    onReportMessage: (ChatFeedItem) -> Unit = {},
    onBlockUser: (Long, String) -> Unit = { _, _ -> },
    onUnblockAll: () -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    var draft by remember { mutableStateOf("") }
    var moderationFeedback by remember { mutableStateOf<String?>(null) }
    var pickerOpen by remember { mutableStateOf(false) }

    LaunchedEffect(messages.size, messages.lastOrNull()?.id) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val pulseAlphaState = if (isHeroTurn) {
        val pulseTransition = rememberInfiniteTransition(label = "chatHeroTurnPulse")
        pulseTransition.animateFloat(
            initialValue = 0.65f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(650, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "chatHeroTurnAlpha",
        )
    } else {
        null
    }

    val submitDraft = {
        val trimmed = draft.trim()
        if (trimmed.isNotEmpty()) {
            if (hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onSendText(trimmed)
            draft = ""
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PokerColors.SheetBg,
        dragHandle = { PokerSheetDragHandle() },
        scrimColor = Color.Black.copy(alpha = 0.34f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 310.dp, max = if (pickerOpen) 450.dp else 385.dp)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Header: Title + "Your turn" guard + Mute toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Table Chat",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )

                if (isHeroTurn) {
                    PokerStatusPill(
                        text = "Your turn • Tap to act",
                        tone = PokerPillTone.GOLD,
                        leadingDot = true,
                        modifier = Modifier
                            .graphicsLayer { alpha = pulseAlphaState?.value ?: 1f }
                            .clickable(onClick = onDismiss),
                    )
                }

                IconButton(
                    onClick = { onToggleMute(!chatMuted) },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(PokerColors.SurfaceElevated)
                        .border(1.dp, PokerColors.BorderSubtle, CircleShape),
                ) {
                    Icon(
                        imageVector = if (chatMuted) Icons.Default.NotificationsOff else Icons.Default.NotificationsActive,
                        contentDescription = if (chatMuted) "Unmute Chat" else "Mute Chat",
                        tint = if (chatMuted) PokerColors.CrimsonFold else PokerColors.Gold,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            PokerHairlineDivider()

            if (blockedCount > 0 || moderationFeedback != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    moderationFeedback?.let { fb ->
                        Text(
                            text = fb,
                            color = PokerColors.SignalGood,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    } ?: Spacer(modifier = Modifier.weight(1f))
                    if (blockedCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(PokerColors.GoldSoft)
                                .clickable {
                                    onUnblockAll()
                                    moderationFeedback = "Unblocked all players."
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "$blockedCount blocked • Unblock",
                                color = PokerColors.Gold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // Middle: Bubble message feed
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                if (messages.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "No messages yet. Say hi to the table!",
                                color = PokerColors.TextMuted,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                } else {
                    itemsIndexed(messages, key = { _, it -> it.id }) { idx, m ->
                        val isHero = heroUserId != 0L && m.senderUserId == heroUserId
                        val prev = if (idx > 0) messages[idx - 1] else null
                        val dividerText = when {
                            m.handId > 0L && m.handId != prev?.handId -> {
                                if (m.streetLabel.isNotEmpty()) "Hand #${m.handId} • ${m.streetLabel}" else "Hand #${m.handId}"
                            }
                            m.streetLabel.isNotEmpty() && m.streetLabel != prev?.streetLabel -> m.streetLabel
                            else -> null
                        }
                        val isSameGroup = dividerText == null &&
                            prev != null &&
                            prev.senderUserId == m.senderUserId &&
                            (m.timestampMs <= 0L || prev.timestampMs <= 0L || (m.timestampMs - prev.timestampMs) <= 120_000L)
                        Column(
                            modifier = Modifier.padding(top = if (idx == 0) 0.dp else if (isSameGroup) 3.dp else 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (dividerText != null) {
                                ChatHandDivider(label = dividerText)
                            }
                            ChatBubbleRow(
                                item = m,
                                isHero = isHero,
                                showHeader = !isSameGroup,
                                onReport = {
                                    onReportMessage(m)
                                    moderationFeedback = "Reported ${m.senderName}. Thank you."
                                },
                                onBlock = {
                                    onBlockUser(m.senderUserId, m.senderName)
                                    moderationFeedback = "Blocked ${m.senderName}."
                                },
                            )
                        }
                    }
                }
            }

            // Thumb-zone Quick-Send Selectors: Recent-first friendly emojis + context-aware home-game phrases
            val displayEmojis = remember(recentEmojis) {
                (recentEmojis + FRIENDLY_EMOJIS).distinct()
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    displayEmojis.forEach { emoji ->
                        QuickChip(
                            label = emoji,
                            isAccent = true,
                            onClick = {
                                if (hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onRecordEmoji(emoji)
                                val preset = PresetReaction.fromLabel(emoji)
                                if (preset != null) {
                                    onSendReaction(preset)
                                } else {
                                    onSendText(emoji)
                                }
                            },
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    contextualPhrases.forEach { phrase ->
                        QuickChip(
                            label = phrase,
                            isAccent = false,
                            onClick = {
                                if (hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSendText(phrase)
                            },
                        )
                    }
                }
            }

            if (pickerOpen) {
                PokerStickerGridTray(
                    onSendReaction = { reaction ->
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSendReaction(reaction)
                        pickerOpen = false
                    },
                )
            }

            // Bottom Compose Bar (right-thumb layout: text field -> stickers/reactions -> send)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(120) },
                    placeholder = {
                        Text(
                            text = "Message table...",
                            color = PokerColors.TextMuted,
                            fontSize = 14.sp,
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Send,
                    ),
                    keyboardActions = KeyboardActions(onSend = { submitDraft() }),
                    colors = pokerOutlinedTextFieldColors(),
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (pickerOpen) PokerColors.Gold else Color(0xFF173026))
                        .border(1.dp, PokerColors.Gold.copy(alpha = 0.45f), CircleShape)
                        .clickable {
                            if (hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            pickerOpen = !pickerOpen
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (pickerOpen) Icons.Default.Keyboard else Icons.Default.EmojiEmotions,
                        contentDescription = "Stickers and trolling reactions",
                        tint = if (pickerOpen) Color(0xFF1A1304) else PokerColors.Gold,
                        modifier = Modifier.size(19.dp),
                    )
                }
                val canSend = draft.isNotBlank()
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (canSend) PokerColors.Gold else Color(0xFF173026))
                        .clickable(
                            enabled = canSend,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = submitDraft,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = if (canSend) Color(0xFF1A1304) else PokerColors.TextMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatHandDivider(label: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PokerHairlineDivider(modifier = Modifier.weight(1f), color = PokerColors.BorderGold.copy(alpha = 0.28f))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.tabularNumbers(),
            color = PokerColors.TextMuted.copy(alpha = 0.85f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
        PokerHairlineDivider(modifier = Modifier.weight(1f), color = PokerColors.BorderGold.copy(alpha = 0.28f))
    }
}

@Composable
private fun QuickChip(
    label: String,
    isAccent: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (isAccent) PokerColors.SurfaceElevated else PokerColors.DeepBg)
            .border(
                width = 1.dp,
                color = if (isAccent) PokerColors.BorderGold.copy(alpha = 0.72f) else PokerColors.BorderSubtle,
                shape = RoundedCornerShape(999.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (isAccent) PokerColors.Gold else PokerColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatBubbleRow(
    item: ChatFeedItem,
    isHero: Boolean,
    showHeader: Boolean = true,
    onReport: () -> Unit = {},
    onBlock: () -> Unit = {},
) {
    val timeText = remember(item.timestampMs) { formatChatTimestamp(item.timestampMs) }
    val sticker = remember(item.text) { PresetReaction.fromLabel(item.text)?.takeIf { it.isAnimatedSticker } }
    val isEmoji = remember(item.text, sticker) { sticker == null && isEmojiOnlyText(item.text) }
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isHero) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (showHeader && (!isHero || timeText.isNotEmpty())) {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!isHero) {
                    Text(
                        text = item.senderName,
                        color = PokerColors.Gold.copy(alpha = 0.92f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (timeText.isNotEmpty()) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                        color = PokerColors.TextMuted.copy(alpha = 0.82f),
                        fontSize = 10.sp,
                    )
                }
                if (!isHero && item.senderUserId > 0L) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Message options",
                        tint = PokerColors.TextMuted,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { menuExpanded = true },
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .widthIn(max = 270.dp)
                .combinedClickable(
                    enabled = !isHero && item.senderUserId > 0L,
                    onClick = {},
                    onLongClick = { menuExpanded = true },
                ),
        ) {
            when {
                sticker != null -> {
                    AnimatedPokerSticker(sticker = sticker, compact = false, modifier = Modifier.padding(vertical = 2.dp))
                }
                isEmoji -> {
                    Text(
                        text = item.text,
                        fontSize = 28.sp,
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp),
                    )
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isHero) PokerColors.Gold.copy(alpha = 0.16f) else PokerColors.SurfaceElevated.copy(alpha = 0.88f))
                            .border(
                                width = 0.75.dp,
                                color = if (isHero) PokerColors.BorderGold.copy(alpha = 0.55f) else PokerColors.BorderSubtle,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = item.text,
                            color = if (item.isReaction) PokerColors.Gold else Color.White.copy(alpha = 0.95f),
                            fontSize = 13.5.sp,
                            fontWeight = if (item.isReaction) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
            if (!isHero && item.senderUserId > 0L) {
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = PokerColors.SurfaceDark,
                ) {
                    DropdownMenuItem(
                        text = { Text("Report Message", color = PokerColors.TextPrimary) },
                        onClick = {
                            menuExpanded = false
                            onReport()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Block ${item.senderName}", color = Color(0xFFFFB4AB)) },
                        onClick = {
                            menuExpanded = false
                            onBlock()
                        },
                    )
                }
            }
        }
    }
}

private fun formatChatTimestamp(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestampMs))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PokerStickerGridTray(
    onSendReaction: (PresetReaction) -> Unit,
) {
    val stickers = PresetReaction.entries.filter { it.isAnimatedSticker }
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(PokerColors.DeepBg)
            .border(1.dp, PokerColors.BorderGold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        maxItemsInEachRow = 4,
    ) {
        stickers.forEach { sticker ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0E1D17))
                    .border(1.dp, PokerColors.Gold.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .clickable { onSendReaction(sticker) }
                    .padding(vertical = 5.dp, horizontal = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedPokerSticker(sticker = sticker, compact = true)
            }
        }
    }
}

@Composable
internal fun AnimatedPokerSticker(
    sticker: PresetReaction,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "pokerSticker_${sticker.id}")
    val durationMs = when (sticker) {
        PresetReaction.STICKER_TANK_CLOCK, PresetReaction.STICKER_ICE_COLD -> 350
        PresetReaction.STICKER_BLUFF_BUSTED, PresetReaction.STICKER_RIP_STACK -> 420
        else -> 650
    }
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "stickerPulse",
    )
    val scale = 0.94f + 0.18f * progress
    val rotation = when (sticker) {
        PresetReaction.STICKER_BLUFF_BUSTED,
        PresetReaction.STICKER_TANK_CLOCK,
        PresetReaction.STICKER_ICE_COLD,
        PresetReaction.STICKER_RIP_STACK -> -7f + 14f * progress
        PresetReaction.STICKER_DONATION -> 6f - 12f * progress
        else -> 0f
    }
    val offsetY = when (sticker) {
        PresetReaction.STICKER_SHIP_IT,
        PresetReaction.STICKER_RIVER_MAGIC,
        PresetReaction.STICKER_ONE_TIME -> (2f - 6f * progress).dp
        PresetReaction.STICKER_HOOKED,
        PresetReaction.STICKER_DRAMA,
        PresetReaction.STICKER_DINNER_TIME,
        PresetReaction.STICKER_PRINTER -> (1f - 4f * progress).dp
        else -> 0.dp
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = sticker.label,
            fontSize = if (compact) 19.sp else 26.sp,
            modifier = Modifier
                .offset(y = offsetY)
                .scale(scale)
                .rotate(rotation),
        )
        sticker.stickerTitle?.let { title ->
            Text(
                text = title.uppercase(),
                color = PokerColors.Gold,
                fontSize = if (compact) 8.5.sp else 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.3.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun SeatAnimatedStickerPill(sticker: PresetReaction) {
    val transition = rememberInfiniteTransition(label = "seatSticker_${sticker.id}")
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(450, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "seatStickerPulse",
    )
    Row(
        modifier = Modifier
            .wrapContentWidth(unbounded = true)
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0xE60B1612))
            .border(0.75.dp, Color(0x33FFFFFF), RoundedCornerShape(999.dp))
            .padding(horizontal = 12.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = sticker.label,
            fontSize = 22.sp,
            modifier = Modifier.scale(pulse),
        )
        sticker.stickerTitle?.let { title ->
            Text(
                text = title,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
