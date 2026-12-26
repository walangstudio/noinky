# Phone compatibility

A battery-less screen gets all its power from the phone's NFC, and phones differ in how much they give. Finding a tag and sending the photo takes little power; redrawing the screen takes much more. So a phone can find a tag, send the whole photo, and still fail to draw it.

"Works" here means the app got the screen's own "finished" reply, not just that the tag was found.

## 432x432 4-colour magnet (Einky / Tapmora type)

| Phone | Android | Finds tag | Sends photo | Draws it | Status |
|---|---|---|---|---|---|
| Google Pixel 8 | 17 | yes | yes | yes, 18 to 20 s | **Works.** Three photos finished on 2026-12-25, each time after the magnet had been lifted off and put back. |
| OnePlus 10 Pro (NE2215) | 15 | yes | yes | not yet | **Doesn't work so far.** Every redraw stopped with the screen's low power alarm, or the tag dropped off; one left a half-drawn picture. The phone's NFC service also crashed three times. To be retested: redraws on a fresh contact only used the shortest charging delay, and both Pixel successes used longer ones. |

## 200x200 4-colour keychain

Works, tested by the original noinky author. The phone wasn't recorded.

## Other screens

Not tried on any phone yet.

## Add your phone

In InkTap, tap **Help**, then **Copy details for a report**, and paste them into a [new issue](https://github.com/CydeSwype/noinky/issues/new) with:

- which screen you have
- the last message InkTap showed
- whether the picture finished, stopped partway or didn't change

Failures are as useful as successes. When you add a phone here, add it to `PHONES` in `app/src/main/java/studio/walang/noinky/Help.kt` too, so the app can tell people with the same phone.
