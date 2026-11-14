# Handoff

Context for picking this project up in a new session (e.g. Claude Code). Read this, then `PLAN.md`.

## Status (2026-11-14, evening)

- **Original plan:** M0 to M3 are done and closed. Of M4, added pages and the page indicator are done, and the polish pass is in progress (#5). From the "later" list, media controls are done and only icon packs remain.
- **Built beyond the plan:**
  - styles and looks, with Industrial as the default
  - the dot-matrix icon and docs/DESIGN.md
  - wallpapers (designs, photos, system picker) and text that follows them
  - app icons (Colour, Mono or Off)
  - app shortcuts
  - notification dots
  - widget row heights
  - widget picker search
- **Where things stand:** [PLAN.md](PLAN.md) describes the launcher as built, and the GitHub issues list what's open.

**How to work:** see [WORKFLOW.md](WORKFLOW.md). It covers issue, branch, build, phone, PR, the review loop and merge.

The rest of this file is the original scoping context.

## Who / what

- Owner: Alex, Mac (Apple Silicon, macOS), repo cloned at `~/dev/ControlCenter` (remote `git@github.com:alejandrosanchezcabana/ControlCenter.git`, SSH).
- Goal: personal Android launcher, Niagara-inspired, local only (sideload via adb, no Play Store).
- Device: Samsung Galaxy S26 Ultra, latest Android / One UI.
- Preferences: simplicity, minimalist look, short answers, Kotlin + Compose is fine.

## Decisions made

- Three pages, fixed by default: News (left), Main (center, start page), Widgets (right). More pages can be added to the right later; page indicator shown only when more than 3 pages. No dock.
- Main page: native date + weather pill (Open-Meteo, replaces Google At a Glance), compact row of hosted widgets, then favorites list with A-Z scroller. Phone, Camera, Spotify, browser, WhatsApp, Claude are all favorites (no dock; Claude is a plain app shortcut, not a widget).
- Widgets page: one full-screen stack (Google Calendar personal, Outlook Agenda work, Google Finance watchlist), filling the page down to the bottom edge.
- Stack navigation: horizontal swipe (Alex's habit on Samsung), nested pager with edge handoff to the page pager; dots on the stack. Fallback: vertical swipe inside stacks.
- News: own RSS/Atom reader, feed list configurable in settings (sources undecided, "keep it open"). Google Discover is not available to third-party launchers.
- No gestures needed.

## Reference: current Samsung home screens (from screenshots)

- Main: date pill with weather (17C, partly sunny), activity rings widget (steps/time/calories), two circular gauge widgets (Samsung battery, values 59 and 52), a Claude widget, bottom dock with Phone, Camera, Spotify, browser, WhatsApp. Alex also keeps a Google Health + Duolingo stack on this screen.
- Right page: Google Finance "Your watchlist" widget filling the screen from below the status bar to just above the page indicator; header with updated time and refresh, large main quote (IBM), sparkline, 2-column grid of tickers (INTC, NVDA, ORCL, GOOG, SPCX, S&P 500, AMZN, MSFT, IBEX 35, AAPL). Wallpaper: dark navy with a mountain.

## Environment findings

- `~/.android`, `~/.gradle`, `~/AndroidStudioProjects` already exist on the Mac, so Android Studio (and possibly an SDK) may already be installed. Check before installing anything.
- `~/dev/ControlCenter` contains an Apache-style LICENSE, README.md and docs/. Repo name is generic ("ControlCenter") while the content is the launcher; Alex hasn't decided whether to rename.
- The cloud chat session could not create GitHub repos or push (no SSH, repo creation blocked), so commits were made locally on the Mac and need `git push` from Alex's terminal. If pushing from a session fails the same way, ask Alex to push.
- git on the Mac through the sandboxed shell leaves `.lock` files because deleting is not permitted without approval; they were renamed to `.git/stale-*`. Alex can delete those.

## Risks to test first (M2)

- Outlook and Finance widgets resizing to full page (use `AppWidgetHostView.updateAppWidgetSize`).
- Samsung battery gauge widgets in a third-party host.
- Nested horizontal swipe handoff feeling janky.

## Next steps

1. M0: check/install Android Studio, enable Developer options and wireless debugging on the S26, create the Compose project in this repo, run it on the phone.
2. M1: set as default home, app list, favorites, A-Z scroller, search.
3. M2: pager + `WidgetStack`, test the real widgets.
