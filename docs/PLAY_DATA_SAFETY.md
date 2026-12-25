# Ace Kicker Android — Google Play Data Safety Form Mapping

This document is the code-verified source of truth for the Google Play Console **Data Safety** declaration for Ace Kicker (`com.shekhardokania.clubpoker`). Update this document and re-sync the Play Console Data Safety form before every production release whenever permissions, SDKs, or API telemetry change.

> **App Scope:** Free-to-play social poker (`Play Chips`, `No Cash Value`) with optional Google Play in-app Play Hosting Credit packs for private club hosts. Zero third-party ad networks, zero cross-app tracking, and zero data sold or shared for advertising.

---

## 1. Play Console Overview Answers

| Play Console Question | Answer | Code Verification |
|---|---|---|
| Does your app collect or share any of the required user data types? | **Yes** (Collects required data; does **not** share data with third-party advertisers/brokers) | Auth, Play Billing, FCM push, Sentry crash telemetry, and authenticated support/diagnostic reports |
| Is all of the user data collected by your app encrypted in transit? | **Yes** | `app/src/main/res/xml/network_security_config.xml` enforces `<base-config cleartextTrafficPermitted="false" />` for `release` and `sandbox` builds; all REST/WS traffic uses HTTPS/WSS. Loopback cleartext is isolated strictly to `app/src/debug/res/xml/network_security_config.xml`. |
| Do you provide a way for users to request that their data is deleted? | **Yes** (both in-app and via web URL) | In-app: Profile sheet → **Delete Account** (`PokerAvatar.kt` → `MainActivity.kt` → `PokerApiClient.deleteMyAccount` → `DELETE /v1/users/me`). Web URL: `https://acekicker.app/data-deletion` (`RemoteConfig.kt`). |
| Local device / cloud backup disabled? | **Yes** | `app/src/main/AndroidManifest.xml` sets `android:allowBackup="false"` and excludes session stores in `backup_rules.xml` and `data_extraction_rules.xml`. Session tokens are stored locally using `EncryptedSharedPreferences` (`androidx.security:security-crypto`). |
| Privacy Policy URL | `https://acekicker.app/privacy` | Linked in `AuthScreen.kt` and configured in `RemoteConfig.kt`. |
| Account / Data Deletion URL | `https://acekicker.app/data-deletion` | Configured in `RemoteConfig.kt`; matches `DELETE /v1/users/me` server erasure (PII anonymized/erased with keyed HMAC identity tombstone). |

---

## 2. Manifest Permissions Audit (`app/src/main/AndroidManifest.xml`)

Only three permissions are declared:
1. `android.permission.INTERNET` — HTTPS REST API and WSS live table transport.
2. `android.permission.VIBRATE` — Optional haptic feedback for turns and actions (user-toggleable).
3. `android.permission.POST_NOTIFICATIONS` — Optional Android 13+ runtime prompt for club game, join/buy-in request, and tournament alerts.

No location, camera, contacts, microphone, external storage, phone state, or Advertising ID (`AD_ID`) permissions are requested.

---

## 3. Data Types Collected (Play Console Form Mapping)

| Play Category | Data Type | Collected | Shared (3rd-Party) | Linked to User | Required / Optional | Purpose(s) | Code Verification |
|---|---|---|---|---|---|---|---|
| **Personal info** | **Email address** | Yes | No | Yes | Required for email/social sign-in | Account management, Authentication, Fraud prevention & security | `AuthScreen.kt`, `GoogleSignInHelper.kt` (Credential Manager), `SocialAuthHelper.kt` (Google/Apple/Facebook PKCE OAuth), `PokerApiClient.kt` |
| **Personal info** | **Phone number** | Yes | No | Yes | Optional (only if user signs in via Phone OTP) | Account management, Authentication, Fraud prevention & security | `PhoneAuthCard.kt`, `AuthScreen.kt`, `PokerApiClient.kt` (`POST /v1/auth/phone/request`, `/v1/auth/phone/verify`, `/v1/auth/phone/link`); redacted in Sentry via `SentryScrubber.kt` and erased on `DELETE /v1/users/me` (retaining only a keyed HMAC identity tombstone). |
| **Personal info** | **Name** (Display Name) | Yes | No | Yes | Optional / User-editable | App functionality (table seat label, club roster, hand history), Account management | `GoogleSignInHelper.kt`, `SocialAuthHelper.kt` (`extractAppleFullName`), `PokerApiClient.updateMyProfile` (`PUT /v1/users/me/profile`) |
| **Personal info** | **User IDs** | Yes | No | Yes | Required | Account management, App functionality, Fraud prevention & security | Internal numeric `user_id` (`UserSession`). Google Play Billing receives only a deterministic SHA-256 `obfuscatedAccountId` (`SHA-256("acekicker:user:$userId")`) via `PlayBillingManager.kt` (`deriveObfuscatedAccountId`), never raw email or user ID. |
| **Financial info** | **Purchase history** | Yes | No | Yes | Optional (only if user buys Play Hosting Credit packs) | App functionality (Play Hosting Credits), Fraud prevention, security & receipt recovery | `PlayBillingManager.kt` (`pack_starter_10`, `pack_regular_45`, `pack_club_125`) submits `provider`, `external_tx_id` (order ID), `product_sku`, and `payload_token` to `PokerApiClient.submitIapReceipt`. No payment card or bank credentials ever touch the app. |
| **Device or other IDs** | **Firebase Cloud Messaging (FCM) push token** | Yes | No | Yes | Optional (only when push notifications are enabled) | App functionality (club table launches, buy-in/join approvals, tournament notifications) | `ClubPokerFirebaseMessagingService.kt`, `ClubPokerPushManager.kt`, `PokerApiClient.registerPushToken` (`POST /v1/devices/push-token`) and `unregisterPushToken` (`DELETE /v1/devices/push-token`) on sign-out. |
| **App info and performance** | **Crash logs** | Yes | No (processor: Sentry) | No (PII scrubbed) | Collected automatically | App functionality, Analytics & stability monitoring | `ClubPokerApplication.kt` initializes `io.sentry:sentry-android:7.20.1` with `isSendDefaultPii = false`, `isAttachScreenshot = false`, and `isAttachViewHierarchy = false`. `SentryScrubber.kt` (`beforeSend` & `beforeBreadcrumb`) strips Bearer tokens, JWTs, OAuth codes/states, cookies, purchase tokens, FCM tokens, invite codes, and clears `event.user` (`email`, `ipAddress`, `username`). |
| **App info and performance** | **Diagnostics** | Yes | No | **Yes** (`user_id` linked via Bearer JWT on user-submitted reports) | Optional (user-triggered) | App functionality, Troubleshooting & customer support | `GrievanceScreen.kt` + `PokerApiClient.submitDiagnosticReport` (`POST /v1/diagnostics/report`) send authenticated reports containing summary, `platform`, `app_version`, optional `table_id`/`hand_id`, and up to 100 sanitized rolling breadcrumbs from `DiagnosticBreadcrumbBuffer.kt` (tokens redacted; hole cards and raw seeds never recorded). |
| **Messages & App activity** | **In-app messages & gameplay activity** | Yes | No | Yes | Optional (chat) / Required (gameplay state) | App functionality (table chat, club/table ledgers, hand history, Play Chips stats) | `PokerApiClient.kt`, `PokerWebSocketClient.kt` (table chat, club memberships, hand replays, Play Chips stats). |

### Service Providers / Processors (Not "Shared" for Advertising)
- **Sentry** (`io.sentry:sentry-android`) — crash reporting processor only, configured with `sendDefaultPii = false`, zero screenshots/view hierarchies, and `SentryScrubber` redaction.
- **Google Play Billing** (`com.android.billingclient`) — processes one-time Play Hosting Credit pack purchases using SHA-256 `obfuscatedAccountId`.
- **Firebase Cloud Messaging** (`com.google.firebase:firebase-messaging`) — delivers push notifications via device registration token.
- **Google Credential Manager / OAuth providers (Google, Apple, Facebook)** — authentication only when explicitly selected by the user.

---

## 4. Data Types Explicitly NOT Collected

Confirm all of the following are marked **No** in the Google Play Console Data Safety form:

- **Location** (Approximate or Precise) — no location permissions or location SDKs.
- **Contacts** — no contacts permission or address book access.
- **Photos, Videos, Audio, Files and Docs** — no media/storage permissions; player avatars use built-in preset identifiers (`PokerAvatarCatalog`), and `FileProvider` is strictly for user-initiated sharing of exported table/tournament CSV summaries.
- **Financial payment info** (Credit/debit card numbers, bank account numbers, billing addresses) — handled solely by Google Play Billing; never collected or stored by Ace Kicker.
- **Advertising ID (`AD_ID`) / Ad tracking identifiers** — zero ad SDKs, zero behavioral ad tracking, zero third-party data broker sharing.
- **Health & fitness, Calendar, SMS/MMS, Call logs, Web browsing history**.

---

## 5. Pre-Release Play Console Sync Checklist

Run this checklist before every `release` build upload to Google Play Console (`production` or `beta` track):

- [ ] **Permissions diff:** Verify `app/src/main/AndroidManifest.xml` (and merged manifest in `app/build/intermediates/merged_manifest/`) adds no unexpected permissions (especially `AD_ID`, location, contacts, or storage).
- [ ] **Dependencies diff:** Review `app/build.gradle.kts` and `gradle/libs.versions.toml` for any new third-party SDKs that collect device identifiers or telemetry.
- [ ] **Sentry privacy guardrails:** Confirm `ClubPokerApplication.kt` keeps `isSendDefaultPii = false`, `isAttachScreenshot = false`, `isAttachViewHierarchy = false`, and registers `SentryScrubber` on both `beforeSend` and `beforeBreadcrumb` (verified by `SecurityHardeningTest.kt`).
- [ ] **Diagnostic report disclosure:** Confirm Play Console lists **Diagnostics** as collected (user-triggered) and linked to `user_id` for `POST /v1/diagnostics/report`.
- [ ] **Encryption & backup invariants:** Confirm `network_security_config.xml` has `cleartextTrafficPermitted="false"` and `AndroidManifest.xml` has `android:allowBackup="false"`.
- [ ] **Deletion paths live:** Confirm in-app **Delete Account** (`DELETE /v1/users/me`) and web URL `https://acekicker.app/data-deletion` + privacy policy `https://acekicker.app/privacy` return HTTP 200 and match the Play Console Store Listing / Data Safety entries.
- [ ] **Play Console Data Safety form synced:** If any row in Section 3 changed, submit the updated Data Safety questionnaire in Google Play Console before promoting the release.
