#!/usr/bin/env python3
"""从后台市场图标 vibelab-assets/icon.png 同源再生 launcher 全密度图标（v2 配方）。

v2 改动（相对 0.20.0）：
- 资源整套改名 `ic_launcher_hanoi`，新资源 ID + 显式 roundIcon，降低启动器旧缓存命中。
- legacy `ic_launcher_hanoi.png`：源图全幅纯等比缩小（源 1024x1024，不放大）。
- adaptive foreground：源图全幅 cover 满 108dp 画布（不再缩到 0.66 安全区）。
- adaptive background：纯白 (255,255,255)。
- 另在仓库外 `_optimize/demo1/rejection-r2/fix-v2-sims/` 生成圆形/方形蒙版模拟与并排对比图，供视觉复核。

用法：在工程根目录执行 `python3 scripts/make_launcher_icon.py`。脚本幂等，可重复运行。
"""
import os
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "vibelab-assets", "icon.png")
RES = os.path.join(ROOT, "app", "src", "main", "res")
SIM_DIR = os.path.join(os.path.dirname(ROOT), "_optimize", "demo1", "rejection-r2", "fix-v2-sims")

RES_NAME = "ic_launcher_hanoi"
ROUND_NAME = "ic_launcher_hanoi_round"
BG_RGB = (255, 255, 255)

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


def cover(im: Image.Image, w: int, h: int) -> Image.Image:
    """等比 cover 到 w×h（源为方形，纯缩小不放大）。"""
    s = max(w / im.size[0], h / im.size[1])
    nw, nh = round(im.size[0] * s), round(im.size[1] * s)
    im = im.resize((nw, nh), Image.LANCZOS)
    l = (nw - w) // 2
    t = (nh - h) // 2
    return im.crop((l, t, l + w, t + h))


def circle_mask(im: Image.Image) -> Image.Image:
    """把方形图裁成圆形蒙版（模拟圆形启动器遮罩）。"""
    size = im.size[0]
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).ellipse((0, 0, size, size), fill=255)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    out.paste(im.convert("RGBA"), (0, 0), mask)
    return out


def write_sims(src: Image.Image) -> None:
    os.makedirs(SIM_DIR, exist_ok=True)
    sim = 432
    legacy = cover(src, sim, sim)
    legacy.save(os.path.join(SIM_DIR, "sim-v2-legacy-square.png"), "PNG")
    circle_mask(legacy).save(os.path.join(SIM_DIR, "sim-v2-adaptive-circle.png"), "PNG")

    # 并排对比：后台源 icon | 新圆形蒙版 | 新方形 legacy
    pad = 24
    row = Image.new("RGBA", (sim * 3 + pad * 4, sim + pad * 2), (235, 235, 235, 255))
    backend = cover(src, sim, sim)
    circle = circle_mask(legacy)
    for i, img in enumerate([backend, circle, legacy]):
        row.paste(img, (pad + i * (sim + pad), pad), img if img.mode == "RGBA" else None)
    row.save(os.path.join(SIM_DIR, "compare-row.png"), "PNG")
    print("sims ->", os.path.relpath(SIM_DIR, ROOT))


def main() -> None:
    src = Image.open(SRC).convert("RGB")

    for density, px in LEGACY_PX.items():
        dpi_dir = os.path.join(RES, f"mipmap-{density}")
        os.makedirs(dpi_dir, exist_ok=True)

        # legacy 方形图标（全幅纯缩小）
        cover(src, px, px).save(os.path.join(dpi_dir, f"{RES_NAME}.png"), "PNG")
        # roundIcon 专属圆形 fallback（API<26 备用；minSdk 35 真机走 adaptive xml）
        circle_mask(cover(src, px, px)).save(
            os.path.join(dpi_dir, f"{ROUND_NAME}.png"), "PNG")

        # adaptive 画布
        canvas = round(ADAPT_DP * ADAPT_MUL[density])
        Image.new("RGBA", (canvas, canvas), BG_RGB + (255,)).save(
            os.path.join(dpi_dir, f"{RES_NAME}_background.png"), "PNG")
        # foreground 全幅 cover 满画布
        cover(src, canvas, canvas).save(
            os.path.join(dpi_dir, f"{RES_NAME}_foreground.png"), "PNG")

        print(f"{density}: legacy {px}px, adapt {canvas}px, bg {BG_RGB}")

    anydpi = os.path.join(RES, "mipmap-anydpi-v26")
    os.makedirs(anydpi, exist_ok=True)
    xml = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        f'    <background android:drawable="@mipmap/{RES_NAME}_background"/>\n'
        f'    <foreground android:drawable="@mipmap/{RES_NAME}_foreground"/>\n'
        '</adaptive-icon>\n'
    )
    with open(os.path.join(anydpi, f"{RES_NAME}.xml"), "w", encoding="utf-8") as f:
        f.write(xml)

    write_sims(src)
    print("adaptive icon ->", os.path.relpath(anydpi, ROOT))
    print("background color:", BG_RGB)


if __name__ == "__main__":
    main()
