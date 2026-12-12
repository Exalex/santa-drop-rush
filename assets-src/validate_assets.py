#!/usr/bin/env python3
"""
V3 Asset Validation Suite for Santa Drop Rush MR (《圣诞老人空投大作战 MR》)
Verifies:
  1. All 9 V3 high-poly PBR .glb models exist in both assets-src/models and Android
     assets/models, carry valid glTF 2.0 headers, POSITION+NORMAL+TEXCOORD_0+TANGENT,
     embedded PNG textures, and clean finite bounds.
  2. Radiance HDR studio envmap (envmaps/holiday_studio.hdr) exists & is valid float32 HDR.
  3. All 9 .wav files exist in both assets-src/audio and Android assets/audio (48kHz 16-bit PCM).
  4. All icons + 1920x1080 V3 docs/showcase_preview.png exist and are valid PNGs.
"""

from __future__ import annotations

import json
import os
import struct
import sys
import wave
from typing import Tuple

import cv2
import numpy as np
from PIL import Image

REQUIRED_GLBS = [
    "aurora_portal.glb",
    "santa_sleigh.glb",
    "gift_box_red.glb",
    "gift_box_gold.glb",
    "gift_lid_burst.glb",
    "candy_cane.glb",
    "bomb_snow_imp.glb",
    "trophy_crown.glb",
    "floor_ring.glb",
]

REQUIRED_AUDIO = {
    "bgm_rush.wav": 2,
    "sfx_catch_1.wav": 1,
    "sfx_catch_2.wav": 1,
    "sfx_catch_3.wav": 1,
    "sfx_gold_gift.wav": 1,
    "sfx_bomb_hit.wav": 1,
    "sfx_fever_start.wav": 1,
    "sfx_round_end.wav": 1,
    "sfx_ui_click.wav": 1,
}


def validate_glb(path: str) -> Tuple[int, int, int]:
    if not os.path.isfile(path):
        raise FileNotFoundError(f"Missing GLB: {path}")
    with open(path, "rb") as fp:
        data = fp.read()
    if len(data) < 28:
        raise ValueError(f"GLB too small: {path}")
    magic, version, total_len = struct.unpack_from("<4sII", data, 0)
    if magic != b"glTF" or version != 2 or total_len != len(data):
        raise ValueError(f"Invalid GLB header in {path}")

    j_len, j_type = struct.unpack_from("<II", data, 12)
    if j_type != 0x4E4F534A:
        raise ValueError(f"Missing JSON chunk in {path}")
    gltf = json.loads(data[20 : 20 + j_len].decode("utf-8"))
    b_off = 20 + j_len
    b_len, b_type = struct.unpack_from("<II", data, b_off)
    if b_type != 0x004E4942 or b_off + 8 + b_len != len(data):
        raise ValueError(f"Invalid BIN chunk in {path}")
    bin_data = data[b_off + 8 : b_off + 8 + b_len]

    images = gltf.get("images", [])
    if len(images) < 1:
        raise ValueError(f"Expected embedded PBR textures in {path}")
    for img in images:
        bv = gltf["bufferViews"][img["bufferView"]]
        if "target" in bv:
            raise ValueError(f"glTF spec forbids bufferView.target on image in {path}")
        off = bv.get("byteOffset", 0)
        if bin_data[off : off + 8] != b"\x89PNG\r\n\x1a\n":
            raise ValueError(f"Corrupt PNG header in {path}")

    if "KHR_materials_transmission" in gltf.get("extensionsUsed", []):
        raise ValueError(f"Unsupported KHR_materials_transmission in {path}")

    accessors = gltf.get("accessors", [])
    tris = 0
    for mesh in gltf.get("meshes", []):
        for prim in mesh.get("primitives", []):
            attrs = prim["attributes"]
            for req in ("POSITION", "NORMAL", "TEXCOORD_0", "TANGENT"):
                if req not in attrs:
                    raise ValueError(f"Missing {req} in {path}")
            tris += accessors[prim["indices"]]["count"] // 3
            p_acc = accessors[attrs["POSITION"]]
            if not (bool(np.all(np.isfinite(p_acc["min"]))) and bool(np.all(np.isfinite(p_acc["max"])))):
                raise ValueError(f"Non-finite bounds in {path}")
    if tris <= 100:
        raise ValueError(f"Too few triangles in {path}: {tris}")
    return tris, len(images), len(data)


def validate_hdr(path: str) -> Tuple[int, int]:
    if not os.path.isfile(path):
        raise FileNotFoundError(f"Missing HDR: {path}")
    img = cv2.imread(path, cv2.IMREAD_ANYDEPTH | cv2.IMREAD_COLOR)
    if img is None or img.dtype != np.float32:
        raise ValueError(f"Invalid float32 HDR: {path}")
    h, w = img.shape[:2]
    if w < 512 or h < 256 or float(img.max()) <= 2.0:
        raise ValueError(f"HDR dynamic range/size too small: {path}")
    return w, h


def validate_wav(path: str, expected_channels: int) -> float:
    if not os.path.isfile(path):
        raise FileNotFoundError(f"Missing WAV: {path}")
    with wave.open(path, "rb") as wf:
        ch = wf.getnchannels()
        sr = wf.getframerate()
        sw = wf.getsampwidth()
        frames = wf.getnframes()
    if ch != expected_channels or sr != 48000 or sw != 2 or frames <= 0:
        raise ValueError(f"Invalid WAV {path}: ch={ch}, sr={sr}, sw={sw}, frames={frames}")
    return frames / float(sr)


def validate_png(path: str, expected_size: tuple[int, int] | None = None, require_alpha: bool = False) -> tuple[int, int, str]:
    if not os.path.isfile(path):
        raise FileNotFoundError(f"Missing PNG: {path}")
    with Image.open(path) as im:
        im.verify()
    with Image.open(path) as im:
        if expected_size and im.size != expected_size:
            raise ValueError(f"{path}: expected {expected_size}, got {im.size}")
        if require_alpha and "A" not in im.mode:
            raise ValueError(f"{path}: expected RGBA alpha channel, got {im.mode}")
        return im.size[0], im.size[1], im.mode


def main() -> int:
    here = os.path.dirname(os.path.abspath(__file__))
    root = os.path.dirname(here)
    app_assets = os.path.join(root, "app", "app", "src", "main", "assets")
    app_res = os.path.join(root, "app", "app", "src", "main", "res")

    errors: list[str] = []
    total_tris = 0
    total_bytes = 0
    total_imgs = 0

    print("=== Validating 9 V3 PBR GLB Models ===")
    for name in REQUIRED_GLBS:
        try:
            t1, i1, b1 = validate_glb(os.path.join(here, "models", name))
            t2, i2, b2 = validate_glb(os.path.join(app_assets, "models", name))
            if t1 != t2 or b1 != b2:
                raise ValueError(f"Mirror mismatch for {name}")
            total_tris += t2
            total_bytes += b2
            total_imgs += i2
            print(f"  [PASS] {name:<22} {t2:>7,} tris | {i2:2d} maps | {b2 / (1024*1024):5.2f} MB")
        except Exception as exc:
            errors.append(str(exc))
            print(f"  [FAIL] {name}: {exc}")

    print(f"  [INFO] Total: {total_tris:,} tris | {total_imgs} embedded PNG maps | {total_bytes / (1024*1024):.2f} MB")

    try:
        w1, h1 = validate_hdr(os.path.join(here, "envmaps", "holiday_studio.hdr"))
        w2, h2 = validate_hdr(os.path.join(app_assets, "envmaps", "holiday_studio.hdr"))
        assert (w1, h1) == (w2, h2)
        print(f"  [PASS] envmaps/holiday_studio.hdr  {w2}x{h2} float32 HDR")
    except Exception as exc:
        errors.append(str(exc))
        print(f"  [FAIL] holiday_studio.hdr: {exc}")

    print("\n=== Validating 9 Spatial WAV Audio Files ===")
    for name, ch in REQUIRED_AUDIO.items():
        try:
            d1 = validate_wav(os.path.join(here, "audio", name), ch)
            d2 = validate_wav(os.path.join(app_assets, "audio", name), ch)
            if abs(d1 - d2) > 1e-3:
                raise ValueError(f"Mirror mismatch for {name}")
            print(f"  [PASS] {name:<22} {ch}ch 48kHz 16-bit  {d2:.2f}s")
        except Exception as exc:
            errors.append(str(exc))
            print(f"  [FAIL] {name}: {exc}")

    print("\n=== Validating Icons & V3 3D Showcase Preview ===")
    png_checks = [
        (os.path.join(here, "icons", "icon_bg.png"), (1024, 1024), True),
        (os.path.join(here, "icons", "icon_fg.png"), (1024, 1024), True),
        (os.path.join(here, "icons", "icon_preview_composite.png"), (1024, 1024), True),
        (os.path.join(app_res, "drawable", "icon_3d_layer_0.png"), (1024, 1024), True),
        (os.path.join(app_res, "drawable", "icon_3d_layer_1.png"), (1024, 1024), True),
        (os.path.join(app_res, "drawable", "icon_3d_sdf_0.png"), (1024, 1024), True),
        (os.path.join(app_res, "drawable", "icon_3d_sdf_1.png"), (1024, 1024), True),
        (os.path.join(app_res, "mipmap-xxxhdpi", "ic_spatial_launcher.png"), (512, 512), True),
        (os.path.join(root, "docs", "showcase_preview.png"), (1920, 1080), False),
    ]
    for path, size, alpha in png_checks:
        rel = os.path.relpath(path, root)
        try:
            w, h, mode = validate_png(path, size, alpha)
            print(f"  [PASS] {rel:<52} {w}x{h} {mode}")
        except Exception as exc:
            errors.append(str(exc))
            print(f"  [FAIL] {rel}: {exc}")

    if errors:
        print(f"\nFAILED with {len(errors)} error(s).")
        return 1
    print("\nALL V3 ASSET CHECKS PASSED.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
