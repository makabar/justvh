# JusTVH user guide

[Home](../README.md) · [Deutsch](ANLEITUNG-DE.md) · [Requirements](REQUIREMENTS.md) · [Build](BUILD.md)

## 1. First picture

1. Check that your TVHeadend user can see and play a channel. Grant the dedicated TV account only the permissions it needs. Add recording rights for DVR features.
2. Install your local build, open JusTVH, select a language and choose the remote or **Set up with smartphone**.
3. Scan the live QR code on the TV while connected to the same trusted LAN. The temporary HTTPS session lasts ten minutes and locks to the first browser. Compare the address and SHA-256 certificate fingerprint shown on the TV before entering credentials. If you cannot verify the self-signed certificate, cancel and use the remote. Do not install a permanent trust certificate.
4. Replace `http://tvh.example:9981` with your host and optional base path. A URL port overrides the separate web port. Leave passwords, user information, queries and fragments out of the URL. The TV needs a trusted certificate for a TVHeadend HTTPS connection. Use the separate username and password fields. HTSP port 9982 is a connectivity check.
5. Choose **Send to TV**, review the changes on the television and approve. With manual configuration, test the connection, select a compatible streaming profile and save. Live TV starts after successful setup.
6. Return to **Settings → Connection** to change the server. Re-enter the password after changing the host, user or web port.

![TV and phone with inactive demo data](images/00-Setup.png)

**Setup privacy.** Android may hide setup screens in screenshots or screen sharing. The phone removes the session secret from the address bar. After leaving or reloading, restart setup on the TV and scan the new code. [Browser example with sample data](images/16-Smartphone-B63.png).

### Back up and restore

Open the backup section on the phone. Plain JSON includes the server and username. For an encrypted backup, re-enter the TVHeadend password and supply a separate backup passphrase of at least 12 characters twice. On the new session, import the JSON file, unlock it if prompted, review it and send it for TV approval. Backups cover form settings. They exclude history, reminders, playback positions, the event token and Node-RED credentials.

## 2. Remote control

| Context | Key | Action |
| --- | --- | --- |
| Live TV | OK, then OK again | Info bar, then extended programme details |
| Live TV without an overlay | Hold OK about 0.55 s | Open channel list |
| Info bar or channel list | Hold OK | Channel schedule |
| Live TV | Up / Down or CH+ / CH− | Change channel |
| Live TV | Short Left / hold Left 0.6 s | Main menu / audio tracks where available |
| Live TV | Short Right or Guide | EPG |
| Live TV | Digits / initial 0 | Direct tune / previous channel if enabled |
| Live TV | Hold Down | Optional previous-channel shortcut |
| Live TV | Play, Play/Pause or configured alternative | Start over if available |
| Menus | Up, Down, OK, Back | Move, select, leave. Many menus wrap at both ends |
| Settings | Up/Down, Right or OK, Left/Right | Category, enter section, adjust value |
| EPG | Up/Down, Left/Right, OK, hold OK | Channel, time, details, channel schedule |
| EPG | Menu | Toggle toolbar and grid |
| Details | Up/Down, Left/Right | Scroll text, browse programmes or select an action |
| Playback | OK, Play/Pause, Rewind, Fast forward, Stop | Controls, pause, skip, exit |
| Smart popup | Direction, then OK / Back | Choose and execute / dismiss |

Without a Play button select the long Right shortcut. Yellow or Audio opens audio tracks on supported devices. Some Zidoo players handle colour keys themselves. No popup action is initially selected.

### Automatic dismissal

Under **Settings → Interface**, two entries follow the independent channel-list timeout.

| Setting | Applies to | Default |
| --- | --- | --- |
| Hide menu after | Main menu, programme menu, settings, audio tracks and sleep timer menu | 60 seconds |
| Hide EPG after | Guide grid and drop-downs, single-channel schedule and EPG event details | 60 seconds |

Use Left or Right to select **Off** or 5–300 seconds in five-second increments. Remote and touch input restart the active timer. Background guide refreshes do not. Closing the sleep timer menu leaves any configured sleep timer unchanged.

Forms, search input, recording edits and confirmations stay open. Active Smart Home notifications keep their own time limits. With no internal picture, such as with external Zidoo playback, expiry returns to the channel list. Both choices are also available on the phone. Older backups without both fields retain the current TV values.

## 3. Channels, guide and DVR

Under **Settings → Channels & groups**, choose the centre panel or sidebar. In the centre list, Left/Right changes groups. From the sidebar use Left to choose a group and Right to return. Set numbering, visible rows and group-boundary behaviour.

Open **Guide** for the schedule, text and genre search, prime time at 20:15, recent channels, switch timers, reminders and series rules. Use the grid toolbar for time and group. The server determines available days. Enable automatic scrolling for long descriptions.

Select a programme to see the available recording actions. Review start and end padding, profile and priority before saving. Create a series rule for recurring titles. Manage rules marked as JusTVH rules. Verify tuner conflicts on the server. Edit or cancel upcoming timers before they start. If a response is unclear, refresh the list before trying again.

Open **Recordings** to browse running, finished and upcoming entries. OK opens details. Finished recordings support playback, resume or clearing the saved position. Hold OK for description scrolling. Local reminders and channel switches require JusTVH to remain active. Server-side recording timers continue independently.

## 4. Catch-up, picture and audio

Under **Guide & catch-up** choose Off, TVH links only, TVH + catch-up or individual videos only. TVH links use server metadata. The combined mode can search external catalogues and use a time-shifted live window. Individual videos exclude live windows. External matching sends channel, title and possibly the episode title to MediathekViewWeb. Start-over is offered only for the current programme when a match is available. If ARTE has no result, check the exact programme and EPG time. Leaving the TV on does not create a local rewind buffer.

In **Playback** select the engine, audio mode, track preferences, subtitles, caching and delay. Try PCM to diagnose audio issues. Passthrough depends on the player, device, AVR, HDMI path and audio format. The optional Z9X system player handles its own controls and does not display JusTVH overlays while active. Sleep timer exits the app. It may leave the TV on.

### Mi TV, guide and catch-up

On detected Mi TV models (`MSSP3` or `machuca`), **Automatic** initially uses Media3 for live TV. Choose **LibVLC** explicitly to test it. The phone form can show the active engine. Quick channel changes are grouped. A LibVLC switch on these devices releases the previous player on a background worker.

Guide logos match the channel list. Choosing 10 or 12 rows for the list keeps the guide row height unchanged. Use Red or Play for an available restart. For ARTE the app can also look up the broadcaster’s schedule and available videos. A new programme triggers a fresh match.

## 5. LAN events and troubleshooting

Enable **Smart Home** in Settings. Its QR contains the private event token, separate from the setup QR. Enter it only in the sender's credential field. Set position, width, time limit, camera aspect and audio. The TV needs direct access to the camera. **Node-RED · Basic Auth** expects the private IPv4 address only, plus the credentials for Node-RED HTTP endpoints.

Start with no actuator connected. HTTP 202 acknowledges dispatch, not movement. Wait for the sensor. Do not repeat an ambiguous command. See the [API reference](API.md).

| Symptom | Check |
| --- | --- |
| No picture | Web port, channel permissions, streaming profile, codec, alternative engine |
| QR fails | Same LAN, private IPv4, client isolation, expired session. Try manual setup |
| No notification | Active app, receiver, token, TCP 8765, TV address, external player |
| Recording fails | DVR access, storage, profile, channel and timer conflicts |
| Boot start unavailable | Special permission and device policy. Boot start is optional |
| Stale guide | Clock, time zone, channel mapping and server EPG data |

**Forget connection** clears local preferences. Back up the settings first. Remove tokens, LAN addresses, raw server responses and live QR codes before reporting issues.

### Laundry

Use `icon: "laundry"` with a short first line and a new line for each detail. The panel grows with the content. Increase the Smart Home window width if long programme names wrap. [Message example](API.md#text-only-laundry-events).

![Laundry example](images/14-Waschmaschine.jpg)
