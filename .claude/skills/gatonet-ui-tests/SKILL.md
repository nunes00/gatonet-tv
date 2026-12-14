---
name: gatonet-ui-tests
description: Write and run instrumented UI tests (Compose UI tests on the Android TV emulator) for GatoNet TV — D-pad focus, search, lists, dialogs, player overlays. Use when creating/changing composables, touching focus/navigation/Back, when a bug only shows in the UI, or when asked for an "instrumented test", "androidTest", "connectedAndroidTest", "focus test".
---

# Instrumented UI tests (Compose)

They run on the emulator (or TV) and test isolated composables with `createComposeRule()`.
They live in `app/src/androidTest/java/app/gatonet/tv/ui/` — look at `CategoryPanelTest`,
`GuideListTest`, `PlaybackStatusOverlayTest`, `ExitDialogTest` before creating a new one.

## Running

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21) ANDROID_HOME=/opt/homebrew/share/android-commandlinetools
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
adb devices                                   # needs a device; otherwise boot the emulator:
# .claude/skills/gatonet-smoke-emulator/scripts/emu.sh boot
./gradlew :app:connectedDebugAndroidTest -q
python3 .claude/skills/gatonet-unit-tests/scripts/test_summary.py ui
```

⚠️ **Gradle uninstalls the app at the end → wipes the emulator's cache, favorites and URLs.** If you are
going to do a manual smoke test afterwards, redo the initial setup (or run the UI tests last).

⚠️ The result XMLs have spaces and parentheses in their names (`TEST-tv_gtv_api36(AVD) - 16-app-.xml`):
don't use `for f in $(find ...)` — the loop breaks and `grep` waits on stdin. Use the script above.

## Test pattern

```kotlin
@RunWith(AndroidJUnit4::class)
class XyzTest {
    @get:Rule val rule = createComposeRule()

    @Test fun something() {
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false) // only when testing focus
        rule.setContent { GatoNetTheme { MyComposable(...) } }
        rule.onNodeWithText(str(Res.string.some_thing)).assertIsFocused()
    }
}
```

- **Strings:** use `str(Res.string.x, args)` (Compose Resources; `Res` from `app.gatonet.tv.ui.shared.resources`) (helper in `TestStrings.kt`), never hard-coded text. That keeps
  tests passing whatever the device locale is (English default, `pt-BR`).
- **Always wrap in `GatoNetTheme`** (app colors and typography).
- **State that changes in the test:** `var s by mutableStateOf(...)` outside `setContent` and change it
  in the test body (see `PlaybackStatusOverlayTest`).

## Focus: the #1 reason for a "weird" test

- Instrumentation runs in **touch mode**; in that mode `Modifier.clickable` is **not focusable**.
  TV is keyboard/D-pad: for focus assertions call `setInTouchMode(false)` before `setContent`.
- In the **merged** tree, a clickable row's text belongs to the row itself:
  `onNodeWithText(str(Res.string.category_all)).assertIsFocused()` works; don't build selectors with `hasAnyChild`.
- Initial focus failing in a test is usually a real bug (focus requested before layout) —
  investigate the app before "fixing" the test (see `requestFocusAfterLayout` in the gatonet-code skill).
- Text field: `onNode(hasSetTextAction())`, `performClick()` + `performTextInput("...")`.

## What doesn't belong here

Whole-app flows (real network, ExoPlayer playing, persistence across runs, TV keyboard)
are covered by the **gatonet-smoke-emulator** skill via adb + screenshots — don't try to simulate
streaming or process restarts in a Compose UI test.
