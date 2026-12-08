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
- **`home/HomeScreenTest`:** the home screen driven like a user would, through `MainActivity`: start state, search and no results, the A-Z rail, Back, the Home button, paging to News and Widgets, adding a favorite, tags, and style changes surviving activity recreation. It uses the Settings app, which every emulator has.

How they run:

- **Fresh install per test.** The Android Test Orchestrator clears the app's data before every test, so tests don't depend on each other or on order.
- **Emulator only.** Clearing data, and AGP uninstalling the app after a run, would wipe the launcher on the phone. Two guards stop that: `connected*AndroidTest` fails unless `ANDROID_SERIAL` is an `emulator-NNNN` serial, and `EmulatorOnlyRunner` refuses to start on anything but an emulator (covers Android Studio's run button).
- **System dialogs.** A freshly booted emulator often shows "app isn't responding" for some system app, which takes input focus. The runner hides such dialogs (`hide_error_dialogs`) before the tests start.
- **Finding elements.** Match on text from `strings.xml` with `ignoreCase = true`, since the default Industrial look capitalises everything. Where there is no text (the search field, the A-Z rail, the pager), use the tags in `ui/TestTags.kt`. Wait for async state (DataStore, the app list) with `waitUntil…` helpers rather than asserting right away.

## Emulator

`scripts/emulator.sh` boots a local AVD headless and read-only, so the AVD itself is never changed and several runs can boot it at once. It only ever talks to `emulator-NNNN` serials.

```bash
scripts/emulator.sh test
```

Boots an emulator of its own on a free port, runs every instrumented test there and shuts it down, even when the run fails or is interrupted. It never reuses a running emulator, because another session's run would clear and uninstall the app under it. The report is at `app/build/reports/androidTests/connected/debug/index.html`. Gradle arguments pass through, e.g. one class:

```bash
scripts/emulator.sh test -Pandroid.testInstrumentationRunnerArguments.class=dev.controlcenter.launcher.home.HomeScreenTest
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
