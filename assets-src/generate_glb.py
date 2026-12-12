#!/usr/bin/env python3
"""
V3 High-Poly PBR-Textured Binary glTF 2.0 (.glb) Generator
Project: Santa Drop Rush MR (《圣诞老人空投大作战 MR》)
License: CC0 1.0 Universal (100% original procedural geometry & PBR maps)

Produces 9 high-detail PBR-textured .glb assets (including new gift_lid_burst.glb
for tactile mid-air gift-unboxing pops & Winter Eco-Arena floor_ring.glb with
botanical layered frosted pine trees and glowing Victorian lanterns) plus
holiday_studio.hdr studio IBL environment map.
"""

from __future__ import annotations

import json
import math
import os
import shutil
from typing import Dict, List, Tuple

from pbr_engine import PBRMaterial, PBRMeshBuilder, ProceduralTextureLibrary, generate_holiday_hdr


def make_materials() -> Dict[str, PBRMaterial]:
    return {
        "brass": PBRMaterial(
            "brushed_brass", texture_key="brushed_brass", texture_size=1024,
            normal_scale=0.9, anisotropy=(0.65, 0.0),
        ),
        "engraved_gold": PBRMaterial(
            "engraved_gold", texture_key="engraved_gold", texture_size=1024,
            normal_scale=1.25, anisotropy=(0.55, 0.35),
        ),
        "gold_glow": PBRMaterial(
            "gold_glow", base_color=(1.0, 0.86, 0.36, 1.0), metallic=0.85, roughness=0.18,
            emissive=(0.95, 0.72, 0.18), emissive_strength=2.8, clearcoat=0.6,
        ),
        "crimson_lacquer": PBRMaterial(
            "crimson_lacquer", texture_key="crimson_lacquer", texture_size=1024,
            normal_scale=0.65, clearcoat=0.94, clearcoat_roughness=0.06,
        ),
        "velvet_red": PBRMaterial(
            "velvet_crimson", texture_key="velvet_crimson", texture_size=512,
            normal_scale=1.1, sheen_color=(0.80, 0.18, 0.24),
        ),
        "obsidian": PBRMaterial(
            "obsidian_slate", texture_key="obsidian_slate", texture_size=1024,
            normal_scale=1.0, clearcoat=0.30, clearcoat_roughness=0.22,
        ),
        "arcane_rune": PBRMaterial(
            "arcane_rune_ring", texture_key="arcane_rune_ring", texture_size=1024,
            normal_scale=1.3, emissive_strength=3.0, clearcoat=0.5,
        ),
        "portal_vortex": PBRMaterial(
            "portal_vortex", texture_key="portal_vortex", texture_size=1024,
            alpha_mode="BLEND", double_sided=True, emissive_strength=2.2,
            metallic=0.05, roughness=0.12,
        ),
        "aurora_cyan": PBRMaterial(
            "aurora_cyan", base_color=(0.24, 0.96, 0.98, 1.0), metallic=0.35, roughness=0.12,
            emissive=(0.18, 0.88, 0.96), emissive_strength=3.2, clearcoat=0.9,
        ),
        "aurora_violet": PBRMaterial(
            "aurora_violet", base_color=(0.64, 0.38, 1.0, 1.0), metallic=0.35, roughness=0.14,
            emissive=(0.54, 0.24, 0.98), emissive_strength=2.8, clearcoat=0.9,
        ),
        "wrap_r": PBRMaterial(
            "tartan_wrap_r", texture_key="tartan_wrap_r", texture_size=1024,
            normal_scale=1.1, sheen_color=(0.70, 0.16, 0.20),
        ),
        "wrap_sr": PBRMaterial(
            "foil_wrap_sr", texture_key="foil_wrap_sr", texture_size=512,
            normal_scale=1.2, clearcoat=0.5,
        ),
        "wrap_ssr": PBRMaterial(
            "aurora_wrap_ssr", texture_key="aurora_wrap_ssr", texture_size=512,
            normal_scale=1.1, emissive_strength=1.8, clearcoat=0.9,
        ),
        "ribbon_gold": PBRMaterial(
            "silk_ribbon_gold", texture_key="silk_ribbon_gold", texture_size=512,
            normal_scale=0.9, sheen_color=(1.0, 0.88, 0.45),
        ),
        "ribbon_red": PBRMaterial(
            "silk_ribbon_red", texture_key="silk_ribbon_red", texture_size=512,
            normal_scale=0.9, sheen_color=(0.95, 0.28, 0.32),
        ),
        "peppermint": PBRMaterial(
            "peppermint_stripe", texture_key="peppermint_stripe", texture_size=1024,
            normal_scale=0.7, clearcoat=1.0, clearcoat_roughness=0.04,
        ),
        "burlap": PBRMaterial(
            "burlap_sack", texture_key="burlap_sack", texture_size=512,
            normal_scale=1.3, sheen_color=(0.55, 0.40, 0.24),
        ),
        "frost_imp": PBRMaterial(
            "frost_imp_crystal", texture_key="frost_imp_crystal", texture_size=1024,
            normal_scale=1.4, emissive_strength=2.6, clearcoat=0.75, clearcoat_roughness=0.14,
        ),
        "imp_eye": PBRMaterial(
            "imp_eye_glow", base_color=(1.0, 0.58, 0.12, 1.0), metallic=0.05, roughness=0.10,
            emissive=(1.0, 0.46, 0.04), emissive_strength=4.0,
        ),
        "spark_hot": PBRMaterial(
            "spark_hot", base_color=(1.0, 0.34, 0.12, 1.0), metallic=0.1, roughness=0.08,
            emissive=(1.0, 0.36, 0.08), emissive_strength=4.2,
        ),
        "iron": PBRMaterial(
            "wrought_iron", base_color=(0.14, 0.15, 0.18, 1.0), metallic=0.86, roughness=0.40,
        ),
        "lantern_amber": PBRMaterial(
            "lantern_amber", base_color=(1.0, 0.86, 0.48, 1.0), metallic=0.0, roughness=0.12,
            emissive=(1.0, 0.72, 0.24), emissive_strength=3.5,
        ),
        "snow": PBRMaterial(
            "snow_sparkle", texture_key="snow_sparkle", texture_size=1024,
            normal_scale=1.15, clearcoat=0.22, clearcoat_roughness=0.28,
        ),
        "stone_rune": PBRMaterial(
            "stone_rune_floor", texture_key="stone_rune_floor", texture_size=1024,
            normal_scale=1.35, emissive_strength=2.6,
        ),
        "stone": PBRMaterial(
            "frosted_stone", texture_key="frosted_stone", texture_size=512,
            normal_scale=1.35,
        ),
        "bark": PBRMaterial(
            "pine_bark", texture_key="pine_bark", texture_size=512,
            normal_scale=1.4,
        ),
        "pine_frond": PBRMaterial(
            "pine_frond_mask", texture_key="pine_frond_mask", texture_size=1024,
            alpha_mode="MASK", alpha_cutoff=0.45, double_sided=True, normal_scale=1.25,
        ),
        "ruby_gem": PBRMaterial(
            "gem_ruby", base_color=(0.98, 0.12, 0.24, 1.0), metallic=0.20, roughness=0.08,
            emissive=(0.82, 0.08, 0.18), emissive_strength=2.2, clearcoat=1.0, clearcoat_roughness=0.04,
        ),
        "emerald_gem": PBRMaterial(
            "gem_emerald", base_color=(0.10, 0.88, 0.48, 1.0), metallic=0.22, roughness=0.08,
            emissive=(0.08, 0.65, 0.34), emissive_strength=2.0, clearcoat=1.0, clearcoat_roughness=0.04,
        ),
        "pearl": PBRMaterial(
            "champagne_pearl", base_color=(0.98, 0.90, 0.74, 1.0), metallic=0.68, roughness=0.14,
            clearcoat=0.95, clearcoat_roughness=0.05,
        ),
        "emerald_silk": PBRMaterial(
            "emerald_silk", base_color=(0.08, 0.56, 0.28, 1.0), metallic=0.18, roughness=0.26,
            sheen_color=(0.24, 0.85, 0.48),
        ),
    }


def build_aurora_portal(tex: ProceduralTextureLibrary, M: Dict[str, PBRMaterial]) -> PBRMeshBuilder:
    """Ornate Sci-Fi / Arcane Star-Ring Sky Portal (~0.56m diameter)."""
    m = PBRMeshBuilder("aurora_portal", tex)
    # Primary engraved rune outer ring + brushed-gold bevel collars
    m.add_torus(M["arcane_rune"], 0.265, 0.022, major_seg=48, minor_seg=14, uv_scale=(4.0, 1.0))
    m.add_torus(M["engraved_gold"], 0.288, 0.0085, pos=(0.0, 0.006, 0.0), major_seg=48, minor_seg=10)
    m.add_torus(M["engraved_gold"], 0.288, 0.0085, pos=(0.0, -0.006, 0.0), major_seg=48, minor_seg=10)
    # Concentric glowing cyan & violet energy conduit rings
    m.add_torus(M["aurora_cyan"], 0.225, 0.011, pos=(0.0, 0.014, 0.0), major_seg=44, minor_seg=10)
    m.add_torus(M["aurora_violet"], 0.236, 0.009, pos=(0.0, -0.015, 0.0), major_seg=44, minor_seg=10)
    # Tilted celestial astrolabe arc rings
    m.add_torus(M["brass"], 0.248, 0.0045, rot=(0.22, 0.0, 0.15), major_seg=40, minor_seg=8)
    m.add_torus(M["brass"], 0.248, 0.0045, rot=(-0.22, 0.4, -0.15), major_seg=40, minor_seg=8)

    # Translucent swirling holographic energy vortex membrane disc (UV planar [0..1]!)
    secs = 36
    import numpy as np
    r_disc = 0.222
    verts = [(0.0, 0.0, 0.0)]
    norms = [(0.0, -1.0, 0.0)]
    uvs = [(0.5, 0.5)]
    for i in range(secs + 1):
        ang = 2.0 * math.pi * (i / secs)
        ct, st = math.cos(ang), math.sin(ang)
        verts.append((r_disc * ct, 0.0, r_disc * st))
        norms.append((0.0, -1.0, 0.0))
        uvs.append((0.5 + 0.5 * ct, 0.5 + 0.5 * st))
    tris = [(0, i + 1, i + 2) for i in range(secs)]
    m._emit(
        M["portal_vortex"],
        np.array(verts, dtype=np.float32),
        np.array(norms, dtype=np.float32),
        np.array(uvs, dtype=np.float32),
        np.array(tris, dtype=np.uint32),
    )

    # 8 Floating Faceted Crystal Pylons mounted in brushed-brass brackets
    for i in range(8):
        ang = 2.0 * math.pi * i / 8.0
        cx, cz = 0.268 * math.cos(ang), 0.268 * math.sin(ang)
        m.add_beveled_box(M["engraved_gold"], (0.024, 0.030, 0.024), bevel=0.003, pos=(cx, 0.0, cz), rot=(0.0, -ang, 0.0))
        m.add_crystal(
            M["aurora_cyan"] if i % 2 == 0 else M["aurora_violet"],
            0.020, 0.088, sides=6,
            pos=(cx * 0.96, -0.022, cz * 0.96), rot=(0.24 * math.sin(ang), -ang, -0.24 * math.cos(ang)),
        )

    # 8 Orbiting Radiant 3D Golden Stars on outer compass points
    for i in range(8):
        ang = 2.0 * math.pi * (i + 0.5) / 8.0
        sx, sz = 0.312 * math.cos(ang), 0.312 * math.sin(ang)
        m.add_star3d(M["gold_glow"], 0.026, 0.011, 0.010, points=5, pos=(sx, 0.024 * (1 if i % 2 == 0 else -1), sz), rot=(0.0, -ang + math.pi * 0.5, 0.0))
    return m


def build_santa_sleigh(tex: ProceduralTextureLibrary, M: Dict[str, PBRMaterial]) -> PBRMeshBuilder:
    """Hero Baroque PBR Santa Sleigh (~0.26m long along +Z)."""
    m = PBRMeshBuilder("santa_sleigh", tex)
    for side in (-1.0, 1.0):
        rx = side * 0.056
        runner_pts = [
            (rx, 0.010, -0.115), (rx, 0.006, -0.055), (rx, 0.006, 0.048),
            (rx, 0.018, 0.102), (rx, 0.048, 0.128), (rx, 0.064, 0.114),
            (rx, 0.058, 0.100),
        ]
        m.add_tube_path(M["engraved_gold"], runner_pts, 0.0062, sectors=12)
        for sz in (-0.068, 0.002, 0.052):
            m.add_cylinder(M["brass"], 0.0042, 0.0048, 0.036, pos=(rx, 0.024, sz), sectors=10)
            m.add_torus(M["gold_glow"], 0.0058, 0.0018, pos=(rx, 0.038, sz), major_seg=14, minor_seg=6)

    # Beveled crimson-lacquer main hull + flared side panels + embossed gold rails
    m.add_beveled_box(M["crimson_lacquer"], (0.104, 0.020, 0.156), bevel=0.004, pos=(0.0, 0.042, -0.005))
    for side in (-1.0, 1.0):
        m.add_beveled_box(M["crimson_lacquer"], (0.014, 0.046, 0.152), bevel=0.003, pos=(side * 0.052, 0.065, -0.006), rot=(0.0, 0.0, -side * 0.18))
        m.add_beveled_box(M["engraved_gold"], (0.017, 0.009, 0.158), bevel=0.002, pos=(side * 0.056, 0.089, -0.006), rot=(0.0, 0.0, -side * 0.18))

    # Sweeping curved front dashboard prow + brass handrail + golden star emblem
    m.add_beveled_box(M["crimson_lacquer"], (0.110, 0.054, 0.018), bevel=0.004, pos=(0.0, 0.070, 0.078), rot=(0.48, 0.0, 0.0))
    m.add_cylinder(M["engraved_gold"], 0.0085, 0.0085, 0.118, pos=(0.0, 0.096, 0.091), rot=(0.0, 0.0, math.pi * 0.5), sectors=16)
    m.add_star3d(M["gold_glow"], 0.022, 0.009, 0.008, points=5, pos=(0.0, 0.076, 0.092), rot=(0.48, 0.0, 0.0))

    # High baroque backrest + gold scroll crown + plush crimson velvet seat
    m.add_beveled_box(M["crimson_lacquer"], (0.112, 0.078, 0.018), bevel=0.004, pos=(0.0, 0.088, -0.084), rot=(-0.30, 0.0, 0.0))
    m.add_torus(M["gold_glow"], 0.054, 0.006, pos=(0.0, 0.116, -0.094), rot=(-math.pi * 0.5 - 0.25, 0.0, 0.0), major_seg=24, minor_seg=10, arc=math.pi)
    m.add_beveled_box(M["velvet_red"], (0.092, 0.026, 0.064), bevel=0.006, pos=(0.0, 0.058, 0.016))

    # Overflowing woven burlap gift sack + textured miniature presents
    m.add_sphere(M["burlap"], 0.048, pos=(0.0, 0.098, -0.038), scale=(1.08, 0.94, 0.96), rings=16, sectors=22, uv_scale=(2.0, 2.0))
    m.add_lathe(M["burlap"], [(0.016, 0.132), (0.026, 0.150), (0.022, 0.154)], pos=(0.0, 0.0, -0.042), sectors=16, cap_top=True)
    m.add_torus(M["ribbon_red"], 0.017, 0.004, pos=(0.0, 0.134, -0.042), major_seg=18, minor_seg=8)
    m.add_beveled_box(M["wrap_sr"], (0.028, 0.028, 0.028), bevel=0.003, pos=(0.024, 0.124, -0.014), rot=(0.25, 0.48, -0.18))
    m.add_beveled_box(M["wrap_ssr"], (0.025, 0.025, 0.025), bevel=0.003, pos=(-0.026, 0.120, -0.018), rot=(-0.20, -0.38, 0.24))

    # Warm glowing brass filigree lantern at nose of sleigh
    m.add_cylinder(M["brass"], 0.012, 0.015, 0.006, pos=(0.0, 0.088, 0.104), sectors=8)
    m.add_sphere(M["lantern_amber"], 0.015, pos=(0.0, 0.102, 0.104), rings=12, sectors=18)
    m.add_cylinder(M["brass"], 0.016, 0.005, 0.012, pos=(0.0, 0.118, 0.104), sectors=8)
    return m


def _build_gift_box(name: str, size: float, wrap_mat: PBRMaterial, rib_mat: PBRMaterial, knot_mat: PBRMaterial, tex: ProceduralTextureLibrary, M: Dict[str, PBRMaterial], vip_star: bool) -> PBRMeshBuilder:
    m = PBRMeshBuilder(name, tex)
    # Beveled main body + overhanging beveled lid
    m.add_beveled_box(wrap_mat, (size, size * 0.84, size), bevel=0.004, pos=(0.0, -size * 0.05, 0.0), uv_tile=1.0)
    lw, lh = size * 1.08, size * 0.24
    m.add_beveled_box(wrap_mat, (lw, lh, lw), bevel=0.004, pos=(0.0, size * 0.40, 0.0), uv_tile=1.0)
    # Crossed silk ribbons wrapping body & lid
    rw = size * 0.175
    m.add_beveled_box(rib_mat, (rw, size * 1.10, lw * 1.025), bevel=0.0018, pos=(0.0, size * 0.02, 0.0))
    m.add_beveled_box(rib_mat, (lw * 1.025, size * 1.10, rw), bevel=0.0018, pos=(0.0, size * 0.02, 0.0))
    # Lush 6-loop sculpted silk bow + tails
    m.add_ribbon_bow(rib_mat, knot_mat, pos=(0.0, size * 0.525, 0.0), scale=size / 0.082, loops=6)
    if vip_star:
        m.add_star3d(M["gold_glow"], size * 0.27, size * 0.115, size * 0.085, points=5, pos=(0.0, size * 0.80, 0.0))
        m.add_torus(M["aurora_cyan"], size * 0.29, size * 0.018, pos=(0.0, size * 0.80, 0.0), rot=(0.35, 0.0, 0.22), major_seg=24, minor_seg=8)
        for sx in (-1.0, 1.0):
            for sz in (-1.0, 1.0):
                m.add_crystal(M["ruby_gem"] if sx * sz > 0 else M["emerald_gem"], size * 0.055, size * 0.095, sides=6, pos=(sx * size * 0.44, size * 0.44, sz * size * 0.44))
    return m


def build_gift_lid_burst(tex: ProceduralTextureLibrary, M: Dict[str, PBRMaterial]) -> PBRMeshBuilder:
    """
    Separate Mid-Air Unbox Pop Lid (~0.112m wide).
    PIVOT ORIGIN (0, 0, 0) at lid underside so catching a gift pops & flips the lid
    cleanly away from the box in 3D space!
    """
    m = PBRMeshBuilder("gift_lid_burst", tex)
    W, H = 0.112, 0.025
    m.add_beveled_box(M["engraved_gold"], (W, H, W), bevel=0.004, pos=(0.0, H * 0.5, 0.0), uv_tile=1.0)
    m.add_beveled_box(M["ribbon_red"], (0.020, H + 0.003, W + 0.003), bevel=0.0018, pos=(0.0, H * 0.5 + 0.0005, 0.0))
    m.add_beveled_box(M["ribbon_red"], (W + 0.003, H + 0.003, 0.020), bevel=0.0018, pos=(0.0, H * 0.5 + 0.0005, 0.0))
    m.add_ribbon_bow(M["ribbon_red"], M["gold_glow"], pos=(0.0, H + 0.002, 0.0), scale=1.35, loops=6)
    # 4 Bursting celebratory golden energy sparkle stars radiating off the lid!
    for i in range(4):
        ang = math.radians(45.0 + i * 90.0)
        m.add_star3d(M["gold_glow"], 0.014, 0.006, 0.005, points=4, pos=(math.cos(ang) * 0.056, H + 0.020, math.sin(ang) * 0.056), rot=(0.2, ang, 0.3))
    return m


def build_candy_cane(tex: ProceduralTextureLibrary, M: Dict[str, PBRMaterial]) -> PBRMeshBuilder:
    """Glossy Clearcoat Helical Peppermint Candy Cane with Emerald Silk Bow & Holly."""
    m = PBRMeshBuilder("candy_cane", tex)
    pts = []
    for i in range(12):
        pts.append((-0.017, -0.068 + i * (0.098 / 11.0), 0.0))
    hook_r = 0.026
    cx, cy = -0.017 + hook_r, 0.030
    for i in range(1, 14):
        ang = math.pi - math.pi * (i / 13.0)
        pts.append((cx + hook_r * math.cos(ang), cy + hook_r * math.sin(ang), 0.0))
    pts.append((cx + hook_r, cy - 0.018, 0.0))
    m.add_tube_path(M["peppermint"], pts, 0.0125, sectors=20, cap_ends=True, uv_scale=(1.0, 5.0))
    m.add_sphere(M["peppermint"], 0.0125, pos=pts[0], rings=10, sectors=16)
    m.add_sphere(M["peppermint"], 0.0125, pos=pts[-1], rings=10, sectors=16)

    # Sculpted emerald silk bow + golden knot + holly berries tied on the neck
    m.add_ribbon_bow(M["emerald_silk"], M["gold_glow"], pos=(-0.017, 0.014, 0.013), scale=0.92, loops=4)
    m.add_sphere(M["ruby_gem"], 0.0045, pos=(-0.017, 0.014, 0.022), rings=8, sectors=10)
    return m


def build_bomb_snow_imp(tex: ProceduralTextureLibrary, M: Dict[str, PBRMaterial]) -> PBRMeshBuilder:
    """High-Detail Icy Crystal Snow-Imp Bomb with Cracked Frost Veins, Glowing Eyes & Plasma Spark."""
    m = PBRMeshBuilder("bomb_snow_imp", tex)
    # Cracked obsidian-ice crystal sphere with glowing violet veins
    m.add_sphere(M["frost_imp"], 0.050, rings=20, sectors=32, uv_scale=(2.0, 1.5))

    # 8 Faceted icy violet crystal spikes radiating around equator & back
    spike_rots = [
        (0.0, 0.0, -math.pi * 0.5), (0.0, 0.0, math.pi * 0.5),
        (math.pi * 0.5, 0.0, 0.0), (-math.pi * 0.5, 0.0, 0.0),
        (0.75, 0.75, 0.0), (0.75, -0.75, 0.0),
        (-0.75, 0.75, 0.0), (-0.75, -0.75, 0.0),
    ]
    from pbr_engine import _euler_matrix
    import numpy as np
    for rot in spike_rots:
        R = _euler_matrix(rot)
        sp_pos = tuple((R @ np.array([0.0, 0.056, 0.0], dtype=np.float32)).tolist())
        m.add_crystal(M["aurora_violet"], 0.014, 0.036, sides=6, pos=sp_pos, rot=rot)

    # Mischievous curved crystal horns on forehead
    for s in (-1.0, 1.0):
        horn_pts = [(s * 0.022, 0.038, 0.012), (s * 0.034, 0.054, 0.018), (s * 0.040, 0.068, 0.012)]
        m.add_tube_path(M["aurora_cyan"], horn_pts, [0.0095, 0.0062, 0.0018], sectors=10)

    # Fierce glowing slanted amber eyes & wicked jagged grin on +Z face
    for s in (-1.0, 1.0):
        m.add_beveled_box(M["imp_eye"], (0.018, 0.0085, 0.009), bevel=0.002, pos=(s * 0.019, 0.012, 0.045), rot=(0.0, s * 0.26, -s * 0.38))
    for i in range(5):
        gx = -0.016 + i * 0.008
        gy = -0.012 + (0.0035 if i % 2 == 0 else -0.002)
        m.add_beveled_box(M["imp_eye"], (0.0065, 0.0065, 0.008), bevel=0.0012, pos=(gx, gy, 0.046), rot=(0.0, 0.0, 0.45))

    # Riveted wrought-iron bomb collar + braided burlap fuse + blazing plasma spark star!
    m.add_cylinder(M["iron"], 0.020, 0.017, 0.018, pos=(0.0, 0.052, 0.0), sectors=18)
    m.add_torus(M["brass"], 0.019, 0.0026, pos=(0.0, 0.056, 0.0), major_seg=18, minor_seg=8)
    fuse_pts = [(0.0, 0.058, 0.0), (0.006, 0.074, 0.004), (0.018, 0.088, 0.008), (0.024, 0.094, 0.010)]
    m.add_tube_path(M["burlap"], fuse_pts, 0.0048, sectors=10)
    m.add_star3d(M["spark_hot"], 0.022, 0.0085, 0.014, points=6, pos=(0.026, 0.096, 0.012), rot=(0.4, 0.6, 0.0))
    m.add_star3d(M["imp_eye"], 0.015, 0.006, 0.010, points=6, pos=(0.026, 0.096, 0.012), rot=(-0.3, 0.1, 0.5))
    return m


def build_trophy_crown(tex: ProceduralTextureLibrary, M: Dict[str, PBRMaterial]) -> PBRMeshBuilder:
    """Faceted Jeweled Royal Gold Trophy Crown (~0.17m tall, rests at y=0.0)."""
    m = PBRMeshBuilder("trophy_crown", tex)
    # Beveled engraved-gold pedestal circlet + flared regal band
    m.add_lathe(
        M["engraved_gold"],
        [
            (0.072, 0.000), (0.074, 0.007), (0.066, 0.015), (0.062, 0.024),
            (0.064, 0.044), (0.074, 0.074), (0.070, 0.078), (0.066, 0.074),
        ],
        sectors=36, cap_bottom=True, cap_top=True, uv_scale=(3.0, 1.5),
    )
    m.add_torus(M["gold_glow"], 0.067, 0.0065, pos=(0.0, 0.022, 0.0), major_seg=36, minor_seg=12)
    m.add_torus(M["gold_glow"], 0.072, 0.0048, pos=(0.0, 0.074, 0.0), major_seg=36, minor_seg=10)
    # Plush quilted crimson velvet crown dome cap
    m.add_sphere(M["velvet_red"], 0.060, pos=(0.0, 0.062, 0.0), scale=(1.0, 0.68, 1.0), rings=14, sectors=28)

    # 8 Royal crown spires topped with champagne pearls + alternating ruby & emerald faceted gems!
    for i in range(8):
        ang = 2.0 * math.pi * i / 8.0
        cx, cz = 0.071 * math.cos(ang), 0.071 * math.sin(ang)
        m.add_crystal(M["engraved_gold"], 0.015, 0.052, sides=6, pos=(cx, 0.098, cz), rot=(0.0, -ang, 0.0))
        m.add_sphere(M["pearl"], 0.0092, pos=(cx, 0.126, cz), rings=10, sectors=14)
        gx, gz = 0.068 * math.cos(ang), 0.068 * math.sin(ang)
        m.add_crystal(M["ruby_gem"] if i % 2 == 0 else M["emerald_gem"], 0.010, 0.020, sides=6, pos=(gx, 0.048, gz))

    # Apex golden arches + radiant 3D Christmas star crest + aurora halo
    for i in range(2):
        m.add_torus(M["engraved_gold"], 0.068, 0.0045, pos=(0.0, 0.074, 0.0), rot=(-math.pi * 0.5, i * math.pi * 0.5, 0.0), major_seg=28, minor_seg=8, arc=math.pi)
    m.add_star3d(M["gold_glow"], 0.032, 0.013, 0.012, points=5, pos=(0.0, 0.156, 0.0))
    m.add_torus(M["aurora_cyan"], 0.036, 0.0022, pos=(0.0, 0.156, 0.0), rot=(0.30, 0.0, 0.18), major_seg=28, minor_seg=8)
    return m


def build_floor_ring(tex: ProceduralTextureLibrary, M: Dict[str, PBRMaterial]) -> Tuple[PBRMeshBuilder, List[List[float]]]:
    """
    Winter Eco-Arena Base (~0.66m outer diameter, open center radius 0.24m).
    Features frosted granite rune ring with engraved glowing cyan runes, snowy
    perimeter embankments, 6 miniature botanical layered frosted pine trees,
    and 4 warm glowing Victorian snow lanterns around the rim!
    """
    m = PBRMeshBuilder("floor_ring", tex)

    # Frosted carved stone rune ring (inner r=0.235, outer r=0.315, height=0.018)
    m.add_lathe(
        M["stone_rune"],
        [(0.235, 0.000), (0.315, 0.000), (0.320, 0.012), (0.310, 0.020), (0.242, 0.020), (0.235, 0.010), (0.235, 0.000)],
        sectors=56, uv_scale=(6.0, 1.0),
    )
    # Brushed-gold inner & outer curb moldings + glowing aurora energy ring
    m.add_torus(M["engraved_gold"], 0.316, 0.0085, pos=(0.0, 0.014, 0.0), scale=(1.0, 0.65, 1.0), major_seg=56, minor_seg=12)
    m.add_torus(M["aurora_cyan"], 0.240, 0.0065, pos=(0.0, 0.014, 0.0), scale=(1.0, 0.60, 1.0), major_seg=48, minor_seg=10)
    # Soft snowy drifts crowning the stone rim
    m.add_torus(M["snow"], 0.285, 0.018, pos=(0.0, 0.015, 0.0), scale=(1.0, 0.45, 1.0), major_seg=48, minor_seg=12, uv_scale=(6.0, 2.0))

    # 6 Miniature Botanical Layered Frosted Pine Trees mounted around the arena rim!
    pine_angles = [15.0, 75.0, 135.0, 195.0, 255.0, 315.0]
    for idx, deg in enumerate(pine_angles):
        ang = math.radians(deg)
        r = 0.292
        px, pz = r * math.cos(ang), r * math.sin(ang)
        h = 0.125 if idx % 2 == 0 else 0.098
        tips = m.add_realistic_pine_tree(M["bark"], M["pine_frond"], pos=(px, 0.018, pz), height=h, base_radius=h * 0.34, tiers=5, seed=500 + idx * 17)
        for t_i in range(0, len(tips), 6):
            m.add_sphere(M["lantern_amber"], 0.0024, pos=tips[t_i], rings=5, sectors=8)
        # Small frosted rock beside each tree
        m.add_sphere(M["stone"], 1.0, pos=(px * 0.96, 0.022, pz * 0.96), scale=(0.020, 0.012, 0.018), rings=7, sectors=10)

    # 4 Warm Glowing Wrought-Iron Victorian Snow Lanterns at cardinal/diagonal points!
    lantern_bulbs: List[List[float]] = []
    for deg in (45.0, 165.0, 225.0, 345.0):
        ang = math.radians(deg)
        lx, lz = 0.285 * math.cos(ang), 0.285 * math.sin(ang)
        bulb = m.add_victorian_lantern(M["iron"], M["lantern_amber"], M["snow"], pos=(lx, 0.018, lz), scale=0.88)
        lantern_bulbs.append([round(v, 4) for v in bulb])

    return m, lantern_bulbs


def main() -> None:
    here = os.path.dirname(os.path.abspath(__file__))
    project_root = os.path.dirname(here)
    src_models_dir = os.path.join(here, "models")
    app_models_dir = os.path.join(project_root, "app", "app", "src", "main", "assets", "models")
    src_env = os.path.join(here, "envmaps", "holiday_studio.hdr")
    app_env = os.path.join(project_root, "app", "app", "src", "main", "assets", "envmaps", "holiday_studio.hdr")
    os.makedirs(src_models_dir, exist_ok=True)
    os.makedirs(app_models_dir, exist_ok=True)
    os.makedirs(os.path.dirname(app_env), exist_ok=True)

    generate_holiday_hdr(src_env)
    shutil.copy2(src_env, app_env)

    tex = ProceduralTextureLibrary()
    M = make_materials()
    floor_builder, lantern_bulbs = build_floor_ring(tex, M)

    builders: List[Tuple[str, PBRMeshBuilder]] = [
        ("aurora_portal.glb", build_aurora_portal(tex, M)),
        ("santa_sleigh.glb", build_santa_sleigh(tex, M)),
        ("gift_box_red.glb", _build_gift_box("gift_box_red", 0.098, M["wrap_r"], M["ribbon_gold"], M["gold_glow"], tex, M, vip_star=False)),
        ("gift_box_gold.glb", _build_gift_box("gift_box_gold", 0.108, M["engraved_gold"], M["ribbon_red"], M["gold_glow"], tex, M, vip_star=True)),
        ("gift_lid_burst.glb", build_gift_lid_burst(tex, M)),
        ("candy_cane.glb", build_candy_cane(tex, M)),
        ("bomb_snow_imp.glb", build_bomb_snow_imp(tex, M)),
        ("trophy_crown.glb", build_trophy_crown(tex, M)),
        ("floor_ring.glb", floor_builder),
    ]

    total_tris = 0
    total_bytes = 0
    manifest: dict = {
        "envmap": "envmaps/holiday_studio.hdr",
        "giftLidBurstPivot": "underside_center_origin_0_0_0",
        "floorRingLanternBulbsLocal": lantern_bulbs,
        "models": {},
    }

    print(f"=== Santa Drop Rush V3: Generating {len(builders)} High-Poly PBR-Textured .glb Models ===")
    for filename, builder in builders:
        src_path = os.path.join(src_models_dir, filename)
        app_path = os.path.join(app_models_dir, filename)
        tris, nbytes, bounds = builder.export_glb(src_path)
        shutil.copy2(src_path, app_path)
        total_tris += tris
        total_bytes += nbytes
        manifest["models"][filename] = {"tris": tris, "bytes": nbytes, "bounds": bounds}
        print(f"  [OK] {filename:<24s} | {tris:6,d} tris | {nbytes / (1024 * 1024):5.2f} MB | y=[{bounds['min'][1]:+.3f}, {bounds['max'][1]:+.3f}]")

    with open(os.path.join(here, "v3_asset_manifest.json"), "w", encoding="utf-8") as mf:
        json.dump(manifest, mf, indent=2)
    print(f"Total: {len(builders)} models | {total_tris:,d} tris | {total_bytes / (1024 * 1024):.2f} MB")


if __name__ == "__main__":
    main()
