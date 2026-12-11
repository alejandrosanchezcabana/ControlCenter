# Workflow

How changes get made in this repo, end to end: issue → change and its docs → build, unit tests and lint → open the PR → instrumented tests and phone check while CI runs → fresh review loop → merge. It applies to everyone, human or coding agent.

- **Outside contributors** work on a fork. Follow sections 1–4 and the [conventions](#conventions), skipping the parts marked **Maintainer**; [CONTRIBUTING.md](../CONTRIBUTING.md) is the short version. The **Maintainer** parts describe the maintainer's own setup: several agent sessions sharing one checkout and a test phone, and merging.
- **The maintainer's agent sessions** follow all of it. The maintainer has said yes, once and for all, to their creating issues, committing, pushing and merging reviewed PRs without asking. Everything else that touches the outside world or the phone's settings still needs a yes first (see [Phone](#3-phone)).

## 1. Track it

- Every change has a GitHub issue. An outside contributor's typo or small obvious fix may skip it. Use `enhancement` for features, `bug` for fixes and `documentation` for docs-only changes. Milestone work also references the milestone issue (M2 is #3, and so on).
- Put a short checklist in the issue body. Comment on milestone issues when a part lands.
- Work on a branch, never directly on `main`. Never push to `main` either: changes reach it only by merging a reviewed PR.
- **Maintainer: work in your own git worktree.** Several sessions often run at once, and `~/dev/ThreefoldLauncher` is shared, so don't edit or build there:
  ```bash
  R=~/dev/ThreefoldLauncher
  git -C $R fetch -q origin
  git -C $R worktree add <scratch-dir>/wt-<short-name> -b <short-name> origin/main
  cp $R/local.properties <scratch-dir>/wt-<short-name>/
  ```
  Then edit, build, commit and push inside that worktree. In Claude Code the working directory doesn't carry over between Bash calls when it's outside the session's folders, so start every command with `cd <scratch-dir>/wt-<short-name> &&`. Otherwise `./gradlew`, `adb install` and `gh` silently act on the shared checkout. Use the session's scratchpad for `<scratch-dir>`, since files placed there aren't in the repo.
- **Maintainer: never touch another session's work.** Files you didn't change, other branches and uncommitted changes in the shared checkout all belong to someone else. Don't stage, commit, revert, stash or check them out. If `git status` shows changes you didn't make, leave them alone, and tell the maintainer, and the session if your tools can reach it (in Claude Code, `ListAgents` then `SendMessage` to its name).

## 2. Build and test

Every step here is required. The only exception: a docs-only change, one that touches only files CI ignores (Markdown, `docs/`, `LICENSE`, issue templates; see the CI bullet in § 4), skips the build, unit tests, lint, instrumented tests and the phone check. It still follows the order below: open the PR once the docs are done, and merge only after a clean § 5 review.

**Order.** The emulator suite is the slow step, and CI runs it too, so start CI as early as possible:

1. Make the change and update the docs it affects (§ 4). Build, unit tests and lint locally.
2. Once they pass, commit, push and open the PR (§ 4), with the checks still running left unticked. CI's emulator job starts now if the change touches the app or the build.
3. Run the instrumented suite locally and check on the phone (§ 3) while CI runs.
4. Tick each check in the PR body as it passes. The PR is ready to merge when the local run is green, every CI job that runs is green, the phone check is done (where a phone is available), and the § 5 review says "No findings."

The build uses Android Studio's bundled JDK 21, which isn't on the PATH by default:

```bash
export JAVA_HOME="$HOME/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew testDebugUnitTest assembleDebug lintDebug
```

- All three must pass: unit tests, a debug build and lint. Lint must report **0 errors**.
- One lint warning is known and intended: `kotlinx-coroutines-test` is pinned to 1.10.2 to match the resolved `kotlinx-coroutines-core`.
- Fix any other warning. Lint flags Compose pitfalls such as `NonObservableLocale`, `LocalContextResourcesRead` and `ModifierParameter`.
- The APK is at `app/build/outputs/apk/debug/app-debug.apk`.
- **Instrumented tests, required:** run the whole suite on an emulator for every change that touches the app or the build, pure logic included (outside the sandbox in Claude Code):
  ```bash
  scripts/emulator.sh test
  ```
  Every test must pass, and none may be skipped or ignored to get there. If you have no local AVD, `./gradlew pixel9Api36DebugAndroidTest --rerun` runs them on a Gradle managed device instead; check its report, since a dropped emulator can still end in a successful build. Never run them on the phone: they wipe the app's data, and the build refuses to. See [TESTING.md](TESTING.md) for what they cover and how to add one. They don't replace the phone check, and run locally even though CI runs them too.
- **New behaviour comes with its test** (see [Conventions](#conventions)). A PR that adds or changes something a user would notice adds or updates an instrumented test in the same PR.
- **A bug fix comes with a regression test** whenever a test can reproduce the bug: one that fails without the fix and passes with it, in the same PR. Use the fastest layer that shows the bug (see [TESTING.md](TESTING.md#regression-tests)). Make it fail first, by reverting the fix or pinning the old dependency, and say in the PR body that you did. If no test can reproduce the bug (a race with system UI, a hardware quirk), say why in the PR body instead. For a bug fix, this regression test is the test the change needs: it doesn't also need an instrumented test unless the bug only shows in the app or its UI.
- **After every fix** during review, run the unit tests and lint before pushing, then the instrumented suite locally while CI reruns it (if the change touches the app or the build).

## 3. Phone

The app targets any Android 15+ phone. Don't make code depend on one: use the standard Android APIs, treat vendor-specific ones as optional extras, and read sizes from the screen rather than hard-coding them.

Check how the change looks and feels on a real Android 15+ phone if you have one, and say in the PR whether you did. Never run the instrumented tests on it (see § 2).

The rest of this section is **Maintainer** only. The maintainer's test device is a Galaxy S26 Ultra on Android 17 (API 37), connected with wireless adb.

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
  If nothing shows up, wireless debugging is off. Ask the maintainer to turn it on in **Developer options → Wireless debugging**. A new pairing is only needed if the Mac was never paired or the pairing was revoked. In that case, ask for the six-digit code and pair with `$ADB pair <ip>:<pairing-port> <code>`. `mdns services` also lists the pairing port.
- **The phone is shared too.** Other sessions may be testing their build on it. Before any `adb install` (including the post-merge one), message the other sessions on this repo the same way as above (`ListAgents`, then `SendMessage`), say what you're installing, and wait for them to be free. If no other session is running on this repo, go ahead. If one doesn't answer, ask the maintainer. Tell them when you're done.
- **Install and launch:**
  ```bash
  $ADB -s $C install -r app/build/outputs/apk/debug/app-debug.apk
  $ADB -s $C shell input keyevent KEYCODE_HOME
  ```
- **Look before judging:** first check that the phone is unlocked:
  ```bash
  $ADB -s $C shell dumpsys window | grep isKeyguardShowing
  ```
  If it says `true`, ask the maintainer to unlock it. Never try to get past the lock screen. Then take and read a screenshot:
  ```bash
  $ADB -s $C exec-out screencap -p > "$TMPDIR/shot.png"
  sips -Z 1560 "$TMPDIR/shot.png" --out "$TMPDIR/shot-small.png"
  ```
  Keep screenshots outside the repo (as above, or the session scratchpad) so a commit can't pick them up. The S26 Ultra's screen is 1440×3120, and the scaled image is roughly ÷2. Convert coordinates back before tapping.
- **Driving the UI:** `input tap x y`, `input swipe x1 y1 x2 y2 ms` (page swipes) and `input swipe x y x y 900` (long-press) are fine inside Threefold.
- **Crashes:** after installing, check `$ADB -s $C logcat -d -b crash | tail`.
- **Don't change the phone without asking.** That covers system and developer settings (for example `svc power stayon`), widget settings, and data in other apps. If a check opens another app's settings screen, back out with Cancel or Back.
- Some things only the maintainer can judge: swipe feel, haptics, how a widget looks in daylight. Ask them to try those, with a short list of what to check.

## 4. PR

- **Docs:** update the docs the change affects, in the same PR. A PR that changes behaviour without its docs isn't done.

  | When the change touches | Update |
  | --- | --- |
  | Anything a user would notice: a feature, a permission, network use | [README.md](../README.md) (features, permissions and privacy) |
  | Look, layout, type, colour, motion or copy | [DESIGN.md](DESIGN.md) |
  | Scenes: model, rules, signals, override, UI | [SCENES.md](SCENES.md) |
  | Tests, the emulator script or test setup | [TESTING.md](TESTING.md) |
  | The process, conventions, or where code lives (new package, moved files) | this file |
  | Agent rules | [AGENTS.md](../AGENTS.md) |
  | Contributor setup or requirements | [CONTRIBUTING.md](../CONTRIBUTING.md) |

  Docs describe how things work now, not plans; keep plans in issues. The one exception is [SCENES.md § Later](SCENES.md#later), a short list of rule ideas.
- **Commits:** small and descriptive (what changed and why), ending with `Part of #N` or `Closes #N` when there's an issue.
- **Maintainer: no AI attribution, ever.** No `Co-Authored-By: Claude` and no "Generated with Claude", in commits, PR bodies or anywhere else.
- **Push and open the PR** as soon as the change and its docs are done and, unless only docs changed, the build, unit tests and lint pass (§ 2), without waiting for the emulator run or the phone check:
  ```bash
  git push -u origin <branch>
  gh pr create -B main -H <branch> -t "…" -b "…"
  ```
  From a fork, `origin` is your fork, and the PR goes to this repo:
  ```bash
  gh pr create -R alejandrosanchezcabana/ThreefoldLauncher -B main -H <your-user>:<branch> -t "…" -b "…"
  ```
  The body says what changed, how it was checked (unit tests, lint and the instrumented suite, each with its result, and whether it was checked on the phone), whether the docs were updated, and what's left. Checks still running are left unticked and ticked when they pass. It links the issue when there is one, and follows the [PR template](../.github/pull_request_template.md).
- **CI:** GitHub Actions ([`.github/workflows/ci.yml`](../.github/workflows/ci.yml)) runs unit tests, the debug build and lint, plus the instrumented suite on an API 36 emulator, on every PR and every push to `main`, and weekly on `main`. It skips a change only when every changed file is Markdown, under `docs/`, `LICENSE` or an issue template (the workflow's `paths-ignore`). On a PR that changes no app code or build files (`app/`, `gradle/`, the Gradle scripts and properties, the wrapper, `ci.yml`), the emulator job shows as skipped. Otherwise every job that runs must be green before merging: the run takes a few seconds to appear after a push, so wait until `gh pr checks <N> -R alejandrosanchezcabana/ThreefoldLauncher` lists the jobs, then add `--watch`. "No checks reported" right after a push means not queued yet, not "no CI", except on a docs-only PR, which gets no checks. Failed runs keep their reports as artifacts. CI doesn't replace the local run or the phone check.

## 5. Review loop

The maintainer reviews outside contributors' PRs. **Maintainer:** every PR from an agent session is also reviewed by a **fresh subagent**, not from memory of why the code was written.

- **Prompt:** give it the branch and `git -C ~/dev/ThreefoldLauncher fetch -q origin && git -C ~/dev/ThreefoldLauncher diff origin/main...origin/<branch>` (the local `main` in the shared checkout may be stale), describe what the PR does, and list the risky areas to check. Ask it to check that the docs match the change (§ 4), and that a bug fix has a regression test that fails without the fix (§ 2). Ask it to scope strictly to the changed files and lines and to modify nothing. Ask for only real problems as `file:line` + scenario + fix, or exactly "No findings."
- **Fix and repeat:** fix what it finds, run the tests again (§ 2), push, and run **another** fresh review on the updated diff. Repeat until a pass says "No findings."
- **Re-test:** if the fixes change behaviour on the phone, install and look again.
- **Outside the diff:** if something outside the diff looks wrong, ask the maintainer whether to fold it in, split it out or leave it. Don't fix it silently.

## 6. Merge

**Maintainer** only. PRs are squash-merged. Merge from outside any checkout, so `gh` doesn't try to switch the shared folder (or your worktree) to `main`. Then remove your worktree and its branch:

```bash
cd <scratch-dir>
gh pr merge <N> -R alejandrosanchezcabana/ThreefoldLauncher --squash --delete-branch --subject "<title> (#N)" --body "<one line>"
git -C ~/dev/ThreefoldLauncher worktree remove <scratch-dir>/wt-<short-name>
git -C ~/dev/ThreefoldLauncher branch -D <short-name>
```

Then install the merged build on the phone, and update or close the issue. Build it from a fresh detached worktree of `main`, and remove that worktree afterwards:

```bash
git -C ~/dev/ThreefoldLauncher fetch -q origin
git -C ~/dev/ThreefoldLauncher worktree add --detach <scratch-dir>/wt-main origin/main
# copy local.properties, build, install
git -C ~/dev/ThreefoldLauncher worktree remove --force <scratch-dir>/wt-main
```

## Conventions

- **Design:** follow [DESIGN.md](DESIGN.md) for palette, type, shapes, layout and copy.
- **Pure logic in plain Kotlin objects with JVM unit tests.** Examples: `AppIndex`, `FavoritesOrder`, `WidgetIds`, `DotMatrix`, `TemperatureUnit`, `OpenMeteo` parsing, `FeedParser`, `News`, `Backup`. `org.json`, `kxml2` (XmlPullParser) and `kotlinx-coroutines-test` are available in tests.
- **Bugs get a regression test** that fails without the fix; for a bug fix it stands in for the instrumented test below. See [TESTING.md](TESTING.md#regression-tests).
- **Behaviour a user would notice gets an instrumented test.** A new store gets a case in `StoresTest`; a new home-screen flow gets one in `HomeScreenTest`. See [TESTING.md](TESTING.md).
- **Storage:** DataStore Preferences with a `ReplaceFileCorruptionHandler`, reads through `resilient()` (`data/Resilient.kt`), and writes that catch `IOException`. Never crash the home screen on storage errors.
- **Activity starts:** guard every one (`ActivityNotFoundException`, `SecurityException`). A launcher must not crash.
- **UI text:** comes from `strings.xml` and goes through `cased()` with the look's `letterSpacing`, so the Industrial caps style applies everywhere. `LookTheme` provides the look to Material components too.
- **Default style:** Industrial, for both the clock and the look. Widgets keep 20dp rounded corners (`WIDGET_SHAPE`) in every look.
- **Shell:** in zsh, never name a variable `path`. It's tied to `$PATH` and breaks every command after it.

## Where things are

| Area | Path |
| --- | --- |
| Activity, add-widget and settings flows | `app/src/main/java/app/threefoldlauncher/MainActivity.kt` |
| Pager, Main page, search, A-Z rail, page fling, tag chips and the tag view, scene signals (clock, Android Auto, place tracking) | `home/` |
| App list, icons, app shortcuts | `apps/` |
| Favorites ordering | `favorites/` |
| Favorites storage and groups, scene logic and editors, location for place rules | `scenes/` (see [SCENES.md](SCENES.md)) |
| App tags: grouping, storage, tags sheet | `tags/` |
| Clock layouts, dot matrix, date and weather header | `clock/`, `weather/` |
| Now-playing strip and media session watching | `media/` |
| Notification dots listener | `notifications/` |
| Style enums, looks, theme, style picker | `style/` |
| Wallpapers: drawn designs, follow-theme live wallpaper, News blur, photo crop | `wallpaper/` |
| Widget host, row/page layout, picker and its search, previews, settings | `widgets/` |
| News page, feed parser, feed settings, background refresh | `news/` |
| Storage helpers (`resilient()`), settings export and import | `data/` |
| Brand colour scheme and theme, test tags | `ui/` |
| Instrumented tests, emulator script | `app/src/androidTest/`, `scripts/emulator.sh`, `docs/TESTING.md` |
| Open work and milestones | GitHub issues (milestones are #1–#5) |
