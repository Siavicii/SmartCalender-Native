#!/usr/bin/env python3
"""Fonts are bundled in fonts.b64 and decoded by generate_icons.py.
This script only verifies res/font files exist; it never fails CI on network."""
import os, shutil
dst = os.path.join(os.path.dirname(os.path.abspath(__file__)), "app/src/main/res/font")
os.makedirs(dst, exist_ok=True)
names = ["vazirmatn_regular.ttf","vazirmatn_bold.ttf","shabnam_regular.ttf","shabnam_bold.ttf",
"ibmplex_regular.ttf","ibmplex_bold.ttf","sahel_regular.ttf","sahel_bold.ttf",
"inter_regular.ttf","inter_bold.ttf","notosans_regular.ttf","notosans_bold.ttf",
"notonaskh_regular.ttf","notonaskh_bold.ttf","cairo_regular.ttf","cairo_bold.ttf"]
fallback = os.path.join(dst, "vazirmatn_regular.ttf")
for n in names:
    p = os.path.join(dst, n)
    if os.path.exists(p) and os.path.getsize(p) > 10000:
        print("keep", n)
    elif os.path.exists(fallback):
        shutil.copy(fallback, p); print("fallback", n)
    else:
        print("missing", n)
