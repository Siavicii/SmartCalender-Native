#!/usr/bin/env python3
"""Download Vazirmatn/Shabnam woff2 (same fonts as web version) and convert to TTF for res/font."""
import os, urllib.request
from fontTools.ttLib import TTFont
FILES = {
    "vazirmatn_regular.ttf": "https://cdn.jsdelivr.net/npm/@fontsource/vazirmatn@5/files/vazirmatn-arabic-400-normal.woff2",
    "vazirmatn_bold.ttf": "https://cdn.jsdelivr.net/npm/@fontsource/vazirmatn@5/files/vazirmatn-arabic-700-normal.woff2",
    "shabnam_regular.ttf": "https://cdn.jsdelivr.net/gh/rastikerdar/shabnam-font@v5.0.1/dist/Shabnam.woff2",
    "shabnam_bold.ttf": "https://cdn.jsdelivr.net/gh/rastikerdar/shabnam-font@v5.0.1/dist/Shabnam-Bold.woff2",
    "ibmplex_regular.ttf": "https://cdn.jsdelivr.net/npm/@fontsource/ibm-plex-sans-arabic@5/files/ibm-plex-sans-arabic-arabic-400-normal.woff2",
    "ibmplex_bold.ttf": "https://cdn.jsdelivr.net/npm/@fontsource/ibm-plex-sans-arabic@5/files/ibm-plex-sans-arabic-arabic-700-normal.woff2",
    "sahel_regular.ttf": "https://cdn.jsdelivr.net/gh/rastikerdar/sahel-font@v3.4.0/dist/Sahel.woff2",
    "sahel_bold.ttf": "https://cdn.jsdelivr.net/gh/rastikerdar/sahel-font@v3.4.0/dist/Sahel-Bold.woff2",
    "inter_regular.ttf": "https://cdn.jsdelivr.net/npm/@fontsource/inter@5/files/inter-latin-400-normal.woff2",
    "inter_bold.ttf": "https://cdn.jsdelivr.net/npm/@fontsource/inter@5/files/inter-latin-700-normal.woff2",
    "notosans_regular.ttf": "https://cdn.jsdelivr.net/npm/@fontsource/noto-sans-arabic@5/files/noto-sans-arabic-arabic-400-normal.woff2",
    "notosans_bold.ttf": "https://cdn.jsdelivr.net/npm/@fontsource/noto-sans-arabic@5/files/noto-sans-arabic-arabic-700-normal.woff2",
    "notonaskh_regular.ttf": "https://cdn.jsdelivr.net/npm/@fontsource/noto-naskh-arabic@5/files/noto-naskh-arabic-arabic-400-normal.woff2",
    "notonaskh_bold.ttf": "https://cdn.jsdelivr.net/npm/@fontsource/noto-naskh-arabic@5/files/noto-naskh-arabic-arabic-700-normal.woff2",
    "cairo_regular.ttf": "https://cdn.jsdelivr.net/npm/@fontsource/cairo@5/files/cairo-arabic-400-normal.woff2",
    "cairo_bold.ttf": "https://cdn.jsdelivr.net/npm/@fontsource/cairo@5/files/cairo-arabic-700-normal.woff2",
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
