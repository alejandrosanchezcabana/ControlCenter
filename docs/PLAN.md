# Plan

What ControlCenter is meant to be, how it's built, and where it stands. The look is in [DESIGN.md](DESIGN.md), and the way of working is in [WORKFLOW.md](WORKFLOW.md).

## Goals

- A simple, minimalist launcher (Niagara-style), built on my own decisions.
- Three fixed pages: **News** (left), **Main** (centre, start page) and **Widgets** (right). More widget pages can be added to the right. A page indicator appears only when there are more than three pages.
- Runs on any Android 15+ phone. Vendor extras, such as Samsung's widget settings screens, are used when present and never required.
- No gestures required, and no dock. Phone, Camera, Spotify, the browser, WhatsApp, Claude and so on live in the favorites list.

## Pages

### Main (centre)

From top to bottom:

1. **Clock header:** the clock, the full date ("Saturday 14th of November") and the weather from Open-Meteo, with coarse location. Tapping them opens the clock, calendar and weather apps. It replaces Google At a Glance. There are six clock styles, and Industrial is the default.
2. **Widget row:**
   - Hosted widgets sit side by side in narrow, half or wide spots.
   - Each spot is a swipeable stack.
   - The row is short, medium or tall.
3. **Favorites list:**
   - It's text-first, with Colour, Mono or no icons.
   - Favorites are pinned and reorderable.
   - It has an A-Z rail into the full app list (including work profile and Private Space) and search.
   - Long-press shows the app's shortcuts and actions.
   - A dot marks apps with unread notifications.

### Widgets (right), and added pages

The Widgets page is one full-page widget stack. It's meant for Google Calendar (personal), Outlook Agenda (work) and Google Finance (watchlist), and it fills the page to the bottom edge.

Added pages, created with "Add page", are more stacks of the same kind to its right. An empty added page can be removed.

### News (left)

The launcher's own RSS/Atom reader. The feed list is configurable in its settings: feeds can be added, removed, reordered and switched on or off. Articles are cached locally and refreshed hourly in the background.

## Look

- **Default look:** industrial minimalism, the "Industrial" look and clock. See [DESIGN.md](DESIGN.md).
- **Style sheet** (long-press the clock):
  - six clock styles
  - six launcher looks
  - icons (Colour, Mono or Off)
  - notification dots (needs notification access)
  - wallpapers: eleven designs drawn in code, any photo, or the system picker
- **Text colour:** the launcher draws no background, and its text follows the wallpaper, light or dark.

## Architecture

- **Shell:** a home activity (`MAIN` + `HOME` + `DEFAULT`, `singleTask`) with a `HorizontalPager`. Home and Back return to Main.
- **Apps:** `LauncherApps` across profiles, updated live on install and uninstall. Shortcuts come from `LauncherApps.getShortcuts` and need the HOME role.
- **Widget host:** `AppWidgetHost` hosted in Compose (`AndroidView`), with a reusable stack (`WidgetCell`) that has position dots.
  - Each widget gets its size through `updateAppWidgetSize`.
  - Binding and configuration follow the system flow.
  - Samsung's own widget settings screens are found through their metadata.
  - The long-press menu covers settings, add, add beside, widths, heights, move, add page and remove.
- **Stack navigation:** horizontal swipe in a pager nested in the page pager. At the first or last widget, the swipe hands off to the page pager.
- **Data:**
  - DataStore Preferences holds settings, favorites, widget placements (row, page, extra pages, widths and height), styles and the feed list. Every read is crash-proofed (`resilient()` and corruption handlers).
  - Cached articles live in `news_cache.json`, written atomically.
  - There's no Room: the data is small, and this avoids a KSP setup.
- **Background:** WorkManager refreshes the feeds hourly.
- **Notifications:** a `NotificationListenerService` records only which apps have notifications, never their content.
- **Wallpaper:** `WallpaperManager` sets the designs and photos. The launcher's text and bar icons follow the wallpaper's `HINT_SUPPORTS_DARK_TEXT`.

## Milestones

1. **M0 - Setup:** Android Studio, wireless debugging to the S26, empty app running. Done.
2. **M1 - Launcher basics:** default home, app list, favorites, A-Z rail, search. Done.
3. **M2 - Pager and widget host:** three pages, widget stacks with widths and heights, and the real widgets tested (Outlook, Finance, Calendar, Samsung gauges, activity rings, Health, Duolingo), plus the nested swipe. Done.
4. **M3 - Weather and news:** the Open-Meteo header and the RSS reader with settings. Done.
5. **M4 - Extras:** added pages with an indicator, and a polish pass. Done.
6. **Done along the way:**
   - styles and looks
   - the Industrial design and the app icon
   - wallpapers, with text that follows them
   - app icons
   - app shortcuts
   - notification dots
7. **Later:** media controls are done. Icon packs remain. Mono icons may cover what icon packs were for, but that's not decided.
8. **Scenes:** favorites that change with time, Android Auto and place. Done. See [SCENES.md](SCENES.md).

## Risks (from the start, now settled)

- **Outlook and Finance widgets not resizing to a full page:** they resize fine.
- **Samsung gauge widgets misbehaving in a third-party host:** they work, and their settings screens are reachable.
- **A janky nested swipe handoff:** Alex finds it smooth.
