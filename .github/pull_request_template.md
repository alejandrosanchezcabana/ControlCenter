Closes # <!-- the issue, if there is one -->

**What changed and why**


**How it was checked**

Build and tests (skip both for a docs-only change):
- [ ] `./gradlew testDebugUnitTest assembleDebug lintDebug` passes, lint has 0 errors
- [ ] `scripts/emulator.sh test` passes
- [ ] New behaviour a user would notice has an instrumented test
- [ ] Checked on a real device (which one?), or not needed
- [ ] Docs updated where the change affects them (README, `docs/`)
