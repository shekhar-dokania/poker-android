package com.example.clubpoker.ui.common

import com.example.clubpoker.data.ApiHttpException
import com.example.clubpoker.data.DisplayNameCheckResponse
import com.example.clubpoker.data.userFriendlyMessage
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import com.example.clubpoker.data.UserProfileResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.launch

data class PokerAvatarPreset(
    val id: String,
    val label: String,
    val glyph: String,
    val bgStart: Color,
    val bgEnd: Color,
    val accentRim: Color,
)

object PokerAvatarCatalog {
    val presets: List<PokerAvatarPreset> = listOf(
        PokerAvatarPreset("shark", "Shark", "\uD83E\uDD88", Color(0xFF155E75), Color(0xFF0A2538), Color(0xFF38BDF8)),
        PokerAvatarPreset("fox", "Fox", "\uD83E\uDD8A", Color(0xFFB45309), Color(0xFF451A03), Color(0xFFFBBF24)),
        PokerAvatarPreset("lion", "Lion", "\uD83E\uDD81", Color(0xFFA16207), Color(0xFF3F2305), Color(0xFFFDE047)),
        PokerAvatarPreset("owl", "Owl", "\uD83E\uDD89", Color(0xFF4C1D95), Color(0xFF1E103C), Color(0xFFA78BFA)),
        PokerAvatarPreset("wolf", "Wolf", "\uD83D\uDC3A", Color(0xFF334155), Color(0xFF0F172A), Color(0xFF94A3B8)),
        PokerAvatarPreset("panda", "Panda", "\uD83D\uDC3C", Color(0xFF1E3A34), Color(0xFF091613), Color(0xFF6EE7B7)),
        PokerAvatarPreset("tiger", "Tiger", "\uD83D\uDC2F", Color(0xFFC2410C), Color(0xFF431407), Color(0xFFFB923C)),
        PokerAvatarPreset("bear", "Bear", "\uD83D\uDC3B", Color(0xFF78350F), Color(0xFF2B1206), Color(0xFFD97706)),
        PokerAvatarPreset("eagle", "Eagle", "\uD83E\uDD85", Color(0xFF1D4ED8), Color(0xFF0B1F54), Color(0xFF60A5FA)),
        PokerAvatarPreset("dragon", "Dragon", "\uD83D\uDC09", Color(0xFF047857), Color(0xFF022C22), Color(0xFF34D399)),
        PokerAvatarPreset("maverick", "Maverick", "\uD83E\uDD20", Color(0xFF92400E), Color(0xFF361804), Color(0xFFF59E0B)),
        PokerAvatarPreset("grinder", "Grinder", "\uD83D\uDD76\uFE0F", Color(0xFF374151), Color(0xFF111827), Color(0xFFD1D5DB)),
        PokerAvatarPreset("high_roller", "High Roller", "\uD83D\uDC51", Color(0xFF854D0E), Color(0xFF2D1703), Color(0xFFEAB308)),
        PokerAvatarPreset("gentleman", "Gentleman", "\uD83C\uDFA9", Color(0xFF312E81), Color(0xFF110F36), Color(0xFF818CF8)),
        PokerAvatarPreset("joker", "Joker", "\uD83C\uDCCF", Color(0xFF9F1239), Color(0xFF3B0718), Color(0xFFFB7185)),
        PokerAvatarPreset("gto_bot", "GTO Bot", "\uD83E\uDD16", Color(0xFF0F766E), Color(0xFF042F2E), Color(0xFF2DD4BF)),
    )

    private val byId: Map<String, PokerAvatarPreset> = presets.associateBy { it.id }

    fun find(avatarId: String?): PokerAvatarPreset? {
        val key = avatarId?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        return byId[key]
    }
}

/**
 * Renders a circular casino-styled avatar medallion for [avatarId], falling back cleanly
 * to 2-letter [displayName] initials if [avatarId] is null, blank, or unrecognized.
 */
@Composable
fun PokerAvatarBadge(
    avatarId: String?,
    displayName: String,
    size: Dp,
    modifier: Modifier = Modifier,
    fallbackText: String? = null,
    borderColor: Color? = null,
    borderWidth: Dp = 1.5.dp,
    bgFallback: Color = Color(0xFF132C24),
    initialColor: Color = PokerColors.TextPrimary,
) {
    val preset = remember(avatarId) { PokerAvatarCatalog.find(avatarId) }
    val effectiveBorder = borderColor ?: preset?.accentRim?.copy(alpha = 0.75f) ?: Color(0xFF2D594B)

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .then(
                if (preset != null) {
                    Modifier.background(
                        Brush.radialGradient(
                            colors = listOf(preset.bgStart, preset.bgEnd),
                        ),
                    )
                } else {
                    Modifier.background(bgFallback)
                },
            )
            .border(borderWidth, effectiveBorder, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (preset != null) {
            // Subtle inner specular highlight ring for a casino-medallion look
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f),
                    radius = (this.size.minDimension / 2f) - 2.5.dp.toPx(),
                    center = Offset(this.size.width / 2f, this.size.height / 2f),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
            val glyphSizeSp = (size.value * 0.54f).coerceIn(13f, 44f).sp
            Text(
                text = preset.glyph,
                fontSize = glyphSizeSp,
                textAlign = TextAlign.Center,
                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
            )
        } else {
            val initials = (fallbackText ?: displayName.trim().take(2).uppercase()).ifBlank { "?" }
            val fontSp = (size.value * 0.34f).coerceIn(10f, 24f).sp
            Text(
                text = initials,
                color = initialColor,
                fontSize = fontSp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvatarPickerBottomSheet(
    displayName: String,
    currentAvatarId: String?,
    onDismiss: () -> Unit,
    onSaveProfile: suspend (String, String?) -> Result<UserProfileResult>,
    onCheckDisplayName: (suspend (String) -> Result<DisplayNameCheckResponse>)? = null,
    onDeleteAccount: (suspend () -> Result<Unit>)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var editedName by remember(displayName) { mutableStateOf(displayName.take(24)) }
    var selectedId by remember(currentAvatarId) {
        mutableStateOf(PokerAvatarCatalog.find(currentAvatarId)?.id)
    }
    var saving by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var nameCheck by remember { mutableStateOf<DisplayNameCheckResponse?>(null) }
    var checkingName by remember { mutableStateOf(false) }
    var serverSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }

    val trimmedName = editedName.trim()
    val nameValid = trimmedName.length in 2..24
    val nameChanged = !trimmedName.equals(displayName.trim(), ignoreCase = true)
    val effectivePreviewName = trimmedName.ifEmpty { "Player" }

    LaunchedEffect(trimmedName, onCheckDisplayName) {
        if (onCheckDisplayName == null || !nameValid || !nameChanged) {
            nameCheck = null
            checkingName = false
            return@LaunchedEffect
        }
        checkingName = true
        delay(350L)
        onCheckDisplayName(trimmedName)
            .onSuccess { res ->
                nameCheck = res
                if (res.suggestions.isNotEmpty()) {
                    serverSuggestions = res.suggestions
                }
            }
            .onFailure { nameCheck = null }
        checkingName = false
    }

    ModalBottomSheet(
        onDismissRequest = { if (!saving && !deleting) onDismiss() },
        sheetState = sheetState,
        containerColor = PokerColors.SurfaceDark,
    ) {
        val focusManager = LocalFocusManager.current
        val keyboardController = LocalSoftwareKeyboardController.current
        val dismissInput: () -> Unit = {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .pointerInput(Unit) { detectTapGestures(onTap = { dismissInput() }) }
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header + Live Preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PokerAvatarBadge(
                    avatarId = selectedId,
                    displayName = effectivePreviewName,
                    size = 64.dp,
                    borderColor = PokerColors.Gold,
                    borderWidth = 2.dp,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Edit Name & Avatar",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = PokerColors.TextPrimary,
                    )
                    val presetName = PokerAvatarCatalog.find(selectedId)?.label
                        ?: "Initials (${effectivePreviewName.take(2).uppercase()})"
                    Text(
                        text = "$effectivePreviewName • $presetName",
                        style = MaterialTheme.typography.bodySmall,
                        color = PokerColors.Gold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            OutlinedTextField(
                value = editedName,
                onValueChange = { next ->
                    if (next.length <= 24) {
                        editedName = next
                        errorMsg = null
                        serverSuggestions = emptyList()
                    }
                },
                enabled = !saving,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { dismissInput() }),
                label = { Text("Display Name") },
                supportingText = {
                    val statusText = when {
                        trimmedName.length < 2 -> "Enter 2 to 24 characters"
                        checkingName -> "Checking availability... (${trimmedName.length}/24)"
                        nameCheck != null && nameCheck!!.available -> "Available (${trimmedName.length}/24)"
                        nameCheck != null && !nameCheck!!.available -> nameCheck!!.reason ?: "Unavailable"
                        else -> "${trimmedName.length}/24 • Unique globally across Ace Kicker"
                    }
                    val statusColor = when {
                        trimmedName.length < 2 -> Color(0xFFFF8A80)
                        nameCheck != null && nameCheck!!.available -> PokerColors.SignalGood
                        nameCheck != null && !nameCheck!!.available -> Color(0xFFFF8A80)
                        else -> PokerColors.TextMuted
                    }
                    Text(text = statusText, color = statusColor)
                },
                isError = trimmedName.length < 2 || (nameCheck != null && !nameCheck!!.available),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PokerColors.Gold,
                    unfocusedBorderColor = PokerColors.TextMuted.copy(alpha = 0.4f),
                    focusedLabelColor = PokerColors.Gold,
                    unfocusedLabelColor = PokerColors.TextMuted,
                    focusedTextColor = PokerColors.TextPrimary,
                    unfocusedTextColor = PokerColors.TextPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (!it.isFocused) editedName = editedName.trim() },
            )

            val chipSuggestions = (nameCheck?.suggestions.orEmpty().ifEmpty { serverSuggestions }).take(3)
            if (chipSuggestions.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Try:",
                        style = MaterialTheme.typography.labelSmall,
                        color = PokerColors.TextMuted,
                    )
                    chipSuggestions.forEach { suggestion ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(PokerColors.Gold.copy(alpha = 0.14f))
                                .border(1.dp, PokerColors.Gold.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                                .clickable(enabled = !saving) {
                                    editedName = suggestion.take(24)
                                    errorMsg = null
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = PokerColors.Gold,
                            )
                        }
                    }
                }
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg.orEmpty(),
                    color = Color(0xFFFF8A80),
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            // 4-column grid of all 16 presets
            val rows = remember { PokerAvatarCatalog.presets.chunked(4) }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rows.forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowPresets.forEach { preset ->
                            val isSelected = selectedId == preset.id
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isSelected) PokerColors.Gold.copy(alpha = 0.14f) else Color(0xFF0E1B16),
                                    )
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) PokerColors.Gold else PokerColors.TextMuted.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .clickable(enabled = !saving) {
                                        dismissInput()
                                        selectedId = preset.id
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(contentAlignment = Alignment.BottomEnd) {
                                    PokerAvatarBadge(
                                        avatarId = preset.id,
                                        displayName = displayName,
                                        size = 46.dp,
                                        borderColor = if (isSelected) PokerColors.Gold else preset.accentRim.copy(alpha = 0.65f),
                                    )
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(PokerColors.Gold),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected",
                                                tint = Color(0xFF1A1304),
                                                modifier = Modifier.size(11.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) PokerColors.Gold else PokerColors.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Footer Actions: Use Initials + Save
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        dismissInput()
                        selectedId = null
                    },
                    enabled = !saving && selectedId != null,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Use Initials", maxLines = 1)
                }
                Button(
                    onClick = {
                        dismissInput()
                        if (!nameValid) {
                            errorMsg = "Display name must be 2 to 24 characters."
                            return@Button
                        }
                        scope.launch {
                            saving = true
                            errorMsg = null
                            onSaveProfile(trimmedName, selectedId)
                                .onSuccess { onDismiss() }
                                .onFailure { err ->
                                    errorMsg = err.userFriendlyMessage("Failed to save profile")
                                    if (err is ApiHttpException && err.suggestions.isNotEmpty()) {
                                        serverSuggestions = err.suggestions
                                    }
                                }
                            saving = false
                        }
                    },
                    enabled = !saving && nameValid,
                    modifier = Modifier.weight(1.4f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PokerColors.Gold,
                        contentColor = Color(0xFF1A1304),
                    ),
                ) {
                    if (saving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF1A1304),
                        )
                    } else {
                        Text("Save Profile", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }

            if (onDeleteAccount != null) {
                HorizontalDivider(color = PokerColors.SurfaceElevated)
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    enabled = !saving && !deleting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PokerColors.CrimsonFold.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = PokerColors.CrimsonFold.copy(alpha = 0.14f),
                        contentColor = Color(0xFFFFB4AB),
                    ),
                ) {
                    if (deleting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFFFFB4AB),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Delete Account", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }

    if (showDeleteConfirm && onDeleteAccount != null) {
        AlertDialog(
            onDismissRequest = { if (!deleting) showDeleteConfirm = false },
            containerColor = PokerColors.SurfaceDark,
            title = { Text("Delete Account?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "This permanently deactivates your account, deletes your email, Google/Apple sign-in links, avatar, and push tokens, and signs you out immediately. Your display name may remain visible on past club ledgers and hand histories. This action cannot be undone.",
                    color = PokerColors.TextMuted,
                )
            },
            confirmButton = {
                Button(
                    enabled = !deleting,
                    onClick = {
                        showDeleteConfirm = false
                        scope.launch {
                            deleting = true
                            errorMsg = null
                            onDeleteAccount()
                                .onSuccess { onDismiss() }
                                .onFailure { err -> errorMsg = err.userFriendlyMessage("Failed to delete account") }
                            deleting = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PokerColors.CrimsonFold,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Delete Permanently", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(enabled = !deleting, onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = PokerColors.TextMuted)
                }
            },
        )
    }
}
