package com.example.clubpoker.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.data.CURATED_POKER_TIMEZONES
import com.example.clubpoker.data.PokerTimeZoneOption
import com.example.clubpoker.data.formatShortTzAbbrev
import com.example.clubpoker.data.formatUtcOffset
import com.example.clubpoker.data.friendlyTimeZoneCityLabel
import com.example.clubpoker.data.timeZoneCountryKeywords
import com.example.clubpoker.ui.theme.PokerColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimezonePickerSheet(
    selectedTimezoneId: String,
    referenceTimeMs: Long = System.currentTimeMillis(),
    lastUsedClubTimezoneId: String? = null,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val deviceTz = remember { TimeZone.getDefault() }

    val quickOptions = remember(deviceTz.id, lastUsedClubTimezoneId) {
        val list = mutableListOf<Triple<PokerTimeZoneOption, String?, Boolean>>()
        val seen = mutableSetOf<String>()
        list += Triple(
            PokerTimeZoneOption(deviceTz.id, friendlyTimeZoneCityLabel(deviceTz.id), deviceTz.id),
            "Device",
            true,
        )
        seen += deviceTz.id.lowercase(Locale.US)
        if (!lastUsedClubTimezoneId.isNullOrBlank() && lastUsedClubTimezoneId.lowercase(Locale.US) !in seen) {
            list += Triple(
                PokerTimeZoneOption(
                    lastUsedClubTimezoneId,
                    friendlyTimeZoneCityLabel(lastUsedClubTimezoneId),
                    lastUsedClubTimezoneId,
                ),
                "Club last",
                false,
            )
            seen += lastUsedClubTimezoneId.lowercase(Locale.US)
        }
        CURATED_POKER_TIMEZONES.forEach { opt ->
            if (opt.id.lowercase(Locale.US) !in seen) {
                list += Triple(opt, null, false)
                seen += opt.id.lowercase(Locale.US)
            }
        }
        list
    }

    val allSearchable = remember {
        TimeZone.getAvailableIDs()
            .filter { it.contains('/') || it == "UTC" }
            .sorted()
            .map { id ->
                PokerTimeZoneOption(
                    id = id,
                    cityLabel = friendlyTimeZoneCityLabel(id),
                    regionHint = id,
                )
            }
    }

    val trimmed = query.trim().lowercase(Locale.US)
    val filteredAll = remember(trimmed, referenceTimeMs) {
        if (trimmed.isEmpty()) {
            emptyList()
        } else {
            allSearchable.filter { opt ->
                val tz = TimeZone.getTimeZone(opt.id)
                val offset = formatUtcOffset(tz, referenceTimeMs).lowercase(Locale.US)
                val abbrev = formatShortTzAbbrev(tz, referenceTimeMs).lowercase(Locale.US)
                opt.id.lowercase(Locale.US).contains(trimmed) ||
                    timeZoneCountryKeywords(opt.id).contains(trimmed) ||
                    opt.cityLabel.lowercase(Locale.US).contains(trimmed) ||
                    opt.regionHint.lowercase(Locale.US).contains(trimmed) ||
                    offset.contains(trimmed) ||
                    abbrev.contains(trimmed)
            }.take(60)
        }
    }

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
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Public,
                    contentDescription = null,
                    tint = PokerColors.Gold,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Select Timezone",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                )
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(48) },
                placeholder = { Text("Search country, city, IST, UTC+5...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = PokerColors.TextMuted,
                        modifier = Modifier.size(18.dp),
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                                tint = PokerColors.TextMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = pokerOutlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (trimmed.isEmpty()) {
                    item {
                        Text(
                            text = "QUICK PICKS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = PokerColors.Gold,
                            letterSpacing = 0.8.sp,
                        )
                    }
                    items(quickOptions, key = { "quick_${it.first.id}" }) { (opt, badge, _) ->
                        TimezoneRow(
                            option = opt,
                            badge = badge,
                            referenceTimeMs = referenceTimeMs,
                            selected = opt.id.equals(selectedTimezoneId, ignoreCase = true),
                            onClick = { onSelect(opt.id) },
                        )
                    }
                } else if (filteredAll.isEmpty()) {
                    item {
                        Text(
                            text = "No timezones matched \"$query\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = PokerColors.TextMuted,
                            modifier = Modifier.padding(vertical = 16.dp),
                        )
                    }
                } else {
                    items(filteredAll, key = { "all_${it.id}" }) { opt ->
                        val badge = when {
                            opt.id.equals(deviceTz.id, ignoreCase = true) -> "Device"
                            !lastUsedClubTimezoneId.isNullOrBlank() && opt.id.equals(lastUsedClubTimezoneId, ignoreCase = true) -> "Club last"
                            else -> null
                        }
                        TimezoneRow(
                            option = opt,
                            badge = badge,
                            referenceTimeMs = referenceTimeMs,
                            selected = opt.id.equals(selectedTimezoneId, ignoreCase = true),
                            onClick = { onSelect(opt.id) },
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun TimezoneRow(
    option: PokerTimeZoneOption,
    badge: String?,
    referenceTimeMs: Long,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val tz = remember(option.id) { TimeZone.getTimeZone(option.id) }
    val abbrev = remember(option.id, referenceTimeMs) { formatShortTzAbbrev(tz, referenceTimeMs) }
    val offset = remember(option.id, referenceTimeMs) { formatUtcOffset(tz, referenceTimeMs) }
    val liveClock = remember(option.id) {
        SimpleDateFormat("h:mm a", Locale.US).apply { timeZone = tz }.format(Date())
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) PokerColors.Gold.copy(alpha = 0.14f) else PokerColors.SurfaceDark)
            .border(
                BorderStroke(
                    width = if (selected) 1.25.dp else 1.dp,
                    color = if (selected) PokerColors.Gold else PokerColors.BorderSubtle,
                ),
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = option.cityLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) PokerColors.Gold else PokerColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (badge != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(PokerColors.Gold.copy(alpha = 0.16f))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = badge,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = PokerColors.Gold,
                        )
                    }
                }
            }
            Text(
                text = "${option.regionHint} · $abbrev ($offset)",
                style = MaterialTheme.typography.labelSmall,
                color = PokerColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = liveClock,
                style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                fontWeight = FontWeight.Bold,
                color = if (selected) PokerColors.GoldBright else PokerColors.TextPrimary,
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = PokerColors.Gold,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
