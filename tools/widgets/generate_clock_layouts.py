#!/usr/bin/env python3
"""Clock faces drawn as bitmaps behind an AnalogClock (numerals, scalloped, wide, ring).

AnalogClock only takes a dial and two hand drawables; the faces here need text and
shapes a vector can't hold, so the dial is a transparent drawable and ClockDials draws
the face into clock_dial at render time."""
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
from generate_layouts import DIM, attrs, box, clock, col, glass, img, row, write_layout  # noqa: E402


def hands(size, bold, ink, **kw):
    s = "_ink" if ink else ""
    b = "_bold" if bold else ""
    a = {"id": "@+id/clock_analog", "layout_width": size, "layout_height": size,
         "dial": "@drawable/clock_dial_none", "hand_hour": f"@drawable/clock_hand_hour{b}{s}",
         "hand_minute": f"@drawable/clock_hand_minute{b}{s}"}
    a.update(kw)
    return f"<AnalogClock{attrs(a)} />"


def face(bold, ink):
    return box("FrameLayout", [
        img("clock_dial", "match_parent", "match_parent", scaleType="fitCenter"),
        hands("match_parent", bold, ink),
    ], h="match_parent")


def main():
    for ink in (False, True):
        s = "_ink" if ink else ""
        write_layout(f"widget_g_clk_numerals{s}", glass(face(False, ink), padding="10dp"))
        write_layout(f"widget_g_clk_cookie{s}", glass(face(True, ink), padding="10dp"))
        write_layout(f"widget_g_clk_wide{s}", glass(box("FrameLayout", [
            img("clock_dial", "match_parent", "match_parent", scaleType="fitXY"),
            row([
                clock("clock_time", "HH", "hh", 52, font="sans-serif-black", w="0dp", layout_weight="1", gravity="center"),
                hands("78dp", False, ink),
                clock("clock_minutes", "mm", "mm", 52, font="sans-serif-black", w="0dp", layout_weight="1", gravity="center"),
            ], h="match_parent", gravity="center_vertical", layoutDirection="ltr"),
        ], h="match_parent"), padding="8dp"))
    write_layout("widget_g_clk_ring", glass(box("FrameLayout", [
        img("clock_dial", "match_parent", "match_parent", scaleType="fitCenter"),
        col([
            clock("clock_time", "HH:mm", "h:mm", 34, font="sans-serif-medium"),
            clock("clock_date", "EEE d", "EEE d", 12, DIM, layout_marginTop="2dp"),
        ], w="match_parent", h="match_parent", gravity="center"),
    ], h="match_parent"), padding="10dp"))
    print("ok")


if __name__ == "__main__":
    main()
