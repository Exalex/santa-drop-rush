#!/usr/bin/env python3
"""
Layered Spatial App Icon Generator (1024x1024 RGBA PNGs)
Project: Santa Drop Rush MR (《圣诞老人空投大作战 MR》)
License: CC0 1.0 Universal

Generates:
  - assets-src/icons/icon_bg.png               (1024x1024 opaque midnight-aurora & radial holiday burst)
  - assets-src/icons/icon_fg.png               (1024x1024 transparent emblem: radiant golden-red airdrop gift box,
                                                ribbon parachute wings, orbiting sleigh silhouette & fever stars)
  - assets-src/icons/icon_preview_composite.png (1024x1024 alpha-composited preview & Vibe Lab icon)

Also installs PICO OS 6 layered icon & SDF resources into `app/app/src/main/res/`:
  - drawable/icon_3d_layer_0.png  (bg)
  - drawable/icon_3d_layer_1.png  (fg)
  - drawable/icon_3d_sdf_0.png    (full-canvas SDF mask)
  - drawable/icon_3d_sdf_1.png    (foreground alpha SDF mask)
  - drawable/ic_launcher_foreground.png
  - mipmap-xxxhdpi/ic_spatial_launcher.png
"""

from __future__ import annotations

import math
import os
from typing import List, Tuple

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

SIZE = 1024
SS = 2
W = SIZE * SS
H = SIZE * SS


def star_pts(cx: float, cy: float, r_out: float, r_in: float, pts: int = 5, rot_deg: float = -90.0) -> List[Tuple[float, float]]:
    out = []
    base = math.radians(rot_deg)
    for i in range(pts * 2):
        a = base + math.pi * i / pts
        r = r_out if i % 2 == 0 else r_in
        out.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    return out


def build_icon_bg() -> Image.Image:
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    nx = xx / W
    ny = yy / H

    # Deep festive twilight midnight indigo -> rich crimson-plum lower horizon
    r = 12.0 + 52.0 * (ny ** 1.55)
    g = 16.0 + 34.0 * (ny ** 1.10)
    b = 52.0 + 48.0 * (1.0 - ny * 0.45)

    # Radial holiday spotlight behind center emblem
    dx = nx - 0.50
    dy = ny - 0.50
    dist = np.sqrt(dx * dx + dy * dy)
    ang = np.arctan2(dy, dx)

    spotlight = np.exp(-(dist ** 2) / (2.0 * 0.36 ** 2))
    r += 48.0 * spotlight
    g += 70.0 * spotlight
    b += 85.0 * spotlight

    # Festive arcade starburst rays radiating softly from center
    rays = (0.5 + 0.5 * np.cos(ang * 14.0)) ** 3.0
    ray_mask = np.exp(-((dist - 0.34) ** 2) / (2.0 * 0.28 ** 2)) * rays
    r += 46.0 * ray_mask
    g += 86.0 * ray_mask
    b += 74.0 * ray_mask

    # Upper Aurora Borealis emerald-cyan arc (mirrors overhead Aurora Portal)
    arc_y = 0.24 + 0.08 * np.sin(nx * math.pi * 2.1 + 0.4)
    aurora = np.exp(-((ny - arc_y) ** 2) / (2.0 * 0.075 ** 2)) * (0.4 + 0.6 * np.sin(nx * math.pi))
    r += 22.0 * aurora
    g += 192.0 * aurora
    b += 168.0 * aurora

    # Warm golden rim glow near bottom
    warm = np.exp(-((ny - 0.90) ** 2) / (2.0 * 0.14 ** 2)) * np.exp(-((nx - 0.5) ** 2) / (2.0 * 0.38 ** 2))
    r += 95.0 * warm
    g += 55.0 * warm
    b += 18.0 * warm

    rgba = np.zeros((H, W, 4), dtype=np.uint8)
    rgba[..., 0] = np.clip(r, 0, 255).astype(np.uint8)
    rgba[..., 1] = np.clip(g, 0, 255).astype(np.uint8)
    rgba[..., 2] = np.clip(b, 0, 255).astype(np.uint8)
    rgba[..., 3] = 255
    img = Image.fromarray(rgba, mode="RGBA")

    # Starlight sparkles & falling snow bokeh
    rng = np.random.default_rng(20251225)
    spark = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sd = ImageDraw.Draw(spark)
    for _ in range(95):
        sx = float(rng.uniform(0.05, 0.95) * W)
        sy = float(rng.uniform(0.05, 0.95) * H)
        sr = float(rng.uniform(3.0, 9.0))
        a = int(rng.integers(110, 245))
        col = (255, 244, 198, a) if rng.random() < 0.45 else (215, 248, 255, a)
        sd.ellipse((sx - sr, sy - sr, sx + sr, sy + sr), fill=col)

    bokeh = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    bd = ImageDraw.Draw(bokeh)
    for _ in range(22):
        bx = float(rng.uniform(0.06, 0.94) * W)
        by = float(rng.uniform(0.06, 0.94) * H)
        br = float(rng.uniform(18.0, 46.0))
        bd.ellipse((bx - br, by - br, bx + br, by + br), fill=(190, 246, 255, int(rng.integers(24, 58))))
    bokeh = bokeh.filter(ImageFilter.GaussianBlur(radius=12))

    img = Image.alpha_composite(img, bokeh)
    img = Image.alpha_composite(img, spark)
    return img.resize((SIZE, SIZE), Image.Resampling.LANCZOS)


def build_icon_fg() -> Image.Image:
    canvas = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    cx, cy = W * 0.5, H * 0.5

    # 1. Glowing Aurora Portal Ring halo behind the falling gift
    halo = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    hd = ImageDraw.Draw(halo)
    hd.ellipse((cx - 580, cy - 680, cx + 580, cy - 300), outline=(54, 245, 218, 210), width=42)
    hd.ellipse((cx - 535, cy - 655, cx + 535, cy - 325), outline=(255, 214, 92, 235), width=20)
    halo_glow = halo.filter(ImageFilter.GaussianBlur(radius=22))
    canvas = Image.alpha_composite(canvas, halo_glow)
    canvas = Image.alpha_composite(canvas, halo)

    # 2. Motion speed lines + golden star trail dropping from portal
    trails = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    td = ImageDraw.Draw(trails)
    for ox, length, alpha in [(-240, 290, 180), (-110, 340, 220), (110, 340, 220), (240, 290, 180)]:
        td.rounded_rectangle(
            (cx + ox - 10, cy - 500, cx + ox + 10, cy - 500 + length),
            radius=10,
            fill=(255, 232, 130, alpha),
        )
    canvas = Image.alpha_composite(canvas, trails)

    # 3. Festive striped parachute canopy carrying the hero gift box
    chute = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    cd = ImageDraw.Draw(chute)
    # Parachute cords connecting canopy to gift box
    cord_col = (255, 232, 156, 235)
    for sx in (-360, -180, 180, 360):
        cd.line([(cx + sx, cy - 230), (cx + sx * 0.36, cy + 75)], fill=cord_col, width=14)
    # Canopy dome panels (crimson + snow-white + emerald)
    dome_box = (cx - 430, cy - 540, cx + 430, cy + 40)
    cd.pieslice(dome_box, start=180, end=360, fill=(224, 34, 48, 255), outline=(255, 224, 118, 255), width=14)
    cd.pieslice((cx - 285, cy - 538, cx + 285, cy + 36), start=180, end=360, fill=(248, 250, 255, 255))
    cd.pieslice((cx - 135, cy - 536, cx + 135, cy + 34), start=180, end=360, fill=(224, 34, 48, 255))
    # Gold scalloped hem trim along canopy bottom
    cd.rounded_rectangle((cx - 438, cy - 266, cx + 438, cy - 224), radius=20, fill=(252, 204, 68, 255), outline=(255, 245, 192, 255), width=6)
    canvas = Image.alpha_composite(canvas, chute)

    # 4. Hero 3D-shaded Crimson & Gold Gift Box with chunky lid + lush golden bow
    gift = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    gd = ImageDraw.Draw(gift)
    # Soft drop shadow
    shadow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    shd = ImageDraw.Draw(shadow)
    shd.rounded_rectangle((cx - 320, cy + 70, cx + 320, cy + 680), radius=64, fill=(10, 6, 24, 155))
    shadow = shadow.filter(ImageFilter.GaussianBlur(radius=28))
    canvas = Image.alpha_composite(canvas, shadow)

    # Gift body
    bx0, by0, bx1, by1 = cx - 285, cy + 125, cx + 285, cy + 640
    gd.rounded_rectangle((bx0, by0, bx1, by1), radius=48, fill=(214, 26, 40, 255), outline=(255, 218, 102, 255), width=12)
    # Right-side subtle 3D shadow facet
    gd.rounded_rectangle((cx + 75, by0 + 8, bx1 - 8, by1 - 8), radius=36, fill=(170, 16, 30, 150))
    # Gloss highlight on left edge
    gd.rounded_rectangle((bx0 + 26, by0 + 28, bx0 + 78, by1 - 36), radius=22, fill=(255, 130, 138, 110))

    # Overhanging festive lid
    lx0, ly0, lx1, ly1 = cx - 326, cy + 10, cx + 326, cy + 178
    gd.rounded_rectangle((lx0, ly0, lx1, ly1), radius=42, fill=(238, 34, 48, 255), outline=(255, 224, 116, 255), width=12)
    gd.rounded_rectangle((lx0 + 24, ly0 + 18, lx1 - 24, ly0 + 56), radius=18, fill=(255, 148, 152, 95))

    # Radiant metallic-gold cross ribbons
    gd.rectangle((cx - 64, ly0 + 8, cx + 64, by1 - 8), fill=(252, 200, 56, 255))
    gd.rectangle((cx - 34, ly0 + 10, cx + 10, by1 - 10), fill=(255, 238, 150, 185))
    gd.rectangle((bx0 + 8, cy + 335, bx1 - 8, cy + 435), fill=(252, 200, 56, 255))
    gd.rectangle((bx0 + 12, cy + 350, bx1 - 12, cy + 382), fill=(255, 238, 150, 175))

    # Lush 2-wing sculpted bow on top of lid
    gd.ellipse((cx - 255, ly0 - 155, cx - 12, ly0 + 42), fill=(252, 198, 52, 255), outline=(255, 242, 175, 255), width=12)
    gd.ellipse((cx + 12, ly0 - 155, cx + 255, ly0 + 42), fill=(252, 198, 52, 255), outline=(255, 242, 175, 255), width=12)
    gd.ellipse((cx - 190, ly0 - 105, cx - 55, ly0 - 10), fill=(194, 128, 18, 185))
    gd.ellipse((cx + 55, ly0 - 105, cx + 190, ly0 - 10), fill=(194, 128, 18, 185))
    # Center bow knot jewel
    gd.rounded_rectangle((cx - 72, ly0 - 82, cx + 72, ly0 + 36), radius=34, fill=(255, 224, 96, 255), outline=(255, 250, 210, 255), width=10)

    canvas = Image.alpha_composite(canvas, gift)

    # 5. Gleaming Fever Star bursts flanking the gift box
    stars = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    std = ImageDraw.Draw(stars)
    for sx, sy, ro, ri, col in [
        (cx - 430, cy + 160, 88, 36, (255, 228, 92, 255)),
        (cx + 445, cy + 120, 76, 31, (90, 252, 228, 255)),
        (cx + 400, cy + 495, 58, 24, (255, 236, 130, 255)),
        (cx - 395, cy + 520, 52, 21, (255, 166, 210, 245)),
    ]:
        std.polygon(star_pts(sx, sy, ro, ri, 5), fill=col, outline=(255, 255, 240, 255))
    stars_glow = stars.filter(ImageFilter.GaussianBlur(radius=14))
    canvas = Image.alpha_composite(canvas, stars_glow)
    canvas = Image.alpha_composite(canvas, stars)

    return canvas.resize((SIZE, SIZE), Image.Resampling.LANCZOS)


def make_sdf_mask(img: Image.Image) -> Image.Image:
    """Generates a clean grayscale SDF-like alpha mask for PICO OS 6 icon.sdf.list."""
    alpha = img.split()[3]
    # Softly blurred alpha for smooth edge SDF interpolation
    soft = alpha.filter(ImageFilter.GaussianBlur(radius=6))
    return soft.convert("RGBA")


def main() -> None:
    here = os.path.dirname(os.path.abspath(__file__))
    project_root = os.path.dirname(here)
    icons_dir = os.path.join(here, "icons")
    res_drawable = os.path.join(project_root, "app", "app", "src", "main", "res", "drawable")
    res_mipmap = os.path.join(project_root, "app", "app", "src", "main", "res", "mipmap-xxxhdpi")
    os.makedirs(icons_dir, exist_ok=True)
    os.makedirs(res_drawable, exist_ok=True)
    os.makedirs(res_mipmap, exist_ok=True)

    bg = build_icon_bg()
    fg = build_icon_fg()
    comp = Image.alpha_composite(bg, fg)

    bg_path = os.path.join(icons_dir, "icon_bg.png")
    fg_path = os.path.join(icons_dir, "icon_fg.png")
    comp_path = os.path.join(icons_dir, "icon_preview_composite.png")

    bg.save(bg_path, "PNG", optimize=True)
    fg.save(fg_path, "PNG", optimize=True)
    comp.save(comp_path, "PNG", optimize=True)

    # Install into Android res/ for PICO OS 6 3D layered launcher icon
    bg.save(os.path.join(res_drawable, "icon_3d_layer_0.png"), "PNG", optimize=True)
    fg.save(os.path.join(res_drawable, "icon_3d_layer_1.png"), "PNG", optimize=True)
    make_sdf_mask(bg).save(os.path.join(res_drawable, "icon_3d_sdf_0.png"), "PNG", optimize=True)
    make_sdf_mask(fg).save(os.path.join(res_drawable, "icon_3d_sdf_1.png"), "PNG", optimize=True)
    fg.resize((512, 512), Image.Resampling.LANCZOS).save(os.path.join(res_drawable, "ic_launcher_foreground.png"), "PNG", optimize=True)
    comp.resize((512, 512), Image.Resampling.LANCZOS).save(os.path.join(res_mipmap, "ic_spatial_launcher.png"), "PNG", optimize=True)

    for p in (bg_path, fg_path, comp_path):
        im = Image.open(p)
        print(f"{os.path.basename(p):<30} {im.size[0]}x{im.size[1]} {im.mode:<5} {os.path.getsize(p):>8} B")
    print("OK: Spatial 1024x1024 icons generated and installed into Android res/.")


if __name__ == "__main__":
    main()
