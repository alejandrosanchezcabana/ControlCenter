# Workflow

How changes get made in this repo, end to end: change → build and test (unit, lint, instrumented) → check on the phone → issue/PR → fresh review loop → merge. Written for Claude Code sessions, but it's the same for a human.

Alex has said yes, once and for all, to creating issues, committing, pushing and merging reviewed PRs without asking. Everything else that touches the outside world or the phone's settings still needs a yes first (see [Phone](#3-phone)).

## 1. Track it

- Every change has a GitHub issue. Use `enhancement` for features, `bug` for fixes and `documentation` for docs-only changes. Milestone work also references the milestone issue (M2 is #3, and so on).
- Put a short checklist in the issue body. Comment on milestone issues when a part lands.
- Work on a branch, never directly on `main`. Never push to `main` either: changes reach it only by merging a reviewed PR.
- **Work in your own git worktree.** Several sessions often run at once, and `~/dev/ControlCenter` is shared, so don't edit or build there:
  ```bash
  R=~/dev/ControlCenter
  git -C $R fetch -q origin
  git -C $R worktree add <scratch-dir>/wt-<short-name> -b <short-name> origin/main
  cp $R/local.properties <scratch-dir>/wt-<short-name>/
  ```
  Then edit, build, commit and push inside that worktree. In Claude Code the working directory doesn't carry over between Bash calls when it's outside the session's folders, so start every command with `cd <scratch-dir>/wt-<short-name> &&`. Otherwise `./gradlew`, `adb install` and `gh` silently act on the shared checkout. Use the session's scratchpad for `<scratch-dir>`, since files placed there aren't in the repo.
- **Never touch another session's work.** Files you didn't change, other branches and uncommitted changes in the shared checkout all belong to someone else. Don't stage, commit, revert, stash or check them out. If `git status` shows changes you didn't make, leave them alone, and tell Alex, and the session if your tools can reach it (in Claude Code, `ListAgents` then `SendMessage` to its name).

## 2. Build and test

Every step here is required. The only exception: a change that touches nothing but docs (`*.md`, `docs/`) skips this section and the phone check.

The build uses Android Studio's bundled JDK 21, which isn't on the PATH by default:

```bash
export JAVA_HOME="$HOME/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew testDebugUnitTest assembleDebug lintDebug
```

- All three must pass: unit tests, a debug build and lint. Lint must report **0 errors**.
- One lint warning is known and intended: `kotlinx-coroutines-test` is pinned to 1.9.0 to match the resolved `kotlinx-coroutines-core`.
- Fix any other warning. Lint flags Compose pitfalls such as `NonObservableLocale`, `LocalContextResourcesRead` and `ModifierParameter`.
- The APK is at `app/build/outputs/apk/debug/app-debug.apk`.
- **Instrumented tests, required:** run the whole suite on an emulator for every change that touches the app or the build, pure logic included (outside the sandbox in Claude Code):
  ```bash
  scripts/emulator.sh test
  ```
  Every test must pass, and none may be skipped or ignored to get there. If you have no local AVD, `./gradlew pixel9Api36DebugAndroidTest --rerun` runs them on a Gradle managed device instead; check its report, since a dropped emulator can still end in a successful build. Never run them on the phone: they wipe the app's data, and the build refuses to. See [TESTING.md](TESTING.md) for what they cover and how to add one. They come before the phone check, not instead of it.
- **New behaviour comes with its test** (see [Conventions](#conventions)). A PR that adds or changes something a user would notice adds or updates an instrumented test in the same PR.
- **After every fix** during review, run the unit tests, lint and the instrumented suite again before pushing.

## 3. Phone

The app targets any Android 15+ phone. The test device is a Galaxy S26 Ultra on Android 17 (API 37), connected with wireless adb. Don't make code depend on it: use the standard Android APIs, treat vendor-specific ones as optional extras, and read sizes from the screen rather than hard-coding them.

```bash
ADB=~/Library/Android/sdk/platform-tools/adb
```

Shell variables don't survive between separate Claude Code Bash calls. Set `ADB` and `C` in the same command as the adb calls that use them, or chain everything with `&&`.

- **adb version:** platform-tools must be 37 or newer. Pairing with Android 17 fails with `protocol fault` on version 35.
- **Sandbox:** in Claude Code, adb needs network access, so run adb commands outside the sandbox (`dangerouslyDisableSandbox`). Inside the sandbox you get `No route to host` or a failed pairing.
- **Finding the phone:** the IP and port change whenever Wi-Fi changes or wireless debugging restarts. Find the current address with mDNS rather than asking:
  ```bash
  C=$($ADB mdns services | awk '/_adb-tls-connect/ {print $3; exit}')
  $ADB connect $C
  ```
  If nothing shows up, wireless debugging is off. Ask Alex to turn it on in **Developer options → Wireless debugging**. A new pairing is only needed if the Mac was never paired or the pairing was revoked. In that case, ask for the six-digit code and pair with `$ADB pair <ip>:<pairing-port> <code>`. `mdns services` also lists the pairing port.
- **The phone is shared too.** Other sessions may be testing their build on it. Before any `adb install` (including the post-merge one), message the other sessions on this repo the same way as above (`ListAgents`, then `SendMessage`), say what you're installing, and wait for them to be free. If no other session is running on this repo, go ahead. If one doesn't answer, ask Alex. Tell them when you're done.
- **Install and launch:**
  ```bash
  $ADB -s $C install -r app/build/outputs/apk/debug/app-debug.apk
  $ADB -s $C shell input keyevent KEYCODE_HOME
  ```
- **Look before judging:** first check that the phone is unlocked:
  ```bash
  $ADB -s $C shell dumpsys window | grep isKeyguardShowing
  ```
  If it says `true`, ask Alex to unlock it. Never try to get past the lock screen. Then take and read a screenshot:
  ```bash
  $ADB -s $C exec-out screencap -p > "$TMPDIR/shot.png"
  sips -Z 1560 "$TMPDIR/shot.png" --out "$TMPDIR/shot-small.png"
  ```
  Keep screenshots outside the repo (as above, or the session scratchpad) so a commit can't pick them up. The S26 Ultra's screen is 1440×3120, and the scaled image is roughly ÷2. Convert coordinates back before tapping.
- **Driving the UI:** `input tap x y`, `input swipe x1 y1 x2 y2 ms` (page swipes) and `input swipe x y x y 900` (long-press) are fine inside ControlCenter.
- **Crashes:** after installing, check `$ADB -s $C logcat -d -b crash | tail`.
- **Don't change the phone without asking.** That covers system and developer settings (for example `svc power stayon`), widget settings, and data in other apps. If a check opens another app's settings screen, back out with Cancel or Back.
- Some things only Alex can judge: swipe feel, haptics, how a widget looks in daylight. Ask him to try those, with a short list of what to check.

## 4. PR

- **Commits:** small and descriptive (what changed and why), ending with `Part of #N` or `Closes #N`.
- **No AI attribution, ever.** No `Co-Authored-By: Claude` and no "Generated with Claude", in commits, PR bodies or anywhere else.
- **Push and open the PR:**
  ```bash
  git push -u origin <branch>
  gh pr create -B main -H <branch> -t "…" -b "…"
  ```
  The body says what changed, how it was checked (unit tests, lint and the instrumented suite, each with its result, and whether it was checked on the phone), and what's left. It links the issue.
- **CI:** GitHub Actions ([`.github/workflows/ci.yml`](../.github/workflows/ci.yml)) runs unit tests, the debug build and lint, plus the instrumented suite on an API 36 emulator, on every PR and every push to `main`, and weekly on `main`. It skips a change only when every changed file is Markdown, under `docs/`, `LICENSE` or an issue template (the workflow's `paths-ignore`). On a PR that changes no app code or build files (`app/`, `gradle/`, the Gradle scripts and properties, the wrapper, `ci.yml`), the emulator job shows as skipped. Otherwise every job that runs must be green before merging: the run takes a few seconds to appear after a push, so wait until `gh pr checks <N> -R alejandrosanchezcabana/ControlCenter` lists the jobs, then add `--watch`. "No checks reported" right after a push means not queued yet, not "no CI". Failed runs keep their reports as artifacts. CI doesn't replace the local run or the phone check.

## 5. Review loop

Every PR gets reviewed by a **fresh subagent**, not from memory of why the code was written.

- **Prompt:** give it the branch and `git -C ~/dev/ControlCenter fetch -q origin && git -C ~/dev/ControlCenter diff origin/main...origin/<branch>` (the local `main` in the shared checkout may be stale), describe what the PR does, and list the risky areas to check. Ask it to scope strictly to the changed files and lines and to modify nothing. Ask for only real problems as `file:line` + scenario + fix, or exactly "No findings."
- **Fix and repeat:** fix what it finds, run the tests again (§ 2), push, and run **another** fresh review on the updated diff. Repeat until a pass says "No findings."
- **Re-test:** if the fixes change behaviour on the phone, install and look again.
- **Outside the diff:** if something outside the diff looks wrong, ask Alex whether to fold it in, split it out or leave it. Don't fix it silently.

## 6. Merge

Merge from outside any checkout, so `gh` doesn't try to switch the shared folder (or your worktree) to `main`. Then remove your worktree and its branch:

```bash
cd <scratch-dir>
gh pr merge <N> -R alejandrosanchezcabana/ControlCenter --squash --delete-branch --subject "<title> (#N)" --body "<one line>"
git -C ~/dev/ControlCenter worktree remove <scratch-dir>/wt-<short-name>
git -C ~/dev/ControlCenter branch -D <short-name>
```

Then install the merged build on the phone, and update or close the issue. Build it from a fresh detached worktree of `main`, and remove that worktree afterwards:

```bash
git -C ~/dev/ControlCenter fetch -q origin
git -C ~/dev/ControlCenter worktree add --detach <scratch-dir>/wt-main origin/main
# copy local.properties, build, install
git -C ~/dev/ControlCenter worktree remove --force <scratch-dir>/wt-main
```

## Conventions

- **Design:** follow [DESIGN.md](DESIGN.md) for palette, type, shapes, layout and copy.
- **Pure logic in plain Kotlin objects with JVM unit tests.** Examples: `AppIndex`, `FavoritesOrder`, `WidgetIds`, `DotMatrix`, `TemperatureUnit`, `OpenMeteo` parsing, `FeedParser`, `News`. `org.json`, `kxml2` (XmlPullParser) and `kotlinx-coroutines-test` are available in tests.
- **Behaviour a user would notice gets an instrumented test.** A new store gets a case in `StoresTest`; a new home-screen flow gets one in `HomeScreenTest`. See [TESTING.md](TESTING.md).
- **Storage:** DataStore Preferences with a `ReplaceFileCorruptionHandler`, reads through `resilient()` (`data/Resilient.kt`), and writes that catch `IOException`. Never crash the home screen on storage errors.
- **Activity starts:** guard every one (`ActivityNotFoundException`, `SecurityException`). A launcher must not crash.
- **UI text:** comes from `strings.xml` and goes through `cased()` with the look's `letterSpacing`, so the Industrial caps style applies everywhere. `LookTheme` provides the look to Material components too.
- **Default style:** Industrial, for both the clock and the look. Widgets keep 20dp rounded corners (`WIDGET_SHAPE`) in every look.
- **Shell:** in zsh, never name a variable `path`. It's tied to `$PATH` and breaks every command after it.

## Where things are

| Area | Path |
| --- | --- |
| Activity, add-widget and settings flows | `app/src/main/java/dev/controlcenter/launcher/MainActivity.kt` |
| Pager, Main page, search, A-Z rail | `home/` |
| App list, icons | `apps/` |
| Favorites | `favorites/` |
| Clock / date / weather header | `clock/`, `weather/` |
| Styles (clock layouts, looks, picker) | `style/` |
| Widget host, row/page layout, picker, previews, settings | `widgets/` |
| News page, feed parser, feed settings, background refresh | `news/` |
| Instrumented tests, emulator script | `app/src/androidTest/`, `scripts/emulator.sh`, `docs/TESTING.md` |
| Open work and milestones | GitHub issues (milestones are #1–#5) |
