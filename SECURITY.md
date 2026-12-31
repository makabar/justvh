# Security and safe reporting

Use the app only with trusted content, devices and network peers. Do not expose the TV event port, setup session, Node-RED editor or action routes to the public internet. Restrict the sender and TV in both directions. Use HTTPS for TVHeadend where available. Smart events, Basic credentials on callbacks and camera URLs may traverse the LAN in cleartext. Private IPv4 and bearer tokens do not provide transport security.

Disable Smart Home when not needed. Keep QR codes, backup files, camera paths and tokens private. Rotate exposed credentials on both ends. Never attach credentials, signing files, production flows or raw network logs to issues.

For sensitive findings use the repository's private vulnerability reporting feature if available, or contact the maintainer privately. Include version, Android version, device class and a redacted description. Do not test against devices without permission. See [Privacy](docs/PRIVACY.md).
