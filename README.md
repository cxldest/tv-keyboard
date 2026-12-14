# iOS Style TV Keyboard (Android TV OS 14)

An on-screen keyboard (input method) for Android TV, styled after the opaque iOS 26/27 keyboard:
solid rounded keys, no translucency, a blue action key, and a prediction bar on top.
Light and dark colors follow the TV's night mode.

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

The last two lines can also be done on the TV: open "iOS Style TV Keyboard" from the app list
and use the Enable / Switch buttons, or go to Settings > Device Preferences > Keyboard.

## Using it

| Remote button | Action |
|---|---|
| Arrow keys | Move the highlight between keys. It wraps around: Right on the last key of a row goes to the first key, Left on the first key goes to the last, and Up / Down wrap between the predictions and the bottom row |
| OK / Center | Type the highlighted key. Hold on Delete to repeat |
| Back | Hide the keyboard |

Shift: tap once for one capital, double-tap for caps lock. Two quick spaces after a word
type ". ". The globe key switches to the next keyboard. Email and URL fields get extra
`@`, `.` and `/` keys, number and phone fields open on the 123 page, and the return key
becomes go / search / send / next / done to match the field.

## Tuning the look

* `KeyboardTheme.FLAT` in `Keys.kt`: `true` is the flat opaque look (every key the same color,
  no shadows). `false` brings back the classic iOS 18 look with darker Shift/123/Delete keys
  and shadows.
* Colors live in `res/values/colors.xml` (light) and `res/values-night/colors.xml` (dark).
  To always use dark, copy the night values over the light ones.
* Key size, gaps and corner radius: `IosKeyboardView.kt` and `KeyBackgrounds.kt`.
* Font: every key and the prediction bar use Inter (`res/font/inter_regular.ttf` and
  `inter_medium.ttf`, loaded in `KeyFonts.kt`).
* Animations (all short and simple): the highlighted key lifts, a pressed key squeezes and springs back,
  new predictions fade in, the key rows fade when switching ABC / 123 / #+=, and the keyboard slides up
  when it appears. Timings are in `KeyView.kt` and `IosKeyboardView.kt`.
* Predictions: `WordPredictor.kt` holds the word lists (everyday English, device words, TV and
  streaming terms) and a table of likely next words. Add your own words to the `TV` list.

## Notes

* The look is an approximation made from public descriptions of iOS 27 with Reduce Transparency;
  it uses no Apple assets or fonts. The Inter typeface is bundled under the SIL Open Font License
  (`licenses/Inter-OFL.txt`).
* Not included: long-press accents, voice input, other languages, emoji. The word list is a
  built-in one (about 1,500 words), not a real dictionary.
* D-pad handling relies on the TV delivering remote keys to the keyboard service, which is how
  Android input methods normally receive them. If a particular TV firmware does not, the
  highlight will not move; touch input will still work.
