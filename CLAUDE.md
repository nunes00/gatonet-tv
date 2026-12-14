# CLAUDE.md — GatoNet TV (IPTV player for Android TV)

Guide for Claude Code working on this project. Read it before changing code.

## What it is
A **native IPTV player for Android TV / Google TV**, remote-first, **local-first**
(no backend, no account, no ads). Inspired by TiviMate's UX, but with its own implementation
and visual identity. Validation target: **BenQ GP520 (Google TV)**.
**Languages:** English (default) and Portuguese (`pt`); the UI follows the device language (see *Internationalization*).

- `applicationId` / `namespace`: `app.gatonet.tv` (was `app.iptvplayer.tv` until 2026-12-02: a different app for Android,
  so an install of the old id keeps its own data and must be uninstalled by hand)
- It **only** talks to the URLs the user provides: M3U playlist, XMLTV guide and the streams.

## Stack (pinned versions — verified, don't upgrade blindly)
- Kotlin **2.2.21**, AGP **9.5.0** (built-in Kotlin), Gradle wrapper **9.9.1**, JDK 17 target
- Jetpack **Compose for TV** (`androidx.tv:tv-material` 1.1.0) + Compose BOM 2025.10.01
- **Media3/ExoPlayer 1.11.0** (HLS/DASH) · **OkHttp 4.12** · **Coil 3.0.4** (logos)
- **DataStore** 1.1.7 (URLs + favorites) · list/EPG persisted as **JSON files** (see below)
- `compileSdk`/`targetSdk` **36**, `minSdk` **23** · `usesCleartextTraffic=true` (HTTP streams)

## Build, install and run
```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
export ANDROID_HOME=/opt/homebrew/share/android-commandlinetools
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"

./gradlew :app:assembleDebug            # APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease          # for the GP520 (~2× smoother); R8 minify + resource shrinking (~2.7 MB vs 11 MB unshrunk); release key if keystore.properties exists, else debug key
./gradlew :core:test :app:testDebugUnitTest   # unit tests (JVM): shared core + app
./gradlew :desktop:run                         # desktop app (system VLC 3, or the embedded one once prepared)
desktop/vlc/prepare_vlc.sh macos-arm64 /Applications/VLC.app && ./gradlew :desktop:packageDmg   # local DMG, libVLC embedded
./gradlew :ui:desktopTest :desktop:test        # desktop tests (JVM, headless: mouse input, guide geometry, VLC errors, data dirs)

# Emulator (AVDs already created: tv_gtv_api36, tv_gtv_api34)
emulator -avd tv_gtv_api36 -no-window -gpu swiftshader_indirect -no-snapshot   # headless, for adb
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n app.gatonet.tv/.MainActivity
```
Navigation via adb: `adb shell input keyevent KEYCODE_DPAD_UP/DOWN/LEFT/RIGHT/CENTER`;
favorite = `adb shell input keyevent --longpress KEYCODE_DPAD_CENTER`.

### ⚠️ Known environment bug — emulator window gets no input
On macOS 26 + emulator 37.2.13 the **emulator window receives no clicks/keys**
(`no target window` in the log), on **any** API (not an app bug). Only these work:
- **adb input** (injects at the system level) — used for automation/validation here;
- **scrcpy** (`brew install scrcpy`) with the headless emulator — drives it via adb, bypassing the window;
- a real device (**GP520**) via ADB sideload.
Validation screenshots/videos are produced via adb (`screencap`, `screenrecord`).

## Architecture (four modules, package boundaries)
- **`:core`** (`core/src/main/kotlin/app/gatonet/tv/core/`) — plain **Kotlin/JVM** library, no `android.*`: the code
  shared with the planned desktop app (every target is a JVM, so no KMP needed; becomes KMP only if iOS comes).
  Platform pieces are injected: the XML pull parser, the settings `DataStore`, the cache `File`s. `org.json` and
  `kxml2` are `compileOnly` (Android ships them in the platform; bundling them would duplicate platform classes).
- **`:ui`** (`ui/src/`) — **Compose Multiplatform** library (Android + desktop JVM) with **every screen**, the
  ViewModel, the theme and the UI strings. `commonMain` is the shared code; `androidMain` implements the platform
  pieces with exactly what the TV used before (tv-material3, `BackHandler`, AVD ring, Android vector drawables), so
  the TV look and performance stay as they are; `desktopMain` has its own (Compose `Canvas` ring, `DesktopBack`, mouse input, Compose Resources drawables).
  Screens never import `androidx.tv.material3` (the app doesn't even depend on it). Compose Multiplatform 1.9.3 on
  Android is plain androidx.compose (the app resolves 1.10.3; lifecycle, icons and Coil resolve to the same androidx
  artifacts as before).
- **`:app`** (`app/src/main/java/app/gatonet/tv/`) — Android TV host: player (ExoPlayer), DI, `LanguagePreference`.
- **`:desktop`** (`desktop/src/main/kotlin/app/gatonet/tv/desktop/`) — Compose Desktop host (Windows, Linux, macOS):
  the same TV screens + mouse. `Main.kt` (window 1280×720, Escape/mouse back button = Back via `DesktopBack`, F11
  fullscreen), `TitleBar` (title bar in the app's dark colour: macOS transparent title bar with the app drawn under it and
  a 28dp draggable band for the traffic lights; Windows DWM dark mode + caption colour; Linux follows the system theme), `DesktopContainer` (manual DI like `AppContainer`, data in `DataDirs`: `~/Library/Application Support/GatoNet TV`,
  `%APPDATA%\GatoNet TV`, `$XDG_DATA_HOME/gatonet-tv`), `LanguageFile` (in-app language), `DesktopScreenAwake`
  (`caffeinate` / `SetThreadExecutionState` / `xdg-screensaver`), `player/VlcPlaybackEngine` (vlcj 4 + libVLC 3:
  callback surface → Skia bitmap in a Compose `Canvas`; the error reason comes from libVLC's error log via the pure
  `VlcErrors`: HTTP 4xx → `UNAVAILABLE`, no decoder → `UNSUPPORTED`, unreadable data → `SOURCE`, retried), `player/HlsFallback`
  (libVLC 3 doesn't skip a broken HLS variant like ExoPlayer: after an unreadable stream it probes one segment per
  variant and the retry plays a working variant's playlist directly), stale callbacks of the previous channel
  dropped by `generation`, and `player/DesktopPlayer` (the
  `VideoPlayer` on the desktop, over the shared `PlaybackSession`). `player/BundledVlc` points vlcj at the libVLC the
  installers embed (in the app's resources under `vlc/`, registered as a vlcj discovery provider in `META-INF/services`;
  without it, an installed VLC is used); `player/VlcCheck` = `GatoNet TV --check-vlc` (loads it headless, exit code).
- **Installers** (step 5): MSI (Windows x64), DMG (macOS Apple Silicon and Intel, one each), AppImage (Linux x64),
  each built on its own OS by `.github/workflows/release.yml` (tag `v*` → attached to the GitHub Release; PRs touching
  the desktop and manual runs → artifacts only). `desktop/vlc/prepare_vlc.sh <target>` puts libVLC into
  `desktop/build/vlc-resources/<target>/vlc` (Compose's `appResourcesRootDir`): VideoLAN's official 3.0.24 checked against
  its `.sha256` on Windows/macOS, Ubuntu 22.04's packages (3.0.16, listed in `vlc-licenses/packages.txt`) + their
  libraries (rpath via patchelf) on Linux; VLC's own GUI
  plugins are dropped. Licence texts and the source offer ship in `vlc-licenses/` (`desktop/vlc/licenses/`).
  Icons: `desktop/icons/` (generated from the brand by `make_icons.py`, run by `sync_brand.sh`; the Mac one is the bare
  cat, because macOS 26 puts any icon not made in Icon Composer on a light plate, where a dark tile shrinks). Installer version =
  `gatonet.version` with MAJOR + 1 (jpackage needs MAJOR ≥ 1 on macOS; the Windows `upgradeUuid` is fixed forever).
  Not signed (no Apple Developer account, no Windows certificate): Gatekeeper and SmartScreen warn on first open
  (`RUNNING.md`). The APK is not built there: its release key lives only on the maintainer's Mac.

`:ui` files (`ui/src/commonMain/kotlin/app/gatonet/tv/ui/`, packages unchanged from when they lived in `:app`):
- `MainScreen.kt` — host only: state (filters, focused channel, time cursor) + guide/Settings/fullscreen routing;
  receives the `MainViewModel` and the `VideoPlayer` from the platform host
- `MainViewModel.kt` — receives dependencies through the constructor (the app builds its factory); UI state
- `guide/` — **main screen (concept F, no sidebar)**: `GuideScreen` (assembles everything), `GuideToolbar`
  (search, Category, Favorites, icon-only Settings button, clock), `GuideList` (single list with a
  2.5 h timeline per channel + the focused channel's panel as a fixed layer on the 3rd row),
  `TimelineCanvas` (each timeline row drawn in a single node), `FloatingPreview` (PiP), `GuideNoticeBar` (EPG notice)
- `components/` — `Controls` (button, `TvTextField`, logo, badge, divider), `Brand` (cat/wordmark/signature/brand message),
  `UiLocale` (UI locale + `rememberDateFormat`), `Platform.kt` (**expect/actual**: `PlatformBackHandler`, `KeepScreenOn`,
  UI locale, `brandPainter`, `LoadingRing`, `Modifier.mouseInput` / `onMousePress` — no-ops on Android, so the TV pays nothing;
  `LocalAppVersion` provided by the host) · `categories/` (dialog picker) ·
  `settings/SourcesForm.kt`
- `player/` — `VideoPlayer` (interface the screens drive: status, play/retry/stop, `Surface`), `FullscreenPlayer`,
  `PlaybackStatusOverlay`
- `shared/theme/Theme.kt` — graphite theme: `GatoNetTheme`, `GatoNetTheme.colors` (accent `#2176E0`), `GatoNetColors`;
  `shared/components/Text.kt` — the `Text`/`Icon` facade (tv-material3 on Android, foundation on the desktop)
- `ui/src/androidMain/res/` — the screen drawables (`brand_*`, generated) and the loading ring AVD (`loading_ring*`)

`:app` files:
- `GatoNetApp.kt` — Application; owns the `AppContainer`; Coil uses the shared OkHttp
- `AppContainer.kt` — **manual DI** (app singletons): OkHttp, settings, repositories; wires `:core` to Android
  (`filesDir`, the `settings` preferences DataStore, `Xml::newPullParser`)
- `MainActivity.kt` — Compose host: builds the `MainViewModel` (factory) and the player, provides the app version,
  applies the in-app language; `volumeControlStream = STREAM_MUSIC`
- `ui/player/Playback.kt` — `ExoPlaybackEngine` + `Media3Errors` → `PlaybackEngine`; `PlayerController` (the
  `VideoPlayer` on Android: thin wrapper over the shared `PlaybackSession`) + `PlayerSurface` (Media3 `PlayerView`)
`:core` packages:
- `core/model/` — models + `ChannelQueries` (filters, favorites, categories, search — pure/testable)
- `core/player/` — `PlaybackState.kt` (statuses, events, `RetryPolicy`, pure `PlaybackReducer`, `keepsCurrentStream`) and
  `PlaybackSession.kt` (`PlaybackEngine` interface + the session: backoff, stall watchdog, keep-the-stream; the desktop
  app will plug a libVLC engine into it). Engines map their own errors to `FailureReason` (Media3: `Media3Errors`).
- `core/playlist/M3uParser.kt` · `core/epg/XmltvParser.kt` (injectable pull parser) · `core/epg/EpgLayout.kt` ·
  `core/epg/GuideTimeline.kt` (2.5 h window, cursor, ◀/▶ between programmes — pure) · `core/epg/GuideNotice.kt` (when to show the EPG notice — pure)
- `core/network/` — `TextFetcher` (interface) + `PlaylistDownloader`, `EpgDownloader` (gunzip)
- `core/data/` — `ChannelStore`/`EpgStore` (JSON cache, atomic write, reads off the main thread),
  `PlaylistRepository`/`EpgRepository` (validate-then-swap refresh → `RefreshResult`)
- `core/datastore/SettingsRepository.kt` — DataStore: M3U URL, EPG URL, favorites (receives the `DataStore`)

Rules: UI text **always** in the `:ui` string resources (every locale); new logic goes into `:core` (pure, testable, never `android.*`)
and not into composables; heavy parsing runs on `Dispatchers.Default`, I/O on `Dispatchers.IO`.

### Data flow
The list and the EPG come from the **file cache** (`files/channels.json`, `files/epg.json`) → the UI
opens **instantly and offline**. In parallel, a refresh downloads M3U/XMLTV, parses them and
rewrites the cache (validate-then-swap: it only writes if the parse isn't empty).

## Internationalization
- UI strings are **Compose Resources** in `:ui`: `ui/src/commonMain/composeResources/values/strings.xml` = **English
  (default)**; `values-pt/strings.xml` = Portuguese (Brazilian wording, also served to `pt-PT` and any other `pt`
  locale). Any other device language gets English. Code reads them with `stringResource(Res.string.x)`
  (`org.jetbrains.compose.resources`, `Res` in `app.gatonet.tv.ui.shared.resources`, public). The app's own
  `res/values*/strings.xml` keep only `app_name` (launcher label, and `pt` in the generated locale config).
- Write apostrophes plainly (`Couldn't`): Compose Resources don't unescape `\'`, it would show on screen.
- **Every new string goes into all locales in the same change.** `translatable="false"` only for
  non-text tokens (`url_placeholder`, `epg_empty_cell`, `app_name_short`); they live only in `values/`.
- Dates/times use the device locale: `UiLocale` / `rememberDateFormat(pattern)` in `ui/components/UiLocale.kt`
  (never hard-code a `Locale`). Parsing formats (XMLTV) stay on `Locale.US`.
- **In-app language** (Settings and the first-run screen): *System language* / *English* / *Português*. Needed because
  the GP520 runs Android 11 (no per-app language) with its system in English. Pure model `core/model/AppLanguage`;
  stored in SharedPreferences (`core/datastore/LanguagePreference` in `:app`, read synchronously) and applied in
  `MainActivity.attachBaseContext` (wraps the context with the chosen locale **and** sets `Locale.setDefault`, which Compose Resources follows —
  without it the strings ignore the in-app choice); changing it calls `recreate()`
  (screen state is `rememberSaveable`, the ViewModel survives). *System language* = no override.
- `androidResources.generateLocaleConfig = true` + `res/resources.properties` (`unqualifiedResLocale=en-US`)
  → the system's per-app language picker on Android 13+ (honored when the in-app choice is *System language*).
  Adding a language = a new `composeResources/values-<lang>/strings.xml` + `res/values-<lang>/strings.xml` (app_name)
  + an `AppLanguage` entry.
- The brand name **GatoNet TV** is not translated. Microcopy keeps the tone (wry, short), not the literal words.
- Tests: UI tests resolve strings with `str(Res.string.x)` (never hard-coded copy), so they pass in any locale.
  Test **data** (channel/programme names) may stay in Portuguese — it mirrors the real Brazilian playlist.
- To check the Portuguese UI on the emulator: Settings → Language → *Português* (the emulator image has no root to change the system locale).

## Implemented features
- Add/edit **M3U and EPG URLs** in Settings (defaults: iptv-org BR + tv-guia-br)
- **Main guide without sidebar (concept F, 2026-11-22)**: top bar (search, Category in a dialog,
  Favorites as a filter, icon-only Settings) + **single list** of all channels, each with its own
  2.5 h timeline; channels without EPG stay in the list with an empty track (no box, no text, so rows with a schedule stand out);
  focused, their panel shows one centred notice ("Schedule not available" + how it gets filled).
  The focused channel opens a **fixed panel on the 3rd row** (the list scrolls under it): selected programme,
  status, progress, description; a 4dp accent stripe (same blue as the now-line) on its left edge marks it,
  dimmed while focus is in the top bar, and its number sits in an accent badge (like the ruler's "now" badge). Floating preview (PiP 224×126dp) in the bottom-right corner.
  Keys: ▲▼/CH± channel (by time) · ◀▶ programmes (window follows; −6h…+7 days) · OK fullscreen ·
  long OK favorite · a new filter (search, category, favorites, Back clearing them) puts the guide back on "now" · ▲ on the 1st channel → search · **Back** on the list → search (without opening the keyboard);
  on the bar → clears filters, then "Exit?". Focus is virtual (one focusable node = the list).
- 399 channels, logos (Coil), **quick search** (numbers kept), counter
- **Playback** with Media3: preview of the focused channel, **fullscreen** on OK, **Back**, volume
- **Robust player**: loading/buffering/reconnecting/error states (`PlaybackReducer`, pure; timers in `PlaybackSession`),
  automatic reconnection with 1s/2s/4s backoff, OK retries after a failure;
  **stall watchdog**: 15 s loading/buffering without progress → reconnects to live
  (found on the GP520: the stream froze during a commercial break without ExoPlayer reporting an error)
- **Fullscreen**: ▲▼ (and CH+/CH−) change channel within the current list (wrapping), info bar
  (number, logo, name, now/next with progress, clock) that hides after 5 s; no "LIVE" tag
- **No reload on OK/Back**: OK on the channel already in the preview (and Back to it) keeps the stream;
  the single shared ExoPlayer only moves to the other `PlayerView` (pure rule `keepsCurrentStream` in
  `core/player/PlaybackState.kt`: same channel while playing/loading/reconnecting → keep; another channel, stopped or failed → restart)
- **Real EPG** (XMLTV) inside the list itself (replaces the old Guide screen): "now" advances
  by itself; programme details in the focused channel's panel.
- **Guide (EPG) notice** under the top bar (`GuideNoticeBar`, pure rule `core/epg/GuideNotice.of`): loading,
  failed (with the reason, e.g. broken URL), empty guide, or no channel matched — shown **only** while no channel
  in the playlist has a schedule (a search or filter never triggers it); disappears once the guide loads.
- **Loading = spinning cat**: while loading/buffering the video shows the brand cat inside a spinning accent ring
  (no text; "Loading…" is its content description), transparent between them; reconnecting shows the same
  spinner with "Reconnecting (n/3)…" under it. Errors keep the text box (nothing is loading). The ring is a native
  AnimatedVectorDrawable (`ui/src/androidMain/res/drawable/loading_ring*.xml`, spins on the RenderThread, 60 fps). On the GP520 any animation over
  the video costs ~16 ms per frame whatever thread drives it, so it renders many more frames while loading; chosen anyway
  because hands-on zapping showed no perceptible lag and it looked the smoothest (numbers in the `gatonet-deploy-gp520` skill).
- **Visible playback errors**: "Reconnecting (n/3)…" during retries; a server that
  refuses (HTTP 4xx) → "Channel unavailable" within seconds, without pointless retries.
- The player **stops** when the preview isn't visible (Settings).
- **The screen doesn't go to sleep** while there's active video (FLAG_KEEP_SCREEN_ON via `KeepScreenOn`,
  pure rule `PlaybackStatus.keepsScreenOn`); stopped or in error, the screensaver applies again.
  Found on the real GP520 (screensaver after 10 min without touching the remote).
- **Favorites**: long OK favorites (star); the Favorites button filters (combines with category and search);
  the "Hold OK…" hint only with the filter on; persisted in DataStore
- **Categories**: dialog by `group-title` (with counts, alphabetical — case/accent-insensitive); filters the list
- **Offline cache** of channels and EPG
- **Back**: fullscreen → list with focus on the watched channel; Settings → guide; "Exit?" dialog
  with focus on Cancel. URL fields don't trap the D-pad; the keyboard's ✓ moves on.
- **Internationalized UI**: English + Portuguese, following the device language or the in-app choice (see above).

## Data and EPG matching
- Default playlist: `https://iptv-org.github.io/iptv/countries/br.m3u` (no embedded EPG)
- Default EPG: **tv-guia-br** `https://marcelinollima.github.io/tv-guia-br/guia.xml.gz`
  (matches **175 of 399**, generated daily with the iptv-org grabber). It used to be xmltv.live
  (69 of 399, temporary 403 on 11/20). Comparison in `.claude/skills/gatonet-smoke-emulator/EPG_SOURCES.md`.
- Anyone who had already saved an EPG URL keeps it (the default only applies to those who never saved one).
- Matching by **normalized tvg-id**: strips iptv-org's `@feed` suffix on both sides —
  playlist (`1001Noites.br@SD`) and guide (`AELatinAmerica.us@Brazil`). See `EpgIndex.normalize()`.
- epg.pw does **not** work (numeric IDs, they don't match). Details in `.claude/skills/gatonet-smoke-emulator/SMOKE_TESTS.md`.
- The default sources are Brazilian; for other countries the user points Settings to another M3U/XMLTV.

## Important decisions / constraints
- **No Room (for now):** KSP isn't compatible with AGP 9.5's built-in Kotlin, and the classic Kotlin
  plugin breaks with the AGP 9 API. We use a **JSON file cache** (same benefit).
  Migrate to Room when the toolchain unblocks (KSP for AGP 9, or Kotlin 2.3+ with KSP).
- **Three modules** (`:core` shared logic, `:ui` shared Compose, `:app` Android) with package boundaries; a `feature` doesn't depend on another `feature`.
- Never log full stream URLs/credentials.
- **Release signing:** public APKs use our own key (`keystore.properties`, gitignored, + `GATONET_KEYSTORE_PASSWORD`
  from the macOS Keychain); without it the release falls back to the debug key. Details in the `gatonet-deploy-gp520` skill.

## Tests
- Unit (JVM): M3U and XMLTV parsers (kxml2), `EpgIndex`, `EpgLayout`, `ChannelQueries`
  (favorites/categories/search), EPG gunzip, file caches and the **refresh suite**
  (`RepositoriesTest`: success, HTTP, timeout, empty, garbage → keeps the previous one), `PlaybackReducerTest` (20), `PlaybackSessionTest` (7, virtual time),
  zapping/guide in `ChannelQueriesTest` and `GuideTimelineTest`, `AppLanguageTest`, `GuideNoticeTest`, `KeepsCurrentStreamTest`, `Media3ErrorsTest`: **116 in total** — 114 in `:core`
  (`core/src/test/kotlin`, run with `:core:test`) and 2 in `:app` (`Media3ErrorsTest`, `:app:testDebugUnitTest`).
  `org.json` and `kxml2` are `testImplementation` of `:core`.
- Desktop (JVM, headless, 26): `:ui:desktopTest` (`MouseInputTest` with real pointer events, `GuideRowAtTest`,
  `SearchFieldMouseTest`, `PreviewDoubleClickTest`) and
  `:desktop:test` (`DataDirsTest`, `VlcErrorsTest`, `HlsPlaylistTest`).
- **CI** (`.github/workflows/ci.yml`, push to `main` and PRs): Android unit tests + debug APK on Linux; desktop tests +
  jar on Linux x64, Windows x64, macOS arm64 and macOS Intel.
- Instrumented (Compose UI, 20 — includes `GuideListTest`, `BrandTest`, `LanguagePickerTest` and `GuideNoticeBarTest`): `./gradlew :app:connectedDebugAndroidTest` with the emulator up.
  ⚠️ Uninstalls the app at the end → **wipes the cache and favorites** on the emulator — and on **any** connected device:
  run `adb disconnect <TV_IP>:5555` first if the GP520 is on ADB. Focus tests need
  `setInTouchMode(false)` (TV is key-driven; in touch mode `clickable` doesn't get focus).
- Smoke/manual: `.claude/skills/gatonet-smoke-emulator/SMOKE_TESTS.md` (reference channels: 094 GloboNews, 007 AgroCanal HTTP).
- UI validation: via adb + screenshots (the emulator window bug prevents direct clicks).

## Known limitations / next steps
- A visible "hold OK to favorite" hint (today it's discoverable only with the filter on).
- No audio/subtitle/aspect-ratio menu and no "last channel".
- Guide F: minimizing the preview (PiP) doesn't exist yet; fullscreen zapping follows the filtered list (with
  an active search, zapping stays within the results).
- Recording, reminders, catch-up, multiview, parental control: not implemented.
- **Real GP520 validated on 2026-11-21** (network ADB, hardware decoding, audio, 30 min
  stable ~150 MB); only the **offline test with Wi-Fi off** is pending. See `.claude/skills/gatonet-smoke-emulator/SMOKE_TESTS.md`.
- **Desktop app (`:desktop`, 2026-12-14)**: runs on the M1 with the TV screens, real EPG, logos, libVLC playback
  (preview + fullscreen, zapping, Back keeps the stream), screen kept awake during video, typed playback errors.
  Mouse: click a row = select it, click the selected row = watch (so a double click watches), right click = favorite,
  wheel = ▲/▼, double click on the preview video = fullscreen; in fullscreen click = OK, double click = Back, wheel = zap; the mouse's back button = Back.
  Installers with libVLC embedded (step 5): the arm64 DMG checked by hand on the M1 (embedded libVLC and plugins
  loaded, nothing from /Applications/VLC.app; ~105 MB); Windows, Intel and Linux checked by the release workflow
  (`--check-vlc` on the packaged app), not run by hand. Not yet: phone UI (optional step 6). Spike numbers (vlcj callback surface,
  1080p30 without drops, ~45% of one core on Apple Silicon) on the branch `spike/desktop-player` (not merged on purpose).
- Android phone, other projectors, iOS: not started.

## Project skills (`.claude/skills/`)
- `gatonet-code` — architecture, rules and pitfalls (focus/D-pad, threads, validate-then-swap, i18n)
- `gatonet-unit-tests` — JVM tests + `scripts/test_summary.py` (summarizes unit and UI)
- `gatonet-ui-tests` — Compose UI tests on the emulator (touch mode, focus, wipes app data)
- `gatonet-smoke-emulator` — smoke via adb: `scripts/emu.sh` (boot/install/key/shot/files) and
  `scripts/mkepg.py` (test XMLTV served at `10.0.2.2`)
- `gatonet-deploy-gp520` — GP520: network ADB (5555, community report; BenQ doesn't document it),
  USB-stick / Downloader alternatives, and the physical checklist
- `gatonet-branding` — GatoNet TV brand: generate/change icon, banner, logo, mascot (`branding/build_brand.py`),
  sync with the app (`scripts/sync_brand.sh`) and use `Brand.kt` + microcopy on screens

## Brand (GatoNet TV)
Display name **GatoNet TV** (`app_name`; `applicationId` `app.gatonet.tv`). Identity in `branding/`
(guide `branding/BRAND_GUIDE.md`, board `branding/brand_board.html`) — skill **`gatonet-branding`**.
Adaptive icon (`mipmap-anydpi-v26/ic_launcher*.xml` + `drawable/ic_launcher_foreground.xml`), API < 26 fallback
(`mipmap/ic_launcher*.xml`), `drawable/app_banner.xml` and the screen drawables (`brand_cat`, `brand_cat_expressive`,
`brand_wordmark`, in `ui/src/androidMain/res/drawable/`) are **generated** by `branding/build_brand.py`; sync them with
`.claude/skills/gatonet-branding/scripts/sync_brand.sh` and never hand-edit those XMLs. Icon/window background =
`@color/ic_launcher_background` (#0E0E10). On the GP520, Google TV shows the **round icon** (the banner only in
launchers like Projectivy). Changed the name/icon → bump `versionCode` (the launcher caches the name per version).
Brand on screens via `ui/components/Brand.kt`: cat in the top bar (decorative, no focus), logo on the first run,
cat + signature with the version in Settings, `BrandMessage` on loading and empty states, cat on "Exit?";
short microcopy: loading/reconnecting/empty states only say what's happening or what to do (no "the cat…").

## Conventions
- Code, comments, docs, skills and commits in **English**. Commits **without** a `Co-Authored-By` line
  (or any other attribution to Claude).
- Living documentation: this file, `RUNNING.md`, `branding/BRAND_GUIDE.md` and the skills in `.claude/skills/`
  (the smoke-test script and the EPG source comparison live in `gatonet-smoke-emulator/`). There is no `docs/`.
- **Project page** (GitHub Pages): `site/index.html` (single file, EN + PT side by side via `lang` spans, same
  palette as the brand board; the guide is an HTML mockup with **fictional** channels — never real broadcasters'
  logos or video). `site/build.sh` assembles `build/site/` copying the logos/cat from `branding/` (never duplicate
  them in `site/`); `.github/workflows/pages.yml` publishes it on push to `main`. Repo/release links are derived
  from the `<owner>.github.io/<repo>/` address; the download links expect release assets with fixed names: `GatoNetTV.apk` (uploaded by hand) and the desktop
  installers the release workflow attaches (`GatoNetTV-windows-x64.msi`, `GatoNetTV-macos-apple-silicon.dmg`,
  `GatoNetTV-macos-intel.dmg`, `GatoNetTV-linux-x86_64.AppImage`); the page highlights the visitor's OS.
- Screenshots are working files: `emu.sh shot` writes to `build/screenshots/` (gitignored). Only the brand board's
  captures are versioned, in `branding/screenshots/` (`app_*.png` / `gp520_*.png`).
