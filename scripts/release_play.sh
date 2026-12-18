#!/usr/bin/env bash
set -euo pipefail

# Build & upload Club Poker (.aab) to Google Play Console.
# Usage:
#   ./scripts/release_play.sh                              # Sandbox AAB -> alpha (Closed Testing) track
#   BUILD_TYPE=release TRACK=production ./scripts/release_play.sh

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BUILD_TYPE="${BUILD_TYPE:-sandbox}"
TRACK="${TRACK:-alpha}"
STATUS="${STATUS:-completed}"

if [[ "${BUILD_TYPE}" == "release" ]]; then
  TASK="bundleRelease"
  AAB_PATH="${ROOT_DIR}/app/build/outputs/bundle/release/app-release.aab"
else
  TASK="bundleSandbox"
  AAB_PATH="${ROOT_DIR}/app/build/outputs/bundle/sandbox/app-sandbox.aab"
fi

echo "==> Building ${TASK}..."
(cd "${ROOT_DIR}" && ./gradlew "${TASK}")

echo "==> Uploading ${AAB_PATH} to Google Play (${TRACK}, status=${STATUS})..."
python3 "${ROOT_DIR}/scripts/upload_play.py" "${AAB_PATH}" --track "${TRACK}" --status "${STATUS}"
