package com.example.clubpoker.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.ui.theme.PokerColors

/**
 * Adds tabular lining figures (`tnum`) so chip counts, stacks, timers,
 * percentages, and blinds stay perfectly aligned vertically.
 */
fun TextStyle.tabularNumbers(): TextStyle = copy(fontFeatureSettings = "tnum")

enum class PokerPillTone {
    LIVE,
    GOLD,
    NEUTRAL,
    DANGER,
    INFO,
}

/**
 * Luxury Midnight Felt card container with subtle vertical gradient,
 * hairline border, and soft top-edge specular sheen.
 */
@Composable
fun PokerSurfaceCard(
    modifier: Modifier = Modifier,
    accentBorder: Boolean = false,
    cornerRadius: Dp = 16.dp,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderColor = if (accentBorder) PokerColors.BorderGold else PokerColors.BorderSubtle
    val sheenColor = if (accentBorder) Color(0x28F3D58D) else Color(0x14FFFFFF)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(PokerColors.CardGradientTop, PokerColors.CardGradientBottom),
                ),
                shape = shape,
            )
            .border(1.dp, borderColor, shape)
            .drawWithContent {
                drawContent()
                val inset = cornerRadius.toPx().coerceAtMost(size.width * 0.25f)
                drawLine(
                    color = sheenColor,
                    start = Offset(inset, 0.75.dp.toPx()),
                    end = Offset((size.width - inset).coerceAtLeast(inset), 0.75.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
            )
            .padding(contentPadding),
        content = content,
    )
}

/**
 * Consistent section header with optional circular icon medallion,
 * tracked uppercase or crisp title, optional count badge, and >= 40dp trailing action.
 */
@Composable
fun PokerSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    badgeText: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(PokerColors.Gold.copy(alpha = 0.14f))
                        .border(1.dp, PokerColors.BorderGold.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = PokerColors.Gold,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp,
                color = PokerColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!badgeText.isNullOrBlank()) {
                PokerStatusPill(
                    text = badgeText,
                    tone = PokerPillTone.GOLD,
                )
            }
        }
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Box(
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.Gold,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Compact semantic status pill with optional live dot or icon.
 */
@Composable
fun PokerStatusPill(
    text: String,
    tone: PokerPillTone,
    modifier: Modifier = Modifier,
    leadingDot: Boolean = false,
    icon: ImageVector? = null,
) {
    val bg: Color
    val border: Color
    val fg: Color
    val dot: Color
    when (tone) {
        PokerPillTone.LIVE -> {
            bg = Color(0x28167A52)
            border = PokerColors.BorderEmerald
            fg = PokerColors.SignalGood
            dot = PokerColors.SignalGood
        }
        PokerPillTone.GOLD -> {
            bg = Color(0x24D9B25F)
            border = PokerColors.BorderGold
            fg = PokerColors.GoldBright
            dot = PokerColors.Gold
        }
        PokerPillTone.NEUTRAL -> {
            bg = PokerColors.SurfaceElevated
            border = PokerColors.BorderSubtle
            fg = PokerColors.TextMuted
            dot = PokerColors.TextMuted
        }
        PokerPillTone.DANGER -> {
            bg = Color(0x2EB22A30)
            border = PokerColors.CrimsonFold.copy(alpha = 0.6f)
            fg = PokerColors.ErrorTint
            dot = PokerColors.SignalPoor
        }
        PokerPillTone.INFO -> {
            bg = Color(0x2E2C5E8A)
            border = PokerColors.CallSlate.copy(alpha = 0.7f)
            fg = Color(0xFF93C5FD)
            dot = Color(0xFF60A5FA)
        }
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (leadingDot) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dot),
            )
        }
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(11.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.tabularNumbers(),
            color = fg,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Refined champagne-gold tinted drag handle for ModalBottomSheet chrome.
 */
@Composable
fun PokerSheetDragHandle(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(36.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(PokerColors.Gold.copy(alpha = 0.38f)),
        )
    }
}

/**
 * Unified text field colors for dark felt forms and search bars.
 */
@Composable
fun pokerOutlinedTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = PokerColors.DeepBg,
    unfocusedContainerColor = PokerColors.DeepBg,
    disabledContainerColor = PokerColors.DeepBg.copy(alpha = 0.6f),
    errorContainerColor = PokerColors.DeepBg,
    focusedBorderColor = PokerColors.Gold,
    unfocusedBorderColor = PokerColors.BorderSubtle,
    disabledBorderColor = PokerColors.BorderSubtle.copy(alpha = 0.4f),
    errorBorderColor = PokerColors.ErrorTint,
    focusedTextColor = PokerColors.TextPrimary,
    unfocusedTextColor = PokerColors.TextPrimary,
    disabledTextColor = PokerColors.TextMuted,
    focusedLabelColor = PokerColors.Gold,
    unfocusedLabelColor = PokerColors.TextMuted,
    errorLabelColor = PokerColors.ErrorTint,
    focusedPlaceholderColor = PokerColors.TextMuted.copy(alpha = 0.72f),
    unfocusedPlaceholderColor = PokerColors.TextMuted.copy(alpha = 0.72f),
    cursorColor = PokerColors.Gold,
)

/**
 * Unified filter chip colors: gold-tinted emerald fill when selected, dark hairline when idle.
 */
@Composable
fun pokerFilterChipColors(): SelectableChipColors = FilterChipDefaults.filterChipColors(
    containerColor = PokerColors.SurfaceDark,
    labelColor = PokerColors.TextMuted,
    iconColor = PokerColors.TextMuted,
    selectedContainerColor = Color(0xFF193C2E),
    selectedLabelColor = PokerColors.GoldBright,
    selectedLeadingIconColor = PokerColors.Gold,
)

/**
 * Matching border helper for FilterChip using [pokerFilterChipColors].
 */
fun pokerFilterChipBorder(selected: Boolean): BorderStroke = BorderStroke(
    width = if (selected) 1.2.dp else 1.dp,
    color = if (selected) PokerColors.BorderGold else PokerColors.BorderSubtle,
)

/**
 * Primary action button with guaranteed >= 48dp touch height and layout-stable loading spinner.
 */
@Composable
fun PokerPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    containerColor: Color = PokerColors.Gold,
    contentColor: Color = PokerColors.OnGold,
    icon: ImageVector? = null,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor.copy(alpha = 0.35f),
            disabledContentColor = contentColor.copy(alpha = 0.55f),
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = contentColor,
            )
            Spacer(modifier = Modifier.width(8.dp))
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Secondary outlined button with guaranteed >= 48dp touch height and layout-stable loading spinner.
 */
@Composable
fun PokerSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    accentColor: Color = PokerColors.Gold,
    icon: ImageVector? = null,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) accentColor.copy(alpha = 0.65f) else PokerColors.BorderSubtle,
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = accentColor,
            disabledContentColor = PokerColors.TextMuted.copy(alpha = 0.55f),
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = accentColor,
            )
            Spacer(modifier = Modifier.width(8.dp))
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun PokerHairlineDivider(
    modifier: Modifier = Modifier,
    color: Color = PokerColors.BorderSubtle,
) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 0.75.dp,
        color = color,
    )
}
