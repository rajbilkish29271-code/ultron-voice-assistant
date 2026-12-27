# ULTRON — Personal Android Voice Assistant

A lightweight, native Android voice assistant (`com.ultron.assistant`, v1.0.0) with zero external library dependencies.

## Download APK
Download the signed installable APK directly from the [Latest Release](https://github.com/rajbilkish29271-code/ultron-voice-assistant/releases/latest) (`Ultron.apk`, ~49 KB, Android 8.0–15).

### Install on Android
1. Tap **`Ultron.apk`** under Releases to download it.
2. Open the downloaded file and allow **Install unknown apps** when prompted.
3. Open **ULTRON**, grant **Microphone** permission, and tap the reactor orb to speak.

## Features
- **Voice Reactor Orb (`ReactorOrbView`)** — 60fps crimson/obsidian canvas orb reacting to mic amplitude and `Standby` / `Listening` / `Thinking` / `Speaking` states.
- **Native Voice I/O** — Android `SpeechRecognizer` + `TextToSpeech` with adjustable pitch & speech rate.
- **Device Controls** — Flashlight on/off, volume up/down/mute/percentage, open installed apps, native alarms & timers, battery & device diagnostics.
- **Local Productivity** — Persistent tasks, memory/notes, world clocks, safe recursive-descent math parser, unit converter, password generator, coin/dice, web search, and maps navigation.
- **Optional AI Brain** — Configure Google Gemini API or any OpenAI-compatible / Ollama endpoint in **CONFIG**.

## Build (Android SDK direct toolchain)
Requires Android SDK `build-tools/35.0.0`, `platforms/android-35`, and JDK 17+:
```bash
aapt2 compile --dir app/src/main/res -o build_direct/compiled_res/res.zip
aapt2 link -o build_direct/ultron-unaligned.apk -I $ANDROID_HOME/platforms/android-35/android.jar --manifest app/src/main/AndroidManifest.xml --java build_direct/gen --min-sdk-version 26 --target-sdk-version 35 --version-code 1 --version-name 1.0.0 --auto-add-overlay build_direct/compiled_res/res.zip
```
Or open the project in Android Studio and build with Gradle.
