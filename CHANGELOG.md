# Changelog

## [0.3.0] - Unreleased

### Added
- The 4-colour driver reads the screen's size from the panel, so 4-colour NFC frames and magnets of any size work, not just the 200x200 keychain. The first tap on a new size stops before writing, reshapes the crop to the screen and asks you to check it.
- Support for Good Display style 4-colour cards (400x300, 296x128, 250x128), including their rotated and mirrored layouts.
- A **Lighten midtones** slider: opens up shadows without washing out whites, since e-paper prints darker than a phone screen.
- The preview shows paper-like white and black, closer to how the panel looks.
- If a screen answers in a layout the app doesn't know, nothing is written and its details are copied to the clipboard for a bug report.
- Live tag feedback: the status card shows whether a tag is on the phone, and the phone buzzes when it finds one, finishes or fails. If nothing is found for 12 seconds, it suggests where to hold the tag.
- Tags of every NFC type are noticed, so one the app can't use says so instead of looking like no tag.
- Pressing **Ready to send** with the tag already on the phone starts the write; before, you had to lift it and tap again.
- 432x432 4-colour magnets, tested on real hardware. If the phone gives the tag too little power to redraw, the app says so, keeps trying while you move the tag, and doesn't upload the photo again.
- Large magnets draw only just after they power up, so the app restarts the tag between sending and drawing, and asks you to lift it off and put it back if the phone can't do that.
- The app finds tags again by itself after the phone's NFC restarts.
- **Help** in the app: how to hold the tag, what to do when it doesn't draw, whether your phone has been tested, and a button that copies your phone's details for a report. COMPATIBILITY.md lists the phones tried.
- Privacy policy (PRIVACY.md) and an app bundle build for Google Play.

### Fixed
- The PIN-style unlock command goes only to tags that have answered an e-paper command, never to a bank card.

### Changed
- Renamed to InkTap (package `com.cydeswype.inktap`) for Google Play, with a new icon. Store listing draft and graphics are in `store/`.
- Targets Android 16 (API 36), as Google Play requires.

## [0.2.0] - 2026-12-14

### Added
- Screen picker. The crop box, preview and inks follow the chosen screen, and the choice is remembered.
- Experimental drivers for NFC-powered e-paper that uses raw NfcA commands: 1.54" and 2.13" black/white/red, and 2.13", 2.7", 2.9", 4.2" and 7.5" black/white. Not yet tested on real hardware.

### Changed
- Black/white screens dither by brightness, so saturated colours become shades instead of solid black.

## [0.1.0] - 2026-12-13

### Added
- Pick a photo, crop it to a square (pinch, drag, rotate), and adjust brightness, contrast and colour.
- Live preview in the panel's four inks, with optional dithering.
- Writes to 200x200 black/white/red/yellow battery-less NFC e-paper keychains. Press Ready to send, then hold the keychain to the phone; a progress bar tracks the upload and the ~17 s redraw.
- While the app is open, a tapped keychain comes to Noinky instead of the system tag screen.
- Light and dark themes.
- Device drivers sit behind one `Device` interface, so other e-paper tags can be added.
- Signed APK attached to each GitHub release.
