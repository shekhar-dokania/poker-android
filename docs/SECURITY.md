# Ace Kicker Android — Security Controls

This document tracks the implemented client-side security controls for `poker-android` (`com.shekhardokania.clubpoker`) and planned follow-up waves.

## Wave 1 Controls (Implemented)

| ID | Control | Location | Details |
|---|---|---|---|
| **SEC-23** | Header-only Tournament WS Auth | `app/src/main/kotlin/com/example/clubpoker/data/PokerWebSocketClient.kt` | `TournamentLobbyWsClient` connects to `/ws?tournament_id=<id>` (plus optional `invite_code`) and sends the JWT strictly in `Authorization: Bearer <jwt>`. The `?token=` query parameter is no longer generated or sent. |
| **SEC-23** | Sentry `beforeSend` / `beforeBreadcrumb` Scrubbing | `app/src/main/kotlin/com/example/clubpoker/data/SentryScrubber.kt`, `app/src/main/kotlin/com/example/clubpoker/ClubPokerApplication.kt` | Pure-Kotlin scrubber redacts `Bearer` tokens, raw JWTs, sensitive query/fragment parameters (`token`, `access_token`, `refresh_token`, `id_token`, `jwt`, `code`, `state`, `invite_code`, `secret`, `sig`, etc.), sensitive headers (`Authorization`, `Cookie`, `Set-Cookie`, `X-Admin-Secret`, etc.), billing purchase/payload tokens, and PII fields (`email`, `ipAddress`, `username`) before events or breadcrumbs leave the device. |
| **SEC-22** | Play Billing Account Binding | `app/src/main/kotlin/com/example/clubpoker/billing/PlayBillingManager.kt` | `launchBillingFlow` sets `BillingFlowParams.setObfuscatedAccountId(...)` to the deterministic 64-char lowercase hex SHA-256 of `"acekicker:user:$userId"` so purchases bind to a single Ace Kicker account without exposing raw user identifiers. |
| **SEC-27** | Release R8, Mapping Upload & Strict Keystore Signing | `app/build.gradle.kts`, `app/proguard-rules.pro`, `scripts/release_play.sh` | `release` (and `sandbox` via `initWith`) enables `isMinifyEnabled = true` and `isShrinkResources = true` with keep rules for app Protobuf models, Kotlinx Serialization, OkHttp/Okio, Sentry, Play Billing, Firebase/GMS, Credential Manager/Google ID, Tink/Security Crypto, and Facebook SDK (`-keepattributes SourceFile,LineNumberTable`). After `./gradlew "${TASK}"` succeeds, `scripts/release_play.sh` uploads `app/build/outputs/mapping/<variant>/mapping.txt` via `sentry-cli upload-proguard` when `SENTRY_AUTH_TOKEN` and `sentry-cli` are available (`SENTRY_ORG`, default `ace-kicker`; `SENTRY_PROJECT`, default `ace-kicker-android`), and fails loudly when `REQUIRE_SENTRY_UPLOAD=1` is set and either is missing. Silent fallback to debug signing is removed; Gradle throws an explicit `GradleException` if a `release`/`sandbox` assemble, bundle, package, install, or signing task runs without `UPLOAD_STORE_FILE`, `UPLOAD_STORE_PASSWORD`, `UPLOAD_KEY_ALIAS`, and `UPLOAD_KEY_PASSWORD` in `local.properties`. `debug` builds and unit tests are unaffected. |
| **SEC-27** | HTTPS-Only Production Network Config | `app/src/main/res/xml/network_security_config.xml`, `app/src/debug/res/xml/network_security_config.xml` | Main/release/sandbox network config enforces `cleartextTrafficPermitted="false"` globally. Loopback cleartext exceptions (`127.0.0.1`, `10.0.2.2`, `localhost`) live strictly in the `debug` source set. |
| **SEC-27** | Notification Intent Extra Spoofing Guard | `app/src/main/kotlin/com/example/clubpoker/notifications/ClubPokerPushManager.kt`, `ClubPokerFirebaseMessagingService.kt`, `MainActivity.kt` | Exported `MainActivity` only honors notification-tap routing extras (`notif_kind`, `notif_club_id`, `notif_table_id`, `notif_tournament_id`, `notif_notification_id`, and legacy fallback keys) when `notif_internal_nonce` matches an internal per-process random nonce (constant-time `MessageDigest.isEqual`) stamped solely by `ClubPokerFirebaseMessagingService`. Trade-off: if the OS kills the app process before the user taps a tray notification, cold-start opens the app normally without routing the stale extras. |
| **SEC-27** | Debug-Gated LAN URL | `app/src/main/kotlin/com/example/clubpoker/data/ServerEnvironment.kt` | `ServerEnvironment.MAC_LAN_URL` (`192.168.1.158:8443`) evaluates to `""` outside `BuildConfig.DEBUG` so R8 strips it from release/sandbox builds, and `presetFor("")` never resolves to `ServerPreset.LAN`. |
| **SEC-27** | Deep-Link Host & Scheme Allowlist | `app/src/main/kotlin/com/example/clubpoker/data/ApiModels.kt` | `extractClubInviteCode`, `extractSharedHandSlug`, `extractSharedHandId`, `extractTournamentInviteCode`, and `extractTableRoomCode` require allowlisted schemes (`clubpoker://`, `acekicker://`) or `https://` hosts (`acekicker.app`, `api.acekicker.app`). `staging.acekicker.app` / `staging-api.acekicker.app` are permitted only when `BuildConfig.ALLOW_ENV_SWITCH` is true, and local HTTP loopback only when `BuildConfig.DEBUG` is true. Rejects `user@host`, backslashes, whitespace/control chars, non-443 HTTPS ports, trailing dots, and lookalike subdomains (e.g. `acekicker.app.evil.com`). |
| **SEC-31** | OWASP CSV Formula Neutralization | `app/src/main/kotlin/com/example/clubpoker/data/ApiModels.kt` | Shared `escapeCsvCell` prefixes string cells starting with `=`, `+`, `-`, `@`, `\t`, or `\r` with `'` and RFC-4180 quotes values containing `,`, `"`, `\n`, or `\r`. Applied in `formatCombinedLedgerCsv` and `formatTournamentResultsCsv` (including `status.label`). Numeric columns remain unquoted numbers. |
| **P0 #5** | Google Play Data Safety Form Mapping | `docs/PLAY_DATA_SAFETY.md` | Code-verified Google Play Console Data Safety mapping covering collected vs. non-collected data types, Sentry `sendDefaultPii = false` + scrubber redaction, authenticated diagnostic report `user_id` linkage, HTTPS/WSS transport encryption, disabled backups, and in-app (`DELETE /v1/users/me`) + web (`https://acekicker.app/data-deletion`) account deletion paths. |
| **P0 #8** | CI Secret Scanning (`gitleaks`) | `.github/workflows/ci.yml` | Dedicated `secret-scan` workflow job runs `gitleaks/gitleaks-action@v2` over full git history (`fetch-depth: 0`) on every push and pull request. |

## Wave 2 Controls — Phase 1 (Implemented)

| ID | Control | Location | Details |
|---|---|---|---|
| **SEC-27** | Screen Privacy Guard (`FLAG_SECURE` toggle) | `app/src/main/kotlin/com/example/clubpoker/data/UserPreferencesStore.kt`, `app/src/main/kotlin/com/example/clubpoker/ui/table/TableScreen.kt` | Opt-in `tableScreenPrivacy` preference (default `false`, persisted under `club_poker.prefs.table_screen_privacy`) exposed in Table Settings as **"Screen Privacy (Block Screenshots)"** next to `Show Hand Strength`. Live tables attach a `DisposableEffect(activity, displayPrefs.tableScreenPrivacy)` that toggles `WindowManager.LayoutParams.FLAG_SECURE` on the host `Activity` window and always clears `FLAG_SECURE` in `onDispose`. |
| **SEC-27** | Install Device Header (`X-Device-Id`) | `app/src/main/kotlin/com/example/clubpoker/data/SessionStore.kt`, `PokerApiClient.kt`, `PokerWebSocketClient.kt`, `MainActivity.kt` | Generates and persists a random lowercased UUIDv4 install ID inside the existing `EncryptedSharedPreferences` store (`install_device_id`), without modifying `androidx.security:security-crypto`. Sent as `X-Device-Id` on all HTTP requests (`PokerApiClient` interceptor), Table WebSocket upgrades (`PokerWebSocketClient`), and Tournament Observer WebSocket upgrades (`TournamentLobbyWsClient`). Normal sign-out retains the install ID; account deletion (`DELETE /v1/users/me`) rotates it via `clearAndRotateDeviceId()`. |

## Verification

Regression tests live in `app/src/test/kotlin/com/example/clubpoker/SecurityHardeningTest.kt` and `PlayBillingManagerTest.kt`:

```bash
./gradlew :app:testDebugUnitTest --console=plain
python3 scripts/lint_compliance_copy.py --repo android
```

## Remaining Wave 2 (Deferred)

- **Google Play Integrity API:** Device/app attestation on high-value auth and table-join flows.
- **SPKI TLS Certificate Pinning:** Pinning OkHttp REST/WS clients with backup pin rotation.
- **Cold-Start Notification Nonce Persistence:** Replace in-memory per-process nonce with an Android Keystore-backed HMAC if cold-start notification extra routing after process death is required.
- **Reaction-Time Telemetry & Anti-RTA Signals:** Client signals supporting backend anti-collusion analysis.
