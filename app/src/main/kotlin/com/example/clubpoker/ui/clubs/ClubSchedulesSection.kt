package com.example.clubpoker.ui.clubs

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.data.CLUB_SCHEDULE_BLIND_PRESETS
import com.example.clubpoker.data.CLUB_SCHEDULE_SEAT_OPTIONS
import com.example.clubpoker.data.ClubGameSchedule
import com.example.clubpoker.data.CreateClubScheduleRequest
import com.example.clubpoker.data.UserPreferencesStore
import com.example.clubpoker.data.buildAddToCalendarIntent
import com.example.clubpoker.data.buildScheduleQuickTimeOptions
import com.example.clubpoker.data.defaultNextFridayNinePmMs
import com.example.clubpoker.data.detectDstTransitionNote
import com.example.clubpoker.data.formatAutoScheduleTitle
import com.example.clubpoker.data.formatScheduleSubtitle
import com.example.clubpoker.data.formatScheduleTime
import com.example.clubpoker.data.formatShortTzAbbrev
import com.example.clubpoker.data.formatSmartEventTime
import com.example.clubpoker.data.formatUtcOffset
import com.example.clubpoker.data.friendlyTimeZoneCityLabel
import com.example.clubpoker.data.resolveSafeTimeZone
import com.example.clubpoker.data.validateClubScheduleInput
import com.example.clubpoker.data.filterVisibleClubSchedules
import com.example.clubpoker.ui.common.NumericOutlinedTextField
import com.example.clubpoker.ui.common.PokerHairlineDivider
import com.example.clubpoker.ui.common.PokerPillTone
import com.example.clubpoker.ui.common.PokerPrimaryButton
import com.example.clubpoker.ui.common.PokerSheetDragHandle
import com.example.clubpoker.ui.common.PokerStatusPill
import com.example.clubpoker.ui.common.PokerSurfaceCard
import com.example.clubpoker.ui.common.TimezonePickerSheet
import com.example.clubpoker.ui.common.pokerFilterChipBorder
import com.example.clubpoker.ui.common.pokerFilterChipColors
import com.example.clubpoker.ui.common.pokerOutlinedTextFieldColors
import com.example.clubpoker.ui.common.tabularNumbers
import com.example.clubpoker.ui.theme.PokerColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

@Composable
internal fun UpcomingGamesSection(
    schedules: List<ClubGameSchedule>,
    canManage: Boolean,
    busyScheduleIds: Set<Long>,
    onScheduleGame: () -> Unit,
    onEdit: (ClubGameSchedule) -> Unit = {},
    onRsvp: (scheduleId: Long, status: String) -> Unit,
    onCancel: (scheduleId: Long) -> Unit,
    onLaunchTable: (ClubGameSchedule) -> Unit = {},
    onJoinLaunchedTable: (tableId: Long, tableName: String) -> Unit = { _, _ -> },
) {
    val visibleSchedules = remember(schedules) { filterVisibleClubSchedules(schedules) }
    if (visibleSchedules.isEmpty() && !canManage) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(PokerColors.Gold.copy(alpha = 0.14f))
                        .border(1.dp, PokerColors.BorderGold.copy(alpha = 0.55f), androidx.compose.foundation.shape.CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = PokerColors.Gold,
                        modifier = Modifier.size(15.dp),
                    )
                }
                Text(
                    text = "UPCOMING GAMES",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = PokerColors.GoldBright,
                    letterSpacing = 0.8.sp,
                )
                if (visibleSchedules.isNotEmpty()) {
                    PokerStatusPill(text = visibleSchedules.size.toString(), tone = PokerPillTone.GOLD)
                }
            }
            if (canManage) {
                OutlinedButton(
                    onClick = onScheduleGame,
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("club_schedule_create_btn"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, PokerColors.BorderGold),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = PokerColors.SurfaceDark,
                        contentColor = PokerColors.GoldBright,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Schedule Game",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }

        if (visibleSchedules.isEmpty()) {
            PokerSurfaceCard(contentPadding = PaddingValues(14.dp)) {
                Text(
                    text = "No upcoming games scheduled yet. Tap 'Schedule Game' to collect Play Chips RSVPs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PokerColors.TextMuted,
                )
            }
        } else {
            visibleSchedules.forEach { schedule ->
                ClubScheduleCard(
                    schedule = schedule,
                    isBusy = schedule.id in busyScheduleIds,
                    onEdit = { onEdit(schedule) },
                    onRsvp = { status -> onRsvp(schedule.id, status) },
                    onCancel = { onCancel(schedule.id) },
                    onLaunchTable = { onLaunchTable(schedule) },
                    onJoinLaunchedTable = { tid -> onJoinLaunchedTable(tid, schedule.title) },
                )
            }
        }
    }
}

@Composable
private fun ClubScheduleCard(
    schedule: ClubGameSchedule,
    isBusy: Boolean,
    onEdit: () -> Unit = {},
    onRsvp: (String) -> Unit,
    onCancel: () -> Unit,
    onLaunchTable: () -> Unit,
    onJoinLaunchedTable: (Long) -> Unit = {},
) {
    var confirmCancel by remember { mutableStateOf(false) }
    val cardContext = LocalContext.current
    val smartTime = remember(schedule.scheduledStartMs, schedule.timezone) {
        formatSmartEventTime(schedule.scheduledStartMs, schedule.timezone)
    }
    val subtitle = remember(schedule.variant, schedule.smallBlind, schedule.bigBlind, schedule.maxSeats) {
        formatScheduleSubtitle(schedule)
    }
    val countSummary = "${schedule.inCount}/${schedule.maxSeats} In \u00b7 ${schedule.maybeCount} Maybe"

    if (confirmCancel) {
        AlertDialog(
            onDismissRequest = { confirmCancel = false },
            containerColor = PokerColors.SheetBg,
            title = {
                Text(
                    text = "Cancel Scheduled Game?",
                    color = PokerColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = "Cancel \"${schedule.title}\"? Existing RSVPs (${schedule.inCount} In) will be removed.",
                    color = PokerColors.TextMuted,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmCancel = false
                        onCancel()
                    },
                ) {
                    Text(
                        text = "Cancel Game",
                        color = PokerColors.SignalPoor,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmCancel = false }) {
                    Text(text = "Keep", color = PokerColors.TextMuted)
                }
            },
        )
    }

    PokerSurfaceCard(
        accentBorder = true,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.testTag("club_schedule_card_${schedule.id}"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = schedule.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = PokerColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = PokerColors.Gold,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = smartTime.primaryLocalLabel,
                            style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                            fontWeight = FontWeight.Bold,
                            color = PokerColors.GoldBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (schedule.isLive) {
                            PokerStatusPill(text = "LIVE NOW", tone = PokerPillTone.LIVE, leadingDot = true)
                        } else if (schedule.isWeekly) {
                            PokerStatusPill(text = "Weekly", tone = PokerPillTone.LIVE)
                        }
                    }
                    if (smartTime.countdownLabel != null || smartTime.hostZoneNote != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            smartTime.countdownLabel?.let { cd ->
                                PokerStatusPill(text = cd, tone = PokerPillTone.GOLD)
                            }
                            smartTime.hostZoneNote?.let { hostNote ->
                                PokerStatusPill(
                                    text = hostNote,
                                    tone = PokerPillTone.NEUTRAL,
                                    icon = Icons.Default.Public,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                            }
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                        color = PokerColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    IconButton(
                        onClick = {
                            val calDesc = buildString {
                                append(subtitle)
                                schedule.resolvedInviteUrl?.takeIf { it.isNotBlank() }?.let { url ->
                                    append("\n\nRSVP on Ace Kicker: $url")
                                }
                            }
                            val intent = buildAddToCalendarIntent(
                                title = schedule.title,
                                description = calDesc,
                                startMs = schedule.scheduledStartMs,
                                timezoneId = schedule.timezone,
                                isWeekly = schedule.isWeekly,
                            )
                            runCatching { cardContext.startActivity(intent) }
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("club_schedule_calendar_${schedule.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Event,
                            contentDescription = "Add to calendar",
                            tint = PokerColors.TextMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    if (schedule.canManage) {
                        IconButton(
                            onClick = { confirmCancel = true },
                            enabled = !isBusy,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("club_schedule_cancel_${schedule.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Cancel scheduled game",
                                tint = PokerColors.SignalPoor.copy(alpha = 0.9f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Gold Share & Edit + Launch action strip
            val shareUrl = schedule.resolvedInviteUrl
            if (!shareUrl.isNullOrBlank() || schedule.canManage) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!shareUrl.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = {
                                val text = buildString {
                                    append("Join \"${schedule.title}\" on Ace Kicker!\n")
                                    append("${subtitle} • ${smartTime.shareLabel}\n")
                                    append("${schedule.inCount}/${schedule.maxSeats} In — RSVP here:\n")
                                    append(shareUrl)
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                cardContext.startActivity(
                                    Intent.createChooser(sendIntent, "Share game invite"),
                                )
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, PokerColors.BorderGold),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = PokerColors.Gold.copy(alpha = 0.12f),
                                contentColor = PokerColors.GoldBright,
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("club_schedule_share_${schedule.id}"),
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share game invite", modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    if (schedule.canManage && !schedule.isLive) {
                        OutlinedButton(
                            onClick = onEdit,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, PokerColors.BorderGold),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = PokerColors.DeepBg,
                                contentColor = PokerColors.Gold,
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("club_schedule_edit_${schedule.id}"),
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit scheduled game", modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Edit", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    val liveTid = schedule.launchedTableId
                    if (liveTid != null && liveTid > 0L) {
                        OutlinedButton(
                            onClick = { onJoinLaunchedTable(liveTid) },
                            enabled = !isBusy,
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("club_schedule_join_${schedule.id}"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, PokerColors.BorderEmerald),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = PokerColors.EmeraldAction,
                                contentColor = Color.White,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Join Table",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    } else if (schedule.canManage) {
                        OutlinedButton(
                            onClick = onLaunchTable,
                            enabled = !isBusy,
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("club_schedule_launch_${schedule.id}"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, PokerColors.BorderEmerald),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color(0x28167A52),
                                contentColor = PokerColors.SignalGood,
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Launch",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            PokerHairlineDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = countSummary,
                    style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                )
                schedule.viewerRsvp?.let { active ->
                    val statusLabel = when (active) {
                        "in" -> "You're In"
                        "maybe" -> "Maybe"
                        "out" -> "Out"
                        else -> ""
                    }
                    if (statusLabel.isNotEmpty()) {
                        PokerStatusPill(
                            text = statusLabel,
                            tone = when (active) {
                                "in" -> PokerPillTone.LIVE
                                "maybe" -> PokerPillTone.GOLD
                                else -> PokerPillTone.DANGER
                            },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RsvpPillButton(
                    label = "I'm In",
                    selected = schedule.viewerRsvp == "in",
                    selectedColor = PokerColors.EmeraldAction,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("club_rsvp_in_${schedule.id}"),
                    onClick = { onRsvp("in") },
                )
                RsvpPillButton(
                    label = "Maybe",
                    selected = schedule.viewerRsvp == "maybe",
                    selectedColor = PokerColors.Gold,
                    selectedTextColor = PokerColors.OnGold,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("club_rsvp_maybe_${schedule.id}"),
                    onClick = { onRsvp("maybe") },
                )
                RsvpPillButton(
                    label = "Out",
                    selected = schedule.viewerRsvp == "out",
                    selectedColor = PokerColors.CrimsonFold,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("club_rsvp_out_${schedule.id}"),
                    onClick = { onRsvp("out") },
                )
            }
        }
    }
}

@Composable
private fun RsvpPillButton(
    label: String,
    selected: Boolean,
    selectedColor: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    selectedTextColor: Color = Color.White,
    onClick: () -> Unit,
) {
    val bgColor = if (selected) selectedColor else PokerColors.DeepBg
    val fgColor = if (selected) selectedTextColor else PokerColors.TextMuted
    val borderColor = if (selected) selectedColor else PokerColors.BorderSubtle

    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bgColor)
            .border(if (selected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(999.dp))
            .clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            Icon(
                imageVector = if (label == "Out") Icons.Default.Close else Icons.Default.Check,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = fgColor,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CreateClubScheduleSheet(
    clubId: Long,
    clubName: String,
    initialSchedule: ClubGameSchedule? = null,
    isSubmitting: Boolean,
    submitError: String? = null,
    onClearSubmitError: () -> Unit = {},
    onSubmit: (CreateClubScheduleRequest) -> Unit,
    onDismiss: () -> Unit,
) {
    val isEditing = initialSchedule != null
    val sheetKey = initialSchedule?.id
    val context = LocalContext.current
    val userPrefs = remember(context) { UserPreferencesStore(context) }
    val saved = remember { userPrefs.loadTableCreationDefaults() }
    val lastUsedClubTz = remember(clubId) { userPrefs.getClubScheduleTimezone(clubId) }
    val deviceTz = remember { TimeZone.getDefault() }
    var selectedTzId by remember(clubId, sheetKey) {
        mutableStateOf(initialSchedule?.timezone ?: lastUsedClubTz ?: deviceTz.id)
    }
    var showTzPicker by remember { mutableStateOf(false) }
    val selectedTz = remember(selectedTzId) { resolveSafeTimeZone(selectedTzId) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val dismissInput: () -> Unit = {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    val initialVariant = initialSchedule?.variant?.uppercase(Locale.US) ?: saved.variant.wireValue
    val defaultSb = initialSchedule?.smallBlind?.coerceAtLeast(1L) ?: saved.smallBlind.coerceAtLeast(1L)
    val defaultBb = initialSchedule?.bigBlind?.coerceAtLeast(defaultSb) ?: saved.bigBlind.coerceAtLeast(defaultSb)
    val defaultSeats = initialSchedule?.maxSeats?.takeIf { it in 2..9 }
        ?: if (saved.maxSeats in CLUB_SCHEDULE_SEAT_OPTIONS) saved.maxSeats else 9
    val initialStartMs = remember(sheetKey, selectedTz.id) {
        initialSchedule?.scheduledStartMs ?: defaultNextFridayNinePmMs(timeZone = selectedTz)
    }
    val quickTimes = remember(selectedTz.id) { buildScheduleQuickTimeOptions(timeZone = selectedTz) }

    var variant by remember(sheetKey) { mutableStateOf(initialVariant) }
    var maxSeats by remember(sheetKey) { mutableIntStateOf(defaultSeats) }
    var smallBlind by remember(sheetKey) { mutableLongStateOf(defaultSb) }
    var bigBlind by remember(sheetKey) { mutableLongStateOf(defaultBb) }
    var customBlindsExpanded by remember(sheetKey) {
        mutableStateOf(
            CLUB_SCHEDULE_BLIND_PRESETS.none { (sb, bb) -> sb == defaultSb && bb == defaultBb },
        )
    }
    var smallBlindText by remember(sheetKey) { mutableStateOf(defaultSb.toString()) }
    var bigBlindText by remember(sheetKey) { mutableStateOf(defaultBb.toString()) }
    var hasEditedBigBlind by remember(sheetKey) {
        mutableStateOf(defaultBb != defaultSb * 2L)
    }
    var scheduledStartMs by remember(sheetKey) { mutableLongStateOf(initialStartMs) }
    var title by remember(sheetKey) {
        mutableStateOf(
            initialSchedule?.title ?: formatAutoScheduleTitle(initialStartMs, initialVariant, timeZone = selectedTz),
        )
    }
    var hasEditedTitle by remember(sheetKey) { mutableStateOf(initialSchedule != null) }
    var repeatWeekly by remember(sheetKey) { mutableStateOf(initialSchedule?.isWeekly == true) }
    var localError by remember(sheetKey) { mutableStateOf<String?>(null) }
    var dstWarningNote by remember(sheetKey) { mutableStateOf<String?>(null) }

    val clearErrors: () -> Unit = {
        localError = null
        if (submitError != null) onClearSubmitError()
    }

    val formattedDate = remember(scheduledStartMs, selectedTz.id) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).apply { timeZone = selectedTz }.format(Date(scheduledStartMs))
    }
    val formattedTime = remember(scheduledStartMs, selectedTz.id) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).apply { timeZone = selectedTz }.format(Date(scheduledStartMs))
    }
    val previewSmartTime = remember(scheduledStartMs, selectedTz.id) {
        formatSmartEventTime(scheduledStartMs, selectedTz.id, viewerTimeZone = deviceTz)
    }

    val textFieldColors = pokerOutlinedTextFieldColors()

    val displayError = localError ?: submitError

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PokerColors.SheetBg,
        dragHandle = { PokerSheetDragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .pointerInput(Unit) { detectTapGestures(onTap = { dismissInput() }) }
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isEditing) "Edit Scheduled Game" else "Schedule Game",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                )
                Text(
                    text = "$clubName \u2022 Play Chips RSVPs (No Cash Value)",
                    style = MaterialTheme.typography.bodySmall,
                    color = PokerColors.Gold,
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    hasEditedTitle = true
                    title = it.take(80)
                    clearErrors()
                },
                label = { Text("Game Title") },
                placeholder = { Text(formatAutoScheduleTitle(scheduledStartMs, variant, timeZone = selectedTz)) },
                trailingIcon = {
                    if (title.isNotEmpty()) {
                        IconButton(onClick = {
                            hasEditedTitle = true
                            title = ""
                            clearErrors()
                        }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear game title",
                                tint = PokerColors.TextMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = textFieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            // Variant chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf("NLH", "PLO4", "PLO5", "ROE").forEach { v ->
                    FilterChip(
                        selected = variant == v,
                        onClick = {
                            dismissInput()
                            variant = v
                            if (!hasEditedTitle) {
                                title = formatAutoScheduleTitle(scheduledStartMs, v, timeZone = selectedTz)
                            }
                            clearErrors()
                        },
                        label = { Text(v, maxLines = 1, softWrap = false) },
                        colors = pokerFilterChipColors(),
                        border = pokerFilterChipBorder(variant == v),
                    )
                }
            }

            // Seats chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Seats:", style = MaterialTheme.typography.labelLarge, color = PokerColors.TextMuted)
                CLUB_SCHEDULE_SEAT_OPTIONS.forEach { seats ->
                    FilterChip(
                        selected = maxSeats == seats,
                        onClick = {
                            dismissInput()
                            maxSeats = seats
                            clearErrors()
                        },
                        label = { Text("$seats-Max", maxLines = 1, softWrap = false) },
                        colors = pokerFilterChipColors(),
                        border = pokerFilterChipBorder(maxSeats == seats),
                    )
                }
            }

            // Blinds presets + collapsible Custom SB/BB
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Blinds:", style = MaterialTheme.typography.labelLarge, color = PokerColors.TextMuted)
                    CLUB_SCHEDULE_BLIND_PRESETS.forEach { (sb, bb) ->
                        val chipSelected = !customBlindsExpanded && smallBlind == sb && bigBlind == bb
                        FilterChip(
                            selected = chipSelected,
                            onClick = {
                                dismissInput()
                                customBlindsExpanded = false
                                smallBlind = sb
                                bigBlind = bb
                                smallBlindText = sb.toString()
                                bigBlindText = bb.toString()
                                hasEditedBigBlind = false
                                clearErrors()
                            },
                            label = { Text("$sb/$bb", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium.tabularNumbers()) },
                            colors = pokerFilterChipColors(),
                            border = pokerFilterChipBorder(chipSelected),
                        )
                    }
                    val isCustomSelected = customBlindsExpanded ||
                        CLUB_SCHEDULE_BLIND_PRESETS.none { (sb, bb) -> sb == smallBlind && bb == bigBlind }
                    FilterChip(
                        selected = isCustomSelected,
                        onClick = {
                            dismissInput()
                            customBlindsExpanded = !customBlindsExpanded
                            if (customBlindsExpanded) {
                                smallBlindText = smallBlind.toString()
                                bigBlindText = bigBlind.toString()
                                hasEditedBigBlind = bigBlind != smallBlind * 2L
                            }
                            clearErrors()
                        },
                        label = { Text("Custom", maxLines = 1, softWrap = false) },
                        colors = pokerFilterChipColors(),
                        border = pokerFilterChipBorder(isCustomSelected),
                    )
                }

                if (customBlindsExpanded) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NumericOutlinedTextField(
                            value = smallBlindText,
                            onValueChange = { filtered ->
                                smallBlindText = filtered
                                filtered.toLongOrNull()?.takeIf { it > 0L }?.let { sb ->
                                    smallBlind = sb
                                    if (!hasEditedBigBlind) {
                                        val autoBb = sb * 2L
                                        bigBlind = autoBb
                                        bigBlindText = autoBb.toString()
                                    }
                                }
                                clearErrors()
                            },
                            label = "Small Blind",
                            imeAction = ImeAction.Next,
                            maxLength = 6,
                            modifier = Modifier.weight(1f),
                        )
                        NumericOutlinedTextField(
                            value = bigBlindText,
                            onValueChange = { filtered ->
                                hasEditedBigBlind = true
                                bigBlindText = filtered
                                filtered.toLongOrNull()?.takeIf { it > 0L }?.let { bb ->
                                    bigBlind = bb
                                }
                                clearErrors()
                            },
                            label = "Big Blind",
                            imeAction = ImeAction.Done,
                            onDone = dismissInput,
                            maxLength = 6,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Start Time quick chips + timezone pill + separate Date & Time buttons
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Start Time",
                        style = MaterialTheme.typography.labelLarge,
                        color = PokerColors.TextMuted,
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(PokerColors.Gold.copy(alpha = 0.14f))
                            .border(1.dp, PokerColors.Gold.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                            .clickable {
                                dismissInput()
                                showTzPicker = true
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = "Change timezone",
                            tint = PokerColors.Gold,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "${friendlyTimeZoneCityLabel(selectedTz.id)} · ${formatShortTzAbbrev(selectedTz, scheduledStartMs)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = PokerColors.Gold,
                            maxLines = 1,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    quickTimes.forEach { option ->
                        val selected = abs(scheduledStartMs - option.startMs) < 60_000L
                        FilterChip(
                            selected = selected,
                            onClick = {
                                dismissInput()
                                scheduledStartMs = option.startMs
                                dstWarningNote = null
                                if (!hasEditedTitle) {
                                    title = formatAutoScheduleTitle(option.startMs, variant, timeZone = selectedTz)
                                }
                                clearErrors()
                            },
                            label = { Text(option.label, maxLines = 1, softWrap = false) },
                            colors = pokerFilterChipColors(),
                            border = pokerFilterChipBorder(selected),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            dismissInput()
                            val cal = Calendar.getInstance(selectedTz).apply { timeInMillis = scheduledStartMs }
                            DatePickerDialog(
                                context,
                                { _, year, month, day ->
                                    val h = cal.get(Calendar.HOUR_OF_DAY)
                                    val m = cal.get(Calendar.MINUTE)
                                    val nextCal = Calendar.getInstance(selectedTz).apply {
                                        timeInMillis = scheduledStartMs
                                        set(Calendar.YEAR, year)
                                        set(Calendar.MONTH, month)
                                        set(Calendar.DAY_OF_MONTH, day)
                                    }
                                    dstWarningNote = detectDstTransitionNote(year, month, day, h, m, selectedTz)
                                    scheduledStartMs = nextCal.timeInMillis
                                    if (!hasEditedTitle) {
                                        title = formatAutoScheduleTitle(nextCal.timeInMillis, variant, timeZone = selectedTz)
                                    }
                                    clearErrors()
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH),
                            ).apply {
                                datePicker.minDate = System.currentTimeMillis() - 60_000L
                            }.show()
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PokerColors.BorderGold),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier.weight(1.2f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = PokerColors.Gold,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = formattedDate,
                            style = MaterialTheme.typography.labelLarge.tabularNumbers(),
                            color = PokerColors.TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            dismissInput()
                            val cal = Calendar.getInstance(selectedTz).apply { timeInMillis = scheduledStartMs }
                            TimePickerDialog(
                                context,
                                { _, hour, minute ->
                                    val y = cal.get(Calendar.YEAR)
                                    val mo = cal.get(Calendar.MONTH)
                                    val d = cal.get(Calendar.DAY_OF_MONTH)
                                    val nextCal = Calendar.getInstance(selectedTz).apply {
                                        timeInMillis = scheduledStartMs
                                        set(Calendar.HOUR_OF_DAY, hour)
                                        set(Calendar.MINUTE, minute)
                                        set(Calendar.SECOND, 0)
                                        set(Calendar.MILLISECOND, 0)
                                    }
                                    dstWarningNote = detectDstTransitionNote(y, mo, d, hour, minute, selectedTz)
                                    scheduledStartMs = nextCal.timeInMillis
                                    if (!hasEditedTitle) {
                                        title = formatAutoScheduleTitle(nextCal.timeInMillis, variant, timeZone = selectedTz)
                                    }
                                    clearErrors()
                                },
                                cal.get(Calendar.HOUR_OF_DAY),
                                cal.get(Calendar.MINUTE),
                                false,
                            ).show()
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PokerColors.BorderGold),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = PokerColors.Gold,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = formattedTime,
                            style = MaterialTheme.typography.labelLarge.tabularNumbers(),
                            color = PokerColors.TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
                if (previewSmartTime.isCrossTimezone) {
                    Text(
                        text = "Your time: ${previewSmartTime.primaryLocalLabel} (${formatUtcOffset(deviceTz, scheduledStartMs)})",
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
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PokerColors.SurfaceElevated.copy(alpha = 0.65f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Repeat weekly",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = PokerColors.TextPrimary,
                    )
                    Text(
                        text = "Rolls forward weekly after each session",
                        style = MaterialTheme.typography.bodySmall,
                        color = PokerColors.TextMuted,
                    )
                }
                Switch(
                    checked = repeatWeekly,
                    onCheckedChange = {
                        dismissInput()
                        repeatWeekly = it
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF1A1304),
                        checkedTrackColor = PokerColors.Gold,
                    ),
                )
            }

            if (displayError != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0x33B22A30)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = displayError,
                        color = Color(0xFFFFB4AB),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            PokerPrimaryButton(
                text = when {
                    isSubmitting && isEditing -> "Saving…"
                    isSubmitting -> "Scheduling…"
                    isEditing -> "Save Changes"
                    else -> "Schedule Game"
                },
                loading = isSubmitting,
                onClick = {
                    dismissInput()
                    val resolvedSb = if (customBlindsExpanded) smallBlindText.toLongOrNull() else smallBlind
                    val resolvedBb = if (customBlindsExpanded) bigBlindText.toLongOrNull() else bigBlind
                    val err = validateClubScheduleInput(
                        title = title,
                        smallBlind = resolvedSb,
                        bigBlind = resolvedBb,
                        maxSeats = maxSeats,
                        scheduledStartMs = scheduledStartMs,
                    )
                    if (err != null) {
                        localError = err
                        return@PokerPrimaryButton
                    }
                    localError = null
                    onClearSubmitError()
                    userPrefs.setClubScheduleTimezone(clubId, selectedTzId)
                    onSubmit(
                        CreateClubScheduleRequest(
                            title = title.trim(),
                            variant = variant,
                            smallBlind = resolvedSb!!,
                            bigBlind = resolvedBb!!,
                            maxSeats = maxSeats,
                            scheduledStartMs = scheduledStartMs,
                            recurrence = if (repeatWeekly) "weekly" else "once",
                            timezone = selectedTzId,
                        ),
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("club_schedule_submit_btn"),
            )

            Spacer(modifier = Modifier.height(12.dp))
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
                if (!hasEditedTitle) {
                    title = formatAutoScheduleTitle(
                        scheduledStartMs,
                        variant,
                        timeZone = resolveSafeTimeZone(newId),
                    )
                }
            },
            onDismiss = { showTzPicker = false },
        )
    }
}
