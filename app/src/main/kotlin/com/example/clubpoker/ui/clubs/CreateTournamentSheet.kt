package com.example.clubpoker.ui.clubs

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.data.BlindLevel
import com.example.clubpoker.data.BlindSpeed
import com.example.clubpoker.data.BountyMode
import com.example.clubpoker.data.ClubSummary
import com.example.clubpoker.data.CreateTournamentRequest
import com.example.clubpoker.data.PayoutScheme
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.RemoteConfig
import com.example.clubpoker.data.TournamentConfig
import com.example.clubpoker.data.TournamentEntryMode
import com.example.clubpoker.data.TournamentLobbyResponse
import com.example.clubpoker.data.TournamentStartMode
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.data.computePayoutPreviewChips
import com.example.clubpoker.data.formatBlindsSummary
import com.example.clubpoker.data.generatePreviewBlindLevels
import com.example.clubpoker.data.userFriendlyMessage
import com.example.clubpoker.ui.common.TopBannerTone
import com.example.clubpoker.ui.common.TopMessageBanner
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class TournamentTemplate(val label: String) {
    SNG("Sit & Go"),
    CLUB_MTT("Club MTT"),
    TURBO_REENTRY("Turbo Re-entry"),
    BOUNTY_PKO("Bounty PKO"),
    CUSTOM("Custom"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateTournamentSheet(
    api: PokerApiClient,
    session: UserSession,
    club: ClubSummary,
    remoteConfig: RemoteConfig,
    onDismiss: () -> Unit,
    onCreated: (TournamentLobbyResponse) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val dateFmt = remember { SimpleDateFormat("EEE, MMM d • h:mm a", Locale.US) }
    val maxCap = remoteConfig.tournaments.maxPlayers.coerceIn(2, 500)
    val canUseClubPool = club.isAdminOrManager && remoteConfig.tables.clubPoolEnabled

    var selectedTemplate by remember { mutableStateOf(TournamentTemplate.SNG) }
    var name by remember { mutableStateOf("${club.name.take(20).trim()} SNG") }
    var variant by remember { mutableStateOf("Nlh") }
    var startMode by remember { mutableStateOf(TournamentStartMode.SNG) }
    var scheduledStartMs by remember { mutableLongStateOf(System.currentTimeMillis() + 30L * 60_000L) }
    var tableSize by remember { mutableIntStateOf(6) }
    var minPlayersText by remember { mutableStateOf("2") }
    var maxPlayersText by remember { mutableStateOf(minOf(6, maxCap).toString()) }
    var startingStackText by remember { mutableStateOf("5000") }
    var buyinText by remember { mutableStateOf("1000") }

    var blindSpeed by remember { mutableStateOf(BlindSpeed.REGULAR) }
    var bigBlindAnte by remember { mutableStateOf(true) }
    var showBlindPreview by remember { mutableStateOf(false) }
    var blindScheduleEdited by remember { mutableStateOf(false) }
    var blindLevels by remember {
        mutableStateOf(generatePreviewBlindLevels(BlindSpeed.REGULAR, 5_000L, true))
    }

    var entryMode by remember { mutableStateOf(TournamentEntryMode.FREEZEOUT) }
    var maxReentriesText by remember { mutableStateOf("2") }
    var lateRegLevelsText by remember { mutableStateOf("4") }
    var rebuyLevelsText by remember { mutableStateOf("4") }
    var rebuyChipsText by remember { mutableStateOf("5000") }
    var addonChipsText by remember { mutableStateOf("10000") }
    var addonCostText by remember { mutableStateOf("1000") }

    var bountyMode by remember { mutableStateOf(BountyMode.NONE) }
    var bountyChipsText by remember { mutableStateOf("500") }

    var selectedPayoutKind by remember { mutableStateOf("Top2") }
    var customPayoutText by remember { mutableStateOf("5000,3000,2000") }

    var actionClockSecs by remember { mutableIntStateOf(20) }
    var timebankSecs by remember { mutableIntStateOf(15) }
    var timebankMaxChips by remember { mutableIntStateOf(3) }
    var requireApproval by remember { mutableStateOf(false) }

    var clubPoolEnabled by remember { mutableStateOf(false) }
    var clubPoolBps by remember { mutableIntStateOf(0) }

    var submitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun rebuildPreviewIfAuto(speed: BlindSpeed = blindSpeed, stack: Long = startingStackText.toLongOrNull() ?: 5000L, bba: Boolean = bigBlindAnte) {
        if (!blindScheduleEdited) {
            blindLevels = generatePreviewBlindLevels(speed, stack.coerceAtLeast(100L), bba)
        }
    }

    fun applyTemplate(tpl: TournamentTemplate) {
        selectedTemplate = tpl
        errorMessage = null
        blindScheduleEdited = false
        when (tpl) {
            TournamentTemplate.SNG -> {
                name = "${club.name.take(20).trim()} Sit & Go"
                variant = "Nlh"
                startMode = TournamentStartMode.SNG
                tableSize = 6
                minPlayersText = "6"
                maxPlayersText = minOf(6, maxCap).toString()
                startingStackText = "5000"
                buyinText = "1000"
                blindSpeed = BlindSpeed.REGULAR
                entryMode = TournamentEntryMode.FREEZEOUT
                maxReentriesText = "0"
                lateRegLevelsText = "0"
                bountyMode = BountyMode.NONE
                bountyChipsText = "0"
                selectedPayoutKind = "Top2"
                blindLevels = generatePreviewBlindLevels(BlindSpeed.REGULAR, 5_000L, bigBlindAnte)
            }
            TournamentTemplate.CLUB_MTT -> {
                name = "${club.name.take(20).trim()} Club MTT"
                variant = "Nlh"
                startMode = TournamentStartMode.SCHEDULED
                scheduledStartMs = System.currentTimeMillis() + 60L * 60_000L
                tableSize = 9
                minPlayersText = "4"
                maxPlayersText = minOf(27, maxCap).toString()
                startingStackText = "10000"
                buyinText = "1000"
                blindSpeed = BlindSpeed.REGULAR
                entryMode = TournamentEntryMode.FREEZEOUT
                maxReentriesText = "0"
                lateRegLevelsText = "4"
                bountyMode = BountyMode.NONE
                bountyChipsText = "0"
                selectedPayoutKind = "Top15Pct"
                blindLevels = generatePreviewBlindLevels(BlindSpeed.REGULAR, 10_000L, bigBlindAnte)
            }
            TournamentTemplate.TURBO_REENTRY -> {
                name = "${club.name.take(18).trim()} Turbo Re-entry"
                variant = "Nlh"
                startMode = TournamentStartMode.SCHEDULED
                scheduledStartMs = System.currentTimeMillis() + 30L * 60_000L
                tableSize = 9
                minPlayersText = "4"
                maxPlayersText = minOf(27, maxCap).toString()
                startingStackText = "10000"
                buyinText = "1000"
                blindSpeed = BlindSpeed.TURBO
                entryMode = TournamentEntryMode.REENTRY
                maxReentriesText = "2"
                lateRegLevelsText = "5"
                bountyMode = BountyMode.NONE
                bountyChipsText = "0"
                selectedPayoutKind = "Top3"
                blindLevels = generatePreviewBlindLevels(BlindSpeed.TURBO, 10_000L, bigBlindAnte)
            }
            TournamentTemplate.BOUNTY_PKO -> {
                name = "${club.name.take(20).trim()} PKO Brawl"
                variant = "Nlh"
                startMode = TournamentStartMode.SCHEDULED
                scheduledStartMs = System.currentTimeMillis() + 60L * 60_000L
                tableSize = 9
                minPlayersText = "4"
                maxPlayersText = minOf(27, maxCap).toString()
                startingStackText = "10000"
                buyinText = "1000"
                blindSpeed = BlindSpeed.REGULAR
                entryMode = TournamentEntryMode.REENTRY
                maxReentriesText = "1"
                lateRegLevelsText = "4"
                bountyMode = BountyMode.PROGRESSIVE
                bountyChipsText = "400"
                selectedPayoutKind = "Top3"
                blindLevels = generatePreviewBlindLevels(BlindSpeed.REGULAR, 10_000L, bigBlindAnte)
            }
            TournamentTemplate.CUSTOM -> {
                // Keep user's current values for freeform editing.
            }
        }
    }

    fun pickScheduledDateTime() {
        val cal = Calendar.getInstance().apply { timeInMillis = scheduledStartMs }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                cal.set(Calendar.YEAR, year)
                cal.set(Calendar.MONTH, month)
                cal.set(Calendar.DAY_OF_MONTH, day)
                TimePickerDialog(
                    context,
                    { _, hour, minute ->
                        cal.set(Calendar.HOUR_OF_DAY, hour)
                        cal.set(Calendar.MINUTE, minute)
                        cal.set(Calendar.SECOND, 0)
                        scheduledStartMs = cal.timeInMillis
                    },
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE),
                    false,
                ).show()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH),
        ).show()
    }

    fun resolvePayoutScheme(): Result<PayoutScheme> = when (selectedPayoutKind) {
        "WinnerTakeAll" -> Result.success(PayoutScheme.WinnerTakeAll)
        "Top2" -> Result.success(PayoutScheme.Top2)
        "Top3" -> Result.success(PayoutScheme.Top3)
        "Top15Pct" -> Result.success(PayoutScheme.Top15Pct)
        "Top20Pct" -> Result.success(PayoutScheme.Top20Pct)
        else -> {
            val weights = customPayoutText.split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { it > 0 }
            if (weights.isEmpty()) {
                Result.failure(IllegalArgumentException("Enter positive custom weights (e.g. 5000,3000,2000)."))
            } else if (weights.sum() != 10000) {
                Result.failure(IllegalArgumentException("Custom payout weights must sum to 10,000 (currently ${weights.sum()})."))
            } else {
                Result.success(PayoutScheme.Custom(weights))
            }
        }
    }

    val previewBuyin = buyinText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
    val previewMaxPlayers = maxPlayersText.toIntOrNull()?.coerceIn(2, maxCap) ?: 9
    val previewPoolBps = if (canUseClubPool && clubPoolEnabled) clubPoolBps.coerceIn(0, remoteConfig.tables.clubPoolMaxBps.coerceAtMost(1000)) else 0
    val clubPoolPerEntry = (previewBuyin * previewPoolBps.toLong()) / 10_000L
    val previewBountyPerEntry = if (bountyMode == BountyMode.NONE) 0L else (bountyChipsText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L)
    val prizePoolPerEntry = (previewBuyin - clubPoolPerEntry - previewBountyPerEntry).coerceAtLeast(0L)

    fun submitCreate() {
        errorMessage = null
        val cleanName = name.trim()
        if (cleanName.isEmpty() || cleanName.length > 64) {
            errorMessage = "Tournament name must be 1–64 characters."
            return
        }
        val minP = minPlayersText.toIntOrNull()
        val maxP = maxPlayersText.toIntOrNull()
        if (minP == null || minP < 2) {
            errorMessage = "Minimum players must be at least 2."
            return
        }
        if (maxP == null || maxP < minP || maxP > maxCap) {
            errorMessage = "Max players must be between $minP and $maxCap."
            return
        }
        val stack = startingStackText.toLongOrNull()
        if (stack == null || stack <= 0L) {
            errorMessage = "Starting stack must be greater than 0."
            return
        }
        val buyin = buyinText.toLongOrNull()
        if (buyin == null || buyin <= 0L) {
            errorMessage = "Entry fee (play chips) must be greater than 0."
            return
        }
        if (startMode == TournamentStartMode.SCHEDULED && scheduledStartMs <= System.currentTimeMillis() + 30_000L) {
            errorMessage = "Scheduled start time must be at least 1 minute in the future."
            return
        }
        val maxReentries = if (entryMode == TournamentEntryMode.REENTRY) {
            (maxReentriesText.toIntOrNull() ?: 0).also {
                if (it < 1) {
                    errorMessage = "Re-entry mode requires at least 1 max re-entry."
                    return
                }
            }
        } else 0
        val lateRegLevels = (lateRegLevelsText.toIntOrNull() ?: 0).coerceAtLeast(0)
        val rebuyLevels = if (entryMode == TournamentEntryMode.REBUY_ADDON) {
            (rebuyLevelsText.toIntOrNull() ?: 0).also {
                if (it < 1) {
                    errorMessage = "Rebuy + Add-on mode requires at least 1 rebuy level."
                    return
                }
            }
        } else 0
        val rebuyChips = if (entryMode == TournamentEntryMode.REBUY_ADDON) {
            (rebuyChipsText.toLongOrNull() ?: 0L).also {
                if (it <= 0L) {
                    errorMessage = "Rebuy chips must be greater than 0."
                    return
                }
            }
        } else 0L
        val addonChips = if (entryMode == TournamentEntryMode.REBUY_ADDON) (addonChipsText.toLongOrNull() ?: 0L).coerceAtLeast(0L) else 0L
        val addonCost = if (entryMode == TournamentEntryMode.REBUY_ADDON) (addonCostText.toLongOrNull() ?: 0L).coerceAtLeast(0L) else 0L

        val bountyChips = if (bountyMode != BountyMode.NONE) {
            (bountyChipsText.toLongOrNull() ?: 0L).also {
                if (it <= 0L) {
                    errorMessage = "Bounty chips must be greater than 0 when bounty mode is enabled."
                    return
                }
            }
        } else 0L
        val poolBpsToSend = if (canUseClubPool && clubPoolEnabled) clubPoolBps.coerceIn(0, 1000) else 0
        val poolPerEntry = (buyin * poolBpsToSend.toLong()) / 10_000L
        if (poolPerEntry + bountyChips > buyin) {
            errorMessage = "Club Pool (${nf.format(poolPerEntry)}) + Bounty (${nf.format(bountyChips)}) cannot exceed entry fee (${nf.format(buyin)})."
            return
        }
        val payoutScheme = resolvePayoutScheme().getOrElse {
            errorMessage = it.message ?: "Invalid payout scheme."
            return
        }

        val effectiveSpeed = if (blindScheduleEdited) BlindSpeed.CUSTOM else blindSpeed
        val effectiveLevels = if (blindScheduleEdited) blindLevels else emptyList()

        val req = CreateTournamentRequest(
            name = cleanName,
            config = TournamentConfig(
                variant = variant,
                tableSize = tableSize,
                minPlayers = minP,
                maxPlayers = maxP,
                startingStack = stack,
                buyinChips = buyin,
                startMode = startMode,
                scheduledStartMs = if (startMode == TournamentStartMode.SCHEDULED) scheduledStartMs else null,
                entryMode = entryMode,
                maxReentries = maxReentries,
                lateRegLevels = lateRegLevels,
                rebuyLevels = rebuyLevels,
                rebuyChips = rebuyChips,
                addonChips = addonChips,
                addonCostChips = addonCost,
                bountyMode = bountyMode,
                bountyChips = bountyChips,
                blindSpeed = effectiveSpeed,
                blindLevels = effectiveLevels,
                payoutScheme = payoutScheme,
                actionClockMs = actionClockSecs.toLong() * 1000L,
                timebankInitialMs = timebankSecs.toLong().coerceIn(0L, 120L) * 1000L,
                timebankMaxChips = timebankMaxChips.coerceIn(0, 10),
                requireApproval = requireApproval,
                clubPoolEntryBps = if (canUseClubPool) poolBpsToSend else null,
            ),
        )

        submitting = true
        scope.launch {
            api.createTournament(session.serverUrl, session.accessToken, club.clubId, req)
                .onSuccess { created ->
                    submitting = false
                    onCreated(created)
                }
                .onFailure { err ->
                    submitting = false
                    errorMessage = err.userFriendlyMessage("Failed to create tournament")
                }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!submitting) onDismiss() },
        sheetState = sheetState,
        containerColor = PokerColors.SurfaceDark,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            // Pinned Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Host Tournament",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = PokerColors.TextPrimary,
                    )
                    Text(
                        text = "${club.name} • Play Chips Only",
                        style = MaterialTheme.typography.labelSmall,
                        color = PokerColors.Gold,
                    )
                }
                IconButton(onClick = onDismiss, enabled = !submitting) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = PokerColors.TextMuted)
                }
            }

            // Pinned Error Banner
            TopMessageBanner(
                message = errorMessage,
                tone = TopBannerTone.ERROR,
                onDismiss = { errorMessage = null },
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Quick Templates
                SheetSectionLabel("QUICK TEMPLATES")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TournamentTemplate.entries.forEach { tpl ->
                        FilterChip(
                            selected = selectedTemplate == tpl,
                            onClick = { applyTemplate(tpl) },
                            label = { Text(tpl.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PokerColors.Gold,
                                selectedLabelColor = Color(0xFF1A1304),
                                containerColor = PokerColors.SurfaceElevated,
                                labelColor = PokerColors.TextPrimary,
                            ),
                        )
                    }
                }

                // Name & Variant
                TournamentTextField(
                    value = name,
                    onValueChange = { if (it.length <= 64) name = it },
                    label = "Tournament Name",
                    supporting = "${name.trim().length}/64",
                )

                SheetSectionLabel("GAME & FORMAT")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Nlh" to "NLH", "Plo4" to "PLO4", "Roe" to "ROE").forEach { (wire, label) ->
                        ChoiceChipPill(
                            label = label,
                            selected = variant.equals(wire, ignoreCase = true),
                            onClick = { variant = wire },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Start Mode
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TournamentStartMode.entries.forEach { mode ->
                        ChoiceChipPill(
                            label = mode.label,
                            selected = startMode == mode,
                            onClick = { startMode = mode },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                AnimatedVisibility(visible = startMode == TournamentStartMode.SCHEDULED) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { pickScheduledDateTime() },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, PokerColors.Gold.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.Schedule, contentDescription = null, tint = PokerColors.Gold, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(dateFmt.format(Date(scheduledStartMs)), color = PokerColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf("+15m" to 15L, "+30m" to 30L, "+1h" to 60L, "+2h" to 120L, "+1d" to 1440L).forEach { (lbl, mins) ->
                                FilterChip(
                                    selected = false,
                                    onClick = { scheduledStartMs = System.currentTimeMillis() + mins * 60_000L },
                                    label = { Text(lbl, fontSize = 11.5.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = PokerColors.SurfaceElevated,
                                        labelColor = PokerColors.Gold,
                                    ),
                                )
                            }
                        }
                    }
                }

                // Table Size & Field Size
                SheetSectionLabel("TABLE SIZE & FIELD (MAX $maxCap)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 6, 8, 9).forEach { sz ->
                        ChoiceChipPill(
                            label = "$sz-max",
                            selected = tableSize == sz,
                            onClick = { tableSize = sz },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TournamentTextField(
                        value = minPlayersText,
                        onValueChange = { minPlayersText = it.filter(Char::isDigit).take(3) },
                        label = "Min Players",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                    TournamentTextField(
                        value = maxPlayersText,
                        onValueChange = { maxPlayersText = it.filter(Char::isDigit).take(3) },
                        label = "Max Players",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                }

                // Starting Stack & Buy-in
                SheetSectionLabel("CHIPS & ENTRY")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TournamentTextField(
                        value = startingStackText,
                        onValueChange = {
                            startingStackText = it.filter(Char::isDigit).take(9)
                            rebuildPreviewIfAuto(stack = startingStackText.toLongOrNull() ?: 5000L)
                        },
                        label = "Starting Stack",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                    TournamentTextField(
                        value = buyinText,
                        onValueChange = { buyinText = it.filter(Char::isDigit).take(9) },
                        label = "Buy-In (Play Chips)",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                }

                // Entry Mode
                SheetSectionLabel("ENTRY MODE")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TournamentEntryMode.entries.forEach { mode ->
                        ChoiceChipPill(
                            label = when (mode) {
                                TournamentEntryMode.FREEZEOUT -> "Freezeout"
                                TournamentEntryMode.REENTRY -> "Re-entry"
                                TournamentEntryMode.REBUY_ADDON -> "Rebuy"
                            },
                            selected = entryMode == mode,
                            onClick = { entryMode = mode },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TournamentTextField(
                        value = lateRegLevelsText,
                        onValueChange = { lateRegLevelsText = it.filter(Char::isDigit).take(2) },
                        label = "Late Reg Lvls",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                    if (entryMode == TournamentEntryMode.REENTRY) {
                        TournamentTextField(
                            value = maxReentriesText,
                            onValueChange = { maxReentriesText = it.filter(Char::isDigit).take(2) },
                            label = "Max Re-entries",
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.weight(1f),
                        )
                    } else if (entryMode == TournamentEntryMode.REBUY_ADDON) {
                        TournamentTextField(
                            value = rebuyLevelsText,
                            onValueChange = { rebuyLevelsText = it.filter(Char::isDigit).take(2) },
                            label = "Rebuy Lvls",
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                AnimatedVisibility(visible = entryMode == TournamentEntryMode.REBUY_ADDON) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TournamentTextField(
                            value = rebuyChipsText,
                            onValueChange = { rebuyChipsText = it.filter(Char::isDigit).take(9) },
                            label = "Rebuy Chips",
                            keyboardType = KeyboardType.Number,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TournamentTextField(
                                value = addonChipsText,
                                onValueChange = { addonChipsText = it.filter(Char::isDigit).take(9) },
                                label = "Add-on Chips",
                                keyboardType = KeyboardType.Number,
                                modifier = Modifier.weight(1f),
                            )
                            TournamentTextField(
                                value = addonCostText,
                                onValueChange = { addonCostText = it.filter(Char::isDigit).take(9) },
                                label = "Add-on Cost",
                                keyboardType = KeyboardType.Number,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // Bounty Mode
                SheetSectionLabel("BOUNTY MODE")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BountyMode.entries.forEach { bm ->
                        ChoiceChipPill(
                            label = bm.label,
                            selected = bountyMode == bm,
                            onClick = { bountyMode = bm },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                AnimatedVisibility(visible = bountyMode != BountyMode.NONE) {
                    TournamentTextField(
                        value = bountyChipsText,
                        onValueChange = { bountyChipsText = it.filter(Char::isDigit).take(9) },
                        label = "Bounty Chips per Entry",
                        keyboardType = KeyboardType.Number,
                        supporting = if (bountyMode == BountyMode.PROGRESSIVE) {
                            "50% locks immediately, 50% added to eliminator's bounty"
                        } else {
                            "Full bounty awarded on knockout"
                        },
                    )
                }

                // Blind Speed & Editable Schedule Preview
                SheetSectionLabel("BLIND STRUCTURE")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(BlindSpeed.DEEPSTACK, BlindSpeed.REGULAR, BlindSpeed.TURBO, BlindSpeed.HYPER).forEach { sp ->
                        ChoiceChipPill(
                            label = sp.label,
                            selected = !blindScheduleEdited && blindSpeed == sp,
                            onClick = {
                                blindSpeed = sp
                                blindScheduleEdited = false
                                blindLevels = generatePreviewBlindLevels(sp, startingStackText.toLongOrNull() ?: 5000L, bigBlindAnte)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Big Blind Ante (BBA)", color = PokerColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Switch(
                        checked = bigBlindAnte,
                        onCheckedChange = { checked ->
                            bigBlindAnte = checked
                            blindLevels = if (blindScheduleEdited) {
                                blindLevels.map { if (it.isBreak || it.ante <= 0L) it else it.copy(bigBlindAnte = checked) }
                            } else {
                                generatePreviewBlindLevels(blindSpeed, startingStackText.toLongOrNull() ?: 5000L, checked)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF1A1304),
                            checkedTrackColor = PokerColors.Gold,
                        ),
                    )
                }
                Surface(
                    color = PokerColors.SurfaceElevated.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showBlindPreview = !showBlindPreview },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (blindScheduleEdited) {
                                "Custom Schedule (${blindLevels.size} rows)"
                            } else {
                                "Preview Schedule (${blindSpeed.defaultDurationSecs / 60}m levels)"
                            },
                            color = PokerColors.Gold,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Icon(
                            if (showBlindPreview) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = PokerColors.Gold,
                        )
                    }
                }
                AnimatedVisibility(visible = showBlindPreview) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(PokerColors.DeepBg.copy(alpha = 0.7f))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        blindLevels.take(12).forEachIndexed { idx, lvl ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (lvl.isBreak) {
                                    Text(
                                        text = "BREAK",
                                        color = PokerColors.SignalFair,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                } else {
                                    Text(
                                        text = "L${lvl.level}: ${formatBlindsSummary(lvl.smallBlind, lvl.bigBlind, lvl.ante, lvl.bigBlindAnte)}",
                                        color = PokerColors.TextPrimary,
                                        fontSize = 11.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "${lvl.durationSecs / 60}m",
                                        color = PokerColors.Gold,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "−",
                                        color = PokerColors.TextMuted,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clickable {
                                                val nextDur = (lvl.durationSecs - 60L).coerceAtLeast(60L)
                                                blindLevels = blindLevels.toMutableList().also {
                                                    it[idx] = lvl.copy(durationSecs = nextDur)
                                                }
                                                blindScheduleEdited = true
                                            }
                                            .padding(horizontal = 6.dp),
                                    )
                                    Text(
                                        text = "+",
                                        color = PokerColors.Gold,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clickable {
                                                val nextDur = (lvl.durationSecs + 60L).coerceAtMost(3600L)
                                                blindLevels = blindLevels.toMutableList().also {
                                                    it[idx] = lvl.copy(durationSecs = nextDur)
                                                }
                                                blindScheduleEdited = true
                                            }
                                            .padding(horizontal = 6.dp),
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = {
                                    blindLevels = blindLevels + BlindLevel(
                                        level = 0,
                                        smallBlind = 0L,
                                        bigBlind = 0L,
                                        ante = 0L,
                                        bigBlindAnte = false,
                                        durationSecs = 300L,
                                        isBreak = true,
                                    )
                                    blindScheduleEdited = true
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = PokerColors.Gold, modifier = Modifier.size(14.dp))
                                Text("Add Break", color = PokerColors.Gold, fontSize = 11.5.sp)
                            }
                            if (blindScheduleEdited) {
                                TextButton(
                                    onClick = {
                                        blindScheduleEdited = false
                                        blindLevels = generatePreviewBlindLevels(blindSpeed, startingStackText.toLongOrNull() ?: 5000L, bigBlindAnte)
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text("Reset Default", color = PokerColors.TextMuted, fontSize = 11.5.sp)
                                }
                            }
                        }
                    }
                }

                // Payout Scheme
                SheetSectionLabel("CHIP PRIZE SPLIT")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        "WinnerTakeAll" to "Winner Take All",
                        "Top2" to "Top 2",
                        "Top3" to "Top 3",
                        "Top15Pct" to "Top 15%",
                        "Top20Pct" to "Top 20%",
                        "Custom" to "Custom",
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = selectedPayoutKind == key,
                            onClick = { selectedPayoutKind = key },
                            label = { Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PokerColors.Gold,
                                selectedLabelColor = Color(0xFF1A1304),
                                containerColor = PokerColors.SurfaceElevated,
                                labelColor = PokerColors.TextPrimary,
                            ),
                        )
                    }
                }
                AnimatedVisibility(visible = selectedPayoutKind == "Custom") {
                    TournamentTextField(
                        value = customPayoutText,
                        onValueChange = { customPayoutText = it },
                        label = "Weights (basis points, sum = 10,000)",
                        supporting = "Example: 5000,3000,2000 for 50% / 30% / 20%",
                    )
                }
                val previewScheme = resolvePayoutScheme().getOrNull()
                if (previewScheme != null && prizePoolPerEntry > 0L) {
                    val estPool = prizePoolPerEntry * previewMaxPlayers.toLong()
                    val split = computePayoutPreviewChips(estPool, previewMaxPlayers, previewScheme)
                    if (split.isNotEmpty()) {
                        Text(
                            text = "Est. Virtual Prize Pool (${previewMaxPlayers} entries): ${nf.format(estPool)} • " +
                                split.take(4).joinToString(" / ") { "#${it.first} ${nf.format(it.second)}" } +
                                if (split.size > 4) " / …" else "",
                            color = PokerColors.TextMuted,
                            fontSize = 11.sp,
                        )
                    }
                }

                // Action Clock & Timebank
                SheetSectionLabel("CLOCK & TIMEBANK")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Off", 15 to "15s", 20 to "20s", 30 to "30s", 45 to "45s").forEach { (secs, lbl) ->
                        ChoiceChipPill(
                            label = lbl,
                            selected = actionClockSecs == secs,
                            onClick = { actionClockSecs = secs },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Timebank: ${timebankSecs}s", color = PokerColors.TextPrimary, fontSize = 12.sp)
                        Slider(
                            value = timebankSecs.toFloat(),
                            onValueChange = { timebankSecs = (it / 5f).toInt() * 5 },
                            valueRange = 0f..120f,
                            colors = SliderDefaults.colors(thumbColor = PokerColors.Gold, activeTrackColor = PokerColors.Gold),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Chips: $timebankMaxChips", color = PokerColors.TextPrimary, fontSize = 12.sp)
                        Slider(
                            value = timebankMaxChips.toFloat(),
                            onValueChange = { timebankMaxChips = it.toInt() },
                            valueRange = 0f..10f,
                            steps = 9,
                            colors = SliderDefaults.colors(thumbColor = PokerColors.Gold, activeTrackColor = PokerColors.Gold),
                        )
                    }
                }

                // Registration Approval
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Require Director Approval", color = PokerColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text("Players enter Pending until approved by Owner/Manager", color = PokerColors.TextMuted, fontSize = 11.sp)
                    }
                    Switch(
                        checked = requireApproval,
                        onCheckedChange = { requireApproval = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF1A1304),
                            checkedTrackColor = PokerColors.Gold,
                        ),
                    )
                }

                // Optional Club Pool (Play Chips) — strictly gated by RemoteConfig + Owner/Manager
                if (canUseClubPool) {
                    HorizontalDivider(color = PokerColors.SurfaceElevated)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Club Pool (Play Chips)", color = PokerColors.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("Owner & Manager private • Max ${remoteConfig.tables.clubPoolMaxBps / 100}%", color = PokerColors.TextMuted, fontSize = 11.sp)
                        }
                        Switch(
                            checked = clubPoolEnabled,
                            onCheckedChange = {
                                clubPoolEnabled = it
                                if (it && clubPoolBps == 0) clubPoolBps = 500
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF1A1304),
                                checkedTrackColor = PokerColors.Gold,
                            ),
                        )
                    }
                    AnimatedVisibility(visible = clubPoolEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            val pctLabel = String.format(Locale.US, "%.1f%%", clubPoolBps / 100.0)
                            Text("Per-entry allocation: $pctLabel (${nf.format(clubPoolPerEntry)} play chips)", color = PokerColors.TextPrimary, fontSize = 12.sp)
                            Slider(
                                value = clubPoolBps.toFloat(),
                                onValueChange = { clubPoolBps = ((it / 50f).toInt() * 50).coerceIn(0, remoteConfig.tables.clubPoolMaxBps.coerceAtMost(1000)) },
                                valueRange = 0f..remoteConfig.tables.clubPoolMaxBps.coerceAtMost(1000).toFloat(),
                                colors = SliderDefaults.colors(thumbColor = PokerColors.Gold, activeTrackColor = PokerColors.Gold),
                            )
                        }
                    }
                }

                // Per-Entry Breakdown Summary
                Card(
                    colors = CardDefaults.cardColors(containerColor = PokerColors.DeepBg),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PokerColors.GoldSoft),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("PER-ENTRY BREAKDOWN (PLAY CHIPS)", color = PokerColors.Gold, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Virtual Prize Pool", color = PokerColors.TextMuted, fontSize = 12.sp)
                            Text(nf.format(prizePoolPerEntry), color = PokerColors.SignalGood, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        if (bountyMode != BountyMode.NONE) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Bounty Share", color = PokerColors.TextMuted, fontSize = 12.sp)
                                Text(nf.format(previewBountyPerEntry), color = PokerColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (canUseClubPool && clubPoolEnabled && clubPoolPerEntry > 0L) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Club Pool (Private)", color = PokerColors.TextMuted, fontSize = 12.sp)
                                Text(nf.format(clubPoolPerEntry), color = PokerColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            text = "Hosting meter: 1 credit / active table-hour (stops automatically as tables break).",
                            color = PokerColors.TextMuted,
                            fontSize = 10.5.sp,
                        )
                    }
                }
            }

            // Pinned Submit Button
            Surface(
                color = PokerColors.SurfaceDark,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Button(
                    enabled = !submitting,
                    onClick = { submitCreate() },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PokerColors.Gold,
                        contentColor = Color(0xFF1A1304),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                        .height(50.dp),
                ) {
                    if (submitting) {
                        CircularProgressIndicator(
                            color = Color(0xFF1A1304),
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Creating…", fontWeight = FontWeight.Bold)
                    } else {
                        Text("Create Tournament", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetSectionLabel(text: String) {
    Text(
        text = text,
        color = PokerColors.Gold,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.7.sp,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun ChoiceChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (selected) PokerColors.Gold else PokerColors.SurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) PokerColors.Gold else Color(0x28FFFFFF),
        ),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = if (selected) Color(0xFF1A1304) else PokerColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TournamentTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    supporting: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp) },
        singleLine = true,
        supportingText = supporting?.let { { Text(it, color = PokerColors.TextMuted, fontSize = 10.5.sp) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = PokerColors.TextPrimary,
            unfocusedTextColor = PokerColors.TextPrimary,
            focusedBorderColor = PokerColors.Gold,
            unfocusedBorderColor = PokerColors.SurfaceElevated,
            focusedLabelColor = PokerColors.Gold,
            unfocusedLabelColor = PokerColors.TextMuted,
            cursorColor = PokerColors.Gold,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}
