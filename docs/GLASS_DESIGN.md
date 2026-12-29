# Glass design + glass widgets

The look (2026-12-29) is **black glass**: a black app with charcoal cards lit from above and one
lime for whatever is on. The home-screen widgets are dark, thin-rimmed glass with the same lime.
The style follows a store app the owner
chose as a reference; every drawing, layout and line of code here is our own, and none of that
app's files, icons, name or branding may be added.

## Design system (`ui/theme/`)

| Piece | What it is |
|---|---|
| `GlassBackdrop` | The theme's base colour (plain near-black in Midnight; soft pools of light in the others). Doesn't move: an idle screen draws nothing. Drawn by `ShortcutAlterTheme(backdrop = true)` behind every full-screen activity. |
| `Modifier.glass()` / `GlassCard` | A pane: flat translucent fill + an even hairline edge. |
| `glassBorderStroke()` | The same edge as a `BorderStroke`, for Material components with a `border` param. |
| `GlassNavBar` | A bar floating over the page: an icon and its name for each tab, the open one in a lime capsule, the Studio in a disc of its own beside it. Pages run on under it; end every tab's list with `LocalBarRoom.current` of room. |
| `AppFonts.poster()` | Kufam (a fixed bold cut, since Android 11 ignores a resource font's weight axis) for big titles, unless the owner chose an app font. |
| `SearchPill`, `FilterChip` | The search field and choice chips. Import `FilterChip` from `ui.theme`, not Material. |
| `IconTile`, `GlyphBadge` | Icons on quiet grey discs (`quietDisc()`). Only the owner's own shortcuts carry the colour they chose; `onDisc()` picks white or black ink there. |
| `Motion`, `Modifier.pressScale` | The two speeds and the one easing of the app, and the small give of anything that can be pressed. |
| `BottomActions`, `EmptyState` | The button that stays above the bar, with the list fading under it; the card an empty page shows, with the button that fills it. |
| `drawGlassOrb` | The talk button at rest. |
| `TabHeader` / `TextTabs` | The top of every tab: large title at the start, round `HeaderButton`s at the end, and the tab's pages as words that slide, the open one underlined with its count. `Segments` is for a choice inside a page. |
| `Advanced` | A closed "Advanced options" section for settings most people never touch. |
| Colour scheme | `background`/`surface` transparent, `surfaceContainerHighest` translucent (so every stock `Card` is glass). Dialog/menu/sheet containers stay opaque for legibility. |

No real-time blur (RenderEffect is API 31+ and costs a render pass per pane); the
backdrop is already soft, so a translucent fill reads as frosted on every API level.

Midnight is the default theme. `ThemeStore` moved everyone on "Automatic" to it once
(`black_glass`); choosing "Automatic" afterwards is respected.

## Rules for a screen

Taken on 2026-12-29 from the design guides the owner sent (impeccable, no-slop-design, emilkowalski's
and Anthropic's skills, and others), keeping what fits an Android app:

- The accent means "on", "chosen" or "the main action". It is never decoration.
- Whatever can be tapped is at least 48dp, gives a little when pressed (`pressScale`), and tells a
  screen reader its role and whether it is chosen.
- Moves take 100 to 220 ms, ease out and never bounce.
- Section headings are ordinary words in `titleSmall`: no capitals, no letter spacing (it breaks
  Arabic). Nothing is smaller than 13sp except the names in the bar.
- An empty page says what goes there and has the button for it. Deleting offers an undo.
- Counts use plurals. No em dashes and no talk of the code in what people read.
- Nothing pretends to be another system's window, and nothing glows without a reason.
- `NavigationSmokeTest` also opens the tabs in Arabic (Iraq) with large text: look at those pictures.

## Where things live

Five tabs, and a new feature goes into one of their pages instead of a new tab:

| Tab | Pages |
|---|---|
| Shortcuts | Home (talk to the assistant, most-used shortcuts, tools) · Mine · Ready-made (store) · Automatic (rules, and shortcuts run by a notification) |
| Widgets | The gallery: one page a kind (`SHELF`), swiped or picked from the words on top; favourites (`WidgetFavorites`) first; search behind the button |
| Studio | One look (`StudioScreen`) · Themes |
| Wallpapers | All · Lock · ribbed, theme colours, the collection's categories, picture of the day |
| Settings | Size presets on top, then pages (`SettingsPage`), the island, other apps' widgets |

A settings page shows the few choices that matter; the rest goes in `Advanced`. Ways to start a
shortcut (phrase, time, phone events) are in one sheet, `TriggersSheet`. `NavigationSmokeTest`
opens every tab and page: add new ones to it.

## Widget language

- **Pane**: a slab of glass (`GlassSlab`): bright rim, shaded far side, glow at two corners, fine
  grain and a soft shadow, drawn to a bitmap for the widget's exact size with a 5dp margin for the
  shadow. A widget can't blur the wallpaper, so depth is all light and shade. Where the size isn't
  known (the island) it falls back to the flat, stretchable panes in `GlassShapes`.
- **Outline**: the glass takes the widget's own shape, never a rectangle around it: circles, pills,
  petals, a battery cell, the contour of the numerals (`WidgetFaces.*Outline`, joined with
  `GlassSlab.melt`). A square drawing gets a square pane even in a wide cell.
- **Relief**: solid parts stand on the glass. Use `GlassSlab.raised` for paths, `emboss` for
  finished bitmaps, and `glass_widget_bevel` as the foreground of a disc (tinting leaves it alone).
- **Type**: Readex medium by default (`WidgetFonts.SIGNATURE_KEY`). Bright words matter, dim ones connect.
- **Accents**: one lime for every widget by default; the owner can pick another from
  `GlassPalette.accents`, solid. A disc is white with black ink, or accent with `WidgetArt.on()` ink.
- **Halo**: the one highlighted disc of a pill has rings of light (`glass_widget_halo`).
- **Slots**: anything sunk into the glass is a dark capsule (`glass_widget_slot`); an empty or off disc is light glass.
- Shapes RemoteViews can't express (battery capsules, bulb, year dots, clover, posters, dials) are
  drawn to bitmaps in `WidgetArt`. Signature layouts come from
  `tools/widgets/generate_signature_layouts.py` and are appended after a kind's older layouts, so a
  placed widget keeps its design. `WidgetDesigns` shows them first.
- Media controls always run left to right; labels follow the reading direction.
- Android 11 has no `clipToOutline` in layouts and no `setColorStateList` in RemoteViews.
  `GlassWidgetRenderTest` inflates every design on API 30 and 34.
- To see the designs: `./gradlew :app:testDebugUnitTest --tests '*WidgetScreenshotTest.signature*'`
  writes `app/build/widget-shots/glass-*.png`.

### Molds (`widget/glass/mold/`)

About 300 designs drawn from data. A `Mold` is a size in its own units (152 = the side of a 2×2),
an outline (`Cuts`), tap `Zone`s and a `Pen.() -> Unit`; `Molds` lists them by kind.

- A kind's molds are numbered after its older layouts (`GlassWidgetKind.molded`) and only ever
  appended to: a placed widget remembers its number.
- `Pen` colours (`ink`, `dim`, `acc`, `well`…) come from the Studio's look, so never write a colour.
- Whatever is drawn must be in `d.said` for screen readers; `Pen.text` adds it by itself.
- Nothing written is smaller than 9dp on a widget of the usual size. `Pen.text` shrinks a long line only
  that far, then cuts it short; `MoldShotTest` fails on smaller writing, in both languages.
- Zones are real buttons (`widget_g_mold_zones`, at most `Molds.ZONES`); `WidgetActions` does volume,
  brightness, Do Not Disturb and rotation, and opens the phone's own page where Android allows no more.
- Numbers are always Western digits (`MoldData.plain`).
- Fonts `digits_*` (digits only) and `face_sans` are renamed subsets of OFL fonts; licences are in
  `docs/licenses/digits-OFL.txt`. Icons `symf_*` are Google's Material Symbols (Apache 2.0).
- No company logos and no characters from the reference app.
- `MoldShotTest` with `WAMID_SHOTS=1` writes every one to `app/build/widget-shots/molds-{en,ar}/`.

### Drawn faces (`WidgetFaces`, `WidgetTicker`)

The poster clocks, battery faces, weather poster, greeting and click wheel are drawn on a Canvas
by `WidgetFaces` and shown in the `widget_g_face*` layouts. `WidgetDesigns.FACES` lists them first.

- A drawn clock can't tick by itself. `WidgetTicker` redraws it each minute with an alarm that
  doesn't wake the phone, plus the system's minute tick while the app is running. On Android 12+
  the alarm is exact only if the owner allowed exact alarms.
- Digits on drawn clocks are Western in every language, because the display fonts have no others.
- Fonts `face_abril` (Abril Fatface) and `face_sacramento` (Sacramento) come from Google Fonts,
  SIL Open Font License.

- The outline and the drawing share one square, so they always match.

`RibbedGlass` draws the ribbed-glass wallpapers on the phone.

## Glass widgets (`widget/glass/`)

| Widget | Shows | Tap |
|---|---|---|
| Clock | `TextClock` time + date | Opens alarms (falls back to Customize) |
| Time progress | % of day / week / month / year (week start follows locale) | Refresh |
| Battery & storage | Level, charging state, free storage | Refresh (also refreshed on plug/unplug) |
| Countdown | Days to a chosen date, custom title | Customize |
| Quick buttons | Wi-Fi, Bluetooth, torch, data, sound, settings; ringer knob; torch; volume | Acts, or opens the system panel where Android allows no more |
| Shortcut dock | Up to 6 shortcuts with their glyph/colour | Runs the shortcut (empty slot → Customize) |
| Single shortcut | Existing widget, restyled glass | Runs the shortcut |

### One look for all (`WidgetLook`, `WidgetStudio`)

Glass, colours, font, corners and margins are chosen once, in the Studio tab, and
`GlassWidgetStore.get` puts that look on every widget it returns: placed ones, new ones, the
island's. Don't add colour or font controls to `GlassWidgetConfigActivity`; it only edits what is one
widget's own (design, content, tap). Themes set the same look. `GlassWidgetConfig.ownLook` is the
exception, for a coloured to-do note or a widget Gemini designed; the customizer offers the way back.
`widgetFeatures="reconfigurable|configuration_optional"`, so widgets work with
defaults straight away and can be re-customized from the launcher.

RemoteViews can't blur or draw arbitrarily, so each widget layout stacks: a white
rounded pane (`glass_widget_fill`, tinted with `setColorFilter` + `setImageAlpha`), an
untinted edge layer (`glass_widget_edge`), then the content.

The Widgets page (`GlassWidgetGalleryScreen`) has one card per design and pins them with
`AppWidgetManager.requestPinAppWidget`.

Pure logic (period progress, countdown days) is in `GlassWidgetMath`, unit-tested in
`GlassWidgetMathTest`.
