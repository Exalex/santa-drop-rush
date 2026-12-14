# 🎁 圣诞老人空投大作战 MR (Santa Drop Rush MR · V4.1)

[![PICO Spatial SDK](https://img.shields.io/badge/PICO%20Spatial%20SDK-6.3.4-00D8C8?style=flat-square)](https://developer.picoxr.com/)
[![Android API](https://img.shields.io/badge/Android%20API-35%20(arm64--v8a)-3DDC84?style=flat-square)](https://developer.android.com/)
[![Assets License](https://img.shields.io/badge/PBR%203D%20%26%20Audio-100%25%20Original%20CC0-FFD154?style=flat-square)](assets-src/)
[![Event](https://img.shields.io/badge/PICO%20x%20TRAE-圣诞空间奇境征集赛-E62E3D?style=flat-square)](#vibe-lab-metadata)

> **把真实书桌或客厅变成 30 秒高燃圣诞星阵空投战场！**  
> A high-fidelity, 100% original **Mixed Reality (`StageStyle.Mixed`)** holiday action mini-game built with **PICO Spatial SDK 6.3.4** for **PICO OS 6**. Features high-poly PBR materials with Local HDR Studio IBL, a Living Winter Eco-Arena with frosted pines & Victorian lanterns, tactile mid-air gift lid-pop unboxing, **native PICO OS 6 Spatial Glass UI**, full **Eye-Gaze (`eye_hand`) + Hand/Controller** support, and **6DoF persistent room trophies**!

### 🖼️ Live PICO OS 6 Emulator Captures (V4.1 Native Glass + `eye_hand` Eye-Gaze)

| Ready Briefing & Winter Eco-Arena | Live 30s PBR Gift Rain & Snow Imp Bomb |
| :---: | :---: |
| ![Santa Drop Rush V4.1 Ready](docs/emu_live_ready.png) | ![Santa Drop Rush V4.1 Live Gameplay](docs/emu_live_gameplay.png) |

### 🎨 3D PBR Asset Lineup Showcase

![Santa Drop Rush V4.1 3D PBR Assets Showcase](docs/showcase_preview.png)

---

## ✨ V4.1 Core Highlights / 核心亮点

- **高精度 PBR 3D 资产 + Local HDR IBL 影棚级布光**:
  - 9 个高模 PBR `.glb` 资产（`67,880` 三角面、93 张嵌入式 PNG 贴图：Albedo + Normal + ORM + Emissive + Clearcoat/Sheen/IOR）+ `1024×512` float32 Radiance HDR 环境贴图 (`envmaps/holiday_studio.hdr`)，递归绑定 `ImageBasedLightReceiverComponent` 与无黑影暖光补光，白雪与鎏金丝带通透明亮。
  - **冬日生态基座 (`floor_ring.glb`)**：由覆雪符文石环、6 棵分层拟真落雪松树与 4 盏维多利亚暖光路灯构成。
- **空中实感拆礼盒 (`gift_lid_burst.glb`) + 30 秒高燃循环**:
  - 头顶 **奥术极光星阵传送门 (`aurora_portal.glb`)** 旋转，**巴洛克红金雪橇 (`santa_sleigh.glb`)** 盘旋空投 4 类 PBR 掉落物：
    - 🎁 **绒面红格礼盒 (`gift_box_red.glb`)**：`+100` 分，接住瞬间**空中弹飞丝带盒盖** + 烟花粒子爆闪
    - 🍬 **螺旋薄荷拐杖糖 (`candy_cane.glb`)**：`+150` 分，轻晃考验手眼协同
    - ✨ **鎏金典藏礼盒 (`gift_box_gold.glb`)**：`+250` 分，大幅充能引爆 **5 秒「黄金礼盒雨 FEVER」慢动作狂欢**
    - 💣 **霜晶雪怪炸弹 (`bomb_snow_imp.glb`)**：误点 `-150` 分且连击清零；**挥手滑动拍飞反赚 `+80` 分并保连击！**
- **PICO OS 6 原生毛玻璃 UI (`Material.Regular`/`Thick`) + 全程眼手凝视 (`eye_hand`) 操控**:
  - 100% 居中不裁切的高对比度原生空间毛玻璃悬浮条（顶部精简战况胶囊 + 底部 5 枚 `>= 64dp` 对称原生眼控大按钮 + 居中开局/战绩卡），配合 `Modifier.spatialHoverEffect()` 与 `HoverEffectComponent` 享受丝滑的眼动凝视高亮 + 捏合交互。
- **6DoF 房间奖杯永久保存 (Dual-Layer Spatial Persistence)**:
  - 结算解锁 3D 圣诞奖杯（鎏金皇冠 / 黄金礼盒等），可一键投放至真实房间并**自由拖拽与双手旋转**；挂载在独立 `worldPlacedRoot` 节点下（切换 `1.0x`/`2.0x` 绝不打散），通过原子 JSON + PICO OS 6 `WorldTrackingManager` 硬件空间锚点双重持久化，重启 App 精准还原！

---

## 🎮 Controls / 操作说明

| Action / 动作 | Eye-Gaze (`eye_hand`) / 眼手凝视 | Hand / Controller Ray | Result / 效果 |
| :--- | :--- | :--- | :--- |
| **Catch & Unbox Gifts / 接礼拆盒** | Look at falling gift + Pinch | Tap / Poke / Trigger | Mid-air lid-pop animation + `+100 / +150 / +250` × Combo + 3D spatial chime |
| **Bat Snow Imp Bomb / 拍飞雪怪** | Look at Snow Imp + Pinch-Swipe | Drag / Flick across Bomb | Bats bomb away, **`+80`** bonus, preserves combo & charges FEVER |
| **Place & Arrange 3D Trophies** | Tap `奖杯` -> Look + Pinch-Drag / Rotate | Drag & Rotate placed trophy | Persists exact 6DoF room pose + optional `WorldAnchor` across restarts |
| **Scale `1x/2x` · Audio · Clean Mode** | Gaze + Pinch on bottom Glass Ornament Bar | Click `>= 64dp` native glass buttons | Smooth `1.0x`↔`2.0x` scale, toggle 48kHz audio, or hide HUD for clean POV video |

---

## 🎨 100% Original Procedural Assets (CC0 1.0)

Generated deterministically from scripts inside [`assets-src/`](assets-src/) and validated via [`assets-src/validate_assets.py`](assets-src/validate_assets.py):

- **9 High-Poly PBR `.glb` Models** (`67,880` tris, 93 embedded PNG maps) + **`envmaps/holiday_studio.hdr`** (`1024×512` float32 Radiance HDR):
  `aurora_portal.glb`, `santa_sleigh.glb`, `gift_box_red.glb`, `gift_box_gold.glb`, `gift_lid_burst.glb`, `candy_cane.glb`, `bomb_snow_imp.glb`, `trophy_crown.glb`, `floor_ring.glb`
- **9 Spatial 48kHz 16-bit WAV Audio Files**:
  - Stereo looping BGM (`ChannelAudioComponent`): `bgm_rush.wav`
  - 8 Mono HRTF point-source SFX (`ObjectAudioComponent`): `sfx_catch_1..3.wav`, `sfx_gold_gift.wav`, `sfx_bomb_hit.wav`, `sfx_fever_start.wav`, `sfx_round_end.wav`, `sfx_ui_click.wav`
- **Layered 1024×1024 Spatial Icons** (`icon_bg.png`, `icon_fg.png`, `icon_3d_layer_*`, `icon_3d_sdf_*`)

---

## 🛠️ Build & Test Instructions / 构建与测试

```powershell
# 1. Activate isolated toolchain (JDK 21, Android SDK API 35, Gradle, pico-cli)
. d:\workspace\antiWorkspace\picoApp\env\activate.ps1

# 2. Validate assets
python d:\workspace\antiWorkspace\picoApp\projects\santa-drop-rush\assets-src\validate_assets.py

# 3. Run 6 JVM unit tests & build Release / Debug APK (Gradle root = repo root)
Set-Location d:\workspace\antiWorkspace\picoApp\projects\santa-drop-rush
.\gradlew.bat testDebugUnitTest assembleRelease --no-daemon

# 4. Install onto PICO OS 6 headset / emulator
.\gradlew.bat assembleDebug --no-daemon
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

---

## 🚀 Vibe Lab Metadata

- **Package**: `com.picoapp.santadroprush`
- **Event Tag**: `参加「圣诞空间奇境」征集赛`
- **Stack**: Android Spatial (`com.pico.spatial:bom:6.3.4`), Kotlin 2.1.20, PICO OS 6 Native Spatial Glass UI, `eye_hand` Eye-Gaze, `WorldTrackingManager` 6DoF Persistence, 100% offline MR.
