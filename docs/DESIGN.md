# Design guidelines

ControlCenter is a personal launcher. The design goal is a home screen that feels like a well-made instrument: quiet, precise and readable at a glance, with the wallpaper doing most of the colour work.

The style is **industrial minimalism**, in the tradition of Dieter Rams-era Braun and of current Nothing and Teenage Engineering hardware. It uses dot-matrix numerals, hairline technical rules, small monospace capitals and a single red accent. In code it is the **Industrial** look and clock (`style/Styles.kt`), and it's the default.

## Principles

1. **Wallpaper first.** The launcher draws no background of its own. Text and marks sit directly on the wallpaper: light on dark wallpapers, dark on light ones. The wallpaper decides, through its own colour hint (`WallpaperColors.HINT_SUPPORTS_DARK_TEXT`).
2. **One accent.** Red is the only colour the launcher's interface adds. It marks what's live (the clock's dot, an app's notification dot), what's selected (the current stack dot, the touched letter, radio buttons) and what you can act on (text buttons, a focused text field, which come from Material `primary`). Each control has at most one red mark. Red is never decoration in the interface. The bundled wallpapers are artwork, not interface, and follow their own rule (see Wallpapers).
3. **Instrument, not app.** Information looks measured: dot-matrix digits, tick-marked rules, aligned columns, no ornament.
4. **Less, but better.** Each element earns its place. When in doubt, leave it out or make it smaller.
5. **One hand.** Primary actions sit low: search, favorites and the A-Z rail are in thumb reach. The top of the screen is for reading.
6. **Every surface the same.** The look reaches the clock, lists, menus, sheets, hints and buttons alike, through `LookTheme` and `cased()`.

## Name and mark

- **Name:** ControlCenter, one word with both C's capitalised. In the Industrial UI it's set in capitals: CONTROLCENTER.
- **Mark:** the letter **C** in the clock's 5×7 dot matrix. Unlit dots stay faintly visible, like a display panel. One dot is red: the end of the C's top stroke.
- **App icon:** an adaptive icon.
  - **Background:** brand navy.
  - **Foreground:** the mark, centred in the 66dp safe zone of the 108dp canvas (dot pitch 6dp, dot radius 2.1dp).
  - **Monochrome layer:** only the lit dots, for Android's themed icons.
  - **Files:** `res/drawable/ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`, `res/mipmap-anydpi/ic_launcher.xml`.
- **Don't:** add a frame, outline, gradient, shadow or second colour to the mark, or set it in a typeface. It's always dots.

## Colour

| Token | Value | Use |
| --- | --- | --- |
| Brand navy | `#0B1020` | Icon background and brand material. The launcher itself stays transparent. |
| Brand white | `#F2F2F2` | The icon mark only. UI text uses the dynamic (wallpaper-based) theme's `onBackground`, not this value. |
| Faint | content colour (`onBackground`) at 12%; white at 14% in the icon | Unlit dot-matrix dots |
| Secondary text | content colour at 60–85% | Date, weather, section letters, hints |
| Hairline | content colour at about 18–50% (section-letter rules ≈18%, search underline and default `TickRule` 50%) | Tick rules, search underline |
| Accent red | `#E5322D` | Live, selected or actionable: the clock's dot, the active A-Z letter, the current stack dot, selected radio buttons, and Material `primary` in general (text buttons, focused text fields) |

- The palette is defined in `res/values/colors.xml`, and in code as `IndustrialRed` (`style/Styles.kt`).
- Status and system bars never get a scrim. Their icons follow the text: light (`SystemBarStyle.dark`) on dark wallpapers, dark (`SystemBarStyle.light`) on light ones.
- Widgets bring their own colours. Encourage matching them through **Widget settings** (opacity, colours) rather than painting over them.

## Type

- **UI labels:** monospace capitals with letter spacing (1.5sp for lists, 2sp for the clock's date and weather). The source strings stay in sentence case, and `cased()` uppercases them per locale.
- **Clock numerals:** the 5×7 dot matrix (`clock/DotMatrix.kt`), never a font. The dot pitch is 9dp, and dots have a radius of 0.36 of the pitch.
- **Sizes:** favorites 18sp, list rows 15sp, header date and weather 14sp, rail letters up to 11sp (they shrink to fit; the touched letter is 1.45× and bold, capped at its slot).
- **Numbers:** short and unit-honest, such as `17°`. No decimals the eye doesn't need.
- **Dates:** written out in full, such as `SATURDAY 14TH OF NOVEMBER`. Only the Compact clock style shortens the date, to keep its one line.

## Shape and line

- **Widget cards:** 20dp rounded corners (`WIDGET_SHAPE`), in every look. This matches One UI widgets.
- **Menus, sheets and buttons:** near-square, 2dp (`LookTheme`'s `SQUARE_SHAPES`).
- **Lines:** 1dp hairlines. Technical rules have end ticks and a short slash (`TickRule`). The search field is an underline with end ticks, not a filled pill.
- **Dots:** the accent dot is 7dp, stack position dots are 5dp, and notification dots are 6dp, after the app's label.

## Wallpapers

The launcher ships a set of wallpapers (`wallpaper/DesignWallpaper.kt`), and they're the one place it paints a background.

- **Drawn, not shipped:** each design is drawn in code, in fractions of the screen's width and height, at the panel's full resolution. The same drawing makes its thumbnail.
- **Hardware references:** speaker grilles, dials, rack panels, technical drawings, instrument graticules, punch cards, knurling, isometric line drawings, serial plates, dot-matrix fields, a horizon, a ruler's edge, contour lines, display bezels and tide lines. Flat colour, no gradients, shadows or photos.
- **Palette:** near-blacks, greys and warm off-whites, each design with its own. The colourful designs (Cobalt, Contour, Ember, Bezel, Tide, Apricot) use one hue each, with tonal shapes in that hue rather than a second colour, and no accent mark except Tide's red dot in the left margin: the colour is the point.
- **Always readable:** launcher text is only ever light or dark, so a ground is either deep (light text at 4.5:1 or better: relative luminance ≤ 0.18) or pale (luminance ≥ 0.75, so Android offers dark text). Never a mid-tone, and tonal shapes stay on the same side as their ground. The one exception is Ruler's dark ticks, kept to the left margin (at most 4% of the width), outside the text column. `DesignWallpaperTest` checks the grounds; Grille, Punch card and Data strip predate the rule. Text lives in the interface, so wallpaper text is only small monospace labels that belong to the object (rack labels, a serial plate, a dimension).
- **One mark:** at most one accent mark per design, usually a red dot. Dial's pointer is signal orange (`#F26B1D`), the only other accent colour, and only inside a wallpaper.
- **Keep the top and the right edge clear:** marks stay out of the clock and status-bar area and away from the A-Z rail, so a wallpaper mark is never mistaken for the clock's dot or a selected letter. A red mark in the lower half also stays out of the favorites column (in the left margin, before the icons), where it would read as a notification dot.
- **Picker:** a row of near-square (2dp) thumbnails in the style sheet: Photo first, the designs, then System. Tapping Photo or a design asks where it goes: home screen, lock screen, or both. System opens the system wallpaper screen, which asks for itself.
- **Light designs:** Grille, Punch card, Data strip, Ruler and Apricot are light. On the home screen the launcher switches to dark text and icons when Android reports the wallpaper supports dark text. Android decides that from the picture (overall lightness, and how much of it is dark), so a light design with many dark marks, like Grille, may still get light text.

## Layout

- **Side padding:** 24dp for text. Widgets sit inset 16dp from the screen edges.
- **Main page, top to bottom:** clock header, widget row (short, medium or tall: 96, 128 or 168dp, tall by default, from any row widget's long-press menu), favorites (bottom-aligned), search field. The A-Z rail runs down the right edge.
- **Widget row:** spots are narrow, half or wide (weights 3, 5 and 7), with 8dp between them. Every spot keeps the dots line, so heights stay equal.
- **App icons:** favorites and the app list show icons in one of three ways, chosen in the style sheet whatever the look: Colour, Mono or Off. Mono is the Industrial-friendly one. It draws each app's themed-icon shape (its monochrome layer) in the content colour, so it follows light or dark text, and greys out icons that have no such layer. Sizes come from the look, 28dp in Industrial.
- **Pages:** News on the left, Main in the middle, Widgets on the right. Home and Back always return to Main. Added widget pages follow on the right. Only an empty added page can be removed, so a slip never deletes widgets.
- **Page indicator:** 5dp dots at the bottom, the current one in the accent, shown only with more than three pages. Every page then leaves 16dp for it.
- **Stability:** content never moves under a finger. For example, the header stays put while the A-Z rail is held.

## Motion and feedback

- Motion is short and functional: page swipes and list jumps. There are no decorative animations, bounces or parallax.
- Haptics are reserved for long-press (from `combinedClickable`, or `HapticFeedbackConstants.LONG_PRESS` on widget host views) and letter changes on the rail.

## Copy

- Copy is short, plain and specific. Labels are verbs: "Add beside", "Make wide", "Widget settings".
- Write sentence case in `strings.xml`. Capitalisation is the look's job.
- Avoid "please", exclamation marks, "successfully" and filler. Errors say what happened: "Can't open Calendar".

## Do and don't

| Do | Don't |
| --- | --- |
| Let the wallpaper show through | Add panels or scrims behind content |
| Use red for live, selected or actionable, one per control | Use red for decoration or emphasis |
| Use dot matrix for digits and the mark | Use a "digital" font to imitate it |
| Use hairlines and ticks | Use shadows, glows or gradients |
| Keep the layout still under a finger | Hide or resize content mid-gesture |
| Match widgets through their own settings | Paint over a widget's background |
