# Glass TV Keyboard (Android TV OS 14)

A liquid-glass on-screen keyboard (input method) for Android TV, made for the Realme TV Stick.

- Docked to the bottom of the screen, full width, translucent black glass (real background blur where the TV allows it)
- Everything scales from a 1920x1080 design, so it fits 720p, 1080p and 4K; key text auto-shrinks to fit
- Inter font (bundled, SIL Open Font License)
- Remote D-pad moves freely: it wraps around the edges (Left on the first key jumps to the last key) and speeds up while held
- Hold a top-row letter (OK on the remote, or touch) to type its number
- Emoji button next to the globe key: 7 categories, 30 emoji each
- Prediction bar: 5 slots, ranked completions, next-word prediction, typo fixes, missing apostrophes, emoji for common words, and it learns your words on the device

## Build

1. Open this folder in Android Studio and let Gradle sync. Android Studio fetches Gradle 8.7
   from `gradle/wrapper/gradle-wrapper.properties`. `gradle-wrapper.jar` is not included.
2. Build > Build APK(s). The result is `app/build/outputs/apk/debug/app-debug.apk`.

No Android Studio? Put this folder's contents at the root of a GitHub repository, open
Actions > "Build APK" > Run workflow, then download `tv-keyboard-apk` from the finished run.
(The workflow is in `.github/workflows/build-apk.yml`.) The debug APK is signed automatically
and installs as is.

Targets API 34 (Android 14 / Android TV OS 14). Minimum API 28. No third-party dependencies.

## Install on the TV

1. On the TV: Settings > Device Preferences > About, tap Build 7 times, then
   Developer options > turn on USB/network debugging.
2. On your computer:

```
adb connect <TV_IP_ADDRESS>:5555
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell ime enable com.example.tvkeyboard/.TvKeyboardService
adb shell ime set com.example.tvkeyboard/.TvKeyboardService
```

The last two lines can also be done on the TV: open "Glass TV Keyboard" from the app list
and use the Enable / Switch buttons, or go to Settings > Device Preferences > Keyboard.

## Using it

| Remote button | Action |
|---|---|
| Arrow keys | Move the highlight; it wraps around the edges and speeds up when held |
| OK / Center | Type the highlighted key. Hold on Delete to repeat; hold on a top-row letter for its number |
| Back | Hide the keyboard |

Shift: tap once for one capital, double-tap for caps lock. Two quick spaces after a word
type ". ". The globe key switches to the next keyboard; the smiley opens emoji. Email and URL
fields get extra `@`, `.` and `/` keys, number and phone fields open on the 123 page, and the
return key becomes go / search / send / next / done to match the field.

## Tuning the look

* Colors: `res/values/colors.xml` (one glass palette, always dark).
* Sizes are in 1920x1080 "design px" and scale automatically: `Dim.kt` (row height, gaps,
  keyboard width), `KeyView.kt` (text sizes), `KeyBackgrounds.kt` (corner radius).
* Background blur is applied in `TvKeyboardService.applyGlassWindow()`. Some TV sticks turn
  window blur off; then you get the translucent black panel without the blur.

## Notes

* Inter is bundled under the SIL Open Font License (`res/font`).
* Not included: accent long-press, voice input, other languages. The built-in word list is
  small; the keyboard learns your own words on the device.
* D-pad handling relies on the TV delivering remote keys to the keyboard service, which is how
  Android input methods normally receive them. If a particular TV firmware does not, the
  highlight will not move; touch input will still work.
