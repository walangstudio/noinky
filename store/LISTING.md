# Google Play listing: InkTap

Package: `com.cydeswype.inktap`

## App details

- **App name** (30 max): InkTap
- **Short description** (80 max): Put your photos on battery-free NFC e-paper frames. Tap, hold, done.
- **Category:** Photography
- **Tags:** photo frame, e-paper, NFC
- **Contact email:** (yours)
- **Privacy policy URL:** https://github.com/CydeSwype/noinky/blob/main/PRIVACY.md

## Full description (4000 max)

InkTap sends your photos to battery-free NFC e-paper photo frames, fridge magnets and keychains. Your phone's NFC powers the screen while it redraws, and the picture stays on the frame with no battery at all.

How it works
• Pick a photo and crop it to the shape of your frame.
• See a preview in the frame's own inks (black, white, red and yellow), so there are no surprises.
• Adjust brightness, contrast, colour and midtones. E-paper prints darker than a phone screen, so "Lighten midtones" helps most photos.
• Press Ready to send, then hold the frame flat on the back of your phone for about 20 seconds.

The first time you use a new frame, InkTap reads the frame's size and reshapes the crop to fit, so you don't need to know the model.

Private by design
• No account, no ads, no tracking.
• No internet permission: your photos never leave your phone except to go to the frame.
• Open source (MIT): https://github.com/CydeSwype/noinky

Works with
• 4-colour (black, white, red, yellow) NFC e-paper frames and keychains, including frames sold for the Einky app.
• Good Display style 4-colour NFC cards.
• Experimental support for Waveshare NFC-powered e-paper.

Needs a phone with NFC. Remove thick phone cases for the best connection.

InkTap is an independent project and isn't affiliated with Einky, Waveshare or Good Display; their names only identify the screens it works with.

## Graphics

- App icon 512x512: `store/icon-512.png`
- Feature graphic 1024x500: `store/feature-1024x500.png`
- Phone screenshots (2 to 8, 16:9 or 9:16): still needed, taken on a real phone during the frame test.

## App content answers

- **Data safety:** no data collected, no data shared. The app has no internet permission.
- **Ads:** none.
- **Target audience:** 13 and over (general photo utility; not designed for children).
- **Content rating questionnaire:** utility app, no user-generated content shared, no violence, no gambling.
- **Permissions:** NFC, and vibration for tag feedback. Photos are opened through the system picker, so no photo or storage permission.

## Release steps (Ian)

1. Play Console developer account (one-time fee; Google identity checks for new personal accounts).
2. Create an upload key and add `INKTAP_KEYSTORE_BASE64` and `INKTAP_KEYSTORE_PASSWORD` as repo secrets (key alias `upload`). Keep a backup of the keystore.
3. Push a `v*` tag: the Release workflow builds the signed `.aab` (workflow artifact) and `.apk` (GitHub release).
4. In Play Console, create the app, fill in the listing above, and upload the `.aab` to closed testing. Personal accounts created since late 2023 must first run a closed test with at least 12 testers for 14 days before production.
