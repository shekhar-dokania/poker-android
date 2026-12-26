package com.example.clubpoker

import com.example.clubpoker.ui.auth.BiometricAuthenticator
import com.example.clubpoker.ui.auth.BiometricAvailability
import com.example.clubpoker.ui.auth.BiometricLockController
import com.example.clubpoker.ui.auth.BiometricLockStatus
import com.example.clubpoker.ui.auth.BiometricPromptResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BiometricLockControllerTest {

    private class FakeBiometricAuthenticator(
        var availability: BiometricAvailability = BiometricAvailability.AVAILABLE,
    ) : BiometricAuthenticator {
        var authenticateCallCount: Int = 0
            private set
        var lastTitle: String? = null
            private set
        var lastSubtitle: String? = null
            private set
        private val pendingCallbacks = ArrayDeque<(BiometricPromptResult) -> Unit>()

        override fun checkAvailability(): BiometricAvailability = availability

        override fun authenticate(
            title: String,
            subtitle: String,
            onResult: (BiometricPromptResult) -> Unit,
        ) {
            authenticateCallCount++
            lastTitle = title
            lastSubtitle = subtitle
            pendingCallbacks.addLast(onResult)
        }

        fun hasPendingPrompt(): Boolean = pendingCallbacks.isNotEmpty()

        fun completeLatest(result: BiometricPromptResult) {
            val cb = pendingCallbacks.removeLast()
            cb(result)
        }

        fun completeOldest(result: BiometricPromptResult) {
            val cb = pendingCallbacks.removeFirst()
            cb(result)
        }
    }

    private class FakeClock(var nowMs: Long = 1_000_000L) {
        fun advanceBy(deltaMs: Long) {
            nowMs += deltaMs
        }
    }

    private fun createController(
        initialAuthenticated: Boolean,
        initialEnabled: Boolean = true,
        authenticator: FakeBiometricAuthenticator = FakeBiometricAuthenticator(),
        clock: FakeClock = FakeClock(),
        lockTimeoutMs: Long = BiometricLockController.DEFAULT_LOCK_TIMEOUT_MS,
    ): BiometricLockController = BiometricLockController(
        initialAuthenticator = authenticator,
        initialAuthenticated = initialAuthenticated,
        initialEnabled = initialEnabled,
        lockTimeoutMs = lockTimeoutMs,
        nowElapsedMs = { clock.nowMs },
    )

    // 1. Cold launch while logged in

    @Test
    fun coldLaunchLoggedInWaitsForSplashAndForegroundThenPromptsOnceAndUnlocks() {
        val auth = FakeBiometricAuthenticator()
        val controller = createController(initialAuthenticated = true, authenticator = auth)

        assertTrue(controller.state.value.isAuthenticated)
        assertEquals(BiometricLockStatus.LOCKED, controller.state.value.status)
        assertTrue(controller.state.value.isBlocking)
        assertEquals(0, auth.authenticateCallCount)

        // Foregrounded while splash is still visible -> must NOT prompt yet
        controller.onAppForegrounded()
        assertEquals(BiometricLockStatus.LOCKED, controller.state.value.status)
        assertEquals(0, auth.authenticateCallCount)

        // Splash completes while in foreground -> prompts once
        controller.setSplashVisible(false)
        assertEquals(BiometricLockStatus.AUTHENTICATING, controller.state.value.status)
        assertTrue(controller.state.value.isBlocking)
        assertEquals(1, auth.authenticateCallCount)

        auth.completeLatest(BiometricPromptResult.Succeeded)
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
        assertFalse(controller.state.value.isBlocking)
        assertNull(controller.state.value.errorMessage)
    }

    @Test
    fun coldLaunchLoggedInWithSplashAlreadyHiddenPromptsCleanlyOnForeground() {
        val auth = FakeBiometricAuthenticator()
        val controller = createController(initialAuthenticated = true, authenticator = auth)

        controller.setSplashVisible(false)
        assertEquals(BiometricLockStatus.LOCKED, controller.state.value.status)
        assertEquals(0, auth.authenticateCallCount)

        controller.onAppForegrounded()
        assertEquals(BiometricLockStatus.AUTHENTICATING, controller.state.value.status)
        assertEquals(1, auth.authenticateCallCount)

        auth.completeLatest(BiometricPromptResult.Succeeded)
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
        assertFalse(controller.state.value.isBlocking)
    }

    // 2. Cold launch while logged out (and !ageVerified)

    @Test
    fun coldLaunchLoggedOutOrAgeUnverifiedNeverBlocksOrPrompts() {
        val auth = FakeBiometricAuthenticator()
        val clock = FakeClock()
        val controller = createController(
            initialAuthenticated = false,
            authenticator = auth,
            clock = clock,
        )

        assertFalse(controller.state.value.isAuthenticated)
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
        assertFalse(controller.state.value.isBlocking)

        controller.setSplashVisible(false)
        controller.onAppForegrounded()
        controller.onAppBackgrounded()
        clock.advanceBy(120_000L)
        controller.onAppForegrounded()
        controller.retryUnlock()

        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
        assertFalse(controller.state.value.isBlocking)
        assertEquals(0, auth.authenticateCallCount)
    }

    // 3. Background < 60_000 ms boundary

    @Test
    fun backgroundBelow60SecondsStaysUnlockedWithZeroReprompts() {
        val auth = FakeBiometricAuthenticator()
        val clock = FakeClock()
        val controller = createController(
            initialAuthenticated = true,
            authenticator = auth,
            clock = clock,
        )

        controller.setSplashVisible(false)
        controller.onAppForegrounded()
        auth.completeLatest(BiometricPromptResult.Succeeded)
        assertEquals(1, auth.authenticateCallCount)
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)

        // 0 ms elapsed
        controller.onAppBackgrounded()
        controller.onAppForegrounded()
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
        assertFalse(controller.state.value.isBlocking)
        assertEquals(1, auth.authenticateCallCount)

        // 59_999 ms elapsed
        controller.onAppBackgrounded()
        clock.advanceBy(59_999L)
        controller.onAppForegrounded()
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
        assertFalse(controller.state.value.isBlocking)
        assertEquals(1, auth.authenticateCallCount)

        // Foreground without prior background (e.g. notification shade / inactive) is a no-op
        clock.advanceBy(120_000L)
        controller.onAppForegrounded()
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
        assertEquals(1, auth.authenticateCallCount)
    }

    // 4. Background >= 60_000 ms boundary

    @Test
    fun backgroundAtOrAbove60SecondsLocksAndPromptsOnForegroundReturn() {
        val auth = FakeBiometricAuthenticator()
        val clock = FakeClock()
        val controller = createController(
            initialAuthenticated = true,
            authenticator = auth,
            clock = clock,
        )

        controller.setSplashVisible(false)
        controller.onAppForegrounded()
        auth.completeLatest(BiometricPromptResult.Succeeded)
        assertEquals(1, auth.authenticateCallCount)

        // Exactly 60_000 ms
        controller.onAppBackgrounded()
        clock.advanceBy(60_000L)
        controller.onAppForegrounded()
        assertEquals(BiometricLockStatus.AUTHENTICATING, controller.state.value.status)
        assertTrue(controller.state.value.isBlocking)
        assertEquals(2, auth.authenticateCallCount)

        auth.completeLatest(BiometricPromptResult.Succeeded)
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
        assertFalse(controller.state.value.isBlocking)

        // 120_000 ms
        controller.onAppBackgrounded()
        clock.advanceBy(120_000L)
        controller.onAppForegrounded()
        assertEquals(BiometricLockStatus.AUTHENTICATING, controller.state.value.status)
        assertTrue(controller.state.value.isBlocking)
        assertEquals(3, auth.authenticateCallCount)

        auth.completeLatest(BiometricPromptResult.Succeeded)
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
        assertFalse(controller.state.value.isBlocking)
    }

    // 5. Interactive login transition (false -> true)

    @Test
    fun interactiveLoginKeepsUnlockedWithoutImmediatePromptThenLocksAfter60Seconds() {
        val auth = FakeBiometricAuthenticator()
        val clock = FakeClock()
        val controller = createController(
            initialAuthenticated = false,
            authenticator = auth,
            clock = clock,
        )

        controller.setSplashVisible(false)
        controller.onAppForegrounded()
        controller.onInteractiveLoginCompleted()

        assertTrue(controller.state.value.isAuthenticated)
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
        assertFalse(controller.state.value.isBlocking)
        assertEquals(0, auth.authenticateCallCount)

        // Short background stays unlocked
        controller.onAppBackgrounded()
        clock.advanceBy(30_000L)
        controller.onAppForegrounded()
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
        assertEquals(0, auth.authenticateCallCount)

        // >= 60_000 ms background locks and prompts
        controller.onAppBackgrounded()
        clock.advanceBy(60_000L)
        controller.onAppForegrounded()
        assertEquals(BiometricLockStatus.AUTHENTICATING, controller.state.value.status)
        assertEquals(1, auth.authenticateCallCount)

        auth.completeLatest(BiometricPromptResult.Succeeded)
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
    }

    // 6. Logout / session invalidation / account deletion (true -> false) & stale callbacks

    @Test
    fun logoutClearsEveryNonUnlockedStateAndDiscardsStaleAuthCallbacks() {
        val auth = FakeBiometricAuthenticator()
        val clock = FakeClock()

        // Clear from LOCKED, FAILED, DEVICE_UNSECURED
        for (targetState in listOf(
            BiometricLockStatus.LOCKED,
            BiometricLockStatus.FAILED,
            BiometricLockStatus.DEVICE_UNSECURED,
        )) {
            val controller = createController(
                initialAuthenticated = true,
                authenticator = auth,
                clock = clock,
            )
            controller.setSplashVisible(false)
            when (targetState) {
                BiometricLockStatus.LOCKED -> Unit
                BiometricLockStatus.FAILED -> {
                    controller.onAppForegrounded()
                    auth.completeLatest(BiometricPromptResult.Cancelled)
                }
                BiometricLockStatus.DEVICE_UNSECURED -> {
                    auth.availability = BiometricAvailability.NO_CREDENTIAL_ENROLLED
                    controller.onAppForegrounded()
                    auth.availability = BiometricAvailability.AVAILABLE
                }
                else -> Unit
            }
            assertEquals(targetState, controller.state.value.status)
            assertTrue(controller.state.value.isBlocking)

            controller.onLoggedOut()
            assertFalse(controller.state.value.isAuthenticated)
            assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
            assertFalse(controller.state.value.isBlocking)
            assertNull(controller.state.value.errorMessage)
        }

        // Clear from AUTHENTICATING and ignore stale in-flight callback captured before logout
        val auth2 = FakeBiometricAuthenticator()
        val controller2 = createController(
            initialAuthenticated = true,
            authenticator = auth2,
            clock = clock,
        )
        controller2.setSplashVisible(false)
        controller2.onAppForegrounded()
        assertEquals(BiometricLockStatus.AUTHENTICATING, controller2.state.value.status)
        assertTrue(auth2.hasPendingPrompt())

        controller2.onLoggedOut()
        assertFalse(controller2.state.value.isAuthenticated)
        assertEquals(BiometricLockStatus.UNLOCKED, controller2.state.value.status)
        assertFalse(controller2.state.value.isBlocking)

        // Late failure callback from pre-logout prompt must be ignored
        auth2.completeOldest(BiometricPromptResult.Failed("late error"))
        assertFalse(controller2.state.value.isAuthenticated)
        assertEquals(BiometricLockStatus.UNLOCKED, controller2.state.value.status)
        assertNull(controller2.state.value.errorMessage)

        // Logging back in works normally and ignores any even-older callback
        controller2.onInteractiveLoginCompleted()
        assertTrue(controller2.state.value.isAuthenticated)
        assertEquals(BiometricLockStatus.UNLOCKED, controller2.state.value.status)

        controller2.onAppBackgrounded()
        clock.advanceBy(60_000L)
        controller2.onAppForegrounded()
        assertEquals(BiometricLockStatus.AUTHENTICATING, controller2.state.value.status)

        // Stale callback captured before onInteractiveLoginCompleted() is also ignored
        val countBefore = auth2.authenticateCallCount
        controller2.onInteractiveLoginCompleted()
        assertEquals(BiometricLockStatus.UNLOCKED, controller2.state.value.status)
        auth2.completeLatest(BiometricPromptResult.Cancelled)
        assertEquals(BiometricLockStatus.UNLOCKED, controller2.state.value.status)
        assertNull(controller2.state.value.errorMessage)
        assertEquals(countBefore, auth2.authenticateCallCount)
    }

    // 7. Token refresh / syncAuthenticatedSession(true) while unlocked

    @Test
    fun syncAuthenticatedSessionTrueWhileUnlockedDoesNotLockOrPrompt() {
        val auth = FakeBiometricAuthenticator()
        val controller = createController(initialAuthenticated = true, authenticator = auth)

        controller.setSplashVisible(false)
        controller.onAppForegrounded()
        auth.completeLatest(BiometricPromptResult.Succeeded)
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)

        controller.syncAuthenticatedSession(true)
        assertTrue(controller.state.value.isAuthenticated)
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
        assertFalse(controller.state.value.isBlocking)
        assertEquals(1, auth.authenticateCallCount)

        // External session invalidation via syncAuthenticatedSession(false) clears lock
        controller.syncAuthenticatedSession(false)
        assertFalse(controller.state.value.isAuthenticated)
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
        assertFalse(controller.state.value.isBlocking)
    }

    // 8. Self-triggering & concurrent prompt guard

    @Test
    fun lifecycleTransitionsAndDuplicateTriggersWhileAuthenticatingAreIgnored() {
        val auth = FakeBiometricAuthenticator()
        val clock = FakeClock()
        val controller = createController(
            initialAuthenticated = true,
            authenticator = auth,
            clock = clock,
        )

        controller.setSplashVisible(false)
        controller.onAppForegrounded()
        assertEquals(BiometricLockStatus.AUTHENTICATING, controller.state.value.status)
        assertEquals(1, auth.authenticateCallCount)

        // Simulate API 24-29 DeviceCredentialHandlerActivity causing ON_STOP -> ON_START while prompt is open
        controller.onAppBackgrounded()
        clock.advanceBy(120_000L)
        controller.onAppForegrounded()
        controller.triggerAuthenticationIfNeeded()
        controller.retryUnlock()

        assertEquals(BiometricLockStatus.AUTHENTICATING, controller.state.value.status)
        assertEquals(1, auth.authenticateCallCount)

        // Completing the prompt unlocks cleanly and does not apply a spurious background timestamp
        auth.completeLatest(BiometricPromptResult.Succeeded)
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
        assertFalse(controller.state.value.isBlocking)

        // A stray onAppForegrounded right after unlocking must not re-lock
        controller.onAppForegrounded()
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
        assertEquals(1, auth.authenticateCallCount)
    }

    @Test
    fun unbindAuthenticatorDuringAuthenticatingResetsToLockedAndDiscardsStaleCallback() {
        val auth1 = FakeBiometricAuthenticator()
        val auth2 = FakeBiometricAuthenticator()
        val controller = createController(initialAuthenticated = true, authenticator = auth1)

        controller.setSplashVisible(false)
        controller.onAppForegrounded()
        assertEquals(BiometricLockStatus.AUTHENTICATING, controller.state.value.status)

        controller.unbindAuthenticator(auth1)
        assertEquals(BiometricLockStatus.LOCKED, controller.state.value.status)

        // Old callback arriving after unbind must be ignored
        auth1.completeLatest(BiometricPromptResult.Succeeded)
        assertEquals(BiometricLockStatus.LOCKED, controller.state.value.status)

        // Re-binding a new Activity authenticator and foregrounding prompts cleanly
        controller.bindAuthenticator(auth2)
        controller.onAppForegrounded()
        assertEquals(BiometricLockStatus.AUTHENTICATING, controller.state.value.status)
        assertEquals(1, auth2.authenticateCallCount)

        auth2.completeLatest(BiometricPromptResult.Succeeded)
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
    }

    // 9. Passcode fallback & failure/cancel recovery

    @Test
    fun userCancelEntersFailedWithoutAutoLoopAndRetryUnlocks() {
        val auth = FakeBiometricAuthenticator()
        val controller = createController(initialAuthenticated = true, authenticator = auth)

        controller.setSplashVisible(false)
        controller.onAppForegrounded()
        assertEquals(1, auth.authenticateCallCount)

        auth.completeLatest(BiometricPromptResult.Cancelled)
        assertEquals(BiometricLockStatus.FAILED, controller.state.value.status)
        assertTrue(controller.state.value.isBlocking)
        assertNotNull(controller.state.value.errorMessage)

        // Returning to foreground in FAILED must NOT auto-loop
        controller.onAppBackgrounded()
        controller.onAppForegrounded()
        assertEquals(BiometricLockStatus.FAILED, controller.state.value.status)
        assertEquals(1, auth.authenticateCallCount)

        // User taps Unlock -> re-prompts and succeeds
        controller.retryUnlock()
        assertEquals(BiometricLockStatus.AUTHENTICATING, controller.state.value.status)
        assertEquals(2, auth.authenticateCallCount)

        auth.completeLatest(BiometricPromptResult.Succeeded)
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
        assertFalse(controller.state.value.isBlocking)
        assertNull(controller.state.value.errorMessage)
    }

    @Test
    fun biometricLockoutShowsGuidanceAndRetryWithPasscodeFallbackUnlocks() {
        val auth = FakeBiometricAuthenticator()
        val controller = createController(initialAuthenticated = true, authenticator = auth)

        controller.setSplashVisible(false)
        controller.onAppForegrounded()
        val lockoutMsg = "Too many biometric attempts. Tap Unlock to verify with your device passcode."
        auth.completeLatest(BiometricPromptResult.Failed(lockoutMsg, isLockout = true))

        assertEquals(BiometricLockStatus.FAILED, controller.state.value.status)
        assertTrue(controller.state.value.isBlocking)
        assertEquals(lockoutMsg, controller.state.value.errorMessage)

        controller.retryUnlock()
        assertEquals(BiometricLockStatus.AUTHENTICATING, controller.state.value.status)
        assertEquals(2, auth.authenticateCallCount)

        auth.completeLatest(BiometricPromptResult.Succeeded)
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
        assertFalse(controller.state.value.isBlocking)
        assertNull(controller.state.value.errorMessage)
    }

    // 10. Device unsecured (NO_CREDENTIAL_ENROLLED)

    @Test
    fun deviceUnsecuredBlocksReChecksOnForegroundAndClearsOnLogout() {
        val auth = FakeBiometricAuthenticator(availability = BiometricAvailability.NO_CREDENTIAL_ENROLLED)
        val controller = createController(initialAuthenticated = true, authenticator = auth)

        controller.setSplashVisible(false)
        controller.onAppForegrounded()

        assertEquals(BiometricLockStatus.DEVICE_UNSECURED, controller.state.value.status)
        assertTrue(controller.state.value.isBlocking)
        assertEquals(BiometricLockController.DEVICE_UNSECURED_MESSAGE, controller.state.value.errorMessage)
        assertEquals(0, auth.authenticateCallCount)

        // Foreground return while still unsecured stays DEVICE_UNSECURED
        controller.onAppBackgrounded()
        controller.onAppForegrounded()
        assertEquals(BiometricLockStatus.DEVICE_UNSECURED, controller.state.value.status)
        assertEquals(0, auth.authenticateCallCount)

        // User enrolls device passcode/biometrics in Settings and returns to foreground
        auth.availability = BiometricAvailability.AVAILABLE
        controller.onAppForegrounded()
        assertEquals(BiometricLockStatus.AUTHENTICATING, controller.state.value.status)
        assertEquals(1, auth.authenticateCallCount)

        auth.completeLatest(BiometricPromptResult.Succeeded)
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
        assertFalse(controller.state.value.isBlocking)
        assertNull(controller.state.value.errorMessage)

        // Also verify onLoggedOut() clears DEVICE_UNSECURED
        val controller2 = createController(
            initialAuthenticated = true,
            authenticator = FakeBiometricAuthenticator(BiometricAvailability.NO_CREDENTIAL_ENROLLED),
        )
        controller2.setSplashVisible(false)
        controller2.onAppForegrounded()
        assertEquals(BiometricLockStatus.DEVICE_UNSECURED, controller2.state.value.status)

        controller2.onLoggedOut()
        assertFalse(controller2.state.value.isAuthenticated)
        assertEquals(BiometricLockStatus.UNLOCKED, controller2.state.value.status)
        assertFalse(controller2.state.value.isBlocking)
        assertNull(controller2.state.value.errorMessage)
    }

    @Test
    fun disabledSettingSkipsColdLaunchAndBackgroundLocks() {
        val auth = FakeBiometricAuthenticator()
        val clock = FakeClock()
        val controller = createController(
            initialAuthenticated = true,
            initialEnabled = false,
            authenticator = auth,
            clock = clock,
        )

        assertFalse(controller.state.value.isEnabled)
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
        assertFalse(controller.state.value.isBlocking)

        controller.setSplashVisible(false)
        controller.onAppForegrounded()
        assertEquals(0, auth.authenticateCallCount)
        assertFalse(controller.state.value.isBlocking)

        // Background past timeout stays unlocked while disabled.
        controller.onAppBackgrounded()
        clock.advanceBy(120_000L)
        controller.onAppForegrounded()
        assertEquals(0, auth.authenticateCallCount)
        assertFalse(controller.state.value.isBlocking)
    }

    @Test
    fun toggleEnabledUnlocksWhenTurnedOffAndReArmsBackgroundLockWhenTurnedOn() {
        val auth = FakeBiometricAuthenticator()
        val clock = FakeClock()
        val controller = createController(
            initialAuthenticated = true,
            initialEnabled = true,
            authenticator = auth,
            clock = clock,
        )

        // Disabling while locked immediately unlocks.
        controller.setEnabled(false)
        assertFalse(controller.state.value.isEnabled)
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
        assertFalse(controller.state.value.isBlocking)

        // Re-enabling keeps active session unlocked, then locks after background timeout.
        controller.setSplashVisible(false)
        controller.onAppForegrounded()
        controller.setEnabled(true)
        assertTrue(controller.state.value.isEnabled)
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)
        assertFalse(controller.state.value.isBlocking)

        controller.onAppBackgrounded()
        clock.advanceBy(BiometricLockController.DEFAULT_LOCK_TIMEOUT_MS)
        controller.onAppForegrounded()
        assertEquals(BiometricLockStatus.AUTHENTICATING, controller.state.value.status)
        assertTrue(controller.state.value.isBlocking)
        assertEquals(1, auth.authenticateCallCount)
    }

    @Test
    fun requestDisableRequiresAuthenticationAndHandlesCancelFailSuccessAndUnsecured() {
        val auth = FakeBiometricAuthenticator()
        val controller = createController(initialAuthenticated = true, authenticator = auth)
        controller.setSplashVisible(false)
        controller.onAppForegrounded()
        auth.completeLatest(BiometricPromptResult.Succeeded)
        assertEquals(BiometricLockStatus.UNLOCKED, controller.state.value.status)

        var disabledCount = 0

        // Cancelled -> stays enabled, callback NOT invoked, error shown
        controller.requestDisable { disabledCount++ }
        assertTrue(controller.state.value.isConfirmingDisable)
        assertEquals(2, auth.authenticateCallCount)
        auth.completeLatest(BiometricPromptResult.Cancelled)
        assertFalse(controller.state.value.isConfirmingDisable)
        assertTrue(controller.state.value.isEnabled)
        assertEquals(0, disabledCount)
        assertEquals(
            "Authentication required to disable Biometric App Lock.",
            controller.state.value.disableErrorMessage,
        )

        // Failed -> stays enabled, callback NOT invoked, error shown
        controller.requestDisable { disabledCount++ }
        auth.completeLatest(BiometricPromptResult.Failed("Mismatch"))
        assertFalse(controller.state.value.isConfirmingDisable)
        assertTrue(controller.state.value.isEnabled)
        assertEquals(0, disabledCount)
        assertEquals("Mismatch", controller.state.value.disableErrorMessage)

        // Succeeded -> disabled, callback invoked once, error cleared
        controller.requestDisable { disabledCount++ }
        auth.completeLatest(BiometricPromptResult.Succeeded)
        assertFalse(controller.state.value.isConfirmingDisable)
        assertFalse(controller.state.value.isEnabled)
        assertEquals(1, disabledCount)
        assertNull(controller.state.value.disableErrorMessage)

        // Device without credential enrolled -> allows disabling without getting trapped
        val unsecuredAuth = FakeBiometricAuthenticator(BiometricAvailability.NO_CREDENTIAL_ENROLLED)
        val unsecuredController = createController(initialAuthenticated = true, authenticator = unsecuredAuth)
        var unsecuredDisabled = 0
        unsecuredController.requestDisable { unsecuredDisabled++ }
        assertFalse(unsecuredController.state.value.isEnabled)
        assertEquals(1, unsecuredDisabled)
        assertEquals(0, unsecuredAuth.authenticateCallCount)
    }

    @Test
    fun requestEnableBlocksWhenDeviceUnsecuredAndEnablesWhenAvailable() {
        val auth = FakeBiometricAuthenticator(BiometricAvailability.NO_CREDENTIAL_ENROLLED)
        val controller = createController(
            initialAuthenticated = true,
            initialEnabled = false,
            authenticator = auth,
        )
        var enabledCount = 0

        // Unsecured device -> blocked with inline guidance, callback NOT invoked
        controller.requestEnable { enabledCount++ }
        assertFalse(controller.state.value.isEnabled)
        assertEquals(0, enabledCount)
        assertEquals(
            "Set a device passcode or biometric lock in Settings first.",
            controller.state.value.disableErrorMessage,
        )

        // Temporarily unavailable -> blocked, callback NOT invoked
        auth.availability = BiometricAvailability.TEMPORARILY_UNAVAILABLE
        controller.requestEnable { enabledCount++ }
        assertFalse(controller.state.value.isEnabled)
        assertEquals(0, enabledCount)
        assertEquals(
            "Biometrics temporarily unavailable. Try again.",
            controller.state.value.disableErrorMessage,
        )

        // Available -> enabled, callback invoked once, error cleared
        auth.availability = BiometricAvailability.AVAILABLE
        controller.requestEnable { enabledCount++ }
        assertTrue(controller.state.value.isEnabled)
        assertEquals(1, enabledCount)
        assertNull(controller.state.value.disableErrorMessage)
    }
}
