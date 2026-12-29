import base64
import os
import re
import shutil
import urllib.request
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))

# 1. First unpack native TTF fonts from fonts.b64 into res/font (100% offline-safe!)
def install_native_fonts():
    src = os.path.join(HERE, "fonts.b64")
    dst = os.path.join(HERE, "app/src/main/res/font")
    os.makedirs(dst, exist_ok=True)
    if not os.path.exists(src):
        print("fonts.b64 missing")
        return
    name, buf = None, []

    def flush():
        if name and buf:
            out_path = os.path.join(dst, name)
            with open(out_path, "wb") as out_f:
                out_f.write(base64.b64decode("".join(buf)))
            print("Installed native font:", name)

    with open(src, "r", encoding="utf-8") as f:
        for raw_line in f:
            line = raw_line.strip()
            if line.startswith("=== "):
                flush()
                name, buf = line[4:], []
            elif line:
                buf.append(line)
    flush()

install_native_fonts()

# 2. Remove any legacy WebView .woff2 fonts from assets/www/fonts so APK stays ultra-slim
legacy_woff_dir = os.path.join(HERE, "app/src/main/assets/www/fonts")
if os.path.exists(legacy_woff_dir):
    shutil.rmtree(legacy_woff_dir, ignore_errors=True)
    print("Removed unused WebView WOFF2 directory:", legacy_woff_dir)

# Sync root holidays.json & daily_fal.json into app/src/main/assets/www/ so single source of truth is bundled
assets_www = os.path.join(HERE, "app/src/main/assets/www")
os.makedirs(assets_www, exist_ok=True)
for json_name in ("holidays.json", "daily_fal.json"):
    root_json = os.path.join(HERE, json_name)
    if os.path.exists(root_json):
        shutil.copy2(root_json, os.path.join(assets_www, json_name))

# 3. Generate razor-sharp WebP dynamic day launcher icons
manifest_path = os.path.join(HERE, "app/src/main/AndroidManifest.xml")
with open(manifest_path, "r", encoding="utf-8") as f:
    manifest_xml = f.read()

mipmap_refs = sorted(set(re.findall(r"@mipmap/([a-zA-Z0-9_]+)", manifest_xml)))
res_light_dir = os.path.join(HERE, "app/src/main/res/mipmap-xxhdpi")
res_night_dir = os.path.join(HERE, "app/src/main/res/mipmap-night-xxhdpi")
os.makedirs(res_light_dir, exist_ok=True)
os.makedirs(res_night_dir, exist_ok=True)

valid_files = {f"{ref}.webp" for ref in mipmap_refs}
for d_path in (res_light_dir, res_night_dir):
    for fn in os.listdir(d_path):
        if fn.endswith(".webp") and fn not in valid_files:
            try:
                os.remove(os.path.join(d_path, fn))
            except OSError:
                pass

def to_fa_digits(n):
    return str(n).translate(str.maketrans("0123456789", "۰۱۲۳۴۵۶۷۸۹"))

def _test_pillow_font(path):
    try:
        ImageFont.truetype(path, 48)
        return True
    except Exception:
        return False

def ensure_icon_font():
    local_ttf = os.path.join(HERE, "IRANSans-Regular-Icon.ttf")
    if os.path.exists(local_ttf) and os.path.getsize(local_ttf) > 10000 and _test_pillow_font(local_ttf):
        return local_ttf

    for url in (
        "https://raw.githubusercontent.com/mhmmdq/IRANSans-Font/master/IRANSansWeb(FaNum).ttf",
        "https://raw.githubusercontent.com/rastikerdar/vazirmatn/master/fonts/ttf/Vazirmatn-Regular.ttf",
    ):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "SmartCal-Native-IconGen/2.0"})
            with urllib.request.urlopen(req, timeout=8) as resp:
                data = resp.read()
            if len(data) > 10000:
                with open(local_ttf, "wb") as out_f:
                    out_f.write(data)
                if _test_pillow_font(local_ttf):
                    return local_ttf
        except Exception:
            continue
    return None

font_candidates = [
    ensure_icon_font(),
    os.path.join(HERE, "app/src/main/res/font/vazirmatn_regular.ttf"),
    os.path.join(HERE, "app/src/main/res/font/shabnam_regular.ttf"),
    "/usr/share/fonts/truetype/noto/NotoSansArabic-Regular.ttf",
    "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
]
f_reg = next((p for p in font_candidates if p and os.path.exists(p) and _test_pillow_font(p)), None)
print(f"Using icon font: {f_reg}")

SCALE = 2
font_num_1d = ImageFont.truetype(f_reg, 126 * SCALE)
font_num_2d = ImageFont.truetype(f_reg, 108 * SCALE)

def make_day_icon(day_str, out_path, dark_mode=False, is_rtl=True):
    S = 192 * SCALE
    bg_col = (15, 23, 42, 255) if dark_mode else (255, 255, 255, 255)
    num_col = (248, 250, 252, 255) if dark_mode else (15, 23, 42, 255)

    img = Image.new("RGBA", (S, S), bg_col)
    draw = ImageDraw.Draw(img)

    kw = {"direction": "rtl", "language": "fa"} if is_rtl else {}
    f_num = font_num_2d if len(day_str) >= 2 else font_num_1d
    try:
        nb = draw.textbbox((0, 0), day_str, font=f_num, **kw)
    except Exception:
        kw = {}
        nb = draw.textbbox((0, 0), day_str, font=f_num)
    nx = (S - (nb[2] - nb[0])) / 2 - nb[0]
    ny = (S - (nb[3] - nb[1])) / 2 - nb[1]
    draw.text((nx, ny), day_str, font=f_num, fill=num_col, **kw)

    final_img = img.resize((144, 144), Image.Resampling.LANCZOS)
    final_img.save(out_path, format="WEBP", quality=88, method=6)

def make_timeless_launcher_icon(out_path):
    S = 192
    img = Image.new("RGBA", (S, S), (31, 43, 59, 255))
    draw = ImageDraw.Draw(img)
    white = (255, 255, 255, 255)
    coral = (248, 113, 113, 255)
    blue = (96, 165, 250, 255)

    draw.rounded_rectangle([34, 46, 158, 158], radius=16, outline=white, width=9)
    draw.line([(34, 74), (158, 74)], fill=white, width=8)
    draw.rounded_rectangle([60, 28, 70, 56], radius=5, fill=white)
    draw.rounded_rectangle([122, 28, 132, 56], radius=5, fill=white)
    draw.rounded_rectangle([62, 92, 102, 132], radius=7, outline=coral, width=9)
    draw.rounded_rectangle([90, 104, 130, 144], radius=7, outline=blue, width=9)
    draw.line([(90, 92), (102, 92)], fill=coral, width=9)
    draw.line([(102, 92), (102, 118)], fill=coral, width=9)

    img.resize((144, 144), Image.Resampling.LANCZOS).save(out_path, format="WEBP", quality=90, method=6)

for ref in mipmap_refs:
    light_p = os.path.join(res_light_dir, f"{ref}.webp")
    night_p = os.path.join(res_night_dir, f"{ref}.webp")
    m_fa_day = re.match(r"^ic_d(\d\d)$", ref)
    m_en_day = re.match(r"^ic_gd(\d\d)$", ref)

    if m_fa_day:
        d_idx = int(m_fa_day.group(1))
        make_day_icon(to_fa_digits(d_idx), light_p, dark_mode=False, is_rtl=True)
        make_day_icon(to_fa_digits(d_idx), night_p, dark_mode=True, is_rtl=True)
    elif m_en_day:
        d_idx = int(m_en_day.group(1))
        make_day_icon(str(d_idx), light_p, dark_mode=False, is_rtl=False)
        make_day_icon(str(d_idx), night_p, dark_mode=True, is_rtl=False)
    else:
        make_timeless_launcher_icon(light_p)
        make_timeless_launcher_icon(night_p)

print(f"Generated {len(mipmap_refs) * 2} slim WebP launcher icons.")
