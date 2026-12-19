# Wallpapers without a server

The Wallpapers tab has four sources, none of which needs hosting:

1. **Generated** - drawn on the phone from the Wamid themes (`themes/ThemeArt`).
2. **Wamid collection** - images in this repository's `wallpapers/` folder, read through
   [jsDelivr](https://www.jsdelivr.com/) (a free CDN that mirrors public GitHub repos),
   falling back to `raw.githubusercontent.com`. The app caches the index for 12 hours.
3. **Picture of the day** - Wikipedia's featured picture feed
   (`en.wikipedia.org/api/rest_v1/feed/featured/YYYY/MM/DD`), freely licensed, shown
   with author and licence.
4. **Your photos** - Android's photo picker (no storage permission).

## Adding wallpapers to the collection

1. Put `.jpg`/`.png` files (portrait, about 1080x2340) in `wallpapers/images/`.
   Name them `<category>_<n>.jpg` (e.g. `zellige_5.jpg`), or describe them in
   `wallpapers/meta.json`:
   ```json
   {"my_photo": {"title_ar": "...", "title_en": "...", "category": "nature",
     "category_ar": "طبيعة", "category_en": "Nature",
     "author": "...", "license": "CC BY 4.0", "source": "https://..."}}
   ```
2. Run `python3 tools/wallpapers/build_index.py` (makes thumbnails + `index.json`).
3. Commit and push to `main`. Phones see them on the next refresh, no app update.

Only add images you own or whose licence allows redistribution (CC0, CC BY with credit).
The starter pack is original art from `tools/wallpapers/make_starter_pack.py`.
jsDelivr caches branches for up to 12 hours; the refresh button in the app re-reads the index.
