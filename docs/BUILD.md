# Selbst bauen / Build from source

[Requirements](REQUIREMENTS.md) · [Manual DE](ANLEITUNG-DE.md) · [Manual EN](MANUAL-EN.md)

## Linux und macOS

Installiere ein JDK 17, Python 3 und die Android SDK Command-line Tools oder Android Studio. Im SDK Manager die unten genannten Komponenten auswählen und die Lizenzbedingungen selbst prüfen. Das Terminal im entpackten Projektordner öffnen. Die Pfade sind Beispiele.

Install JDK 17, Python 3 and the Android SDK command-line tools or Android Studio. Review the SDK terms and select the components below. Use the actual SDK directory on your computer.

```bash
# macOS
export JAVA_HOME="$(/usr/libexec/java_home -v 17)"
export ANDROID_HOME="$HOME/Library/Android/sdk"
```

```bash
# Linux, if installed in the default Android Studio location
export ANDROID_HOME="$HOME/Android/Sdk"
# Set JAVA_HOME to your installed JDK 17 directory if necessary.
```

```bash
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
java -version
javac -version
python3 --version
sdkmanager "platforms;android-36" "build-tools;35.0.0" "platform-tools"
chmod +x gradlew build.sh selftest.sh scripts/check-release.sh
./build.sh test
./build.sh debug
```

`test` runs the JVM, language and local TLS tests without Android SDK downloads. The full script runs those tests, resolves runtime notices, runs Android release lint and builds the requested variant. The first run downloads Gradle, plugins and dependencies. Keep the included wrapper and checksum together. Optional `WORKERS=2` limits parallelism. Use `OFFLINE=1` only with a populated Gradle cache and wrapper distribution. `GRADLE_BIN` optionally selects a local Gradle 8.11.1 executable.

| Command | Local result |
| --- | --- |
| `./build.sh debug` | `app/build/outputs/apk/debug/app-debug.apk`, locally debug-signed |
| `./build.sh release` | `app/build/outputs/apk/release/app-release-unsigned.apk`, unsigned |
| `./build.sh bundle` | `app/build/outputs/bundle/release/app-release.aab`, unsigned |
| `./scripts/check-release.sh` | After release build. Checks ID, version, minimum and target SDK, TV launcher, assets, translations, both ARM ABIs and ZIP/ELF alignment |

## Installation auf dem eigenen Gerät / Personal installation

Aktiviere ADB nur vorübergehend und bestätige den richtigen Computer am TV. Installiere auf einem Testgerät mit passender Signatur. Bei unterschiedlichen Signaturen zuerst die Einstellungen sichern. Eine Deinstallation kann lokale Daten löschen. Für ein Update einer vorhandenen Installation sind die gleiche App-ID, der bisherige Signaturschlüssel und ein höherer Versionscode erforderlich.

Use a paired test device. Check the serial before installing. Debug certificates differ between computers. Do not remove a working installation just to work around a signature error.

```bash
adb devices
adb -s SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
```

Replace `SERIAL` with the displayed device identifier. No script installs anything automatically. For a personally signed release, use Android Studio → Build → Generate Signed Bundle / APK. Store the keystore outside the checkout, keep a separate backup and never commit signing passwords. A bundle cannot be installed by `adb install`.

## Windows

Android Studio kann den Projektordner öffnen. Unter Windows die SDK-Komponenten wie oben installieren und Gradle JDK 17 auswählen. Für die vollständigen Tests Git Bash mit `python3` im PATH oder eine vollständige Linux-Umgebung verwenden. Für den direkten Build in PowerShell die folgenden Befehle im Projektordner ausführen.

Android Studio can open this directory. Use JDK 17 and configure SDK location in the IDE or `ANDROID_HOME`. These PowerShell commands use the wrapper. The Bash script additionally runs host-side tests.

```powershell
.\gradlew.bat :app:noticeInventory
py -3 collect-notices.py
.\gradlew.bat :app:lintRelease :app:assembleDebug
```

## Common issues / Hilfe

- `SDK location not found` – den tatsächlichen SDK-Pfad prüfen / check SDK location.
- `Unsupported class file` – `java -version`, `javac -version` and `./gradlew --version` should point to JDK 17.
- Dependency download failed – check the network, proxy and trust store. Keep TLS checks enabled. A clean checkout needs internet access.
- Limited RAM – stop unused Gradle daemons via `./gradlew --stop` and reduce `WORKERS`. The project allows a 3 GiB Gradle heap.
- Android Studio sync does not install TVHeadend. The backend is a separate service.

Build products stay in ignored directories. The GitHub workflow neither uploads artifacts nor signs production releases.

## SDK versions / SDK-Versionen

`compileSdk 36` and `targetSdk 36` select Android 16 APIs and target behaviour. `minSdk 26` keeps Android 8.0 as the minimum. The pinned Build Tools 35.0.0 are a separate tool version. On Android 16 the app registers the system back callback. Check Back with a popup, guide and menu on the TV. [Android 16 behaviour changes](https://developer.android.com/about/versions/16/behavior-changes-16).

Ab Android 16 nutzt die App den Systemrückruf für Zurück. Die Versionsnummer der Build Tools ist unabhängig von der Ziel-API. Aufbau und Tests erfordern keine privaten Serverdaten.

## Prüfsummen / Runtime checks

`build.sh` checks the [runtime SHA-256 list](runtime-sha256.tsv) with `checks/runtime.py` after resolution. The reference is specific to this source version. Run the wrapper from the repository root. Direct Android Studio or Gradle tasks may skip this step. At dependency upgrades, review changed coordinates, provenance, licences and notices before updating the reference. The list excludes build tools and does not check the trustworthiness of upstream code.

Beim ersten Build alle benötigten Pakete regulär laden. Bei unerwarteten Abweichungen die Quelle prüfen. Anschließend den normalen Build über `./build.sh` wiederholen. Die beiden mehrfach aufgelösten Archive werden nur einmal gezählt.
