# Changelog

## [0.1.0] - 2026-12-13

### Added
- Pick a photo, crop it to a square (pinch, drag, rotate), and adjust brightness, contrast and colour.
- Live preview in the panel's four inks, with optional dithering.
- Writes to 200x200 black/white/red/yellow battery-less NFC e-paper keychains. Press Ready to send, then hold the keychain to the phone; a progress bar tracks the upload and the ~17 s redraw.
- While the app is open, a tapped keychain comes to Noinky instead of the system tag screen.
- Light and dark themes.
- Device drivers sit behind one `Device` interface, so other e-paper tags can be added.
- Signed APK attached to each GitHub release.
