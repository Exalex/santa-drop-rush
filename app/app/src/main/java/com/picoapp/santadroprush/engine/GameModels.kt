package com.picoapp.santadroprush.engine

/**
 * Pure-JVM 3D vector so the gameplay engine & unit tests run cleanly without Android/native deps.
 */
data class Vec3(
    val x: Float,
    val y: Float,
    val z: Float,
) {
    companion object {
        val ZERO = Vec3(0f, 0f, 0f)
    }
}

/**
 * Pure-JVM quaternion for durable 6DoF room pose persistence.
 */
data class Quat4(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val w: Float = 1f,
) {
    companion object {
        val IDENTITY = Quat4(0f, 0f, 0f, 1f)
    }
}

enum class GamePhase {
    READY,
    PLAYING,
    ROUND_OVER,
}

enum class TrophyKind(
    val titleZh: String,
    val defaultWorldScale: Float,
) {
    ROYAL_CROWN("鎏金圣诞皇冠", 1.55f),
    GOLD_GIFT("黄金典藏礼盒", 1.70f),
    RED_GIFT("绒面格纹礼盒", 1.70f),
    CANDY_CANE("星辉拐杖糖", 1.65f);

    companion object {
        fun fromRank(rank: HolidayRank): TrophyKind = when (rank) {
            HolidayRank.S -> ROYAL_CROWN
            HolidayRank.A -> GOLD_GIFT
            HolidayRank.B -> RED_GIFT
            HolidayRank.C -> CANDY_CANE
        }

        fun fromNameOrNull(name: String): TrophyKind? =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}

/**
 * Durable 6DoF world-anchored room trophy record persisted in `context.filesDir` JSON
 * and optionally paired with a hardware PICO OS 6 `WorldAnchor` UUID.
 */
data class PlacedTrophyRecord(
    val id: String,
    val kind: TrophyKind,
    val position: Vec3,
    val rotation: Quat4 = Quat4.IDENTITY,
    val scale: Float = kind.defaultWorldScale,
    val anchorUuid: String? = null,
)

/**
 * Root persisted state surviving app restarts and 6DoF walking.
 */
data class PersistedRoomState(
    val highScore: Int = 0,
    val totalRoundsCompleted: Int = 0,
    val totalTrophiesUnlocked: Int = 0,
    val placedTrophies: List<PlacedTrophyRecord> = emptyList(),
)

/**
 * Arena scale presets in PICO OS 6 `DefaultStage` floor-referenced coordinates (`y = 0` = floor,
 * seated/standing eye height ~`1.35m–1.45m`).
 */
enum class ArenaScaleMode(
    val scaleFactor: Float,
    val worldScale: Float,
    val labelZh: String,
    val anchorOffset: Vec3,
) {
    TABLETOP(
        scaleFactor = 1.0f,
        worldScale = 1.90f,
        labelZh = "星阵标准 1.0x",
        anchorOffset = Vec3(0f, 1.12f, -1.65f),
    ),
    ROOM_SCALE(
        scaleFactor = 2.0f,
        worldScale = 2.85f,
        labelZh = "全屋星穹 2.0x",
        anchorOffset = Vec3(0f, 1.18f, -2.35f),
    ),
}

enum class DropItemType(
    val basePoints: Int,
    val feverGain: Float,
    val hitRadiusMeters: Float,
    val displayLabelZh: String,
) {
    GIFT_RED(
        basePoints = 100,
        feverGain = 0.16f,
        hitRadiusMeters = 0.095f,
        displayLabelZh = "圣诞红礼盒",
    ),
    GIFT_GOLD(
        basePoints = 250,
        feverGain = 0.30f,
        hitRadiusMeters = 0.105f,
        displayLabelZh = "黄金典藏礼盒",
    ),
    CANDY_CANE(
        basePoints = 150,
        feverGain = 0.22f,
        hitRadiusMeters = 0.095f,
        displayLabelZh = "薄荷拐杖糖",
    ),
    BOMB_SNOW_IMP(
        basePoints = -150,
        feverGain = -0.25f,
        hitRadiusMeters = 0.098f,
        displayLabelZh = "捣蛋雪怪炸弹",
    ),
}

enum class HolidayRank(
    val grade: String,
    val titleZh: String,
    val subtitleZh: String,
    val minScore: Int,
    val showsCrownTrophy: Boolean,
) {
    S(
        grade = "S",
        titleZh = "S级·圣诞拆礼战神",
        subtitleZh = "圣诞老人都抢不过你的神级手速！",
        minScore = 2800,
        showsCrownTrophy = true,
    ),
    A(
        grade = "A",
        titleZh = "A级·极光空投猎手",
        subtitleZh = "手眼协调拉满，黄金礼盒收割机！",
        minScore = 1800,
        showsCrownTrophy = true,
    ),
    B(
        grade = "B",
        titleZh = "B级·雪橇接礼达人",
        subtitleZh = "稳稳接住节日好运，再冲一把上 S 级！",
        minScore = 900,
        showsCrownTrophy = false,
    ),
    C(
        grade = "C",
        titleZh = "C级·圣诞摸鱼新兵",
        subtitleZh = "别被雪怪炸弹骗啦，挥手拍飞它反拿加分！",
        minScore = 0,
        showsCrownTrophy = false,
    );

    companion object {
        fun fromScore(score: Int): HolidayRank = when {
            score >= S.minScore -> S
            score >= A.minScore -> A
            score >= B.minScore -> B
            else -> C
        }
    }
}

data class FallingDrop(
    val id: Long,
    val type: DropItemType,
    val position: Vec3,
    val baseX: Float,
    val baseZ: Float,
    val fallSpeedMps: Float,
    val swayAmpM: Float,
    val swayFreqHz: Float,
    val phaseRad: Float,
    val spinDegPerSec: Float,
    val yawDeg: Float = 0f,
    val ageSec: Float = 0f,
    val isBattedAway: Boolean = false,
    val batVelX: Float = 0f,
    val batVelY: Float = 0f,
    val batVelZ: Float = 0f,
)

sealed interface GameEvent {
    data class PlaySfx(val assetPath: String, val localPosition: Vec3) : GameEvent
    data class SpawnBurst(val localPosition: Vec3, val isGold: Boolean, val isBomb: Boolean) : GameEvent
    data class GiftLidPop(
        val localPosition: Vec3,
        val pointsAwarded: Int,
        val isGold: Boolean,
    ) : GameEvent
    data object FeverStarted : GameEvent
    data class RoundEnded(
        val rank: HolidayRank,
        val finalScore: Int,
        val unlockedTrophyKind: TrophyKind,
    ) : GameEvent
}

data class GameSnapshot(
    val phase: GamePhase = GamePhase.READY,
    val score: Int = 0,
    val highScore: Int = 0,
    val totalTrophiesUnlocked: Int = 0,
    val placedTrophyCount: Int = 0,
    val combo: Int = 0,
    val maxCombo: Int = 0,
    val comboMultiplier: Float = 1.0f,
    val timeRemainingSec: Float = SantaDropEngine.ROUND_DURATION_SEC,
    val feverCharge: Float = 0f,
    val isFeverActive: Boolean = false,
    val feverRemainingSec: Float = 0f,
    val giftsCaught: Int = 0,
    val goldCaught: Int = 0,
    val bombsHit: Int = 0,
    val bombsBatted: Int = 0,
    val scaleMode: ArenaScaleMode = ArenaScaleMode.TABLETOP,
    val soundEnabled: Boolean = true,
    val cleanRecordMode: Boolean = false,
    val sleighPosition: Vec3 = Vec3(0.24f, SantaDropEngine.SLEIGH_Y, 0f),
    val sleighYawDeg: Float = 0f,
    val portalYawDeg: Float = 0f,
    val activeDrops: List<FallingDrop> = emptyList(),
    val rank: HolidayRank = HolidayRank.C,
    val lastUnlockedTrophy: TrophyKind = TrophyKind.ROYAL_CROWN,
    val lastPopupPoints: String = "",
    val assetsReady: Boolean = false,
    val lastFeedbackText: String = "星阵充能中 · 正在载入高精度 PBR 3D 资产...",
    val lastFeedbackPositive: Boolean = true,
    val feedbackSeq: Long = 0L,
)
