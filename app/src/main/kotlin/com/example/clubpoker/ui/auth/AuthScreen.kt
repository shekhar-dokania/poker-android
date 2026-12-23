package com.example.clubpoker.ui.auth

import com.example.clubpoker.data.userFriendlyMessage
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PhoneIphone
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.BuildConfig
import com.example.clubpoker.R
import com.example.clubpoker.data.AuthProvidersResponse
import com.example.clubpoker.data.AuthResponse
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.ServerEnvironment
import com.example.clubpoker.data.ServerPreset
import com.example.clubpoker.data.UserSession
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
    var logoTapCount by remember { mutableStateOf(0) }
    var lastLogoTapMs by remember { mutableStateOf(0L) }
    var providers by remember {
        mutableStateOf(AuthProvidersResponse.fallback(BuildConfig.GOOGLE_WEB_CLIENT_ID))
    }
    var isFirstProviderFetch by remember { mutableStateOf(true) }
    var activeAuthJob by remember { mutableStateOf<Job?>(null) }
    var sandboxExpanded by remember { mutableStateOf(BuildConfig.DEBUG) }
    var serverPickerExpanded by remember { mutableStateOf(BuildConfig.DEBUG) }
    var sandboxName by remember { mutableStateOf("") }
    var sandboxNameError by remember { mutableStateOf<String?>(null) }
    var gateState by remember { mutableStateOf(AuthGateState()) }

    val activePreset = ServerEnvironment.presetFor(serverUrl)
    val activeLabel = ServerEnvironment.shortLabel(serverUrl)

    LaunchedEffect(serverUrl) {
        if (isFirstProviderFetch) {
            isFirstProviderFetch = false
        } else {
            delay(350L)
        }
        val normalized = api.normalizeAndValidateServerUrl(serverUrl).getOrNull() ?: return@LaunchedEffect
        api.getAuthProviders(normalized)
            .onSuccess { fetched -> providers = fetched }
            .onFailure {
                // Graceful fallback on 404 or transient network failure without blocking Dev Login.
                providers = AuthProvidersResponse.fallback(BuildConfig.GOOGLE_WEB_CLIENT_ID)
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

    fun launchSocialSignIn(
        failurePrefix: String,
        block: suspend (normalizedUrl: String) -> Result<AuthResponse>,
    ) {
        val normalizedUrl = validateServerUrl() ?: return
        activeAuthJob?.cancel()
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
        val glowCenterX = (constraints.maxWidth / 2f).coerceAtLeast(1f)
        val glowCenterY = (constraints.maxHeight * 0.28f).coerceAtLeast(1f)
        val glowRadius = (constraints.maxWidth * 0.85f).coerceAtLeast(1f)

        // Subtle ambient felt & gold radial glow behind the brand emblem
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            PokerColors.Gold.copy(alpha = 0.10f),
                            PokerColors.FeltCenter.copy(alpha = 0.24f),
                            Color.Transparent,
                        ),
                        center = Offset(x = glowCenterX, y = glowCenterY),
                        radius = glowRadius,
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
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // Brand emblem using the actual app icon artwork
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier.size(144.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            PokerColors.Gold.copy(alpha = 0.26f),
                                            PokerColors.Gold.copy(alpha = 0.06f),
                                            Color.Transparent,
                                        ),
                                    ),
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
                            text = "Private home games • Low-latency NLH & PLO4",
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
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PokerColors.Gold.copy(alpha = 0.14f)),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, PokerColors.Gold.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_pending_link_banner"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = null,
                                tint = PokerColors.Gold,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = pendingLinkContext,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PokerColors.Gold,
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

                // Sign In card grouping social CTAs
                val showGoogle = providers.google.enabled && remoteConfig.auth.googleEnabled
                val showApple = providers.apple.enabled && remoteConfig.auth.appleEnabled
                val showFacebook = (BuildConfig.DEBUG || remoteConfig.auth.facebookEnabled) && providers.facebook.enabled && providers.facebook.oauthSupported

                if (showGoogle || showApple || showFacebook) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, PokerColors.SurfaceElevated.copy(alpha = 0.85f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            // Google Sign-In CTA
                            if (showGoogle) {
                                Button(
                                    onClick = {
                                        launchSocialSignIn("Google Sign-In failed") { normalizedUrl ->
                                            resolvedSocialClient.signInWithGoogle(normalizedUrl, providers)
                                        }
                                    },
                                    enabled = !gateState.loading,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("auth_google_btn"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = Color(0xFF1F1F1F),
                                    ),
                                ) {
                                    if (gateState.loading) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Default.AccountCircle, contentDescription = null)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = stringResource(R.string.continue_with_google),
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp,
                                        )
                                    }
                                }
                            }

                            // Sign in with Apple CTA (shown when enabled by /v1/auth/providers)
                            if (showApple) {
                                Button(
                                    onClick = {
                                        launchSocialSignIn("Sign in with Apple failed") { normalizedUrl ->
                                            resolvedSocialClient.signInWithApple(normalizedUrl, providers)
                                        }
                                    },
                                    enabled = !gateState.loading,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("auth_apple_btn"),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, PokerColors.SurfaceElevated),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF0A0A0A),
                                        contentColor = Color.White,
                                    ),
                                ) {
                                    Icon(Icons.Default.PhoneIphone, contentDescription = null)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = stringResource(R.string.continue_with_apple),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                    )
                                }
                            }

                            // Facebook Login CTA (Debug-only while Meta Business Verification is pending)
                            if (showFacebook) {
                                Button(
                                    onClick = {
                                        launchSocialSignIn("Facebook Login failed") { normalizedUrl ->
                                            resolvedSocialClient.signInWithFacebook(normalizedUrl, providers)
                                        }
                                    },
                                    enabled = !gateState.loading,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("auth_facebook_btn"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF1877F2),
                                        contentColor = Color.White,
                                    ),
                                ) {
                                    Icon(Icons.Default.Public, contentDescription = null)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = stringResource(R.string.continue_with_facebook),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                    )
                                }
                            }
                        }
                    }
                }

            if (gateState.loading && activeAuthJob != null) {
                TextButton(
                    onClick = {
                        activeAuthJob?.cancel()
                        activeAuthJob = null
                        SocialAuthCallbackBus.shared.clearPending()
                        gateState = gateState.copy(loading = false)
                    },
                ) {
                    Text("Cancel sign-in", color = PokerColors.TextMuted)
                }
            }

            // Collapsible Sandbox Quick Login (Debug-only; hidden in release/beta APKs)
            if (BuildConfig.DEBUG && providers.devLoginEnabled) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, PokerColors.GoldSoft, RoundedCornerShape(16.dp)),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Sandbox Quick Login",
                                style = MaterialTheme.typography.titleSmall,
                                color = PokerColors.Gold,
                                fontWeight = FontWeight.SemiBold,
                            )
                            TextButton(onClick = { sandboxExpanded = !sandboxExpanded }) {
                                Icon(
                                    imageVector = if (sandboxExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (sandboxExpanded) "Collapse Sandbox" else "Expand Sandbox",
                                    tint = PokerColors.TextMuted,
                                )
                            }
                        }
                        AnimatedVisibility(visible = sandboxExpanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Sign in with any nickname (1–32 chars) on $activeLabel.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PokerColors.TextMuted,
                                )
                                OutlinedTextField(
                                    value = sandboxName,
                                    onValueChange = {
                                        sandboxName = it
                                        if (sandboxNameError != null) validateSandboxName()
                                    },
                                    label = { Text("Player Nickname") },
                                    placeholder = { Text("Enter your nickname") },
                                    singleLine = true,
                                    isError = sandboxNameError != null,
                                    supportingText = sandboxNameError?.let { msg -> { Text(msg) } },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_dev_name_input"),
                                )
                                val displayNameTrimmed = sandboxName.trim()
                                OutlinedButton(
                                    onClick = {
                                        val validName = validateSandboxName() ?: return@OutlinedButton
                                        val normalizedUrl = validateServerUrl() ?: return@OutlinedButton
                                        scope.launch {
                                            gateState = gateState.copy(loading = true, errorMessage = null)
                                            api.devSignIn(normalizedUrl, validName)
                                                .onSuccess { auth -> handleSignInSuccess(normalizedUrl, auth) }
                                                .onFailure { err ->
                                                    gateState = gateState.copy(
                                                        loading = false,
                                                        errorMessage = err.userFriendlyMessage("Sandbox sign-in failed"),
                                                    )
                                                }
                                        }
                                    },
                                    enabled = !gateState.loading,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("auth_dev_signin_btn"),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text(
                                        if (displayNameTrimmed.isNotEmpty()) {
                                            "Enter Sandbox as $displayNameTrimmed"
                                        } else {
                                            "Enter Sandbox"
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Collapsible Server Environment card (Debug-only; release/beta APKs always use Fly.io)
            if (BuildConfig.DEBUG) {
            val showServerControls = serverPickerExpanded || serverUrlError != null
            Card(
                colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, PokerColors.SurfaceElevated, RoundedCornerShape(16.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Dns,
                                contentDescription = null,
                                tint = PokerColors.Gold,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Server",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = PokerColors.TextPrimary,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(PokerColors.GoldSoft)
                                    .border(1.dp, PokerColors.Gold.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 9.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = activeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = PokerColors.Gold,
                                )
                            }
                            TextButton(onClick = { serverPickerExpanded = !serverPickerExpanded }) {
                                Icon(
                                    imageVector = if (showServerControls) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (showServerControls) "Collapse Server Picker" else "Expand Server Picker",
                                    tint = PokerColors.TextMuted,
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = showServerControls) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ServerPresetButton(
                                    label = ServerPreset.FLY_SANDBOX.label,
                                    selected = activePreset == ServerPreset.FLY_SANDBOX,
                                    enabled = !gateState.loading,
                                    onClick = { selectPreset(ServerEnvironment.FLY_SANDBOX_URL) },
                                    modifier = Modifier.weight(1f),
                                )
                                ServerPresetButton(
                                    label = ServerPreset.FLY.label,
                                    selected = activePreset == ServerPreset.FLY,
                                    enabled = !gateState.loading,
                                    onClick = { selectPreset(ServerEnvironment.FLY_URL) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ServerPresetButton(
                                    label = ServerPreset.LOCAL.label,
                                    selected = activePreset == ServerPreset.LOCAL,
                                    enabled = !gateState.loading,
                                    onClick = { selectPreset(ServerEnvironment.LOCAL_URL) },
                                    modifier = Modifier.weight(1f),
                                )
                                ServerPresetButton(
                                    label = ServerPreset.LAN.label,
                                    selected = activePreset == ServerPreset.LAN,
                                    enabled = !gateState.loading,
                                    onClick = { selectPreset(ServerEnvironment.MAC_LAN_URL) },
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            OutlinedTextField(
                                value = serverUrl,
                                onValueChange = {
                                    serverUrl = it
                                    if (serverUrlError != null) {
                                        serverUrlError = api.normalizeAndValidateServerUrl(it).exceptionOrNull()?.message
                                    }
                                },
                                label = { Text("Server URL") },
                                singleLine = true,
                                isError = serverUrlError != null,
                                supportingText = serverUrlError?.let { msg -> { Text(msg) } },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
            }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Play-money home games • 18+",
                        style = MaterialTheme.typography.labelSmall,
                        color = PokerColors.TextMuted.copy(alpha = 0.7f),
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
        var selectedUrl by remember(serverUrl) { mutableStateOf(serverUrl) }
        AlertDialog(
            onDismissRequest = { showSandboxEnvDialog = false },
            containerColor = PokerColors.SurfaceDark,
            title = { Text("Switch Environment", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Sandbox builds default to Fly Sandbox. Switch to Production only to debug live issues.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PokerColors.TextMuted,
                    )
                    listOf(
                        Triple(ServerEnvironment.FLY_SANDBOX_URL, "Fly Sandbox (Default)", "QA & sandbox environment"),
                        Triple(ServerEnvironment.FLY_URL, "Fly Production", "Live production servers — use with care"),
                    ).forEach { (url, title, desc) ->
                        val isSelected = ServerEnvironment.normalizeKey(selectedUrl) == ServerEnvironment.normalizeKey(url)
                        val isProd = url == ServerEnvironment.FLY_URL
                        Card(
                            onClick = { selectedUrl = url },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) PokerColors.GoldSoft else PokerColors.DeepBg,
                            ),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) PokerColors.Gold else PokerColors.SurfaceElevated,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(if (isProd) PokerColors.CrimsonFold else PokerColors.SignalFair),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) PokerColors.Gold else PokerColors.TextPrimary,
                                    )
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PokerColors.TextMuted,
                                    )
                                }
                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = PokerColors.Gold, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        selectPreset(selectedUrl)
                        showSandboxEnvDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PokerColors.Gold,
                        contentColor = Color(0xFF1A1304),
                    ),
                ) {
                    Text("Use Server", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSandboxEnvDialog = false }) {
                    Text("Cancel", color = PokerColors.TextMuted)
                }
            },
        )
    }

    // Mandatory 18+ Age Gate Dialog
    val ageTarget = gateState.pendingAgeSession
    if (ageTarget != null) {
        AlertDialog(
            onDismissRequest = {},
            modifier = Modifier.semantics { testTagsAsResourceId = true },
            icon = { Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = PokerColors.Gold) },
            title = { Text("18+ Age & Terms Confirmation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        remoteConfig.auth.ageGateCopy,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Terms of Service",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = PokerColors.Gold,
                            modifier = Modifier.clickable {
                                runCatching { uriHandler.openUri(remoteConfig.urls.termsUrl) }
                            },
                        )
                        Text("•", color = PokerColors.TextMuted)
                        Text(
                            text = "Privacy Policy",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = PokerColors.Gold,
                            modifier = Modifier.clickable {
                                runCatching { uriHandler.openUri(remoteConfig.urls.privacyUrl) }
                            },
                        )
                    }
                    if (gateState.ageDialogError != null) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0x33B22A30)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = gateState.ageDialogError.orEmpty(),
                                color = Color(0xFFFFB4AB),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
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
                                    gateState = AuthFlowReducer.failAgeConfirm(gateState, err.userFriendlyMessage("Age verification failed. Please try again."))
                                }
                        }
                    },
                    enabled = !gateState.loading,
                    modifier = Modifier.testTag("auth_age_confirm_btn"),
                ) {
                    Text(if (gateState.loading) "Confirming..." else "I am 18 or older")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { gateState = AuthFlowReducer.cancelAgeGate(gateState) },
                    enabled = !gateState.loading,
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun ServerPresetButton(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) PokerColors.Gold else PokerColors.SurfaceElevated,
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (selected) PokerColors.GoldSoft else Color.Transparent,
            contentColor = if (selected) PokerColors.Gold else PokerColors.TextPrimary,
        ),
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = PokerColors.Gold,
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}
