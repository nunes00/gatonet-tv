---
name: gatonet-deploy-gp520
description: Install (sideload) and validate GatoNet TV on the real BenQ GP520 / Google TV device — ADB over the network (port 5555), alternatives via USB stick or local-network download, and a physical checklist (remote, audio/volume, real streams, offline with Wi-Fi off, memory). Use when the user mentions the GP520, projector, "real device", "actual TV", sideload, "install on the TV", final validation/release candidate, or testing something the emulator doesn't cover (audio, real offline, performance).
---

# Deploy and validation on the BenQ GP520 (Google TV)

The project's validation target. Covers what the emulator can't: **audio/volume**,
**real offline**, hardware decoding, performance and the physical remote.

## What is known about the device (analysis from 2026-11-21)

GP520 facts:
- Built-in Google TV, **Android 11 (SDK 30)**. Internally: `ro.product.model=BenQGP01`,
  device `khandala`, made by SDMC (firmware looks shared with the Dangbei DBOX02).
  The app requires minSdk 23 → compatible.
- Latest firmware published by BenQ: **v11.1.0.61** (Jun/2025): security patch and
  Google services from **May/2025**, OTA update via Settings → System → About →
  System update. The notes **don't mention** ADB, developer mode or sideloading.

### The "against" and "for" sources — and why they don't contradict each other

| Source | What it actually says | Weight |
|---|---|---|
| [BenQ FAQ kn-00201](https://www.benq.com/en-ap/support/downloads-faq/faq/product/application/projector-faq-kn-00201.html) (2024-08-30, **lists the GP520**) | Developer mode "is for BenQ internal use only". It does **not** say it is blocked, password-protected or impossible to enable; gives no steps. | A **no-support** policy, not a technical block |
| [BenQ app installation FAQ](https://www.benq.com/en-ap/support/downloads-faq/faq/pre-sales/specifications/gtv-app-installation.html) | Sideload via USB stick + file manager; listed model: only GV50; BenQ takes no responsibility | Shows BenQ tolerates sideloading |
| [Android 11 CDD §6.1/6.2](https://source.android.com/docs/compatibility/11/android-11-cdd) | Every certified device **MUST** support adb and have a "user-accessible mechanism" to turn it on [C-0-2, C-0-4]; Developer options **MUST** exist (hidden by default) [6.2/C-0-1..3]; **no TV exception**. Network ADB is only mandatory for devices without a USB device port [C-3-1] | A Google TV/Play device can't remove the menu |
| [dumbtv – GP520](https://github.com/humblemuzzu/dumbtv/blob/main/catalog/devices/androidtv-benq-gp01.yaml) (session from 2026-10-23) | Menu seen on screen; USB debugging on; `adb connect` **over Wi-Fi on 5555**; authorization prompt; `adb install` worked | Practical proof, **1 unit**, build `RTMA.250416.017` (patch 2025-05-01 = current firmware) |

Reading: the "negative" sources are BenQ's and talk about **support** ("not for the user"), not
capability. The technical ones (CDD + real test on current firmware) say the feature exists and works.

### ✅ Validated on the project's device (2026-11-21)

Network ADB **works** on the user's GP520: `adb connect <IP>:5555` → prompt
"Allow USB debugging?" accepted with "Always allow from this computer" → `device`.
Identification: `SDMC / BenQGP01 / khandala`, Android **11** (SDK 30), build `RTMA.250416.017`,
patch **2025-05-01**, `ro.build.characteristics=tv`, features `leanback_only` + `live_tv`,
1920×1080 screen, **~1.7 GB RAM** (little free memory — watch the app's footprint).
Menu in English: Settings ⚙ → System → Developer options (below Power & Energy) → USB debugging;
IP in Settings → Network & Internet → connected Wi-Fi network.

Screenshots on the GP520: `/sdcard` is not writable by the shell and the vendor `screencap` prints
debug lines to stdout (`exec-out screencap -p` comes out corrupted). Use `emu.sh shot` (writes to
`/data/local/tmp` and does `pull`) with `ANDROID_SERIAL=<IP>:5555`.

**Video comes out black in screenshots** (only the UI shows): the GP520 decodes in hardware
(`OMX.MS.AVC.Decoder`) and displays on an overlay plane (`HWComposerMMVideo`) that `screencap` doesn't
always capture. To know whether it's playing, don't trust the screenshot: check
`adb logcat | grep MI_DISP_Flip` (frames arriving) and `dumpsys audio` (AudioTrack `started` for the
app's uid) — and ask the user to look at the projection.

Screensaver: the GP520 ships with `screen_off_timeout=600000` (10 min) and the
`dreamx/.service.Backdrop` saver. During playback the app must appear in
`dumpsys window windows | grep mHoldScreenWindow`.

Mac pitfall: if `adb connect` says **"No route to host"** but `nc -vz <IP> 5555` connects,
the culprit is a stale adb server (e.g. started with the emulator) → `adb kill-server && adb start-server`
and connect again.

### Estimated probabilities (before the test — kept for reference)

| Question | Chance | Why |
|---|---|---|
| "Developer options" menu appears | **~95%** | Required by the CDD for certified Google TV + seen on the GP520 |
| `adb connect IP:5555` works | **~80%** | Seen on current firmware; the CDD doesn't guarantee **network** ADB (only ADB); risks: different regional firmware, future OTA, network with client isolation |
| Installing the app by some means (A, B or C) | **~99%** | USB stick/Downloader only depend on "Install unknown apps", which is standard Android |

Risks that break Plan A and how to tell them apart:
- Immediate `Connection refused` → port 5555 closed in the firmware (Plan B/C).
- `timeout` → network: guest Wi-Fi/AP isolation, VLAN, Mac on another subnet (try `ping <IP>`).
- `unauthorized` → the on-screen prompt hasn't been accepted yet (not a block).
- Developer menu doesn't appear after 7–10 clicks → firmware differs from the tested one: record
  `About → Build` and go to Plan B/C.
- USB cable: BenQ uses the USB-C port to update the USB-C controller firmware with a
  Windows tool, but there is **no evidence** of ADB over the cable; don't count on it.

## Preparing the device (done by the user on the TV — you can't)

1. Settings → System → About → **Android TV OS build**: press OK ~7× until "you are a developer".
2. Settings → System → **Developer options** (below "Power") → turn on **USB debugging**
   (on Android TV this also enables network ADB).
3. IP: Settings → Network & Internet → highlight the connected Wi-Fi network (the IP shows below).
   The Mac and the projector must be on the same network.

## Plan A — network ADB (preferred: installs, launches and collects logs/screenshots)

```bash
export ANDROID_HOME=/opt/homebrew/share/android-commandlinetools PATH="$ANDROID_HOME/platform-tools:$PATH"
adb connect <TV_IP>:5555
adb devices          # "unauthorized" → ask the user to accept "Allow USB debugging?" on the TV
                     #   (tick "Always allow from this computer"). Nothing works before that.
export ANDROID_SERIAL=<TV_IP>:5555          # every following adb/emu.sh goes to the TV
adb shell getprop ro.build.version.release  # expected: 11
./gradlew :app:assembleRelease -q        # for the user to test: ~2× smoother than debug on the GP520
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell cmd package compile -m speed-profile -f app.gatonet.tv   # apply the Compose profile now
# For debugging (run-as, emu.sh files): assembleDebug + app-debug.apk. Debug is always signed with
# the local debug key; release is signed with the release key when keystore.properties exists (see
# "Release signing"). Different keys → one doesn't install over the other: uninstall first (wipes data).
adb shell am start -n app.gatonet.tv/.MainActivity
```

Quirks seen on the GP520:
- **Goes "offline" when the projector idles or enters standby** (the remote's power button is
  standby). Recovery: `adb disconnect <IP>:5555 && adb connect <IP>:5555`; after
  waking from standby sometimes only with `adb kill-server` first. Always check `adb devices` before
  concluding something "doesn't exist" — a command on an offline session returns empty.
- **Changed the app name/icon? Bump `versionCode`.** The Google TV launcher (launcherx) caches the
  app name per version: reinstalling with the same `versionCode` updates the icon, but the old
  name stays — even after rebooting the projector or force-stopping the launcher. Seen on
  2026-11-22 (IPTV Player → GatoNet TV): only showed up with `versionCode` 1 → 2.
- With both the emulator and the TV connected, without `ANDROID_SERIAL`/`-s` adb refuses ("more than one device").
  The `emu.sh` from the gatonet-smoke-emulator skill respects `ANDROID_SERIAL` (don't run `emu.sh boot` here).
- **If `adb connect` refuses** (connection refused / timeout): confirm the IP, same network and
  USB debugging on; toggle the option; reboot the projector. If it persists, the firmware
  may have closed 5555 → go to Plan B or C.

## Plan B — USB stick (the path BenQ describes, no ADB)

1. `./gradlew :app:assembleRelease` and copy `app/build/outputs/apk/release/app-release.apk` to a USB stick
   (USB-A, FAT32/exFAT).
2. On the TV, install a file manager from the Play Store (e.g. "File Commander" or "X-plore").
3. Allow installs from the file manager: Settings → Apps → Security & restrictions /
   **Special app access → Install unknown apps** → enable for the file manager.
4. Open the USB stick in the file manager and install the APK. Updates: repeat (same debug signature from the
   same computer → installs over it and keeps data).

## Plan C — local-network download (no USB stick, no ADB)

1. On the Mac, serve only the APK folder on the local network (exposes the file to the LAN while running —
   ask the user to confirm and stop the server afterwards):
   ```bash
   cd app/build/outputs/apk/release && python3 -m http.server 8000 --bind 0.0.0.0
   ipconfig getifaddr en0          # the Mac's IP
   ```
2. On the TV: install **Downloader** (AFTVnews) from the Play Store, give it "Install unknown apps"
   and open `http://<MAC_IP>:8000/app-release.apk` (serving `app/build/outputs/apk/release`).

In plans B/C there is no logcat or adb screenshot: ask the user for photos of the screen and describe what to
look for. Validation with objective evidence (crashes, cache files, launch time) only in Plan A.

## Measuring navigation smoothness (Plan A)

With the user **not touching the remote** (simultaneous input invalidates the measurement) and the app on the list:
warm up with ~10 ▼/▲, then `adb shell dumpsys gfxinfo app.gatonet.tv reset`, 10× `input keyevent
KEYCODE_DPAD_DOWN` (0.3 s between keys, so the preview doesn't tune) and
`dumpsys gfxinfo app.gatonet.tv framestats`. Per key frame: recomposition =
`PerformTraversalsStart − AnimationStart`; layout+draw = `SyncStart − DrawStart` (Compose measures
and places inside draw). Repeat 2× — run-to-run variance on the GP520 is large.
Reference (2026-11-22, compiled release): ~55–65 ms of UI per key (debug: ~150 ms).

### Animations over the video (loading spinner, 2026-12-08)

Compared with `dumpsys gfxinfo` (release, speed-profile, 3 interleaved rounds; 10 ▼ in the guide, 25 ▼ with
the preview tuning, 8 channel changes in fullscreen). Averages:

| Version | Guide frames / slow frames | Fullscreen frames / slow frames |
|---|---|---|
| B: "Loading…" text (no animation) | 429 / 330 | 163 / 92 |
| C: Compose ring, snapped to ~30 fps | 1422 / 430 | 689 / 146 |
| D: AnimatedVectorDrawable (RenderThread, 60 fps) — **shipped** | 2359 / 1431 | 1233 / 678 |

Lessons: on the GP520 the bottleneck is drawing the frame (~16–17 ms each over the video), **not** the UI
thread — moving the animation to the RenderThread doesn't help, cost scales with frames per second. The
emulator (software rendering) misled: there the 30 fps cap looked enough. Percentages/medians look *better*
with a spinner because its cheap frames dilute them: compare absolute slow-frame counts.
Decision: D shipped because hands-on zapping on the GP520 showed no perceptible lag and D looked the smoothest.
If users report sluggish zapping: C (30 fps) or a static cat (zero cost) are the fallbacks.

### Shared :ui module, phases A+B (strings in Compose Resources, theme + Text/Icon facade, 2026-12-14)

A/B against `main`, both release + speed-profile, interleaved rounds:

| Measure | main | branch |
|---|---|---|
| Cold start, `am start -W` TotalTime (avg of 10) | 854 ms (799–972) | 872 ms (840–896) |
| Guide 10 ▼, janky / total frames, p90 (2 rounds) | 133/843 20 ms · 151/843 21 ms | 137/841 20 ms · 113/938 17 ms |
| APK | 2.6 MB | 2.7 MB |

Within run-to-run noise; hands-on zapping judged the same as `main` by the user.

Phase C (every screen moved into `:ui`), same method. First pair, `main` × C (2 rounds): cold-start medians 869 ×
948 ms, guide janky frames 109/147 × 145/109 (p90 19–21 ms both). The +80 ms didn't hold up in a 3-way recheck
(3 interleaved rounds, 15 launches each): `main` mean 980 / median 952, phase B 985 / 953, phase C 997 / 1000 ms
(spread 846–1235 ms within a single version). So the cost is somewhere between ~15 ms (means) and ~50 ms (medians), below
this setup's noise; the screens' code at startup is unchanged. The whole session ran ~100 ms slower than the earlier one
(the device warms up): only compare runs interleaved in the same session. Note: on the GP520
`framestats` keeps only the last 120 frames, mostly RenderThread-only ones (flag 2) from the animation over
the video — use the summary (janky frames, percentiles) to compare, not per-key UI time.

## Physical checklist (record ✅/❌ + a note for each item)

1. The app appears on the Google TV home screen with the **banner**/icon.
2. Remote: D-pad/OK/Back on every screen; focus always visible; Back → search → "Exit?".
3. Real streams: GloboNews (094), AgroCanal (007, HTTP), ▲▼ zapping in fullscreen.
4. **Audio and volume** audible (the remote's volume keys control media).
5. EPG: programmes in the list's timeline with the "now" line at the device's local time.
6. **Real offline:** configure sources → close the app → **turn off Wi-Fi** → open: list, guide and
   favorites come from the cache; a channel shows "Reconnecting…/Couldn't play" without crashing.
   (In Plan A the adb session drops with the Wi-Fi — reconnect afterwards to read logcat.)
7. Broken stream: error message + "Press OK to try again".
8. Stability: 30+ min of playback; memory with
   `adb shell dumpsys meminfo app.gatonet.tv | grep TOTAL` at the start and end (Plan A).
9. Screenshots (Plan A): `emu.sh shot gp520-<item>` (see the screenshot notes above).

## Afterwards

Record the result in `.claude/skills/gatonet-smoke-emulator/SMOKE_TESTS.md` (include the firmware build: `getprop ro.build.id`)
and update "Known limitations" in `CLAUDE.md`. If Plan A fails, record the exact error —
it is new information about the device. Never mark as validated what only the user sees/hears
(audio, projected image) without their confirmation.

## Release signing (public releases)
Public APKs (GitHub Releases) are signed with **our own release key**, never the debug key: whoever has a
copy of `~/.android/debug.keystore` (password `android`, the same everywhere) could sign a fake update, and
losing it means users can't update without uninstalling.

- Keystore: `~/.gatonet/gatonet-release.jks` (PKCS12, alias `gatonet`), outside the repo, with a backup off
  the Mac. Settings in `keystore.properties` (project root, gitignored):
  `storeFile=~/.gatonet/gatonet-release.jks` and `keyAlias=gatonet`.
- Password: **only** in the macOS Keychain (item `gatonet-keystore`), never in a file. Gradle reads it from
  `GATONET_KEYSTORE_PASSWORD`:
  ```bash
  export GATONET_KEYSTORE_PASSWORD="$(security find-generic-password -s gatonet-keystore -w)"
  ./gradlew :app:assembleRelease
  ```
- Without `keystore.properties` the release falls back to the debug key (Gradle warns): OK for sideload tests,
  never for a public release. With it but without the password, the release build fails (on purpose).
- Before publishing, check the certificate (must **not** say `CN=Android Debug`):
  `$ANDROID_HOME/build-tools/<ver>/apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk`
- Switching an installed debug-signed app to the release key requires uninstalling once (wipes favorites/cache).
- Claude never creates or types the keystore password: the user runs `keytool` and stores the password.
