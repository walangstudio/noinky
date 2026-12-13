# CLAUDE.md

Android app (Kotlin, no dependencies, minSdk 24) that writes photos to battery-less NFC e-paper keychains.

- `app/src/main/java/studio/walang/noinky/` - UI: `MainActivity` (state machine EMPTY/EDITING/ARMED/WRITING), `CropView`, `Dither.kt`.
- `app/src/main/java/studio/walang/noinky/device/` - `Device` interface plus one driver per panel. `*Protocol.kt` is pure logic, no Android types.
- `app/src/test/` - JVM unit tests.

## The loop

```bash
./gradlew --no-daemon testDebugUnitTest lintDebug assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Protocol changes need a write to a real keychain; unit tests can't prove the panel accepts it.

## Failure log

- Send the whole image as section 0: sections are image slots and slot 0 is the one displayed. Four 2500-byte sections showed only the top quarter.
- Poll status until it isn't `019000` before sending refresh; refreshing while the tag is still storing drops it off the field.
- Keep the screen on while armed or writing: screen-off turns NFC off and cuts the panel's power mid-redraw.
- Keep machine-specific Gradle settings (e.g. `trustStoreType=Windows-ROOT`) in `~/.gradle/gradle.properties`, never in the repo's: it broke CI on Linux.
- Set every UI colour explicitly with `values-night` twins and force-dark off: MIUI rewrote an inherited light theme into white text on white.
