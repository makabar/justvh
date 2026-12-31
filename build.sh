#!/usr/bin/env bash
# Build locally only. No installation, upload or publishing task.
set -euo pipefail
cd "$(dirname "$0")"
target=${1:-debug}
case "$target" in
  test) exec bash ./selftest.sh ;;
  debug) task=:app:assembleDebug ;;
  release) task=:app:assembleRelease ;;
  bundle) task=:app:bundleRelease ;;
  *) echo "Usage: ./build.sh [test|debug|release|bundle]" >&2; exit 2 ;;
esac
export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [[ ! -f "$ANDROID_HOME/platforms/android-36/android.jar" || ! -d "$ANDROID_HOME/build-tools/35.0.0" ]]; then
  echo "Set ANDROID_HOME and install platforms;android-36 and build-tools;35.0.0" >&2
  exit 1
fi
bash ./selftest.sh
gradle_cmd=("${GRADLE_BIN:-./gradlew}" --console=plain --max-workers="${WORKERS:-3}")
if [[ ${OFFLINE:-0} == 1 ]]; then gradle_cmd+=(--offline); fi
"${gradle_cmd[@]}" :app:noticeInventory
python3 checks/runtime.py
python3 collect-notices.py
"${gradle_cmd[@]}" :app:lintRelease "$task"
echo "Local output: app/build/outputs/ ($target)"
