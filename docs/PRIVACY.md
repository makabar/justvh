# Datenflüsse / Data flows

**Deutsch.** Die App verarbeitet Serveradresse, Konto, Einstellungen, Senderverlauf, EPG, lokale Erinnerungen und Wiedergabepositionen. Zugangsdaten zu TVH und Node-RED sowie der Smart-Home-Token liegen in verschlüsselten Einträgen mit Schlüssel im Android Keystore. Weitere Einstellungen und der Verlauf werden lokal in App-Daten gespeichert. Beim Kopieren kann der Token in die Zwischenablage gelangen. Das manuelle Erzeugen eines neuen Tokens entwertet den alten für neue Anfragen.

Im Betrieb verbindet sich der TV mit dem selbst konfigurierten TVHeadend-Server. Bei aktivierter Mediathekensuche werden Sender, Titel und eventuell Episodentitel an MediathekViewWeb übermittelt. Für ARTE kann der TV die Programmliste und die Wiedergabedaten eines Beitrags bei api.arte.tv abrufen. Beim Abruf von Videos oder Senderstreams sehen die jeweiligen Betreiber die Netzwerkadresse des Geräts. TVH-Links können ebenfalls externe Ziele auslösen. Mit „Aus“ ist die Replay-Suche deaktiviert. Der Zidoo-Systemplayer kann Titel, Stream-URL mit Ticket und Startposition erhalten.

Das temporäre Smartphone-Formular zeigt auch Serveradresse und Benutzernamen. Das gespeicherte Passwort wird nicht ans Telefon ausgeliefert. Exportierte Dateien liegen außerhalb der App. Smart-Home-Nachrichten können Texte, Bilder und Kameraadressen enthalten. Sie laufen über HTTP. Die Kamera wird direkt vom TV geöffnet. Die App fragt keine Kamera- oder Mikrofonberechtigung am Fernseher an. Autostart und die dafür benutzte besondere Android-Berechtigung sind optional.

Verbindung vergessen bzw. Android-App-Daten löschen entfernt lokale Daten. Externe Sicherungen und Daten auf dem TVH-Server separat verwalten.

**English.** Server details, preferences, viewing history, reminders and playback positions are processed locally. Server credentials and the event token are encrypted with an Android Keystore key. Other settings and history are private app data. Copying a token can expose it to the clipboard. The TV connects to your configured server. Optional catch-up searches disclose the channel, programme and possibly episode title to MediathekViewWeb. ARTE matching may also request schedule and programme playback data from api.arte.tv. External media providers see network requests and the client IP. Disable start-over to prevent these lookups. The Zidoo system player may receive a stream ticket, title and position.

The temporary phone page exposes server and user settings but never returns the saved password. Downloaded backups remain outside app storage. Optional Smart Home events use HTTP and may include images and stream addresses. The TV opens those streams directly. No local camera or microphone permission is requested. Boot start is optional. Forget the connection or clear app storage to remove local preferences. Manage exported backups and TVHeadend data separately.

No project analytics or advertising SDK is configured in this source version. This technical description is not a publisher-specific store privacy policy.

Auf unterstützten Mi-TV-Geräten können beim Start und Umschalten lokale Diagnoseeinträge zu Zeitabständen, Playerstatus und Speicherbelegung entstehen. Teile nur die bereinigten Angaben zu einem konkreten Fehler.

Supported Mi TV devices may log local diagnostics such as elapsed time, player state and memory use. Share only redacted details relevant to an issue.

**Build 63.** Das Telefon entfernt das QR-Geheimnis aus der Adresszeile und räumt das Formular beim Verlassen auf. Browser, QR-Scanner und Zwischenablage können eigene Daten behalten. Die Verbindung zum TV nutzt ein temporäres selbstsigniertes Zertifikat. Adresse und Fingerabdruck vor Eingabe prüfen. HTTP-Verbindungen zu TVHeadend und Smart Home bleiben im Netzwerk lesbar. Auch einzelne lokale Diagnoseeinträge können Geräte- und Wiedergabeinformationen enthalten.

The phone clears the session fragment and form. External browser, clipboard and QR reader histories are outside the app's control. Verify the temporary certificate. HTTP connections to TVHeadend or Smart Home are not encrypted. Local diagnostics can contain playback and device information.

Ab Build 63 ist die Kurzfassung im TV-Menü unter **Einstellungen → Über JusTVH → Datenschutz** erreichbar. Der anbieterspezifische Text und Kontakt sind vor einer Store-Freigabe in allen unterstützten Sprachen zu ergänzen oder zugänglich zu verlinken.

The in-app summary is under **Settings → About JusTVH → Privacy**. Before distribution provide the complete publisher-specific policy and contact details in the app and online.

**Noch zu prüfen** · Die eingebundene LibVLC-Version liefert unter anderem Lua-Skripte für Cover- und Metadatenabfragen mit. Eine mitgelieferte Datei belegt keine tatsächliche Netzwerkverbindung. Vor Abschluss der Datenschutzerklärung mit Testinhalten prüfen, welche Dienste die beiden Player tatsächlich ansprechen. [Dateiliste](libvlc-assets.tsv).
