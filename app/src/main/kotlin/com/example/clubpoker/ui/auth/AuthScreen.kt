package com.example.clubpoker.ui.auth

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PhoneIphone
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.clubpoker.BuildConfig
import com.example.clubpoker.R
import com.example.clubpoker.data.ApiHttpException
import com.example.clubpoker.data.AuthProvidersResponse
import com.example.clubpoker.data.AuthResponse
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.ServerEnvironment
import com.example.clubpoker.data.ServerPreset
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.data.userFriendlyMessage
import com.example.clubpoker.ui.common.PokerHairlineDivider
import com.example.clubpoker.ui.common.PokerSurfaceCard
import com.example.clubpoker.ui.common.ProdWarningPill
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    api: PokerApiClient,
    initialServerUrl: String,
    onServerUrlChanged: (String) -> Unit = {},
    onAuthenticated: (UserSession) -> Unit,
    socialAuthClient: SocialAuthClient? = null,
    remoteConfig: com.example.clubpoker.data.RemoteConfig = com.example.clubpoker.data.RemoteConfig.DEFAULT,
    pendingLinkContext: String? = null,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val resolvedSocialClient = remember(context, api, socialAuthClient) {
        socialAuthClient ?: DefaultSocialAuthClient(context = context, api = api)
    }

    val resolvedInitialUrl = ServerEnvironment.resolveAllowedServerUrl(
        rawUrl = initialServerUrl,
        isDebug = BuildConfig.DEBUG,
        allowEnvSwitch = BuildConfig.ALLOW_ENV_SWITCH,
        defaultUrl = BuildConfig.DEFAULT_SERVER_URL,
    )
    var serverUrl by remember(resolvedInitialUrl) { mutableStateOf(resolvedInitialUrl) }
    var serverUrlError by remember(resolvedInitialUrl) { mutableStateOf<String?>(null) }
    var showSandboxEnvDialog by remember { mutableStateOf(false) }
    var showFairDealGuide by remember { mutableStateOf(false) }
    var logoTapCount by remember { mutableIntStateOf(0) }
    var lastLogoTapMs by remember { mutableLongStateOf(0L) }
    var providers by remember {
        mutableStateOf(AuthProvidersResponse.fallback(BuildConfig.GOOGLE_WEB_CLIENT_ID))
    }
    var isFirstProviderFetch by remember { mutableStateOf(true) }
    var activeAuthJob by remember { mutableStateOf<Job?>(null) }
    var activeAuthProvider by remember { mutableStateOf<String?>(null) }
    var sandboxExpanded by remember { mutableStateOf(BuildConfig.DEBUG) }
    var serverPickerExpanded by remember { mutableStateOf(BuildConfig.DEBUG) }
    var sandboxName by remember { mutableStateOf("") }
    var sandboxNameError by remember { mutableStateOf<String?>(null) }
    var gateState by remember { mutableStateOf(AuthGateState()) }
    var phoneState by remember { mutableStateOf(PhoneAuthState()) }

    val activePreset = ServerEnvironment.presetFor(serverUrl)
    val activeLabel = ServerEnvironment.shortLabel(serverUrl)

    LaunchedEffect(serverUrl) {
        if (activeAuthProvider == "phone") {
            activeAuthJob?.cancel()
            activeAuthJob = null
            activeAuthProvider = null
        }
        phoneState = PhoneAuthReducer.resetForServerChange(providers.phone)
        if (isFirstProviderFetch) {
            isFirstProviderFetch = false
        } else {
            delay(350L)
        }
        val normalized = api.normalizeAndValidateServerUrl(serverUrl).getOrNull() ?: return@LaunchedEffect
        api.getAuthProviders(normalized)
            .onSuccess { fetched ->
                providers = fetched
                phoneState = PhoneAuthReducer.syncProviderConfig(phoneState, fetched.phone)
            }
            .onFailure {
                // Graceful fallback on 404 or transient network failure without blocking Dev Login.
                val fallback = AuthProvidersResponse.fallback(BuildConfig.GOOGLE_WEB_CLIENT_ID)
                providers = fallback
                phoneState = PhoneAuthReducer.syncProviderConfig(phoneState, fallback.phone)
            }
    }

    fun validateServerUrl(): String? {
        val res = api.normalizeAndValidateServerUrl(serverUrl)
        return res.fold(
            onSuccess = { normalized ->
                serverUrl = normalized
                serverUrlError = null
                onServerUrlChanged(normalized)
                normalized
            },
            onFailure = { err ->
                serverUrlError = err.userFriendlyMessage("Invalid server URL")
                null
            },
        )
    }

    fun selectPreset(targetUrl: String) {
        serverUrl = targetUrl
        serverUrlError = null
        onServerUrlChanged(targetUrl)
    }

    fun validateSandboxName(): String? {
        val trimmed = sandboxName.trim()
        return when {
            trimmed.isEmpty() -> {
                sandboxNameError = "Nickname must be 1–32 characters"
                null
            }
            trimmed.length > 32 -> {
                sandboxNameError = "Nickname must be at most 32 characters"
                null
            }
            else -> {
                sandboxNameError = null
                trimmed
            }
        }
    }

    fun handleSignInSuccess(normalizedUrl: String, auth: AuthResponse) {
        when (val outcome = AuthFlowReducer.handleAuthResponse(normalizedUrl, auth)) {
            is AuthOutcome.Authenticated -> {
                gateState = AuthGateState()
                onAuthenticated(outcome.session)
            }
            is AuthOutcome.RequireAgeGate -> {
                gateState = outcome.state
            }
        }
    }

    fun launchPhoneRequestOtp() {
        val (e164, validationErr) = PhoneAuthReducer.validateForRequest(phoneState, providers.phone)
        if (e164 == null) {
            phoneState = PhoneAuthReducer.failRequestCode(
                phoneState,
                validationErr ?: "Please enter a valid phone number.",
            )
            return
        }
        val normalizedUrl = validateServerUrl() ?: return
        activeAuthJob?.cancel()
        activeAuthProvider = "phone"
        activeAuthJob = scope.launch {
            phoneState = PhoneAuthReducer.startRequestCode(phoneState)
            try {
                api.requestPhoneOtp(normalizedUrl, e164)
                    .onSuccess { dispatch ->
                        phoneState = PhoneAuthReducer.completeRequestCode(
                            phoneState,
                            e164,
                            dispatch,
                            SystemClock.elapsedRealtime(),
                        )
                    }
                    .onFailure { err ->
                        val retryAfter = (err as? ApiHttpException)?.retryAfterSecs
                        phoneState = PhoneAuthReducer.failRequestCode(
                            phoneState,
                            err.userFriendlyMessage("Unable to send verification code right now. Please try again."),
                            retryAfterSecs = retryAfter,
                            nowElapsedMs = SystemClock.elapsedRealtime(),
                        )
                    }
            } catch (ce: CancellationException) {
                phoneState = phoneState.copy(loading = false)
                throw ce
            } finally {
                activeAuthJob = null
                activeAuthProvider = null
            }
        }
    }

    fun launchPhoneVerifyOtp() {
        val normalizedUrl = validateServerUrl() ?: return
        val targetE164 = phoneState.submittedE164
        val code = phoneState.otpCode
        if (targetE164.isBlank() || code.length < phoneState.otpLength) return
        activeAuthJob?.cancel()
        activeAuthProvider = "phone"
        activeAuthJob = scope.launch {
            phoneState = PhoneAuthReducer.startVerifyCode(phoneState)
            try {
                api.verifyPhoneOtp(normalizedUrl, targetE164, code)
                    .onSuccess { auth ->
                        phoneState = PhoneAuthReducer.completeVerifyCode(phoneState)
                        handleSignInSuccess(normalizedUrl, auth)
                    }
                    .onFailure { err ->
                        phoneState = PhoneAuthReducer.failVerifyCode(
                            phoneState,
                            err.userFriendlyMessage("Unable to verify code. Please try again."),
                        )
                    }
            } catch (ce: CancellationException) {
                phoneState = phoneState.copy(loading = false)
                throw ce
            } finally {
                activeAuthJob = null
                activeAuthProvider = null
            }
        }
    }

    fun launchSocialSignIn(
        providerKey: String,
        failurePrefix: String,
        block: suspend (normalizedUrl: String) -> Result<AuthResponse>,
    ) {
        val normalizedUrl = validateServerUrl() ?: return
        activeAuthJob?.cancel()
        activeAuthProvider = providerKey
        activeAuthJob = scope.launch {
            gateState = gateState.copy(loading = true, errorMessage = null)
            try {
                block(normalizedUrl)
                    .onSuccess { auth -> handleSignInSuccess(normalizedUrl, auth) }
                    .onFailure { err ->
                        gateState = gateState.copy(
                            loading = false,
                            errorMessage = err.userFriendlyMessage(failurePrefix),
                        )
                    }
            } catch (ce: CancellationException) {
                gateState = gateState.copy(loading = false)
                throw ce
            } finally {
                activeAuthJob = null
                activeAuthProvider = null
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(PokerColors.FeltEdge, PokerColors.DeepBg, Color(0xFF040A08)),
                ),
            ),
    ) {
        val viewportHeight = maxHeight
        val isCompactWidth = maxWidth < 380.dp
        val horizontalPad = if (isCompactWidth) 18.dp else 24.dp
        val glowCenterX = (constraints.maxWidth / 2f).coerceAtLeast(1f)
        val glowCenterY = (constraints.maxHeight * 0.25f).coerceAtLeast(1f)
        val glowRadius = (constraints.maxWidth * 0.92f).coerceAtLeast(1f)

        // Layered emerald & champagne-gold radial spotlight behind the brand emblem
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            PokerColors.FeltCenter.copy(alpha = 0.42f),
                            PokerColors.FeltEdge.copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                        center = Offset(x = glowCenterX, y = glowCenterY),
                        radius = glowRadius,
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            PokerColors.Gold.copy(alpha = 0.14f),
                            PokerColors.GoldBright.copy(alpha = 0.04f),
                            Color.Transparent,
                        ),
                        center = Offset(x = glowCenterX, y = glowCenterY),
                        radius = glowRadius * 0.58f,
                    ),
                ),
        )

        com.example.clubpoker.ui.common.TopMessageBanner(
            message = gateState.errorMessage,
            tone = com.example.clubpoker.ui.common.TopBannerTone.ERROR,
            opaqueBackground = true,
            maxWidth = 460.dp,
            onDismiss = { gateState = gateState.copy(errorMessage = null) },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .zIndex(20f),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .heightIn(min = viewportHeight)
                .padding(horizontal = horizontalPad, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Brand emblem using the actual app icon artwork
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier.size(152.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            PokerColors.Gold.copy(alpha = 0.30f),
                                            PokerColors.FeltCenter.copy(alpha = 0.14f),
                                            Color.Transparent,
                                        ),
                                    ),
                                    shape = CircleShape,
                                ),
                        )
                        Box(
                            modifier = Modifier
                                .size(124.dp)
                                .border(
                                    width = 1.dp,
                                    color = PokerColors.BorderGold.copy(alpha = 0.45f),
                                    shape = CircleShape,
                                ),
                        )
                        val iconShape = RoundedCornerShape(24.dp)
                        Image(
                            painter = painterResource(id = R.drawable.ic_launcher_artwork),
                            contentDescription = "Ace Kicker",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(104.dp)
                                .shadow(elevation = 16.dp, shape = iconShape, clip = false)
                                .clip(iconShape)
                                .border(
                                    width = 1.5.dp,
                                    brush = Brush.linearGradient(
                                        listOf(
                                            PokerColors.Gold.copy(alpha = 0.85f),
                                            PokerColors.Gold.copy(alpha = 0.35f),
                                        ),
                                    ),
                                    shape = iconShape,
                                )
                                .clickable(
                                    enabled = BuildConfig.ALLOW_ENV_SWITCH && !BuildConfig.DEBUG,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) {
                                    val now = System.currentTimeMillis()
                                    logoTapCount = if (now - lastLogoTapMs > 2000L) 1 else logoTapCount + 1
                                    lastLogoTapMs = now
                                    if (logoTapCount >= 5) {
                                        logoTapCount = 0
                                        showSandboxEnvDialog = true
                                    }
                                },
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Ace Kicker",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.3.sp,
                            color = PokerColors.TextPrimary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Private home games • Low-latency NLH, PLO4 & PLO5",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PokerColors.TextMuted,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        com.example.clubpoker.ui.components.FairDealTrustPill(
                            onClick = { showFairDealGuide = true },
                        )
                        if (!BuildConfig.DEBUG && BuildConfig.ALLOW_ENV_SWITCH && activePreset == ServerPreset.FLY) {
                            Spacer(modifier = Modifier.height(8.dp))
                            ProdWarningPill(onClick = { showSandboxEnvDialog = true })
                        }
                    }
                }

                if (!pendingLinkContext.isNullOrBlank()) {
                    PokerSurfaceCard(
                        accentBorder = true,
                        cornerRadius = 14.dp,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier.testTag("auth_pending_link_banner"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = null,
                                tint = PokerColors.GoldBright,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = pendingLinkContext,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PokerColors.GoldBright,
                                )
                                Text(
                                    text = "You'll go straight there after signing in.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PokerColors.TextMuted,
                                )
                            }
                        }
                    }
                }

                // Sign In card grouping Phone Sign-In and primary social CTAs
                val isAnyAuthLoading = gateState.loading || phoneState.loading
                val showPhone = providers.phone.enabled && remoteConfig.auth.phoneEnabled
                val showGoogle = providers.google.enabled && remoteConfig.auth.googleEnabled
                val showApple = providers.apple.enabled && remoteConfig.auth.appleEnabled
                val showFacebook = (BuildConfig.DEBUG || remoteConfig.auth.facebookEnabled) && providers.facebook.enabled && providers.facebook.oauthSupported

                if (showPhone || showGoogle || showApple || showFacebook) {
                    PokerSurfaceCard(
                        accentBorder = true,
                        cornerRadius = 20.dp,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "SIGN IN",
                                style = MaterialTheme.typography.labelSmall,
                                color = PokerColors.Gold,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp,
                                modifier = Modifier.padding(horizontal = 2.dp),
                            )

                            if (showPhone) {
                                PhoneAuthCard(
                                    phoneState = phoneState,
                                    phoneConfig = providers.phone,
                                    parentBusy = gateState.loading,
                                    onCountrySelected = { option ->
                                        phoneState = PhoneAuthReducer.onCountrySelected(phoneState, option)
                                    },
                                    onPhoneInputChanged = { input ->
                                        phoneState = PhoneAuthReducer.onPhoneInputChanged(phoneState, input)
                                    },
                                    onOtpChanged = { code ->
                                        phoneState = PhoneAuthReducer.onOtpChanged(phoneState, code)
                                    },
                                    onSendCode = { launchPhoneRequestOtp() },
                                    onVerifyCode = { launchPhoneVerifyOtp() },
                                    onResendCode = { launchPhoneRequestOtp() },
                                    onChangeNumber = {
                                        phoneState = PhoneAuthReducer.changeNumber(phoneState)
                                    },
                                )
                                if (showGoogle || showApple || showFacebook) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        PokerHairlineDivider(
                                            color = PokerColors.BorderSubtle,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = "OR",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PokerColors.TextMuted,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        PokerHairlineDivider(
                                            color = PokerColors.BorderSubtle,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }

                            // Google Sign-In CTA
                            if (showGoogle) {
                                val googleLoading = gateState.loading && activeAuthProvider == "google"
                                Button(
                                    onClick = {
                                        launchSocialSignIn("google", "Google Sign-In failed") { normalizedUrl ->
                                            resolvedSocialClient.signInWithGoogle(normalizedUrl, providers)
                                        }
                                    },
                                    enabled = !isAnyAuthLoading,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("auth_google_btn"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = Color(0xFF1F1F1F),
                                        disabledContainerColor = Color.White.copy(alpha = if (googleLoading) 0.92f else 0.55f),
                                        disabledContentColor = Color(0xFF1F1F1F).copy(alpha = if (googleLoading) 0.85f else 0.55f),
                                    ),
                                ) {
                                    Box(
                                        modifier = Modifier.size(20.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (googleLoading) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = Color(0xFF1F1F1F),
                                            )
                                        } else {
                                            Icon(Icons.Default.AccountCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = if (googleLoading) "Signing in…" else stringResource(R.string.continue_with_google),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            // Sign in with Apple CTA (shown when enabled by /v1/auth/providers)
                            if (showApple) {
                                val appleLoading = gateState.loading && activeAuthProvider == "apple"
                                Button(
                                    onClick = {
                                        launchSocialSignIn("apple", "Sign in with Apple failed") { normalizedUrl ->
                                            resolvedSocialClient.signInWithApple(normalizedUrl, providers)
                                        }
                                    },
                                    enabled = !isAnyAuthLoading,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("auth_apple_btn"),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, PokerColors.BorderSubtle),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF0A0A0A),
                                        contentColor = Color.White,
                                        disabledContainerColor = Color(0xFF0A0A0A).copy(alpha = if (appleLoading) 0.92f else 0.55f),
                                        disabledContentColor = Color.White.copy(alpha = if (appleLoading) 0.85f else 0.55f),
                                    ),
                                ) {
                                    Box(
                                        modifier = Modifier.size(20.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (appleLoading) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = Color.White,
                                            )
                                        } else {
                                            Icon(Icons.Default.PhoneIphone, contentDescription = null, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = if (appleLoading) "Signing in…" else stringResource(R.string.continue_with_apple),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            // Facebook Login CTA (Debug-only while Meta Business Verification is pending)
                            if (showFacebook) {
                                val fbLoading = gateState.loading && activeAuthProvider == "facebook"
                                Button(
                                    onClick = {
                                        launchSocialSignIn("facebook", "Facebook Login failed") { normalizedUrl ->
                                            resolvedSocialClient.signInWithFacebook(normalizedUrl, providers)
                                        }
                                    },
                                    enabled = !isAnyAuthLoading,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("auth_facebook_btn"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF1877F2),
                                        contentColor = Color.White,
                                        disabledContainerColor = Color(0xFF1877F2).copy(alpha = if (fbLoading) 0.92f else 0.55f),
                                        disabledContentColor = Color.White.copy(alpha = if (fbLoading) 0.85f else 0.55f),
                                    ),
                                ) {
                                    Box(
                                        modifier = Modifier.size(20.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (fbLoading) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = Color.White,
                                            )
                                        } else {
                                            Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = if (fbLoading) "Signing in…" else stringResource(R.string.continue_with_facebook),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                if (isAnyAuthLoading && activeAuthJob != null) {
                    TextButton(
                        onClick = {
                            activeAuthJob?.cancel()
                            activeAuthJob = null
                            activeAuthProvider = null
                            SocialAuthCallbackBus.shared.clearPending()
                            gateState = gateState.copy(loading = false)
                            phoneState = phoneState.copy(loading = false)
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Cancel sign-in", color = PokerColors.TextMuted)
                    }
                }

                // Collapsible Sandbox Quick Login (Debug-only; hidden in release/beta APKs)
                if (BuildConfig.DEBUG && providers.devLoginEnabled) {
                    PokerHairlineDivider(
                        color = PokerColors.BorderSubtle,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    SandboxQuickLoginCard(
                        activeLabel = activeLabel,
                        expanded = sandboxExpanded,
                        onToggleExpanded = { sandboxExpanded = !sandboxExpanded },
                        sandboxName = sandboxName,
                        sandboxNameError = sandboxNameError,
                        onSandboxNameChanged = {
                            sandboxName = it
                            if (sandboxNameError != null) validateSandboxName()
                        },
                        anyAuthLoading = isAnyAuthLoading,
                        sandboxLoading = gateState.loading && activeAuthProvider == "sandbox",
                        onSubmit = {
                            val validName = validateSandboxName() ?: return@SandboxQuickLoginCard
                            val normalizedUrl = validateServerUrl() ?: return@SandboxQuickLoginCard
                            activeAuthProvider = "sandbox"
                            scope.launch {
                                gateState = gateState.copy(loading = true, errorMessage = null)
                                try {
                                    api.devSignIn(normalizedUrl, validName)
                                        .onSuccess { auth -> handleSignInSuccess(normalizedUrl, auth) }
                                        .onFailure { err ->
                                            gateState = gateState.copy(
                                                loading = false,
                                                errorMessage = err.userFriendlyMessage("Sandbox sign-in failed"),
                                            )
                                        }
                                } finally {
                                    activeAuthProvider = null
                                }
                            }
                        },
                    )
                }

                // Collapsible Server Environment card (Debug-only; release/beta APKs always use Fly.io)
                if (BuildConfig.DEBUG) {
                    ServerEnvironmentCard(
                        serverUrl = serverUrl,
                        serverUrlError = serverUrlError,
                        activePreset = activePreset,
                        activeLabel = activeLabel,
                        expanded = serverPickerExpanded,
                        onToggleExpanded = { serverPickerExpanded = !serverPickerExpanded },
                        anyAuthLoading = isAnyAuthLoading,
                        onSelectPreset = ::selectPreset,
                        onServerUrlChanged = {
                            serverUrl = it
                            if (serverUrlError != null) {
                                serverUrlError = api.normalizeAndValidateServerUrl(it).exceptionOrNull()?.message
                            }
                        },
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Text(
                        text = "Play Chips home games • No Cash Value • 18+",
                        style = MaterialTheme.typography.labelSmall,
                        color = PokerColors.TextMuted.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "By continuing, you agree to our Terms of Service & Privacy Policy",
                        style = MaterialTheme.typography.labelSmall,
                        color = PokerColors.TextMuted.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Terms of Service",
                            style = MaterialTheme.typography.labelSmall,
                            color = PokerColors.Gold.copy(alpha = 0.85f),
                            modifier = Modifier.clickable {
                                runCatching { uriHandler.openUri(remoteConfig.urls.termsUrl) }
                            },
                        )
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.labelSmall,
                            color = PokerColors.TextMuted.copy(alpha = 0.7f),
                        )
                        Text(
                            text = "Privacy Policy",
                            style = MaterialTheme.typography.labelSmall,
                            color = PokerColors.Gold.copy(alpha = 0.85f),
                            modifier = Modifier.clickable {
                                runCatching { uriHandler.openUri(remoteConfig.urls.privacyUrl) }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showFairDealGuide) {
        com.example.clubpoker.ui.components.FairDealSecuritySheet(
            liveContext = null,
            onDismiss = { showFairDealGuide = false },
        )
    }

    // Sandbox <-> Prod environment switcher dialog (hidden 5-tap trigger in sandbox builds)
    if (!BuildConfig.DEBUG && BuildConfig.ALLOW_ENV_SWITCH && showSandboxEnvDialog) {
        SandboxEnvironmentDialog(
            currentServerUrl = serverUrl,
            onConfirm = { selectedUrl ->
                selectPreset(selectedUrl)
                showSandboxEnvDialog = false
            },
            onDismiss = { showSandboxEnvDialog = false },
        )
    }

    // Mandatory 18+ Age Gate Dialog
    val ageTarget = gateState.pendingAgeSession
    if (ageTarget != null) {
        AgeGateConfirmationDialog(
            remoteConfig = remoteConfig,
            gateState = gateState,
            onOpenUrl = { url -> runCatching { uriHandler.openUri(url) } },
            onConfirm = {
                scope.launch {
                    gateState = AuthFlowReducer.startAgeConfirm(gateState)
                    api.confirmAge18Plus(ageTarget.serverUrl, ageTarget.accessToken)
                        .onSuccess {
                            val refreshToken = ageTarget.refreshToken?.trim()?.takeIf { it.isNotEmpty() }
                            if (refreshToken != null) {
                                api.refreshSession(ageTarget.serverUrl, refreshToken)
                                    .onSuccess { refreshed ->
                                        val (nextState, verified) = AuthFlowReducer.completeAgeConfirm(
                                            gateState,
                                            refreshed,
                                        )
                                        gateState = nextState
                                        if (verified != null) onAuthenticated(verified)
                                    }
                                    .onFailure { err ->
                                        gateState = AuthFlowReducer.failAgeConfirm(
                                            gateState,
                                            err.userFriendlyMessage("Failed to upgrade verified session. Please try again."),
                                        )
                                    }
                            } else {
                                val (nextState, verified) = AuthFlowReducer.completeAgeConfirm(gateState)
                                gateState = nextState
                                if (verified != null) onAuthenticated(verified)
                            }
                        }
                        .onFailure { err ->
                            gateState = AuthFlowReducer.failAgeConfirm(
                                gateState,
                                err.userFriendlyMessage("Age verification failed. Please try again."),
                            )
                        }
                }
            },
            onCancel = { gateState = AuthFlowReducer.cancelAgeGate(gateState) },
        )
    }
}
