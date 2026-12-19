#!/usr/bin/env python3
"""Builds wallpapers/index.json and thumbnails from wallpapers/images/.

To add wallpapers: drop .jpg/.png files into wallpapers/images/, optionally describe them in
wallpapers/meta.json ({"file name without extension": {"title_ar":..,"title_en":..,
"category":..,"author":..,"license":..,"source":..}}), run this script, commit and push.
The app reads the JSON through the free jsDelivr CDN (with raw.githubusercontent.com as a
fallback), so no server or hosting is needed.
"""
import json
import os

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, "..", "..", "wallpapers"))
IMAGES = os.path.join(ROOT, "images")
THUMBS = os.path.join(ROOT, "thumbs")
CATEGORIES = {
    "zellige": ("زخارف", "Patterns"),
    "dunes": ("رمال", "Dunes"),
    "bokeh": ("أضواء", "Lights"),
    "lines": ("خطوط", "Lines"),
    "arches": ("أقواس", "Arches"),
    "aurora": ("ألوان", "Aurora"),
}


def main():
    os.makedirs(THUMBS, exist_ok=True)
    meta_path = os.path.join(ROOT, "meta.json")
    meta = json.load(open(meta_path, encoding="utf-8")) if os.path.exists(meta_path) else {}
    items = []
    for name in sorted(os.listdir(IMAGES)):
        stem, ext = os.path.splitext(name)
        if ext.lower() not in (".jpg", ".jpeg", ".png", ".webp"):
            continue
        im = Image.open(os.path.join(IMAGES, name)).convert("RGB")
        w, h = im.size
        thumb = im.copy()
        thumb.thumbnail((360, 780))
        thumb.save(os.path.join(THUMBS, stem + ".jpg"), "JPEG", quality=80, optimize=True)
        m = meta.get(stem, {})
        cat = m.get("category") or stem.split("_")[0]
        ar, en = CATEGORIES.get(cat, (cat, cat))
        avg = im.resize((1, 1)).getpixel((0, 0))
        items.append({
            "id": stem,
            "title_ar": m.get("title_ar", ar),
            "title_en": m.get("title_en", en),
            "category": cat,
            "category_ar": m.get("category_ar", ar),
            "category_en": m.get("category_en", en),
            "image": f"images/{name}",
            "thumb": f"thumbs/{stem}.jpg",
            "width": w,
            "height": h,
            "color": "#%02x%02x%02x" % avg,
            "author": m.get("author", "Wamid"),
            "license": m.get("license", "Wamid original"),
            "source": m.get("source", ""),
        })
    index = {"version": 1, "items": items}
    with open(os.path.join(ROOT, "index.json"), "w", encoding="utf-8") as f:
        json.dump(index, f, ensure_ascii=False, indent=1)
    print(f"{len(items)} wallpapers -> {os.path.join(ROOT, 'index.json')}")


if __name__ == "__main__":
    main()
