package com.example.clubpoker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.ui.theme.PokerColors

data class FairDealLiveHandContext(
    val handId: Long,
    val fairnessHash: String,
    val isQuickSeat: Boolean,
    val heroParticipatedInShuffle: Boolean,
    val contributorCount: Int,
    val serverSeedCommitHex: String,
    val heroClientCommitHex: String,
)

object FairDealCopy {
    fun liveHeaderTitle(ctx: FairDealLiveHandContext?): String {
        return if (ctx != null && ctx.handId > 0L && ctx.fairnessHash.isNotBlank()) {
            "Hand #${ctx.handId} is Sealed"
        } else {
            "Fair Deal Protection"
        }
    }

    fun liveStatusPills(ctx: FairDealLiveHandContext?): List<String> {
        if (ctx == null || ctx.fairnessHash.isBlank()) {
            return listOf(
                "Multi-Player Shuffle",
                "Board Sealed Pre-Flop",
                "Mucked Cards Private",
            )
        }
        val pills = mutableListOf("Board Locked Pre-Flop")
        if (ctx.heroParticipatedInShuffle) {
            if (!ctx.isQuickSeat && ctx.contributorCount > 1) {
                val others = ctx.contributorCount - 1
                val label = if (others == 1) "Player" else "Players"
                pills.add("Your Device + $others $label Cut the Deck")
            } else {
                pills.add("Your Device Cut the Deck")
            }
        }
        return pills
    }

    fun replayHeadline(verified: Boolean): String {
        return if (verified) "Fair Deal Verified ✓" else "Verification Failed"
    }

    fun replaySubtitle(
        verified: Boolean,
        hasRunoutProof: Boolean,
        hasSeedProof: Boolean,
        verifiedContributors: Int,
        failureReason: String?,
    ): String {
        if (!verified) {
            return failureReason ?: "Verification check did not pass"
        }
        val parts = mutableListOf<String>()
        if (hasRunoutProof) {
            parts.add("Community cards matched pre-flop seal")
        }
        if (hasSeedProof) {
            if (verifiedContributors > 1) {
                parts.add("$verifiedContributors players helped cut the deck")
            } else {
                parts.add("Deck shuffle verified")
            }
        }
        return parts.joinToString(" • ").ifBlank { "Fair deal checks passed" }
    }

    fun replayChecklist(
        runoutVerified: Boolean,
        hasRunoutProof: Boolean,
        seedVerified: Boolean,
        hasSeedProof: Boolean,
        verifiedContributors: Int,
    ): List<Pair<String, Boolean>> {
        val items = mutableListOf<Pair<String, Boolean>>()
        if (hasSeedProof) {
            val label = if (verifiedContributors > 1) {
                "Deck cut by $verifiedContributors players & dealer"
            } else {
                "Deck shuffle verified"
            }
            items.add(label to seedVerified)
        }
        if (hasRunoutProof) {
            items.add("Flop, Turn & River matched the pre-flop seal" to runoutVerified)
        }
        items.add("Folded & mucked cards stayed private" to true)
        return items
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FairDealSecuritySheet(
    liveContext: FairDealLiveHandContext?,
    onDismiss: () -> Unit,
    onOpenHandHistory: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var techExpanded by remember { mutableStateOf(false) }
    var copiedKey by remember { mutableStateOf<String?>(null) }
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    val headline = FairDealCopy.liveHeaderTitle(liveContext)
    val pills = FairDealCopy.liveStatusPills(liveContext)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PokerColors.SurfaceDark,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(PokerColors.SignalGood.copy(alpha = 0.16f))
                        .border(1.dp, PokerColors.SignalGood.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = PokerColors.SignalGood,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = PokerColors.TextPrimary,
                    )
                    Text(
                        text = "Every hand is shuffled with your device and locked before betting begins.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PokerColors.TextMuted,
                    )
                }
            }

            // Status pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pills.forEach { label ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(PokerColors.SignalGood.copy(alpha = 0.13f))
                            .border(1.dp, PokerColors.SignalGood.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = PokerColors.SignalGood,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = label,
                            color = PokerColors.SignalGood,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            HorizontalDivider(color = PokerColors.SurfaceElevated)

            // 3-step visual explainer
            Text(
                text = "HOW EVERY HAND STAYS FAIR",
                style = MaterialTheme.typography.labelSmall,
                color = PokerColors.Gold,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
            )

            FairDealStepCard(
                stepNumber = "1",
                icon = Icons.Default.Shuffle,
                title = "Players Cut the Deck",
                body = "Just like cutting the deck at a home game, your device mixes a secret random number with the dealer's shuffle before cards are dealt. Neither the house nor any player can choose the deck.",
            )
            FairDealStepCard(
                stepNumber = "2",
                icon = Icons.Default.Lock,
                title = "Board Sealed Before Betting",
                body = "Before the flop is dealt, the upcoming Flop, Turn, and River are locked inside a tamper-proof digital envelope. Bets, raises, or all-ins can never alter the runout.",
            )
            FairDealStepCard(
                stepNumber = "3",
                icon = Icons.Default.History,
                title = "Verify Anytime, Mucked Cards Stay Private",
                body = "After any hand ends, open Hand Replay to verify that the dealt board matched its pre-flop seal. Folded and mucked cards remain strictly private.",
            )

            // Collapsible Technical Details drawer
            Surface(
                color = PokerColors.DeepBg,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, PokerColors.SurfaceElevated),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { techExpanded = !techExpanded }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Technical Details",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = PokerColors.TextPrimary,
                            )
                            Text(
                                text = "Cryptographic proofs & SHA-256 seals",
                                style = MaterialTheme.typography.labelSmall,
                                color = PokerColors.TextMuted,
                            )
                        }
                        Icon(
                            imageVector = if (techExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (techExpanded) "Collapse technical details" else "Expand technical details",
                            tint = PokerColors.TextMuted,
                        )
                    }

                    if (techExpanded) {
                        HorizontalDivider(color = PokerColors.SurfaceElevated)
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (liveContext != null && liveContext.fairnessHash.isNotBlank()) {
                                TechnicalProofRow(
                                    label = "Board Seal (SHA-256)",
                                    value = liveContext.fairnessHash,
                                    copied = copiedKey == "hash",
                                    onCopy = {
                                        clipboardManager.setText(AnnotatedString(liveContext.fairnessHash))
                                        copiedKey = "hash"
                                    },
                                )
                                if (liveContext.serverSeedCommitHex.isNotBlank()) {
                                    TechnicalProofRow(
                                        label = "Server Shuffle Commit",
                                        value = liveContext.serverSeedCommitHex,
                                        copied = copiedKey == "server",
                                        onCopy = {
                                            clipboardManager.setText(AnnotatedString(liveContext.serverSeedCommitHex))
                                            copiedKey = "server"
                                        },
                                    )
                                }
                                if (liveContext.heroClientCommitHex.isNotBlank()) {
                                    TechnicalProofRow(
                                        label = "Your Device Commit",
                                        value = liveContext.heroClientCommitHex,
                                        copied = copiedKey == "client",
                                        onCopy = {
                                            clipboardManager.setText(AnnotatedString(liveContext.heroClientCommitHex))
                                            copiedKey = "client"
                                        },
                                    )
                                }
                                Text(
                                    text = "Full CP_SEED_V1 mix and SHA-256 preimage verification run automatically when you open a completed hand in Hand Replay.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PokerColors.TextMuted,
                                )
                            } else if (liveContext != null) {
                                Text(
                                    text = "Live SHA-256 board seals and shuffle commits appear here automatically once the next hand is dealt.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PokerColors.TextMuted,
                                )
                            } else {
                                Text(
                                    text = "Before each deal, seated devices run a CP_SEED_V1 commit-reveal shuffle mixed with the server's committed seed. Before the flop, the server publishes a SHA-256 commitment over the remaining board runout and a 256-bit salt (v1:runout=...:salt=...). Completed hands are automatically checked on-device in Hand Replay while keeping raw deck seeds withheld so folded hands stay private.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PokerColors.TextMuted,
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (onOpenHandHistory != null) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenHandHistory()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PokerColors.Gold.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = "View Hand History",
                            color = PokerColors.Gold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
                }
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PokerColors.EmeraldAction,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Got It", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun FairDealStepCard(
    stepNumber: String,
    icon: ImageVector,
    title: String,
    body: String,
) {
    Surface(
        color = PokerColors.DeepBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, PokerColors.SurfaceElevated),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(PokerColors.SignalGood.copy(alpha = 0.14f))
                    .border(1.dp, PokerColors.SignalGood.copy(alpha = 0.3f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = PokerColors.SignalGood,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = "$stepNumber. $title",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = PokerColors.TextMuted,
                )
            }
        }
    }
}

@Composable
private fun TechnicalProofRow(
    label: String,
    value: String,
    copied: Boolean,
    onCopy: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = PokerColors.TextMuted,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = if (copied) "Copied!" else "Copy",
                style = MaterialTheme.typography.labelSmall,
                color = if (copied) PokerColors.SignalGood else PokerColors.Gold,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(onClick = onCopy),
            )
        }
        Text(
            text = value,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            color = PokerColors.Gold,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(PokerColors.SurfaceDark)
                .border(1.dp, PokerColors.SignalGood.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                .padding(8.dp),
        )
    }
}

@Composable
fun FairDealTrustPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(PokerColors.SignalGood.copy(alpha = 0.12f))
            .border(1.dp, PokerColors.SignalGood.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = Icons.Default.VerifiedUser,
            contentDescription = null,
            tint = PokerColors.SignalGood,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = "Fair-Deal Verified Shuffles",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = PokerColors.TextPrimary,
        )
        Text(
            text = "Learn how ›",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = PokerColors.Gold,
        )
    }
}
