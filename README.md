# InkTap

InkTap puts your photos on battery-less NFC e-paper photo frames, magnets, keychains and tags. Pick a photo, crop it, see a preview in the screen's own inks, lighten it if it needs it, then hold the frame to the back of your phone. The phone's NFC field powers the screen while it redraws.

InkTap is a fork of [noinky](https://github.com/walangstudio/noinky) by walangstudio (MIT licence), extended to read the screen's size from the panel so 4-colour frames of any size work.

No accounts, no network, no dependencies. See [PRIVACY.md](PRIVACY.md).

## Supported devices

| Screen | Pixels | Inks | Status |
|---|---|---|---|
| Einky 4-colour keychain | 200x200 | black, white, red, yellow | works |
| Einky 4-colour photo magnet / frame | read from the screen | black, white, red, yellow | 432x432 works on some phones, see [COMPATIBILITY.md](COMPATIBILITY.md); other sizes experimental |
| Good Display 4-colour cards | 400x300, 296x128, 250x128 | black, white, red, yellow | experimental |
| Waveshare 1.54" | 200x200 | black, white, red | experimental |
| Waveshare 2.13" | 250x122 | black, white | experimental |
| Waveshare 2.13" | 212x104 | black, white, red | experimental |
| Waveshare 2.7" | 264x176 | black, white | experimental |
| Waveshare 2.9" | 296x128 | black, white | experimental |
| Waveshare 4.2" | 400x300 | black, white | experimental |
| Waveshare 7.5" | 800x480 | black, white | experimental |

These are the screens InkTap is built for. Works means tested on real hardware; experimental means written from public protocol notes and not yet tried on a real screen. Other NFC e-paper tags might not work, but you're welcome to try: the app refuses tags it doesn't recognise without writing anything. If one works (or doesn't), open an issue. Waveshare boards marked Rev2.2 or V2 use a different NFC chip and are refused without writing; so are the four-colour (G) models. Apart from the 1.54", Waveshare sizes can't be told apart over NFC, so pick the right one: a wrong size may draw garbage.

In the app's picker the Einky keychain and frames are **4-colour NFC frame or keychain (size detected)**. The first time you write to a screen of a new size, the app reads its size, reshapes the crop to fit and asks you to check it before writing, and the Waveshare screens are listed by size and inks.

InkTap is an independent project, not affiliated with or endorsed by Einky or Waveshare. Their names are used only to identify the screens it targets.

Other panels need a driver; see [Adding a device](#adding-a-device).

## Requirements

- Android 7.0 or later, with NFC.
- To build: JDK 17 and the Android SDK (platform 35).

## Install

1. Open the repo's [Releases](https://github.com/CydeSwype/noinky/releases) page on your phone.
2. Download `inktap-vX.Y.Z.apk` from the latest release and open it.
3. Allow your browser to install apps when Android asks.

Every release is signed with the same key, so a new version installs over the old one. A debug build from your own machine uses a different key: uninstall the release first.

## Release

Push a `v*` tag. `.github/workflows/release.yml` builds a signed APK and attaches it to a GitHub release. The key comes from the repo secrets `INKTAP_KEYSTORE_BASE64` and `INKTAP_KEYSTORE_PASSWORD` (key alias `upload`); keep a backup of the keystore, because losing it means users must uninstall to update.

## Build from source

```
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Use

1. Turn on NFC.
2. Tap **Screen** and pick the one you have.
3. Tap the crop box or **Photo** and pick a photo.
4. Drag and pinch to crop. **Rotate** turns it 90°. The sliders set brightness, contrast and colour; **Reset** undoes all edits.
5. The preview shows exactly what the panel will show. **Dither** trades flat areas for dots that fake in-between shades.
6. Press **Ready to send**, then hold the tag flat on the back of the phone and keep it still until it says Done (about 20 seconds for the keychain).

The screen stays on while ready or writing: if it turns off, NFC stops and the panel loses power mid-redraw. While InkTap is open it takes every NFC tap, so tap-to-pay won't work until you leave the app.

If it doesn't work, tap **Help** in the app. Phones differ in how much power they give a screen: [COMPATIBILITY.md](COMPATIBILITY.md) lists the ones tried so far.

## Adding a device

Implement `Device` in `app/src/main/java/studio/walang/noinky/device/` and add it to `DEVICES`:

```kotlin
interface Device {
    val id: String         // saved as the user's choice; never change it
    val name: String
    val width: Int
    val height: Int
    val palette: IntArray  // RGB of each ink; the image is indices into this
    fun write(tag: Tag, image: ByteArray, progress: (Int) -> Unit, status: (String, String) -> Unit)
}
```

The app crops, adjusts and dithers to `width` x `height` in `palette`, then calls `write` on the NFC thread. Throw `DeviceError` with a message for failures the user can act on. Keep protocol logic free of Android types (see `BwryProtocol`) so it runs in plain JVM tests.

## Test

```
./gradlew testDebugUnitTest lintDebug
```

`scripts/lzo-check.sh` cross-checks the LZO encoder against liblzo2 (Linux/WSL).

## License

MIT
