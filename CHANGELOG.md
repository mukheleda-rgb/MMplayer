# Changelog

## 0.2.20
- Foreground stream notification now controls play/pause, seek 10 seconds and stop; MIRA uses a native media session, while Cast retains SDK remote media controls.
- Keep the selected seekable descriptor open for the full stream, serve independent positional ranges, bind MIRA requests to the chosen local network and use a session-scoped Wi-Fi lock while streaming.
- Keep the media URL alive across recoverable receiver errors and Cast suspension. No fixed 1–2 minute timeout existed; physical TV reliability still requires device testing.

## 0.2.19
- Stream screen matches the selected MIRA palette and light/dark mode; transport controls are accessible icons.
- Distinguish Cast session startup, suspension, reconnection and media rejection; keep the selected receiver on media-load failure, prefer its LAN interface, normalize media MIME aliases and add receiver network diagnostics.
- Update Cast SDK to 22.0.0 for its published security and notification fixes without changing the local MIRA protocol.
- Permanent package now displays MIRA and version 0.2.19, with its application ID and signing pin unchanged.

## 0.2.18
- Add a permanent side-by-side package for preserving legacy installations and protecting future upgrades.
- Pin owner-controlled release signing, segregate CI-only artifacts, verify update identity when a stable baseline exists, and verify the existing portable backup in migration QA.
- Retain local MIRA TV streaming and Google Cast from 0.2.17.

## 0.2.17
- Local MIRA TV streaming and Google Cast sender.

## 0.2.16
- Share a Quran classification heuristic between the phone library and Android Auto media browser, normalize Arabic diacritics/spacing, recognize explicit Quran folders, and honor saved user corrections in Auto.
- Add classifier unit tests.
- Correct stale README and clarify debug signing and physical testing limitations.

## 0.2.15
- Built-in backgrounds with color filters and improved contrast; preserve saved wallpaper choices.

## 0.2.14
- Video series grouping, timestamp bookmarks and portable local backup.
