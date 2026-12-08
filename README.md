<p align="center">
  <img src="docs/icon.svg" width="120" alt="ControlCenter icon: a dial of white dots on navy, one red">
</p>

<h1 align="center">ControlCenter</h1>

<p align="center">A personal, minimalist Android launcher. Quiet, precise and readable at a glance.</p>

A text-first home screen for any phone on Android 15 or newer. It's developed and tested on a Samsung Galaxy S26 Ultra, and uses Samsung extras (such as Samsung widgets' own settings screens) only when they're there. It's sideloaded over adb, not published on the Play Store.

## Features

- **Three pages:** News on the left, Main in the middle, Widgets on the right. Home and Back always return to Main. More widget pages can be added to the right; dots at the bottom show up once there are more than three.
- **Main page:**
  - A clock header with the full date and the weather (Open-Meteo). Each opens its own app.
  - Media controls under the clock while something plays or is paused: play/pause, skip when the app allows it, and the title opens the app. They need notification access: the "Notification dots" switch in the style sheet opens the system screen to grant it.
  - A widget row of narrow, half or wide spots, with swipeable stacks.
  - Favorites in thumb reach, a search field and an A-Z rail into the full app list, work profile and Private Space included.
- **Apps:** long-press for shortcuts, favorite, reorder, app info or uninstall. Notification dots mark unread apps, with the same notification access. Tags group apps and show as chips in the list; tap one to see its apps.
- **Scenes:** favorites that change with the time, Android Auto or a place. See [docs/SCENES.md](docs/SCENES.md).
- **Widgets page:** a full-page widget stack, with a searchable picker and per-widget settings (opacity, colours).
- **News page:** a built-in RSS/Atom reader with configurable feeds and an hourly refresh.
- **Styles:** nine clock styles and six looks, Industrial by default. App icons in colour, mono or off.
- **Wallpapers:** ten drawn designs or a photo of your own, for the home screen, the lock screen or both. On the home screen a design can also follow dark and light mode. The system picker is there too. Long-press the clock to find them.

## Design

Industrial minimalism: dot-matrix numerals, hairline rules, small monospace capitals and one red accent, set straight on the wallpaper.

| Colour | Value | Use |
| --- | --- | --- |
| Brand navy | `#0B1020` | Icon background |
| Brand white | `#F2F2F2` | Icon mark |
| Accent red | `#E5322D` | Live, selected or actionable, one per control |

The icon is a dial of dots: twelve hours round a centre, faint minute dots between, and 2 o'clock in red. It's an adaptive icon with a monochrome layer for themed icons; [`docs/icon.svg`](docs/icon.svg) is the same vector for this page.

Full guidelines: [docs/DESIGN.md](docs/DESIGN.md).

## Status

Milestones M0 to M4 in [docs/PLAN.md](docs/PLAN.md) are done, along with scenes, tags, wallpapers and more. Open work is in [GitHub issues](https://github.com/alejandrosanchezcabana/ControlCenter/issues).

## Build

Kotlin, Jetpack Compose, Material 3, DataStore and WorkManager. Min SDK 35, target SDK 37. The build uses Android Studio's bundled JDK 21:

```bash
export JAVA_HOME="$HOME/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Contributing

[docs/WORKFLOW.md](docs/WORKFLOW.md) covers the loop: issue, a branch in your own worktree, build with tests and lint, check on the phone, PR, review until clean, squash-merge. [docs/HANDOFF.md](docs/HANDOFF.md) has background for a new session.
