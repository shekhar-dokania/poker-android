# Ace Kicker — Android (`poker-android`)

Native Kotlin + Jetpack Compose client for **Ace Kicker: Poker with Friends** (`com.shekhardokania.clubpoker`).

> **Full Onboarding, Links & Runbooks:** See [`poker-backend/docs/`](https://github.com/shekhar-dokania/pocker-backend/tree/main/docs) (`ONBOARDING.md`, `LINKS.md`, `RUNBOOKS.md`, `RELEASE_CHECKLIST.md`).

## Unit Tests & Debug Install

```bash
./gradlew :app:testDebugUnitTest :app:installDebug --console=plain
```

*(If installing fails with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, a Play Store-signed build is installed on the device. Run `~/Library/Android/sdk/platform-tools/adb uninstall com.shekhardokania.clubpoker` only if you want to replace it with a debug build.)*

## Release to Google Play Closed Testing (`alpha`)

1. Bump `versionCode` (+1) and `versionName` in `app/build.gradle.kts`, then commit & push.
2. Run:
   ```bash
   BUILD_TYPE=release TRACK=alpha ./scripts/release_play.sh
   ```

## Notes

- App Links (`android:autoVerify="true"`) are declared in `app/src/main/AndroidManifest.xml` for `acekicker.app` and `staging.acekicker.app`.
- Security controls and Wave 2 hardening notes: see [`docs/SECURITY.md`](docs/SECURITY.md).
- Do not commit unrelated dirty `.idea/deploymentTargetSelector.xml` changes.
