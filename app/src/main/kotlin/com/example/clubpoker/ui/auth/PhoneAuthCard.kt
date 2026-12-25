package com.example.clubpoker.ui.auth

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.clubpoker.R
import com.example.clubpoker.data.PhoneProviderConfig
import com.example.clubpoker.ui.common.PokerPrimaryButton
import com.example.clubpoker.ui.common.pokerOutlinedTextFieldColors
import com.example.clubpoker.ui.common.tabularNumbers
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.delay

@Composable
fun PhoneAuthCard(
    phoneState: PhoneAuthState,
    phoneConfig: PhoneProviderConfig,
    parentBusy: Boolean,
    onCountrySelected: (PhoneCountryOption) -> Unit,
    onPhoneInputChanged: (String) -> Unit,
    onOtpChanged: (String) -> Unit,
    onSendCode: () -> Unit,
    onVerifyCode: () -> Unit,
    onResendCode: () -> Unit,
    onChangeNumber: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val availableCountries = remember(phoneConfig) {
        PhoneAuthReducer.availableCountries(phoneConfig)
    }
    var showCountryPicker by remember { mutableStateOf(false) }
    var nowElapsedMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                nowElapsedMs = SystemClock.elapsedRealtime()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(phoneState.step, phoneState.resendDeadlineElapsedMs) {
        nowElapsedMs = SystemClock.elapsedRealtime()
        while (phoneState.step == PhoneAuthStep.ENTER_CODE &&
            PhoneAuthReducer.remainingResendSecs(phoneState, nowElapsedMs) > 0
        ) {
            delay(500L)
            nowElapsedMs = SystemClock.elapsedRealtime()
        }
    }

    val remainingSecs = PhoneAuthReducer.remainingResendSecs(phoneState, nowElapsedMs)
    val effectiveBusy = parentBusy || phoneState.loading

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (phoneState.step) {
            PhoneAuthStep.ENTER_PHONE -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    val countryDesc = "Country calling code ${phoneState.selectedCountry.name} ${phoneState.selectedCountry.dialPrefix}"
                    OutlinedButton(
                        onClick = { showCountryPicker = true },
                        enabled = !effectiveBusy && availableCountries.size > 1,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PokerColors.BorderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = PokerColors.DeepBg,
                            contentColor = PokerColors.TextPrimary,
                            disabledContainerColor = PokerColors.DeepBg.copy(alpha = 0.6f),
                            disabledContentColor = PokerColors.TextMuted,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .heightIn(min = 56.dp)
                            .semantics { contentDescription = countryDesc }
                            .testTag("auth_phone_country_btn"),
                    ) {
                        Text(
                            text = "${phoneState.selectedCountry.flag} ${phoneState.selectedCountry.dialPrefix}",
                            style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        if (availableCountries.size > 1) {
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = phoneState.phoneInput,
                        onValueChange = onPhoneInputChanged,
                        enabled = !effectiveBusy,
                        label = { Text(stringResource(R.string.phone_number_label)) },
                        placeholder = { Text(stringResource(R.string.phone_number_placeholder)) },
                        singleLine = true,
                        isError = phoneState.errorMessage != null,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (!effectiveBusy && phoneState.phoneInput.isNotBlank()) {
                                    onSendCode()
                                }
                            },
                        ),
                        colors = pokerOutlinedTextFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .semantics { contentType = ContentType.PhoneNumber }
                            .testTag("auth_phone_input"),
                    )
                }

                PhoneInlineErrorBanner(phoneState.errorMessage)

                PokerPrimaryButton(
                    text = if (phoneState.loading) {
                        stringResource(R.string.phone_sending_code)
                    } else {
                        stringResource(R.string.phone_send_code)
                    },
                    onClick = onSendCode,
                    enabled = !parentBusy && phoneState.phoneInput.isNotBlank(),
                    loading = phoneState.loading,
                    icon = Icons.Default.Sms,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_phone_send_btn"),
                )
            }

            PhoneAuthStep.ENTER_CODE -> {
                Text(
                    text = "Enter the ${phoneState.otpLength}-digit code sent to ${phoneState.maskedPhone}",
                    style = MaterialTheme.typography.bodySmall,
                    color = PokerColors.TextMuted,
                )

                OutlinedTextField(
                    value = phoneState.otpCode,
                    onValueChange = onOtpChanged,
                    enabled = !effectiveBusy,
                    label = { Text(stringResource(R.string.phone_otp_label)) },
                    placeholder = { Text("123456") },
                    singleLine = true,
                    isError = phoneState.errorMessage != null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (!effectiveBusy && phoneState.otpCode.length == phoneState.otpLength) {
                                onVerifyCode()
                            }
                        },
                    ),
                    colors = pokerOutlinedTextFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentType = ContentType.SmsOtpCode }
                        .testTag("auth_phone_otp_input"),
                )

                PhoneInlineErrorBanner(phoneState.errorMessage)

                PokerPrimaryButton(
                    text = if (phoneState.loading) {
                        stringResource(R.string.phone_verifying)
                    } else {
                        stringResource(R.string.phone_verify_and_sign_in)
                    },
                    onClick = onVerifyCode,
                    enabled = !parentBusy && phoneState.otpCode.length == phoneState.otpLength,
                    loading = phoneState.loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_phone_verify_btn"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onResendCode,
                        enabled = !effectiveBusy && remainingSecs == 0,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("auth_phone_resend_btn"),
                    ) {
                        Text(
                            text = if (remainingSecs > 0) {
                                "Resend in ${remainingSecs}s"
                            } else {
                                stringResource(R.string.phone_resend_code)
                            },
                            style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                            color = if (!effectiveBusy && remainingSecs == 0) PokerColors.Gold else PokerColors.TextMuted,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    TextButton(
                        onClick = onChangeNumber,
                        enabled = !effectiveBusy,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.phone_change_number),
                            style = MaterialTheme.typography.labelMedium,
                            color = PokerColors.TextMuted,
                        )
                    }
                }
            }
        }
    }

    if (showCountryPicker) {
        AlertDialog(
            onDismissRequest = { showCountryPicker = false },
            containerColor = PokerColors.SheetBg,
            modifier = Modifier.semantics { testTagsAsResourceId = true },
            title = {
                Text(
                    text = stringResource(R.string.phone_select_country),
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(availableCountries, key = { it.callingCode }) { option ->
                        val selected = option.callingCode == phoneState.selectedCountry.callingCode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) PokerColors.GoldSoft else PokerColors.DeepBg,
                                )
                                .clickable {
                                    onCountrySelected(option)
                                    showCountryPicker = false
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(text = option.flag, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = option.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (selected) PokerColors.GoldBright else PokerColors.TextPrimary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = option.dialPrefix,
                                    style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                                    color = PokerColors.TextMuted,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = PokerColors.Gold,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCountryPicker = false }) {
                    Text("Close", color = PokerColors.Gold)
                }
            },
        )
    }
}

@Composable
private fun PhoneInlineErrorBanner(message: String?) {
    if (message.isNullOrBlank()) return
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0x33B22A30)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = message,
            color = Color(0xFFFFB4AB),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}
