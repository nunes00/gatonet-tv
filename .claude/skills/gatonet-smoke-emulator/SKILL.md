---
name: gatonet-smoke-emulator
description: Smoke test GatoNet TV on the Google TV emulator via adb — boot the headless AVD, install, navigate with remote keys, take screenshots, validate playback/fullscreen/zapping/EPG/favorites/Back and the persistence-across-runs scenario (first run → reopen). Use whenever it's "test on the emulator", "run the app", visually validating a change, reproducing a UI/focus/playback bug, checking persistence/cache/offline, or before saying a visible feature is done.
---

# Emulator smoke test (adb)

The **emulator window doesn't receive input** on this Mac (emulator 37 + macOS 26 bug, not the app's):
every interaction is via `adb shell input`, and verification is by **screenshots you open and
look at yourself** (Read the image). Don't declare a screen "ok" without having seen the screenshot.

Shortcuts in `scripts/emu.sh` (run from the project root). With the GP520 also connected to adb,
export `ANDROID_SERIAL=emulator-5554` first (applies to `emu.sh` and to `connectedDebugAndroidTest`):

```bash
S=.claude/skills/gatonet-smoke-emulator/scripts
$S/emu.sh boot && $S/emu.sh install && $S/emu.sh launch
$S/emu.sh key DPAD_DOWN DPAD_DOWN DPAD_CENTER     # navigate
$S/emu.sh shot fullscreen                          # → build/screenshots/fullscreen.png (gitignored)
$S/emu.sh crashes                                  # must be 0
```

Temporary screenshots (that must not go into the repo): `SHOTS=<scratchpad> $S/emu.sh shot x`.
Wait for the effect before the screenshot: the preview has an 800 ms debounce, a stream takes 2–5 s,
the playlist ~5 s and the EPG 5–15 s on first load.

**Language:** the app follows the device locale (English default, Portuguese translation) unless the
in-app choice overrides it (Settings → Language; on the first-run screen ▼ from Load reaches it). The
emulator can't change its system locale without root; use the in-app choice, or on API 33+
`adb shell cmd locale set-app-locales app.gatonet.tv --locales pt-BR` (only while the in-app choice is
*System language*; `--locales "''"` resets).

## Key map

| Action | Keys |
|---|---|
| Change channel (panel stays on the 3rd row) | `DPAD_UP` / `DPAD_DOWN` (also `CHANNEL_UP/DOWN`) |
| Previous/next programme on the focused channel | `DPAD_LEFT` / `DPAD_RIGHT` (the 2.5 h window follows) |
| Open channel fullscreen | `DPAD_CENTER` on the list |
| Favorite | `emu.sh longok` |
| Zap in fullscreen | `DPAD_UP` / `DPAD_DOWN` (also `CHANNEL_UP/DOWN`) |
| Show/hide info bar | `DPAD_CENTER` in fullscreen (hides by itself after 5 s) |
| Back | `BACK`: fullscreen → list (focus on the channel) → **search** (no keyboard) → clears filters → "Exit?" |
| Top bar | from search: `DPAD_RIGHT` → Category → Favorites → ⚙ Settings; `DPAD_DOWN` returns to the list |
| Search | `BACK` (goes to search) → `DPAD_CENTER` (opens the keyboard) → `text "glob"` → `ENTER` (goes to the list) |
| URL field | ↑/↓ enter and leave; when typing, the TV keyboard opens: `ENTER` = ✓ (moves focus forward) |

## Quick checklist (every visible delivery)

Follow `SMOKE_TESTS.md` (in this skill) (items 1–10). At least: the list loads with a counter, the preview plays,
OK opens fullscreen **without** a "LIVE" tag, zapping changes channel, Back returns focus to the
watched channel, Back on the bar opens the dialog with focus on **Cancel**, `crashes` = 0.
Reference channels that usually play: **001 1001 Noites**, **002 +MaisUm**, 094 GloboNews,
007 AgroCanal (HTTP/cleartext).

## Scenario: persistence across runs

1. `emu.sh reset && emu.sh launch` → **"Add sources"** screen with M3U and EPG filled in.
2. (Optional) Change the EPG: `key DPAD_UP`, `clear`, `text "http://10.0.2.2:8765/epg.xml"`, `key ENTER`.
3. `key DPAD_CENTER` on **Load** → wait ~15 s → `shot` (list + guide).
4. `emu.sh files` → `channels.json`, `epg.json`, `datastore/settings.preferences_pb` must exist.
5. Favorite a channel, then `emu.sh launch` (force-stop + reopen) → list, guide, star and
   URLs in Settings come back from disk; `TotalTime` ≈ 1.4 s.
6. Source down (stop the EPG server) → reopen → the cached guide stays and
   `epg.json` keeps its date (validate-then-swap).

**Real EPG sources** and coverage: `EPG_SOURCES.md` (in this skill) (re-evaluate with `scripts/epg_coverage.py`).
**Controlled test EPG:** generate a local guide with the playlist's real
`tvg-id`s and serve it to the emulator (the host is `10.0.2.2`):

```bash
curl -s https://iptv-org.github.io/iptv/countries/br.m3u -o <tmp>/br.m3u
python3 -I $S/mkepg.py <tmp>/br.m3u <tmp>/srv/epg.xml
cd <tmp>/srv && python3 -I -m http.server 8765 --bind 127.0.0.1   # in the background
```

## Known emulator limits (not app bugs)

- **Real offline can't be simulated:** airplane mode, `svc wifi/data disable` and
  `cmd connectivity set-package-networking-enabled false` do **not** cut the AVD's network
  (the stream keeps playing). Prove cache usage by taking the *source* down (step 6) and leave
  "100% offline" to the GP520 (skill **gatonet-deploy-gp520**).
- **No audio** (`-no-audio`); audible volume only on the device.
- **The emulator clock stops when the Mac sleeps** → "empty" EPG ("—") because the device's "now"
  is in the past. Compare `adb shell date` with `date -u`; if they differ,
  `adb emu kill` and `emu.sh boot` (boot syncs with the host; the app's data is kept).
- `connectedDebugAndroidTest` **uninstalls the app** → redo step 1 after UI tests.
- Channels with dead streams to test error messages: look for 4xx/000 with `curl -m 6` on the URLs
  in `channels.json` (on 2026-11-21: Canal Rural 404, Band 403).
- An OK right after a cold start can land while the list is still being swapped; if fullscreen
  doesn't open, repeat OK before concluding there's a bug.

## Reporting

State what was verified **with evidence** (screenshot looked at, crash count, files
listed) and what could **not** be verified and why. A problem found along the way
(e.g. focus trapped in a field) is a valuable finding: report it, and fix it if it's in scope.
