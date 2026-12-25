# Ace Kicker Cross-Platform UI Test ID Catalog

Canonical UI test identifiers shared across **Android** (Jetpack Compose `Modifier.testTag(...)` exposed via `testTagsAsResourceId = true` for Maestro `id:` selectors) and **iOS** (SwiftUI `.accessibilityIdentifier(...)`).

## Android Maestro Wiring

- Root window: `ClubPokerRoot` in [MainActivity.kt](../app/src/main/kotlin/com/example/clubpoker/MainActivity.kt) enables `Modifier.semantics { testTagsAsResourceId = true }`.
- Separate dialog/sheet windows: Compose `AlertDialog` and `ModalBottomSheet` render in dedicated dialog windows and do not inherit semantics from the Activity root. Each instrumented dialog/sheet root (`AuthScreen` age gate dialog, `BiometricLockOverlay`, `LobbyScreen` join dialog, `NotificationsSheet`, `StatsProPaywallSheet`, `BuyInBottomSheet`) also applies `Modifier.semantics { testTagsAsResourceId = true }`.
- Debug server override: In `BuildConfig.DEBUG` builds only, `MainActivity` accepts `--es e2e_server_url <http|https URL>` via `onCreate` and `onNewIntent` (validated via `sanitizeE2eServerUrl`) before rendering.
- Application ID: `com.shekhardokania.clubpoker` (activity component: `com.shekhardokania.clubpoker/com.example.clubpoker.MainActivity`).

> Status legend:
> - **Implemented** — `Modifier.testTag(...)` is wired in `poker-android`.
> - **iOS-pending / N/A on Android** — Canonical ID reserved for cross-platform parity; no matching Android composable exists today.

## Summary Counts

| Category | Canonical IDs | Implemented (Android) | iOS-pending / N/A (Android) |
| --- | ---: | ---: | ---: |
| Auth | 18 | 17 | 1 |
| Lobby / Nav | 11 | 8 | 3 |
| Table | 27 | 27 | 0 |
| Tournament | 6 | 5 | 1 |
| Stats & Billing | 5 | 5 | 0 |
| Notifications | 4 | 4 | 0 |
| Screen States | 8 | 8 | 0 |
| **Total** | **79** | **74** | **5** |

## Auth

| Test ID | Android Status | File & Control | Notes |
| --- | --- | --- | --- |
| `auth_dev_phone_input` | iOS-pending / N/A on Android | — | Android Sandbox Quick Login uses nickname only (no phone input field). |
| `auth_dev_name_input` | Implemented | `ui/auth/AuthScreen.kt` (`OutlinedTextField` "Player Nickname") | Visible only when `BuildConfig.DEBUG && providers.devLoginEnabled`. |
| `auth_dev_signin_btn` | Implemented | `ui/auth/AuthScreen.kt` (`OutlinedButton` "Enter Sandbox") | Visible only when `BuildConfig.DEBUG && providers.devLoginEnabled`. |
| `auth_age_confirm_btn` | Implemented | `ui/auth/AuthScreen.kt` (`Button` "I am 18 or older") | Inside mandatory 18+ `AlertDialog` (sets `testTagsAsResourceId = true`). |
| `auth_google_btn` | Implemented | `ui/auth/AuthScreen.kt` (`Button` Google Sign-In) | Shown when Google provider is enabled by server & remote config. |
| `auth_apple_btn` | Implemented | `ui/auth/AuthScreen.kt` (`Button` Sign in with Apple) | Shown when Apple provider is enabled by server & remote config. |
| `auth_facebook_btn` | Implemented | `ui/auth/AuthScreen.kt` (`Button` Facebook Login) | Debug-only or when remote config enables Facebook. |
| `auth_phone_country_btn` | Implemented | `ui/auth/PhoneAuthCard.kt` (`OutlinedButton` Country calling code selector) | Shown in `ENTER_PHONE` step when `providers.phone.enabled && remoteConfig.auth.phoneEnabled`. |
| `auth_phone_input` | Implemented | `ui/auth/PhoneAuthCard.kt` (`OutlinedTextField` Phone Number) | Shown in `ENTER_PHONE` step; accepts national digits or `+`-prefixed E.164. |
| `auth_phone_send_btn` | Implemented | `ui/auth/PhoneAuthCard.kt` (`PokerPrimaryButton` "Send Code") | Requests SMS OTP via `POST /v1/auth/phone/request`. |
| `auth_phone_otp_input` | Implemented | `ui/auth/PhoneAuthCard.kt` (`OutlinedTextField` Verification Code) | Shown in `ENTER_CODE` step (`ContentType.SmsOtpCode`). |
| `auth_phone_verify_btn` | Implemented | `ui/auth/PhoneAuthCard.kt` (`PokerPrimaryButton` "Verify & Sign In") | Verifies OTP via `POST /v1/auth/phone/verify`. |
| `auth_phone_resend_btn` | Implemented | `ui/auth/PhoneAuthCard.kt` (`TextButton` "Resend Code" / countdown) | Driven by `SystemClock.elapsedRealtime()` deadline so app-switching does not stall timer. |
| `biometric_lock_overlay` | Implemented | `ui/auth/BiometricLockOverlay.kt` (full-screen `Dialog` root `Box`) | Non-dismissible `Dialog` (`testTagsAsResourceId = true`) covering app while session is locked. |
| `biometric_unlock_btn` | Implemented | `ui/auth/BiometricLockOverlay.kt` (`PokerPrimaryButton` / `PokerSecondaryButton`) | Retries native biometric/passcode prompt (`Unlock` / `Try Again` / `Verifying…`). |
| `biometric_settings_btn` | Implemented | `ui/auth/BiometricLockOverlay.kt` (`PokerPrimaryButton` "Open Settings") | Shown only in `DEVICE_UNSECURED` state to open system security/biometric settings. |
| `biometric_signout_btn` | Implemented | `ui/auth/BiometricLockOverlay.kt` (`PokerSecondaryButton` "Sign Out") | Signs out cleanly back to `AuthScreen`. |
| `biometric_lock_error` | Implemented | `ui/auth/BiometricLockOverlay.kt` (error banner `Text`) | Shown when `BiometricLockState.errorMessage` is non-blank. |

## Lobby / Navigation

| Test ID | Android Status | File & Control | Notes |
| --- | --- | --- | --- |
| `nav_tab_lobby` | iOS-pending / N/A on Android | — | Android uses hub-and-spoke navigation with `LobbyScreen` as root (no bottom tab bar). |
| `nav_tab_clubs` | iOS-pending / N/A on Android | — | Android opens Clubs via `"Manage / Join"` / `"Create / Join"` CTA in `LobbyScreen`. |
| `nav_tab_history` | iOS-pending / N/A on Android | — | Android switches live vs ended tables via `"History (...)"` `FilterChip` in `LobbyScreen`. |
| `lobby_join_code_input` | Implemented | `ui/lobby/LobbyScreen.kt` (`OutlinedTextField` in Join Table dialog) | Tap `"Join Code"` on Lobby first to open dialog (`testTagsAsResourceId = true`). |
| `lobby_join_btn` | Implemented | `ui/lobby/LobbyScreen.kt` (`Button` "Join Table" in Join Table dialog) | Confirm button inside Join Table dialog. |
| `lobby_notif_bell` | Implemented | `ui/notifications/NotificationsSheet.kt` (`NotificationBellButton` `IconButton`) | Shown in `LobbyScreen` and `ClubsScreen` top bars. |
| `lobby_notif_badge` | Implemented | `ui/notifications/NotificationsSheet.kt` (`NotificationBellButton` badge `Box`) | Rendered only when `unreadCount > 0`. |
| `lobby_stats_card` | Implemented | `ui/lobby/LobbyScreen.kt` ("Table Intel" `Card`) | Shown when `remoteConfig.stats.enabled` is true. |
| `lobby_stats_open_btn` | Implemented | `ui/lobby/LobbyScreen.kt` ("Open" pill `Row` in Stats header) | Opens `PlayerStatsScreen`. |
| `lobby_quick_seat_btn` | Implemented | `ui/lobby/LobbyScreen.kt` ("Quick Seat" `Button` in Tables action bar) | Tagged on the always-present action bar button to avoid duplicate IDs with empty-state card. |
| `lobby_tournaments_toggle` | Implemented | `ui/lobby/LobbyScreen.kt` ("Show All" / "Show Less" pill `Row`) | Rendered when `myTournaments.size > 3`. |

## Table

| Test ID | Android Status | File & Control | Notes |
| --- | --- | --- | --- |
| `table_seat_0` .. `table_seat_8` | Implemented | `ui/table/TableScreen.kt` (`SeatNode`) | Applied to whichever single branch renders for that seat (empty dot, `+ Sit` circle, or occupied seat container). |
| `table_sit_confirm_btn` | Implemented | `ui/table/TableScreen.kt` (`BuyInBottomSheet` confirm `Button`) | Label is `"Sit Down & Buy In"` or `"Request Buy-in"`; sheet root sets `testTagsAsResourceId = true`. |
| `action_fold` | Implemented | `ui/table/TableScreen.kt` (`OneHandedActionBar` Fold `Button`) | Available in Classic / One-Handed mode. Real-World mode uses upward card-muck gesture on `hole_cards_tray`. |
| `action_check_call` | Implemented | `ui/table/TableScreen.kt` (`OneHandedActionBar` Check/Call `Button`) | Available in Classic / One-Handed mode. |
| `action_bet_raise` | Implemented | `ui/table/TableScreen.kt` (`OneHandedActionBar` Bet/Raise/All-In `Button`) & `ui/table/RealWorldActionTray.kt` (radial wheel `Box` during hero turn) | Mutually exclusive control modes; never rendered simultaneously. |
| `action_allin_preset` | Implemented | `ui/table/TableScreen.kt` (`OneHandedActionBar` preset pill when `preset.label == "All-In"`) | Rendered when All-In sizing is legal for the current street/variant. |
| `hole_cards_tray` | Implemented | `ui/table/PeekableHoleCardTray.kt` (root `Box`) | Shared by both `OneHanded` (`HeroZone`) and `RealWorldSplitTableLayout`. |
| `rit_accept_btn` | Implemented | `ui/table/TableScreen.kt` (`HeroZone` `"YES"` button) & `ui/table/RealWorldActionTray.kt` (`"YES (2x)"` button) | Shown only when `state.ritOffered && isRitEligible` (and hero has not voted in Real-World mode). |
| `table_conn_banner` | Implemented | `ui/table/TableScreen.kt` (Disconnect / Server Unavailable `Column`) | Appears after grace delay while `RECONNECTING` / `DISCONNECTED`. |
| `table_pot_label` | Implemented | `ui/table/TableScreen.kt` (Pot pill `Text`) | Visible when `state.potTotal > 0 && !state.isPaused && !state.tableTerminated`. |
| `table_hud_seat_0` .. `table_hud_seat_8` | Implemented | `ui/table/TableScreen.kt` (`SeatNode` opponent HUD pill `Row`) | Rendered only for non-hero seats with `showStatsPill == true` (`>= 5` hands, stats enabled, not suppressed). |

## Tournament

| Test ID | Android Status | File & Control | Notes |
| --- | --- | --- | --- |
| `tourney_register_btn` | Implemented | `ui/clubs/TournamentLobbyScreen.kt` (`TournamentPrimaryCtaRow` Register / Late Register `Button`) | Shown when player is unregistered (or removed) and late reg is open. |
| `tourney_enter_table_btn` | Implemented | `ui/clubs/TournamentLobbyScreen.kt` (`TournamentPrimaryCtaRow` `"Take Seat"` `Button`) | Shown when `myEntry.status == SEATED && myEntry.tableId != null`. |
| `tourney_director_tab` | iOS-pending / N/A on Android | — | Android renders director controls inline in `DirectorControlsBar` above the tabs for Owners/Managers. |
| `tourney_players_tab` | Implemented | `ui/clubs/TournamentLobbyScreen.kt` (`TournamentLobbyTab.PLAYERS` tab `Column`) | Switches to Players standings & pending approvals view. |
| `tourney_results_card` | Implemented | `ui/clubs/TournamentLobbyScreen.kt` (`TournamentScorecardCard` root `Box`) | Rendered on Prizes/Results tab once tournament results are loaded. |
| `tourney_pending_badge` | Implemented | `ui/clubs/TournamentLobbyScreen.kt` (Players tab pending count pill `Text`) | Shown to directors while non-terminal tournament has pending entries. |

## Stats & Billing

| Test ID | Android Status | File & Control | Notes |
| --- | --- | --- | --- |
| `stats_trial_btn` | Implemented | `ui/stats/StatsProPaywallSheet.kt` (`Button` "Start X-Day Free Trial") | Inside `ModalBottomSheet` (`testTagsAsResourceId = true`); shown when `trialAvailable == true`. |
| `stats_unlock_pass_btn` | Implemented | `ui/stats/PlayerStatsScreen.kt` (`ProStatusBannerCard` `"Try Free"` / `"Upgrade"` `Button`) | Opens `StatsProPaywallSheet` to start trial or redeem a Hosting Credit Pass. |
| `stats_play_hand_btn` | Implemented | `ui/stats/PlayerStatsScreen.kt` (`Button` "Play a Hand") | Shown when `handsDealt < minHandsForArchetype`. |
| `billing_pack_starter` | Implemented | `ui/billing/BillingRunwayScreen.kt` (`CreditPackRow` Top Up `Button`) | Attached when `pack.sku` contains `"starter"` (e.g., `pack_starter_10`). |
| `grievance_submit_btn` | Implemented | `ui/compliance/GrievanceScreen.kt` (`Button` "Submit Report") | Submits grievance report form. |

## Notifications

| Test ID | Android Status | File & Control | Notes |
| --- | --- | --- | --- |
| `notif_chip_all` | Implemented | `ui/notifications/NotificationsSheet.kt` (`FilterChip` "All") | Inside `ModalBottomSheet` (`testTagsAsResourceId = true`). |
| `notif_chip_action` | Implemented | `ui/notifications/NotificationsSheet.kt` (`FilterChip` "Action Needed") | Shown when notifications list is non-empty. |
| `notif_chip_unread` | Implemented | `ui/notifications/NotificationsSheet.kt` (`FilterChip` "Unread") | Shown when notifications list is non-empty. |
| `notif_mark_all_read_btn` | Implemented | `ui/notifications/NotificationsSheet.kt` (`TextButton` "Mark all read") | Shown when there are unread FYI notifications. |

## Screen States

| Test ID | Android Status | File & Control | Notes |
| --- | --- | --- | --- |
| `state_loading` | Implemented | `ui/common/ScreenStatePrimitives.kt` (`PokerScreenStateHost` loading container) | Rendered while initial content loads (`DelayedLoadingSpinner`). |
| `state_empty` | Implemented | `ui/common/ScreenStatePrimitives.kt` (`PokerStateCard` for `ScreenStateKind.EMPTY`) | Adopted in `ClubsScreen`, `HandHistoryScreen`, `PlayerStatsScreen`. |
| `state_error` | Implemented | `ui/common/ScreenStatePrimitives.kt` (`PokerStateCard` for `ScreenStateKind.ERROR`) | Adopted in `ClubsScreen`, `HandHistoryScreen`, `PlayerStatsScreen`. |
| `state_offline` | Implemented | `ui/common/ScreenStatePrimitives.kt` (`PokerStateCard` for `ScreenStateKind.OFFLINE`) | Canonical offline card with Retry button. |
| `state_disabled` | Implemented | `ui/common/ScreenStatePrimitives.kt` (`PokerStateCard` for `ScreenStateKind.DISABLED`) | Canonical disabled / feature-gated card with optional badge. |
| `state_content` | Implemented | `ui/common/ScreenStatePrimitives.kt` (`PokerScreenStateHost` content wrapper) | Rendered when screen has content to display. |
| `state_retry_btn` | Implemented | `ui/common/ScreenStatePrimitives.kt` (`PokerStateCard` Retry `OutlinedButton`) | `>= 48dp` height; shown on `ERROR` and `OFFLINE` states. |
| `state_cta_btn` | Implemented | `ui/common/ScreenStatePrimitives.kt` (`PokerStateCard` CTA `Button`) | `>= 48dp` height; shown when optional CTA label/handler is provided. |
