package com.picoapp.santadroprush.engine

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure-JVM deterministic state machine for **《圣诞老人空投大作战 MR》（Santa Drop Rush MR V3）**.
 *
 * Drives:
 * - 30-second high-tempo arcade rounds with escalating drop cadence
 * - Overhead Arcane Star-Ring Portal rotation + circling Baroque Santa Sleigh trajectory
 * - 4 PBR item archetypes (Red Tartan Gift +100, Candy Cane +150, VIP Gold Foil Gift +250, Snow Imp Bomb -150)
 * - Mid-air Gift Lid-Pop unboxing event (`GameEvent.GiftLidPop`) on every gift catch
 * - Combo multiplier ladder (1x -> 1.5x -> 2x -> 3x) + Fever 1.5x boost
 * - Fever meter -> 5-second **Golden Gift Rain Fever** (slow-mo 0.58x drop speed, zero bombs, golden rain)
 * - Swipe/bat deflection of Snow Imp Bombs (+80 bonus + combo preserve + fever charge)
 * - S / A / B / C Holiday Rank evaluation, persistent high score & room trophy reward counters
 */
class SantaDropEngine(
    private val random: Random = Random.Default,
) {
    private var phase: GamePhase = GamePhase.READY
    private var score: Int = 0
    private var highScore: Int = 0
    private var totalRoundsCompleted: Int = 0
    private var totalTrophiesUnlocked: Int = 0
    private var placedTrophyCount: Int = 0
    private var lastUnlockedTrophy: TrophyKind = TrophyKind.ROYAL_CROWN

    private var combo: Int = 0
    private var maxCombo: Int = 0
    private var timeRemainingSec: Float = ROUND_DURATION_SEC
    private var feverCharge: Float = 0f
    private var isFeverActive: Boolean = false
    private var feverRemainingSec: Float = 0f

    private var giftsCaught: Int = 0
    private var goldCaught: Int = 0
    private var bombsHit: Int = 0
    private var bombsBatted: Int = 0

    private var scaleMode: ArenaScaleMode = ArenaScaleMode.TABLETOP
    private var soundEnabled: Boolean = true
    private var cleanRecordMode: Boolean = false

    private var flightTimeSec: Float = 0f
    private var portalYawDeg: Float = 0f
    private var sleighPos: Vec3 = Vec3(SLEIGH_ORBIT_RADIUS_X, SLEIGH_Y, 0f)
    private var sleighYawDeg: Float = 0f

    private var spawnAccumulatorSec: Float = 0f
    private var nextDropId: Long = 1L
    private val drops = LinkedHashMap<Long, FallingDrop>()

    private var lastPopupPoints: String = ""
    private var lastFeedbackText: String = "星阵就绪 · 捏合拆礼，挥手拍飞雪怪！"
    private var lastFeedbackPositive: Boolean = true
    private var feedbackSeq: Long = 0L

    private val pendingEvents = ArrayList<GameEvent>()

    fun hydratePersistedStats(state: PersistedRoomState): GameSnapshot {
        highScore = max(highScore, state.highScore)
        totalRoundsCompleted = max(totalRoundsCompleted, state.totalRoundsCompleted)
        totalTrophiesUnlocked = max(totalTrophiesUnlocked, state.totalTrophiesUnlocked)
        placedTrophyCount = state.placedTrophies.size
        return snapshot()
    }

    fun updatePlacedTrophyCount(count: Int): GameSnapshot {
        placedTrophyCount = count.coerceAtLeast(0)
        return snapshot()
    }

    fun currentPersistedSummary(placedTrophies: List<PlacedTrophyRecord>): PersistedRoomState =
        PersistedRoomState(
            highScore = highScore,
            totalRoundsCompleted = totalRoundsCompleted,
            totalTrophiesUnlocked = totalTrophiesUnlocked,
            placedTrophies = placedTrophies,
        )

    fun snapshot(): GameSnapshot = GameSnapshot(
        phase = phase,
        score = score,
        highScore = highScore,
        totalTrophiesUnlocked = totalTrophiesUnlocked,
        placedTrophyCount = placedTrophyCount,
        combo = combo,
        maxCombo = maxCombo,
        comboMultiplier = currentMultiplier(),
        timeRemainingSec = timeRemainingSec,
        feverCharge = if (isFeverActive) (feverRemainingSec / FEVER_DURATION_SEC).coerceIn(0f, 1f) else feverCharge.coerceIn(0f, 1f),
        isFeverActive = isFeverActive,
        feverRemainingSec = feverRemainingSec,
        giftsCaught = giftsCaught,
        goldCaught = goldCaught,
        bombsHit = bombsHit,
        bombsBatted = bombsBatted,
        scaleMode = scaleMode,
        soundEnabled = soundEnabled,
        cleanRecordMode = cleanRecordMode,
        sleighPosition = sleighPos,
        sleighYawDeg = sleighYawDeg,
        portalYawDeg = portalYawDeg,
        activeDrops = drops.values.toList(),
        rank = HolidayRank.fromScore(score),
        lastUnlockedTrophy = lastUnlockedTrophy,
        lastPopupPoints = lastPopupPoints,
        lastFeedbackText = lastFeedbackText,
        lastFeedbackPositive = lastFeedbackPositive,
        feedbackSeq = feedbackSeq,
    )

    fun drainEvents(): List<GameEvent> {
        if (pendingEvents.isEmpty()) return emptyList()
        val copy = pendingEvents.toList()
        pendingEvents.clear()
        return copy
    }

    fun startRound(): GameSnapshot {
        phase = GamePhase.PLAYING
        score = 0
        combo = 0
        maxCombo = 0
        timeRemainingSec = ROUND_DURATION_SEC
        feverCharge = 0f
        isFeverActive = false
        feverRemainingSec = 0f
        giftsCaught = 0
        goldCaught = 0
        bombsHit = 0
        bombsBatted = 0
        lastPopupPoints = ""
        // Pre-warm accumulator so 2nd drop follows quickly (~0.33s) after starter red gift
        spawnAccumulatorSec = 0.45f
        drops.clear()
        setFeedback("星穹空投开启 · 接礼拆盒，挥手击飞雪怪！", positive = true)
        pendingEvents.add(GameEvent.PlaySfx(AssetManifest.Audio.SFX_UI_CLICK, Vec3.ZERO))
        spawnDrop(forcedType = DropItemType.GIFT_RED)
        return snapshot()
    }

    fun toggleScaleMode(): GameSnapshot {
        scaleMode = if (scaleMode == ArenaScaleMode.TABLETOP) {
            ArenaScaleMode.ROOM_SCALE
        } else {
            ArenaScaleMode.TABLETOP
        }
        pendingEvents.add(GameEvent.PlaySfx(AssetManifest.Audio.SFX_UI_CLICK, Vec3.ZERO))
        setFeedback("视界切换 · ${scaleMode.labelZh}", positive = true)
        return snapshot()
    }

    fun setScaleMode(mode: ArenaScaleMode): GameSnapshot {
        if (scaleMode != mode) {
            scaleMode = mode
            pendingEvents.add(GameEvent.PlaySfx(AssetManifest.Audio.SFX_UI_CLICK, Vec3.ZERO))
        }
        return snapshot()
    }

    fun toggleSound(): GameSnapshot {
        soundEnabled = !soundEnabled
        if (soundEnabled) {
            pendingEvents.add(GameEvent.PlaySfx(AssetManifest.Audio.SFX_UI_CLICK, Vec3.ZERO))
        }
        return snapshot()
    }

    fun toggleCleanRecordMode(): GameSnapshot {
        cleanRecordMode = !cleanRecordMode
        pendingEvents.add(GameEvent.PlaySfx(AssetManifest.Audio.SFX_UI_CLICK, Vec3.ZERO))
        return snapshot()
    }

    /**
     * Advances simulation by [deltaSec] seconds (clamped for stability).
     */
    fun tick(deltaSec: Float): GameSnapshot {
        val dt = deltaSec.coerceIn(0f, MAX_DT_SEC)
        if (dt <= 0f) return snapshot()

        val orbitSpeed = if (isFeverActive) 2.25f else if (phase == GamePhase.PLAYING) 1.55f else 0.90f
        flightTimeSec += dt * orbitSpeed
        portalYawDeg = (portalYawDeg + dt * (if (isFeverActive) 78f else 28f)) % 360f
        updateSleighOrbit()

        if (phase != GamePhase.PLAYING) {
            return snapshot()
        }

        timeRemainingSec = (timeRemainingSec - dt).coerceAtLeast(0f)
        if (timeRemainingSec <= 0f) {
            finishRound()
            return snapshot()
        }

        if (isFeverActive) {
            feverRemainingSec = (feverRemainingSec - dt).coerceAtLeast(0f)
            if (feverRemainingSec <= 0f) {
                isFeverActive = false
                feverCharge = 0f
                setFeedback("星辉礼盒雨结束 · 继续连击充能！", positive = true)
            }
        }

        val elapsedSec = ROUND_DURATION_SEC - timeRemainingSec
        val interval = currentSpawnIntervalSec(elapsedSec)
        spawnAccumulatorSec += dt
        while (spawnAccumulatorSec >= interval && drops.size < MAX_CONCURRENT_DROPS) {
            spawnAccumulatorSec -= interval
            spawnDrop()
        }

        val speedScale = if (isFeverActive) FEVER_FALL_SPEED_SCALE else 1.0f
        val toRemove = ArrayList<Long>()
        for ((id, item) in drops) {
            val nextAge = item.ageSec + dt
            val updated = if (item.isBattedAway) {
                val nx = item.position.x + item.batVelX * dt
                val ny = item.position.y + item.batVelY * dt - 1.4f * dt * dt
                val nz = item.position.z + item.batVelZ * dt
                item.copy(
                    position = Vec3(nx, ny, nz),
                    yawDeg = (item.yawDeg + 540f * dt) % 360f,
                    ageSec = nextAge,
                )
            } else {
                val swayX = sin(nextAge * item.swayFreqHz * 2f * PI.toFloat() + item.phaseRad) * item.swayAmpM
                val swayZ = cos(nextAge * item.swayFreqHz * 1.4f * PI.toFloat() + item.phaseRad) * (item.swayAmpM * 0.6f)
                val ny = item.position.y - item.fallSpeedMps * speedScale * dt
                item.copy(
                    position = Vec3(item.baseX + swayX, ny, item.baseZ + swayZ),
                    yawDeg = (item.yawDeg + item.spinDegPerSec * dt) % 360f,
                    ageSec = nextAge,
                )
            }

            if (updated.isBattedAway && updated.ageSec > 0.65f) {
                toRemove.add(id)
            } else if (!updated.isBattedAway && updated.position.y < DESPAWN_FLOOR_Y) {
                toRemove.add(id)
            } else {
                drops[id] = updated
            }
        }
        for (id in toRemove) {
            drops.remove(id)
        }

        return snapshot()
    }

    /**
     * Handles direct pinch / tap / controller trigger on a falling drop entity.
     */
    fun tapDrop(dropId: Long): GameSnapshot {
        if (phase != GamePhase.PLAYING) return snapshot()
        val item = drops[dropId] ?: return snapshot()
        if (item.isBattedAway) return snapshot()

        return if (item.type == DropItemType.BOMB_SNOW_IMP) {
            drops.remove(dropId)
            applyBombPenalty(item.position)
            snapshot()
        } else {
            drops.remove(dropId)
            applyGiftCatch(item)
            snapshot()
        }
    }

    /**
     * Handles swipe / drag gesture on a falling drop entity.
     */
    fun swipeBatDrop(dropId: Long, swipeDirX: Float, swipeDirZ: Float): GameSnapshot {
        if (phase != GamePhase.PLAYING) return snapshot()
        val item = drops[dropId] ?: return snapshot()
        if (item.isBattedAway) return snapshot()

        if (item.type == DropItemType.BOMB_SNOW_IMP) {
            val dirX = if (kotlin.math.abs(swipeDirX) < 0.05f && kotlin.math.abs(swipeDirZ) < 0.05f) {
                if (item.position.x >= 0f) 1.0f else -1.0f
            } else {
                swipeDirX
            }
            val norm = kotlin.math.sqrt(dirX * dirX + swipeDirZ * swipeDirZ).coerceAtLeast(0.001f)
            val vx = (dirX / norm) * 2.1f
            val vz = (swipeDirZ / norm) * 1.4f
            drops[dropId] = item.copy(
                isBattedAway = true,
                ageSec = 0f,
                batVelX = vx,
                batVelY = 0.75f,
                batVelZ = vz,
            )
            bombsBatted++
            combo++
            if (combo > maxCombo) maxCombo = combo
            val bonus = (BOMB_BAT_BONUS * currentMultiplier()).roundToInt()
            score += bonus
            if (score > highScore) highScore = score
            addFeverCharge(BOMB_BAT_FEVER_GAIN)
            lastPopupPoints = "+$bonus 击飞!"
            setFeedback("击飞雪怪炸弹 +$bonus · ${combo}连击!", positive = true)
            pendingEvents.add(GameEvent.PlaySfx(AssetManifest.catchSfxForCombo(combo), item.position))
            pendingEvents.add(GameEvent.SpawnBurst(item.position, isGold = false, isBomb = false))
            return snapshot()
        } else {
            drops.remove(dropId)
            applyGiftCatch(item)
            return snapshot()
        }
    }

    fun spawnDrop(forcedType: DropItemType? = null): FallingDrop {
        val type = forcedType ?: pickDropType()
        val id = nextDropId++
        val baseX = (sleighPos.x * 0.78f + (random.nextFloat() * 2f - 1f) * 0.08f).coerceIn(-0.24f, 0.24f)
        val baseZ = (sleighPos.z * 0.78f + (random.nextFloat() * 2f - 1f) * 0.08f).coerceIn(-0.22f, 0.22f)

        val elapsedSec = (ROUND_DURATION_SEC - timeRemainingSec).coerceIn(0f, ROUND_DURATION_SEC)
        val speedRamp = 1.0f + (elapsedSec / ROUND_DURATION_SEC) * 0.42f
        val baseSpeed = when (type) {
            DropItemType.GIFT_RED -> 0.24f
            DropItemType.CANDY_CANE -> 0.27f
            DropItemType.GIFT_GOLD -> 0.30f
            DropItemType.BOMB_SNOW_IMP -> 0.25f
        } * speedRamp

        val drop = FallingDrop(
            id = id,
            type = type,
            position = Vec3(baseX, SPAWN_Y, baseZ),
            baseX = baseX,
            baseZ = baseZ,
            fallSpeedMps = baseSpeed,
            swayAmpM = if (type == DropItemType.CANDY_CANE) 0.036f else 0.020f,
            swayFreqHz = 0.65f + random.nextFloat() * 0.55f,
            phaseRad = random.nextFloat() * (2f * PI.toFloat()),
            spinDegPerSec = (if (random.nextBoolean()) 1f else -1f) * (55f + random.nextFloat() * 65f),
            yawDeg = random.nextFloat() * 360f,
        )
        drops[id] = drop
        return drop
    }

    fun currentMultiplier(): Float {
        val baseMult = when {
            combo >= 10 -> 3.0f
            combo >= 6 -> 2.0f
            combo >= 3 -> 1.5f
            else -> 1.0f
        }
        return if (isFeverActive) baseMult * FEVER_SCORE_MULTIPLIER else baseMult
    }

    private fun applyGiftCatch(item: FallingDrop) {
        giftsCaught++
        if (item.type == DropItemType.GIFT_GOLD) {
            goldCaught++
        }
        combo++
        if (combo > maxCombo) maxCombo = combo

        val gained = (item.type.basePoints * currentMultiplier()).roundToInt()
        score += gained
        if (score > highScore) highScore = score

        addFeverCharge(item.type.feverGain)

        val isGold = item.type == DropItemType.GIFT_GOLD
        val label = if (isGold) "黄金拆盒 +$gained" else "${item.type.displayLabelZh} +$gained"
        val comboTag = if (combo >= 2) " · ${combo}连击" else ""
        lastPopupPoints = "+$gained"
        setFeedback("$label$comboTag", positive = true)

        val sfx = if (isGold) AssetManifest.Audio.SFX_GOLD_GIFT else AssetManifest.catchSfxForCombo(combo)
        pendingEvents.add(GameEvent.PlaySfx(sfx, item.position))
        pendingEvents.add(GameEvent.SpawnBurst(item.position, isGold = isGold, isBomb = false))
        pendingEvents.add(
            GameEvent.GiftLidPop(
                localPosition = item.position,
                pointsAwarded = gained,
                isGold = isGold,
            ),
        )
    }

    private fun applyBombPenalty(pos: Vec3) {
        bombsHit++
        combo = 0
        score = max(0, score + DropItemType.BOMB_SNOW_IMP.basePoints)
        if (!isFeverActive) {
            feverCharge = (feverCharge + DropItemType.BOMB_SNOW_IMP.feverGain).coerceIn(0f, 1f)
        }
        lastPopupPoints = "-150"
        setFeedback("霜魔爆炸 -150 · 连击中断（挥手可拍飞）", positive = false)
        pendingEvents.add(GameEvent.PlaySfx(AssetManifest.Audio.SFX_BOMB_HIT, pos))
        pendingEvents.add(GameEvent.SpawnBurst(pos, isGold = false, isBomb = true))
    }

    private fun addFeverCharge(delta: Float) {
        if (isFeverActive) return
        feverCharge = (feverCharge + delta).coerceIn(0f, 1f)
        if (feverCharge >= 1.0f) {
            isFeverActive = true
            feverRemainingSec = FEVER_DURATION_SEC
            lastPopupPoints = "FEVER x1.5!"
            setFeedback("星辉礼盒雨 FEVER！5秒慢动作暴击！", positive = true)
            pendingEvents.add(GameEvent.FeverStarted)
            pendingEvents.add(GameEvent.PlaySfx(AssetManifest.Audio.SFX_FEVER_START, Vec3(0f, 0.25f, 0f)))
        }
    }

    private fun finishRound() {
        phase = GamePhase.ROUND_OVER
        isFeverActive = false
        feverRemainingSec = 0f
        drops.clear()
        if (score > highScore) highScore = score
        totalRoundsCompleted++
        totalTrophiesUnlocked++
        val rank = HolidayRank.fromScore(score)
        val unlockedKind = TrophyKind.fromRank(rank)
        lastUnlockedTrophy = unlockedKind
        setFeedback("战局结算 · ${rank.titleZh} · 解锁「${unlockedKind.titleZh}」", positive = true)
        pendingEvents.add(GameEvent.PlaySfx(AssetManifest.Audio.SFX_ROUND_END, Vec3(0f, 0.12f, 0f)))
        pendingEvents.add(GameEvent.RoundEnded(rank, score, unlockedKind))
    }

    private fun pickDropType(): DropItemType {
        if (isFeverActive) {
            return if (random.nextFloat() < 0.80f) DropItemType.GIFT_GOLD else DropItemType.CANDY_CANE
        }
        val r = random.nextFloat()
        return when {
            r < 0.44f -> DropItemType.GIFT_RED
            r < 0.68f -> DropItemType.CANDY_CANE
            r < 0.82f -> DropItemType.GIFT_GOLD
            else -> DropItemType.BOMB_SNOW_IMP
        }
    }

    private fun currentSpawnIntervalSec(elapsedSec: Float): Float {
        if (isFeverActive) return FEVER_SPAWN_INTERVAL_SEC
        val progress = (elapsedSec / ROUND_DURATION_SEC).coerceIn(0f, 1f)
        return (BASE_SPAWN_INTERVAL_SEC - progress * 0.28f).coerceAtLeast(0.42f)
    }

    private fun updateSleighOrbit() {
        val t = flightTimeSec
        val nx = sin(t) * SLEIGH_ORBIT_RADIUS_X
        val nz = sin(t * 2f) * SLEIGH_ORBIT_RADIUS_Z * 0.5f + cos(t) * SLEIGH_ORBIT_RADIUS_Z * 0.5f
        val ny = SLEIGH_Y + sin(t * 2.2f) * 0.025f
        val dx = nx - sleighPos.x
        val dz = nz - sleighPos.z
        if (dx * dx + dz * dz > 1e-7f) {
            sleighYawDeg = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
        }
        sleighPos = Vec3(nx, ny, nz)
    }

    private fun setFeedback(text: String, positive: Boolean) {
        lastFeedbackText = text
        lastFeedbackPositive = positive
        feedbackSeq++
    }

    companion object {
        const val ROUND_DURATION_SEC: Float = 30.0f
        const val FEVER_DURATION_SEC: Float = 5.0f
        const val FEVER_FALL_SPEED_SCALE: Float = 0.58f
        const val FEVER_SCORE_MULTIPLIER: Float = 1.5f

        const val BOMB_BAT_BONUS: Int = 80
        const val BOMB_BAT_FEVER_GAIN: Float = 0.18f

        const val PORTAL_Y: Float = 0.54f
        const val SLEIGH_Y: Float = 0.47f
        const val SPAWN_Y: Float = 0.42f
        const val FLOOR_RING_Y: Float = -0.26f
        const val DESPAWN_FLOOR_Y: Float = -0.28f

        const val SLEIGH_ORBIT_RADIUS_X: Float = 0.24f
        const val SLEIGH_ORBIT_RADIUS_Z: Float = 0.18f

        const val BASE_SPAWN_INTERVAL_SEC: Float = 0.78f
        const val FEVER_SPAWN_INTERVAL_SEC: Float = 0.34f
        const val MAX_CONCURRENT_DROPS: Int = 14
        private const val MAX_DT_SEC: Float = 0.15f
    }
}
