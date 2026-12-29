#!/usr/bin/env python3
"""Weather glass widget layouts (weather 0-4) and their provider info.

0 simple, 1 hourly, 2 week with range bars, 3 details, 4 sky. Run from the repo root:
python3 tools/widgets/generate_weather_layouts.py"""
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
from generate_layouts import (DIM, XML, NS, box, col, glass, img, row, tv, write_layout, space)  # noqa: E402

CHIP = "@drawable/glass_widget_chip"


def place(size=12, **kw):
    return row([
        img("w_loc_icon", "12dp", "12dp", "@drawable/sym_near_me"),
        tv("w_city", size, font="sans-serif-medium", layout_marginStart="4dp"),
    ], w="wrap_content", gravity="center_vertical", **kw)


def hour(i, icon="24dp"):
    return col([
        tv(f"w_h{i}_time", 10, DIM),
        img(f"w_h{i}_icon", icon, icon, layout_marginVertical="5dp"),
        tv(f"w_h{i}_temp", 13, font="sans-serif-medium"),
    ], w="0dp", layout_weight="1", gravity="center_horizontal")


def day(i):
    return row([
        tv(f"w_d{i}_name", 12, w="0dp", layout_weight="1"),
        img(f"w_d{i}_icon", "20dp", "20dp"),
        tv(f"w_d{i}_lo", 12, DIM, w="34dp", gravity="end"),
        img(f"w_d{i}_bar", "64dp", "6dp", scaleType="fitXY", layout_marginHorizontal="7dp"),
        tv(f"w_d{i}_hi", 12, font="sans-serif-medium", w="30dp"),
    ], gravity="center_vertical", h="0dp", layout_weight="1", layoutDirection="locale")


def detail(id, icon):
    return row([
        img(f"{id}_icon", "16dp", "16dp", icon),
        col([
            tv(f"{id}_label", 10, DIM),
            tv(id, 14, font="sans-serif-medium", layout_marginTop="1dp"),
        ], w="0dp", layout_weight="1", layout_marginStart="7dp"),
    ], w="0dp", layout_weight="1", gravity="center_vertical", padding="8dp", background=CHIP,
        layout_marginHorizontal="3dp")


def main():
    # 0: simple
    write_layout("widget_g_weather_0", glass(col([
        row([place(), space(weight="1"), img("w_icon", "34dp", "34dp")], gravity="center_vertical"),
        space(h="0dp", weight="1"),
        tv("w_temp", 46, font="sans-serif-medium", letterSpacing="-0.04"),
        tv("w_cond", 12, font="sans-serif-medium"),
        tv("w_hilo", 11, DIM, layout_marginTop="2dp"),
    ], h="match_parent"), padding="14dp"))
    # 1: hourly
    write_layout("widget_g_weather_1", glass(col([
        row([
            col([
                place(),
                tv("w_temp", 38, font="sans-serif-medium", letterSpacing="-0.03", layout_marginTop="2dp"),
            ], w="0dp", layout_weight="1"),
            col([
                img("w_icon", "30dp", "30dp"),
                tv("w_cond", 12, font="sans-serif-medium", layout_marginTop="4dp"),
                tv("w_hilo", 11, DIM, layout_marginTop="1dp"),
            ], w="wrap_content", gravity="end"),
        ], gravity="center_vertical"),
        space(h="0dp", weight="1"),
        row([hour(i) for i in range(6)], layout_marginTop="8dp"),
    ], h="match_parent"), padding="14dp"))
    # 2: week
    write_layout("widget_g_weather_2", glass(col([
        row([
            img("w_icon", "30dp", "30dp"),
            tv("w_temp", 30, font="sans-serif-medium", layout_marginStart="8dp"),
            col([
                place(),
                tv("w_cond", 11, DIM, layout_marginTop="2dp"),
            ], w="0dp", layout_weight="1", layout_marginStart="10dp"),
            tv("w_hilo", 11, DIM),
        ], gravity="center_vertical"),
        col([day(i) for i in range(5)], h="0dp", layout_weight="1", layout_marginTop="6dp"),
    ], h="match_parent"), padding="14dp"))
    # 3: details
    write_layout("widget_g_weather_3", glass(col([
        row([
            col([
                place(),
                tv("w_temp", 44, font="sans-serif-medium", letterSpacing="-0.04", layout_marginTop="2dp"),
                tv("w_cond", 12, font="sans-serif-medium"),
            ], w="0dp", layout_weight="1"),
            img("w_icon", "56dp", "56dp"),
        ], gravity="center_vertical"),
        space(h="0dp", weight="1"),
        row([detail("w_feels", "@drawable/sym_device_thermostat"), detail("w_hum", "@drawable/sym_water_drop")],
            layout_marginTop="6dp"),
        row([detail("w_wind", "@drawable/sym_air"), detail("w_uv", "@drawable/sym_light_mode")],
            layout_marginTop="6dp"),
    ], h="match_parent"), padding="12dp"))
    # 4: sky (a drawn backdrop under the content; text is always light here)
    sky = col([
        row([place(13), space(weight="1"), img("w_icon", "34dp", "34dp")], gravity="center_vertical"),
        tv("w_temp", 46, "#FFFFFFFF", font="sans-serif-medium", letterSpacing="-0.04"),
        tv("w_cond", 13, "#FFFFFFFF", font="sans-serif-medium"),
        tv("w_hilo", 11, "#CCFFFFFF", layout_marginTop="2dp"),
        space(h="0dp", weight="1"),
        row([hour(i, "22dp") for i in range(5)], layout_marginTop="6dp"),
    ], h="match_parent", padding="16dp")
    root = glass(box("FrameLayout", [
        img("w_sky", "match_parent", "match_parent", scaleType="fitXY"),
        sky,
    ], h="match_parent"), padding="0dp")
    write_layout("widget_g_weather_4", root)

    text = f'''<?xml version="1.0" encoding="utf-8"?>
<!-- Generated by tools/widgets/generate_weather_layouts.py. -->
<appwidget-provider {NS}
    android:minWidth="180dp"
    android:minHeight="110dp"
    android:minResizeWidth="110dp"
    android:minResizeHeight="110dp"
    android:targetCellWidth="3"
    android:targetCellHeight="2"
    android:updatePeriodMillis="3600000"
    android:initialLayout="@layout/widget_g_weather_0"
    android:previewLayout="@layout/widget_g_weather_0"
    android:description="@string/glass_widget_weather_desc"
    android:configure="com.shortcutalter.app.widget.glass.GlassWidgetConfigActivity"
    android:widgetFeatures="reconfigurable|configuration_optional"
    android:resizeMode="horizontal|vertical"
    android:widgetCategory="home_screen|keyguard" />
'''
    with open(os.path.join(XML, "glass_widget_weather.xml"), "w") as f:
        f.write(text)


if __name__ == "__main__":
    main()
    print("ok")
