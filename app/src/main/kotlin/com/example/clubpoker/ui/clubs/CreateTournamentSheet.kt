package com.example.clubpoker.ui.clubs

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Public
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
import com.example.clubpoker.data.UserPreferencesStore
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.data.computePayoutPreviewChips
import com.example.clubpoker.data.detectDstTransitionNote
import com.example.clubpoker.data.formatBlindsSummary
import com.example.clubpoker.data.formatShortTzAbbrev
import com.example.clubpoker.data.formatSmartEventTime
import com.example.clubpoker.data.formatUtcOffset
import com.example.clubpoker.data.friendlyTimeZoneCityLabel
import com.example.clubpoker.data.generatePreviewBlindLevels
import com.example.clubpoker.data.resolveSafeTimeZone
import com.example.clubpoker.data.userFriendlyMessage
import com.example.clubpoker.ui.common.TimezonePickerSheet
import java.util.TimeZone
import com.example.clubpoker.ui.common.TopBannerTone
import com.example.clubpoker.ui.common.TopMessageBanner
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class TournamentPreset(val label: String) {
    CLUB_MTT("Club MTT"),
    TURBO_REENTRY("Turbo Re-entry"),
    BOUNTY_PKO("Bounty PKO"),
}

private fun eligiblePayoutKinds(maxPlayers: Int): List<String> = when {
    maxPlayers <= 2 -> listOf("WinnerTakeAll")
    maxPlayers == 3 -> listOf("WinnerTakeAll", "Top2", "Custom")
    maxPlayers in 4..9 -> listOf("WinnerTakeAll", "Top2", "Top3", "Custom")
    else -> listOf("WinnerTakeAll", "Top2", "Top3", "Top15Pct", "Top20Pct", "Custom")
}

private fun defaultPayoutKind(maxPlayers: Int): String = when {
    maxPlayers <= 2 -> "WinnerTakeAll"
    maxPlayers <= 6 -> "Top2"
    maxPlayers <= 9 -> "Top3"
    else -> "Top15Pct"
}

private fun payoutKindLabel(key: String): String = when (key) {
    "WinnerTakeAll" -> "Winner Take All"
    "Top2" -> "Top 2"
    "Top3" -> "Top 3"
    "Top15Pct" -> "Top 15%"
    "Top20Pct" -> "Top 20%"
    else -> "Custom"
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
    val userPrefs = remember(context) { UserPreferencesStore(context) }
    val lastUsedClubTz = remember(club.clubId) { userPrefs.getClubScheduleTimezone(club.clubId) }
    val deviceTz = remember { TimeZone.getDefault() }
    var selectedTzId by remember(club.clubId) { mutableStateOf(lastUsedClubTz ?: deviceTz.id) }
    var showTzPicker by remember { mutableStateOf(false) }
    var dstWarningNote by remember { mutableStateOf<String?>(null) }
    val selectedTz = remember(selectedTzId) { resolveSafeTimeZone(selectedTzId) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val dateFmt = remember(selectedTz.id) {
        SimpleDateFormat("EEE, MMM d • h:mm a", Locale.US).apply { timeZone = selectedTz }
    }

    val maxCap = remoteConfig.tournaments.maxPlayers.coerceIn(2, 500)
    val maxTablesCap = remoteConfig.tournaments.maxTablesPerTournament.coerceAtLeast(1)
    val canUseClubPool = club.isAdminOrManager && remoteConfig.tables.clubPoolEnabled
    val maxPoolBps = remoteConfig.tables.clubPoolMaxBps.coerceIn(0, 1000)

    fun capForTableSize(sz: Int): Int = minOf(maxCap, sz * maxTablesCap).coerceAtLeast(2)

    var startMode by remember { mutableStateOf(TournamentStartMode.SNG) }
    var activePreset by remember { mutableStateOf<TournamentPreset?>(null) }
    var nameSeed by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf(pickTournamentPromoName(TournamentStartMode.SNG, null, 6, 0)) }
    var nameEditedByUser by remember { mutableStateOf(false) }
    var variant by remember { mutableStateOf("Nlh") }
    var scheduledStartMs by remember { mutableLongStateOf(System.currentTimeMillis() + 60L * 60_000L) }

    var tableSize by remember { mutableIntStateOf(6) }
    var multiTableSng by remember { mutableStateOf(false) }
    var minPlayersText by remember { mutableStateOf("2") }
    var maxPlayersText by remember { mutableStateOf(minOf(6, capForTableSize(6)).toString()) }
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
    var maxReentriesText by remember { mutableStateOf("0") }
    var lateRegLevelsText by remember { mutableStateOf("0") }
    var rebuyLevelsText by remember { mutableStateOf("4") }
    var rebuyChipsText by remember { mutableStateOf("10000") }
    var addonEnabled by remember { mutableStateOf(true) }
    var addonChipsText by remember { mutableStateOf("10000") }
    var addonCostText by remember { mutableStateOf("1000") }

    var bountyMode by remember { mutableStateOf(BountyMode.NONE) }
    var bountyChipsText by remember { mutableStateOf("0") }

    var selectedPayoutKind by remember { mutableStateOf("Top2") }
    var customPayoutText by remember { mutableStateOf("5000,3000,2000") }

    var showAdvanced by remember { mutableStateOf(false) }
    var actionClockSecs by remember { mutableIntStateOf(20) }
    var timebankSecs by remember { mutableIntStateOf(15) }
    var timebankMaxChips by remember { mutableIntStateOf(3) }
    var requireApproval by remember { mutableStateOf(false) }
    var allowGuestLink by remember { mutableStateOf(true) }

    var clubPoolEnabled by remember { mutableStateOf(false) }
    var clubPoolBps by remember { mutableIntStateOf(0) }

    var submitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val effectiveMaxCap = capForTableSize(tableSize)
    val effectiveMaxPlayers = if (startMode == TournamentStartMode.SNG && !multiTableSng) {
        minOf(tableSize, effectiveMaxCap)
    } else {
        (maxPlayersText.toIntOrNull() ?: minOf(tableSize, effectiveMaxCap)).coerceIn(2, effectiveMaxCap)
    }
    val showBounties = effectiveMaxPlayers > 2
    val effectiveBountyMode = if (showBounties) bountyMode else BountyMode.NONE
    val eligiblePayouts = eligiblePayoutKinds(effectiveMaxPlayers)
    val resolvedPayoutKind = if (selectedPayoutKind in eligiblePayouts) {
        selectedPayoutKind
    } else {
        defaultPayoutKind(effectiveMaxPlayers)
    }

    val previewBuyin = buyinText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
    val previewPoolBps = if (canUseClubPool && clubPoolEnabled) clubPoolBps.coerceIn(0, maxPoolBps) else 0
    val clubPoolPerEntry = (previewBuyin * previewPoolBps.toLong()) / 10_000L
    val previewBountyPerEntry = if (effectiveBountyMode == BountyMode.NONE) 0L else (bountyChipsText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L)
    val prizePoolPerEntry = (previewBuyin - clubPoolPerEntry - previewBountyPerEntry).coerceAtLeast(0L)

    fun rebuildPreviewIfAuto(
        speed: BlindSpeed = blindSpeed,
        stack: Long = startingStackText.toLongOrNull() ?: 5000L,
        bba: Boolean = bigBlindAnte,
    ) {
        if (!blindScheduleEdited) {
            blindLevels = generatePreviewBlindLevels(speed, stack.coerceAtLeast(100L), bba)
        }
    }

    fun applySngDefaults() {
        startMode = TournamentStartMode.SNG
        activePreset = null
        errorMessage = null
        blindScheduleEdited = false
        if (!nameEditedByUser) {
            name = pickTournamentPromoName(TournamentStartMode.SNG, null, 6, nameSeed)
        }
        tableSize = 6
        multiTableSng = false
        minPlayersText = "2"
        maxPlayersText = minOf(6, capForTableSize(6)).toString()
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

    fun applyPreset(preset: TournamentPreset) {
        activePreset = preset
        startMode = TournamentStartMode.SCHEDULED
        errorMessage = null
        blindScheduleEdited = false
        when (preset) {
            TournamentPreset.CLUB_MTT -> {
                if (!nameEditedByUser) name = pickTournamentPromoName(TournamentStartMode.SCHEDULED, preset, 9, nameSeed)
                scheduledStartMs = System.currentTimeMillis() + 60L * 60_000L
                tableSize = 9
                minPlayersText = "4"
                maxPlayersText = minOf(27, capForTableSize(9)).toString()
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
            TournamentPreset.TURBO_REENTRY -> {
                if (!nameEditedByUser) name = pickTournamentPromoName(TournamentStartMode.SCHEDULED, preset, 9, nameSeed)
                scheduledStartMs = System.currentTimeMillis() + 30L * 60_000L
                tableSize = 9
                minPlayersText = "4"
                maxPlayersText = minOf(27, capForTableSize(9)).toString()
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
            TournamentPreset.BOUNTY_PKO -> {
                if (!nameEditedByUser) name = pickTournamentPromoName(TournamentStartMode.SCHEDULED, preset, 9, nameSeed)
                scheduledStartMs = System.currentTimeMillis() + 60L * 60_000L
                tableSize = 9
                minPlayersText = "4"
                maxPlayersText = minOf(27, capForTableSize(9)).toString()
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
        }
    }

    fun pickScheduledDateTime() {
        val cal = Calendar.getInstance(selectedTz).apply { timeInMillis = scheduledStartMs }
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
                        dstWarningNote = detectDstTransitionNote(year, month, day, hour, minute, selectedTz)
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

    fun resolvePayoutScheme(): Result<PayoutScheme> = when (resolvedPayoutKind) {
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
                Result.failure(IllegalArgumentException("Custom prize weights must sum to 10,000 (currently ${weights.sum()})."))
            } else {
                Result.success(PayoutScheme.Custom(weights))
            }
        }
    }

    fun submitCreate() {
        errorMessage = null
        val cleanName = name.trim()
        if (cleanName.isEmpty() || cleanName.length > 64) {
            errorMessage = "Tournament name must be 1–64 characters."
            return
        }
        val minP: Int
        val maxP: Int
        if (startMode == TournamentStartMode.SNG && !multiTableSng) {
            minP = 2
            maxP = minOf(tableSize, effectiveMaxCap)
        } else {
            val parsedMin = minPlayersText.toIntOrNull()
            val parsedMax = maxPlayersText.toIntOrNull()
            if (parsedMin == null || parsedMin < 2) {
                errorMessage = "Minimum players must be at least 2."
                return
            }
            if (parsedMax == null || parsedMax < parsedMin || parsedMax > effectiveMaxCap) {
                errorMessage = "Max players must be between $parsedMin and $effectiveMaxCap."
                return
            }
            minP = parsedMin
            maxP = parsedMax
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

        val effectiveEntryMode = if (startMode == TournamentStartMode.SNG) TournamentEntryMode.FREEZEOUT else entryMode
        val lateRegLevels = if (startMode == TournamentStartMode.SNG) {
            0
        } else {
            (lateRegLevelsText.toIntOrNull() ?: 0).coerceAtLeast(0).also {
                if (effectiveEntryMode == TournamentEntryMode.REENTRY && it < 1) {
                    errorMessage = "Re-entry mode requires at least 1 late registration level."
                    return
                }
            }
        }
        val maxReentries = if (effectiveEntryMode == TournamentEntryMode.REENTRY) {
            (maxReentriesText.toIntOrNull() ?: 0).also {
                if (it < 1) {
                    errorMessage = "Re-entry mode requires at least 1 max re-entry."
                    return
                }
            }
        } else 0
        val rebuyLevels = if (effectiveEntryMode == TournamentEntryMode.REBUY_ADDON) {
            (rebuyLevelsText.toIntOrNull() ?: 0).also {
                if (it < 1) {
                    errorMessage = "Rebuy + Add-on mode requires at least 1 rebuy level."
                    return
                }
            }
        } else 0
        val rebuyChips = if (effectiveEntryMode == TournamentEntryMode.REBUY_ADDON) {
            (rebuyChipsText.toLongOrNull() ?: 0L).also {
                if (it <= 0L) {
                    errorMessage = "Rebuy chips must be greater than 0."
                    return
                }
            }
        } else 0L
        val addonChips = if (effectiveEntryMode == TournamentEntryMode.REBUY_ADDON && addonEnabled) {
            (addonChipsText.toLongOrNull() ?: 0L).coerceAtLeast(0L)
        } else 0L
        val addonCost = if (effectiveEntryMode == TournamentEntryMode.REBUY_ADDON && addonEnabled) {
            (addonCostText.toLongOrNull() ?: 0L).coerceAtLeast(0L)
        } else 0L
        if (addonCost > 0L && addonChips == 0L) {
            errorMessage = "Add-on chips must be greater than 0 when add-on cost is set."
            return
        }

        val submitBountyMode = if (maxP > 2) bountyMode else BountyMode.NONE
        val bountyChips = if (submitBountyMode != BountyMode.NONE) {
            (bountyChipsText.toLongOrNull() ?: 0L).also {
                if (it <= 0L) {
                    errorMessage = "Bounty chips must be greater than 0 when bounty mode is enabled."
                    return
                }
            }
        } else 0L

        val poolBpsToSend = if (canUseClubPool && clubPoolEnabled) clubPoolBps.coerceIn(0, maxPoolBps) else 0
        val poolPerEntry = (buyin * poolBpsToSend.toLong()) / 10_000L
        if (poolPerEntry + bountyChips > buyin) {
            errorMessage = "Club Pool (${nf.format(poolPerEntry)}) + Bounty (${nf.format(bountyChips)}) cannot exceed entry fee (${nf.format(buyin)})."
            return
        }
        val payoutScheme = resolvePayoutScheme().getOrElse {
            errorMessage = it.message ?: "Invalid prize distribution."
            return
        }

        val effectiveSpeed = if (blindScheduleEdited) BlindSpeed.CUSTOM else blindSpeed
        val effectiveLevels = if (blindScheduleEdited || !bigBlindAnte) blindLevels else emptyList()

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
                timezone = if (startMode == TournamentStartMode.SCHEDULED) selectedTzId else null,
                entryMode = effectiveEntryMode,
                maxReentries = maxReentries,
                lateRegLevels = lateRegLevels,
                rebuyLevels = rebuyLevels,
                rebuyChips = rebuyChips,
                addonChips = addonChips,
                addonCostChips = addonCost,
                bountyMode = submitBountyMode,
                bountyChips = bountyChips,
                blindSpeed = effectiveSpeed,
                blindLevels = effectiveLevels,
                payoutScheme = payoutScheme,
                actionClockMs = actionClockSecs.toLong() * 1000L,
                timebankInitialMs = if (actionClockSecs > 0) timebankSecs.toLong().coerceIn(0L, 120L) * 1000L else 0L,
                timebankMaxChips = if (actionClockSecs > 0) timebankMaxChips.coerceIn(0, 10) else 0,
                requireApproval = requireApproval,
                clubPoolEntryBps = if (canUseClubPool) poolBpsToSend else null,
                allowGuestLink = allowGuestLink,
            ),
        )

        submitting = true
        scope.launch {
            api.createTournament(session.serverUrl, session.accessToken, club.clubId, req)
                .onSuccess { created ->
                    if (startMode == TournamentStartMode.SCHEDULED) {
                        userPrefs.setClubScheduleTimezone(club.clubId, selectedTzId)
                    }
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
                // 1. Format (single source of truth) + format-scoped Quick Presets
                SheetSectionLabel("FORMAT")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChipPill(
                        label = "Sit & Go",
                        selected = startMode == TournamentStartMode.SNG,
                        onClick = {
                            if (startMode != TournamentStartMode.SNG) {
                                applySngDefaults()
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    ChoiceChipPill(
                        label = "Scheduled MTT",
                        selected = startMode == TournamentStartMode.SCHEDULED,
                        onClick = {
                            if (startMode != TournamentStartMode.SCHEDULED) {
                                applyPreset(TournamentPreset.CLUB_MTT)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    text = if (startMode == TournamentStartMode.SNG) {
                        "Starts automatically when full, or anytime the Director starts with 2+ players."
                    } else {
                        "Multi-table tournament starting at a scheduled date & time."
                    },
                    color = PokerColors.TextMuted,
                    fontSize = 11.5.sp,
                )

                AnimatedVisibility(visible = startMode == TournamentStartMode.SCHEDULED) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TournamentPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = activePreset == preset,
                                onClick = { applyPreset(preset) },
                                label = { Text(preset.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PokerColors.Gold,
                                    selectedLabelColor = Color(0xFF1A1304),
                                    containerColor = PokerColors.SurfaceElevated,
                                    labelColor = PokerColors.TextPrimary,
                                ),
                            )
                        }
                    }
                }

                // 2. Basics (Name, Variant, optional Scheduled Start Time)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TournamentTextField(
                        value = name,
                        onValueChange = {
                            if (it.length <= 64) {
                                name = it
                                nameEditedByUser = true
                            }
                        },
                        label = "Tournament Name",
                        supporting = "${name.trim().length}/64",
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            nameSeed += 1
                            nameEditedByUser = false
                            name = pickTournamentPromoName(startMode, activePreset, tableSize, nameSeed)
                        },
                        modifier = Modifier.padding(top = 8.dp),
                    ) {
                        Text("Shuffle", color = PokerColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                SheetSectionLabel("GAME")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Nlh" to "NLH", "Plo4" to "PLO4").forEach { (wire, label) ->
                        ChoiceChipPill(
                            label = label,
                            selected = variant.equals(wire, ignoreCase = true),
                            onClick = { variant = wire },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                AnimatedVisibility(visible = startMode == TournamentStartMode.SCHEDULED) {
                    val previewSmart = remember(scheduledStartMs, selectedTz.id) {
                        formatSmartEventTime(scheduledStartMs, selectedTz.id, viewerTimeZone = deviceTz)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            SheetSectionLabel("START TIME")
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(PokerColors.Gold.copy(alpha = 0.14f))
                                    .clickable { showTzPicker = true }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Default.Public, contentDescription = "Change timezone", tint = PokerColors.Gold, modifier = Modifier.size(13.dp))
                                Text(
                                    text = "${friendlyTimeZoneCityLabel(selectedTz.id)} · ${formatShortTzAbbrev(selectedTz, scheduledStartMs)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PokerColors.Gold,
                                    maxLines = 1,
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { pickScheduledDateTime() },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, PokerColors.Gold.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.Schedule, contentDescription = null, tint = PokerColors.Gold, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${dateFmt.format(Date(scheduledStartMs))} ${formatShortTzAbbrev(selectedTz, scheduledStartMs)}",
                                color = PokerColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (previewSmart.isCrossTimezone) {
                            Text(
                                text = "Your time: ${previewSmart.primaryLocalLabel} (${formatUtcOffset(deviceTz, scheduledStartMs)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = PokerColors.Gold,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        dstWarningNote?.let { note ->
                            Text(
                                text = note,
                                style = MaterialTheme.typography.bodySmall,
                                color = PokerColors.Gold.copy(alpha = 0.9f),
                            )
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf("+15m" to 15L, "+30m" to 30L, "+1h" to 60L, "+2h" to 120L, "+1d" to 1440L).forEach { (lbl, mins) ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        scheduledStartMs = System.currentTimeMillis() + mins * 60_000L
                                        dstWarningNote = null
                                    },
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

                // 3. Table & Field
                SheetSectionLabel(
                    if (startMode == TournamentStartMode.SNG && !multiTableSng) {
                        "TABLE SIZE"
                    } else {
                        "TABLE & FIELD (MAX $effectiveMaxCap)"
                    },
                )
                val sizeOptions = if (startMode == TournamentStartMode.SNG) listOf(2, 6, 8, 9) else listOf(6, 8, 9)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    sizeOptions.forEach { sz ->
                        ChoiceChipPill(
                            label = "$sz-max",
                            selected = tableSize == sz,
                            onClick = {
                                tableSize = sz
                                activePreset = null
                                val nextCap = capForTableSize(sz)
                                if (startMode == TournamentStartMode.SNG) {
                                    if (sz == 2 || nextCap <= sz) {
                                        multiTableSng = false
                                    }
                                    if (!multiTableSng) {
                                        minPlayersText = "2"
                                        val nextMax = minOf(sz, nextCap)
                                        maxPlayersText = nextMax.toString()
                                        selectedPayoutKind = defaultPayoutKind(nextMax)
                                    } else {
                                        val curMax = maxPlayersText.toIntOrNull() ?: minOf(sz * 2, nextCap)
                                        maxPlayersText = curMax.coerceIn(2, nextCap).toString()
                                    }
                                    if (!nameEditedByUser) {
                                        val clubShort = club.name.take(18).trim()
                                        name = if (sz == 2) "$clubShort Heads-Up" else "$clubShort ${sz}-Max SNG"
                                    }
                                } else {
                                    val curMax = maxPlayersText.toIntOrNull() ?: minOf(27, nextCap)
                                    maxPlayersText = curMax.coerceIn(2, nextCap).toString()
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                if (startMode == TournamentStartMode.SNG) {
                    val canMultiTable = tableSize > 2 && effectiveMaxCap > tableSize
                    if (canMultiTable) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Multi-Table Sit & Go",
                                color = PokerColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Switch(
                                checked = multiTableSng,
                                onCheckedChange = { checked ->
                                    multiTableSng = checked
                                    activePreset = null
                                    if (checked) {
                                        minPlayersText = "2"
                                        maxPlayersText = minOf(tableSize * 2, effectiveMaxCap).toString()
                                    } else {
                                        minPlayersText = "2"
                                        maxPlayersText = minOf(tableSize, effectiveMaxCap).toString()
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF1A1304),
                                    checkedTrackColor = PokerColors.Gold,
                                ),
                            )
                        }
                    }
                    if (!multiTableSng) {
                        Text(
                            text = "Single table • ${minOf(tableSize, effectiveMaxCap)} seats (auto-starts when full, or Director can start with 2+)",
                            color = PokerColors.TextMuted,
                            fontSize = 11.5.sp,
                        )
                    }
                }

                if (startMode == TournamentStartMode.SCHEDULED || multiTableSng) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TournamentTextField(
                            value = minPlayersText,
                            onValueChange = {
                                minPlayersText = it.filter(Char::isDigit).take(3)
                                activePreset = null
                            },
                            label = "Min Players",
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.weight(1f),
                        )
                        TournamentTextField(
                            value = maxPlayersText,
                            onValueChange = {
                                maxPlayersText = it.filter(Char::isDigit).take(3)
                                activePreset = null
                            },
                            label = "Max Players",
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // 4. Chips & Entry
                SheetSectionLabel("CHIPS & ENTRY")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TournamentTextField(
                        value = startingStackText,
                        onValueChange = {
                            startingStackText = it.filter(Char::isDigit).take(9)
                            activePreset = null
                            rebuildPreviewIfAuto(stack = startingStackText.toLongOrNull() ?: 5000L)
                        },
                        label = "Starting Stack",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                    TournamentTextField(
                        value = buyinText,
                        onValueChange = {
                            buyinText = it.filter(Char::isDigit).take(9)
                            activePreset = null
                        },
                        label = "Buy-In (Play Chips)",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                }

                AnimatedVisibility(visible = startMode == TournamentStartMode.SCHEDULED) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SheetSectionLabel("ENTRY MODE & LATE REG")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TournamentEntryMode.entries.forEach { mode ->
                                ChoiceChipPill(
                                    label = when (mode) {
                                        TournamentEntryMode.FREEZEOUT -> "Freezeout"
                                        TournamentEntryMode.REENTRY -> "Re-entry"
                                        TournamentEntryMode.REBUY_ADDON -> "Rebuy + Add-on"
                                    },
                                    selected = entryMode == mode,
                                    onClick = {
                                        entryMode = mode
                                        activePreset = null
                                        if (mode == TournamentEntryMode.REENTRY) {
                                            if ((lateRegLevelsText.toIntOrNull() ?: 0) < 1) lateRegLevelsText = "4"
                                            if ((maxReentriesText.toIntOrNull() ?: 0) < 1) maxReentriesText = "2"
                                        } else if (mode == TournamentEntryMode.REBUY_ADDON) {
                                            if ((rebuyLevelsText.toIntOrNull() ?: 0) < 1) rebuyLevelsText = "4"
                                            if ((rebuyChipsText.toLongOrNull() ?: 0L) <= 0L) {
                                                rebuyChipsText = startingStackText.ifBlank { "10000" }
                                            }
                                            if ((addonChipsText.toLongOrNull() ?: 0L) <= 0L) {
                                                addonChipsText = startingStackText.ifBlank { "10000" }
                                            }
                                            if ((addonCostText.toLongOrNull() ?: 0L) <= 0L) {
                                                addonCostText = buyinText.ifBlank { "1000" }
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TournamentTextField(
                                value = lateRegLevelsText,
                                onValueChange = {
                                    lateRegLevelsText = it.filter(Char::isDigit).take(2)
                                    activePreset = null
                                },
                                label = if (entryMode == TournamentEntryMode.FREEZEOUT) "Late Reg Lvls (0 = off)" else "Late Reg Lvls",
                                keyboardType = KeyboardType.Number,
                                modifier = Modifier.weight(1f),
                            )
                            if (entryMode == TournamentEntryMode.REENTRY) {
                                TournamentTextField(
                                    value = maxReentriesText,
                                    onValueChange = {
                                        maxReentriesText = it.filter(Char::isDigit).take(2)
                                        activePreset = null
                                    },
                                    label = "Max Re-entries",
                                    keyboardType = KeyboardType.Number,
                                    modifier = Modifier.weight(1f),
                                )
                            } else if (entryMode == TournamentEntryMode.REBUY_ADDON) {
                                TournamentTextField(
                                    value = rebuyLevelsText,
                                    onValueChange = {
                                        rebuyLevelsText = it.filter(Char::isDigit).take(2)
                                        activePreset = null
                                    },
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
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Allow Add-on",
                                        color = PokerColors.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Switch(
                                        checked = addonEnabled,
                                        onCheckedChange = { addonEnabled = it },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color(0xFF1A1304),
                                            checkedTrackColor = PokerColors.Gold,
                                        ),
                                    )
                                }
                                AnimatedVisibility(visible = addonEnabled) {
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
                        }
                    }
                }

                // 5. Bounties (hidden for 2-player Heads-Up)
                AnimatedVisibility(visible = showBounties) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SheetSectionLabel("BOUNTIES")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BountyMode.entries.forEach { bm ->
                                ChoiceChipPill(
                                    label = bm.label,
                                    selected = bountyMode == bm,
                                    onClick = {
                                        bountyMode = bm
                                        activePreset = null
                                        if (bm != BountyMode.NONE && (bountyChipsText.toLongOrNull() ?: 0L) <= 0L) {
                                            val defaultBounty = (((previewBuyin - clubPoolPerEntry).coerceAtLeast(1L)) * 4L / 10L).coerceAtLeast(1L)
                                            bountyChipsText = defaultBounty.toString()
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        AnimatedVisibility(visible = bountyMode != BountyMode.NONE) {
                            val maxAvail = (previewBuyin - clubPoolPerEntry).coerceAtLeast(0L)
                            val ruleHint = if (bountyMode == BountyMode.PROGRESSIVE) {
                                "50% locks immediately, 50% added to eliminator's bounty"
                            } else {
                                "Full bounty awarded on knockout"
                            }
                            TournamentTextField(
                                value = bountyChipsText,
                                onValueChange = {
                                    bountyChipsText = it.filter(Char::isDigit).take(9)
                                    activePreset = null
                                },
                                label = "Bounty Chips per Entry",
                                keyboardType = KeyboardType.Number,
                                supporting = "$ruleHint • Max ${nf.format(maxAvail)}",
                            )
                        }
                    }
                }

                // 6. Blind Structure
                SheetSectionLabel("BLIND STRUCTURE")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(BlindSpeed.DEEPSTACK, BlindSpeed.REGULAR, BlindSpeed.TURBO, BlindSpeed.HYPER).forEach { sp ->
                        ChoiceChipPill(
                            label = sp.label,
                            selected = !blindScheduleEdited && blindSpeed == sp,
                            onClick = {
                                blindSpeed = sp
                                blindScheduleEdited = false
                                activePreset = null
                                blindLevels = generatePreviewBlindLevels(sp, startingStackText.toLongOrNull() ?: 5000L, bigBlindAnte)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                val startStackNum = startingStackText.toLongOrNull()?.coerceAtLeast(1L) ?: 5000L
                val firstBb = blindLevels.firstOrNull { !it.isBreak }?.bigBlind?.coerceAtLeast(1L) ?: 50L
                val approxBbs = (startStackNum / firstBb).coerceAtLeast(1L)
                Text(
                    text = if (blindScheduleEdited) {
                        "Custom schedule • ${blindLevels.size} rows"
                    } else {
                        "~$approxBbs BB start • ${blindSpeed.defaultDurationSecs / 60}m levels"
                    },
                    color = PokerColors.TextMuted,
                    fontSize = 11.5.sp,
                )

                // 7. Chip Prize Split (dynamically filtered by effectiveMaxPlayers)
                SheetSectionLabel("CHIP PRIZE SPLIT")
                if (effectiveMaxPlayers <= 2) {
                    Surface(
                        color = PokerColors.SurfaceElevated.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Winner Take All (100% to 1st)",
                            color = PokerColors.TextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        eligiblePayouts.forEach { key ->
                            FilterChip(
                                selected = resolvedPayoutKind == key,
                                onClick = {
                                    selectedPayoutKind = key
                                    activePreset = null
                                },
                                label = { Text(payoutKindLabel(key), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PokerColors.Gold,
                                    selectedLabelColor = Color(0xFF1A1304),
                                    containerColor = PokerColors.SurfaceElevated,
                                    labelColor = PokerColors.TextPrimary,
                                ),
                            )
                        }
                    }
                    AnimatedVisibility(visible = resolvedPayoutKind == "Custom") {
                        TournamentTextField(
                            value = customPayoutText,
                            onValueChange = { customPayoutText = it },
                            label = "Weights (basis points, sum = 10,000)",
                            supporting = "Example: 5000,3000,2000 for 50% / 30% / 20%",
                        )
                    }
                }
                val previewScheme = resolvePayoutScheme().getOrNull()
                if (previewScheme != null && prizePoolPerEntry > 0L) {
                    val estPool = prizePoolPerEntry * effectiveMaxPlayers.toLong()
                    val split = computePayoutPreviewChips(estPool, effectiveMaxPlayers, previewScheme)
                    if (split.isNotEmpty()) {
                        Text(
                            text = "Est. Virtual Prize Pool ($effectiveMaxPlayers entries): ${nf.format(estPool)} • " +
                                split.take(4).joinToString(" / ") { "#${it.first} ${nf.format(it.second)}" } +
                                if (split.size > 4) " / …" else "",
                            color = PokerColors.TextMuted,
                            fontSize = 11.sp,
                        )
                    }
                }

                // 8. Collapsible Advanced Options
                val clockSummary = if (actionClockSecs == 0) "No clock" else "${actionClockSecs}s clock · ${timebankMaxChips}×${timebankSecs}s bank"
                val bbaSummary = if (bigBlindAnte) "BBA on" else "BBA off"
                val approvalSummary = if (requireApproval) "Approval req." else "Auto-approve"
                Surface(
                    color = PokerColors.SurfaceElevated.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAdvanced = !showAdvanced },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Advanced Options",
                                color = PokerColors.Gold,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "$clockSummary · $bbaSummary · $approvalSummary",
                                color = PokerColors.TextMuted,
                                fontSize = 11.sp,
                            )
                        }
                        Icon(
                            if (showAdvanced) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = PokerColors.Gold,
                        )
                    }
                }

                AnimatedVisibility(visible = showAdvanced) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(PokerColors.DeepBg.copy(alpha = 0.6f))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Big Blind Ante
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

                        // Preview & Edit Schedule
                        Surface(
                            color = PokerColors.SurfaceElevated.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showBlindPreview = !showBlindPreview },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (blindScheduleEdited) {
                                        "Edit Blind Schedule (${blindLevels.size} rows)"
                                    } else {
                                        "Preview & Edit Schedule (${blindSpeed.defaultDurationSecs / 60}m levels)"
                                    },
                                    color = PokerColors.Gold,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Icon(
                                    if (showBlindPreview) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = PokerColors.Gold,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        AnimatedVisibility(visible = showBlindPreview) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(PokerColors.DeepBg.copy(alpha = 0.8f))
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

                        // Action Clock & Timebank
                        SheetSectionLabel("ACTION CLOCK")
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
                        AnimatedVisibility(visible = actionClockSecs > 0) {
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

                        // Guest Invite Link Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Allow non-members via invite link", color = PokerColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Text("Guests can register via link and are invited to join your club", color = PokerColors.TextMuted, fontSize = 11.sp)
                            }
                            Switch(
                                checked = allowGuestLink,
                                onCheckedChange = { allowGuestLink = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF1A1304),
                                    checkedTrackColor = PokerColors.Gold,
                                ),
                            )
                        }
                    }
                }

                // 9. Optional Club Pool (Play Chips) — strictly gated by RemoteConfig + Owner/Manager
                if (canUseClubPool) {
                    HorizontalDivider(color = PokerColors.SurfaceElevated)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Club Pool (Play Chips)", color = PokerColors.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("Owner & Manager private • Max ${maxPoolBps / 100}%", color = PokerColors.TextMuted, fontSize = 11.sp)
                        }
                        Switch(
                            checked = clubPoolEnabled,
                            onCheckedChange = {
                                clubPoolEnabled = it
                                if (it && clubPoolBps == 0) clubPoolBps = minOf(500, maxPoolBps)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF1A1304),
                                checkedTrackColor = PokerColors.Gold,
                            ),
                        )
                    }
                    AnimatedVisibility(visible = clubPoolEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            val pctLabel = String.format(Locale.US, "%.1f%%", clubPoolBps.coerceIn(0, maxPoolBps) / 100.0)
                            Text("Per-entry allocation: $pctLabel (${nf.format(clubPoolPerEntry)} play chips)", color = PokerColors.TextPrimary, fontSize = 12.sp)
                            Slider(
                                value = clubPoolBps.coerceIn(0, maxPoolBps).toFloat(),
                                onValueChange = { clubPoolBps = ((it / 50f).toInt() * 50).coerceIn(0, maxPoolBps) },
                                valueRange = 0f..maxPoolBps.toFloat().coerceAtLeast(50f),
                                colors = SliderDefaults.colors(thumbColor = PokerColors.Gold, activeTrackColor = PokerColors.Gold),
                            )
                        }
                    }
                }

                // 10. Per-Entry Breakdown Summary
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
                        if (effectiveBountyMode != BountyMode.NONE) {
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

    if (showTzPicker) {
        TimezonePickerSheet(
            selectedTimezoneId = selectedTzId,
            referenceTimeMs = scheduledStartMs,
            lastUsedClubTimezoneId = lastUsedClubTz,
            onSelect = { newId ->
                selectedTzId = newId
                dstWarningNote = null
                showTzPicker = false
            },
            onDismiss = { showTzPicker = false },
        )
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

private fun pickTournamentPromoName(
    startMode: TournamentStartMode,
    preset: TournamentPreset?,
    tableSize: Int,
    seed: Int,
): String {
    val pool = when {
        startMode == TournamentStartMode.SNG && tableSize == 2 -> listOf(
            "Heads-Up Duel",
            "Ace vs Ace Showdown",
            "One-on-One Clash",
            "Pocket Rockets Duel",
        )
        startMode == TournamentStartMode.SNG -> listOf(
            "Evening Felt Sprint",
            "Velvet Table Clash",
            "Ace High Sit & Go",
            "Golden Chip Showdown",
            "Midnight Felt Express",
            "Crown Table SNG",
        )
        preset == TournamentPreset.TURBO_REENTRY -> listOf(
            "Turbo Reload Blitz",
            "Lightning Re-Entry",
            "After Hours Turbo",
            "Velocity Felt Frenzy",
        )
        preset == TournamentPreset.BOUNTY_PKO -> listOf(
            "Bounty Hunter Brawl",
            "Knockout Royale",
            "Headhunter Showdown",
            "PKO Takedown",
        )
        else -> listOf(
            "Grand Felt Championship",
            "Club Main Event",
            "Emerald Crown Classic",
            "Spotlight Showdown",
            "Royal Flush Invitational",
        )
    }
    return pool[Math.floorMod(seed, pool.size)]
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
