# JusTVH bedienen

[Start](../README.md) · [English](MANUAL-EN.md) · [Voraussetzungen](REQUIREMENTS.md) · [Bauanleitung](BUILD.md)

## 1. Vom ersten Start zum Fernsehbild

1. Prüfe im TVHeadend-Webinterface, ob der gewünschte Benutzer Sender sehen und abspielen kann. Lege für den Fernseher ein eigenes Konto an. Erlaube Aufnahmefunktionen nur, wenn du sie nutzt.
2. Installiere deinen lokalen Build, öffne JusTVH und wähle die Sprache. Du kannst alles mit der Fernbedienung eingeben oder **Mit Smartphone einrichten** wählen.
3. Scanne den Code **auf deinem TV** im selben Heimnetz. Die Sitzung läuft zehn Minuten und bindet sich an den ersten Browser. Das Zertifikat ist selbstsigniert. Vergleiche Adresse und SHA-256-Fingerabdruck mit dem TV. Ist das im Browser nicht möglich oder stimmt etwas nicht, brich ab und nutze die Fernbedienung. Installiere kein dauerhaftes Vertrauenszertifikat.
4. Trage bei Server-URL z. B. `http://tvh.example:9981` ein und ersetze den Beispielhost. Ein Port in der URL hat Vorrang. URL ohne Benutzername, Passwort, Abfrage oder Fragment angeben. Bei HTTPS muss der TV dem Serverzertifikat vertrauen. Benutzername und Passwort gehören in die separaten Felder. HTSP 9982 ist nur ein Erreichbarkeitstest.
5. Tippe auf **An Fernseher senden**. Kontrolliere die Änderungen am TV und bestätige das Speichern. Bei manueller Einrichtung zuerst die Verbindung testen, das gewünschte Streamingprofil auswählen und speichern. Wähle zum Einstieg ein Profil, das mit deinem TV funktioniert.
6. Später öffnest du das Formular unter **Einstellungen → Verbindung** erneut. Beim Wechsel von Server, Port oder Benutzer gib das Passwort erneut ein.

![TV und Telefon, inaktive Demodaten](images/00-Setup.png)

**Schutz der Einrichtung.** Auf dem TV kann die Einrichtung bei Bildschirmaufnahmen oder Spiegelung ausgeblendet sein. Der Browser entfernt das QR-Geheimnis aus der Adresszeile. Öffne bei einem Neuladen oder nach dem Verlassen die Einrichtung am TV erneut und scanne den neuen Code. Lass dir den Fingerabdruck des Zertifikats anzeigen. Nutze bei Unsicherheit die Fernbedienung. [Formular im Browser mit Beispieldaten](images/16-Smartphone-B63.png).

### Sicherung

Im Smartphone-Formular **Einstellungen sichern** aufklappen. Eine unverschlüsselte JSON-Datei enthält unter anderem Server und Benutzernamen. Für die verschlüsselte Variante das TVH-Passwort neu eingeben und ein separates Sicherungspasswort mit mindestens zwölf Zeichen zweimal eintragen. Im neuen Formular **JSON-Datei importieren**, gegebenenfalls entschlüsseln, kontrollieren, senden und am TV freigeben. Die Sicherung erfasst die Formularfelder. Verlauf, Erinnerungen, Wiedergabestände, Node-RED-Passwort und Smart-Home-Token sind davon ausgenommen.

## 2. Fernbedienung

| Situation | Taste | Wirkung |
| --- | --- | --- |
| Live-TV | OK kurz, nochmals kurz | Infobar, dann erweiterte Programminfo |
| Live-TV ohne Einblendung | OK ca. 0,55 s halten | Kanalliste |
| Infobar oder Kanalliste | OK halten | Programm des Senders |
| Live-TV | ↑ / ↓ oder CH+ / CH− | Senderwechsel |
| Live-TV | ← kurz / ← ca. 0,6 s halten | Hauptmenü / Tonspuren, sofern verfügbar |
| Live-TV | → kurz oder Guide | EPG |
| Live-TV | Ziffern / 0 als erste Ziffer | Direktwahl / letzter Sender, falls aktiviert |
| Live-TV | ↓ halten | Optional zum vorigen Sender, unter Fernbedienung aktivieren |
| Live-TV | Play, Play/Pause oder konfigurierte Ersatztaste | Laufende Sendung von vorn, wenn angeboten |
| Menü | ↑ ↓, OK, Zurück | Markieren, auswählen, zurück. Viele Menüs springen am Ende zum Anfang |
| Einstellungen | ↑ ↓, → oder OK, ← → | Kategorie, Untermenü, Wert ändern |
| EPG | ↑ ↓, ← →, OK, OK halten | Sender, Uhrzeit, Details, Senderprogramm |
| EPG | Menü | Zwischen Werkzeugleiste und Raster wechseln |
| Programmdetails | ↑ ↓ / ← → | Text scrollen / Nachbarsendung oder Aktion wählen, je nach Ansicht |
| Wiedergabe | OK, Play/Pause, Vor-/Rücklauf, Stopp | Steuerung, Pause, springen, beenden |
| Smart-Home-Popup | Pfeiltaste, dann OK / Zurück | Gewählte Aktion auslösen / Popup ohne Aktion schließen |

Ohne Play-Taste lässt sich langes Drücken von → konfigurieren. Die gelbe oder die Audiotaste öffnet auf unterstützten Geräten die Tonspuren. Zidoo kann Farbtasten selbst verarbeiten. Bei aktivem Popup muss zuerst eine Aktion ausgewählt sein.

### Automatisch ausblenden

Unter **Einstellungen → Oberfläche** findest du direkt unter der Einblendzeit der Kanalliste zwei weitere Einträge.

| Einstellung | Gilt für | Vorgabe |
| --- | --- | --- |
| Menü ausblenden nach | Hauptmenü, Programmmenü, Einstellungen, Tonspuren und Sleep-Timer-Menü | 60 Sekunden |
| EPG ausblenden nach | Programmübersicht mit Auswahlmenüs, Senderprogramm und Sendungsdetails im EPG | 60 Sekunden |

Mit Links und Rechts wählst du **Aus** oder 5 bis 300 Sekunden in Schritten von 5 Sekunden. Jeder Tastendruck und jede Berührung starten die Frist der sichtbaren Ansicht neu. Automatische EPG-Aktualisierungen verlängern sie nicht. Die Frist der Kanalliste bleibt unabhängig. Das Ausblenden des Sleep-Timer-Menüs ändert keinen eingestellten Sleep-Timer.

Formulare, Suchtexte, Aufnahmebearbeitung und Bestätigungsdialoge sind ausgenommen. Eine aktive Smart-Home-Einblendung wird nicht vom Menütimer geschlossen. Ohne internes Fernsehbild, etwa bei externem Zidoo-Player, führt der Ablauf zur Kanalliste. Beide Werte sind auch im Smartphone-Formular enthalten. Bei einer älteren Sicherung ohne die beiden Felder bleiben die aktuellen Werte am TV erhalten.

## 3. Sender, Programm und Aufnahmen

Unter **Einstellungen → Sender & Gruppen** zwischen zentraler Liste und Seitenleiste wechseln. Im Zentrum schalten ← und → die Gruppe um. In der Seitenleiste öffnet ← die Gruppenwahl und → führt wieder zur Liste. Stelle Nummerierung, Anzahl sichtbarer Sender und Verhalten am Gruppenende ein.

Im Menü **Programm** findest du Suche, Genre, Programmübersicht, 20:15 Uhr, Senderprogramm, Verlauf, Umschaltungen und Serienregeln. Im Raster über die Werkzeugleiste Zeit oder Gruppe wechseln. Die Programmlänge hängt von den TVH-Daten ab. Bei abgeschnittenen Beschreibungen lässt sich automatisches Scrollen einstellen.

Öffne eine Sendung und wähle die angebotene Aufnahmeaktion. Vorlauf, Nachlauf, Profil und Priorität vor dem Speichern kontrollieren. Für regelmäßig wiederkehrende Titel eine Serienregel wählen. JusTVH verwaltet eigene markierte Regeln. Überschneidungen und Tunerbelegung am Server prüfen. Timer vor Beginn ändern oder abbrechen. Nach unklarer Rückmeldung zuerst die Timerliste aktualisieren.

In **Aufnahmen** zwischen laufenden, abgeschlossenen und geplanten Einträgen wechseln. OK öffnet Details. Bei abgeschlossenen Aufnahmen kannst du direkt abspielen, fortsetzen oder die Position löschen. Langes OK wechselt in der Liste zur Textansicht. Erinnerungen und Umschaltungen laufen lokal, solange JusTVH aktiv ist. Eine TVH-Aufnahme läuft am Server unabhängig davon.

## 4. Mediatheken, Bild und Ton

Unter **Programm & Mediatheken** die gewünschte Quelle einstellen. **Aus** verhindert Replay-Suchen. **Nur TVH-Links** nutzt die Metadaten des Servers. **TVH + Mediatheken** ergänzt die externe Suche und gegebenenfalls ein zeitversetztes Senderfenster. **Nur Einzelvideos** lässt Live-Fenster weg. Die externe Suche übermittelt Sender, Titel und eventuell Episodentitel an MediathekViewWeb. Ein Treffer wird nur für die aktuelle Sendung angeboten. Fehlt er auf ARTE, Uhrzeit, aktuelle Sendung und Verfügbarkeit prüfen. Längeres Einschalten erzeugt keinen lokalen Rückspulpuffer.

Unter **Wiedergabe** Player, Tonspuren, Audioausgabe, Untertitel, Netzwerkpuffer und Synchronisation einstellen. Zur Eingrenzung von Tonproblemen mit PCM testen. Passthrough hängt von Player, Gerät, HDMI, AVR und Tonformat ab. Auf dem Z9X übernimmt der optionale Systemplayer die Wiedergabe. Währenddessen zeigt JusTVH keine eigenen Popups. Der Sleep-Timer beendet JusTVH, er schaltet den Fernseher nicht zwingend aus.

### Mi TV, Programmübersicht und Replay

Auf einem erkannten Mi TV (`MSSP3` oder `machuca`) verwendet **Automatisch** für Live-TV zunächst Media3. Wähle **LibVLC** ausdrücklich, um diesen Player zu prüfen. Am Smartphone kann bei laufender Wiedergabe auch der aktive Player stehen. Schnelle Tastendrücke werden für den Senderwechsel zusammengefasst. Auf diesen Geräten erhält LibVLC beim Wechsel einen neuen Player. Die bisherige Instanz wird im Hintergrund freigegeben.

Im EPG nutzen die Senderlogos die Größe der Kanalliste. Die Wahl zwischen 10 und 12 Listenzeilen ändert die Zeilenhöhe im EPG nicht. Mit Rot oder Play startest du ein verfügbares Replay. Bei ARTE kann die App zusätzlich die Programmliste und die verfügbaren Videos des Senders prüfen. Bei einem Sendungswechsel wird die Zuordnung erneuert.

## 5. Smart Home und Hilfe

Unter **Einstellungen → Smart Home** den Empfänger einschalten. **QR-Code anzeigen** gibt hier einen geheimen Token aus. Er ist unabhängig vom Einrichtungs-QR. Gib ihn nur in die Zugangsdaten des Senders ein. Position, Breite, Zeitlimit, Kameraformat und Ton einstellen. Der TV muss die Kamera selbst erreichen. Für **Node-RED · Basic Auth** ausschließlich die private IPv4-Adresse des Node-RED-Hosts eintragen. Benutzer und Passwort gehören zur HTTP-Schnittstelle von Node-RED.

Teste zuerst ohne Aktoren. Eine Antwort 202 bestätigt die freigegebene Weitergabe. Erst der Sensor meldet die tatsächliche Bewegung. Bei Verbindungsabbruch nicht blind wiederholen. [Protokoll und Fehlercodes](API.md).

| Problem | Prüfen |
| --- | --- |
| Kein Bild | Webport, TVH-Zugriff, Profil, Codec, andere Wiedergabe-Engine |
| QR öffnet nicht | Im selben LAN, private IPv4, kein Gäste-WLAN mit Isolation, Sitzung erneuern, direkte Einrichtung versuchen |
| Keine Einblendung | App aktiv, Empfänger an, gültiger Token, Port 8765, TV-IP, keine externe Wiedergabe |
| Keine Aufnahme | DVR-Rechte, freier Speicher, Profil, Sender, Timerkonflikt |
| Menü bzw. Autostart fehlt | Systemberechtigung und Geräteeinschränkungen prüfen. Autostart ist optional |
| Keine neuen Programmdaten | Uhrzeit, Zeitzone, Senderzuordnung, EPG-Füllstand im TVH-Webinterface |

**Verbindung vergessen** löscht lokale Einstellungen. Sichere vorab die gewünschten Werte. Fehlerberichte nur ohne Tokens, Heimnetzadressen, Serverantworten und echte QR-Codes weitergeben.

### Waschmaschine

Für Meldungen mit `icon: "laundry"` trennt die App den ersten Satz in einer eigenen Zeile optisch von den Details. Sende Programm, Dauer und Fertigzeit jeweils in einer neuen Zeile. Die Einblendung passt ihre Höhe dem Text an. Für sehr lange Namen kannst du die Fensterbreite in Smart Home erhöhen. [Beispiel](API.md#text-only-laundry-events).

![Beispiel für einen Programmstart](images/14-Waschmaschine.jpg)
