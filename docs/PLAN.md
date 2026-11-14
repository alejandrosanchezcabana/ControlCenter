# Plan

## Goals

- Simple, minimalist look (Niagara-style), my own decisions.
- Three fixed pages by default: **News** (left), **Main** (center, start page), **Widgets** (right).
- Option to add more pages to the right later; a page indicator appears only when there are more than 3 pages. No indicator otherwise.
- No gestures required.
- No dock: Phone, Camera, Spotify, browser, WhatsApp, Claude, etc. live in the favorites list.

## Pages

### Main (center)
Top to bottom:
1. Native date + weather pill (Open-Meteo, coarse location). Replaces Google At a Glance.
2. Compact widget row (hosted widgets): activity rings, Samsung battery gauges, and a stack (Google Health + Duolingo).
3. Favorites list (Niagara-style, text-first) with A-Z scroller and search. Favorites are pinned and reorderable.

### Widgets (right)
One full-screen widget stack: Google Calendar (personal), Outlook Agenda (work), Google Finance (watchlist).
The stack gets the full page area (down to the bottom edge, since there is no dock).

### News (left)
Own feed reader. User-configurable list of RSS/Atom URLs (add, remove, reorder) in a settings screen. Cached locally, refreshed in the background. Topic filters later.

## Architecture

- **Shell:** Home activity (`MAIN` + `HOME` + `DEFAULT` intent filter, `singleTask`), `HorizontalPager` with a page list stored in settings. Home press returns to Main.
- **Apps:** `LauncherApps` for the app list, live updates on install/uninstall.
- **Widget host:** `AppWidgetHost` wrapped in Compose `AndroidView`; one reusable `WidgetStack` component. Size passed via `updateAppWidgetSize` so widgets pick the right layout. Widget IDs persisted in Room. System bind dialog is shown once per widget. Long-press menu for add/remove/resize.
- **Stack navigation:** horizontal swipe (matches Samsung muscle memory), implemented as a nested pager inside the page pager; at the first/last widget the gesture hands off to the outer pager. Small dots on the stack show position. Fallback if janky: vertical swipe inside stacks only.
- **Data:** DataStore (settings, widget placements, feed list); cached articles in a small JSON file (`news_cache.json`, written atomically). No Room: the data is small and this avoids a KSP setup.
- **Background:** WorkManager for feed refresh.
- **Wallpaper:** transparent launcher background, system wallpaper shows through.

## Milestones

1. **M0 - Setup:** Android Studio on the Mac, wireless debugging to the S26, empty app running.
2. **M1 - Launcher basics:** become default home; app list, favorites, A-Z scroller, search.
3. **M2 - Pager + widget host (riskiest):** three pages, `WidgetStack`, test the real widgets (Outlook, Finance, Samsung gauges, Health, Duolingo) and the nested-swipe handoff.
4. **M3 - Weather + news:** Open-Meteo pill, RSS feed with settings.
5. **M4 - Extras:** add-pages option with indicator, polish.
6. Later: notification badges, media controls, shortcuts, icon packs.

## Risks

- Outlook and Finance widgets not resizing to full page.
- Samsung gauge widgets behaving oddly in a third-party host.
- Nested horizontal swipe handoff feeling janky.

## Open questions

- Which news sources to start with (configurable, so can change later).
