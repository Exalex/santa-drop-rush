package com.picoapp.santadroprush.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.ToggleButton
import com.pico.spatial.ui.foundation.content.AttachmentPanelStyle
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialRotateGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.pico.spatial.ui.platform.Material
import com.pico.spatial.ui.platform.MaterialHighlight
import com.picoapp.santadroprush.engine.ArenaScaleMode
import com.picoapp.santadroprush.engine.GamePhase
import com.picoapp.santadroprush.engine.GameSnapshot
import com.picoapp.santadroprush.engine.HolidayRank
import com.picoapp.santadroprush.scene.RushSceneController
import java.util.Locale

// High-contrast ink palette calibrated for PICO OS 6 daytime frosted glass (`Material.Regular` / `Thick`)
private val InkPrimary = Color(0xFF141824)
private val InkSecondary = Color(0xFF3E485C)
private val AccentGoldDeep = Color(0xFF8A5300)
private val AccentTealDeep = Color(0xFF0A6A7A)
private val AccentCrimsonDeep = Color(0xFFB81D3A)
private val AccentEmeraldDeep = Color(0xFF0D6E52)
private val SubtleGlassTint = Color(0x16141824)
private val TrackTint = Color(0x28141824)
private val CtaTextWhite = Color(0xFFFFFFFF)

/**
 * VisionOS / PICO OS 6 native Spatial Glass panel styles (NO double-stacked `Modifier.backgroundMaterial`,
 * automatic native specular rim highlights!).
 */
private val NativeGlassPillStyle = AttachmentPanelStyle(
    backgroundMaterial = Material.Regular,
    cornerRadius = 40.dp,
    highlight = MaterialHighlight.Automatic,
)

private val NativeGlassCardStyle = AttachmentPanelStyle(
    backgroundMaterial = Material.Thick,
    cornerRadius = 32.dp,
    highlight = MaterialHighlight.Automatic,
)

/**
 * Root V4.1 MR Spatial Stage for **《圣诞老人空投大作战 MR》（Santa Drop Rush MR V4.1）**.
 *
 * - **Centered VisionOS / PICO OS 6 Native Spatial Glass UI with High-Contrast Dark Ink**:
 *   1. Top Compact Telemetry Glass Pill (`x = 0.0`, score · timer · combo · FEVER bar · high score)
 *   2. Bottom Symmetric Glass Ornament Bar (`x = 0.0, y = 1.08m`, 5 large `>= 64dp` native Eye-Gaze buttons, 100% in-frame)
 *   3. Center-Front Elevated Glass Start / 30s Rank Card (`x = 0.0`, disabled during active play)
 * - **100% First-Class Eye-Gaze (`eye_hand`) + Hand/Controller Support**:
 *   - Native `PicoTheme` `Button` & `ToggleButton` (`height >= 64.dp`, `>= 12.dp` spacing, `spatialHoverEffect`)
 *   - 3 independent spatial gesture blocks on `SpatialView` (`Tap` + `Drag` + `Rotate`)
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
            // 1. Centered Top Compact Telemetry Glass Pill
            AttachmentPanel(
                id = RushSceneController.ATTACHMENT_TOP_HUD_ID,
                style = NativeGlassPillStyle,
            ) {
                PicoTheme {
                    TopTelemetryGlassPill(snap = snapshot)
                }
            }

            // 2. Centered Bottom VisionOS Glass Ornament Action Bar (100% inside neutral eye-level FOV)
            AttachmentPanel(
                id = RushSceneController.ATTACHMENT_BOTTOM_BAR_ID,
                style = NativeGlassPillStyle,
            ) {
                PicoTheme {
                    BottomGlassOrnamentBar(
                        snap = snapshot,
                        onStartOrRestart = { controller.startRound() },
                        onToggleScale = { controller.toggleScaleMode() },
                        onSpawnTrophy = { controller.spawnTrophyIntoRoom() },
                        onToggleSound = { controller.toggleSound() },
                        onToggleCleanMode = { controller.toggleCleanRecordMode() },
                    )
                }
            }

            // 3. Centered Elevated Glass Start Briefing / 30s Spatial Rank Card
            AttachmentPanel(
                id = RushSceneController.ATTACHMENT_CENTER_CARD_ID,
                style = NativeGlassCardStyle,
            ) {
                PicoTheme {
                    CenterGlassStageCard(
                        snap = snapshot,
                        onStartOrReplay = { controller.startRound() },
                        onDeployTrophy = { controller.spawnTrophyIntoRoom() },
                    )
                }
            }
        },
    ) { content, attachments ->
        controller.initialize(content, attachments)
    }
}

@Composable
private fun TopTelemetryGlassPill(
    snap: GameSnapshot,
) {
    Column(
        modifier = Modifier
            .width(680.dp)
            .background(Color.Transparent)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TelemetryDatum(
                label = "得分",
                value = snap.score.toString(),
                accent = AccentGoldDeep,
            )

            val timerColor = if (snap.phase == GamePhase.PLAYING && snap.timeRemainingSec <= 5.0f) {
                AccentCrimsonDeep
            } else {
                InkPrimary
            }
            TelemetryDatum(
                label = "倒计时",
                value = String.format(Locale.US, "%.1fs", snap.timeRemainingSec),
                accent = timerColor,
            )

            val multLabel = if (snap.combo >= 2) "${snap.combo}连击" else "倍率"
            TelemetryDatum(
                label = multLabel,
                value = String.format(Locale.US, "×%.1f", snap.comboMultiplier),
                accent = if (snap.isFeverActive) AccentGoldDeep else AccentTealDeep,
            )

            TelemetryDatum(
                label = "最高 / 奖杯",
                value = "${snap.highScore} · ${snap.placedTrophyCount}",
                accent = InkPrimary,
            )
        }

        // High-Contrast FEVER Charge & Live Telemetry Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (snap.isFeverActive) {
                    String.format(Locale.US, "黄金礼盒雨 %.1fs", snap.feverRemainingSec)
                } else {
                    "FEVER ${(snap.feverCharge * 100).toInt()}%"
                },
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (snap.isFeverActive) AccentGoldDeep else AccentTealDeep,
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(TrackTint),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(snap.feverCharge.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                if (snap.isFeverActive) {
                                    listOf(AccentGoldDeep, AccentCrimsonDeep, AccentGoldDeep)
                                } else {
                                    listOf(AccentTealDeep, AccentGoldDeep)
                                },
                            ),
                        ),
                )
            }
            Text(
                text = if (snap.lastPopupPoints.isNotEmpty()) snap.lastPopupPoints else snap.lastFeedbackText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (snap.lastFeedbackPositive) InkPrimary else AccentCrimsonDeep,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TelemetryDatum(
    label: String,
    value: String,
    accent: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = InkSecondary,
        )
        Text(
            text = value,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            color = accent,
        )
    }
}

@Composable
private fun BottomGlassOrnamentBar(
    snap: GameSnapshot,
    onStartOrRestart: () -> Unit,
    onToggleScale: () -> Unit,
    onSpawnTrophy: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleCleanMode: () -> Unit,
) {
    Row(
        modifier = Modifier
            .width(680.dp)
            .background(Color.Transparent)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (snap.cleanRecordMode) {
            Button(
                onClick = onToggleCleanMode,
                modifier = Modifier
                    .width(240.dp)
                    .height(64.dp)
                    .spatialHoverEffect(),
            ) {
                Text(
                    text = "恢复显示面板",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = InkPrimary,
                )
            }
            return
        }

        // 1. Primary Play / Replay Action (crimson pill + crisp white text)
        Button(
            onClick = onStartOrRestart,
            colors = ButtonDefaults.buttonColors(
                containerColor = AccentCrimsonDeep,
                contentColor = CtaTextWhite,
            ),
            modifier = Modifier
                .weight(1.15f)
                .height(64.dp)
                .spatialHoverEffect(),
        ) {
            Text(
                text = if (snap.phase == GamePhase.PLAYING) "重开" else "开始",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = CtaTextWhite,
            )
        }

        // 2. Arena Scale Toggle (1.0x <-> 2.0x)
        ToggleButton(
            checked = snap.scaleMode == ArenaScaleMode.ROOM_SCALE,
            onCheckedChange = { onToggleScale() },
            modifier = Modifier
                .weight(1f)
                .height(64.dp)
                .spatialHoverEffect(),
        ) {
            Text(
                text = if (snap.scaleMode == ArenaScaleMode.ROOM_SCALE) "尺度 2x" else "尺度 1x",
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                color = InkPrimary,
            )
        }

        // 3. Spawn Persistent 6DoF 3D Trophy into Room
        Button(
            onClick = onSpawnTrophy,
            modifier = Modifier
                .weight(1f)
                .height(64.dp)
                .spatialHoverEffect(),
        ) {
            Text(
                text = "奖杯",
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                color = InkPrimary,
            )
        }

        // 4. Spatial Audio Toggle
        ToggleButton(
            checked = snap.soundEnabled,
            onCheckedChange = { onToggleSound() },
            modifier = Modifier
                .weight(1f)
                .height(64.dp)
                .spatialHoverEffect(),
        ) {
            Text(
                text = if (snap.soundEnabled) "音效" else "静音",
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                color = InkPrimary,
            )
        }

        // 5. Clean Screenshot / Record Mode
        Button(
            onClick = onToggleCleanMode,
            modifier = Modifier
                .weight(1f)
                .height(64.dp)
                .spatialHoverEffect(),
        ) {
            Text(
                text = "纯净",
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                color = InkPrimary,
            )
        }
    }
}

@Composable
private fun CenterGlassStageCard(
    snap: GameSnapshot,
    onStartOrReplay: () -> Unit,
    onDeployTrophy: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(540.dp)
            .background(Color.Transparent)
            .padding(horizontal = 30.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (snap.phase == GamePhase.ROUND_OVER) {
            val rank = snap.rank
            val badgeColor = when (rank) {
                HolidayRank.S -> AccentGoldDeep
                HolidayRank.A -> AccentTealDeep
                HolidayRank.B -> AccentEmeraldDeep
                HolidayRank.C -> InkPrimary
            }

            Text(
                text = "30 秒圣诞空投结算",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = InkSecondary,
            )
            Text(
                text = rank.titleZh,
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                color = badgeColor,
                textAlign = TextAlign.Center,
            )
            Text(
                text = rank.subtitleZh,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = InkPrimary,
                textAlign = TextAlign.Center,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(SubtleGlassTint)
                    .padding(vertical = 14.dp, horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                RankStatCell("本局得分", snap.score.toString(), AccentGoldDeep)
                RankStatCell("最高连击", "${snap.maxCombo}×", AccentTealDeep)
                RankStatCell("拆礼总数", "${snap.giftsCaught}", InkPrimary)
                RankStatCell("击飞雪怪", "${snap.bombsBatted}", AccentEmeraldDeep)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Button(
                    onClick = onDeployTrophy,
                    modifier = Modifier
                        .weight(1f)
                        .height(66.dp)
                        .spatialHoverEffect(),
                ) {
                    Text(
                        text = "投放 3D 奖杯",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = InkPrimary,
                    )
                }

                Button(
                    onClick = onStartOrReplay,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentCrimsonDeep,
                        contentColor = CtaTextWhite,
                    ),
                    modifier = Modifier
                        .weight(1.25f)
                        .height(66.dp)
                        .spatialHoverEffect(),
                ) {
                    Text(
                        text = "再来一局",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = CtaTextWhite,
                    )
                }
            }
        } else {
            // READY Start Briefing (razor-sharp dark ink on native light frosted glass)
            Text(
                text = "圣诞老人空投大作战 MR",
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                color = AccentGoldDeep,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "眼手凝视捏合拆礼 · 挥手拍飞雪怪炸弹 · 6DoF 奖杯永存",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = InkSecondary,
                textAlign = TextAlign.Center,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(SubtleGlassTint)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BriefingRow("红礼盒 +100 · 拐杖糖 +150", "凝视捏合即时弹盖拆礼", AccentTealDeep)
                BriefingRow("黄金典藏盒 +250", "充能引爆 5 秒黄金礼盒雨", AccentGoldDeep)
                BriefingRow("雪怪炸弹 -150", "滑动拍飞反赚 +80 保连击", AccentCrimsonDeep)
            }

            Spacer(modifier = Modifier.height(2.dp))

            Button(
                onClick = onStartOrReplay,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentCrimsonDeep,
                    contentColor = CtaTextWhite,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(70.dp)
                    .spatialHoverEffect(),
            ) {
                Text(
                    text = if (snap.assetsReady) "开启30秒空投大作战" else "开启30秒空投大作战（载入中）",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = CtaTextWhite,
                )
            }
        }
    }
}

@Composable
private fun BriefingRow(left: String, right: String, accent: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = left,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            color = accent,
        )
        Text(
            text = right,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = InkPrimary,
        )
    }
}

@Composable
private fun RankStatCell(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = InkSecondary)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = value, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = color)
    }
}
