<p align="center">
  <img src="docs/icon.svg" width="120" alt="Threefold Launcher icon: three white panels on navy, one red dot">
</p>

<h1 align="center">Threefold Launcher</h1>

<p align="center">A minimalist, text-first Android launcher. Quiet, precise and readable at a glance.</p>

Threefold Launcher is a home screen for Android 15 and newer. It puts your favorite apps, the time and the things you check most within thumb reach, and keeps everything else one search away. There's no dock, no account and no ads.

It isn't on the Play Store yet: you build it from source and install it with adb.

## Features

- **Three pages:** News on the left, Main in the middle, Widgets on the right. Home and Back always return to Main. You can add more widget pages to the right; dots at the bottom show up once there are more than three pages.
- **Main page:**
  - A clock header with the full date and the weather. Tap any of them to open its app.
  - Media controls under the clock while something plays, and for a couple of minutes after it's paused: play/pause, skip when the app allows it, and the title opens the app.
  - A widget row of narrow, half or wide spots, with swipeable stacks.
  - Favorites in thumb reach, a search field and an A-Z rail into the full app list, work profile and Private Space included.
- **Apps:** long-press for shortcuts, favorite, reorder, app info or uninstall. Notification dots mark apps with unread notifications. Tags group apps and show as chips in the list; tap one to see its apps.
- **Scenes:** favorites that change with the time of day, Android Auto or a place. See [docs/SCENES.md](docs/SCENES.md).
- **Widgets page:** a full-page widget stack, with a searchable picker and per-widget settings (opacity, colours).
- **News page:** a built-in RSS/Atom reader with configurable feeds and an hourly refresh.
- **Styles:** seven clock styles and six looks, Industrial by default. App icons in colour, mono or off.
- **Wallpapers:** three quiet drawn designs or a photo of your own, for the home screen, the lock screen or both. A design can follow dark and light mode on the home screen. Five bold designs (Signal, Scope, Sun, Meter and Livery) follow it too, and fit their big shape into the space between your widgets and favorites. Long-press the clock to find them, along with the system picker.
- **Settings backup:** export favorites, scenes, tags, feeds, style and the wallpaper design to a file from About, and import them again, on this phone or another. Widgets aren't included.

## Permissions and privacy

Threefold has no account, no analytics and no server of its own. It only goes online for:

- **Weather:** from [Open-Meteo](https://open-meteo.com), using a coarse location.
- **News:** the RSS/Atom feeds you turn on, and their article pictures.

Everything else stays on the device. A settings export is a plain JSON file saved wherever you choose. It includes your scenes' places, so keep it somewhere private. Some features ask for a permission when you first use them:

| Permission | Used for |
| --- | --- |
| Notification access | Notification dots and media controls. Turn on "Notification dots" in the style sheet to open the system screen. |
| Approximate location | Weather. |
| Precise location | Scenes with a place rule, asked for when you add the first place. |
| Widget access | Adding a widget. Android asks when you add one, and offers to always allow it. |

## Install

You need JDK 21 (Android Studio's bundled one works), the Android SDK and an Android 15+ phone with USB or wireless debugging turned on.

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

If `java` isn't on your PATH, point `JAVA_HOME` at Android Studio's JDK first. On macOS:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
```

Then press Home and pick Threefold as the default home app.

## Design

Industrial minimalism: dot-matrix numerals, hairline rules, small monospace capitals and one red accent, set straight on the wallpaper.

| Colour | Value | Use |
| --- | --- | --- |
| Brand navy | `#0B1020` | Icon background |
| Brand white | `#F2F2F2` | Icon mark |
| Accent red | `#E5322D` | Live, selected or actionable, one per control |

The icon is three panels, one for each of the three main pages (News, Main, Widgets): the centre one taller and brighter, with a red dot under it. It's an adaptive icon with a monochrome layer for themed icons; [`docs/icon.svg`](docs/icon.svg) is the same vector for this page.

Full guidelines: [docs/DESIGN.md](docs/DESIGN.md).

## Built with

Kotlin, Jetpack Compose, Material 3, DataStore and WorkManager. Min SDK 35, target SDK 37.

## Contributing

Bug reports, ideas and pull requests are welcome. Start with [CONTRIBUTING.md](CONTRIBUTING.md), which covers setup, the tests every change needs and how to open a pull request. Please follow the [code of conduct](CODE_OF_CONDUCT.md), and report security problems privately as described in [SECURITY.md](SECURITY.md).

## License

[Apache License 2.0](LICENSE).
