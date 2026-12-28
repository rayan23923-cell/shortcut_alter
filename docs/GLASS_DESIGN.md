# Glass design + glass widgets

The app's visual language is **calm frosted panes over a still backdrop**, and it ships a
set of home-screen widgets in the same style. Both are original to Shortcut Alter.

## Design system (`ui/theme/`)

| Piece | What it is |
|---|---|
| `GlassBackdrop` | The theme's base colour with two large soft pools of light. Doesn't move: an idle screen draws nothing. Drawn by `ShortcutAlterTheme(backdrop = true)` behind every full-screen activity. |
| `Modifier.glass()` / `GlassCard` | A pane: flat translucent fill + an even hairline edge. |
| `glassBorderStroke()` | The same edge as a `BorderStroke`, for Material components with a `border` param. |
| `GlassNavBar` | Floating bottom bar with the four tabs. |
| `TabHeader` / `Segments` | The top of every tab: large title, at most a couple of actions, and the tab's pages as a segmented control. |
| `Advanced` | A closed "Advanced options" section for settings most people never touch. |
| Colour scheme | `background`/`surface` transparent, `surfaceContainerHighest` translucent (so every stock `Card` is glass). Dialog/menu/sheet containers stay opaque for legibility. |

No real-time blur (RenderEffect is API 31+ and costs a render pass per pane); the
backdrop is already soft, so a translucent fill reads as frosted on every API level.

## Where things live

Four tabs, and a new feature goes into one of their pages instead of a new tab:

| Tab | Pages |
|---|---|
| Home | Talk to the assistant, most-used shortcuts, tools (scanner, Qibla, player, sound) |
| Shortcuts | Mine · Ready-made (store) · Automatic (rules, and shortcuts run by a notification) |
| Design | Widgets · Wallpapers · Lock · Themes |
| Settings | Size presets on top, then pages (`SettingsPage`), the island, other apps' widgets |

A settings page shows the few choices that matter; the rest goes in `Advanced`. Ways to start a
shortcut (phrase, time, phone events) are in one sheet, `TriggersSheet`. `NavigationSmokeTest`
opens every tab and page: add new ones to it.

## Glass widgets (`widget/glass/`)

| Widget | Shows | Tap |
|---|---|---|
| Clock | `TextClock` time + date | Opens alarms (falls back to Customize) |
| Time progress | % of day / week / month / year (week start follows locale) | Refresh |
| Battery & storage | Level, charging state, free storage | Refresh (also refreshed on plug/unplug) |
| Countdown | Days to a chosen date, custom title | Customize |
| Shortcut dock | 4 shortcuts with their glyph/colour | Runs the shortcut (empty slot → Customize) |
| Single shortcut | Existing widget, restyled glass | Runs the shortcut |

Every glass widget has the same per-widget style (`GlassWidgetStyle`): tint, frost
(opacity), light/dark text, accent. `GlassWidgetConfigActivity` edits it with a live
Compose preview (`GlassWidgetPreview`, which mirrors `GlassWidgetRenderer`'s rules).
`widgetFeatures="reconfigurable|configuration_optional"`, so widgets work with
defaults straight away and can be re-customized from the launcher.

RemoteViews can't blur or draw arbitrarily, so each widget layout stacks: a white
rounded pane (`glass_widget_fill`, tinted with `setColorFilter` + `setImageAlpha`), an
untinted sheen/edge layer (`glass_widget_edge`), then the content.

The Widgets tab (`GlassWidgetGalleryScreen`) previews them all and pins them with
`AppWidgetManager.requestPinAppWidget`.

Pure logic (period progress, countdown days) is in `GlassWidgetMath`, unit-tested in
`GlassWidgetMathTest`.
