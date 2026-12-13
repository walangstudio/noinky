# Noinky

![tests](https://img.shields.io/badge/tests-6%20passing-brightgreen) ![version](https://img.shields.io/badge/version-0.1.0-blue)

Noinky puts your photos on battery-less NFC e-paper keychains. Crop a photo on your phone, preview it in the panel's inks, then hold the keychain to the back of the phone. The phone's NFC field powers the panel while it redraws.

No accounts, no network, no dependencies.

## Supported devices

- 200x200 four-colour (black, white, red, yellow) NFC e-paper keychains that speak ISO-DEP.

Other panels need a driver; see [Adding a device](#adding-a-device).

## Requirements

- Android 7.0 or later, with NFC.
- To build: JDK 17 and the Android SDK (platform 35).

## Install

1. Open the repo's **Releases** page on your phone (you need to be signed in to GitHub with access to this repo).
2. Download `noinky-vX.Y.Z.apk` from the latest release and open it.
3. Allow your browser to install apps when Android asks.

Every release is signed with the same key, so a new version installs over the old one. A debug build from your own machine uses a different key: uninstall the release first.

## Release

Push a `v*` tag. `.github/workflows/release.yml` builds a signed APK and attaches it to a GitHub release. The key comes from the repo secrets `NOINKY_KEYSTORE_BASE64` and `NOINKY_KEYSTORE_PASSWORD`; keep a backup of the keystore, because losing it means users must uninstall to update.

## Build from source

```
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Use

1. Turn on NFC.
2. Tap the crop box or **Photo** and pick a photo.
3. Drag and pinch to crop. **Rotate** turns it 90°. The sliders set brightness, contrast and colour; **Reset** undoes all edits.
4. The preview shows exactly what the panel will show. **Dither** trades flat areas for dots that fake in-between shades.
5. Press **Ready to send**, then hold the keychain flat on the back of the phone and keep it still for about 20 seconds.

The screen stays on while ready or writing: if it turns off, NFC stops and the panel loses power mid-redraw. While Noinky is open it takes every NFC tap, so tap-to-pay won't work until you leave the app.

## Adding a device

Implement `Device` in `app/src/main/java/studio/walang/noinky/device/` and add it to `DEVICES`:

```kotlin
interface Device {
    val name: String
    val width: Int
    val height: Int
    val palette: IntArray  // RGB of each ink; the image is indices into this
    fun write(tag: Tag, image: ByteArray, progress: (Int) -> Unit)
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
