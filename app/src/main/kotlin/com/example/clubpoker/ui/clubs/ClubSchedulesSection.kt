package com.example.clubpoker.ui.clubs

import android.app.DatePickerDialog
import android.app.TimePickerDialog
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.data.ClubGameSchedule
import com.example.clubpoker.data.CreateClubScheduleRequest
import com.example.clubpoker.data.formatScheduleSubtitle
import com.example.clubpoker.data.formatScheduleTime
import com.example.clubpoker.ui.theme.PokerColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
internal fun UpcomingGamesSection(
    schedules: List<ClubGameSchedule>,
    canManage: Boolean,
    busyScheduleIds: Set<Long>,
    onScheduleGame: () -> Unit,
    onRsvp: (scheduleId: Long, status: String) -> Unit,
    onCancel: (scheduleId: Long) -> Unit,
) {
    if (schedules.isEmpty() && !canManage) return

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
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = PokerColors.Gold,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "UPCOMING GAMES",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = PokerColors.Gold,
                    letterSpacing = 0.8.sp,
                )
            }
            if (canManage) {
                OutlinedButton(
                    onClick = onScheduleGame,
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("club_schedule_create_btn"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, PokerColors.Gold.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = PokerColors.SurfaceDark,
                        contentColor = PokerColors.Gold,
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "+ Schedule Game",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }

        if (schedules.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, PokerColors.SurfaceElevated),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "No upcoming games scheduled yet. Tap '+ Schedule Game' to collect Play Chips RSVPs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PokerColors.TextMuted,
                    modifier = Modifier.padding(12.dp),
                )
            }
        } else {
            schedules.forEach { schedule ->
                ClubScheduleCard(
                    schedule = schedule,
                    isBusy = schedule.id in busyScheduleIds,
                    onRsvp = { status -> onRsvp(schedule.id, status) },
                    onCancel = { onCancel(schedule.id) },
                )
            }
        }
    }
}

@Composable
private fun ClubScheduleCard(
    schedule: ClubGameSchedule,
    isBusy: Boolean,
    onRsvp: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val timeLabel = remember(schedule.scheduledStartMs) {
        formatScheduleTime(schedule.scheduledStartMs)
    }
    val subtitle = remember(schedule.variant, schedule.smallBlind, schedule.bigBlind, schedule.maxSeats) {
        formatScheduleSubtitle(schedule)
    }
    val countSummary = "${schedule.inCount}/${schedule.maxSeats} In \u00b7 ${schedule.maybeCount} Maybe"

    Card(
        colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, PokerColors.Gold.copy(alpha = 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("club_schedule_card_${schedule.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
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
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = PokerColors.Gold,
                        )
                        if (schedule.isWeekly) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(PokerColors.EmeraldAction.copy(alpha = 0.25f))
                                    .border(
                                        1.dp,
                                        PokerColors.SignalGood.copy(alpha = 0.55f),
                                        RoundedCornerShape(999.dp),
                                    )
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                            ) {
                                Text(
                                    text = "Weekly",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PokerColors.SignalGood,
                                )
                            }
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = PokerColors.TextMuted,
                    )
                }
                if (schedule.canManage) {
                    IconButton(
                        onClick = onCancel,
                        enabled = !isBusy,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("club_schedule_cancel_${schedule.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Cancel scheduled game",
                            tint = PokerColors.CrimsonFold.copy(alpha = 0.9f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = countSummary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PokerColors.TextPrimary,
                )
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
                    selectedTextColor = Color(0xFF1A1304),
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
    val bgColor = if (selected) selectedColor else PokerColors.SurfaceElevated
    val fgColor = if (selected) selectedTextColor else PokerColors.TextMuted
    val borderColor = if (selected) selectedColor else PokerColors.TextMuted.copy(alpha = 0.25f)

    Box(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(999.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = fgColor,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CreateClubScheduleSheet(
    clubName: String,
    isSubmitting: Boolean,
    onSubmit: (CreateClubScheduleRequest) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember { mutableStateOf("Friday Night Play Chips") }
    var variant by remember { mutableStateOf("NLH") }
    var selectedPreset by remember { mutableStateOf("1/2") }
    var smallBlindText by remember { mutableStateOf("1") }
    var bigBlindText by remember { mutableStateOf("2") }
    var maxSeats by remember { mutableIntStateOf(9) }
    var repeatWeekly by remember { mutableStateOf(false) }
    var scheduledStartMs by remember { mutableLongStateOf(defaultNextFridayNinePmMs()) }

    val formattedDateTime = remember(scheduledStartMs) {
        SimpleDateFormat("EEE, MMM d \u00b7 h:mm a", Locale.getDefault()).format(Date(scheduledStartMs))
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = PokerColors.Gold,
        unfocusedBorderColor = PokerColors.SurfaceElevated,
        focusedTextColor = PokerColors.TextPrimary,
        unfocusedTextColor = PokerColors.TextPrimary,
        focusedLabelColor = PokerColors.Gold,
        unfocusedLabelColor = PokerColors.TextMuted,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PokerColors.SurfaceDark,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Schedule Game",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = PokerColors.TextPrimary,
            )
            Text(
                text = "Invite $clubName members to RSVP with Play Chips. No cash value.",
                style = MaterialTheme.typography.bodySmall,
                color = PokerColors.TextMuted,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(64) },
                label = { Text("Game title") },
                singleLine = true,
                colors = textFieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Variant",
                    style = MaterialTheme.typography.labelMedium,
                    color = PokerColors.Gold,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("NLH", "PLO4", "ROE").forEach { v ->
                        FilterChip(
                            selected = variant == v,
                            onClick = { variant = v },
                            label = { Text(v) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PokerColors.Gold.copy(alpha = 0.25f),
                                selectedLabelColor = PokerColors.Gold,
                                labelColor = PokerColors.TextMuted,
                            ),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Blinds (Play Chips)",
                    style = MaterialTheme.typography.labelMedium,
                    color = PokerColors.Gold,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("1/2" to (1L to 2L), "2/5" to (2L to 5L), "5/10" to (5L to 10L)).forEach { (label, pair) ->
                        FilterChip(
                            selected = selectedPreset == label,
                            onClick = {
                                selectedPreset = label
                                smallBlindText = pair.first.toString()
                                bigBlindText = pair.second.toString()
                            },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PokerColors.EmeraldAction.copy(alpha = 0.3f),
                                selectedLabelColor = PokerColors.SignalGood,
                                labelColor = PokerColors.TextMuted,
                            ),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = smallBlindText,
                        onValueChange = {
                            smallBlindText = it.filter(Char::isDigit).take(6)
                            selectedPreset = ""
                        },
                        label = { Text("Small Blind") },
                        singleLine = true,
                        colors = textFieldColors,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = bigBlindText,
                        onValueChange = {
                            bigBlindText = it.filter(Char::isDigit).take(6)
                            selectedPreset = ""
                        },
                        label = { Text("Big Blind") },
                        singleLine = true,
                        colors = textFieldColors,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Max Seats",
                    style = MaterialTheme.typography.labelMedium,
                    color = PokerColors.Gold,
                    fontWeight = FontWeight.Bold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(6, 9).forEach { seats ->
                        FilterChip(
                            selected = maxSeats == seats,
                            onClick = { maxSeats = seats },
                            label = { Text("$seats-max") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PokerColors.Gold.copy(alpha = 0.25f),
                                selectedLabelColor = PokerColors.Gold,
                                labelColor = PokerColors.TextMuted,
                            ),
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    val cal = Calendar.getInstance().apply { timeInMillis = scheduledStartMs }
                    DatePickerDialog(
                        context,
                        { _, year, month, day ->
                            val nextCal = Calendar.getInstance().apply {
                                timeInMillis = scheduledStartMs
                                set(Calendar.YEAR, year)
                                set(Calendar.MONTH, month)
                                set(Calendar.DAY_OF_MONTH, day)
                            }
                            TimePickerDialog(
                                context,
                                { _, hour, minute ->
                                    nextCal.set(Calendar.HOUR_OF_DAY, hour)
                                    nextCal.set(Calendar.MINUTE, minute)
                                    nextCal.set(Calendar.SECOND, 0)
                                    nextCal.set(Calendar.MILLISECOND, 0)
                                    scheduledStartMs = nextCal.timeInMillis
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
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, PokerColors.Gold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = PokerColors.Gold,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formattedDateTime,
                    color = PokerColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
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
                        text = "Keep this game on the club calendar every week",
                        style = MaterialTheme.typography.bodySmall,
                        color = PokerColors.TextMuted,
                    )
                }
                Switch(
                    checked = repeatWeekly,
                    onCheckedChange = { repeatWeekly = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF1A1304),
                        checkedTrackColor = PokerColors.Gold,
                    ),
                )
            }

            val sb = smallBlindText.toLongOrNull() ?: 1L
            val bb = bigBlindText.toLongOrNull() ?: 2L
            val canSubmit = title.isNotBlank() && sb > 0L && bb >= sb && !isSubmitting

            Button(
                onClick = {
                    onSubmit(
                        CreateClubScheduleRequest(
                            title = title.trim(),
                            variant = variant,
                            smallBlind = sb,
                            bigBlind = bb,
                            maxSeats = maxSeats,
                            scheduledStartMs = scheduledStartMs,
                            recurrence = if (repeatWeekly) "weekly" else "once",
                        ),
                    )
                },
                enabled = canSubmit,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PokerColors.Gold,
                    contentColor = Color(0xFF1A1304),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("club_schedule_submit_btn"),
            ) {
                Text(
                    text = if (isSubmitting) "Scheduling..." else "Post Game & Open RSVPs",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

private fun defaultNextFridayNinePmMs(): Long {
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 21)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        while (get(Calendar.DAY_OF_WEEK) != Calendar.FRIDAY || timeInMillis <= now.timeInMillis) {
            add(Calendar.DAY_OF_YEAR, 1)
        }
    }
    return target.timeInMillis
}
