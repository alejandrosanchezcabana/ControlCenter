Closes # <!-- the issue, if there is one -->

**What changed and why**


**How it was checked**

Leave a check unticked while it's still running, and tick it when it passes.

- [ ] Docs updated where the change affects them (README, `docs/`)
- [ ] CI jobs that run are green (a docs-only PR has none)

App or build changes only (skip these for a docs-only change):
- [ ] `./gradlew testDebugUnitTest assembleDebug lintDebug` passes, lint has 0 errors
- [ ] `scripts/emulator.sh test` passes
- [ ] New behaviour a user would notice has an instrumented test (a bug fix's regression test can stand in)
- [ ] A bug fix has a regression test that fails without the fix, or the body says why none can
- [ ] Checked on a real device (which one?), or not needed
