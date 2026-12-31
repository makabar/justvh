## JusTVH 0.5.1 · Build 63

Deutsch · Quellcode für Android TV und Google TV ab Android 8 (ARMv7 und ARM64). Zum Bauen im Projekt `./build.sh debug` ausführen. Die Anleitung in `docs/BUILD.md` beschreibt die Einrichtung mit JDK 17 und Android SDK 36. Du brauchst einen eigenen TVHeadend-Server. Das Node-RED-Modul ist optional.

- Unter „Über JusTVH“ gibt es Datenschutzhinweise in acht Sprachen.
- Build 63 schützt sensible Einrichtungsansichten und begrenzt die Dauer einzelner QR-Anfragen. Popup-Updates behalten die bisherige Bestätigung bei, wenn keine Änderung angefordert wird.
- 56 Laufzeitarchive werden vor dem Verpacken mit den hinterlegten SHA-256-Werten abgeglichen. Die Freigabe zur Binärweitergabe ist offen.
- Ziel-API 36 und angepasste Zurück-Navigation auf Android 16.
- Überarbeiteter Senderwechsel für Mi TV und LibVLC, aktualisierte Tonspurauswahl und ARTE-Suche.
- Gleich große Senderlogos in EPG und Kanalliste bei unveränderter EPG-Zeilenhöhe. Die Programminfo darunter ist leicht abgesetzt und hinterlegt.
- Menü und EPG schließen nach 60 Sekunden ohne Bedienung. Beide Zeitlimits lassen sich unter **Einstellungen → Oberfläche** separat ändern oder ausschalten.
- Mehr Platz für Waschprogramm, Laufzeit und Fertigzeit. Bestehende Meldungen mit `laundry` bleiben kompatibel.

Bitte beim Testen Gerät, Player und Videoformat angeben. Besonders hilfreich sind schnelle Wechsel mehrerer 1080i-Sender, ARTE beim Sendungswechsel und das Schließen von Popups mit Zurück. Verfügbare Mediathekeninhalte hängen von Anbieter, Region und Sendung ab. Die Galerie zeigt simulierte Szenen. Das Projekt enthält Quellcode zum Selbstbauen.

**Zidoo – experimentelle Unterstützung:** Die Unterstützung von Zidoo-Geräten (getestet mit dem Z9X) ist derzeit experimentell. Insbesondere bei 1080i-Sendern in Verbindung mit Audio-Passthrough können Bild-Ton-Asynchronitäten auftreten. An der Behebung wird weiterhin gearbeitet.

## English

Source release for Android TV and Google TV, API 26+ on ARMv7 or ARM64. Set up JDK 17 and Android SDK 36 as described in `docs/BUILD.md`. Run `./build.sh debug` and connect your own TVHeadend server. Node-RED integration is optional.

- The About menu now includes a privacy summary in eight languages.
- Build 63 protects setup screens, limits request duration and preserves confirmation when an update omits it. Runtime archives are checked against 56 pinned hashes. Native component licensing remains under review.
- Android 16 targeting and system back handling.
- Revised Mi TV channel switching and LibVLC lifecycle, audio track selection and ARTE lookups.
- Matching guide and list logos without changing guide row height. Programme details sit slightly lower on a shaded background.
- Separate menu and EPG timeouts under **Settings → Interface**. Each defaults to 60 seconds after the last interaction and can be disabled.
- More space for laundry notifications, with existing `laundry` messages supported.

Please report device, player and video format for rapid 1080i switching, ARTE programme changes or Back behaviour in overlays. Catch-up depends on the broadcaster and region. Gallery scenes are illustrative. No APK or bundle is distributed.

**Zidoo – experimental support:** Support for Zidoo devices (tested on the Z9X) is currently experimental. Audio/video synchronization issues may occur, particularly with 1080i channels when using audio passthrough. Work on resolving these issues is ongoing.
