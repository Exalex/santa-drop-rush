#!/usr/bin/env python3
"""
V3 Textured PBR Multi-Angle 3D GLB Showcase Renderer
Project: Santa Drop Rush MR (《圣诞老人空投大作战 MR》)

Directly parses the 9 generated V3 PBR .glb meshes + embedded PNG maps and renders
a studio 1920x1080 showcase preview at docs/showcase_preview.png.
"""

from __future__ import annotations

import io
import json
import math
import os
import struct
from typing import Dict, List, Optional, Tuple

import numpy as np
from PIL import Image, ImageDraw, ImageFont


def load_glb_primitives(path: str) -> List[dict]:
    with open(path, "rb") as f:
        data = f.read()
    magic, version, total_len = struct.unpack_from("<III", data, 0)
    assert magic == 0x46546C67 and version == 2
    json_len, json_type = struct.unpack_from("<II", data, 12)
    assert json_type == 0x4E4F534A
    gltf = json.loads(data[20 : 20 + json_len].decode("utf-8"))
    bin_off = 20 + json_len
    bin_len, bin_type = struct.unpack_from("<II", data, bin_off)
    assert bin_type == 0x004E4942
    bin_data = data[bin_off + 8 : bin_off + 8 + bin_len]

    def read_accessor(acc_idx: int) -> np.ndarray:
        acc = gltf["accessors"][acc_idx]
        bv = gltf["bufferViews"][acc["bufferView"]]
        offset = bv.get("byteOffset", 0) + acc.get("byteOffset", 0)
        count = acc["count"]
        ctype = acc["componentType"]
        atype = acc["type"]
        comps = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4}[atype]
        dtype = {5126: np.float32, 5125: np.uint32, 5123: np.uint16}[ctype]
        arr = np.frombuffer(bin_data, dtype=dtype, count=count * comps, offset=offset)
        return arr.reshape((count, comps)) if comps > 1 else arr

    decoded_imgs: Dict[int, np.ndarray] = {}
    for img_i, img_def in enumerate(gltf.get("images", [])):
        bv = gltf["bufferViews"][img_def["bufferView"]]
        off = bv.get("byteOffset", 0)
        ln = bv["byteLength"]
        im = Image.open(io.BytesIO(bin_data[off : off + ln])).convert("RGBA")
        if im.size[0] > 384:
            im = im.resize((384, 384), Image.Resampling.BILINEAR)
        decoded_imgs[img_i] = np.asarray(im, dtype=np.float32) / 255.0

    textures = gltf.get("textures", [])
    materials = gltf.get("materials", [])

    def get_tex(tex_info: Optional[dict]) -> Optional[np.ndarray]:
        if not tex_info:
            return None
        return decoded_imgs.get(textures[tex_info["index"]]["source"])

    prims = []
    for mesh in gltf.get("meshes", []):
        for p in mesh["primitives"]:
            pos = read_accessor(p["attributes"]["POSITION"]).astype(np.float32)
            nrm = read_accessor(p["attributes"]["NORMAL"]).astype(np.float32)
            uv = read_accessor(p["attributes"]["TEXCOORD_0"]).astype(np.float32) if "TEXCOORD_0" in p["attributes"] else np.zeros((len(pos), 2), dtype=np.float32)
            idx = read_accessor(p["indices"]).astype(np.int32).reshape((-1, 3))
            mat = materials[p["material"]] if "material" in p else {}
            pbr = mat.get("pbrMetallicRoughness", {})
            base_color = np.array(pbr.get("baseColorFactor", [1.0, 1.0, 1.0, 1.0]), dtype=np.float32)
            metallic = float(pbr.get("metallicFactor", 0.0))
            roughness = float(pbr.get("roughnessFactor", 0.5))
            emissive = np.array(mat.get("emissiveFactor", [0.0, 0.0, 0.0]), dtype=np.float32)
            ext = mat.get("extensions", {})
            emis_str = float(ext.get("KHR_materials_emissive_strength", {}).get("emissiveStrength", 1.0))
            alpha_mode = mat.get("alphaMode", "OPAQUE")
            alpha_cutoff = float(mat.get("alphaCutoff", 0.45))
            double_sided = bool(mat.get("doubleSided", False))

            prims.append({
                "pos": pos,
                "nrm": nrm,
                "uv": uv,
                "idx": idx,
                "base_color": base_color,
                "base_tex": get_tex(pbr.get("baseColorTexture")),
                "orm_tex": get_tex(pbr.get("metallicRoughnessTexture")),
                "emis_tex": get_tex(mat.get("emissiveTexture")),
                "metallic": metallic,
                "roughness": roughness,
                "emissive": emissive * min(emis_str, 1.8),
                "alpha_mode": alpha_mode,
                "alpha_cutoff": alpha_cutoff,
                "double_sided": double_sided,
                "transparent": alpha_mode == "BLEND" or base_color[3] < 0.99,
            })
    return prims


def rotation_matrix(yaw_deg: float, pitch_deg: float) -> np.ndarray:
    y, p = math.radians(yaw_deg), math.radians(pitch_deg)
    cy, sy = math.cos(y), math.sin(y)
    cp, sp = math.cos(p), math.sin(p)
    ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]], dtype=np.float32)
    rx = np.array([[1, 0, 0], [0, cp, -sp], [0, sp, cp]], dtype=np.float32)
    return rx @ ry


def render_meshes(
    scene_items: List[Tuple[List[dict], Tuple[float, float, float], float]],
    width: int,
    height: int,
    yaw_deg: float = -24.0,
    pitch_deg: float = 16.0,
    bg_top: Tuple[int, int, int] = (12, 20, 42),
    bg_bot: Tuple[int, int, int] = (28, 18, 44),
    margin: float = 0.84,
) -> Image.Image:
    grad_t = np.linspace(0.0, 1.0, height, dtype=np.float32)[:, None, None]
    c_top = np.array(bg_top, dtype=np.float32)[None, None, :]
    c_bot = np.array(bg_bot, dtype=np.float32)[None, None, :]
    color_buf = np.broadcast_to(c_top * (1.0 - grad_t) + c_bot * grad_t, (height, width, 3)).copy()
    z_buf = np.full((height, width), -1e9, dtype=np.float32)

    rot = rotation_matrix(yaw_deg, pitch_deg)
    transformed_prims = []
    all_pts = []
    for prims, offset, scale in scene_items:
        off = np.array(offset, dtype=np.float32)
        for p in prims:
            v = (p["pos"] * scale + off) @ rot.T
            n = p["nrm"] @ rot.T
            n /= np.maximum(np.linalg.norm(n, axis=1, keepdims=True), 1e-8)
            all_pts.append(v)
            transformed_prims.append({**p, "v": v, "n": n})

    pts_cat = np.concatenate(all_pts, axis=0)
    mn, mx = pts_cat.min(axis=0), pts_cat.max(axis=0)
    center = (mn + mx) * 0.5
    span = np.maximum(mx - mn, 1e-5)
    px_scale = min((width * margin) / span[0], (height * margin) / span[1])

    light_key = np.array([0.48, 0.72, 0.52], dtype=np.float32)
    light_key /= np.linalg.norm(light_key)
    light_rim = np.array([-0.65, 0.35, -0.45], dtype=np.float32)
    light_rim /= np.linalg.norm(light_rim)
    view_dir = np.array([0.0, 0.0, 1.0], dtype=np.float32)
    half_v = light_key + view_dir
    half_v /= np.linalg.norm(half_v)

    ordered = [p for p in transformed_prims if not p["transparent"]] + [p for p in transformed_prims if p["transparent"]]

    for p in ordered:
        v = p["v"] - center
        n = p["n"]
        uv = p["uv"]
        idx = p["idx"]
        sx = v[:, 0] * px_scale + width * 0.5
        sy = -v[:, 1] * px_scale + height * 0.52
        sz = v[:, 2]

        i0, i1, i2 = idx[:, 0], idx[:, 1], idx[:, 2]
        x0, y0, z0 = sx[i0], sy[i0], sz[i0]
        x1, y1, z1 = sx[i1], sy[i1], sz[i1]
        x2, y2, z2 = sx[i2], sy[i2], sz[i2]
        u0, v0 = uv[i0, 0], uv[i0, 1]
        u1, v1 = uv[i1, 0], uv[i1, 1]
        u2, v2 = uv[i2, 0], uv[i2, 1]

        area = (x1 - x0) * (y2 - y0) - (y1 - y0) * (x2 - x0)
        transparent = p["transparent"]
        double_sided = p["double_sided"]
        is_mask = p["alpha_mode"] == "MASK"
        cutoff = p["alpha_cutoff"]

        vis = np.abs(area) > 0.20 if (transparent or double_sided) else (area < -0.20)
        vis_idx = np.nonzero(vis)[0]
        if len(vis_idx) == 0:
            continue

        fn = (n[i0] + n[i1] + n[i2]) / 3.0
        fn /= np.maximum(np.linalg.norm(fn, axis=1, keepdims=True), 1e-8)
        if double_sided:
            flip = area > 0
            fn[flip] = -fn[flip]

        ndotl = np.clip(fn @ light_key, 0.0, 1.0)
        rim = np.clip(fn @ light_rim, 0.0, 1.0)
        ndoth = np.clip(fn @ half_v, 0.0, 1.0)
        hemi = 0.30 + 0.18 * np.clip(fn[:, 1], -1.0, 1.0)

        base_f = p["base_color"][:3]
        base_a = float(p["base_color"][3])
        base_tex = p["base_tex"]
        orm_tex = p["orm_tex"]
        emis_tex = p["emis_tex"]
        emissive = p["emissive"]
        metallic_f = p["metallic"]
        roughness_f = p["roughness"]

        if transparent:
            z_mean = (z0[vis_idx] + z1[vis_idx] + z2[vis_idx]) / 3.0
            vis_idx = vis_idx[np.argsort(z_mean)]

        if base_tex is None and orm_tex is None and emis_tex is None:
            spec_pow = max(6.0, 72.0 * (1.0 - roughness_f) ** 2)
            spec = np.power(ndoth, spec_pow) * (0.30 + 0.70 * metallic_f)
            tri_col = (
                base_f[None, :] * (hemi[:, None] + 0.88 * ndotl[:, None])
                + np.array([0.42, 0.76, 1.0], dtype=np.float32)[None, :] * (0.24 * rim[:, None])
                + (base_f[None, :] * metallic_f + (1.0 - metallic_f)) * spec[:, None] * 0.90
                + emissive[None, :] * 0.95
            )
            tri_col = np.clip(tri_col, 0.0, 1.0) * 255.0

            for t in vis_idx:
                a = area[t]
                min_x = max(0, int(math.floor(min(x0[t], x1[t], x2[t]))))
                max_x = min(width - 1, int(math.ceil(max(x0[t], x1[t], x2[t]))))
                min_y = max(0, int(math.floor(min(y0[t], y1[t], y2[t]))))
                max_y = min(height - 1, int(math.ceil(max(y0[t], y1[t], y2[t]))))
                if min_x > max_x or min_y > max_y:
                    continue
                xs = np.arange(min_x, max_x + 1, dtype=np.float32)[None, :] + 0.5
                ys = np.arange(min_y, max_y + 1, dtype=np.float32)[:, None] + 0.5
                inv_a = -1.0 / a
                w0 = ((x1[t] - x2[t]) * (ys - y2[t]) - (y1[t] - y2[t]) * (xs - x2[t])) * inv_a
                w1 = ((x2[t] - x0[t]) * (ys - y0[t]) - (y2[t] - y0[t]) * (xs - x0[t])) * inv_a
                w2 = 1.0 - w0 - w1
                inside = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
                if not np.any(inside):
                    continue
                z_interp = w0 * z0[t] + w1 * z1[t] + w2 * z2[t]
                z_sub = z_buf[min_y : max_y + 1, min_x : max_x + 1]
                mask = inside & (z_interp > z_sub)
                if not np.any(mask):
                    continue
                c_sub = color_buf[min_y : max_y + 1, min_x : max_x + 1]
                if transparent:
                    glass_a = min(0.85, base_a + float(spec[t]) * 0.55)
                    c_sub[mask] = c_sub[mask] * (1.0 - glass_a) + tri_col[t] * glass_a
                else:
                    z_sub[mask] = z_interp[mask]
                    c_sub[mask] = tri_col[t]
        else:
            th, tw = base_tex.shape[:2] if base_tex is not None else orm_tex.shape[:2]
            for t in vis_idx:
                a = area[t]
                min_x = max(0, int(math.floor(min(x0[t], x1[t], x2[t]))))
                max_x = min(width - 1, int(math.ceil(max(x0[t], x1[t], x2[t]))))
                min_y = max(0, int(math.floor(min(y0[t], y1[t], y2[t]))))
                max_y = min(height - 1, int(math.ceil(max(y0[t], y1[t], y2[t]))))
                if min_x > max_x or min_y > max_y:
                    continue
                xs = np.arange(min_x, max_x + 1, dtype=np.float32)[None, :] + 0.5
                ys = np.arange(min_y, max_y + 1, dtype=np.float32)[:, None] + 0.5
                inv_a = -1.0 / a
                w0 = ((x1[t] - x2[t]) * (ys - y2[t]) - (y1[t] - y2[t]) * (xs - x2[t])) * inv_a
                w1 = ((x2[t] - x0[t]) * (ys - y0[t]) - (y2[t] - y0[t]) * (xs - x0[t])) * inv_a
                w2 = 1.0 - w0 - w1
                inside = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
                if not np.any(inside):
                    continue
                z_interp = w0 * z0[t] + w1 * z1[t] + w2 * z2[t]
                z_sub = z_buf[min_y : max_y + 1, min_x : max_x + 1]
                mask = inside & (z_interp > z_sub)
                if not np.any(mask):
                    continue

                u_px = (w0[mask] * u0[t] + w1[mask] * u1[t] + w2[mask] * u2[t]) % 1.0
                v_px = (w0[mask] * v0[t] + w1[mask] * v1[t] + w2[mask] * v2[t]) % 1.0
                ui = np.clip((u_px * (tw - 1)).astype(np.int32), 0, tw - 1)
                vi = np.clip((v_px * (th - 1)).astype(np.int32), 0, th - 1)

                if base_tex is not None:
                    samp = base_tex[vi, ui]
                    albedo = samp[:, :3] * base_f[None, :]
                    alpha_px = samp[:, 3] * base_a
                else:
                    albedo = np.broadcast_to(base_f, (len(ui), 3))
                    alpha_px = np.full(len(ui), base_a, dtype=np.float32)

                if is_mask:
                    keep = alpha_px >= cutoff
                    if not np.any(keep):
                        continue
                    my, mx_i = np.nonzero(mask)
                    my, mx_i = my[keep], mx_i[keep]
                    albedo = albedo[keep]
                    ui, vi = ui[keep], vi[keep]
                    alpha_px = alpha_px[keep]
                    z_keep = z_interp[my, mx_i]
                else:
                    my, mx_i = np.nonzero(mask)
                    z_keep = z_interp[my, mx_i]

                if orm_tex is not None:
                    oh, ow = orm_tex.shape[:2]
                    oui = np.clip(ui * (ow - 1) // max(tw - 1, 1), 0, ow - 1)
                    ovi = np.clip(vi * (oh - 1) // max(th - 1, 1), 0, oh - 1)
                    orm_s = orm_tex[ovi, oui]
                    ao = 0.55 + 0.45 * orm_s[:, 0]
                    rough = orm_s[:, 1]
                    metal = orm_s[:, 2]
                else:
                    ao = 1.0
                    rough = roughness_f
                    metal = metallic_f

                spec_pow = np.maximum(6.0, 68.0 * (1.0 - rough) ** 2)
                spec = np.power(float(ndoth[t]), spec_pow) * (0.28 + 0.72 * metal)
                lit = (
                    albedo * (float(hemi[t]) + 0.90 * float(ndotl[t])) * (ao[:, None] if isinstance(ao, np.ndarray) else ao)
                    + np.array([0.42, 0.76, 1.0], dtype=np.float32)[None, :] * (0.20 * float(rim[t]))
                    + (albedo * (metal[:, None] if isinstance(metal, np.ndarray) else metal) + (1.0 - (metal[:, None] if isinstance(metal, np.ndarray) else metal))) * (spec[:, None] if isinstance(spec, np.ndarray) else spec) * 0.85
                )
                if emis_tex is not None:
                    eh, ew = emis_tex.shape[:2]
                    eui = np.clip(ui * (ew - 1) // max(tw - 1, 1), 0, ew - 1)
                    evi = np.clip(vi * (eh - 1) // max(th - 1, 1), 0, eh - 1)
                    lit += emis_tex[evi, eui, :3] * emissive[None, :] * 1.1
                else:
                    lit += emissive[None, :] * 0.95

                pix_col = np.clip(lit, 0.0, 1.0) * 255.0
                c_sub = color_buf[min_y : max_y + 1, min_x : max_x + 1]
                if transparent:
                    a_c = alpha_px[:, None]
                    c_sub[my, mx_i] = c_sub[my, mx_i] * (1.0 - a_c) + pix_col * a_c
                else:
                    z_sub[my, mx_i] = z_keep
                    c_sub[my, mx_i] = pix_col

    return Image.fromarray(np.clip(color_buf, 0, 255).astype(np.uint8), mode="RGB")


def load_font(size: int, bold: bool = False) -> ImageFont.FreeTypeFont | ImageFont.ImageFont:
    for path in (
        "C:/Windows/Fonts/msyhbd.ttc" if bold else "C:/Windows/Fonts/msyh.ttc",
        "C:/Windows/Fonts/simhei.ttf",
        "C:/Windows/Fonts/segoeui.ttf",
        "C:/Windows/Fonts/arial.ttf",
    ):
        if os.path.exists(path):
            try:
                return ImageFont.truetype(path, size)
            except Exception:
                pass
    return ImageFont.load_default()


def main() -> None:
    here = os.path.dirname(os.path.abspath(__file__))
    root = os.path.dirname(here)
    models_dir = os.path.join(here, "models")
    docs_dir = os.path.join(root, "docs")
    os.makedirs(docs_dir, exist_ok=True)

    print("=== Santa Drop Rush V3: Rendering High-Res Textured PBR 3D Showcase ===")
    canvas = Image.new("RGB", (1920, 1080), (10, 14, 28))
    draw = ImageDraw.Draw(canvas)

    f_title = load_font(34, bold=True)
    f_sub = load_font(17, bold=False)
    f_sec = load_font(20, bold=True)
    f_badge = load_font(14, bold=True)

    draw.text((34, 20), "Santa Drop Rush V3 · High-Poly PBR 3D Action Arena Showcase", fill=(108, 240, 255), font=f_title)
    draw.text((34, 64), "Arcane Star-Ring Portal | Baroque PBR Sleigh | Mid-Air Gift Lid Burst | Winter Eco-Arena with Frosted Pines & Victorian Lanterns", fill=(214, 210, 248), font=f_sub)
    draw.line([(34, 94), (1886, 94)], fill=(58, 92, 148), width=2)

    portal = load_glb_primitives(os.path.join(models_dir, "aurora_portal.glb"))
    sleigh = load_glb_primitives(os.path.join(models_dir, "santa_sleigh.glb"))
    g_red = load_glb_primitives(os.path.join(models_dir, "gift_box_red.glb"))
    g_gold = load_glb_primitives(os.path.join(models_dir, "gift_box_gold.glb"))
    g_lid = load_glb_primitives(os.path.join(models_dir, "gift_lid_burst.glb"))
    cane = load_glb_primitives(os.path.join(models_dir, "candy_cane.glb"))
    imp = load_glb_primitives(os.path.join(models_dir, "bomb_snow_imp.glb"))
    crown = load_glb_primitives(os.path.join(models_dir, "trophy_crown.glb"))
    floor = load_glb_primitives(os.path.join(models_dir, "floor_ring.glb"))

    # Left Hero: Full 3D Action Diorama (Sky Portal -> Sleigh + Falling Gifts + Mid-Air Pop -> Eco-Arena Base!)
    hero_img = render_meshes(
        [
            (floor,  (0.0, 0.0, 0.0), 1.0),
            (portal, (0.0, 0.66, 0.0), 0.92),
            (sleigh, (0.04, 0.56, 0.06), 0.85),
            (g_red,  (-0.12, 0.36, 0.06), 0.88),
            (g_gold, (0.11, 0.28, 0.08), 0.92),
            (g_lid,  (0.11, 0.38, 0.08), 0.92),
            (cane,   (-0.02, 0.21, 0.14), 0.88),
            (imp,    (-0.18, 0.22, -0.05), 0.88),
        ],
        width=760, height=934, yaw_deg=-22.0, pitch_deg=15.0,
        bg_top=(12, 18, 44), bg_bot=(30, 18, 42), margin=0.88,
    )
    canvas.paste(hero_img, (34, 112))
    draw.rounded_rectangle([34, 112, 794, 1046], radius=14, outline=(88, 224, 245), width=2)
    draw.text((52, 124), "Live 3D MR Action Scene Composition", fill=(120, 242, 255), font=f_sec)

    # Right 3x3 Grid: All 9 Individual High-Res PBR Assets!
    grid = [
        (portal, "Arcane Star-Ring Portal",  (88, 224, 245),  -22.0, 24.0),
        (floor,  "Winter Eco-Arena Base",    (112, 236, 178), -22.0, 22.0),
        (sleigh, "Baroque Santa Sleigh",     (248, 198, 78),  -34.0, 16.0),
        (g_red,  "Tartan Velvet Gift (+100)",(245, 118, 128), -26.0, 18.0),
        (g_gold, "VIP Gold Foil Gift (+250)",(255, 214, 88),  -26.0, 18.0),
        (g_lid,  "Mid-Air Lid Burst Part",   (255, 186, 98),  -26.0, 20.0),
        (cane,   "Helical Peppermint Cane",  (255, 138, 152), -18.0, 12.0),
        (imp,    "Crystal Frost-Imp Bomb",   (186, 132, 255), -18.0, 12.0),
        (crown,  "Jeweled Gold Trophy Crown",(255, 222, 92),  -24.0, 16.0),
    ]
    cw, ch = 348, 300
    for idx, (prims, title, col, yaw, pitch) in enumerate(grid):
        r, c = divmod(idx, 3)
        x = 814 + c * (cw + 14)
        y = 112 + r * (ch + 17)
        img = render_meshes([(prims, (0.0, 0.0, 0.0), 1.0)], width=cw, height=ch, yaw_deg=yaw, pitch_deg=pitch, bg_top=(16, 22, 42), bg_bot=(30, 22, 44), margin=0.82)
        canvas.paste(img, (x, y))
        draw.rounded_rectangle([x, y, x + cw, y + ch], radius=12, outline=col, width=2)
        draw.text((x + 12, y + 10), title, fill=col, font=f_badge)

    out_path = os.path.join(docs_dir, "showcase_preview.png")
    canvas.save(out_path, format="PNG")
    print(f"  [OK] Saved V3 Textured Showcase -> {out_path} ({os.path.getsize(out_path) / 1024:.1f} KB)")


if __name__ == "__main__":
    main()
