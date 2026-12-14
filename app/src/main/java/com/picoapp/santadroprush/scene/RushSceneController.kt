package com.picoapp.santadroprush.scene

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.util.Log
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.AnchorComponent
import com.pico.spatial.core.ecs.anchor.AnchorTarget
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.DirectionalLightComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.EnvironmentLightingSettingsComponent
import com.pico.spatial.core.ecs.HoverEffectComponent
import com.pico.spatial.core.ecs.ImageBasedLightComponent
import com.pico.spatial.core.ecs.ImageBasedLightReceiverComponent
import com.pico.spatial.core.ecs.ImageBasedLightSource
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.LoadType
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.ParticleComponent
import com.pico.spatial.core.ecs.PointLightComponent
import com.pico.spatial.core.ecs.SpotLightComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.event.SceneEvents
import com.pico.spatial.core.ecs.particle.ParticleBlendingMode
import com.pico.spatial.core.ecs.particle.ParticleColorGradient
import com.pico.spatial.core.ecs.particle.ParticleColorMode
import com.pico.spatial.core.ecs.particle.ParticleColorVaryingProperty
import com.pico.spatial.core.ecs.particle.ParticleCurveType
import com.pico.spatial.core.ecs.particle.ParticleEmissionLocation
import com.pico.spatial.core.ecs.particle.ParticleEmitterShape
import com.pico.spatial.core.ecs.particle.ParticleEmitterShapeType
import com.pico.spatial.core.ecs.particle.ParticleFacingMode
import com.pico.spatial.core.ecs.particle.ParticleFloatProperty
import com.pico.spatial.core.ecs.particle.ParticleFloatVaryingProperty
import com.pico.spatial.core.ecs.particle.ParticleIntVaryingProperty
import com.pico.spatial.core.ecs.particle.ParticleMaterialType
import com.pico.spatial.core.ecs.particle.ParticlePropertyType
import com.pico.spatial.core.ecs.particle.ParticleSortOrder
import com.pico.spatial.core.ecs.particle.ParticleSpace
import com.pico.spatial.core.ecs.particle.ParticleType
import com.pico.spatial.core.ecs.particle.ParticleVaryingPropertyType
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.ImageBasedLightingGenerationOption
import com.pico.spatial.core.ecs.resource.ImageBasedLightingSampleQuality
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.ecs.resource.TextureEncoding
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.lifecycle.Cancellable
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.sense.base.AnchorUpdate
import com.pico.spatial.sense.world.WorldTrackingManager
import com.pico.spatial.sense.world.WorldTrackingResult
import com.pico.spatial.ui.foundation.content.SpatialViewAttachments
import com.picoapp.santadroprush.audio.RushAudioController
import com.picoapp.santadroprush.engine.ArenaScaleMode
import com.picoapp.santadroprush.engine.AssetManifest
import com.picoapp.santadroprush.engine.DropItemType
import com.picoapp.santadroprush.engine.FallingDrop
import com.picoapp.santadroprush.engine.GameEvent
import com.picoapp.santadroprush.engine.GamePhase
import com.picoapp.santadroprush.engine.GameSnapshot
import com.picoapp.santadroprush.engine.PlacedTrophyRecord
import com.picoapp.santadroprush.engine.Quat4
import com.picoapp.santadroprush.engine.RoomPersistenceStore
import com.picoapp.santadroprush.engine.SantaDropEngine
import com.picoapp.santadroprush.engine.TrophyKind
import com.picoapp.santadroprush.engine.Vec3
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * V3 High-Fidelity MR Scene Controller for **《圣诞老人空投大作战 MR》（Santa Drop Rush MR V3）**:
 * - Local HDR Studio IBL (`envmaps/holiday_studio.hdr`) + Directional Key + Portal Spotlight +
 *   4 Victorian Lantern PointLights inside the Winter Eco-Arena Base (`floor_ring.glb`)
 * - All 9 high-poly PBR `.glb` models including tactile mid-air **Gift Lid-Pop Unboxing** (`gift_lid_burst.glb`)
 * - Eye-level borderless AGSL Sci-Fi/Star-Array `AttachmentPanel`s (`hud` left flank, `center_card` front)
 * - Independent `worldPlacedRoot` at Stage `(0,0,0)` for draggable/rotatable 3D room trophies with
 *   dual-layer atomic JSON + PICO OS 6 `WorldTrackingManager` 6DoF Spatial Anchor persistence!
 */
class RushSceneController(
    appContext: Context,
    val engine: SantaDropEngine = SantaDropEngine(),
    private val onSnapshotChanged: (GameSnapshot) -> Unit,
) {
    private val audio = RushAudioController()
    private val persistence = RoomPersistenceStore(
        File(appContext.filesDir, RoomPersistenceStore.DEFAULT_FILE_NAME),
    )
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // Root entities — worldPlacedRoot is strictly a SIBLING of arenaRoot so arena scaling never scatters room trophies!
    private val arenaRoot = Entity().apply { setName("rush_arena_root") }
    private val worldPlacedRoot = Entity().apply { setName("rush_world_placed_root") }
    private val topHudHolder = Entity().apply { setName("rush_top_hud_holder") }
    private val bottomBarHolder = Entity().apply { setName("rush_bottom_bar_holder") }
    private val centerCardHolder = Entity().apply { setName("rush_center_card_holder") }
    private val lightingRoot = Entity().apply { setName("rush_lighting_root") }

    private var iblEntity: Entity? = null
    private var iblTexture: TextureResource? = null
    private var portalSpotLightEntity: Entity? = null

    private var portalEntity: Entity? = null
    private var sleighEntity: Entity? = null
    private var floorRingEntity: Entity? = null
    private var trophyCrownEntity: Entity? = null

    private val dropPrototypes = LinkedHashMap<DropItemType, Entity>()
    private val trophyPrototypes = LinkedHashMap<TrophyKind, Entity>()
    private var lidBurstPrototype: Entity? = null

    private val activeDropEntities = LinkedHashMap<Long, Entity>()
    private val activeLidPopAnims = mutableListOf<LidPopAnim>()

    private val placedRecords = LinkedHashMap<String, PlacedTrophyRecord>()
    private val placedEntities = LinkedHashMap<String, Entity>()

    // GPU Particle systems
    private var glowTexture: TextureResource? = null
    private var snowEntity: Entity? = null
    private var snowParticle: ParticleComponent? = null
    private val burstEntities = mutableListOf<Entity>()
    private val burstParticles = mutableListOf<ParticleComponent>()
    private val burstTimersSec = floatArrayOf(0f, 0f)
    private var burstCursor: Int = 0

    private var updateSubscription: Cancellable? = null
    private var anchorSubscription: Cancellable? = null
    private var initialized: Boolean = false
    private var assetsReady: Boolean = false
    private var pendingStartOnReady: Boolean = false
    private var disposed: Boolean = false

    // Smooth world-scale & eye-level anchor interpolation state
    private var currentScale: Float = ArenaScaleMode.TABLETOP.worldScale
    private var currentPosX: Float = ArenaScaleMode.TABLETOP.anchorOffset.x
    private var currentPosY: Float = ArenaScaleMode.TABLETOP.anchorOffset.y
    private var currentPosZ: Float = ArenaScaleMode.TABLETOP.anchorOffset.z

    private var lastFeverVisualState: Boolean = false
    private var uiSyncAccumulatorSec: Float = 0f
    private var lastEmittedFeedbackSeq: Long = -1L
    private var lastEmittedScore: Int = -1
    private var lastEmittedPhase: GamePhase? = null
    private var crownSpinSec: Float = 0f
    private var trophySpawnIndex: Int = 0

    private data class LoadedV3Bundle(
        val ibl: TextureResource?,
        val portal: Entity,
        val sleigh: Entity,
        val floor: Entity,
        val crown: Entity,
        val redGift: Entity,
        val goldGift: Entity,
        val candy: Entity,
        val bomb: Entity,
        val lid: Entity,
    )

    private data class LidPopAnim(
        val entity: Entity,
        var posX: Float,
        var posY: Float,
        var posZ: Float,
        val velX: Float,
        var velY: Float,
        val velZ: Float,
        var pitchDeg: Float = 0f,
        var yawDeg: Float = 0f,
        var ageSec: Float = 0f,
        val durationSec: Float = 0.65f,
    )

    suspend fun initialize(
        content: SpatialViewContent,
        attachments: SpatialViewAttachments,
    ) {
        if (initialized || disposed) return

        // 1. Mount Stage Roots (arenaRoot + independent worldPlacedRoot + lightingRoot)
        val initMode = engine.snapshot().scaleMode
        currentScale = initMode.worldScale
        currentPosX = initMode.anchorOffset.x
        currentPosY = initMode.anchorOffset.y
        currentPosZ = initMode.anchorOffset.z
        arenaRoot.components.get<TransformComponent>()?.apply {
            position = Vector3(currentPosX, currentPosY, currentPosZ)
            scaleVector = Vector3(currentScale, currentScale, currentScale)
        }
        content.addEntity(lightingRoot)
        content.addEntity(arenaRoot)
        content.addEntity(worldPlacedRoot)

        // 2. Mount centered VisionOS / PICO OS 6 Native Spatial Glass AttachmentPanels (zero edge clipping!)
        topHudHolder.components.get<TransformComponent>()?.apply {
            position = TOP_HUD_POS
            eulerAngles = TOP_HUD_ROT
            scaleVector = Vector3(TOP_HUD_SCALE, TOP_HUD_SCALE, TOP_HUD_SCALE)
        }
        attachments.entity(ATTACHMENT_TOP_HUD_ID)?.let { topHudHolder.addChild(it) }
        content.addEntity(topHudHolder)

        bottomBarHolder.components.get<TransformComponent>()?.apply {
            position = BOTTOM_BAR_POS
            eulerAngles = BOTTOM_BAR_ROT
            scaleVector = Vector3(BOTTOM_BAR_SCALE, BOTTOM_BAR_SCALE, BOTTOM_BAR_SCALE)
        }
        attachments.entity(ATTACHMENT_BOTTOM_BAR_ID)?.let { bottomBarHolder.addChild(it) }
        content.addEntity(bottomBarHolder)

        centerCardHolder.components.get<TransformComponent>()?.apply {
            position = CENTER_CARD_POS
            eulerAngles = EulerAngles(0f, 0f, 0f)
            scaleVector = Vector3(CENTER_CARD_SCALE, CENTER_CARD_SCALE, CENTER_CARD_SCALE)
        }
        attachments.entity(ATTACHMENT_CENTER_CARD_ID)?.let { centerCardHolder.addChild(it) }
        content.addEntity(centerCardHolder)

        // 3 & 4. Load Local HDR IBL + ALL 9 high-poly PBR .glb prototypes IN PARALLEL across IO threads!
        val loadStartMs = System.currentTimeMillis()
        val (
            loadedIbl,
            portalModel,
            sleighModel,
            floorModel,
            trophyCrownProto,
            redGiftProto,
            goldGiftProto,
            candyProto,
            bombProto,
            lidProto,
        ) = coroutineScope {
            val iblDef = async(Dispatchers.IO) { loadIblTextureSafe() }
            val portalDef = async(Dispatchers.IO) { loadGlbOrFallback(AssetManifest.Models.AURORA_PORTAL) { fallbackPortal() } }
            val sleighDef = async(Dispatchers.IO) { loadGlbOrFallback(AssetManifest.Models.SANTA_SLEIGH) { fallbackSleigh() } }
            val floorDef = async(Dispatchers.IO) { loadGlbOrFallback(AssetManifest.Models.FLOOR_RING) { fallbackFloorRing() } }
            val crownDef = async(Dispatchers.IO) { loadGlbOrFallback(AssetManifest.Models.TROPHY_CROWN) { fallbackTrophy() } }
            val redDef = async(Dispatchers.IO) { loadGlbOrFallback(AssetManifest.Models.GIFT_BOX_RED) { fallbackDrop(Color4(0.88f, 0.14f, 0.18f, 1f)) } }
            val goldDef = async(Dispatchers.IO) { loadGlbOrFallback(AssetManifest.Models.GIFT_BOX_GOLD) { fallbackDrop(Color4(1.0f, 0.82f, 0.22f, 1f)) } }
            val candyDef = async(Dispatchers.IO) { loadGlbOrFallback(AssetManifest.Models.CANDY_CANE) { fallbackDrop(Color4(0.95f, 0.25f, 0.35f, 1f)) } }
            val bombDef = async(Dispatchers.IO) { loadGlbOrFallback(AssetManifest.Models.BOMB_SNOW_IMP) { fallbackDrop(Color4(0.35f, 0.22f, 0.62f, 1f)) } }
            val lidDef = async(Dispatchers.IO) { loadGlbOrFallback(AssetManifest.Models.GIFT_LID_BURST) { fallbackDrop(Color4(1.0f, 0.84f, 0.24f, 1f)) } }

            LoadedV3Bundle(
                ibl = iblDef.await(),
                portal = portalDef.await(),
                sleigh = sleighDef.await(),
                floor = floorDef.await(),
                crown = crownDef.await(),
                redGift = redDef.await(),
                goldGift = goldDef.await(),
                candy = candyDef.await(),
                bomb = bombDef.await(),
                lid = lidDef.await(),
            )
        }

        if (disposed) {
            loadedIbl?.close()
            return
        }

        setupLightingAndIbl(loadedIbl)
        Log.i(TAG, "Parallel loaded 9 PBR GLBs + HDR IBL in ${System.currentTimeMillis() - loadStartMs}ms")

        dropPrototypes[DropItemType.GIFT_RED] = redGiftProto
        dropPrototypes[DropItemType.GIFT_GOLD] = goldGiftProto
        dropPrototypes[DropItemType.CANDY_CANE] = candyProto
        dropPrototypes[DropItemType.BOMB_SNOW_IMP] = bombProto

        trophyPrototypes[TrophyKind.ROYAL_CROWN] = trophyCrownProto
        trophyPrototypes[TrophyKind.GOLD_GIFT] = goldGiftProto
        trophyPrototypes[TrophyKind.RED_GIFT] = redGiftProto
        trophyPrototypes[TrophyKind.CANDY_CANE] = candyProto
        lidBurstPrototype = lidProto

        // 5. Mount Overhead Arcane Star-Ring Portal
        portalModel.setName("rush_aurora_portal")
        portalModel.components.get<TransformComponent>()?.position = Vector3(0f, SantaDropEngine.PORTAL_Y, 0f)
        applyIblReceiver(portalModel)
        arenaRoot.addChild(portalModel)
        portalEntity = portalModel

        // 6. Mount Orbiting Baroque Santa Sleigh
        sleighModel.setName("rush_santa_sleigh")
        val initSleigh = engine.snapshot().sleighPosition
        sleighModel.components.get<TransformComponent>()?.position =
            Vector3(initSleigh.x, initSleigh.y, initSleigh.z)
        applyIblReceiver(sleighModel)
        arenaRoot.addChild(sleighModel)
        sleighEntity = sleighModel

        // 7. Mount Living Winter Eco-Arena Base (`floor_ring.glb`) + warm Victorian Lantern PointLights
        floorModel.setName("rush_floor_ring")
        floorModel.components.get<TransformComponent>()?.position = Vector3(0f, SantaDropEngine.FLOOR_RING_Y, 0f)
        applyIblReceiver(floorModel)
        arenaRoot.addChild(floorModel)
        floorRingEntity = floorModel

        // Mount 2 warm amber Victorian lantern point lights on opposing rim bulbs (keeps dynamic light budget lean)
        listOf(0, 2).forEach { idx ->
            val bulb = AssetManifest.FLOOR_RING_LANTERN_BULBS_LOCAL[idx]
            val lanternLight = Entity().apply {
                setName("rush_lantern_light_$idx")
                components.get<TransformComponent>()?.position = Vector3(
                    bulb.x,
                    SantaDropEngine.FLOOR_RING_Y + bulb.y,
                    bulb.z,
                )
                components.set(
                    PointLightComponent(
                        color = Color4(1.0f, 0.74f, 0.36f, 1f),
                        intensity = 2400f,
                        attenuationRadius = 2.6f,
                    ),
                )
            }
            arenaRoot.addChild(lanternLight)
        }

        // 8. Mount Showcase Center Trophy Crown (visible in READY & S/A ROUND_OVER)
        val centerCrown = (trophyCrownProto.clone() ?: fallbackTrophy()).apply {
            setName("rush_trophy_crown")
            components.get<TransformComponent>()?.apply {
                position = Vector3(0f, SantaDropEngine.FLOOR_RING_Y + 0.04f, 0f)
                scaleVector = Vector3(0.95f, 0.95f, 0.95f)
            }
        }
        applyIblReceiver(centerCrown)
        arenaRoot.addChild(centerCrown)
        trophyCrownEntity = centerCrown

        // 9. GPU Particle Systems + Spatial Audio
        setupParticles()
        audio.initialize(arenaRoot)

        // 10. Restore persisted 6DoF room trophies & high scores immediately (Layer 1 JSON + Layer 2 Hardware Anchors)
        restorePersistedRoomState()

        // 11. Subscribe to 72/90Hz per-frame headset loop
        updateSubscription?.cancel()
        updateSubscription = content.subscribe(SceneEvents.Update::class.java) { event ->
            if (!disposed) {
                onFrameUpdate(event.deltaTime)
            }
        }

        initialized = true
        assetsReady = true
        Log.i(TAG, "RushSceneController V3 ALL_ASSETS_READY (9 PBR GLBs + HDR IBL + 9 WAVs mounted)")
        if (pendingStartOnReady) {
            pendingStartOnReady = false
            startRound()
        } else {
            val initialSnap = engine.snapshot()
            syncPanelVisibility(initialSnap)
            pushSnapshot(initialSnap, force = true)
        }
    }

    // -----------------------------------------------------------------------
    // User Actions & Spatial Gestures
    // -----------------------------------------------------------------------

    fun startRound() {
        if (!assetsReady) {
            pendingStartOnReady = true
            pushSnapshot(
                engine.snapshot().copy(
                    assetsReady = false,
                    lastFeedbackText = "星阵 PBR 资产高速载入中 · 完成后自动开局!",
                    lastFeedbackPositive = true,
                ),
                force = true,
            )
            Log.i(TAG, "startRound queued until ALL_ASSETS_READY")
            return
        }
        val snap = engine.startRound()
        syncEventsAndAudio()
        syncDropEntities(snap.activeDrops)
        syncPanelVisibility(snap)
        pushSnapshot(snap, force = true)
    }

    fun toggleScaleMode() {
        val snap = engine.toggleScaleMode()
        syncEventsAndAudio()
        pushSnapshot(snap, force = true)
    }

    fun toggleSound() {
        val snap = engine.toggleSound()
        audio.setSoundEnabled(snap.soundEnabled)
        syncEventsAndAudio()
        pushSnapshot(snap, force = true)
    }

    fun toggleCleanRecordMode() {
        val snap = engine.toggleCleanRecordMode()
        syncEventsAndAudio()
        syncPanelVisibility(snap)
        pushSnapshot(snap, force = true)
    }

    /**
     * Spawns a draggable, rotatable, 6DoF-persistent 3D holiday trophy into the user's room
     * under the independent [worldPlacedRoot] and atomically saves it to disk + hardware anchor.
     */
    fun spawnTrophyIntoRoom(forcedKind: TrophyKind? = null) {
        if (!initialized || disposed) return
        val kind = forcedKind ?: engine.snapshot().lastUnlockedTrophy
        val id = UUID.randomUUID().toString().substring(0, 8)
        val slot = trophySpawnIndex++
        val col = slot % 3
        val row = (slot / 3) % 2
        val worldPos = Vec3(
            x = 0.68f + col * 0.24f,
            y = 1.18f + row * 0.28f,
            z = -1.22f - col * 0.08f,
        )
        val record = PlacedTrophyRecord(
            id = id,
            kind = kind,
            position = worldPos,
            rotation = Quat4.IDENTITY,
            scale = kind.defaultWorldScale,
            anchorUuid = null,
        )
        placedRecords[id] = record
        mountPlacedTrophyEntity(record)
        engine.updatePlacedTrophyCount(placedRecords.size)
        persistNow()
        createHardwareAnchorAsync(record)

        audio.playSfx(AssetManifest.Audio.SFX_GOLD_GIFT, Vec3(0.3f, 0.1f, 0f))
        pushSnapshot(engine.snapshot(), force = true)
        Log.i(TAG, "Spawned persistent room trophy id=$id kind=$kind at $worldPos")
    }

    fun handleTapEntity(target: Entity?) {
        val dropId = resolvePrefixedId(target, DROP_ENTITY_PREFIX)?.toLongOrNull()
        if (dropId != null) {
            val snap = engine.tapDrop(dropId)
            syncEventsAndAudio()
            syncDropEntities(snap.activeDrops)
            pushSnapshot(snap, force = true)
            return
        }

        val trophyId = resolvePrefixedId(target, TROPHY_ENTITY_PREFIX)
        if (trophyId != null) {
            // Delightful sparkle chime when tapping a placed room trophy!
            audio.playSfx(AssetManifest.Audio.SFX_GOLD_GIFT, Vec3.ZERO)
        }
    }

    fun handleDragEntity(
        target: Entity?,
        dragDeltaX: Float,
        dragDeltaY: Float,
        dragDeltaZ: Float,
    ) {
        // 1. Check if swiping a falling drop (bat Snow Imp Bombs / sweep gifts)
        val dropId = resolvePrefixedId(target, DROP_ENTITY_PREFIX)?.toLongOrNull()
        if (dropId != null) {
            if (dragDeltaX * dragDeltaX + dragDeltaZ * dragDeltaZ > 16f) {
                val snap = engine.swipeBatDrop(dropId, dragDeltaX, dragDeltaZ)
                syncEventsAndAudio()
                syncDropEntities(snap.activeDrops)
                pushSnapshot(snap, force = true)
            }
            return
        }

        // 2. Otherwise check if freely dragging a 6DoF room-placed trophy!
        val trophyId = resolvePrefixedId(target, TROPHY_ENTITY_PREFIX) ?: return
        val entity = placedEntities[trophyId] ?: return
        val record = placedRecords[trophyId] ?: return
        val tc = entity.components.get<TransformComponent>() ?: return

        // Convert spatial pixel delta to smooth meters (~1300 px/m in PICO SpatialView)
        val dx = dragDeltaX * PX_TO_METER
        val dy = -dragDeltaY * PX_TO_METER
        val dz = dragDeltaZ * PX_TO_METER
        val nx = (tc.position.x + dx).coerceIn(-3.0f, 3.0f)
        val ny = (tc.position.y + dy).coerceIn(0.20f, 2.60f)
        val nz = (tc.position.z + dz).coerceIn(-3.5f, -0.35f)
        tc.position = Vector3(nx, ny, nz)
        placedRecords[trophyId] = record.copy(position = Vec3(nx, ny, nz))
    }

    fun handleDragEnd(target: Entity?) {
        val trophyId = resolvePrefixedId(target, TROPHY_ENTITY_PREFIX) ?: return
        val record = placedRecords[trophyId] ?: return
        persistNow()
        createHardwareAnchorAsync(record)
        Log.i(TAG, "Persisted dragged trophy id=$trophyId at ${record.position}")
    }

    fun handleRotateEntity(target: Entity?, rotationQuat: Quat) {
        val trophyId = resolvePrefixedId(target, TROPHY_ENTITY_PREFIX) ?: return
        val entity = placedEntities[trophyId] ?: return
        val record = placedRecords[trophyId] ?: return
        val tc = entity.components.get<TransformComponent>() ?: return

        val nextQ = tc.quaternion * rotationQuat
        tc.quaternion = nextQ
        placedRecords[trophyId] = record.copy(rotation = Quat4(nextQ.x, nextQ.y, nextQ.z, nextQ.w))
    }

    fun handleRotateEnd(target: Entity?) {
        val trophyId = resolvePrefixedId(target, TROPHY_ENTITY_PREFIX) ?: return
        val record = placedRecords[trophyId] ?: return
        persistNow()
        createHardwareAnchorAsync(record)
        Log.i(TAG, "Persisted rotated trophy id=$trophyId")
    }

    fun dispose() {
        if (disposed) return
        disposed = true
        initialized = false
        updateSubscription?.cancel()
        updateSubscription = null
        anchorSubscription?.cancel()
        anchorSubscription = null
        scope.cancel()
        audio.release()

        activeDropEntities.values.forEach { runCatching { if (it.valid) it.destroy(recursively = true) } }
        activeDropEntities.clear()
        activeLidPopAnims.forEach { runCatching { if (it.entity.valid) it.entity.destroy(recursively = true) } }
        activeLidPopAnims.clear()
        placedEntities.values.forEach { runCatching { if (it.valid) it.destroy(recursively = true) } }
        placedEntities.clear()

        dropPrototypes.values.forEach { runCatching { if (it.valid) it.destroy(recursively = true) } }
        dropPrototypes.clear()
        trophyPrototypes.values.forEach { runCatching { if (it.valid) it.destroy(recursively = true) } }
        trophyPrototypes.clear()
        lidBurstPrototype?.let { runCatching { if (it.valid) it.destroy(recursively = true) } }
        lidBurstPrototype = null

        burstEntities.forEach { runCatching { if (it.valid) it.destroy(recursively = true) } }
        burstEntities.clear()
        burstParticles.clear()

        snowEntity?.let { runCatching { if (it.valid) it.destroy(recursively = true) } }
        snowEntity = null
        snowParticle = null

        glowTexture?.let { runCatching { it.close() } }
        glowTexture = null
        iblTexture?.let { runCatching { it.close() } }
        iblTexture = null

        runCatching { if (topHudHolder.valid) topHudHolder.destroy(recursively = true) }
        runCatching { if (bottomBarHolder.valid) bottomBarHolder.destroy(recursively = true) }
        runCatching { if (centerCardHolder.valid) centerCardHolder.destroy(recursively = true) }
        runCatching { if (worldPlacedRoot.valid) worldPlacedRoot.destroy(recursively = true) }
        runCatching { if (arenaRoot.valid) arenaRoot.destroy(recursively = true) }
        runCatching { if (lightingRoot.valid) lightingRoot.destroy(recursively = true) }
    }

    // -----------------------------------------------------------------------
    // Dual-Layer 6DoF Persistence (Atomic JSON + PICO WorldTrackingManager)
    // -----------------------------------------------------------------------

    private fun restorePersistedRoomState() {
        val loaded = persistence.load()
        engine.hydratePersistedStats(loaded)
        placedRecords.clear()
        for (record in loaded.placedTrophies) {
            placedRecords[record.id] = record
            mountPlacedTrophyEntity(record)
        }
        trophySpawnIndex = placedRecords.size
        Log.i(TAG, "Restored persisted state: highScore=${loaded.highScore}, trophies=${placedRecords.size}")

        // Layer 2: Asynchronously upgrade hardware PICO Spatial Anchors (gracefully skipped on Emulator)
        val uuids = loaded.placedTrophies.mapNotNull { r ->
            r.anchorUuid?.let { runCatching { UUID.fromString(it) }.getOrNull() }
        }.toTypedArray()

        scope.launch {
            runCatching {
                anchorSubscription?.cancel()
                anchorSubscription = WorldTrackingManager.subscribeAnchorUpdate { update ->
                    if (update.event == AnchorUpdate.Event.UPDATED) {
                        val uuidStr = update.anchor.anchorUUID.toString()
                        val matched = placedRecords.values.firstOrNull { it.anchorUuid == uuidStr }
                        if (matched != null) {
                            val t = update.anchor.transform
                            val q = t.quaternion
                            placedRecords[matched.id] = matched.copy(
                                position = Vec3(t.position.x, t.position.y, t.position.z),
                                rotation = Quat4(q.x, q.y, q.z, q.w),
                            )
                            persistNow()
                        }
                    }
                }
                if (uuids.isNotEmpty()) {
                    when (val res = WorldTrackingManager.loadAnchor(uuids)) {
                        is WorldTrackingResult.Success -> {
                            val anchors = res.data ?: emptyArray()
                            for (anchor in anchors) {
                                val uuidStr = anchor.anchorUUID.toString()
                                val rec = placedRecords.values.firstOrNull { it.anchorUuid == uuidStr } ?: continue
                                placedEntities[rec.id]?.let { ent ->
                                    if (ent.valid) {
                                        ent.components.set(
                                            AnchorComponent(
                                                AnchorTarget.createWorldAnchorTarget(anchor.anchorUUID),
                                                AnchorComponent.TrackingMode.CONTINUOUS,
                                            ).apply {
                                                positionOffset = Vector3.ZERO
                                            },
                                        )
                                    }
                                }
                            }
                            Log.i(TAG, "Loaded ${anchors.size} hardware WorldAnchors.")
                        }
                        is WorldTrackingResult.Error -> {
                            Log.i(TAG, "Hardware WorldAnchor load fallback to JSON poses: ${res.errorMessage}")
                        }
                    }
                }
            }.onFailure { err ->
                Log.i(TAG, "WorldTrackingManager unavailable (Emulator fallback active): ${err.message}")
            }
        }
    }

    private fun createHardwareAnchorAsync(record: PlacedTrophyRecord) {
        scope.launch {
            runCatching {
                record.anchorUuid?.let { oldUuidStr ->
                    runCatching { WorldTrackingManager.removeAnchor(UUID.fromString(oldUuidStr)) }
                }
                val pos = Vector3(record.position.x, record.position.y, record.position.z)
                val euler = Quat(
                    record.rotation.x,
                    record.rotation.y,
                    record.rotation.z,
                    record.rotation.w,
                ).toEulerAngles()
                when (val res = WorldTrackingManager.createAnchor(pos, euler, "rush_trophy_${record.id}")) {
                    is WorldTrackingResult.Success -> {
                        val uuid = res.data?.anchorUUID ?: return@launch
                        val updated = placedRecords[record.id]?.copy(anchorUuid = uuid.toString()) ?: return@launch
                        placedRecords[record.id] = updated
                        placedEntities[record.id]?.let { ent ->
                            if (ent.valid) {
                                ent.components.set(
                                    AnchorComponent(
                                        AnchorTarget.createWorldAnchorTarget(uuid),
                                        AnchorComponent.TrackingMode.CONTINUOUS,
                                    ).apply {
                                        positionOffset = Vector3.ZERO
                                    },
                                )
                            }
                        }
                        persistNow()
                        Log.i(TAG, "Bound hardware WorldAnchor $uuid to trophy ${record.id}")
                    }
                    is WorldTrackingResult.Error -> {
                        Log.i(TAG, "Hardware WorldAnchor skipped (using durable JSON Stage pose): ${res.errorMessage}")
                    }
                }
            }.onFailure { err ->
                Log.i(TAG, "WorldTrackingManager createAnchor skipped: ${err.message}")
            }
        }
    }

    private fun persistNow() {
        val state = engine.currentPersistedSummary(placedRecords.values.toList())
        persistence.save(state)
    }

    private fun mountPlacedTrophyEntity(record: PlacedTrophyRecord) {
        val holder = Entity().apply {
            setName("$TROPHY_ENTITY_PREFIX${record.id}")
            components.get<TransformComponent>()?.apply {
                position = Vector3(record.position.x, record.position.y, record.position.z)
                quaternion = Quat(record.rotation.x, record.rotation.y, record.rotation.z, record.rotation.w)
                scaleVector = Vector3(record.scale, record.scale, record.scale)
            }
            components.set(
                CollisionComponent(
                    collisionShape = listOf(ShapeResource.createSphere(0.13f)),
                    physicsMaterial = PhysicsMaterialResource(),
                ),
            )
            components.set(InteractableComponent())
            components.set(HoverEffectComponent())
        }
        val visual = trophyPrototypes[record.kind]?.clone() ?: fallbackTrophy()
        applyIblReceiver(visual)
        holder.addChild(visual)
        worldPlacedRoot.addChild(holder)
        placedEntities[record.id] = holder
    }

    // -----------------------------------------------------------------------
    // Local Studio HDR IBL & Layered Lighting
    // -----------------------------------------------------------------------

    private fun loadIblTextureSafe(): TextureResource? {
        return runCatching {
            TextureResource.load(
                path = AssetManifest.EnvMaps.HOLIDAY_STUDIO,
                loadType = LoadType.FROM_ASSETS,
                option = ImageBasedLightingGenerationOption().apply {
                    desiredCubemapFaceSize = 128L
                    sampleQuality = ImageBasedLightingSampleQuality.NORMAL
                    textureEncoding = TextureEncoding.LINEAR
                },
            ).also { it.toGlobal() }
        }.onFailure { err ->
            Log.w(TAG, "Failed to load Local HDR IBL envmap: ${err.message}")
        }.getOrNull()
    }

    private fun setupLightingAndIbl(loadedIbl: TextureResource?) {
        if (loadedIbl != null) {
            iblTexture = loadedIbl
            val ibl = Entity().apply {
                setName("rush_local_ibl")
                components.set(
                    ImageBasedLightComponent(
                        source = ImageBasedLightSource.Single(loadedIbl),
                        intensityExponent = 7.5f,
                    ),
                )
            }
            lightingRoot.addChild(ibl)
            iblEntity = ibl
        }

        // Warm Hearth Key Directional Light (castsShadowEnabled = false to eliminate pitch-black shadow blobs!)
        val keyLight = Entity().apply {
            setName("rush_key_directional_light")
            components.get<TransformComponent>()?.eulerAngles = EulerAngles(-42f, 32f, 0f)
            components.set(
                DirectionalLightComponent(
                    color = Color4(1.0f, 0.95f, 0.86f, 1f),
                    intensity = 18000f,
                    castsShadowEnabled = false,
                ),
            )
        }
        lightingRoot.addChild(keyLight)

        // Soft Front-Fill Point Light so snow, frosted pines, sleigh & silk bows look bright & spotless
        val frontFill = Entity().apply {
            setName("rush_front_fill_light")
            components.get<TransformComponent>()?.position = Vector3(0f, 0.22f, 0.45f)
            components.set(
                PointLightComponent(
                    color = Color4(1.0f, 0.96f, 0.90f, 1f),
                    intensity = 3000f,
                    attenuationRadius = 3.8f,
                ),
            )
        }
        arenaRoot.addChild(frontFill)

        // Overhead Arcane Portal Rim/Drop Spotlight (castsShadowEnabled = false for clean bright snow!)
        val spot = Entity().apply {
            setName("rush_portal_spotlight")
            components.get<TransformComponent>()?.apply {
                position = Vector3(0f, SantaDropEngine.PORTAL_Y + 0.12f, 0.08f)
                eulerAngles = EulerAngles(-82f, 0f, 0f)
            }
            components.set(
                SpotLightComponent(
                    color = Color4(0.32f, 0.96f, 0.92f, 1f),
                    intensity = 16000f,
                    attenuationRadius = 6.0f,
                    innerAngle = 25f,
                    outerAngle = 48f,
                    castsShadowEnabled = false,
                ),
            )
        }
        arenaRoot.addChild(spot)
        portalSpotLightEntity = spot
    }

    /**
     * Recursively attaches [ImageBasedLightReceiverComponent] and [EnvironmentLightingSettingsComponent]
     * to every descendant carrying a [ModelComponent] (fixes dull/dark unlit sub-meshes in multi-node GLBs!).
     */
    private fun applyIblReceiver(entity: Entity) {
        val ibl = iblEntity ?: return
        runCatching {
            if (entity.components.get<ModelComponent>() != null || entity.getChildrenCount() == 0) {
                entity.components.set(ImageBasedLightReceiverComponent(ibl))
                entity.components.set(EnvironmentLightingSettingsComponent(0.55f))
            }
            for (child in entity.getChildren()) {
                applyIblReceiver(child)
            }
        }
    }

    // -----------------------------------------------------------------------
    // Per-Frame Update, Mid-Air Lid-Pop Unboxing & Scene Sync
    // -----------------------------------------------------------------------

    private fun onFrameUpdate(rawDt: Float) {
        val dt = rawDt.coerceIn(0f, 0.1f)
        if (dt <= 0f) return

        val snap = engine.tick(dt)
        syncEventsAndAudio()
        syncPanelVisibility(snap)

        // 1. Smoothly interpolate Tabletop (1.90x) <-> Room-Scale (2.85x)
        val targetMode = snap.scaleMode
        val alpha = 1f - exp(-7.5f * dt)
        currentScale += (targetMode.worldScale - currentScale) * alpha
        currentPosX += (targetMode.anchorOffset.x - currentPosX) * alpha
        currentPosY += (targetMode.anchorOffset.y - currentPosY) * alpha
        currentPosZ += (targetMode.anchorOffset.z - currentPosZ) * alpha
        arenaRoot.components.get<TransformComponent>()?.apply {
            position = Vector3(currentPosX, currentPosY, currentPosZ)
            scaleVector = Vector3(currentScale, currentScale, currentScale)
        }

        // 2. Rotate overhead Arcane Star-Ring Portal
        portalEntity?.components?.get<TransformComponent>()?.apply {
            eulerAngles = EulerAngles(0f, snap.portalYawDeg, 0f)
            val pulse = if (snap.isFeverActive) 1.08f + 0.05f * sin(crownSpinSec * 8f) else 1.0f
            scaleVector = Vector3(pulse, pulse, pulse)
        }

        // 3. Move & bank orbiting Baroque Santa Sleigh
        sleighEntity?.components?.get<TransformComponent>()?.apply {
            position = Vector3(snap.sleighPosition.x, snap.sleighPosition.y, snap.sleighPosition.z)
            eulerAngles = EulerAngles(4f, snap.sleighYawDeg, -9f)
        }

        // 4. Show / animate Center Trophy Crown
        crownSpinSec += dt
        val showCrown = snap.phase == GamePhase.READY ||
            (snap.phase == GamePhase.ROUND_OVER && snap.rank.showsCrownTrophy)
        trophyCrownEntity?.let { crown ->
            @Suppress("DEPRECATION")
            crown.enabled = showCrown
            if (showCrown) {
                val targetScale = if (snap.phase == GamePhase.ROUND_OVER) 1.45f else 0.95f
                val bob = sin(crownSpinSec * 2.6f) * 0.018f
                crown.components.get<TransformComponent>()?.apply {
                    position = Vector3(0f, SantaDropEngine.FLOOR_RING_Y + 0.05f + bob, 0f)
                    eulerAngles = EulerAngles(0f, (crownSpinSec * 52f) % 360f, 0f)
                    scaleVector = Vector3(targetScale, targetScale, targetScale)
                }
            }
        }

        // 5. Update Mid-Air Gift Lid-Pop Unboxing Animations
        updateLidPopAnimations(dt)

        // 6. Update Fever Spotlight & Golden Rain particles on edge
        if (snap.isFeverActive != lastFeverVisualState) {
            lastFeverVisualState = snap.isFeverActive
            updateFeverVisuals(snap.isFeverActive)
        }

        // 7. Decay burst particle emitters
        for (i in burstTimersSec.indices) {
            if (burstTimersSec[i] > 0f) {
                burstTimersSec[i] = (burstTimersSec[i] - dt).coerceAtLeast(0f)
                if (burstTimersSec[i] == 0f && i < burstParticles.size) {
                    burstParticles[i].isEmitting = false
                }
            }
        }

        // 8. Sync falling drop entities
        syncDropEntities(snap.activeDrops)

        // 9. Push throttled HUD snapshot (~15Hz or urgent on state change)
        uiSyncAccumulatorSec += dt
        val urgent = snap.score != lastEmittedScore ||
            snap.phase != lastEmittedPhase ||
            snap.feedbackSeq != lastEmittedFeedbackSeq
        if (urgent || uiSyncAccumulatorSec >= 0.065f) {
            uiSyncAccumulatorSec = 0f
            pushSnapshot(snap, force = urgent)
        }
    }

    private fun spawnLidPopBurst(localPos: Vec3, isGold: Boolean) {
        val proto = lidBurstPrototype ?: return
        val lid = (proto.clone() ?: return).apply {
            setName("rush_lid_pop_${System.nanoTime()}")
            components.get<TransformComponent>()?.apply {
                position = Vector3(localPos.x, localPos.y + 0.055f, localPos.z)
                val s = if (isGold) 1.18f else 1.0f
                scaleVector = Vector3(s, s, s)
            }
        }
        applyIblReceiver(lid)
        arenaRoot.addChild(lid)
        activeLidPopAnims.add(
            LidPopAnim(
                entity = lid,
                posX = localPos.x,
                posY = localPos.y + 0.055f,
                posZ = localPos.z,
                velX = if (localPos.x >= 0f) 0.16f else -0.16f,
                velY = 0.62f,
                velZ = 0.10f,
            ),
        )
    }

    private fun updateLidPopAnimations(dt: Float) {
        if (activeLidPopAnims.isEmpty()) return
        val it = activeLidPopAnims.iterator()
        while (it.hasNext()) {
            val anim = it.next()
            anim.ageSec += dt
            if (anim.ageSec >= anim.durationSec) {
                runCatching { if (anim.entity.valid) anim.entity.destroy(recursively = true) }
                it.remove()
                continue
            }
            anim.velY -= 1.55f * dt
            anim.posX += anim.velX * dt
            anim.posY += anim.velY * dt
            anim.posZ += anim.velZ * dt
            anim.pitchDeg = (anim.pitchDeg + 260f * dt) % 360f
            anim.yawDeg = (anim.yawDeg + 420f * dt) % 360f
            val progress = (anim.ageSec / anim.durationSec).coerceIn(0f, 1f)
            val shrink = (1f - progress * progress).coerceAtLeast(0.05f)
            anim.entity.components.get<TransformComponent>()?.apply {
                position = Vector3(anim.posX, anim.posY, anim.posZ)
                eulerAngles = EulerAngles(anim.pitchDeg, anim.yawDeg, anim.pitchDeg * 0.4f)
                scaleVector = Vector3(shrink, shrink, shrink)
            }
        }
    }

    private fun syncPanelVisibility(snap: GameSnapshot) {
        val showTopHud = !snap.cleanRecordMode
        if (topHudHolder.valid && topHudHolder.selfEnabled != showTopHud) {
            @Suppress("DEPRECATION")
            topHudHolder.enabled = showTopHud
        }
        val showCenterCard = !snap.cleanRecordMode && snap.phase != GamePhase.PLAYING
        if (centerCardHolder.valid && centerCardHolder.selfEnabled != showCenterCard) {
            @Suppress("DEPRECATION")
            centerCardHolder.enabled = showCenterCard
        }
    }

    private fun pushSnapshot(snap: GameSnapshot, force: Boolean) {
        if (!force && snap.phase == lastEmittedPhase && snap.score == lastEmittedScore &&
            snap.phase != GamePhase.PLAYING
        ) {
            return
        }
        lastEmittedScore = snap.score
        lastEmittedPhase = snap.phase
        lastEmittedFeedbackSeq = snap.feedbackSeq
        val effectiveFeedback = if (assetsReady && snap.feedbackSeq == 0L) {
            "星阵就绪 · 捏合拆礼，挥手拍飞雪怪！"
        } else {
            snap.lastFeedbackText
        }
        onSnapshotChanged(snap.copy(assetsReady = assetsReady, lastFeedbackText = effectiveFeedback))
    }

    private fun syncDropEntities(activeDrops: List<FallingDrop>) {
        val activeIds = HashSet<Long>(activeDrops.size)
        for (drop in activeDrops) {
            activeIds.add(drop.id)
            val entity = activeDropEntities[drop.id] ?: spawnDropEntity(drop)
            entity.components.get<TransformComponent>()?.apply {
                position = Vector3(drop.position.x, drop.position.y, drop.position.z)
                val tilt = if (drop.isBattedAway) 42f else if (drop.type == DropItemType.CANDY_CANE) -16f else 8f
                eulerAngles = EulerAngles(tilt, drop.yawDeg, 0f)
            }
        }

        val iterator = activeDropEntities.entries.iterator()
        while (iterator.hasNext()) {
            val (id, ent) = iterator.next()
            if (id !in activeIds) {
                runCatching { if (ent.valid) ent.destroy(recursively = true) }
                iterator.remove()
            }
        }
    }

    private fun spawnDropEntity(drop: FallingDrop): Entity {
        val holder = Entity().apply {
            setName("$DROP_ENTITY_PREFIX${drop.id}")
            components.get<TransformComponent>()?.apply {
                position = Vector3(drop.position.x, drop.position.y, drop.position.z)
                eulerAngles = EulerAngles(0f, drop.yawDeg, 0f)
            }
            components.set(
                CollisionComponent(
                    collisionShape = listOf(ShapeResource.createSphere(drop.type.hitRadiusMeters)),
                    physicsMaterial = PhysicsMaterialResource(),
                ),
            )
            components.set(InteractableComponent())
            components.set(HoverEffectComponent())
        }

        val visual = dropPrototypes[drop.type]?.clone() ?: fallbackDrop(Color4(1f, 0.8f, 0.2f, 1f))
        applyIblReceiver(visual)
        holder.addChild(visual)
        arenaRoot.addChild(holder)
        activeDropEntities[drop.id] = holder
        return holder
    }

    private fun resolvePrefixedId(entity: Entity?, prefix: String): String? {
        var cur = entity
        var guard = 0
        while (cur != null && guard < 8) {
            val name = cur.getName()
            if (name.startsWith(prefix)) {
                return name.removePrefix(prefix)
            }
            cur = cur.getParent()
            guard++
        }
        return null
    }

    private fun syncEventsAndAudio() {
        val events = engine.drainEvents()
        for (event in events) {
            when (event) {
                is GameEvent.PlaySfx -> audio.playSfx(event.assetPath, event.localPosition)
                is GameEvent.SpawnBurst -> triggerBurst(event.localPosition, event.isGold, event.isBomb)
                is GameEvent.GiftLidPop -> spawnLidPopBurst(event.localPosition, event.isGold)
                GameEvent.FeverStarted -> {
                    triggerBurst(Vec3(-0.18f, 0.34f, 0f), isGold = true, isBomb = false)
                    triggerBurst(Vec3(0.18f, 0.34f, 0f), isGold = true, isBomb = false)
                }
                is GameEvent.RoundEnded -> {
                    persistNow()
                    if (event.rank.showsCrownTrophy) {
                        triggerBurst(Vec3(0f, 0.16f, 0f), isGold = true, isBomb = false)
                    }
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // GPU Particle Effects
    // -----------------------------------------------------------------------

    private fun setupParticles() {
        val tex = createSoftGlowTexture(64).also { it.toGlobal() }
        glowTexture = tex

        val snow = Entity().apply {
            setName("rush_ambient_snow")
            components.get<TransformComponent>()?.position = Vector3(0f, SantaDropEngine.PORTAL_Y, 0f)
        }
        arenaRoot.addChild(snow)
        val snowPc = ParticleComponent()
        snow.components.set(snowPc)
        configureSnowEmitter(snowPc, tex, feverActive = false)
        snowEntity = snow
        snowParticle = snowPc

        repeat(2) { idx ->
            val burst = Entity().apply {
                setName("rush_sparkle_burst_$idx")
                components.get<TransformComponent>()?.position = Vector3(0f, 0.2f, 0f)
            }
            arenaRoot.addChild(burst)
            val pc = ParticleComponent()
            burst.components.set(pc)
            configureBurstEmitter(pc, tex)
            burstEntities.add(burst)
            burstParticles.add(pc)
        }
    }

    private fun updateFeverVisuals(feverActive: Boolean) {
        portalSpotLightEntity?.components?.set(
            SpotLightComponent(
                color = if (feverActive) Color4(1.0f, 0.84f, 0.28f, 1f) else Color4(0.32f, 0.96f, 0.92f, 1f),
                intensity = if (feverActive) 26000f else 16000f,
                attenuationRadius = 6.5f,
                innerAngle = 28f,
                outerAngle = 52f,
                castsShadowEnabled = false,
            ),
        )
        val pc = snowParticle ?: return
        val tex = glowTexture ?: return
        configureSnowEmitter(pc, tex, feverActive = feverActive)
    }

    private fun configureSnowEmitter(pc: ParticleComponent, tex: TextureResource, feverActive: Boolean) {
        val colA = if (feverActive) Color4(1.0f, 0.90f, 0.28f, 0.98f) else Color4(0.90f, 0.98f, 1.0f, 0.90f)
        val colB = if (feverActive) Color4(1.0f, 0.56f, 0.22f, 0.95f) else Color4(0.46f, 0.95f, 0.92f, 0.85f)
        val rate = if (feverActive) 76f else 30f

        pc.isEmitting = true
        pc.isLoop = true
        pc.isMainSimulationEnabled = true
        pc.isSubSimulationEnabled = false
        pc.emitterShape = ParticleEmitterShape(
            type = ParticleEmitterShapeType.BOX,
            size = Vector3(0.60f, 0.06f, 0.60f),
            emissionLocation = ParticleEmissionLocation.VOLUME,
        )
        pc.birthRateFull = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.CONSTANT, rate, rate)

        pc.mainSimulation.apply {
            maxParticleCount = if (feverActive) 190 else 100
            simulationSpace = ParticleSpace.LOCAL
            startColor = ParticleColorVaryingProperty(ParticleVaryingPropertyType.RANDOM, colA, colB)
            startSize = ParticleFloatVaryingProperty(
                ParticleVaryingPropertyType.RANDOM,
                if (feverActive) 0.010f else 0.006f,
                if (feverActive) 0.022f else 0.013f,
            )
            startSpeed = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.RANDOM, 0.03f, 0.09f)
            startRotation = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.RANDOM, 0f, 360f)
            lifetime = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.RANDOM, 1.8f, 3.0f)
            emitSpreadingAngle = 45f
            isMotionEnabled = true
            acceleration = Vector3(0f, if (feverActive) -0.18f else -0.14f, 0f)
            drag = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.CONSTANT, 0.30f, 0.30f)
            isNoiseEnabled = true
            noiseStrength = if (feverActive) 0.14f else 0.06f
            noiseScale = 1.4f
            noiseAnimationSpeed = 0.8f
            isVortexEnabled = feverActive
            vortexStrength = if (feverActive) 1.2f else 0f
            isColorGradientEnabled = true
            colorGradient = ParticleColorGradient(Color4(1f, 1f, 1f, 0.95f), Color4(1f, 1f, 1f, 0f))
            isSizeCurveEnabled = true
            sizeCurveX.apply { curveType = ParticleCurveType.LINEAR; start = 1f; end = 0.4f }
            sizeCurveY.apply { curveType = ParticleCurveType.LINEAR; start = 1f; end = 0.4f }
            sizeCurveZ.apply { curveType = ParticleCurveType.LINEAR; start = 1f; end = 0.4f }
            particleType = ParticleType.BILLBOARD
            facingMode = ParticleFacingMode.CAMERA_POSITION
            sortOrder = ParticleSortOrder.INCREASING_AGE
            material.apply {
                materialType = ParticleMaterialType.DEFAULT_UNLIT
                blendingMode = ParticleBlendingMode.ADDITIVE
                colorMode = ParticleColorMode.MULTIPLY
                baseColorMap = tex
            }
        }
    }

    private fun configureBurstEmitter(pc: ParticleComponent, tex: TextureResource) {
        pc.isEmitting = false
        pc.isLoop = false
        pc.isMainSimulationEnabled = true
        pc.isSubSimulationEnabled = false
        pc.emissionDuration = ParticleFloatProperty(ParticlePropertyType.CONSTANT, 0.25f, 0.25f)
        pc.emitterShape = ParticleEmitterShape(
            type = ParticleEmitterShapeType.SPHERE,
            size = Vector3(0.04f, 0.04f, 0.04f),
            emissionLocation = ParticleEmissionLocation.SURFACE,
        )
        pc.birthRateFull = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.CONSTANT, 0f, 0f)
        pc.mainBurstCount = ParticleIntVaryingProperty(ParticleVaryingPropertyType.RANDOM, 28, 44)
        pc.mainBurstCycles = 1
        pc.mainBurstStartTime = 0f
        pc.mainBurstTime = 0.18f
        pc.mainBurstInterval = 0.15f
        pc.mainBurstProbability = 1.0f

        pc.mainSimulation.apply {
            maxParticleCount = 64
            simulationSpace = ParticleSpace.LOCAL
            startColor = ParticleColorVaryingProperty(
                ParticleVaryingPropertyType.RANDOM,
                Color4(1.0f, 0.88f, 0.25f, 1f),
                Color4(0.32f, 0.96f, 0.86f, 1f),
            )
            startSize = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.RANDOM, 0.012f, 0.024f)
            startSpeed = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.RANDOM, 0.30f, 0.68f)
            startRotation = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.RANDOM, 0f, 360f)
            lifetime = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.RANDOM, 0.55f, 1.05f)
            emitSpreadingAngle = 180f
            isMotionEnabled = true
            acceleration = Vector3(0f, -0.35f, 0f)
            isColorGradientEnabled = true
            colorGradient = ParticleColorGradient(Color4(1f, 1f, 1f, 1f), Color4(1f, 1f, 1f, 0f))
            particleType = ParticleType.BILLBOARD
            facingMode = ParticleFacingMode.CAMERA_POSITION
            sortOrder = ParticleSortOrder.INCREASING_AGE
            material.apply {
                materialType = ParticleMaterialType.DEFAULT_UNLIT
                blendingMode = ParticleBlendingMode.ADDITIVE
                colorMode = ParticleColorMode.MULTIPLY
                baseColorMap = tex
            }
        }
    }

    private fun triggerBurst(localPos: Vec3, isGold: Boolean, isBomb: Boolean) {
        if (burstEntities.isEmpty()) return
        val idx = burstCursor % burstEntities.size
        burstCursor++
        burstEntities[idx].components.get<TransformComponent>()?.position =
            Vector3(localPos.x, localPos.y, localPos.z)

        val colA = when {
            isBomb -> Color4(0.68f, 0.32f, 1.0f, 1f)
            isGold -> Color4(1.0f, 0.88f, 0.22f, 1f)
            else -> Color4(1.0f, 0.34f, 0.36f, 1f)
        }
        val colB = when {
            isBomb -> Color4(1.0f, 0.48f, 0.14f, 1f)
            isGold -> Color4(1.0f, 0.98f, 0.72f, 1f)
            else -> Color4(0.32f, 0.96f, 0.84f, 1f)
        }

        val pc = burstParticles[idx]
        pc.isEmitting = false
        pc.mainSimulation.startColor =
            ParticleColorVaryingProperty(ParticleVaryingPropertyType.RANDOM, colA, colB)
        pc.isEmitting = true
        burstTimersSec[idx] = 0.85f
    }

    // -----------------------------------------------------------------------
    // GLB Loading & Procedural Fallbacks
    // -----------------------------------------------------------------------

    private suspend fun loadGlbOrFallback(relPath: String, fallback: () -> Entity): Entity {
        val uri = AssetManifest.toAssetUri(relPath)
        val loaded = runCatching {
            withContext(Dispatchers.IO) {
                Entity.loadSuspend(uri)
            }
        }.onFailure { err ->
            Log.w(TAG, "GLB load fallback for $uri: ${err.message}")
        }.getOrNull()
        return loaded ?: fallback()
    }

    private fun fallbackPortal(): Entity {
        val mat = PhysicallyBasedMaterial.create(BlendingMode.OPAQUE).apply {
            setBaseColor(Color4(0.24f, 0.94f, 0.84f, 1f))
            setEmissiveColor(Color4(0.14f, 0.55f, 0.48f, 1f))
        }
        return ModelEntity(MeshResource.createTorus(0.25f, 0.018f), mat)
    }

    private fun fallbackSleigh(): Entity {
        val mat = PhysicallyBasedMaterial.create(BlendingMode.OPAQUE).apply {
            setBaseColor(Color4(0.88f, 0.12f, 0.16f, 1f))
        }
        return ModelEntity(MeshResource.createBox(Vector3(0.11f, 0.08f, 0.20f)), mat)
    }

    private fun fallbackFloorRing(): Entity {
        val mat = PhysicallyBasedMaterial.create(BlendingMode.OPAQUE).apply {
            setBaseColor(Color4(0.95f, 0.78f, 0.28f, 1f))
        }
        return ModelEntity(MeshResource.createTorus(0.28f, 0.012f), mat)
    }

    private fun fallbackTrophy(): Entity {
        val mat = PhysicallyBasedMaterial.create(BlendingMode.OPAQUE).apply {
            setBaseColor(Color4(1.0f, 0.82f, 0.24f, 1f))
            setMetallic(0.9f)
        }
        return ModelEntity(MeshResource.createCone(height = 0.14f, radius = 0.06f), mat)
    }

    private fun fallbackDrop(color: Color4): Entity {
        val mat = PhysicallyBasedMaterial.create(BlendingMode.OPAQUE).apply {
            setBaseColor(color)
            setRoughness(0.3f)
        }
        return ModelEntity(MeshResource.createBox(Vector3(0.09f, 0.09f, 0.09f)), mat)
    }

    private fun createSoftGlowTexture(size: Int): TextureResource {
        val cx = size / 2f
        val cy = size / 2f
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        for (y in 0 until size) {
            for (x in 0 until size) {
                val dx = x - cx
                val dy = y - cy
                val d = (sqrt(dx * dx + dy * dy) / cx).coerceIn(0f, 1f)
                val alpha = (255f * (1f - d) * (1f - d)).toInt().coerceIn(0, 255)
                bmp.setPixel(x, y, AndroidColor.argb(alpha, 255, 255, 255))
            }
        }
        return TextureResource.create(bmp)
    }

    companion object {
        private const val TAG = "RushSceneController"
        private const val DROP_ENTITY_PREFIX = "drop_"
        private const val TROPHY_ENTITY_PREFIX = "trophy_"
        private const val PX_TO_METER = 1f / 1300f

        const val ATTACHMENT_TOP_HUD_ID = "rush_top_hud_panel"
        const val ATTACHMENT_BOTTOM_BAR_ID = "rush_bottom_bar_panel"
        const val ATTACHMENT_CENTER_CARD_ID = "rush_center_card_panel"

        // Centered VisionOS / PICO OS 6 native Spatial Glass panel positions (x = 0.0, 100% inside neutral [0,0,0] FOV!)
        private val TOP_HUD_POS = Vector3(0.0f, 1.88f, -1.18f)
        private val TOP_HUD_ROT = EulerAngles(8f, 0f, 0f)
        private const val TOP_HUD_SCALE = 1.06f

        private val BOTTOM_BAR_POS = Vector3(0.0f, 1.04f, -1.04f)
        private val BOTTOM_BAR_ROT = EulerAngles(-8f, 0f, 0f)
        private const val BOTTOM_BAR_SCALE = 1.02f

        private val CENTER_CARD_POS = Vector3(0.0f, 1.46f, -1.14f)
        private const val CENTER_CARD_SCALE = 1.06f
    }
}
