package com.picoapp.santadroprush.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.AttachmentPanelStyle
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialRotateGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import com.pico.spatial.ui.platform.Material
import com.pico.spatial.ui.platform.MaterialHighlight
import com.picoapp.santadroprush.engine.ArenaScaleMode
import com.picoapp.santadroprush.engine.GamePhase
import com.picoapp.santadroprush.engine.GameSnapshot
import com.picoapp.santadroprush.engine.HolidayRank
import com.picoapp.santadroprush.scene.RushSceneController
import java.util.Locale

private val TransparentAttachmentStyle = AttachmentPanelStyle(
    backgroundMaterial = Material.None,
    cornerRadius = 0.dp,
    highlight = MaterialHighlight.Hidden,
)

/**
 * Root V3 MR Spatial Stage for **《圣诞老人空投大作战 MR》（Santa Drop Rush MR V3）**.
 *
 * - **Zero grey rectangular windows**: every `AttachmentPanel` uses [TransparentAttachmentStyle]
 *   (`Material.None`, `MaterialHighlight.Hidden`) paired with AGSL [HoloTacticalPanel] shaders.
 * - **3 independent spatial gesture blocks** (SDK 6.3.4 mutual-exclusion rule):
 *   1. `detectSpatialTapGesture` -> catch falling gifts / bomb hazard / tap placed trophy sparkle
 *   2. `detectSpatialDragGesture` -> swipe-bat Snow Imp Bombs OR freely drag 6DoF room trophies
 *   3. `detectSpatialRotateGesture` -> freely rotate 6DoF room trophies with automatic persistence
 */
@Composable
fun SantaDropRushStage() {
    val context = LocalContext.current
    var snapshot by remember { mutableStateOf(GameSnapshot()) }

    val controller = remember {
        RushSceneController(appContext = context.applicationContext) { nextSnap ->
            snapshot = nextSnap
        }
    }

    DisposableEffect(controller) {
        onDispose {
            controller.dispose()
        }
    }

    SpatialView(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectSpatialTapGesture(context, TargetEntity.any()) { tap ->
                    controller.handleTapEntity(tap.targetEntity)
                }
            }
            .pointerInput(Unit) {
                detectSpatialDragGesture(
                    context = context,
                    targetedToEntity = TargetEntity.any(),
                    onDragEnd = { dragEnd ->
                        controller.handleDragEnd(dragEnd.targetEntity)
                    },
                ) { drag ->
                    controller.handleDragEntity(
                        target = drag.targetEntity,
                        dragDeltaX = drag.dragAmount.x,
                        dragDeltaY = drag.dragAmount.y,
                        dragDeltaZ = drag.dragAmount.z,
                    )
                }
            }
            .pointerInput(Unit) {
                detectSpatialRotateGesture(
                    context = context,
                    targetedToEntity = TargetEntity.any(),
                    onRotateEnd = { rotEnd ->
                        controller.handleRotateEnd(rotEnd.targetEntity)
                    },
                ) { rot ->
                    controller.handleRotateEntity(
                        target = rot.targetEntity,
                        rotationQuat = rot.rotation.toQuaternion(),
                    )
                }
            },
        attachments = {
            // 1. Left-Flank Eye-Level Sci-Fi Tactical Battle Visor (borderless transparent!)
            AttachmentPanel(
                id = RushSceneController.ATTACHMENT_HUD_ID,
                style = TransparentAttachmentStyle,
            ) {
                Box(modifier = Modifier.background(Color.Transparent)) {
                    if (snapshot.cleanRecordMode) {
                        CleanHoloOrb(
                            onRestoreHud = { controller.toggleCleanRecordMode() },
                        )
                    } else {
                        TacticalBattleVisor(
                            snap = snapshot,
                            onToggleScale = { controller.toggleScaleMode() },
                            onToggleSound = { controller.toggleSound() },
                            onToggleCleanMode = { controller.toggleCleanRecordMode() },
                            onSpawnTrophy = { controller.spawnTrophyIntoRoom() },
                            onRestart = { controller.startRound() },
                        )
                    }
                }
            }

            // 2. Center-Front Eye-Level Star-Array Briefing / 30s Spatial Rank Visor
            AttachmentPanel(
                id = RushSceneController.ATTACHMENT_CENTER_CARD_ID,
                style = TransparentAttachmentStyle,
            ) {
                Box(modifier = Modifier.background(Color.Transparent)) {
                    when (snapshot.phase) {
                        GamePhase.READY -> {
                            StarArrayBriefingVisor(
                                snap = snapshot,
                                onStart = { controller.startRound() },
                            )
                        }

                        GamePhase.ROUND_OVER -> {
                            HolidayRankVisor(
                                snap = snapshot,
                                onReplay = { controller.startRound() },
                                onDeployTrophy = { controller.spawnTrophyIntoRoom() },
                            )
                        }

                        GamePhase.PLAYING -> {
                            Spacer(modifier = Modifier.width(1.dp).height(1.dp))
                        }
                    }
                }
            }
        },
    ) { content, attachments ->
        controller.initialize(content, attachments)
    }
}

@Composable
private fun TacticalBattleVisor(
    snap: GameSnapshot,
    onToggleScale: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleCleanMode: () -> Unit,
    onSpawnTrophy: () -> Unit,
    onRestart: () -> Unit,
) {
    HoloTacticalPanel(
        modifier = Modifier.width(386.dp),
        isFever = snap.isFeverActive,
        chamferDp = 24.dp,
        contentPaddingHorizontal = 22.dp,
        contentPaddingVertical = 20.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top Telemetry Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "STAR-ARRAY // TACTICAL HUD",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (snap.isFeverActive) HoloPalette.Gold else HoloPalette.Cyan,
                    )
                    Text(
                        text = "圣诞星阵 · 实时战况",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = HoloPalette.TextBright,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "BEST ${snap.highScore}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = HoloPalette.Gold,
                    )
                    Text(
                        text = "展藏 ${snap.placedTrophyCount} 座",
                        fontSize = 12.sp,
                        color = HoloPalette.TextSub,
                    )
                }
            }

            // Score + Combo Multiplier Holographic Readout
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0x3D040D1E))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "SCORE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = HoloPalette.TextSub,
                    )
                    Text(
                        text = snap.score.toString(),
                        fontSize = 36.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = HoloPalette.Gold,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    val multText = String.format(Locale.US, "×%.1f", snap.comboMultiplier)
                    Text(
                        text = if (snap.combo >= 2) "${snap.combo} COMBO" else "MULTIPLIER",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (snap.isFeverActive) HoloPalette.Gold else HoloPalette.Cyan,
                    )
                    Text(
                        text = multText,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (snap.isFeverActive) HoloPalette.Gold else HoloPalette.Cyan,
                    )
                }
            }

            // Dual Radial Arc Telemetry Gauges: Countdown Ring + Fever Star-Array Ring
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val timerProgress = (snap.timeRemainingSec / 30.0f).coerceIn(0f, 1f)
                val timerAccent = if (snap.phase == GamePhase.PLAYING && snap.timeRemainingSec <= 5.0f) {
                    HoloPalette.Crimson
                } else {
                    HoloPalette.Cyan
                }
                HoloArcGauge(
                    progress = timerProgress,
                    centerValue = String.format(Locale.US, "%.1f", snap.timeRemainingSec),
                    caption = "SEC 倒计时",
                    accent = timerAccent,
                    sizeDp = 122.dp,
                )
                HoloArcGauge(
                    progress = snap.feverCharge,
                    centerValue = if (snap.isFeverActive) {
                        String.format(Locale.US, "%.1fs", snap.feverRemainingSec)
                    } else {
                        "${(snap.feverCharge * 100).toInt()}%"
                    },
                    caption = if (snap.isFeverActive) "FEVER 狂欢" else "星辉充能",
                    accent = if (snap.isFeverActive) HoloPalette.Gold else HoloPalette.Violet,
                    sizeDp = 122.dp,
                )
            }

            // Live Score Popup & Telemetry Feed
            val feedAccent = when {
                snap.isFeverActive -> HoloPalette.Gold
                snap.lastFeedbackPositive -> HoloPalette.Cyan
                else -> HoloPalette.Crimson
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0x48050E22))
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (snap.lastPopupPoints.isNotEmpty()) {
                    Text(
                        text = snap.lastPopupPoints,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = HoloPalette.Gold,
                    )
                }
                Text(
                    text = snap.lastFeedbackText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = feedAccent,
                )
            }

            // Minimalist Floating Circular Icon Orbs (ZERO flat e-commerce text buttons!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HoloIconOrb(
                    glyph = if (snap.soundEnabled) HoloGlyph.SOUND_ON else HoloGlyph.SOUND_OFF,
                    microLabel = if (snap.soundEnabled) "AUDIO" else "MUTE",
                    accessibilityLabel = if (snap.soundEnabled) "关闭音效" else "开启音效",
                    active = snap.soundEnabled,
                    accent = HoloPalette.Cyan,
                    onClick = onToggleSound,
                )
                HoloIconOrb(
                    glyph = if (snap.scaleMode == ArenaScaleMode.ROOM_SCALE) HoloGlyph.SCALE_2X else HoloGlyph.SCALE_1X,
                    microLabel = if (snap.scaleMode == ArenaScaleMode.ROOM_SCALE) "2.0X" else "1.0X",
                    accessibilityLabel = "切换视界尺寸",
                    active = snap.scaleMode == ArenaScaleMode.ROOM_SCALE,
                    accent = HoloPalette.Gold,
                    onClick = onToggleScale,
                )
                HoloIconOrb(
                    glyph = HoloGlyph.TROPHY,
                    microLabel = "摆放奖杯",
                    accessibilityLabel = "摆放奖杯到房间",
                    active = snap.placedTrophyCount > 0,
                    accent = HoloPalette.Gold,
                    onClick = onSpawnTrophy,
                )
                HoloIconOrb(
                    glyph = HoloGlyph.CLEAN_CAM,
                    microLabel = "纯净拍",
                    accessibilityLabel = "纯净录屏模式",
                    active = false,
                    accent = HoloPalette.Cyan,
                    onClick = onToggleCleanMode,
                )
                HoloIconOrb(
                    glyph = HoloGlyph.RESTART,
                    microLabel = "重开",
                    accessibilityLabel = "重新开始",
                    active = snap.phase == GamePhase.PLAYING,
                    accent = HoloPalette.Crimson,
                    onClick = onRestart,
                )
            }
        }
    }
}

@Composable
private fun StarArrayBriefingVisor(
    snap: GameSnapshot,
    onStart: () -> Unit,
) {
    HoloTacticalPanel(
        modifier = Modifier.width(536.dp),
        isFever = false,
        chamferDp = 30.dp,
        contentPaddingHorizontal = 32.dp,
        contentPaddingVertical = 26.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "PICO OS 6 // ARCANE MR BATTLE ARENA",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = HoloPalette.Cyan,
            )
            Text(
                text = "圣诞老人空投大作战 MR",
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold,
                color = HoloPalette.Gold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "极光星阵已开启 · 实时拆礼盖爆闪 · 6DoF 房间奖杯永存",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = HoloPalette.TextSub,
                textAlign = TextAlign.Center,
            )

            // Tactical Target Briefing
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0x40050E22))
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HoloRuleRow("绒面红礼盒 +100 · 拐杖糖 +150", "捏合 / 点触即时弹盖拆礼", HoloPalette.Cyan)
                HoloRuleRow("鎏金典藏盒 +250", "充能引爆 5 秒黄金礼盒雨 FEVER", HoloPalette.Gold)
                HoloRuleRow("霜晶雪怪弹 -150", "挥手划飞反赚 +80 保连击", HoloPalette.Violet)
            }

            // Rotating Xianxia Star-Compass Energy Orb Primary CTA
            StarCompassActionOrb(
                title = "开启30秒空投大作战",
                subtitle = if (snap.assetsReady) {
                    "ACTIVATE STAR-ARRAY · HIGH SCORE ${snap.highScore}"
                } else {
                    "星阵资产载入中... 点击可预约自动开局"
                },
                accent = HoloPalette.Gold,
                coreAccent = HoloPalette.Crimson,
                onClick = onStart,
            )
        }
    }
}

@Composable
private fun HolidayRankVisor(
    snap: GameSnapshot,
    onReplay: () -> Unit,
    onDeployTrophy: () -> Unit,
) {
    val rank = snap.rank
    val badgeColor = when (rank) {
        HolidayRank.S -> HoloPalette.Gold
        HolidayRank.A -> HoloPalette.Cyan
        HolidayRank.B -> HoloPalette.Emerald
        HolidayRank.C -> HoloPalette.GoldWarm
    }

    HoloTacticalPanel(
        modifier = Modifier.width(552.dp),
        isFever = rank == HolidayRank.S,
        chamferDp = 30.dp,
        contentPaddingHorizontal = 32.dp,
        contentPaddingVertical = 26.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "MISSION COMPLETE // 30S TELEMETRY REPORT",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = HoloPalette.Cyan,
            )
            Text(
                text = rank.titleZh,
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold,
                color = badgeColor,
                textAlign = TextAlign.Center,
            )
            Text(
                text = rank.subtitleZh,
                fontSize = 16.sp,
                color = HoloPalette.TextBright,
                textAlign = TextAlign.Center,
            )

            // Telemetry Stats Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0x48050E22))
                    .padding(vertical = 14.dp, horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                HoloStatBlock("本局得分", snap.score.toString(), HoloPalette.Gold)
                HoloStatBlock("最高连击", "${snap.maxCombo}×", HoloPalette.Cyan)
                HoloStatBlock("拆礼总数", "${snap.giftsCaught}", HoloPalette.TextBright)
                HoloStatBlock("击飞霜魔", "${snap.bombsBatted}", HoloPalette.Emerald)
            }

            // Room Trophy Unlock Prompt (draggable & 6DoF persistent!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0x3D1C1404))
                    .semantics(mergeDescendants = true) {
                        contentDescription = "在房间摆放解锁奖杯"
                        role = Role.Button
                    }
                    .clickable(onClick = onDeployTrophy)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "解锁 3D 奖杯：${snap.lastUnlockedTrophy.titleZh}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = HoloPalette.Gold,
                    )
                    Text(
                        text = "点击投放至房间，可自由拖拽旋转并永久保存 6DoF 坐标",
                        fontSize = 12.sp,
                        color = HoloPalette.TextSub,
                    )
                }
                Text(
                    text = "+ 投放",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = HoloPalette.Cyan,
                )
            }

            StarCompassActionOrb(
                title = "开启30秒空投大作战",
                subtitle = "1-TAP REPLAY · 累计解锁 ${snap.totalTrophiesUnlocked} 座奖杯",
                accent = badgeColor,
                coreAccent = HoloPalette.Crimson,
                onClick = onReplay,
            )
        }
    }
}

@Composable
private fun HoloRuleRow(title: String, detail: String, accent: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
        )
        Text(
            text = detail,
            fontSize = 14.sp,
            color = HoloPalette.TextBright,
        )
    }
}

@Composable
private fun HoloStatBlock(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, fontSize = 12.sp, color = HoloPalette.TextSub)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = value, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = color)
    }
}

@Composable
private fun CleanHoloOrb(
    onRestoreHud: () -> Unit,
) {
    HoloIconOrb(
        glyph = HoloGlyph.CLEAN_CAM,
        microLabel = "恢复HUD",
        accessibilityLabel = "恢复显示 HUD",
        active = true,
        accent = HoloPalette.Cyan,
        onClick = onRestoreHud,
    )
}
