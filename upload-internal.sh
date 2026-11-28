#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
bundle=${1:-build/release/PortBoard-0.1.0.aab}
[[ -f "$bundle" ]] || { echo "Missing signed PortBoard bundle" >&2; exit 1; }
: "${PLAY_SERVICE_ACCOUNT_JSON:?Configure PLAY_SERVICE_ACCOUNT_JSON in the runner secret store}"
export SUPPLY_JSON_KEY_DATA="$PLAY_SERVICE_ACCOUNT_JSON"
unset PLAY_SERVICE_ACCOUNT_JSON
exec fastlane supply --aab "$bundle" --package_name xiaoke.portboard --track internal --release_status completed \
    --skip_upload_metadata --skip_upload_images --skip_upload_screenshots --skip_upload_changelogs
