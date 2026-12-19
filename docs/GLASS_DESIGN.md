# Glass design + glass widgets

The app's visual language is **frosted glass over a moving aurora**, and it ships a
set of home-screen widgets in the same style. Both are original to Shortcut Alter.

## Design system (`ui/theme/`)

| Piece | What it is |
|---|---|
| `GlassBackdrop` | Dark (or pastel, in light mode) base + four large soft colour orbs drifting on a 40 s loop. One Canvas, no recomposition of content. Drawn by `ShortcutAlterTheme(backdrop = true)` behind every full-screen activity. |
| `Modifier.glass()` / `GlassCard` | A pane: translucent top-lit fill + a thin edge that is bright top-start and fades out. |
| `glassBorderStroke()` | The same edge as a `BorderStroke`, for Material components with a `border` param. |
| `GlassNavBar` | Floating pill bottom bar; the selected tab expands into an accent capsule with its label. |
| Colour scheme | `background`/`surface` transparent, `surfaceContainerHighest` translucent (so every stock `Card` is glass). Dialog/menu/sheet containers stay opaque for legibility. |

No real-time blur (RenderEffect is API 31+ and costs a render pass per pane); the
backdrop is already soft, so a translucent fill reads as frosted on every API level.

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
`AppWidgetManager.requestPinAppWidget`. The Home tab's "Glance" row shows the same
data in-app.

Pure logic (period progress, countdown days) is in `GlassWidgetMath`, unit-tested in
`GlassWidgetMathTest`.
