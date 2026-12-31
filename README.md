# JusTVH

**0.5.1 · Build 63**  |  Android TV & Google TV  |  Java 17  |  PolyForm-Noncommercial-1.0.0

Watch live television from your own TVHeadend server, browse the guide and manage recordings with a remote. Start with the [English manual](docs/MANUAL-EN.md) or the [German manual](docs/ANLEITUNG-DE.md). This is an independent community client. Bring your own server and authorised content.

**Quellcode zum Selbstbauen.** JusTVH holt Fernsehen, Programmdaten und Aufnahmen von deinem TVHeadend-Server. Du brauchst weder Node-RED noch ein Konto bei JusTVH. Die Einrichtung funktioniert direkt am Fernseher oder über einen Browser im Heimnetz.

**Vorschau mit Demodaten / Illustrated TV setup**

![Setup am TV mit Demo-QR und Smartphone](docs/images/00-Setup.png)

[Requirements · Voraussetzungen](docs/REQUIREMENTS.md) · [Build](docs/BUILD.md) · [Schnittstellen · APIs](docs/API.md) · [Gallery](docs/GALLERY.md) · [Privacy](docs/PRIVACY.md) · [0.5.1 · Release notes](docs/RELEASE.md) · [Changes](CHANGELOG.md)

## Schnellstart / Quick start

1. Android-TV-Gerät mit ARM-Prozessor ab Android 8 und einen erreichbaren TVHeadend-Server bereitstellen. Use a TVHeadend user with streaming access.
2. JDK 17, Android SDK Platform 36 und Build Tools 35.0.0 installieren. Set `ANDROID_HOME` and run `./build.sh debug`. [Build and install locally](docs/BUILD.md).
3. Sprache wählen, Server testen und Profil speichern. Choose the remote or scan the **live** code on your TV. The image above is an inactive example.

No APK or AAB is distributed. The integrated checks build locally or on disposable CI runners. No media, subscriptions, server credentials or device keys are supplied.

## Funktionsumfang

| Bereich | Was JusTVH kann |
| --- | --- |
| Einrichtung | Sprachwahl, manuelles Formular, Smartphone über temporäres HTTPS mit QR, Freigabe am TV, JSON-Import und Export, optional verschlüsselte Sicherung, Verbindungstest mit Port- und Profilprüfung |
| Live-TV | Umschalten, direkte Sendernummern mit Unterkanälen, letzter Sender, Verlauf, Gruppenwechsel, Infoleiste mit Fortschritt, erweiterte Informationen, zuletzt gewählter Sender beim Start |
| Sender | TVH-Logos oder Kurzname, Logo-Hintergrund, Tags und Bouquets, Gruppe „Alle“ ausblendbar, mittige Liste oder Seitenleiste, 10 oder 12 Zeilen, Nummerierung vom Server, fortlaufend oder ausgeblendet |
| Programm | Jetzt und danach, EPG-Raster für 2/3/4/6 Stunden, Senderprogramm für 1–14 Tage, Zeit- und Gruppenwahl, Suche nach Text und Genre, Sprung zu 20:15 Uhr, wählbares Aktualisierungsintervall |
| Zeitplanung | Lokale Erinnerungen und Umschalttimer, Aufnahme sofort oder später, Timer ändern und abbrechen, Vorlauf, Nachlauf, Priorität und DVR-Profil, eigene Serienregeln erstellen, umbenennen, aktivieren, deaktivieren und löschen |
| Aufnahmen | Laufende, geplante und abgeschlossene Einträge, Details, Wiedergabe abgeschlossener Aufnahmen, Pause, Sprünge, gespeicherte Positionen fortsetzen oder löschen |
| Von vorn | Für die laufende Sendung optional TVH-Links, passende Einzelvideos aus Mediatheken und zeitversetzte HLS-Fenster ausgewählter Sender. Treffer hängen von Sendung, Region und Verfügbarkeit ab |
| Bild und Ton | Media3 oder LibVLC, Ausgabe- und Deinterlacing-Optionen, Netzwerkpuffer, Wiederverwendung des Players, Startzeit-Anzeige, Tonspuren, bevorzugte Audio- und Untertitelsprache, automatische Untertitel, Audioverzögerung, PCM und Passthrough je nach Gerät |
| Mi TV | Automatische Playerwahl für erkannte Modelle, explizite LibVLC-Auswahl, gebündelte schnelle Senderwechsel und verzögerte Freigabe des alten Players |
| Zidoo Z9X | Geräteerkennung, gesonderter LibVLC-/MediaCodec-Pfad, optionaler Systemplayer, eigene Synchronisationswerte für Dolby Digital 2.0 und 5.1 je nach Modus |
| Oberfläche | Helles, dunkles oder automatisches Design, Transparenz, Animationen, Einblendzeiten, getrennte Zeitlimits für Menü und EPG (je 60 Sekunden ab der letzten Bedienung) und automatisches Textscrollen, abgerundete Auswahl, umlaufende Menünavigation, Tastenhinweise und alternative Belegungen |
| Komfort | Sleep-Timer, optionaler Autostart mit Berechtigungsprüfung, lokale Einstellungen, gespeicherte TVH- und Node-RED-Anmeldedaten über Android Keystore geschützt |
| Smart Home | Optionaler HTTP-Empfänger, Text, Symbole, Warnstufen, Fotos, Kamera mit Tonoption, Position, Breite, Seitenverhältnis und Dauer, maximal drei Aktionen, Aktualisieren und Schließen, Tokenwechsel und gezielte Basic Auth, eigenes Layout für Waschmaschinenmeldungen |
| Sprachen | Deutsch, Englisch, Französisch, Spanisch, Polnisch, Tschechisch, Slowakisch und Russisch. Vom Absender gelieferte Texte bleiben in dessen Sprache |

**Zidoo – experimentelle Unterstützung:** Die Unterstützung von Zidoo-Geräten (getestet mit dem Z9X) ist derzeit experimentell. Insbesondere bei 1080i-Sendern in Verbindung mit Audio-Passthrough können Bild-Ton-Asynchronitäten auftreten. An der Behebung wird weiterhin gearbeitet.

## Features at a glance

- Remote-first live TV, direct tuning, previous and recent channels, TVHeadend groups, logos, sidebar and full channel list.
- Now/next, detailed programme information, multi-channel grid, text and genre search, prime time and per-channel schedules.
- DVR playback and resume, recording timers, padding, priorities, profiles, series rules, local reminders and automatic switching.
- Optional programme restart via TVHeadend metadata, catalogue matching and eligible live windows. Availability varies.
- Media3, LibVLC and device-specific Mi TV and Zidoo support, track selection, subtitles, delay adjustment and device-dependent passthrough.
- QR setup with a local phone form, backup and restore, eight UI languages, themes, remote shortcuts, independent menu and EPG timeouts (60 seconds of inactivity by default), sleep timer and optional boot start.
- Optional LAN notifications with photos, camera video and one-time actions. The separate project **node-red-contrib-justvh** is one possible sender. Text-only laundry events have dedicated spacing for programme details and finish times. The [wire format](docs/API.md) is sufficient to implement another.

![Infobar](docs/images/01-Infobar.jpg)

![EPG](docs/images/05-EPG.jpg)

![Waschmaschine mit Programm und Fertigzeit](docs/images/14-Waschmaschine.jpg)

![Klingel mit Aktion](docs/images/03-Popup-Tor.jpg)

The [gallery](docs/GALLERY.md) uses simulated broadcasts and fictitious data. These images illustrate the layouts using simulated TV scenes. The Android package keeps the identifier `de.tvprobe.playerlab` for compatibility.

**Zidoo – experimental support:** Support for Zidoo devices (tested on the Z9X) is currently experimental. Audio/video synchronization issues may occur, particularly with 1080i channels when using audio passthrough. Work on resolving these issues is ongoing.

## Scope and licence

Use trusted networks. Smart Home is optional and uses plaintext HTTP. Notifications and local reminders require the app to be active. Read [Security](SECURITY.md) before enabling callbacks and [Third parties](docs/THIRD-PARTY.md) before redistributing binaries.

Original project code is licensed under [PolyForm Noncommercial 1.0.0](LICENSE). Third-party software, channel marks and the Gradle wrapper retain their respective terms. No affiliation with TVHeadend, VideoLAN, Google, Node-RED or broadcasters.

### Commercial use / Kommerzielle Nutzung

Noncommercial forks, modifications and redistribution are permitted under the linked licence, including free independent apps for noncommercial purposes. Commercial use requires separate permission from the relevant rights holders. The licence contains specific permissions for certain noncommercial organisations. No automatic trademark licence is granted.

Nichtkommerzielle Forks, Änderungen und Weitergabe sind nach der verlinkten Lizenz zulässig. Verkauf, Werbefinanzierung und sonstige kommerzielle Nutzung erfordern eine gesonderte Erlaubnis der Rechteinhaber. Die Lizenz enthält Sonderregelungen für bestimmte Organisationen. Name und Logo dürfen nicht zur Vortäuschung einer offiziellen Version genutzt werden.

Die TV-Galerie zeigt ältere Simulationen. [Smartphone im Browser, Build 63](docs/images/16-Smartphone-B63.png) · [Runtime inventory](docs/DEPENDENCIES.md)
