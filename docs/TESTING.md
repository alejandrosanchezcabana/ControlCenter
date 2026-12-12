# Testing

Three layers, from fastest to slowest. The emulator checks behaviour; the phone check in [WORKFLOW.md](WORKFLOW.md#3-phone) still decides how it looks and feels on the real device.

| Layer | Where | Runs on | Command |
| --- | --- | --- | --- |
| Unit | `app/src/test` | JVM | `./gradlew testDebugUnitTest` |
| Instrumented | `app/src/androidTest` | Emulator only | `scripts/emulator.sh test` |
| Device | — | The phone | [WORKFLOW.md § 3](WORKFLOW.md#3-phone) |

## Unit tests

Pure logic lives in plain Kotlin objects (`AppIndex`, `Scenes`, `WidgetIds`, `FeedParser`, …) with a JVM test next to it. New logic goes the same way: keep it out of composables and Android classes so it can be tested here. `org.json`, `kxml2` and `kotlinx-coroutines-test` are available.

## Instrumented tests

- **`data/StoresTest`:** every DataStore store (style, tags, feeds, scenes, wallpaper, widget layout). Fresh-install defaults, and each edit saved and read back through a new instance, which decodes the saved values afresh. Instances share the process's DataStore, so this doesn't cover reading the file after a restart. Expected values come from the pure functions, so the test checks the wiring, not the logic twice.
- **`data/SettingsBackupTest`:** a settings export, then a change to every store, then an import brings back every carried setting and leaves the rest (the light wallpaper id) alone. Carried keys missing from the file are removed, stores missing from it are left untouched, and a deeply nested file is refused rather than overflowing Android's JSON parser. The file format itself is tested on the JVM (`BackupTest`).
- **`wallpaper/InkedTest`:** on a wallpaper white above and near-black below, text placed at the top gets dark ink and text at the bottom light ink, with either screen-wide choice; without measured bands the screen-wide ink stays. The band maths is tested on the JVM (`WallpaperBandsTest`).
- **`ui/ButtonRolesTest`:** a primary button and a destructive confirm draw the red; a quiet (navigation or secondary) button doesn't. Checked on the rendered pixels.
- **`wallpaper/FreeBandBundleTest`:** the free band survives the trip through a wallpaper command's extras, and other extras read as no band. It runs on a device because it needs a real `Bundle`; the band's geometry is tested on the JVM (`FreeBandTest`).
- **`home/HomeScreenTest`:** the home screen driven like a user would, through `MainActivity`: start state, search and no results, the A-Z rail, Back, the Home button, paging to News and Widgets, adding a favorite, the scene explanations and pausing a scene (until a date, through the date picker), tags, style changes surviving activity recreation, and the wallpaper menus (bold designs offer Follow theme only). It uses the Settings app, which every emulator has.

How they run:

- **Fresh install per test.** The Android Test Orchestrator clears the app's data before every test, so tests don't depend on each other or on order.
- **Emulator only.** Clearing data, and AGP uninstalling the app after a run, would wipe the launcher on the phone. Two guards stop that: `connected*AndroidTest` fails unless `ANDROID_SERIAL` is an `emulator-NNNN` serial, and `EmulatorOnlyRunner` refuses to start on anything but an emulator (covers Android Studio's run button).
- **System dialogs.** A freshly booted emulator often shows "app isn't responding" for some system app, which takes input focus. The runner hides such dialogs (`hide_error_dialogs`) before the tests start.
- **Compose rule.** Use the v2 rule, `androidx.compose.ui.test.junit4.v2.createAndroidComposeRule`, not the deprecated one in `junit4`. The old rule lets the launcher's coroutines carry on on a worker thread after `withContext(Dispatchers.Default)` (icon loading does this), where they can lay out the screen while the main thread draws it, and the launcher crashes with "performMeasureAndLayout called during measure layout" (#160). The v2 rule brings them back to the main thread, as the app does, but only when the test waits through Compose (`waitUntil`, `waitForIdle`, or an assertion or action): after a plain `SystemClock.sleep`, wait through Compose before checking anything a launcher coroutine changes.
- **Finding elements.** Match on text from `strings.xml` with `ignoreCase = true`, since the default Industrial look capitalises everything. Where there is no text (the search field, the A-Z rail, the pager), use the tags in `ui/TestTags.kt`. Wait for async state (DataStore, the app list) with `waitUntil…` helpers rather than asserting right away.

## Regression tests

Every bug fix comes with a test that fails without the fix and passes with it, so the bug can't come back unnoticed.

- **Fastest layer that shows the bug.** A unit test if the bug is in logic or a library call that runs on the JVM; an instrumented test if it needs the app, a store or the UI. Leave it to the phone check only when neither can reproduce it, and say why in the PR. A JVM regression test is enough for a bug fix, even one a user would notice; it doesn't also need an instrumented test.
- **Make it fail first.** Write the test before the fix, or revert the fix (or pin the old dependency version) and run it, and check it fails for the bug's reason (the same exception or wrong value), not some other one. Then restore the fix and check it passes.
- **Name the issue.** Start the test's KDoc with `Regression test for #N.` and say in a sentence what went wrong, so a later reader knows why it's there.
- **Check it fails at the bug.** The failure should come from the call that broke, not an earlier one in the same test. Give each case its own test if one call could fail before the next is reached.
- **Dependency bugs count.** When a library fix is the cure (a version bump or pin), test the behaviour the app relies on, so a later downgrade or a resolution change fails the build. Example: `ui/BackGestureTest` (#147) sends each back event to a `NavigationEventInput` with no dispatcher, one test per event. On navigationevent 1.1.x each test fails in its own dispatch method; the progress one fails where the launcher crashed. On 1.2.0 they pass.

## Emulator

`scripts/emulator.sh` boots a local AVD headless and read-only, so the AVD itself is never changed and several runs can boot it at once. It only ever talks to `emulator-NNNN` serials.

```bash
scripts/emulator.sh test
```

Boots an emulator of its own on a free port, runs every instrumented test there and shuts it down, even when the run fails or is interrupted. It never reuses a running emulator, because another session's run would clear and uninstall the app under it. The report is at `app/build/reports/androidTests/connected/debug/index.html`. Gradle arguments pass through, e.g. one class:

```bash
scripts/emulator.sh test -Pandroid.testInstrumentationRunnerArguments.class=app.threefoldlauncher.home.HomeScreenTest
```

```bash
scripts/emulator.sh run
```

Builds, installs and opens the launcher on a running emulator, booting one if none is up, and leaves it running. `run`, `shot` and `stop` never touch an emulator a `test` run booted (those use ports 5600 and up). Then `scripts/emulator.sh shot` takes a screenshot (to `$TMPDIR/emulator.png`), and `scripts/emulator.sh stop emulator-NNNN` shuts it down.

- `AVD=Pixel_9_Pro_XL` picks the AVD (default: the first in `emulator -list-avds`). Use API 35 or newer.
- `WINDOW=1` shows the emulator window.
- In Claude Code, run it outside the sandbox (`dangerouslyDisableSandbox`), like adb.

### Gradle managed device

For a reproducible run on an emulator the build downloads and manages itself (no local AVD needed; the first run downloads the system image):

```bash
./gradlew pixel9Api36DebugAndroidTest
```

It's defined under `testOptions.managedDevices` in `app/build.gradle.kts`.

- **Cached.** Gradle skips the task when nothing changed; add `--rerun` to run it anyway.
- **Check the report.** If the emulator drops out mid-run, the build can still say successful while a test never ran. The report (`app/build/reports/androidTests/managedDevice/`) shows it as `testRunFailed`.
