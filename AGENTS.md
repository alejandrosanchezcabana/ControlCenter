# Threefold Launcher

Instructions for coding agents working in this repo. `CLAUDE.md` only imports this file, so edit this one.

A minimalist Android launcher (Kotlin + Compose) for any Android 15+ phone. Sideloaded, no Play Store. Keep it device-agnostic: vendor-specific features are optional extras with a standard fallback, and nothing assumes one screen size.

**Before changing anything, read [docs/WORKFLOW.md](docs/WORKFLOW.md) and follow it.** In short:

1. Open an issue and a branch off `main`. An outside contributor's small obvious fix may skip the issue.
2. Make the change and update the docs it affects, in the same PR (the table in WORKFLOW.md § 4 says which).
3. Build, unit tests and lint. A docs-only change skips this, the emulator run and the phone check.
4. Once they pass, open a PR that follows the template, with the checks still running left unticked, so CI's emulator job starts when the change touches the app or the build.
5. Meanwhile run the instrumented tests on an emulator (`scripts/emulator.sh test`) and check on a real phone if one is available. Never run the instrumented tests on a phone.
6. Tick each check in the PR as it passes. Build, unit tests, lint and instrumented tests are all required for any change to the app or build; only docs-only changes skip them.

Never push to `main` directly. For look and feel, follow [docs/DESIGN.md](docs/DESIGN.md). Open work is in the GitHub issues.

## Outside contributors' agents

You're working on a fork. Steps 1–6 apply; skip everything WORKFLOW.md marks **Maintainer**. The maintainer reviews and merges your PR. See [CONTRIBUTING.md](CONTRIBUTING.md).

## The maintainer's agent sessions

- **Your own worktree:** other sessions share `~/dev/ThreefoldLauncher`, so never edit there and never touch their changes.
- **Phone:** install on the test phone over wireless adb and check it, as WORKFLOW.md § 3 describes.
- **Review and merge:** run fresh-subagent reviews until one says "No findings", then squash-merge.
- **Standing yes:** issues, commits, pushes and merging reviewed PRs don't need a separate yes.
- **No AI attribution anywhere.**
