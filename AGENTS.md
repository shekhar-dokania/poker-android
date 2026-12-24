# Ace Kicker Android — Engineering Rules (`AGENTS.md`)

Applies to all work under `poker-android` (Kotlin / Jetpack Compose).

## 1. Product Quality, Visual Craft & Cross-Platform Parity
- Maintain visual, behavioral, and copy parity with `poker-ios` using canonical design tokens/components (zero one-off floating cards, drift, or compact-screen clipping).
- **Complete 6-state UI coverage:** Handle Empty (CTA or auto-hide), Loading, Ideal, Partial/Extreme (long names, 0-hand newcomers, 9-max, `1.2M` stacks), Error/Offline (+ Retry), and Role/Entitlement-Gated states on every screen.
- **Frictionless journeys & outcomes:** Walk all 6 personas, use progressive disclosure (hide contradicting form options), route push taps directly to target tabs with live in-place refresh and clear `N pending` badges, keep copy jargon-free, support value-first discovery before paywalls, and target `>= 99.5%` crash-free sessions.

## 2. Security & Privacy Invariants
- **No tokens in URLs:** Send `Authorization: Bearer <jwt>` headers on HTTP and WebSocket upgrades (never `?token=` query params).
- **Telemetry scrubbing:** Keep Sentry `beforeSend` and `beforeBreadcrumb` token/URL query scrubbers active.
- **Billing account binding:** Pass deterministic hashed `obfuscatedAccountId` on Play Billing purchases.
- **Release & transport hardening:** Keep R8 minification/shrinking enabled and release signing fail-closed (no debug keystore fallback in `release`). Production network config must be HTTPS-only (`cleartextTrafficPermitted="false"`); loopback/LAN URLs stay debug-only.
- **Intents & links:** Guard internal notification-tap intent extras against external spoofing and allowlist `acekicker.app` / `api.acekicker.app` on HTTPS deep links.
- **CSV & storage safety:** Use OWASP CSV formula neutralization (`= + - @ \t \r` prefix `'`, proper quoting). Keep `SessionStore` fail-closed encrypted with `allowBackup="false"`.
- **Secrets:** Never print, log, or commit secrets or tokens.

## 3. Compliance & Club Pool Privacy
- User-facing copy must strictly use `Play Chips`, `Virtual Chip Win Rate`, `BB/100`, `Prizes`, `Chips In`/`Chips Out`/`Net Delta`, `No Cash Value`, `Club Pool`. Never emit forbidden terms (`rake`, `real money`, `cashout`, `payout`, `settlement`, `withdraw`, `deposit`, `agent`, `union`).
- Show Club Pool totals and Director feeds strictly to Owners/Managers only.

## 4. Compose, Performance & Architecture
- Keep composables and ViewModels modular (avoid >1,000 LOC god-files); keep lists/lambdas stable to minimize recomposition.
- Watch hardware Z-elevation: overlay badges (e.g., `HandStrengthPill`) must sit at higher elevation/`zIndex` than lifted cards (`shadowElevation`).
- Preserve unrelated uncommitted edits unless explicitly asked to revert them.

## 5. Quality & Verification Gates
- Run `./gradlew :app:testDebugUnitTest` and the compliance copy linter (`0` violations) after edits.
- Keep `contracts/v1/` wire contract goldens at `0` drift with backend/iOS.
- Add unit tests for every security/logic fix and keep canonical Maestro test tags documented.

## 6. Documentation-as-Code (Same-Turn Mandatory)
Update impacted docs alongside code changes:
- Security controls & deferred items -> `docs/SECURITY.md`
- UI test tags / Maestro selectors -> `docs/UI_TEST_IDS.md`
- Quickstart / top-level links -> `README.md`

## 7. Technical & Product Observability, Backward Compatibility, a11y & Supply Chain
- **Technical Observability:** Keep Sentry enabled with `beforeSend`/`beforeBreadcrumb` scrubbing (zero JWTs, auth headers, or `?token=`), release tags, and active Remote Config flag-variant correlation.
- **Product Observability:** Track privacy-safe user funnels and feature adoption (TTFV, invite->join, trial->Pro, push-tap->action, drop-offs) alongside `X-App-Version` / `X-App-Platform` headers.
- **Backward Compatibility & Incremental Evolution:** Evolve notifications, ledger, and table UX incrementally without disrupting existing flows; parse unknown JSON/Protobuf/Remote-Config fields safely (`ignoreUnknownKeys`/defaults), keep `N`/`N-1` cross-platform parity with iOS & backend, handle 5xx/offline states cleanly with retry/idempotency, bound local caches, honor soft/hard Remote Config update gates, and test both `true`/`false` flag paths (with owner & expiry).
- **Accessibility (WCAG 2.2 AA):** Provide TalkBack `contentDescription`, `>= 48×48 dp` touch targets, `>= 4.5:1` contrast, font-scaling tolerance, and non-color secondary cues (suit icons/labels, never color alone).
- **Supply chain & privacy:** Scan Gradle dependencies for CVEs, generate release SBOMs, keep keystores strictly in CI secret vaults, request minimal permissions, and update Google Play Data Safety when adding SDKs or data fields.

## 8. Release & Communication Discipline
- Never commit, push, or cut store releases without explicit user request.
- After completing verified mobile changes, always build, install, and launch the latest debug build on the user's connected phone(s) automatically (never silently uninstall a differently signed store build without asking).
- Before asking the user for input, briefly state current context/status and what the decision is about.
