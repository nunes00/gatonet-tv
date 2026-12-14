---
name: gatonet-unit-tests
description: Write and run JVM unit tests for GatoNet TV (M3U/XMLTV parsers, EPG, ChannelQueries/favorites, validate-then-swap repositories, JSON caches, player reducer). Use whenever creating, fixing or running unit tests in this project, when changing logic in core/ or in the PlaybackReducer, when a bug needs a regression test, or when the user asks to "run the tests", "coverage", "parser test", "./gradlew test".
---

# Unit tests (JVM)

Fast (≈5 s), no emulator. They are the first line of defense — prefer covering logic here and
leave to UI tests only what depends on Compose/focus.

## Running

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21) ANDROID_HOME=/opt/homebrew/share/android-commandlinetools
./gradlew :core:test :app:testDebugUnitTest -q
./gradlew :ui:desktopTest :desktop:test -q      # desktop: headless JVM, no device and no libVLC needed
python3 .claude/skills/gatonet-unit-tests/scripts/test_summary.py unit
```

The script lists each suite, the total and the failures with the relevant stack-trace excerpt (the HTML
report in `core|app/build/reports/tests/` is slower to read). A single test: `--tests '*XmltvParserTest*'`.

## Where they live and what already exists

`core/src/test/kotlin/app/gatonet/tv/core/` (the bulk: parsers, EPG, queries, caches, repositories, player logic) and
`app/src/test/java/app/gatonet/tv/` (Android-only: `Media3ErrorsTest`), `desktop/src/test/kotlin/` (`DataDirsTest`,
`VlcErrorsTest`, `HlsPlaylistTest`) and `ui/src/desktopTest/kotlin/` (`MouseInputTest` via `runComposeUiTest` + `performMouseInput`,
`GuideRowAtTest`, `SearchFieldMouseTest`, `PreviewDoubleClickTest`) mirror the production packages:
`M3uParserTest`, `XmltvParserTest`, `EpgIndexTest`, `EpgLayoutTest`, `GuideTimelineTest`, `ChannelQueriesTest`,
`EpgDownloaderTest`, `ChannelStoreTest`, `EpgStoreTest`, `RepositoriesTest` (refresh suite),
`PlaybackReducerTest`, `PlaybackSessionTest` (timers on virtual time: `runTest` + `backgroundScope`, a fake `PlaybackEngine`).
Read the nearest neighbor before creating a new one — the style is JUnit 4
with descriptive camelCase test names (`playlistHttpErrorKeepsPrevious`).

Test **data** (channel names, programme titles, `group-title`s) may stay in Portuguese: it mirrors the
real Brazilian playlist/guide the parsers must handle (accents, UTF-8). Comments and test names are English.

## Android classpath pitfalls on the JVM

The unit-test `android.jar` is a **stub** — calling Android APIs throws "Method ... not mocked".
The project works around it without Robolectric:

- **`org.json`** (caches): `:core` has it `compileOnly` + `testImplementation(libs.org.json)`.
- **XmlPullParser** (XMLTV): pass the parser in the call — `XmltvParser.parse(xml) { KXmlParser() }`
  (kxml2 is `testImplementation` of `:core`). The parser has no default: Android passes `Xml::newPullParser` in `AppContainer`.
- **Media3 constants** (`PlaybackException.ERROR_CODE_*`) can be used: they are inlined.
- If new logic needs `Context`/`Log`/`Uri`, that's a sign to extract it into a pure function
  that takes plain values — better than adding Robolectric.

## Patterns for code with coroutines and files

```kotlin
@get:Rule val tmp = TemporaryFolder()
private val io = Dispatchers.Unconfined           // dispatchers are injected into stores/repos

@Test
fun playlistWithoutChannelsKeepsPrevious() = runBlocking {
    val store = ChannelStore(File(tmp.root, "channels.json"), io).also { it.save(previous) }
    val repo = PlaylistRepository(TextFetcher { "#EXTM3U\n" }, store, cpu = io)
    assertEquals(RefreshResult.EmptyIgnored, repo.refresh("http://x"))
    assertEquals(previous, store.channels.first())
}
```

- Network: a `TextFetcher` fake (lambda) — success, `IOException("HTTP 404")`, `SocketTimeoutException`.
- "Restarting the app" = creating **another instance** of the store over the same file.
- `runBlocking` is enough (there's no `kotlinx-coroutines-test` in the project).
- Time: build timestamps in UTC with `Calendar.getInstance(TimeZone.getTimeZone("UTC"))`.

## What's worth testing when changing something

- **Parser:** valid, empty, missing attributes, malformed, UTF-8, time zone.
- **Repositories:** every change must keep "failure/empty doesn't swap the cache" and "cancellation propagates".
- **Player reducer:** each new event/state → expected transition + late events ignored.
- **Fixed bug:** write the failing test first (that's how we found the "programme on air
  since 1970" in XMLTV).

A test failing because of a **wrong expectation** (not a bug): fix the test and say so explicitly
in the report — never mask a real failure by adjusting the assertion.
