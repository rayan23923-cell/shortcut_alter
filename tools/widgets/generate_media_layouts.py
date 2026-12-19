#!/usr/bin/env python3
"""Media player and sound-effect glass widget layouts (media 2-7, soundfx 0-1).

Reuses the helpers of generate_layouts.py. Bars are a ProgressBar under a row of ten
invisible tap segments, so tapping along a bar seeks / sets the volume / the boost."""
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
from generate_layouts import (DIM, XML, NS, box, col, glass, img, row, tv, write_layout, bar)  # noqa: E402

CIRCLE = "@drawable/glass_widget_circle_edge"
CHIP = "@drawable/glass_widget_chip"


def controls(play="52dp", side="40dp", margin="10dp"):
    return [
        img("media_prev", side, side, "@drawable/sym_skip_previous", padding="8dp"),
        img("media_play", play, play, "@drawable/sym_play_arrow", padding="10dp",
            layout_marginHorizontal=margin, background=CIRCLE),
        img("media_next", side, side, "@drawable/sym_skip_next", padding="8dp"),
    ]


def tap_bar(bar_id, zone_prefix, h="22dp", bar_h="5dp", **kw):
    zones = [box("FrameLayout", [], w="0dp", h="match_parent", layout_weight="1", id=f"@+id/{zone_prefix}_{i}")
             for i in range(10)]
    return box("FrameLayout", [
        bar(bar_id, h=bar_h, layout_gravity="center_vertical"),
        row(zones, h="match_parent"),
    ], h=h, layoutDirection="ltr", **kw)


def titles(size=14, sub=12, **kw):
    return col([
        tv("media_title", size, font="sans-serif-medium"),
        tv("media_artist", sub, DIM, layout_marginTop="2dp"),
    ], w="0dp", layout_weight="1", **kw)


def times():
    return row([
        tv("media_pos", 10, DIM),
        box("FrameLayout", [], w="0dp", h="1dp", layout_weight="1"),
        tv("media_dur", 10, DIM),
    ], layoutDirection="ltr")


def media():
    # 2: seek bar
    write_layout("widget_g_media_2", glass(col([
        row([img("media_icon", "18dp", "18dp", "@drawable/sym_music_note"),
             titles(layout_marginStart="10dp")], gravity="center_vertical"),
        tap_bar("media_progress", "media_seek", layout_marginTop="8dp"),
        times(),
        row(controls(), w="wrap_content", gravity="center", layout_marginTop="4dp"),
    ], gravity="center_horizontal"), padding="14dp"))
    # 3: visualizer
    write_layout("widget_g_media_3", glass(col([
        img("media_viz", "match_parent", "0dp", layout_weight="1", scaleType="fitXY"),
        row([
            titles(),
            img("media_play", "44dp", "44dp", "@drawable/sym_play_arrow", padding="9dp", background=CIRCLE,
                layout_marginHorizontal="6dp"),
            img("media_next", "36dp", "36dp", "@drawable/sym_skip_next", padding="7dp"),
        ], gravity="center_vertical", layout_marginTop="8dp"),
    ], h="match_parent"), padding="14dp"))
    # 4: disc
    write_layout("widget_g_media_4", glass(row([
        img("media_disc", "96dp", "96dp", scaleType="fitCenter"),
        col([
            tv("media_title", 14, font="sans-serif-medium"),
            tv("media_artist", 11, DIM, layout_marginTop="2dp"),
            tap_bar("media_progress", "media_seek", h="18dp", bar_h="4dp", layout_marginTop="6dp"),
            row(controls("44dp", "34dp", "6dp"), w="wrap_content", gravity="center"),
        ], w="0dp", layout_weight="1", layout_marginStart="14dp"),
    ], gravity="center_vertical"), padding="12dp"))
    # 5: pill
    write_layout("widget_g_media_5", glass(row([
        img("media_play", "44dp", "44dp", "@drawable/sym_play_arrow", padding="9dp", background=CIRCLE),
        titles(13, 11, layout_marginStart="10dp"),
        img("media_prev", "36dp", "36dp", "@drawable/sym_skip_previous", padding="7dp"),
        img("media_next", "36dp", "36dp", "@drawable/sym_skip_next", padding="7dp"),
    ], gravity="center_vertical"), padding="10dp"))
    # 6: volume
    write_layout("widget_g_media_6", glass(col([
        row([titles(), *controls("44dp", "34dp", "4dp")], gravity="center_vertical"),
        row([
            img("media_vol_icon", "20dp", "20dp", "@drawable/sym_volume_up"),
            tap_bar("media_volume", "media_vol", w="0dp", layout_weight="1", layout_marginHorizontal="8dp", bar_h="6dp"),
            img("media_fx", "32dp", "32dp", "@drawable/sym_graphic_eq", padding="6dp", background=CHIP),
        ], gravity="center_vertical", layout_marginTop="10dp"),
    ]), padding="14dp"))
    # 7: studio
    write_layout("widget_g_media_7", glass(col([
        img("media_viz", "match_parent", "0dp", layout_weight="1", scaleType="fitXY"),
        row([titles(15, 12)], layout_marginTop="8dp"),
        tap_bar("media_progress", "media_seek", layout_marginTop="4dp"),
        times(),
        row([
            img("media_fx", "34dp", "34dp", "@drawable/sym_graphic_eq", padding="7dp", background=CHIP),
            box("FrameLayout", [], w="0dp", h="1dp", layout_weight="1"),
            *controls("50dp", "38dp", "8dp"),
            box("FrameLayout", [], w="0dp", h="1dp", layout_weight="1"),
            img("media_volup", "34dp", "34dp", "@drawable/sym_volume_up", padding="7dp", background=CHIP),
        ], gravity="center_vertical", layout_marginTop="4dp"),
    ], h="match_parent"), padding="14dp"))


def fx_chip(id, icon, label_id):
    return col([
        img(f"{id}_icon", "18dp", "18dp", icon),
        tv(label_id, 11, layout_marginTop="4dp", gravity="center"),
    ], w="0dp", layout_weight="1", gravity="center", padding="8dp", background=CHIP,
        layout_marginHorizontal="3dp", id=f"@+id/{id}")


def soundfx():
    write_layout("widget_g_soundfx_0", glass(col([
        row([
            img("fx_icon", "18dp", "18dp", "@drawable/sym_graphic_eq"),
            tv("fx_title", 14, font="sans-serif-medium", w="0dp", layout_weight="1", layout_marginStart="8dp"),
            img("fx_power", "32dp", "32dp", "@drawable/sym_power_settings_new", padding="6dp", background=CIRCLE),
        ], gravity="center_vertical"),
        img("fx_curve", "match_parent", "0dp", layout_weight="1", scaleType="fitXY", layout_marginVertical="6dp"),
        row([
            fx_chip("fx_preset_btn", "@drawable/sym_equalizer", "fx_preset"),
            fx_chip("fx_bass_btn", "@drawable/sym_speaker", "fx_bass"),
            fx_chip("fx_virt_btn", "@drawable/sym_headphones", "fx_virt"),
        ]),
    ], h="match_parent"), padding="14dp"))
    write_layout("widget_g_soundfx_1", glass(col([
        row([
            img("fx_icon", "20dp", "20dp", "@drawable/sym_campaign"),
            tv("fx_title", 14, font="sans-serif-medium", w="0dp", layout_weight="1", layout_marginStart="8dp"),
            tv("fx_boost_value", 22, font="sans-serif-medium", layout_marginHorizontal="8dp"),
            img("fx_power", "32dp", "32dp", "@drawable/sym_power_settings_new", padding="6dp", background=CIRCLE),
        ], gravity="center_vertical"),
        tv("fx_boost_label", 11, DIM, layout_marginTop="6dp"),
        tap_bar("fx_boost_bar", "fx_boost", h="26dp", bar_h="8dp"),
        tv("fx_vol_label", 11, DIM, layout_marginTop="2dp"),
        tap_bar("fx_volume", "fx_vol", h="26dp", bar_h="8dp"),
        row([
            img("fx_all_icon", "16dp", "16dp", "@drawable/sym_grid_view"),
            tv("fx_all", 11, layout_marginStart="6dp"),
        ], w="wrap_content", gravity="center_vertical", padding="7dp", background=CHIP, layout_marginTop="6dp",
            id="@+id/fx_all_btn"),
    ]), padding="14dp"))
    text = f'''<?xml version="1.0" encoding="utf-8"?>
<!-- Generated by tools/widgets/generate_media_layouts.py. -->
<appwidget-provider {NS}
    android:minWidth="180dp"
    android:minHeight="180dp"
    android:minResizeWidth="110dp"
    android:minResizeHeight="110dp"
    android:targetCellWidth="3"
    android:targetCellHeight="3"
    android:updatePeriodMillis="0"
    android:initialLayout="@layout/widget_g_soundfx_0"
    android:previewLayout="@layout/widget_g_soundfx_0"
    android:description="@string/glass_widget_soundfx_desc"
    android:configure="com.shortcutalter.app.widget.glass.GlassWidgetConfigActivity"
    android:widgetFeatures="reconfigurable|configuration_optional"
    android:resizeMode="horizontal|vertical"
    android:widgetCategory="home_screen|keyguard" />
'''
    with open(os.path.join(XML, "glass_widget_soundfx.xml"), "w") as f:
        f.write(text)


if __name__ == "__main__":
    media()
    soundfx()
    print("ok")
