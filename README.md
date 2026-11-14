<p align="center">
  <img src="docs/icon.svg" width="120" alt="ControlCenter icon: the letter C in a dot matrix, one red dot">
</p>

<h1 align="center">ControlCenter</h1>

<p align="center">A personal, minimalist Android launcher. Quiet, precise and readable at a glance.</p>

ControlCenter is a Niagara-inspired home screen for one phone, a Samsung Galaxy S26 Ultra. It's sideloaded over adb and isn't published on the Play Store.

## What it does

- **Three pages:** News on the left, Main in the middle, Widgets on the right. Home and Back always return to Main.
- **More pages:** "Add page" (a widget page's long-press menu, or under an empty page's add tile) adds a full-page widget stack to the right. An empty added page can be removed. With more than three pages, small dots at the bottom show where you are.
- **Main page:**
  - A clock header with the full date and the weather (Open-Meteo). The clock opens the clock app, the date opens the calendar, and the weather opens the weather app.
  - A widget row: widgets side by side in narrow, half or wide spots, with swipeable stacks.
  - Favorites near the thumb, a search field, and an A-Z rail into the full app list, including work profile and Private Space apps.
  - Long-press an app for its shortcuts (like "New chat" or "Navigate home"), then favorite, reorder, app info or uninstall.
  - Notification dots: a small accent dot after apps with unread notifications, once notification access is on (style sheet, "Notification dots").
  - Media controls: while something plays (or is paused), its title and artist sit under the clock with play/pause, and previous and next when the app can skip. Tapping the title opens the app. It uses the same notification access.
- **Widgets page:** a full-page widget stack. A picker with previews, and each widget's own settings (opacity, colours), so widgets can match each other.
- **News page:** a built-in RSS/Atom reader with configurable feeds and an hourly refresh.
- **Styles:** six clock styles and six launcher looks. Industrial is the default. App icons in favorites and the list can be in colour, mono (themed shapes in the text colour) or off.
- **Wallpapers:** eleven industrial designs drawn at the phone's full resolution, any photo of your own (scaled to fill and centre-cropped), or the system wallpaper screen. Each goes on the home screen, the lock screen or both. Long-press the clock to find them with the styles.

## Design

The look is **industrial minimalism**: dot-matrix numerals, hairline technical rules, small monospace capitals and one red accent, set straight on the wallpaper.

| Colour | Value | Use |
| --- | --- | --- |
| Brand navy | `#0B1020` | Icon background |
| Brand white | `#F2F2F2` | Icon mark |
| Accent red | `#E5322D` | Live, selected or actionable, one per control |

The icon is the letter C in the clock's 5×7 dot matrix. The unlit dots stay faintly visible, and the end of the top stroke is the red dot. It's an adaptive icon with a monochrome layer for themed icons. [`docs/icon.svg`](docs/icon.svg) is an export of the same vector for this page.

The full guidelines are in [docs/DESIGN.md](docs/DESIGN.md): principles, the mark, colour, type, shape, layout, motion and copy.

## Status

M0 (project setup), M1 (launcher basics) and M3 (weather and news) are working on the phone. The first part of M2 (pager and widgets) is in. Open work is tracked in [GitHub issues](https://github.com/alejandrosanchezcabana/ControlCenter/issues). Scope and milestones are in [docs/PLAN.md](docs/PLAN.md).

## Build

**Stack:** Kotlin, Jetpack Compose, Material 3, DataStore and WorkManager. Min and target SDK are 35 and 37.

The build uses Android Studio's bundled JDK 21. From the repo root:

```bash
export JAVA_HOME="$HOME/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`. Install it on a paired device:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Working on it

[docs/WORKFLOW.md](docs/WORKFLOW.md) covers the full loop: issue, a branch in your own worktree, build with tests and lint, check on the phone over wireless adb, PR, review until clean, then squash-merge. [docs/HANDOFF.md](docs/HANDOFF.md) has the background for a new session.
