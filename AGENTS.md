# ControlCenter

Instructions for coding agents working in this repo. `CLAUDE.md` only imports this file, so edit this one.

Personal Android launcher (Kotlin + Compose) for any Android 15+ phone, tested on Alex's Galaxy S26 Ultra. Sideloaded, no Play Store. Keep it device-agnostic: vendor-specific features (Samsung or other) are optional extras with a standard fallback, and nothing assumes one screen size.

**Before changing anything, read [docs/WORKFLOW.md](docs/WORKFLOW.md) and follow it.** In short:
1. Open an issue, and a branch in **your own git worktree**. Other sessions share `~/dev/ControlCenter`, so never edit there and never touch their changes.
2. Build, unit tests and lint, then the instrumented tests on an emulator (`scripts/emulator.sh test`). All are required for any change to the app or build; only docs-only changes skip them.
3. Install on the phone over wireless adb and check it.
4. Open a PR.
5. Run fresh-subagent reviews until one says "No findings".
6. Squash-merge.

Issues, commits, pushes and merging reviewed PRs don't need a separate yes. Never push to `main` directly. Never add AI attribution anywhere.

For look and feel, follow [docs/DESIGN.md](docs/DESIGN.md). Open work is in the GitHub issues.
