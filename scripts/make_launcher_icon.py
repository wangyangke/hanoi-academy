#!/usr/bin/env python3
"""从后台市场图标 vibelab-assets/icon.png 同源再生 launcher 全密度图标。

- legacy `ic_launcher.png`：源图纯等比缩小（源 1024x1024，不放大）。
- adaptive `ic_launcher_foreground.png`：主体缩到 108dp 安全区(0.66)居中，四周透明。
- adaptive `ic_launcher_background.png`：采样源图四角奶油底色，纯色填充。
- `mipmap-anydpi-v26/ic_launcher.xml`：adaptive-icon 前后景引用。

用法：在工程根目录执行 `python3 scripts/make_launcher_icon.py`。
"""
import os
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "vibelab-assets", "icon.png")
RES = os.path.join(ROOT, "app", "src", "main", "res")

# legacy 方形图标边长（px），按 Android 启动器图标密度规范
LEGACY_PX = {
    "mdpi": 48,
    "hdpi": 72,
    "xhdpi": 96,
    "xxhdpi": 144,
    "xxxhdpi": 192,
}
# adaptive 画布 108dp，按密度倍数换算 px
ADAPT_MUL = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
ADAPT_DP = 108
# 前景安全区占画布比例（Android adaptive 可见中心约 72/108）
FG_SAFE = 0.66


def cover(im: Image.Image, w: int, h: int) -> Image.Image:
    """等比 cover 到 w×h（源为方形，纯缩小不放大）。"""
    s = max(w / im.size[0], h / im.size[1])
    nw, nh = round(im.size[0] * s), round(im.size[1] * s)
    im = im.resize((nw, nh), Image.LANCZOS)
    l = (nw - w) // 2
    t = (nh - h) // 2
    return im.crop((l, t, l + w, t + h))


def corner_bg(im: Image.Image) -> tuple:
    """四角奶油底色均值（RGB）。"""
    w, h = im.size
    box = 60
    pts = [
        im.crop((0, 0, box, box)).resize((1, 1)).getpixel((0, 0)),
        im.crop((w - box, 0, w, box)).resize((1, 1)).getpixel((0, 0)),
        im.crop((0, h - box, box, h)).resize((1, 1)).getpixel((0, 0)),
        im.crop((w - box, h - box, w, h)).resize((1, 1)).getpixel((0, 0)),
    ]
    return tuple(round(sum(p[i] for p in pts) / len(pts)) for i in range(3))


def main() -> None:
    src = Image.open(SRC).convert("RGB")
    bg_rgb = corner_bg(src)

    for density, px in LEGACY_PX.items():
        dpi_dir = os.path.join(RES, f"mipmap-{density}")
        os.makedirs(dpi_dir, exist_ok=True)

        # legacy 方形图标
        cover(src, px, px).save(os.path.join(dpi_dir, "ic_launcher.png"), "PNG")

        # adaptive 画布
        canvas = round(ADAPT_DP * ADAPT_MUL[density])
        bg = Image.new("RGBA", (canvas, canvas), bg_rgb + (255,))
        bg.save(os.path.join(dpi_dir, "ic_launcher_background.png"), "PNG")

        fg = Image.new("RGBA", (canvas, canvas), (0, 0, 0, 0))
        inner = round(canvas * FG_SAFE)
        fg_img = cover(src, inner, inner)
        off = (canvas - inner) // 2
        fg.paste(fg_img, (off, off))
        fg.save(os.path.join(dpi_dir, "ic_launcher_foreground.png"), "PNG")

        print(f"{density}: legacy {px}px, adapt {canvas}px, bg {bg_rgb}")

    anydpi = os.path.join(RES, "mipmap-anydpi-v26")
    os.makedirs(anydpi, exist_ok=True)
    xml = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        '    <background android:drawable="@mipmap/ic_launcher_background"/>\n'
        '    <foreground android:drawable="@mipmap/ic_launcher_foreground"/>\n'
        '</adaptive-icon>\n'
    )
    with open(os.path.join(anydpi, "ic_launcher.xml"), "w", encoding="utf-8") as f:
        f.write(xml)

    print("adaptive icon ->", os.path.relpath(anydpi, ROOT))
    print("background color:", bg_rgb)


if __name__ == "__main__":
    main()
