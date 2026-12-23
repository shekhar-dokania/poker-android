#!/usr/bin/env bash
set -euo pipefail

# Build & upload Club Poker (.aab) to Google Play Console, and upload R8/ProGuard
# mapping.txt to Sentry for symbolicated crash stack traces.
# Usage:
#   ./scripts/release_play.sh                              # Sandbox AAB -> alpha (Closed Testing) track
#   BUILD_TYPE=release TRACK=production ./scripts/release_play.sh
#   REQUIRE_SENTRY_UPLOAD=1 BUILD_TYPE=release TRACK=production ./scripts/release_play.sh

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BUILD_TYPE="${BUILD_TYPE:-sandbox}"
TRACK="${TRACK:-alpha}"
STATUS="${STATUS:-completed}"
SENTRY_ORG="${SENTRY_ORG:-ace-kicker}"
SENTRY_PROJECT="${SENTRY_PROJECT:-ace-kicker-android}"
REQUIRE_SENTRY_UPLOAD="${REQUIRE_SENTRY_UPLOAD:-0}"

if [[ "${BUILD_TYPE}" == "release" ]]; then
  TASK="bundleRelease"
  MAPPING_VARIANT="release"
  AAB_PATH="${ROOT_DIR}/app/build/outputs/bundle/release/app-release.aab"
else
  TASK="bundleSandbox"
  MAPPING_VARIANT="sandbox"
  AAB_PATH="${ROOT_DIR}/app/build/outputs/bundle/sandbox/app-sandbox.aab"
fi

MAPPING_PATH="${ROOT_DIR}/app/build/outputs/mapping/${MAPPING_VARIANT}/mapping.txt"

echo "==> Building ${TASK}..."
(cd "${ROOT_DIR}" && ./gradlew "${TASK}")

if [[ -n "${SENTRY_AUTH_TOKEN:-}" ]] && command -v sentry-cli >/dev/null 2>&1; then
  if [[ -f "${MAPPING_PATH}" ]]; then
    echo "==> Uploading R8/ProGuard mapping (${MAPPING_PATH}) to Sentry (${SENTRY_ORG}/${SENTRY_PROJECT})..."
    sentry-cli upload-proguard \
      --org "${SENTRY_ORG}" \
      --project "${SENTRY_PROJECT}" \
      "${MAPPING_PATH}"
  else
    echo "ERROR: Expected R8/ProGuard mapping file not found at ${MAPPING_PATH}." >&2
    if [[ "${REQUIRE_SENTRY_UPLOAD}" == "1" ]]; then
      exit 1
    fi
  fi
else
  missing_items=()
  if [[ -z "${SENTRY_AUTH_TOKEN:-}" ]]; then
    missing_items+=("SENTRY_AUTH_TOKEN")
  fi
  if ! command -v sentry-cli >/dev/null 2>&1; then
    missing_items+=("sentry-cli")
  fi
  missing_summary="$(IFS=', '; echo "${missing_items[*]}")"
  if [[ "${REQUIRE_SENTRY_UPLOAD}" == "1" ]]; then
    echo "ERROR: Sentry R8 mapping upload required (REQUIRE_SENTRY_UPLOAD=1), but missing: ${missing_summary}." >&2
    exit 1
  else
    echo "WARN: Skipping Sentry R8 mapping upload (missing: ${missing_summary}). Set SENTRY_AUTH_TOKEN and install sentry-cli to symbolicate release stack traces." >&2
  fi
fi

echo "==> Uploading ${AAB_PATH} to Google Play (${TRACK}, status=${STATUS})..."
python3 "${ROOT_DIR}/scripts/upload_play.py" "${AAB_PATH}" --track "${TRACK}" --status "${STATUS}"
