# Contributing to Chronicle

Thanks for helping improve Chronicle! Here is how to contribute cleanly.

## Local Setup

- **JDK 21** (required for Robolectric 4.16.1 tests on API 36)
- **Android SDK** with `platforms;android-37.0` and build-tools
- Android Studio **or** CLI tools + `adb`

```bash
git clone https://github.com/shaikmohammedrehaan48/Chronicle.git
cd Chronicle
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
```

If `debug.keystore` is not present locally, either generate a throwaway debug keystore:

```bash
keytool -genkeypair -v \
  -keystore debug.keystore \
  -storepass android -alias androiddebugkey -keypass android \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -dname "CN=Android Debug,O=Android,C=US"
```

or remove `signingConfig = signingConfigs.getByName("debugConfig")` from `buildTypes.debug` in `app/build.gradle.kts` (remember not to commit that removal if you open a PR).

## Testing & Verification

```bash
bash gradlew testDebugUnitTest assembleDebug
```

## Guidelines

- **Offline-first & private:** do not add analytics, trackers, or cloud sync without an explicit discussion in an issue first. Keep `android:allowBackup="false"` unless the privacy copy changes to match.
- **No unnecessary dependencies:** prefer AndroidX and built-in platform APIs.
- **Accessibility:** maintain `48.dp` minimum touch targets, `>= 4.5:1` WCAG AA contrast across all 7 mood themes, merged TalkBack semantics, and `font_scale = 2.0` safe layouts.
- **Strings:** put all user-facing copy and `contentDescription` labels in `app/src/main/res/values/strings.xml`.
- **Pull requests:** branch from `main`, keep PRs focused, and note what you tested (emulator, physical device, font scale, light/dark themes).

## Upgrading Bundled Fonts to Multi-Weight / Variable TTFs

The 6 fonts in `app/src/main/res/font/` are currently single-weight Regular (`400`) static files (`fredoka.ttf` and `space_grotesk.ttf` are their Light cuts). To unlock true Medium/SemiBold/Bold glyph rendering, download the variable `.ttf` files from Google Fonts (SIL OFL 1.1) and replace:
- `fredoka.ttf`, `inter.ttf`, `jetbrains_mono.ttf`, `lora.ttf`, `plus_jakarta_sans.ttf`, `space_grotesk.ttf`
and update `MoodThemeTokens.kt` with `FontVariation.weight(...)` entries if desired.
