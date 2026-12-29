#!/usr/bin/env python3
"""The signature designs: solid discs and dark capsules on see-through glass, big even type,
one vivid accent. They are appended after each kind's older layouts, so the layout number
stored with an already placed widget keeps its meaning.

Run from the repo root: python3 tools/widgets/generate_signature_layouts.py"""
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
from generate_layouts import (DIM, NS, TEXT, XML, attrs, bar, box, clock, col, glass, img,  # noqa: E402
                              round_button, row, space, tv, write_layout)

MED = "sans-serif-medium"
BOLD = "sans-serif-black"
SLOT = "@drawable/glass_widget_slot"
HALO = "@drawable/glass_widget_halo"
FAINT = "#66FFFFFF"


def halo(id, size, icon, pad="13dp", **kw):
    """White disc with rings of light; its icon is black in every finish."""
    return box("FrameLayout", [
        img(None, "match_parent", "match_parent", HALO),
        img(id, "match_parent", "match_parent", icon, padding=pad, tint="#FF101114"),
    ], w=size, h=size, **kw)


def stack(children, **kw):
    return box("FrameLayout", children, h="match_parent", **kw)


# ---- Clocks ---------------------------------------------------------------------------


def clocks():
    # 8: wheel. The minutes around the current one are the same live TextClock in time
    # zones a minute or two away (set by the renderer), so nothing has to wake up to turn it.
    def minute(i, color, size=34):
        # Fixed heights: Arabic digits come from a taller fallback font and would push the middle off.
        return clock(f"clock_wheel_{i}", "mm", "mm", size, color, font="serif", textStyle="bold", gravity="center",
                     layout_height="50dp" if i == 2 else "40dp")
    write_layout("widget_g_clock_10", glass(row([
        clock("clock_time", "HH:", "h:", 42, font="serif", textStyle="bold"),
        col([
            minute(0, "#33FFFFFF"), minute(1, FAINT), minute(2, TEXT, 42), minute(3, FAINT), minute(4, "#33FFFFFF"),
        ], w="wrap_content", h="212dp", gravity="center"),
    ], w="wrap_content", h="212dp", gravity="center_vertical", layoutDirection="ltr", baselineAligned="false"), padding="6dp"))
    # 9: day, date, time and AM/PM as four lines of terminal type.
    write_layout("widget_g_clock_11", glass(col([
        clock("clock_day", "EEE", "EEE", 20, font="monospace", textStyle="bold", textAllCaps="true"),
        clock("clock_date", "dd MMM", "dd MMM", 20, font="monospace", textStyle="bold", textAllCaps="true"),
        clock("clock_hour_accent", "HH:mm", "hh:mm", 20, font="monospace", textStyle="bold"),
        clock("clock_minutes", "a", "a", 20, DIM, font="monospace", textStyle="bold", textAllCaps="true"),
    ], w="wrap_content"), padding="18dp"))
    # 10: hours over minutes, as big as the tile allows.
    write_layout("widget_g_clock_12", glass(col([
        clock("clock_hour_accent", "HH", "hh", 58, font=BOLD, letterSpacing="0.02"),
        clock("clock_time", "mm", "mm", 58, font=BOLD, letterSpacing="0.02", layout_marginTop="-6dp"),
    ], w="wrap_content", gravity="center_horizontal"), padding="6dp"))
    # 11: handwritten.
    write_layout("widget_g_clock_13", glass(col([
        clock("clock_day", "EEEE", "EEEE", 23, font="cursive", textStyle="bold"),
        clock("clock_date", "d MMMM", "d MMMM", 23, font="cursive", textStyle="bold"),
        clock("clock_time", "HH:mm", "h:mm", 26, font="cursive", textStyle="bold"),
        clock("clock_minutes", "a", "a", 18, DIM, font="cursive", textStyle="bold"),
    ], w="wrap_content", gravity="center_horizontal"), padding="12dp"))
    # 12: analog whose ticks follow the tile's own rounded square.
    for ink in (False, True):
        s = "_ink" if ink else ""
        hands = {"id": "@+id/clock_analog", "layout_width": "match_parent", "layout_height": "match_parent",
                 "dial": "@drawable/clock_dial_none", "hand_hour": f"@drawable/clock_hand_hour_round{s}",
                 "hand_minute": f"@drawable/clock_hand_minute_round{s}", "hand_second": f"@drawable/clock_hand_second_thin{s}"}
        write_layout(f"widget_g_clock_14{s}", glass(stack([
            img("clock_dial", "match_parent", "match_parent", scaleType="fitCenter"),
            f"<AnalogClock{attrs(hands)} />",
        ]), padding="9dp"))
    # 13: no pane at all; the digits themselves are the glass.
    write_layout("widget_g_clock_15", glass(col([
        clock("clock_time", "HH:mm", "h:mm", 104, font=BOLD, letterSpacing="-0.03"),
        clock("clock_date", "EEEE d MMMM", "EEEE d MMMM", 16, font=MED),
    ], w="wrap_content", gravity="center_horizontal"), padding="0dp"))


# ---- Battery, time --------------------------------------------------------------------


def system():
    # 2: capsules in a frame.
    write_layout("widget_g_system_2", glass(col([
        tv("system_battery_state", 14, font=MED),
        img("system_art", "match_parent", "46dp", scaleType="fitCenter", layout_marginVertical="12dp"),
        tv("system_battery_value", 28, font=MED),
    ], gravity="center_horizontal"), padding="14dp"))
    # 3: a glass bulb filled to the level.
    write_layout("widget_g_system_3", glass(col([
        tv("system_battery_value", 34, font=MED),
        tv("system_battery_state", 13, font="sans-serif", layout_marginTop="2dp"),
        space(h="0dp", weight="1"),
        img("system_art", "54dp", "54dp", layout_gravity="end"),
    ], h="match_parent"), padding="18dp"))
    # 4: percentage and three bars in a pill.
    write_layout("widget_g_system_4", glass(row([
        tv("system_battery_value", 22, font=MED, w="0dp", layout_weight="1"),
        img("system_art", "52dp", "34dp"),
    ], gravity="center_vertical"), padding="16dp"))
    # 5: halo bolt in a pill.
    write_layout("widget_g_system_5", glass(row([
        halo("system_bolt", "44dp", "@drawable/sym_bolt", pad="13dp"),
        tv("system_battery_value", 24, font=MED, w="0dp", layout_weight="1", gravity="center"),
    ], gravity="center_vertical"), padding="10dp"))


def progress():
    # 2: the year as dots, one per day.
    write_layout("widget_g_progress_2", glass(col([
        row([tv("year_label", 15, font=MED, w="0dp", layout_weight="1"), tv("year_percent", 15, font=MED)],
            gravity="center_vertical"),
        img("progress_dots", "match_parent", "0dp", layout_weight="1", scaleType="fitCenter", layout_marginTop="10dp"),
    ], h="match_parent"), padding="16dp"))


def countdown():
    # 2: a clover badge over title, days and date.
    write_layout("widget_g_countdown_2", glass(col([
        img("countdown_badge", "42dp", "42dp"),
        space(h="0dp", weight="1"),
        tv("countdown_title", 13, font=MED),
        tv("countdown_days", 30, DIM, font=BOLD),
        tv("countdown_caption", 12, font="sans-serif"),
    ], h="match_parent"), padding="16dp"))


# ---- Weather --------------------------------------------------------------------------


def weather():
    # 5: icon and temperature in a pill.
    write_layout("widget_g_weather_5", glass(row([
        img("w_icon", "46dp", "46dp"),
        tv("w_temp", 30, font=BOLD, w="0dp", layout_weight="1", gravity="center"),
    ], gravity="center_vertical"), padding="12dp"))
    # 6: one long line: place and how it feels.
    write_layout("widget_g_weather_6", glass(row([
        img("w_icon", "46dp", "46dp", layout_marginStart="6dp"),
        col([
            tv("w_city", 17, font=BOLD),
            tv("w_line", 13, DIM, layout_marginTop="2dp"),
        ], w="0dp", layout_weight="1", layout_marginHorizontal="12dp"),
        tv("w_temp", 26, font=MED, layout_marginEnd="8dp"),
    ], gravity="center_vertical"), padding="8dp"))
    # 7: the weather as a sentence; the words that matter are bright.
    def line(*parts, **kw):
        return row(list(parts), w="wrap_content", gravity="center_vertical", **kw)
    write_layout("widget_g_weather_7", glass(col([
        tv("w_date", 17, font=MED),
        line(tv("w_temp", 17, font=MED), tv("w_word_now", 17, DIM, font=MED, layout_marginStart="6dp"), layout_marginTop="3dp"),
        line(tv("w_word_in", 17, DIM, font=MED), tv("w_city", 17, font=MED, layout_marginStart="6dp"), layout_marginTop="3dp"),
        line(tv("w_word_feels", 17, DIM, font=MED), tv("w_feels", 17, font=MED, layout_marginStart="6dp"), layout_marginTop="3dp"),
        tv("w_cond", 17, font=MED, layout_marginTop="3dp"),
    ], w="wrap_content"), padding="16dp", gravity="center_vertical|start"))


# ---- Search ---------------------------------------------------------------------------


def search():
    # 2: a dark field with its tools inside, and the assistant's accent disc.
    write_layout("widget_g_search_2", glass(row([
        row([
            img("search_icon", "22dp", "22dp", "@drawable/sym_search"),
            tv("search_hint", 14, DIM, w="0dp", layout_weight="1", layout_marginStart="10dp"),
            img("search_qr", "36dp", "36dp", "@drawable/sym_qr_code_2", padding="8dp"),
        ], w="0dp", layout_weight="1", h="match_parent", gravity="center_vertical", paddingStart="16dp",
            paddingEnd="8dp", background=SLOT, id="@+id/search_bar"),
        round_button("search_mic", "42dp", "@drawable/sym_mic", pad="13dp", layout_marginStart="7dp"),
    ], h="match_parent", gravity="center_vertical"), padding="10dp"))
    # 3: search with one labelled capsule.
    write_layout("widget_g_search_3", glass(row([
        row([img("search_icon", "26dp", "26dp", "@drawable/sym_search")], w="0dp", layout_weight="1", h="match_parent",
            gravity="center_vertical", paddingStart="14dp", paddingEnd="8dp", id="@+id/search_bar"),
        box("FrameLayout", [tv("search_chip", 14, font=MED, layout_gravity="center")], w="wrap_content", h="match_parent",
            paddingHorizontal="20dp", background=SLOT),
    ], h="match_parent", gravity="center_vertical"), padding="10dp"))


# ---- Shortcuts, apps, contacts --------------------------------------------------------


def slot(i, size, glyph=20, icon="24dp", **kw):
    return box("FrameLayout", [
        img(f"dock_circle_{i}", "match_parent", "match_parent", "@drawable/glass_widget_circle"),
        tv(f"dock_glyph_{i}", glyph, w="match_parent", h="match_parent", gravity="center"),
        img(f"dock_icon_{i}", icon, icon, layout_gravity="center", visibility="gone"),
    ], w=size, h=size, id=f"@+id/dock_slot_{i}", **kw)


def docks():
    # 2: six discs in a pill.
    cells = [box("FrameLayout", [slot(i, "42dp", layout_gravity="center")], w="0dp", h="match_parent", layout_weight="1")
             for i in range(6)]
    write_layout("widget_g_dock_2", glass(row(cells, h="match_parent", gravity="center_vertical"), padding="10dp"))
    # 3: six discs around a circle.
    def spot(i, gravity, **m):
        return slot(i, "38dp", 17, "20dp", layout_gravity=gravity, **m)
    write_layout("widget_g_dock_3", glass(stack([box("FrameLayout", [
        spot(0, "top|start", layout_marginStart="23dp", layout_marginTop="2dp"),
        spot(1, "top|end", layout_marginEnd="23dp", layout_marginTop="2dp"),
        spot(2, "center_vertical|end"),
        spot(3, "bottom|end", layout_marginEnd="23dp", layout_marginBottom="2dp"),
        spot(4, "bottom|start", layout_marginStart="23dp", layout_marginBottom="2dp"),
        spot(5, "center_vertical|start"),
        img("dock_center", "20dp", "20dp", "@drawable/glass_widget_quad", layout_gravity="center"),
    ], w="130dp", h="130dp", layout_gravity="center", layoutDirection="ltr")]), padding="4dp"))
    # 4: a single button that is the whole widget.
    write_layout("widget_g_dock_4", glass(box("FrameLayout", [
        img("dock_circle_0", "match_parent", "match_parent", "@drawable/glass_widget_fill_pill", scaleType="fitXY", visibility="gone", foreground="@drawable/glass_widget_bevel_pill"),
        tv("dock_glyph_0", 26, w="match_parent", h="match_parent", gravity="center"),
        img("dock_icon_0", "30dp", "30dp", layout_gravity="center", visibility="gone"),
    ], h="match_parent", id="@+id/dock_slot_0"), padding="0dp"))
    # contacts 2: people in a list.
    rows = []
    for i in range(3):
        rows.append(row([
            box("FrameLayout", [
                img(f"dock_circle_{i}", "match_parent", "match_parent", "@drawable/glass_widget_circle"),
                tv(f"dock_glyph_{i}", 17, w="match_parent", h="match_parent", gravity="center"),
                img(f"dock_icon_{i}", "20dp", "20dp", layout_gravity="center", visibility="gone"),
            ], w="40dp", h="40dp"),
            tv(f"dock_label_{i}", 16, font=MED, w="0dp", layout_weight="1", layout_marginStart="12dp"),
        ], h="0dp", layout_weight="1", gravity="center_vertical", id=f"@+id/dock_slot_{i}"))
    write_layout("widget_g_contacts_2", glass(col(rows, h="match_parent"), padding="14dp"))


# ---- Notes, quotes, photos ------------------------------------------------------------


def badge(id="badge", icon="@drawable/glass_widget_pencil"):
    return round_button(id, "32dp", icon, pad="8dp")


def words():
    lines = []
    for i in range(6):
        lines.append(col([
            row([
                img(f"note_mark_{i}", "14dp", "14dp", "@drawable/glass_widget_chevron", autoMirrored=None),
                tv(f"note_line_{i}", 14, w="0dp", layout_weight="1", layout_marginStart="8dp"),
            ], h="0dp", layout_weight="1", gravity="center_vertical"),
            img(f"note_rule_{i}", "match_parent", "0.8dp", "@drawable/glass_widget_hairline", scaleType="fitXY",
                layout_marginStart="22dp"),
        ], h="0dp", layout_weight="1", id=f"@+id/note_row_{i}"))
    write_layout("widget_g_note_3", glass(col([
        row([tv("note_title", 18, font=MED, w="0dp", layout_weight="1"), badge()], gravity="center_vertical"),
        *lines,
    ], h="match_parent"), padding="16dp"))
    # quote 3: a poster drawn at render time.
    write_layout("widget_g_quote_3", glass(stack([
        img("quote_poster", "match_parent", "match_parent", scaleType="fitCenter", importantForAccessibility="yes"),
    ]), padding="12dp"))
    # photo 1 clover, 2 staircase: the picture itself has the shape, so there is no pane.
    write_layout("widget_g_photo_1", box("FrameLayout", [
        img("glass_pane", "match_parent", "match_parent", "@drawable/glass_widget_fill", scaleType="fitXY", visibility="gone"),
        img("photo_image", "match_parent", "match_parent", scaleType="fitCenter"),
        img("glass_edge", "match_parent", "match_parent", "@drawable/glass_widget_edge", scaleType="fitXY", visibility="gone"),
        col([
            img("photo_hint_icon", "28dp", "28dp", "@drawable/sym_photo_size_select_large"),
            tv("photo_hint", 12, DIM, layout_marginTop="8dp", gravity="center", maxLines="2"),
        ], w="match_parent", h="match_parent", gravity="center", id="@+id/photo_empty"),
        tv("photo_caption", 13, w="wrap_content", layout_gravity="bottom|center_horizontal", layout_margin="22dp",
           shadowColor="#80000000", shadowRadius="6"),
    ], w="match_parent", h="match_parent", id="@+id/glass_root"))


# ---- Media ----------------------------------------------------------------------------


def media():
    # 8: a pill with the cover, the title and a dark capsule of controls.
    controls = box("FrameLayout", [
        img(None, "match_parent", "34dp", SLOT, scaleType="fitXY", layout_gravity="center_vertical"),
        row([
            img("media_prev", "0dp", "34dp", "@drawable/sym_skip_previous", layout_weight="1", padding="8dp"),
            round_button("media_play", "42dp", "@drawable/sym_play_arrow", pad="10dp"),
            img("media_next", "0dp", "34dp", "@drawable/sym_skip_next", layout_weight="1", padding="8dp"),
        ], h="match_parent", gravity="center_vertical", layoutDirection="ltr"),
    ], w="122dp", h="match_parent")
    write_layout("widget_g_media_8", glass(row([
        img("media_cover", "42dp", "42dp"),
        col([
            tv("media_title", 14, font=MED),
            tv("media_artist", 12, layout_marginTop="1dp"),
        ], w="0dp", layout_weight="1", layout_marginHorizontal="10dp"),
        controls,
    ], h="match_parent", gravity="center_vertical"), padding="10dp"))
    # 9: the cover fills the tile.
    write_layout("widget_g_media_9", glass(stack([
        img("media_cover", "match_parent", "match_parent", scaleType="fitXY"),
        col([
            space(h="0dp", weight="1"),
            tv("media_title", 15, "#FFFFFFFF", font=MED, gravity="center", w="match_parent"),
            tv("media_artist", 12, "#CCFFFFFF", gravity="center", w="match_parent", layout_marginTop="2dp"),
            row([
                round_button("media_prev", "34dp", "@drawable/sym_skip_previous"),
                round_button("media_play", "46dp", "@drawable/sym_play_arrow", pad="10dp", layout_marginHorizontal="7dp"),
                round_button("media_next", "34dp", "@drawable/sym_skip_next"),
            ], w="wrap_content", gravity="center_vertical", layout_gravity="center_horizontal", layout_marginTop="8dp",
                layoutDirection="ltr"),
        ], h="match_parent", padding="14dp"),
    ]), padding="0dp"))


# ---- Faith ----------------------------------------------------------------------------


def faith():
    # qibla 2: the compass is the widget.
    write_layout("widget_g_qibla_2", glass(stack([
        img("qibla_compass", "match_parent", "match_parent", scaleType="fitCenter"),
    ]), padding="5dp"))
    # prayer 3: the next prayer in a pill.
    write_layout("widget_g_prayer_3", glass(row([
        halo("prayer_halo", "44dp", "@drawable/sym_mosque", pad="12dp"),
        col([
            tv("prayer_next_name", 18, font=MED),
            box("Chronometer", [], w="wrap_content", id="@+id/prayer_next_in", textSize="12sp", textColor=DIM,
                countDown="true"),
        ], w="0dp", layout_weight="1", layout_marginHorizontal="12dp"),
        tv("prayer_next_time", 26, font=MED, layout_marginEnd="14dp"),
    ], h="match_parent", gravity="center_vertical"), padding="10dp"))


# ---- Quick buttons --------------------------------------------------------------------


def toggles():
    names = ["wifi", "bluetooth", "torch", "data", "sound", "settings"]
    icons = ["sym_wifi", "sym_bluetooth", "sym_flashlight_on", "sym_sync_alt", "sym_volume_up", "sym_settings"]
    cells = [box("FrameLayout", [round_button(f"tg_{n}", "42dp", f"@drawable/{ic}", pad="11dp", layout_gravity="center")],
                 w="0dp", h="match_parent", layout_weight="1", id=f"@+id/tg_{n}_btn") for n, ic in zip(names, icons)]
    # 0: six buttons in a pill.
    write_layout("widget_g_toggles_0", glass(row(cells, h="match_parent", gravity="center_vertical"), padding="10dp"))

    # 1: ring / vibrate / silent as a knob that slides between three stops.
    def stop(name, icon):
        return box("FrameLayout", [
            img(f"tg_{name}_dot", "7dp", "7dp", "@drawable/glass_widget_circle", layout_gravity="center"),
            box("FrameLayout", [
                img(None, "match_parent", "match_parent", HALO),
                img(None, "match_parent", "match_parent", icon, padding="15dp", tint="#FF101114"),
            ], w="54dp", h="54dp", layout_gravity="center", id=f"@+id/tg_{name}_knob", visibility="gone"),
        ], w="0dp", h="match_parent", layout_weight="1", id=f"@+id/tg_{name}_stop")
    write_layout("widget_g_toggles_1", glass(row([
        stop("ring", "@drawable/sym_volume_up"), stop("vibrate", "@drawable/sym_vibration"),
        stop("silent", "@drawable/sym_volume_off"),
    ], h="match_parent", gravity="center_vertical", layoutDirection="ltr"), padding="6dp"))
    # 2: the torch as one big button.
    write_layout("widget_g_toggles_2", glass(box("FrameLayout", [
        img("tg_torch_bg", "match_parent", "match_parent", "@drawable/glass_widget_fill_pill", scaleType="fitXY", foreground="@drawable/glass_widget_bevel_pill"),
        img("tg_torch", "30dp", "30dp", "@drawable/sym_flashlight_on", layout_gravity="center"),
    ], h="match_parent", id="@+id/tg_torch_btn"), padding="0dp"))
    # 3: volume as a thick slider.
    zones = [box("FrameLayout", [], w="0dp", h="match_parent", layout_weight="1", id=f"@+id/media_vol_{i}") for i in range(10)]
    write_layout("widget_g_toggles_3", glass(box("FrameLayout", [
        img("tg_slider", "match_parent", "30dp", scaleType="fitXY", layout_gravity="center_vertical"),
        row(zones, h="match_parent"),
    ], h="match_parent", layoutDirection="ltr"), padding="16dp"))
    with open(os.path.join(XML, "glass_widget_toggles.xml"), "w") as f:
        f.write(f'''<?xml version="1.0" encoding="utf-8"?>
<!-- Generated by tools/widgets/generate_signature_layouts.py. -->
<appwidget-provider {NS}
    android:minWidth="110dp"
    android:minHeight="40dp"
    android:minResizeWidth="40dp"
    android:minResizeHeight="40dp"
    android:targetCellWidth="4"
    android:targetCellHeight="1"
    android:updatePeriodMillis="0"
    android:initialLayout="@layout/widget_g_toggles_0"
    android:previewLayout="@layout/widget_g_toggles_0"
    android:description="@string/glass_widget_toggles_desc"
    android:configure="com.shortcutalter.app.widget.glass.GlassWidgetConfigActivity"
    android:widgetFeatures="reconfigurable|configuration_optional"
    android:resizeMode="horizontal|vertical"
    android:widgetCategory="home_screen|keyguard" />
''')


# ---- Drawn faces (WidgetFaces.kt) -------------------------------------------------------


def faces():
    def art(*over, id="face_art"):
        return stack([img(id, "match_parent", "match_parent", scaleType="fitXY", importantForAccessibility="yes"), *over])

    # The whole widget is one drawing.
    write_layout("widget_g_face", glass(art(), padding="0dp"))
    # The designs of widget/glass/mold: one drawing that keeps its proportions, and with buttons
    # a layer per zone. A zone's place is the padding of its outer box, set by the renderer.
    fitted = img("face_art", "match_parent", "match_parent", scaleType="fitCenter", importantForAccessibility="yes")
    zones = [box("FrameLayout", [box("FrameLayout", [], w="match_parent", h="match_parent", id=f"@+id/face_hit_{i}")],
                 w="match_parent", h="match_parent", id=f"@+id/face_zone_{i}", visibility="gone") for i in range(12)]
    for name, over in (("widget_g_mold", []), ("widget_g_mold_zones", zones)):
        write_layout(name, glass(stack([fitted, *over]), padding="0dp").replace('scaleType="fitXY"', 'scaleType="fitCenter"'))
    for name, (w, h, cw, ch) in {"digits": (250, 110, 4, 2), "dial": (110, 110, 2, 2), "calendar": (250, 110, 4, 2), "switch": (110, 40, 2, 1),
                                 "level": (110, 40, 2, 1), "device": (110, 110, 2, 2), "launcher": (40, 40, 1, 1)}.items():
        path = os.path.join("app", "src", "main", "res", "xml", f"glass_widget_{name}.xml")
        with open(path, "w", encoding="utf-8") as f:
            f.write(f'''<?xml version="1.0" encoding="utf-8"?>
<!-- Generated by tools/widgets/generate_signature_layouts.py. -->
<appwidget-provider {NS}
    android:minWidth="{w}dp"
    android:minHeight="{h}dp"
    android:minResizeWidth="40dp"
    android:minResizeHeight="40dp"
    android:targetCellWidth="{cw}"
    android:targetCellHeight="{ch}"
    android:updatePeriodMillis="0"
    android:initialLayout="@layout/widget_g_mold"
    android:previewLayout="@layout/widget_g_mold"
    android:description="@string/glass_widget_{name}_desc"
    android:configure="com.shortcutalter.app.widget.glass.GlassWidgetConfigActivity"
    android:widgetFeatures="reconfigurable|configuration_optional"
    android:resizeMode="horizontal|vertical"
    android:widgetCategory="home_screen|keyguard" />
''')
    # Giant numerals under the system's own live hands.
    for ink in (False, True):
        s = "_ink" if ink else ""
        hands = {"id": "@+id/clock_analog", "layout_width": "match_parent", "layout_height": "match_parent",
                 "dial": "@drawable/clock_dial_none", "hand_hour": "@drawable/clock_hand_hour_accent",
                 "hand_minute": f"@drawable/clock_hand_minute_round{s}"}
        write_layout(f"widget_g_face_dial{s}", glass(art(f"<AnalogClock{attrs(hands)} />"), padding="0dp"))

    # Click wheel: five invisible buttons over the drawing.
    def zone(id, w="0dp", h="match_parent"):
        return box("FrameLayout", [], w=w, h=h, layout_weight="1", id=f"@+id/{id}")
    write_layout("widget_g_face_wheel", glass(art(col([
        zone("media_volup", "match_parent", "0dp"),
        row([zone("media_prev"), zone("media_play"), zone("media_next")], h="0dp", layout_weight="1", layoutDirection="ltr"),
        zone("media_voldown", "match_parent", "0dp"),
    ], h="match_parent")), padding="0dp"))

    # Four discs of glass, two by two.
    def disc(name, icon):
        return box("FrameLayout", [round_button(f"tg_{name}", "56dp", f"@drawable/{icon}", pad="15dp", layout_gravity="center")],
                   w="0dp", h="match_parent", layout_weight="1", id=f"@+id/tg_{name}_btn")
    write_layout("widget_g_toggles_4", glass(col([
        row([disc("wifi", "sym_wifi"), disc("bluetooth", "sym_bluetooth")], h="0dp", layout_weight="1"),
        row([disc("sound", "sym_volume_up"), disc("torch", "sym_flashlight_on")], h="0dp", layout_weight="1"),
    ], h="match_parent"), padding="8dp"))


if __name__ == "__main__":
    for make in (clocks, system, progress, countdown, weather, search, docks, words, media, faith, toggles, faces):
        make()
    print("ok")
