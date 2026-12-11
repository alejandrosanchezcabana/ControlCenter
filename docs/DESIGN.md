# Design guidelines

Threefold is a minimalist launcher. The design goal is a home screen that feels like a well-made instrument: quiet, precise and readable at a glance, with the wallpaper doing most of the colour work.

The style is **industrial minimalism**, in the tradition of Dieter Rams-era Braun and of current Nothing and Teenage Engineering hardware. It uses dot-matrix numerals, hairline technical rules, small monospace capitals and a single red accent. In code it is the **Industrial** look and clock (`style/Styles.kt`), and it's the default.

## Principles

1. **Wallpaper first.** The launcher draws no background of its own. Text and marks sit directly on the wallpaper. There are three exceptions. The Default, Compact and Large looks tint a pill behind the search field (`SearchStyle.Pill`); Light, Serif and Industrial use an underline instead (Industrial's has end ticks). The News page blurs the wallpaper behind its headlines and lays a contrasting scrim over it (dark under light text, light under dark text) as it swipes in (`wallpaper/WallpaperBlur.kt`), so long text stays readable. On a wallpaper the launcher can't see, the clock header sits on a plate (see **Text colour** under Wallpapers). Otherwise text is light on dark wallpapers, dark on light ones: the wallpaper decides, through its own colour hint (`WallpaperColors.HINT_SUPPORTS_DARK_TEXT`), or stretch by stretch when the launcher set the picture itself.
2. **One accent.** Red is the only colour the launcher's interface adds. It marks what's live (the clock's dot, or its colon or current hour in the Transit, HUD and Departure board styles, an app's notification dot), what's selected (the current stack dot, the touched letter, radio buttons) and the one main action on a screen (its primary button, a focused text field, which come from Material `primary`). Each control has at most one red mark, and each sheet or dialog at most one red button. Back, secondary actions and a Delete that asks first are ink, not red. Red is never decoration in the interface. The bundled wallpapers are artwork, not interface, and follow their own rule (see Wallpapers).
3. **Instrument, not app.** Information looks measured: dot-matrix digits, tick-marked rules, aligned columns, no ornament.
4. **Less, but better.** Each element earns its place. When in doubt, leave it out or make it smaller.
5. **One hand.** Primary actions sit low: search, favorites and the A-Z rail are in thumb reach. The top of the screen is for reading.
6. **Every surface the same.** The look reaches the clock, lists, menus, sheets, hints and buttons alike, through `LookTheme` and `cased()`.

## Name and mark

- **Name:** Threefold Launcher in full (store listing, README title), Threefold for short (the home-screen label and running text). Threefold is one word with a capital T. In the Industrial UI it's set in capitals: THREEFOLD.
- **Mark:** **three panels**, one for each page: News, Main and Widgets. The centre panel is taller and full white; the side panels are shorter and dimmed. One red dot sits under the centre panel.
- **App icon:** an adaptive icon.
  - **Background:** brand navy.
  - **Foreground:** the mark, centred in the 66dp safe zone of the 108dp canvas: panels 8dp wide with 3dp corners and 5dp gaps, the sides 20dp tall at 55% white, the centre 30dp tall, and a red dot of radius 2dp under it, with a 4dp gap. Panels and dot together are centred vertically.
  - **Monochrome layer:** the same panels and dot for Android's themed icons, the side panels kept at 55% alpha.
  - **Files:** `res/drawable/ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`, `res/mipmap-anydpi/ic_launcher.xml`.
- **Don't:** add a frame, outline, gradient, shadow or second colour to the mark, or set it in a typeface. It's always the three panels and the dot.

## Colour

| Token | Value | Use |
| --- | --- | --- |
| Brand navy | `#0B1020` | Icon background, ink on light wallpapers, and the base of the dark sheets, menus and dialogs. The launcher itself stays transparent. |
| Brand white (paper) | `#F2F2F2` | The icon mark, ink on dark wallpapers, and the base of the light sheets, menus and dialogs. |
| Faint | content colour (`onBackground`) at 12% (9% below a 7dp dot pitch) | Unlit dot-matrix dots |
| Secondary text | content colour at 60–85% | Date, weather, section letters, hints |
| Hairline | content colour at about 18–50% (section-letter rules ≈18%, search underline and default `TickRule` 50%) | Tick rules, search underline |
| Day bar | content colour for past hours, 18% for later ones | The HUD clock's hour segments |
| Accent red | `#E5322D` | Live, selected or actionable: the clock's dot (or its colon or current hour, per style), the active A-Z letter, the current stack dot, selected radio buttons, and Material `primary`: a screen's one main action and focused text fields |

- The palette is defined in `res/values/colors.xml`, and in code as `Brand` (`ui/theme/BrandColors.kt`; `IndustrialRed` is `Brand.Red`).
- **One scheme, never the wallpaper's.** `brandColorScheme` sets every Material colour role, in a light scheme (navy ink, paper surfaces) for light wallpapers and a dark one (paper ink, navy surfaces) for dark ones. Every look uses it; the wallpaper only decides light or dark. There is no dynamic (Material You) colour.
  - `primary` is the red: the main action, selected radios, focused fields.
  - `secondary` and `tertiary` are ink. Their containers are a muted ink tone (a slider's unfilled track, the time picker's AM/PM), so they never outweigh the red.
  - `error` is the red too, kept for destructive confirmations.
  - `surfaceContainer` roles are navy or paper tones, so sheets, menus and dialogs never take a wallpaper tint.
- **Button roles** (`ui/Buttons.kt`), one red button per sheet or dialog at most:

  | Role | Looks | Examples |
  | --- | --- | --- |
  | Primary | `TextButton`, `primary` (red) | Add or Save in a dialog, Add in a text-entry row, Set as default home |
  | Quiet | `QuietButton`, ink at 85% | Back (‹ Scenes, ‹ About), Cancel, Add time, Add place, Start, End, Edit scenes, Feeds, Add page, the ⋯ handle, Delete scene |
  | Destructive | `DestructiveButton`, `error` (red), only in the confirmation dialog | Delete when confirming a scene's deletion, Replace when confirming a settings import |

  A Delete always asks first, and only the confirming button is red. Selected chips are filled with the ink colour, with their text in the surface colour (`inverseSurface` and `inverseOnSurface`), not red.
- Status and system bars never get a scrim. Their icons follow the text: light (`SystemBarStyle.dark`) on dark wallpapers, dark (`SystemBarStyle.light`) on light ones. On a picture the launcher measured, each bar follows its own end of the picture.
- Widgets bring their own colours. Encourage matching them through **Widget settings** (opacity, colours) rather than painting over them.

## Type

- **UI labels:** monospace capitals with letter spacing (1.5sp for lists, 2sp for the clock's date and weather). The source strings stay in sentence case, and `cased()` uppercases them per locale.
- **Clock numerals:** the 5×7 dot matrix (`clock/DotMatrix.kt`), never a font. Dots have a radius of 0.36 of the pitch. Unlit dots are 12%, or 9% below a 7dp pitch, where a denser grid would crowd the digits.
- **Other clock styles:** Classic, Centered and Compact set the time in the look's typeface rather than the matrix, with the date and weather at 18sp (16sp for Centered and Compact). They suit the non-Industrial looks.
- **Dot-matrix clock styles:** all share the matrix, hairlines and one red mark, and differ in size and layout.

  | Style | Pitch | Height | Layout | Red mark |
  | --- | --- | --- | --- | --- |
  | Industrial | 9dp | ≈135dp | Time, tick rule, date, weather | The dot before the date |
  | Transit | 6dp | ≈62dp | Time, a hairline, then weekday, date and weather on three lines; tick rule under | The colon's lower dot |
  | HUD | 6dp, square pixels | ≈96dp | Time in viewfinder corner brackets, the same readout beside it; a 24-segment day bar under, past hours solid | The current hour on the day bar |
  | Departure board | 5dp | ≈59dp | Time and temperature on one matrix row, joined by a leader of unlit panel dots (only when there is a temperature); date and conditions under | The colon's lower dot |
- **Looks:** Default, Light (`TextOnly`), Compact, Large, Serif and Industrial (`LookStyle`). Each sets the typeface, favorite and list text sizes, icon size, row spacing and search field. Industrial adds the monospace capitals, the red accent, square corners and tick rules.
- **Sizes in the Industrial look:** favorites, the search field and search results 18sp, list rows 15sp, the dot-matrix clocks' date and weather 14sp (12sp on a 14sp line in the Transit, HUD and Departure board readouts, and 9sp for the HUD's hour labels), rail letters up to 11sp (they shrink to fit; the touched letter is 1.45× and bold, capped at its slot).
- **Numbers:** short and unit-honest, such as `17°`. No decimals the eye doesn't need.
- **Dates:** written out in full, such as `SATURDAY 14TH OF NOVEMBER`. Only the Compact clock style shortens the date, to keep its one line.

## Shape and line

- **Widget cards:** 20dp rounded corners (`WIDGET_SHAPE`), in every look. This matches most phone makers' widgets.
- **Menus, sheets and buttons:** near-square, 2dp (`LookTheme`'s `SQUARE_SHAPES`).
- **Lines:** 1dp hairlines. Technical rules have end ticks and a short slash (`TickRule`). In Industrial, the search field is an underline with end ticks, not a filled pill.
- **Dots:** the accent dot is 7dp, stack position dots are 5dp, and notification dots are 6dp, after the app's label.

## Wallpapers

The launcher ships a set of wallpapers (`wallpaper/DesignWallpaper.kt`), and they're the one place it paints a background.

- **Drawn, not shipped:** each design is drawn in code, in fractions of the screen's width, height or short side, at the panel's full resolution. The quiet designs' margin marks are the exception: they're in dp, so they stay inside the 24dp side padding on any screen. The same drawing makes its thumbnail.
- **Quiet designs:** Horizon, Ruler and Dial, all neutral. They draw on hardware references: a horizon, a ruler's edge and a dial (on the left edge, its pointer at twelve in the margin). Flat colour, no gradients, shadows or photos. A saved choice of a design that's no longer shipped falls back to Horizon.
- **Bold designs:** Signal (the three-panel mark, poster-sized: white on cobalt in dark mode, cobalt on pale blue in light), Scope (an oscilloscope trace over a faint graticule), Sun (a signal-orange disc over a horizon), Meter (a level meter in big dots) and Livery (three diagonal racing stripes). Each puts one large shape on the **stage** and nothing else outside it, apart from Scope's graticule at 9% ink.
  - **The stage** is the home screen's free band: below the widget row, above the favorites (or the scene line) and beside the A-Z rail, on whichever side it is, less a margin of 3% of the screen's short side. Bold shapes are sized from the short side too, so they look the same when the screen turns. `HomeScreen` measures it and sends it to the live wallpaper with `WallpaperManager.sendWallpaperCommand` (`FreeBand.COMMAND`) once it settles (never mid-swipe), and again each time the launcher resumes on the main page. With the app list, search or a tag open, it sends an empty band. On the other pages it holds the last one, so the shape stays put while you swipe to News or Widgets and back.
  - **Fitting:** each design shrinks with the stage. Signal scales down, then drops its side panels; Scope's trace flattens; Sun's disc sinks behind the horizon; Meter loses rows from the top; Livery's stripes narrow, then go to two. Below about 96dp (23% of the screen's short side), nothing shows but the ground (and Scope's graticule). While the latest band doesn't fit the screen (the screen just turned), the typical band stands in.
  - **Follow theme only:** a still picture can't follow the band, so the bold tiles offer Follow theme alone. Thumbnails and Android's preview use a typical band (`FreeBand.typical`).
- **Dark and light:** every design has a dark and a light version (a `Palette` each), the same drawing in two sets of colours. A still wallpaper gets the version for the theme that's on when it's set, and the thumbnails show that version too.
- **Follow theme:** the `ThemeWallpaperService` live wallpaper shows the chosen design (kept in `WallpaperStore`) and switches versions as the system theme changes. It reports its colours with explicit hints: dark text for the light version, dark theme for the dark one. So launcher text and bar icons flip with it. It's home screen only, because some lock screens can't show a live wallpaper.
- **Always readable:** launcher text is only ever light or dark, so each version keeps to one side of it. `DesignWallpaperTest` checks this.
  - **Dark versions:** the ground and the fills (tonal areas) have a relative luminance of 0.12 or less, which gives light text 4.5:1 or better.
  - **Light versions:** the ground is 0.8 or more and the fills are 0.55 or more. This usually gets Android's dark-text hint for a still wallpaper too, and the launcher covers the cases where it doesn't (see **Text colour**).
  - **Ink:** hairlines and ticks are free to contrast in the margins, because a letter only crosses them for a pixel or two. Ruler's ticks, which are bolder, stay in the left margin (at most 16dp), outside the text column.
  - **No text:** text lives in the interface, not the wallpaper.
- **Content zones:** a still design can't be told where the text is, so the quiet designs keep out of where it can be (`ContentZones`). The zones are the text column (from the 24dp side padding to the 28dp A-Z rail, between about 12% and 88% of the height, where the favorites, the scene line and the scrolled app list sit) and the search band below it.
  - Line art crossing a zone (Horizon's line, Dial's ticks and ring) fades there to 40% of its alpha.
  - Accents never enter a zone. Horizon's sun, Ruler's dot and Dial's pointer all sit in the left margin. `DesignWallpaperTest` checks this at 9:20, 9:16 and 4:3, and on a large tablet.
  - The zones assume the rail is on the right; a right-to-left layout isn't mirrored yet.
- **Text colour:** one wallpaper can be white at the top and near-black at the bottom, which a single light/dark choice can't serve (#177).
  - **Screen-wide:** launcher text and bar icons go dark when Android's hint (`HINT_SUPPORTS_DARK_TEXT`) says the home wallpaper suits dark text, or when it's still a light design version the launcher set itself. When the launcher sets a still design on the home screen, it records the wallpaper id (`WallpaperStore.lightStillId`) if the version is light. `MainActivity` compares that with `getWallpaperId(FLAG_SYSTEM)`. Setting a dark version or a photo clears the id. A wallpaper set anywhere else gets a new id, so it stops matching.
  - **Stretch by stretch:** when the launcher sets a still on the home screen (a design or a photo), it measures it first (`WallpaperBands`): the darkest and lightest luminance in each of 32 bands down the screen, from the 24dp side padding to the far edge (the text column and the rail; mirrored for a right-to-left layout), on a small copy, stored with the wallpaper id (`WallpaperStore.stillBands`). While that id is showing, each piece of text (the clock header, the now-playing strip, the scene line, each favorite, list and search row, each section header, each rail letter, the search field, the text of an empty-state hint, and the set-as-default button) picks the ink with the better worst-case contrast over the bands it covers on the screen (`Inked`), and the status and navigation bars follow the top and bottom bands. A row scrolling in stays invisible for the one frame before it knows where it is, unless every band wants the same ink. On a cold start, text waits until the stored bands are read rather than show the screen-wide ink first. In landscape, which shows another crop of the portrait picture, everything keeps the screen-wide choice; split screen on a portrait phone still uses the bands. A wallpaper set by an older version has no bands until it's set again.
  - **Header plate:** a wallpaper set elsewhere can't be measured, so the clock header sits on a plate with 2dp corners: brand navy at 60% under light text, paper at 70% under dark text (`HeaderPlate`). The launcher's own live wallpaper and a light still design it set need none, since each design keeps to one side of the text. The plate is drawn behind the header without moving it. The rest of the screen keeps the screen-wide choice.
- **One mark:** at most one accent mark per design: Ruler's red dot, Horizon's red sun, Signal's dot, Meter's peak dot or Livery's red stripe. Dial's pointer and Sun's disc are signal orange (`#F26B1D`), the only other accent colour, and only inside a wallpaper. Accents keep their colour in both versions. Bold designs may also take one hue for their ground or shape: cobalt (Signal), phosphor green (Scope) or Livery's slate third stripe.
- **Keep the top and the right edge clear:** marks stay out of the clock and status-bar area and away from the A-Z rail, so a wallpaper mark is never mistaken for the clock's dot or a selected letter. A red mark in the lower half also stays out of the favorites column (in the left margin, before the icons), where it would read as a notification dot. The bold designs are the exception: their red marks stay on the stage, which keeps a margin above the favorites, and are several times the size of a notification dot.
- **Picker:** a row of near-square (2dp) thumbnails in the style sheet: Photo first, the quiet designs, a hairline, the bold designs, then System.
  - Tapping a quiet design offers **Follow theme (home screen)**, then home screen, lock screen, or both as a still picture. A bold design offers Follow theme only. Tapping Photo offers the last three.
  - Follow theme opens Android's live wallpaper preview the first time, since only the user can turn a live wallpaper on. After that it just switches design.
  - System opens the system wallpaper screen, which asks for itself.

## Layout

- **Side padding:** 24dp for list and header text. Widgets and the search field (pill or underline) sit inset 16dp from the screen edges.
- **Main page, top to bottom:** clock header, the now-playing strip (only while something plays, or for a couple of minutes after it's paused), widget row (short, medium or tall: 96, 128 or 168dp, tall by default, from any row widget's long-press menu), favorites (bottom-aligned, with the scene line on top when scenes exist; see [SCENES.md](SCENES.md)), search field. The A-Z rail runs down the right edge.
- **Widget row:** spots are narrow, half or wide (weights 3, 5 and 7), with 8dp between them. Every spot keeps the dots line, so heights stay equal.
- **App icons:** favorites and the app list show icons in one of three ways, chosen in the style sheet whatever the look: Colour, Mono or Off. Mono is the Industrial-friendly one. It draws each app's themed-icon shape (its monochrome layer) in the content colour, so it follows light or dark text, and greys out icons that have no such layer. Sizes come from the look, 28dp in Industrial.
- **Pages:** News on the left, Main in the middle, Widgets on the right. Home and Back always return to Main. Added widget pages follow on the right. Only an empty added page can be removed, so a slip never deletes widgets.
- **Page indicator:** 5dp dots at the bottom, the current one in the accent, shown only with more than three pages. Every page then leaves 16dp for it.
- **Stability:** content never moves under a finger. For example, the header stays put while the A-Z rail is held.

## Motion and feedback

- Motion is short and functional: page swipes, list jumps, the now-playing strip folding in and out, and the News page's blur fading with the swipe. There are no decorative animations, bounces or parallax.
- Haptics are reserved for long-press (from `combinedClickable`, or `HapticFeedbackConstants.LONG_PRESS` on widget host views) and letter changes on the rail.

## Copy

- Copy is short, plain and specific. Labels are verbs: "Add beside", "Make wide", "Widget settings".
- Write sentence case in `strings.xml`. Capitalisation is the look's job.
- Avoid "please", exclamation marks, "successfully" and filler. Errors say what happened: "Can't open Calendar".

## Do and don't

| Do | Don't |
| --- | --- |
| Let the wallpaper show through | Add panels or scrims behind content (News's blur, the search pill in some looks and the header plate on unknown wallpapers are the exceptions) |
| Use red for live, selected or actionable, one per control | Use red for decoration or emphasis |
| Use dot matrix for digits | Use a "digital" font to imitate it |
| Use hairlines and ticks | Use shadows, glows or gradients |
| Keep the layout still under a finger | Hide or resize content mid-gesture |
| Match widgets through their own settings | Paint over a widget's background |
