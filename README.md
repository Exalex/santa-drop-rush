# 🎁 圣诞老人空投大作战 MR (Santa Drop Rush MR)

[![PICO Spatial SDK](https://img.shields.io/badge/PICO%20Spatial%20SDK-6.3.4-00D8C8?style=flat-square)](https://developer.picoxr.com/)
[![Android API](https://img.shields.io/badge/Android%20API-35%20(arm64--v8a)-3DDC84?style=flat-square)](https://developer.android.com/)
[![Assets License](https://img.shields.io/badge/3D%20%26%20Audio%20Assets-100%25%20Original%20CC0-FFD154?style=flat-square)](assets-src/)
[![Event](https://img.shields.io/badge/PICO%20x%20TRAE-圣诞空间奇境征集赛-E62E3D?style=flat-square)](#vibe-lab-metadata)

> **把真实书桌或客厅变成 30 秒高燃圣诞空投战场！**  
> An ultra-playable, 100% original **Mixed Reality (`StageStyle.Mixed`)** holiday action mini-game built with **PICO Spatial SDK 6.3.4** for **PICO OS 6**. Catch falling gifts from Santa's orbiting sleigh, swipe-bat away mischievous Snow Imp Bombs, ignite 5-second **Golden Gift Rain Fever**, and unlock a floating 3D Trophy Crown!

![Santa Drop Rush MR V3 High-Poly PBR Showcase](docs/showcase_preview.png)

### 📸 PICO OS 6 实机 MR 渲染画面（V3 High-Poly PBR）

| 星阵开启 · 极光传送门与巴洛克雪橇 | 30秒激战 · 丝绒礼盒空投 & 霜晶雪怪弹 |
| :---: | :---: |
| ![V3实机大厅画面](docs/v3_live_mr_lobby.jpg) | ![V3实机战斗画面](docs/v3_live_mr_action.jpg) |

---

## ✨ Core Features / 核心亮点

- **真实 MR 空间叠加 (`StageStyle.Mixed` + `UpperLimbRenderMode.Visible`)**: 保留 100% 真实房间透视与真实双手显示，零眩晕、开箱即玩。
- **30 秒高燃极速循环 (Real 30s Gameplay Loop)**:
  - 头顶 **极光传送门 (`aurora_portal.glb`)** 持续旋转，**圣诞雪橇 (`santa_sleigh.glb`)** 绕空盘旋空投 4 类交互物体：
    - 🎁 **红礼盒 (`gift_box_red.glb`)**：`+100` 分，快速叠连击
    - 🍬 **薄荷拐杖糖 (`candy_cane.glb`)**：`+150` 分，左右轻晃考验手眼协同
    - ✨ **黄金典藏礼盒 (`gift_box_gold.glb`)**：`+250` 分，大幅提升 FEVER 充能
    - 💣 **捣蛋雪怪炸弹 (`bomb_snow_imp.glb`)**：误点 `-150` 分且连击清零；**挥手/滑动拍飞反赚 `+80` 分并保连击！**
- **5 秒「黄金礼盒雨 FEVER」慢动作狂欢**: 充能满 100% 自动触发 5 秒慢动作 (`0.58x` 降落速度) + 全场零炸弹 + 80% 黄金礼盒狂降 + 动态金色点光与 GPU 烟花粒子爆发 + `1.5x` 额外加分倍率！
- **裸手手势 & 手柄射线双兼容**: 所有掉落物体均装配 `CollisionComponent` + `InteractableComponent` + `HoverEffectComponent`，采用独立双 `pointerInput` 手势块分别捕捉 `detectSpatialTapGesture` 与 `detectSpatialDragGesture`。
- **桌面微缩 `1.0x` ↔ 全屋狂欢 `2.0x` 平滑切换**: 一键无感指数插值放大至全屋等身空投场，附带**音效开关**与**纯净录屏模式（隐藏 HUD）**，轻松拍摄高质感 MR 短视频。
- **30 秒搞笑圣诞空间战绩卡 & 3D 皇冠奖杯**: 结算自动评定 `S级·圣诞拆礼战神` / `A级·极光空投猎手` / `B级·雪橇接礼达人` / `C级·圣诞摸鱼新兵`，S/A 级在桌面中央升起旋转 3D 黄金皇冠 (`trophy_crown.glb`)，支持 **1-Tap Replay** 秒开下一局！

---

## 🎮 Controls / 操作说明

| Action / 动作 | Hand Tracking (裸手手势) | PICO Controller (手柄射线) | Result / 效果 |
| :--- | :--- | :--- | :--- |
| **Catch Gifts / 接礼盒** | Pinch / Tap / Poke on falling gift | Point ray + Trigger on gift | `+100 / +150 / +250` × Combo Multiplier + 3D spatial chime |
| **Bat Snow Imp Bomb / 拍飞雪怪炸弹** | Swipe / Drag across Snow Imp Bomb | Point + Drag/Flick Snow Imp Bomb | Launches bomb away, **`+80`** bonus, keeps combo & charges FEVER |
| **Accidental Bomb Tap / 误点炸弹** | Direct tap on Snow Imp Bomb | Trigger directly on Snow Imp Bomb | `-150` pts (floored at 0) & resets combo |
| **Tabletop ↔ Room Scale** | Tap `桌面 1.0x / 全屋 2.0x` | Trigger on HUD toggle | Smoothly scales arena `1.0x` ↔ `2.0x` |
| **Clean Record Mode / 纯净录屏** | Tap `纯净录屏` | Trigger on HUD button | Hides HUD panels (leaving minimal restore pill) for clean POV video |

---

## 🎨 100% Original Procedural Assets (CC0 1.0)

Every 3D model, 48kHz spatial audio file, and 1024×1024 layered spatial icon is generated deterministically from Python scripts inside [`assets-src/`](assets-src/):

- **8 Low-Poly PBR `.glb` Models** ([`assets-src/generate_glb.py`](assets-src/generate_glb.py)) — **9,212 total triangles** (strictly under 15,000 XR 72/90Hz budget):
  `aurora_portal.glb`, `santa_sleigh.glb`, `gift_box_red.glb`, `gift_box_gold.glb`, `candy_cane.glb`, `bomb_snow_imp.glb`, `trophy_crown.glb`, `floor_ring.glb`
- **9 Spatial 48kHz 16-bit WAV Audio Files** ([`assets-src/synth_audio.py`](assets-src/synth_audio.py)):
  - Stereo looping BGM (`ChannelAudioComponent`): `bgm_rush.wav` (public-domain *Jingle Bells* festive arcade chiptune/bell arrangement)
  - 8 Mono HRTF point-source SFX (`ObjectAudioComponent`): `sfx_catch_1..3.wav`, `sfx_gold_gift.wav`, `sfx_bomb_hit.wav`, `sfx_fever_start.wav`, `sfx_round_end.wav`, `sfx_ui_click.wav`
- **Layered Spatial Icons & 3D Showcase Renderer** ([`assets-src/generate_icons.py`](assets-src/generate_icons.py), [`assets-src/render_showcase.py`](assets-src/render_showcase.py))
- **Automated Asset Validator** ([`assets-src/validate_assets.py`](assets-src/validate_assets.py))

---

## 🛠️ Build & Test Instructions / 构建与测试

### 1. Regenerate & Validate Assets (Python 3.12 + NumPy + Pillow)
```powershell
python assets-src\generate_glb.py
python assets-src\synth_audio.py
python assets-src\generate_icons.py
python assets-src\render_showcase.py
python assets-src\validate_assets.py
```

### 2. Run JVM Unit Tests & Assemble Debug APK (Windows PowerShell 5.1)
```powershell
. d:\workspace\antiWorkspace\picoApp\env\activate.ps1
cd d:\workspace\antiWorkspace\picoApp\projects\santa-drop-rush\app
.\gradlew.bat testDebugUnitTest assembleDebug
```

Built APK output:
`app/app/build/outputs/apk/debug/app-debug.apk`

Install onto connected PICO OS 6 headset:
```powershell
adb install -r app\app\build\outputs\apk\debug\app-debug.apk
```

---

## 📦 Project Structure / 目录结构

```text
santa-drop-rush/
├── assets-src/                  # 100% original procedural GLB, WAV, Icon, Showcase & Validator scripts
├── docs/
│   └── showcase_preview.png     # Multi-angle 3D showcase rendered directly from generated .glb meshes
├── app/                         # Android Spatial Gradle project (PICO Spatial SDK 6.3.4)
│   └── app/src/
│       ├── main/assets/         # Shipped .glb models & 48kHz .wav spatial audio
│       ├── main/java/com/picoapp/santadroprush/
│       │   ├── engine/          # Pure-JVM SantaDropEngine, GameModels & AssetManifest
│       │   ├── scene/           # RushSceneController (ECS, GLB cloning, GPU particles, lighting)
│       │   ├── audio/           # RushAudioController (ChannelAudio BGM + pooled ObjectAudio HRTF)
│       │   ├── ui/              # SantaDropRushStage (SpatialView, dual gestures, HUD & Rank Card)
│       │   └── platform/        # SpatialApplication & LaunchActivity
│       └── test/java/.../engine/SantaDropEngineTest.kt
├── vibelab.yaml                 # PICO Vibe Lab publishing manifest
└── README.md
```

---

## 🚀 Vibe Lab Metadata

- **Package**: `com.picoapp.santadroprush`
- **Event Tag**: `参加「圣诞空间奇境」征集赛`
- **Stack**: Android Spatial (`com.pico.spatial:bom:6.3.4`), Kotlin 2.1.20, Jetpack Compose Spatial UI, 100% offline MR (no user/room data collected).
