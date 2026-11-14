# Android Launcher

Personal, minimalist Android launcher inspired by Niagara Launcher. Local-only (sideloaded via adb), no Play Store.

**Target device:** Samsung Galaxy S26 Ultra, latest Android.
**Stack:** Kotlin, Jetpack Compose, Material 3, Room, DataStore, WorkManager, OkHttp.

See [docs/PLAN.md](docs/PLAN.md) for scope, design decisions, and milestones.

## Status

M0 in progress: project scaffolded and building; next is pairing the S26 and running it there.

## Build

Uses Android Studio's bundled JDK (21). From the repo root:

```bash
export JAVA_HOME="$HOME/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`. Install on a paired device with `adb install -r app/build/outputs/apk/debug/app-debug.apk`.
