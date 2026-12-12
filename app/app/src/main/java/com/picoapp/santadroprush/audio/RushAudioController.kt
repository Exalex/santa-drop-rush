package com.picoapp.santadroprush.audio

import android.os.SystemClock
import android.util.Log
import com.pico.spatial.core.ecs.ChannelAudioComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.LoadType
import com.pico.spatial.core.ecs.ObjectAudioComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.audio.AudioInterpolatorType
import com.pico.spatial.core.ecs.audio.AudioPlayerController
import com.pico.spatial.core.ecs.audio.Directivity
import com.pico.spatial.core.ecs.audio.DistanceAttenuationMode
import com.pico.spatial.core.ecs.resource.AudioResource
import com.pico.spatial.core.math.Vector3
import com.picoapp.santadroprush.engine.AssetManifest
import com.picoapp.santadroprush.engine.Vec3
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Spatial audio controller for Santa Drop Rush MR on PICO Spatial SDK 6.3.4.
 *
 * - Stereo looping holiday chiptune/bell BGM (`bgm_rush.wav`) via [ChannelAudioComponent].
 * - 8 mono point-source spatial SFX via bounded [ObjectAudioComponent] emitter pools (3D HRTF).
 * - Strictly respects the PICO Spatial SDK 40-instance [AudioPlayerController] cap (uses <= 16).
 */
class RushAudioController {

    private data class PooledEmitter(
        val entity: Entity,
        val controller: AudioPlayerController,
    )

    private data class EmitterPool(
        val emitters: List<PooledEmitter>,
        var cursor: Int = 0,
        var lastPlayedMs: Long = 0L,
    )

    private var audioRoot: Entity? = null
    private var bgmController: AudioPlayerController? = null
    private val loadedResources = LinkedHashMap<String, AudioResource>()
    private val sfxPools = LinkedHashMap<String, EmitterPool>()

    private var initialized: Boolean = false
    private var released: Boolean = false
    private var soundEnabled: Boolean = true

    suspend fun initialize(parentEntity: Entity) {
        if (initialized || released) return

        val resourcesByKey = withContext(Dispatchers.IO) {
            val map = LinkedHashMap<String, AudioResource>(AssetManifest.Audio.ALL.size)
            for (rel in AssetManifest.Audio.ALL) {
                val uri = AssetManifest.toAssetUri(rel)
                val name = rel.substringAfterLast('/').substringBeforeLast('.')
                runCatching {
                    AudioResource.load(
                        name = name,
                        path = uri,
                        loadType = LoadType.FROM_ASSETS,
                    )
                }.onSuccess { res ->
                    if (res.valid) {
                        map[rel] = res
                    } else {
                        Log.w(TAG, "Invalid AudioResource after load: $uri")
                    }
                }.onFailure { err ->
                    Log.w(TAG, "Failed loading AudioResource $uri: ${err.message}")
                }
            }
            map
        }

        withContext(Dispatchers.Main) {
            if (released) {
                resourcesByKey.values.forEach { runCatching { it.close() } }
                return@withContext
            }

            loadedResources.putAll(resourcesByKey)
            val root = Entity().apply { setName("rush_audio_root") }
            audioRoot = root
            parentEntity.addChild(root)

            // 1. Stereo looping BGM on ChannelAudioComponent
            loadedResources[AssetManifest.Audio.BGM_RUSH]?.let { bgmRes ->
                val bgmEntity = Entity().apply {
                    setName("audio_bgm_rush")
                    components.set(ChannelAudioComponent(volume = BGM_VOLUME))
                }
                root.addChild(bgmEntity)
                val ctrl = bgmEntity.prepareAudio(bgmRes)
                if (ctrl.valid) {
                    ctrl.setLoop(true)
                    ctrl.setVolume(if (soundEnabled) BGM_VOLUME else 0f)
                    if (soundEnabled) {
                        runCatching { ctrl.play() }
                    }
                    bgmController = ctrl
                }
            }

            // 2. Pooled 3D HRTF ObjectAudioComponent emitters for all 8 mono SFX
            var totalControllers = if (bgmController != null) 1 else 0
            for (rel in AssetManifest.Audio.ALL) {
                if (rel == AssetManifest.Audio.BGM_RUSH) continue
                val res = loadedResources[rel] ?: continue
                val poolSize = poolSizeFor(rel)
                val emitters = ArrayList<PooledEmitter>(poolSize)
                val base = rel.substringAfterLast('/').substringBeforeLast('.')
                val isUi = rel == AssetManifest.Audio.SFX_UI_CLICK

                for (slot in 0 until poolSize) {
                    if (totalControllers >= MAX_CONTROLLERS) break
                    val ent = Entity().apply {
                        setName("audio_${base}_$slot")
                        components.get<TransformComponent>()?.position = Vector3.ZERO
                        components.set(
                            ObjectAudioComponent(
                                volume = volumeFor(rel),
                                directivity = Directivity(pattern = 0f, sharpness = 0f),
                                distanceAttenuationMode = if (isUi) {
                                    DistanceAttenuationMode.FIXED
                                } else {
                                    DistanceAttenuationMode.INVERSE_SQUARED
                                },
                                reverbVolume = if (isUi) 0.12f else 0.35f,
                                soundRadiusLevel = 0.18f,
                            ),
                        )
                    }
                    root.addChild(ent)
                    val ctrl = ent.prepareAudio(res)
                    if (ctrl.valid) {
                        ctrl.setLoop(false)
                        ctrl.setVolume(if (soundEnabled) volumeFor(rel) else 0f)
                        emitters.add(PooledEmitter(ent, ctrl))
                        totalControllers++
                    }
                }
                if (emitters.isNotEmpty()) {
                    sfxPools[rel] = EmitterPool(emitters)
                }
            }

            initialized = true
            Log.i(TAG, "RushAudioController initialized with $totalControllers/$MAX_CONTROLLERS controllers.")
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        if (soundEnabled == enabled) return
        soundEnabled = enabled
        if (!initialized || released) return

        bgmController?.let { ctrl ->
            if (ctrl.valid) {
                runCatching {
                    if (enabled) {
                        if (!ctrl.isPlaying()) ctrl.play()
                        ctrl.fade(BGM_VOLUME, 200L, AudioInterpolatorType.CUBIC)
                    } else {
                        ctrl.fade(0f, 180L, AudioInterpolatorType.CUBIC)
                        if (ctrl.isPlaying()) ctrl.pause()
                    }
                }
            }
        }

        sfxPools.forEach { (key, pool) ->
            val vol = if (enabled) volumeFor(key) else 0f
            pool.emitters.forEach { e ->
                if (e.controller.valid) {
                    runCatching {
                        e.controller.setVolume(vol)
                        if (!enabled && e.controller.isPlaying()) {
                            e.controller.stop()
                        }
                    }
                }
            }
        }
    }

    fun playSfx(assetPath: String, localPos: Vec3) {
        if (!initialized || released || !soundEnabled) return
        val key = assetPath.removePrefix(AssetManifest.ASSET_URI_PREFIX)
        val pool = sfxPools[key] ?: return

        val now = SystemClock.elapsedRealtime()
        if (now - pool.lastPlayedMs < RETRIGGER_GUARD_MS) return
        pool.lastPlayedMs = now

        val chosen = pool.emitters.firstOrNull { it.controller.valid && !it.controller.isPlaying() }
            ?: pool.emitters[pool.cursor % pool.emitters.size].also {
                pool.cursor = (pool.cursor + 1) % pool.emitters.size
            }

        chosen.entity.components.get<TransformComponent>()?.position =
            Vector3(localPos.x, localPos.y, localPos.z)

        val ctrl = chosen.controller
        if (!ctrl.valid) return
        runCatching {
            if (ctrl.isPlaying()) ctrl.stop()
            ctrl.setVolume(volumeFor(key))
            ctrl.seekTo(0L)
            ctrl.play()
        }.onFailure { err ->
            Log.w(TAG, "Failed playing SFX $key: ${err.message}")
        }
    }

    fun release() {
        if (released) return
        released = true
        initialized = false

        bgmController?.let { ctrl ->
            runCatching {
                if (ctrl.valid && ctrl.isPlaying()) ctrl.stop()
                ctrl.close()
            }
        }
        bgmController = null

        sfxPools.values.forEach { pool ->
            pool.emitters.forEach { e ->
                runCatching {
                    if (e.controller.valid && e.controller.isPlaying()) e.controller.stop()
                    e.controller.close()
                }
            }
        }
        sfxPools.clear()

        loadedResources.values.forEach { res -> runCatching { res.close() } }
        loadedResources.clear()

        audioRoot?.let { root ->
            runCatching { if (root.valid) root.destroy(recursively = true) }
        }
        audioRoot = null
    }

    private fun poolSizeFor(rel: String): Int = when (rel) {
        AssetManifest.Audio.SFX_CATCH_1,
        AssetManifest.Audio.SFX_CATCH_2,
        AssetManifest.Audio.SFX_CATCH_3,
        AssetManifest.Audio.SFX_GOLD_GIFT,
        AssetManifest.Audio.SFX_BOMB_HIT -> 2
        else -> 1
    }

    private fun volumeFor(rel: String): Float = when (rel) {
        AssetManifest.Audio.SFX_UI_CLICK -> 0.55f
        AssetManifest.Audio.SFX_FEVER_START -> 0.96f
        AssetManifest.Audio.SFX_ROUND_END -> 0.96f
        AssetManifest.Audio.SFX_GOLD_GIFT -> 0.92f
        else -> 0.86f
    }

    companion object {
        private const val TAG = "RushAudioController"
        private const val MAX_CONTROLLERS = 20
        private const val BGM_VOLUME = 0.48f
        private const val RETRIGGER_GUARD_MS = 35L
    }
}
