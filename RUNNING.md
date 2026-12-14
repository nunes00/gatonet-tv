# Running locally

Prerequisites already installed on this machine: JDK 21, Android SDK (cmdline-tools) at
`/opt/homebrew/share/android-commandlinetools`, platform 36 + build-tools, the emulator and the
**Google TV API 36 (arm64)** image. The project ships its own Gradle wrapper (9.9.1).

```bash
export ANDROID_HOME=/opt/homebrew/share/android-commandlinetools
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
```

## 1. Build the APK
```bash
cd ~/projects/gatoNet
./gradlew :app:assembleDebug
```
APK: `app/build/outputs/apk/debug/app-debug.apk`

## 2. Start the Google TV emulator (with a window, so you can watch)
```bash
emulator -avd tv_gtv_api36 -gpu auto
```
(To check it has booted: `adb wait-for-device && adb shell getprop sys.boot_completed`)

> On macOS 26 + emulator 37 the emulator window doesn't receive input (see `CLAUDE.md`). Drive it
> with `adb shell input keyevent ...` or `scrcpy`.

## 3. Install and open
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n app.gatonet.tv/.MainActivity
```
Navigate with the keyboard arrows (they act as a D-pad) or with a remote.

The UI follows the device language: English by default, Brazilian Portuguese on `pt-BR` devices.

## 4. Screenshot (optional)
```bash
adb exec-out screencap -p > screenshot.png
```

## Installing on the BenQ GP520 projector
See the **gatonet-deploy-gp520** skill (`.claude/skills/gatonet-deploy-gp520/SKILL.md`): network ADB
on port 5555, USB-stick and local-download alternatives, and the physical checklist.

## Desktop app (Windows, macOS, Linux)
Run it from the sources with `./gradlew :desktop:run` (uses an installed VLC 3, or the embedded copy once
`desktop/vlc/prepare_vlc.sh` has run). Build the installer for this Mac with libVLC embedded:
```bash
desktop/vlc/prepare_vlc.sh macos-arm64 /Applications/VLC.app
./gradlew :desktop:packageDmg        # desktop/build/compose/binaries/main/dmg/
```
The other installers (MSI, Intel DMG, AppImage) come from the **Desktop release** workflow
(`.github/workflows/release.yml`): every PR that touches the desktop keeps them as artifacts, a tag `v*`
attaches them to the release with fixed names (`GatoNetTV-windows-x64.msi`, …), which the project page's
Desktop section links to.

The installers are **not signed**, so the first open warns:
- **macOS:** "Apple could not verify…". Open it once from System Settings → Privacy & Security → *Open Anyway*
  (or `xattr -dr com.apple.quarantine "/Applications/GatoNet TV.app"`).
- **Windows:** SmartScreen "Windows protected your PC" → *More info* → *Run anyway*.
- **Linux:** `chmod +x GatoNetTV-*.AppImage` and run it.

