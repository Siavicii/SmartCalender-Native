#!/usr/bin/env python3
"""Download Vazirmatn/Shabnam woff2 (same fonts as web version) and convert to TTF for res/font."""
import os, urllib.request
from fontTools.ttLib import TTFont
FILES = {
    "vazirmatn_regular.ttf": "https://cdn.jsdelivr.net/npm/@fontsource/vazirmatn@5/files/vazirmatn-arabic-400-normal.woff2",
    "vazirmatn_bold.ttf": "https://cdn.jsdelivr.net/npm/@fontsource/vazirmatn@5/files/vazirmatn-arabic-700-normal.woff2",
    "shabnam_regular.ttf": "https://cdn.jsdelivr.net/gh/rastikerdar/shabnam-font@v5.0.1/dist/Shabnam.woff2",
    "shabnam_bold.ttf": "https://cdn.jsdelivr.net/gh/rastikerdar/shabnam-font@v5.0.1/dist/Shabnam-Bold.woff2",
}
dst = os.path.join(os.path.dirname(os.path.abspath(__file__)), "app/src/main/res/font")
os.makedirs(dst, exist_ok=True)
for out, url in FILES.items():
    path = os.path.join(dst, out)
    if os.path.exists(path) and os.path.getsize(path) > 10000:
        print("keep", out); continue
    tmp = path + ".woff2"
    urllib.request.urlretrieve(url, tmp)
    f = TTFont(tmp); f.flavor = None; f.save(path); os.remove(tmp)
    print("generated", out, os.path.getsize(path))
