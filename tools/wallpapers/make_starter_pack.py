#!/usr/bin/env python3
"""Draws Wamid's original starter wallpapers into wallpapers/images/ (no third-party art).

Usage: python3 tools/wallpapers/make_starter_pack.py   then   python3 tools/wallpapers/build_index.py
"""
import math
import os
import random

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

W, H = 1080, 2340
ROOT = os.path.join(os.path.dirname(__file__), "..", "..", "wallpapers", "images")


def hex_rgb(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.float32)


def grid():
    y, x = np.mgrid[0:H, 0:W].astype(np.float32)
    return x / W, y / H


def gradient(stops):
    """Vertical-ish gradient through colour stops."""
    x, y = grid()
    t = np.clip(y * 0.85 + x * 0.15, 0, 1)
    cols = [hex_rgb(c) for c in stops]
    n = len(cols) - 1
    seg = np.minimum((t * n).astype(int), n - 1)
    local = (t * n - seg)[..., None]
    a = np.stack([cols[i] for i in range(n)])[seg]
    b = np.stack([cols[i + 1] for i in range(n)])[seg]
    return a + (b - a) * local


def glow(img, cx, cy, r, color, strength):
    x, y = grid()
    d = np.sqrt(((x - cx) * W) ** 2 + ((y - cy) * H) ** 2) / (r * W)
    k = np.clip(1 - d, 0, 1) ** 2 * strength
    return img + (hex_rgb(color) - img) * k[..., None]


def grain(img, amount=5, seed=1):
    rng = np.random.default_rng(seed)
    return img + rng.normal(0, amount, img.shape[:2])[..., None]


def to_image(arr):
    return Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")


def star_lattice(im, color, alpha, step=200, width=3):
    """Eight-point stars (two squares) on a staggered lattice, like zellige tiling."""
    overlay = Image.new("RGBA", im.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(overlay)
    rgb = tuple(int(v) for v in hex_rgb(color))
    r = step * 0.36
    row = 0
    y = -step
    while y < H + step:
        x = (step / 2 if row % 2 else 0) - step
        while x < W + step:
            for k in range(2):
                pts = []
                for i in range(4):
                    a = math.radians(45 * k + 90 * i)
                    pts.append((x + r * math.cos(a), y + r * math.sin(a)))
                d.polygon(pts, outline=rgb + (alpha,), width=width)
            d.ellipse((x - r * 0.28, y - r * 0.28, x + r * 0.28, y + r * 0.28), outline=rgb + (alpha // 2,), width=max(1, width - 1))
            x += step
        y += step / 2
        row += 1
    return Image.alpha_composite(im.convert("RGBA"), overlay).convert("RGB")


def dunes(base, colors, seed):
    rng = random.Random(seed)
    im = to_image(base).convert("RGBA")
    for i, c in enumerate(colors):
        layer = Image.new("RGBA", im.size, (0, 0, 0, 0))
        d = ImageDraw.Draw(layer)
        top = H * (0.45 + i * 0.13)
        amp = 60 + rng.random() * 70
        freq = 1.2 + rng.random() * 1.3
        phase = rng.random() * 6.28
        pts = [(0, H)]
        for xx in range(0, W + 20, 20):
            pts.append((xx, top + amp * math.sin(xx / W * freq * math.pi + phase) + 40 * math.sin(xx / W * 5 + phase * 2)))
        pts.append((W, H))
        d.polygon(pts, fill=tuple(int(v) for v in hex_rgb(c)) + (235,))
        layer = layer.filter(ImageFilter.GaussianBlur(1.2))
        im = Image.alpha_composite(im, layer)
    return im.convert("RGB")


def bokeh(base, colors, seed, count=38):
    rng = random.Random(seed)
    im = to_image(base).convert("RGBA")
    layer = Image.new("RGBA", im.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    for _ in range(count):
        r = rng.randint(30, 150)
        x, y = rng.randint(0, W), rng.randint(0, H)
        c = tuple(int(v) for v in hex_rgb(rng.choice(colors)))
        d.ellipse((x - r, y - r, x + r, y + r), fill=c + (rng.randint(25, 70),))
    layer = layer.filter(ImageFilter.GaussianBlur(14))
    return Image.alpha_composite(im, layer).convert("RGB")


def waves(base, color, seed, lines=46):
    rng = random.Random(seed)
    im = to_image(base).convert("RGBA")
    layer = Image.new("RGBA", im.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    rgb = tuple(int(v) for v in hex_rgb(color))
    ph = rng.random() * 6
    for i in range(lines):
        y0 = H * 0.25 + i * 22
        pts = []
        for xx in range(-10, W + 20, 12):
            t = xx / W
            pts.append((xx, y0 + 140 * math.sin(t * 3.2 + ph + i * 0.05) * math.sin(i * 0.07 + 0.4) + 50 * math.cos(t * 7 + i * 0.11)))
        d.line(pts, fill=rgb + (int(40 + 60 * math.sin(i / lines * math.pi)),), width=2)
    return Image.alpha_composite(im, layer).convert("RGB")


def arches(base, color, alpha=70):
    """Rows of pointed arches: a quiet mihrab-like rhythm."""
    im = to_image(base).convert("RGBA")
    layer = Image.new("RGBA", im.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    rgb = tuple(int(v) for v in hex_rgb(color))
    cols = 3
    aw = W / cols
    for row in range(5):
        top = 260 + row * 430
        for c in range(cols):
            x0 = c * aw + aw * 0.14
            x1 = (c + 1) * aw - aw * 0.14
            mid = (x0 + x1) / 2
            pts = [(x0, top + 360)]
            for k in range(0, 31):
                t = k / 30
                xx = x0 + (mid - x0) * t
                yy = top + 120 - 120 * math.sin(t * math.pi / 2) ** 0.8
                pts.append((xx, yy))
            pts.append((mid, top))
            for k in range(0, 31):
                t = k / 30
                xx = mid + (x1 - mid) * t
                yy = top + 120 - 120 * math.cos(t * math.pi / 2) ** 0.8
                pts.append((xx, yy))
            pts.append((x1, top + 360))
            d.line(pts, fill=rgb + (alpha,), width=3)
    return Image.alpha_composite(im, layer.filter(ImageFilter.GaussianBlur(0.6))).convert("RGB")


def build():
    os.makedirs(ROOT, exist_ok=True)
    out = []

    def save(name, img):
        path = os.path.join(ROOT, name + ".jpg")
        img.save(path, "JPEG", quality=86, optimize=True, progressive=True)
        out.append(path)

    # 1-4: geometric lattices (the classic dark-gold look)
    for i, (stops, glw, line) in enumerate([
        (["#0d0b08", "#1b1610", "#0b0a09"], "#8a6a2c", "#c9a45c"),
        (["#08131f", "#10263b", "#0a1622"], "#3a6ea5", "#9cc3e6"),
        (["#0a1f18", "#12382b", "#08140f"], "#3f8f6e", "#d7c38a"),
        (["#1a0d14", "#2c1420", "#12080d"], "#8a3d5c", "#e7b7c8"),
    ]):
        b = gradient(stops)
        b = glow(b, 0.15, 0.22, 0.9, glw, 0.55)
        b = glow(b, 0.85, 0.78, 0.8, glw, 0.35)
        b = grain(b, 4, i)
        save(f"zellige_{i + 1}", star_lattice(to_image(b), line, 46))

    # 5-7: dunes
    for i, (sky, layers) in enumerate([
        (["#f3d9b1", "#e8b27d", "#c9784a"], ["#d79b62", "#b9774a", "#8f5533", "#5e3622"]),
        (["#1b2140", "#4a3f6b", "#c98a7a"], ["#5a4467", "#3e2f52", "#271f3c", "#15112a"]),
        (["#dfe9ef", "#b8cbd6", "#8aa3b3"], ["#9bb0bd", "#7e95a4", "#5f7685", "#3f5462"]),
    ]):
        b = glow(gradient(sky), 0.7, 0.28, 0.35, "#fff4dc", 0.7)
        save(f"dunes_{i + 1}", dunes(grain(b, 3, 10 + i), layers, 7 + i))

    # 8-10: soft bokeh
    for i, (stops, cols) in enumerate([
        (["#0c1024", "#1c1f4a", "#2b1d4f"], ["#7c6cff", "#ff7ab6", "#59d0ff"]),
        (["#06201f", "#0d3b3a", "#0a2a33"], ["#5ff2c6", "#3fb6ff", "#d2ff7a"]),
        (["#241005", "#4a2309", "#2a1206"], ["#ffb347", "#ff7a3d", "#ffd98a"]),
    ]):
        save(f"bokeh_{i + 1}", bokeh(grain(gradient(stops), 3, 20 + i), cols, 30 + i))

    # 11-13: flowing lines
    for i, (stops, line) in enumerate([
        (["#05070d", "#0d1526", "#05070d"], "#6fa8ff"),
        (["#f5efe6", "#e9dfd1", "#d9cbb8"], "#8a6a4a"),
        (["#0f0a1c", "#1d1236", "#0f0a1c"], "#d27bff"),
    ]):
        save(f"lines_{i + 1}", waves(grain(gradient(stops), 3, 40 + i), line, 50 + i))

    # 14-16: arches
    for i, (stops, line) in enumerate([
        (["#0b0b0d", "#17171b", "#0b0b0d"], "#e0a243"),
        (["#e9e2d6", "#d8cbb6", "#c2b096"], "#6b4f2f"),
        (["#0b1430", "#16264d", "#0b1430"], "#e8c987"),
    ]):
        b = glow(gradient(stops), 0.5, 0.15, 0.7, line, 0.18)
        save(f"arches_{i + 1}", arches(grain(b, 3, 60 + i), line))

    # 17-20: aurora mesh
    for i, cols in enumerate([
        ("#04121a", ["#1fd1a5", "#2a6cff", "#8a3dff"]),
        ("#120712", ["#ff5f7e", "#ffb86b", "#7a3dff"]),
        ("#f4f6fa", ["#a8c8ff", "#ffd1e0", "#c9f2e3"]),
        ("#0a0a0a", ["#3a3a3a", "#6a6a6a", "#1f1f1f"]),
    ]):
        b = gradient([cols[0], cols[0]])
        for j, c in enumerate(cols[1]):
            b = glow(b, [0.2, 0.85, 0.45][j], [0.2, 0.45, 0.85][j], 0.95, c, 0.8)
        save(f"aurora_{i + 1}", to_image(grain(b, 4, 70 + i)).filter(ImageFilter.GaussianBlur(2)))
    return out


if __name__ == "__main__":
    for p in build():
        print(p)
