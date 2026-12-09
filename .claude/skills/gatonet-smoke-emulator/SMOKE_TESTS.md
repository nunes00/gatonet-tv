# Smoke tests — quick manual validation

Verification script for every delivery (emulator or GP520). The reference playlist is the
public iptv-org BR list (`https://iptv-org.github.io/iptv/countries/br.m3u`). Remember that
many channels of the public list are offline; use the **reference channels** below.

UI labels are quoted in English (the default locale). On a `pt-BR` device the same checks apply
with the Portuguese strings from `res/values-pt/strings.xml`.

## Reference channels (should play)
| # | Channel | Note |
|---|---|---|
| 094 | **GloboNews (1080p)** | main playback reference; News |
| 007 | AgroCanal (720p) | **HTTP (cleartext)** stream — validates the cleartext permission |

> Channels tagged `[Not 24/7]` (e.g. 006 AgroBrasil) may be offline — a black preview is expected.

## Checklist
1. **Add playlist** — the first run shows "Add sources"; paste/confirm the URL → it loads.
2. **Guide loads** — the ruler shows "N channels" (e.g. 399); each row with number, logo, name and a
   2.5 h timeline; channels without EPG stay in the list with an empty track (no box, no text, so rows with a schedule stand out);
   focused, their panel shows one centred notice ("Schedule not available" + how it gets filled).
3. **Logos** — thumbnails appear when the channel has a `tvg-logo` (e.g. GloboNews, Gloob).
4. **Search** — typing "glob" filters to GloboNews/Globoplay/Rede Globo live.
5. **Preview** — focusing an on-air channel plays the video in the floating preview (bottom-right corner).
6. **Fullscreen** — OK on the channel opens it fullscreen and playing; ▲▼ change channel; the info
   bar hides after 5 s; **Back** returns to the list **with focus on the watched channel**.
7. **Volume** — the volume keys open the media volume control (STREAM_MUSIC).
8. **Focus navigation** — ▲▼ change channel and the focused channel's panel stays fixed on the 3rd row (the list scrolls);
   ◀▶ walk through programmes (the window follows); ▲ on the 1st channel → search; ▼ from the bar → list.
9. **URL fields** — ▲▼ leave the field (focus isn't trapped); the keyboard's ✓ goes to the next control.
10. **Exit** — Back on the list goes to **search** (keyboard doesn't open; OK opens it); Back on the bar clears
    search/filters and, with no filters, opens "Exit GatoNet TV?" (focus on **Cancel**); "Exit" closes the app.
11. **EPG in the list** — "now" advances by itself; the panel shows the status (On air now / Starting later /
    Already aired), progress, "N min left / starts in N min" and the description; OK opens the channel fullscreen.
    A channel returning 404 (e.g. 046 Canal Rural on 2026-11-21) → "Channel unavailable…" within seconds.
12. **Favorites/Category** — long OK adds the star; the Favorites button filters and shows the "Hold OK…" hint;
    Category opens the dialog with counts and filters; ⚙ (icon only) opens Settings, Back returns.
13. **Language** — with *System language*, a `pt` device shows Portuguese and any other locale English.
    Settings (or the first-run screen) → Language → *Português*: the screen reloads in Portuguese, stays so after
    reopening the app, even with the system in English (validated on the API 36 emulator on 2026-12-02).

> Full smoke of concept F (guide without sidebar) done on the API 36 emulator on 2026-11-22: items 1–6,
> 8, 10–12 and persistence OK, 0 crashes. Not redone: 7 (volume, no audio on the emulator), 9 (URL
> form unchanged) and the 4xx channel (player unchanged).

## Real GP520 — physical checklist (2026-11-21, via network ADB)
Device: BenQGP01 / khandala, Android 11, build `RTMA.250416.017`, patch 2025-05-01, ~1.7 GB RAM.
Connection: `adb connect <IP>:5555` + accept "Allow USB debugging?" → `device`.

| # | Item | Result |
|---|---|---|
| 1 | Install / open | ✅ install 5 s; first launch 6.5–7.7 s (dexopt); resuming keeps state |
| 1 | Launcher icon | ✅ registered `LEANBACK_LAUNCHER`; ⏳ check visually in the Apps tab |
| — | First run | ✅ 399 channels + tv-guia-br guide (5.4 MB) in ~10 s |
| 2 | Remote / focus | ✅ list, Back restoring focus, search with the Google TV keyboard (✓ moves on) |
| 3 | Streams | ✅ 094 GloboNews 1080p, 335 TV Globo Brasília 1080p, 095 via zapping; ❌ 007 AgroCanal 404 (source) |
| 3 | Decoding | ✅ hardware `OMX.MS.AVC.Decoder` + audio `c2.android.aac.decoder` |
| 4 | Audio / volume | ✅ confirmed by the user |
| 5 | EPG | ✅ "Now ·", now/next with progress, grid in the device's time zone (WET) |
| 7 | Broken stream | ✅ "Channel unavailable…" + "Press OK…" within seconds (007) |
| 8 | 30-min stability (Globo Brasília 1080p) | ✅ PSS 163→150 MB, ~550 MB free on the device, 0 errors/crashes/ANRs, continuous frames |
| — | Screensaver | ❌→✅ kicked in after 10 min (bug); fixed with `KeepScreenOn`; 30 min without screensaver |
| — | Freeze during a break | ❌→✅ Globo Brasília froze during a commercial with an endless "Loading…" (ExoPlayer in BUFFERING with no error, data arriving); fixed with a 15 s watchdog → reconnects to live |
| 6 | Real offline (Wi-Fi off) | ⏳ pending |

Notes: a fullscreen screenshot may come out black (video on a hardware overlay plane) — use
`logcat | grep MI_DISP_Flip` and visual confirmation. `screencap` must write to `/data/local/tmp`.

## Scenario: persistence across runs (validated on 2026-11-20, API 36 emulator)
1. `adb shell pm clear app.gatonet.tv` → open: **"Add sources"** screen (M3U and EPG filled in).
2. Adjust the EPG URL, ✓ on the keyboard, **Load** → 398 channels + guide. Written to `files/`:
   `channels.json`, `epg.json` and `datastore/settings.preferences_pb` (URLs + favorites).
3. Favorite a channel (long OK) → `force-stop` → reopen: list, guide, star and URLs (in
   Settings) come back from disk; app ready in ~1.4 s, before any network.
4. Navigate, open fullscreen, zap, Back: focus on the right channel; no crash.
5. EPG source down → reopen: the cached guide stays on screen (`epg.json` intact).
6. No cache + broken EPG URL (e.g. `http://10.0.2.2:1/epg.xml`) → a notice under the top bar:
   "Couldn't load the guide (…). Check the EPG URL in Settings."; restore the URL and Save → the
   notice goes away and the programmes show up (validated on 2026-12-02).
- Test limitation: airplane mode / per-app network blocking **don't cut the emulator's network**;
  "100% offline" can only be confirmed on the GP520 (turn Wi-Fi off).
- Tip: for a test EPG, serve a local XMLTV (`python3 -m http.server`) and use
  `http://10.0.2.2:<port>/epg.xml` on the emulator.

## GP520 — guide navigation smoothness (2026-11-22)
Measured with `framestats` (method in the gatonet-deploy-gp520 skill), 10× ▼ without the user on the remote.

| Build | UI work per key |
|---|---|
| Debug, original guide F | ~150 ms (recomposition ~45 + layout/draw ~100) |
| Compiled release, original guide F | ~60–95 ms |
| Compiled release + Canvas timeline + fixed panel | ~55–65 ms (worst ~75–100 ms) |

The biggest gain came from the **release** build (always install it on the projector). Canvas + fixed panel
cut recomposition by ~25–35%. To go further: a system trace (Perfetto) to find the rest.

## GP520 — R8 release vs unshrunk release (2026-12-09, build RTMA.250416.017)
A/B interleaved (B, A, B, A), both release + `speed-profile`, same key and data; 382 channels from cache.
Cold start = `am start -W` TotalTime after force-stop (3 per round); PSS from `dumpsys meminfo`;
guide = gfxinfo over 10× ▼ (0.3 s apart); fullscreen = 8 zaps (2.5 s apart).

| Metric | No R8 (db6b0b9) | R8 (80b0555) |
|---|---|---|
| APK | 11 MB | 2.7 MB |
| Cold start (ms) | 1276–1941 (typ. ~1280) | 793–945 (typ. ~800) |
| PSS after the run | 152 / 167 MB | 137 / 128 MB |
| Guide: janky frames · p99 | 207, 170 · 101, 109 ms | 168, 137 · 65, 46 ms |
| Fullscreen zapping: janky frames | 114, 225 | 126, 254 |

R8 opens ~35% faster, uses ~15% less memory and cuts the guide's worst frames; fullscreen zapping is
unchanged (dominated by stream tuning and the loading ring, see the deploy skill). No crashes.

## Notes
- **Cleartext required:** several IPTV streams are HTTP. `android:usesCleartextTraffic="true"`
  in the manifest is needed (without it, GloboNews/AgroCanal fail with
  "Cleartext HTTP traffic not permitted").
- **Emulator:** software decoder + `-no-audio` (headless) → video plays, audio doesn't;
  audible audio/volume testing only on the **GP520**.
- **EPG:** default = tv-guia-br (175 of 399 channels). Source comparison in `EPG_SOURCES.md` (next to this file).
- **Instrumented tests** (`connectedDebugAndroidTest`) uninstall the app: redo step 1.
