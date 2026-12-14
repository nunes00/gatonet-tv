---
name: gatonet-code
description: Architecture, conventions and code pitfalls of GatoNet TV (Android TV, Kotlin, Compose for TV, Media3). ALWAYS use before creating or changing Kotlin/Compose code in this project — new screen, component, player/EPG/playlist feature, refactor, bug fix, change to ViewModel, repository, cache or strings — even if the request doesn't mention "conventions". Also use when reviewing project code.
---

# GatoNet TV code

**Android TV, remote-first, local-first** app (no backend). Everything is navigated with the D-pad;
every UI decision must work with only ↑↓←→, OK and Back.

## Where things live

`core/…` = module **`:core`** (`core/src/main/kotlin/app/gatonet/tv/`, plain Kotlin/JVM shared with the desktop app:
**never import `android.*` there** — inject the platform piece instead, as `AppContainer` does). `ui/…` = module
**`:ui`** (`ui/src/commonMain/kotlin/app/gatonet/tv/ui/`, Compose Multiplatform: every screen and the ViewModel; no
`android.*` in `commonMain` — a platform piece goes behind an `expect` in `components/Platform.kt` with the Android
`actual` in `androidMain`, or behind an interface like `VideoPlayer`). `:app` (`app/src/main/java/app/gatonet/tv/`) =
the Android host: `MainActivity`, DI, ExoPlayer (`ui/player/Playback.kt`).

| Layer | Package | Rule |
|---|---|---|
| Models + pure logic | `core/model/` (`ChannelQueries`), `core/epg/EpgLayout.kt`, `core/epg/GuideTimeline.kt`, `core/epg/GuideNotice.kt`, `core/player/PlaybackState.kt` | No Android, no Compose → testable on the JVM |
| Parsers | `core/playlist/M3uParser.kt`, `core/epg/XmltvParser.kt` | Streaming; XMLTV receives the injected `XmlPullParser` |
| Network | `core/network/` | Implements `TextFetcher` (interface) — repositories are tested with fakes |
| Data | `core/data/` | `ChannelStore`/`EpgStore` (JSON, atomic write) + `PlaylistRepository`/`EpgRepository` |
| Settings | `core/datastore/SettingsRepository.kt` | URLs + favorites (DataStore) |
| DI | `AppContainer.kt` (singletons) → the `MainViewModel` factory in `MainActivity` | Manual DI; Hilt/Room blocked by the toolchain (KSP × AGP 9.5) |
| UI (`:ui`) | `ui/<screen>/` (`guide`, `categories`, `settings`, `player`), `ui/components/` | `MainScreen.kt` only routes; it gets the ViewModel and the `VideoPlayer` from the host |

**Before putting logic in a composable, ask whether it can be tested.** Filters, grid math,
retry decisions, zapping: all of that already lives in pure functions in `core/` or in the player reducer,
because that buys cheap unit tests. Composables only draw state and forward events.

## Project rules (and why)

- **Text only in the `:ui` string resources** (Compose Resources): the default
  `ui/src/commonMain/composeResources/values/strings.xml` is **English**; translations live in
  `composeResources/values-<locale>/` (today `values-pt/`). Every new string goes into **all** locales in the same change.
  Read with `stringResource(Res.string.x)` from `org.jetbrains.compose.resources` (not `androidx.compose.ui.res`).
  Plain apostrophes (`Couldn't`): Compose Resources don't unescape `\'` (it shows on screen).
- **No `androidx.tv.material3` in screens.** Colours: `GatoNetTheme.colors.primary` (not `MaterialTheme.colorScheme`);
  text and icons: `Text`/`Icon` from `app.gatonet.tv.ui.shared.components` (tv-material3 on Android, foundation on
  the desktop). Need another parameter? Add it to the `expect` and both `actual`s in `:ui`.
  The user can force the language in Settings (`AppLanguage` + `LanguagePreference`, applied in
  `MainActivity.attachBaseContext`): read strings from the activity/Compose context, never from the
  Application context (it doesn't get the override). Dates: `rememberDateFormat` / `UiLocale`.
  Errors reach the UI **typed** (`LoadError`, `FailureReason`) and the UI picks the string — the ViewModel doesn't know `Context`.
- **Threads:** I/O on `Dispatchers.IO`, parsing (M3U/XMLTV can be MBs) on `Dispatchers.Default`.
  Repositories receive the dispatcher as a parameter so tests can pass `Unconfined`.
- **Validate-then-swap:** a refresh only replaces the cache if it downloaded **and** parsed something non-empty
  (`RefreshResult.Updated`). Failure or empty keeps the previous one. Never rewrite the cache with an empty list.
- **Cancellation:** when catching exceptions in suspend code, rethrow `CancellationException`
  (see `guarded {}` in `Repositories.kt`).
- **UI state:** `collectAsStateWithLifecycle`; navigation state in `rememberSaveable`.
- **Never log a full playlist/stream URL** (they can carry credentials).
- **Per-channel headers:** always `setDefaultRequestProperties(channel.headers)`, even when empty
  (it's clear-and-set; otherwise the channel inherits the previous one's User-Agent/Referer).

## Focus and the remote (where things break most)

- **Initial focus:** use `focusRequester.requestFocusAfterLayout()` (in `ui/components/Controls.kt`),
  not a bare `requestFocus()` in a `LaunchedEffect` — `LazyColumn` items don't exist yet and the
  request fails silently.
- **Text fields:** use `TvTextField`. A plain `BasicTextField` swallows ↑/↓ and traps the user;
  `TvTextField` forwards ↑/↓ to the `FocusManager` and the keyboard's ✓ moves focus forward.
- **Back:** the last registered `BackHandler` wins. Fullscreen has its own; `MainScreen`
  moves focus from the list to search, and on the bar clears filters and then opens `ExitDialog` (focus on Cancel).
- **Guide (`ui/guide/GuideList`):** **virtual** focus — a single focusable node (the list) handles ▲▼◀▶ in
  `onPreviewKeyEvent` and the state (`focusedIndex`, `cursor`) lives in `MainScreen`. Don't make rows
  focusable: Compose's geometric search would break the anchored panel. Time/window in `GuideTimeline` (pure).
- **Search without keyboard:** `TvTextField(keyboardOnFocus = false)` takes focus without opening the IME; OK opens it.
- **When leaving an overlay layer** (fullscreen, dialog) the focused node disappears and focus falls
  somewhere else — restore it explicitly.
- A `LaunchedEffect(list)` that touches focus: key it on the list, not `list.size` or the search
  query (otherwise it steals focus from the field while the user types).

## Lessons from the old EPG grid (removed on 2026-12-02)

- Moving between rows of programmes must be **by time** (like `GuideTimeline` does), not Compose's geometric
  focus search — it skips rows with a single long programme (distant center).
- No `key` from the stream URL in a `LazyColumn`: repeated URLs in a user playlist would crash the app.

## Player

Shared logic in `:core` (`core/player/`): `PlaybackSession` feeds the (pure) `PlaybackReducer` with the events of a
`PlaybackEngine` and executes the effects (retry with 1s/2s/4s backoff, 15 s stall watchdog, keep the stream on
OK/Back). The engine is the only platform part: on Android `ExoPlaybackEngine` (Media3), whose error codes
`Media3Errors` maps to `FailureReason` (behind-live-window = immediate retry); `PlayerController` just wraps the session
and exposes the `ExoPlayer` for `PlayerSurface`. ExoPlayer loads use
`DefaultLoadErrorHandlingPolicy(1)` so the error reaches the reducer quickly (otherwise a dead stream
sits >90s on "Loading…"). HTTP 4xx = `UNAVAILABLE` (no automatic retry). The player is stopped
when no video surface is visible (`previewVisible` in `MainScreen`).
The screen stays on only with active video (`KeepScreenOn(status.keepsScreenOn)` in `MainScreen`) —
without it the TV screensaver kicks in mid-show (the user doesn't press keys). To change error/retry
behavior, change the reducer **and** `PlaybackReducerTest` (timers: `PlaybackSessionTest`); engines must stay dumb.

## Desktop (`:desktop`, Compose Desktop + vlcj)

- Same screens as the TV; only the host and the `desktopMain` actuals differ. **Mouse goes through
  `Modifier.mouseInput`** (expect/actual): a no-op on Android (returns `this`, no node), so the TV pays nothing.
  Don't add `clickable`/`pointerInput` for the mouse straight into shared screens.
- **Mouse handlers that call local functions** (`clickAt`, `moveChannel`, `ok`) must be `@DontMemoize { … }`
  lambdas, never `::localFun` or a plain lambda: the Compose compiler doesn't see what a local function captures,
  memoizes the lambda and keeps calling it with the old state (seen on the M1: after a search a double click on the
  guide watched channel 0 of the unfiltered list; `PreviewDoubleClickTest`). Keys don't suffer from it.
- `TvTextField(keyboardOnFocus = false)` (the search): the inner field can't take focus until editing starts, and
  it swallows a click on the text. `onMousePress` (observes the press, doesn't consume it) starts editing first;
  keep it if you rework the field (`SearchFieldMouseTest`).
- The guide stays one focusable node: a click maps to a row with `guideRowAt` (the layout's fixed geometry) and
  then does what the keys do (select, or watch when already selected). Change row/panel heights → update `GuideRowAtTest`.
- Back on the desktop = `DesktopBack` (Escape and the mouse's back button); `PlatformBackHandler` registers on it,
  last enabled entry wins, like Android's `BackHandler`.
- libVLC events come on its own threads: `VlcPlaybackEngine` posts them to the Swing EDT (the session's thread).
  Its error event has no reason: the reason comes from the error log (`VlcErrors`, pure + `VlcErrorsTest`), the
  desktop counterpart of `Media3Errors`.
- libVLC keeps sending the previous channel's frames, log lines and end events for a moment after `load`:
  callbacks are tagged with `generation` and frames wait for the new video output. Its error and "finished"
  events often both fire for one failure: only the first per load counts (`endedFor`).
- libVLC 3 gives up on an HLS master whose chosen variant is broken (ExoPlayer skips it): `HlsFallback` probes the
  variants after an unreadable stream and the retry plays a working one directly. `:adaptive-logic` doesn't fix
  it (libVLC still reads every variant while starting; measured ~1 in 3 failures with `highest`).
- Installers embed libVLC (`desktop/vlc/prepare_vlc.sh`, `BundledVlc`). Touching the player, vlcj or the packaging →
  the **Desktop release** workflow on the PR must stay green: it runs `--check-vlc` on every packaged app. A new
  plugin need (codec, protocol) has to survive the plugin pruning in `prepare_vlc.sh` (only VLC's GUIs are dropped).
- Desktop tests: `./gradlew :ui:desktopTest :desktop:test` (headless; `runComposeUiTest` + `performMouseInput`).

## When finishing a change

1. `./gradlew :app:assembleDebug` (deprecation warnings break the build); touched `:ui` or `:desktop` → also
   `./gradlew :ui:desktopTest :desktop:test` (CI runs them on 4 OSes).
2. Unit tests → skill **gatonet-unit-tests**; if you touched UI/focus → **gatonet-ui-tests**.
3. Visible change → **gatonet-smoke-emulator** (real screenshot, not just a test).
4. Update `CLAUDE.md` if architecture, features or limitations changed.
5. Commits in English, short title + bullets, **no** `Co-Authored-By` line.
   Only commit when the user asks.
