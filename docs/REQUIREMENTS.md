# Voraussetzungen / Requirements

[Start](../README.md) · [Build](BUILD.md) · [DE](ANLEITUNG-DE.md) · [EN](MANUAL-EN.md)

| Komponente / Component | Deutsch | English |
| --- | --- | --- |
| TV | Android TV oder Google TV ab Android 8.0, API 26. ARM64 oder ARMv7 mit passender Android-Laufzeit. Fernbedienung mit Steuerkreuz, OK und Zurück. | API 26+ on arm64-v8a or armeabi-v7a. D-pad, OK and Back. No x86 build. |
| Server | Eigene lauffähige TVHeadend-Installation, konfigurierte Sender, HTTP-API und Streaming. Kein Tunerzugriff durch die App selbst. | A working TVHeadend backend with channels, HTTP API and streaming. No bundled server or tuner driver. |
| Berechtigungen | Eigener TVH-Benutzer mit Zugriff auf Sender und Profile. Für Aufnahmen und Regeln entsprechende DVR-Rechte. Adminzugriff ist keine allgemeine Voraussetzung. | A dedicated account with channel and profile access. Enable DVR operations only as needed. |
| Netzwerk | TVH-Webport meist TCP 9981 oder eigener HTTPS-Port. TCP 9982 nur für optionalen HTSP-Erreichbarkeitstest. | Reachable web port and correct TLS hostname. HTSP is probed, not used as the player transport. |
| EPG und DVR | Gefüllte Programmdaten, richtige Uhrzeit und Zeitzone. Freier Speicher und funktionsfähiges Aufnahmeprofil am Server. | Populated guide, correct clock, writable server storage and DVR profile. |
| Smartphone | Optional. Browser mit JavaScript, Web Crypto und Kamera zum Scannen. Gleiches vertrauenswürdiges LAN, private IPv4 am TV, TCP zum angezeigten Port. | Optional. Same trusted LAN, no client isolation, QR scanner and modern browser. No companion app. |
| Internet | Für den ersten Build und externe Mediatheken. TVH allein kann im lokalen Netz betrieben werden. | Needed for initial dependency downloads and external catch-up providers. LAN-only TVH is supported. |
| Smart Home | Optional. Ereignisse zum TV auf TCP 8765, Rückweg zum Plugin auf TCP 1880. Nur private IPv4-Adressen. Kamera separat vom TV erreichbar. | Optional. Private IPv4 unicast. Allow only the intended peers. See [API](API.md). |
| Hardware | HEVC, HD, Mehrkanalton und Passthrough hängen von Decoder, TV, HDMI-Kette und Profil ab. | Match codecs, bit rate and audio format to the device. Transcoding is a server option. |
| Build | JDK 17 einschließlich javac, Python 3.9+, Bash, Android SDK Platform 36, Build Tools 35.0.0, Platform Tools für ADB. | JDK 17, Python 3.9+, Bash, Android SDK 36 and Build Tools 35.0.0. Gradle 8.11.1 via the wrapper, AGP 8.10.1. |

`minSdk 26` · `targetSdk 36` · `compileSdk 36` · `versionCode 63`. Die SDK-Version zum Kompilieren bestimmt nicht die Mindestversion am TV. Keine bestimmte TVHeadend-Mindestversion wurde mit echten Servern zertifiziert. Prüfe die verwendeten Endpunkte in [API](API.md).

No specific TVHeadend version has been certified. A physical ARM TV is recommended for final playback, audio and remote testing.
