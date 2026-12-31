#!/usr/bin/env bash
# Inspect the unsigned local release. No interaction with a device or a keystore.
set -euo pipefail
cd "$(dirname "$0")/.."
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}/build-tools/35.0.0"
apk=app/build/outputs/apk/release/app-release-unsigned.apk
mkdir -p build/verify
[[ -s "$apk" ]] || { echo "Run ./build.sh release first" >&2; exit 1; }
"$sdk/aapt2" dump badging "$apk" > build/verify/badging.txt
grep -E '^(package:|native-code:|leanback-launchable-activity:|minSdkVersion:|targetSdkVersion:)' build/verify/badging.txt
python3 - <<'PY'
from pathlib import Path
import re, zipfile
gradle=Path('app/build.gradle').read_text()
def value(key):
    return re.search(r"^\s*"+key+r"\s+'?([\w.]+)'?",gradle,re.M)[1]
info=Path('build/verify/badging.txt').read_text()
for expected in ("name='de.tvprobe.playerlab'", "versionCode='"+value('versionCode')+"'",
                 "versionName='"+value('versionName')+"'", "minSdkVersion:'"+value('minSdk')+"'",
                 "targetSdkVersion:'"+value('targetSdk')+"'", "leanback-launchable-activity: name='de.tvprobe.MainActivity'"):
    if expected not in info: raise SystemExit('Missing metadata '+expected)
if re.search('^application-(debuggable|testOnly|test-only)',info,re.M):
    raise SystemExit('Test/debug APK')
with zipfile.ZipFile('app/build/outputs/apk/release/app-release-unsigned.apk') as z:
    if z.testzip(): raise SystemExit('Bad APK archive')
    for f in ('assets/setup.html','assets/third-party-notices.txt'):
        if z.read(f)!=Path('app/src/main',f).read_bytes(): raise SystemExit('APK asset mismatch '+f)
PY
"$sdk/zipalign" -c -P 16 4 "$apk"
"$sdk/aapt2" dump resources "$apk" > build/verify/compiled-resources.txt
python3 checks/languages.py build/verify/compiled-resources.txt
python3 checks/native.py "$apk"
