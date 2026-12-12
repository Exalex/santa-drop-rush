package com.picoapp.santadroprush.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class SantaDropEngineTest {

    @Test
    fun roundStartsWithStarterGiftAndEndsAfter30Seconds() {
        val engine = SantaDropEngine(Random(42))
        assertEquals(GamePhase.READY, engine.snapshot().phase)

        val started = engine.startRound()
        assertEquals(GamePhase.PLAYING, started.phase)
        assertEquals(30.0f, started.timeRemainingSec, 0.001f)
        assertEquals(1, started.activeDrops.size)
        assertEquals(DropItemType.GIFT_RED, started.activeDrops.first().type)

        repeat(305) {
            engine.tick(0.1f)
        }
        val ended = engine.snapshot()
        assertEquals(GamePhase.ROUND_OVER, ended.phase)
        assertEquals(0f, ended.timeRemainingSec, 0.001f)
        assertTrue(ended.activeDrops.isEmpty())
        assertEquals(1, ended.totalTrophiesUnlocked)

        val events = engine.drainEvents()
        assertTrue(events.any { it is GameEvent.RoundEnded })
        assertTrue(events.any { it is GameEvent.PlaySfx && it.assetPath == AssetManifest.Audio.SFX_ROUND_END })
    }

    @Test
    fun giftCatchScoringComboMultipliersAndLidPopEventEmitCorrectly() {
        val engine = SantaDropEngine(Random(7))
        engine.startRound()
        engine.drainEvents()

        val starterId = engine.snapshot().activeDrops.first().id
        val s1 = engine.tapDrop(starterId)
        assertEquals(100, s1.score)
        assertEquals(1, s1.combo)
        assertEquals("+100", s1.lastPopupPoints)

        val events1 = engine.drainEvents()
        val lidPop = events1.filterIsInstance<GameEvent.GiftLidPop>().firstOrNull()
        assertTrue("Catching a gift must emit GiftLidPop unboxing event", lidPop != null)
        assertEquals(100, lidPop!!.pointsAwarded)
        assertFalse(lidPop.isGold)

        val d2 = engine.spawnDrop(DropItemType.CANDY_CANE)
        val s2 = engine.tapDrop(d2.id)
        assertEquals(250, s2.score)
        assertEquals(2, s2.combo)

        val d3 = engine.spawnDrop(DropItemType.GIFT_RED)
        val s3 = engine.tapDrop(d3.id)
        assertEquals(400, s3.score)
        assertEquals(3, s3.combo)
        assertEquals(1.5f, s3.comboMultiplier, 0.01f)
    }

    @Test
    fun bombTapPenalizesAndResetsComboWhileSwipeBatDefendsAndScores() {
        val engine = SantaDropEngine(Random(99))
        engine.startRound()

        val starterId = engine.snapshot().activeDrops.first().id
        engine.tapDrop(starterId)

        val bomb1 = engine.spawnDrop(DropItemType.BOMB_SNOW_IMP)
        val afterBat = engine.swipeBatDrop(bomb1.id, swipeDirX = 0.8f, swipeDirZ = -0.2f)
        assertEquals(180, afterBat.score)
        assertEquals(2, afterBat.combo)
        assertEquals(1, afterBat.bombsBatted)
        assertTrue(afterBat.activeDrops.first { it.id == bomb1.id }.isBattedAway)

        val bomb2 = engine.spawnDrop(DropItemType.BOMB_SNOW_IMP)
        val afterHit = engine.tapDrop(bomb2.id)
        assertEquals(30, afterHit.score)
        assertEquals(0, afterHit.combo)
        assertEquals(1, afterHit.bombsHit)

        val bomb3 = engine.spawnDrop(DropItemType.BOMB_SNOW_IMP)
        val floored = engine.tapDrop(bomb3.id)
        assertEquals(0, floored.score)
    }

    @Test
    fun feverTriggersGoldenGiftRainWithZeroBombsAndExpiresAfter5Seconds() {
        val engine = SantaDropEngine(Random(2025))
        engine.startRound()
        engine.drainEvents()

        repeat(4) {
            val g = engine.spawnDrop(DropItemType.GIFT_GOLD)
            engine.tapDrop(g.id)
        }

        val feverSnap = engine.snapshot()
        assertTrue(feverSnap.isFeverActive)
        assertEquals(SantaDropEngine.FEVER_DURATION_SEC, feverSnap.feverRemainingSec, 0.01f)
        assertTrue(engine.drainEvents().any { it is GameEvent.FeverStarted })

        val feverTypes = (1..20).map { engine.spawnDrop().type }
        assertTrue(feverTypes.none { it == DropItemType.BOMB_SNOW_IMP })
        assertTrue(feverTypes.any { it == DropItemType.GIFT_GOLD })

        repeat(52) {
            engine.tick(0.1f)
        }
        val postFever = engine.snapshot()
        assertFalse(postFever.isFeverActive)
        assertEquals(0f, postFever.feverRemainingSec, 0.01f)
    }

    @Test
    fun holidayRanksAndTogglesBehaveCorrectly() {
        assertEquals(HolidayRank.C, HolidayRank.fromScore(0))
        assertEquals(HolidayRank.B, HolidayRank.fromScore(900))
        assertEquals(HolidayRank.A, HolidayRank.fromScore(1800))
        assertEquals(HolidayRank.S, HolidayRank.fromScore(2800))
        assertEquals("S级·圣诞拆礼战神", HolidayRank.S.titleZh)
        assertTrue(HolidayRank.S.showsCrownTrophy)
        assertFalse(HolidayRank.C.showsCrownTrophy)

        val engine = SantaDropEngine(Random(1))
        assertEquals(ArenaScaleMode.TABLETOP, engine.snapshot().scaleMode)
        assertTrue(ArenaScaleMode.TABLETOP.anchorOffset.y >= 1.0f)
        assertEquals(1.90f, ArenaScaleMode.TABLETOP.worldScale, 0.001f)
        assertEquals(ArenaScaleMode.ROOM_SCALE, engine.toggleScaleMode().scaleMode)
        assertEquals(2.0f, engine.snapshot().scaleMode.scaleFactor, 0.001f)
        assertEquals(2.85f, ArenaScaleMode.ROOM_SCALE.worldScale, 0.001f)
        assertTrue(ArenaScaleMode.ROOM_SCALE.worldScale > ArenaScaleMode.TABLETOP.worldScale)

        assertTrue(engine.snapshot().soundEnabled)
        assertFalse(engine.toggleSound().soundEnabled)

        assertFalse(engine.snapshot().cleanRecordMode)
        assertTrue(engine.toggleCleanRecordMode().cleanRecordMode)
    }

    @Test
    fun roomPersistenceStoreSavesAndRestoresExact6DoFPoseAndStats() {
        val tempDir = File(System.getProperty("java.io.tmpdir"), "santa_drop_rush_test_${System.nanoTime()}")
        val stateFile = File(tempDir, RoomPersistenceStore.DEFAULT_FILE_NAME)
        try {
            val store = RoomPersistenceStore(stateFile)
            val original = PersistedRoomState(
                highScore = 3450,
                totalRoundsCompleted = 4,
                totalTrophiesUnlocked = 4,
                placedTrophies = listOf(
                    PlacedTrophyRecord(
                        id = "t_crown_1",
                        kind = TrophyKind.ROYAL_CROWN,
                        position = Vec3(0.84215f, 1.24500f, -1.31025f),
                        rotation = Quat4(0.0f, 0.38268f, 0.0f, 0.92388f),
                        scale = 1.55f,
                        anchorUuid = "11111111-2222-3333-4444-555555555555",
                    ),
                    PlacedTrophyRecord(
                        id = "t_gold_2",
                        kind = TrophyKind.GOLD_GIFT,
                        position = Vec3(-0.62500f, 1.05000f, -1.18000f),
                        rotation = Quat4.IDENTITY,
                        scale = 1.70f,
                        anchorUuid = null,
                    ),
                ),
            )

            assertTrue(store.save(original))
            assertTrue(stateFile.exists())

            val reloaded = RoomPersistenceStore(stateFile).load()
            assertEquals(3450, reloaded.highScore)
            assertEquals(4, reloaded.totalRoundsCompleted)
            assertEquals(4, reloaded.totalTrophiesUnlocked)
            assertEquals(2, reloaded.placedTrophies.size)

            val first = reloaded.placedTrophies[0]
            assertEquals("t_crown_1", first.id)
            assertEquals(TrophyKind.ROYAL_CROWN, first.kind)
            assertEquals(0.84215f, first.position.x, 0.0001f)
            assertEquals(1.24500f, first.position.y, 0.0001f)
            assertEquals(-1.31025f, first.position.z, 0.0001f)
            assertEquals(0.38268f, first.rotation.y, 0.0001f)
            assertEquals(0.92388f, first.rotation.w, 0.0001f)
            assertEquals("11111111-2222-3333-4444-555555555555", first.anchorUuid)

            val second = reloaded.placedTrophies[1]
            assertEquals("t_gold_2", second.id)
            assertEquals(TrophyKind.GOLD_GIFT, second.kind)
            assertNull(second.anchorUuid)

            // Verify engine hydration restores persisted stats cleanly
            val engine = SantaDropEngine(Random(10))
            val hydrated = engine.hydratePersistedStats(reloaded)
            assertEquals(3450, hydrated.highScore)
            assertEquals(4, hydrated.totalTrophiesUnlocked)
            assertEquals(2, hydrated.placedTrophyCount)
        } finally {
            stateFile.delete()
            tempDir.delete()
        }
    }
}
