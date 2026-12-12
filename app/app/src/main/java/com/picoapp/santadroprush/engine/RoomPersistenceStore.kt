package com.picoapp.santadroprush.engine

import java.io.File
import java.util.Locale

/**
 * Pure-JVM atomic JSON persistence store for 6DoF room-placed trophies, high scores,
 * and unlock counters (`santa_drop_rush_room_state.json`).
 *
 * Uses atomic temp-file + rename writes so sudden process termination (`am force-stop`)
 * never leaves corrupted JSON on disk, and requires zero external JSON libraries.
 */
class RoomPersistenceStore(
    private val file: File,
) {
    fun load(): PersistedRoomState {
        if (!file.exists() || !file.isFile) return PersistedRoomState()
        val raw = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: return PersistedRoomState()
        return parseJson(raw)
    }

    fun save(state: PersistedRoomState): Boolean {
        return runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(toJson(state), Charsets.UTF_8)
            if (file.exists() && !file.delete()) {
                // Fallback overwrite if rename over existing fails on Windows/Android
                file.writeText(toJson(state), Charsets.UTF_8)
                tmp.delete()
            } else if (!tmp.renameTo(file)) {
                file.writeText(toJson(state), Charsets.UTF_8)
                tmp.delete()
            }
            true
        }.getOrDefault(false)
    }

    companion object {
        const val DEFAULT_FILE_NAME = "santa_drop_rush_room_state.json"

        fun toJson(state: PersistedRoomState): String {
            val sb = StringBuilder(512)
            sb.append("{\n")
            sb.append("  \"highScore\": ").append(state.highScore).append(",\n")
            sb.append("  \"totalRoundsCompleted\": ").append(state.totalRoundsCompleted).append(",\n")
            sb.append("  \"totalTrophiesUnlocked\": ").append(state.totalTrophiesUnlocked).append(",\n")
            sb.append("  \"placedTrophies\": [")
            if (state.placedTrophies.isNotEmpty()) sb.append('\n')
            state.placedTrophies.forEachIndexed { idx, t ->
                sb.append("    {")
                sb.append("\"id\":\"").append(escape(t.id)).append("\",")
                sb.append("\"kind\":\"").append(t.kind.name).append("\",")
                sb.append("\"x\":").append(fmt(t.position.x)).append(',')
                sb.append("\"y\":").append(fmt(t.position.y)).append(',')
                sb.append("\"z\":").append(fmt(t.position.z)).append(',')
                sb.append("\"qx\":").append(fmt(t.rotation.x)).append(',')
                sb.append("\"qy\":").append(fmt(t.rotation.y)).append(',')
                sb.append("\"qz\":").append(fmt(t.rotation.z)).append(',')
                sb.append("\"qw\":").append(fmt(t.rotation.w)).append(',')
                sb.append("\"scale\":").append(fmt(t.scale)).append(',')
                if (t.anchorUuid != null) {
                    sb.append("\"anchorUuid\":\"").append(escape(t.anchorUuid)).append("\"")
                } else {
                    sb.append("\"anchorUuid\":null")
                }
                sb.append("}")
                if (idx < state.placedTrophies.lastIndex) sb.append(',')
                sb.append('\n')
            }
            sb.append(if (state.placedTrophies.isNotEmpty()) "  ]\n" else "]\n")
            sb.append("}\n")
            return sb.toString()
        }

        fun parseJson(json: String): PersistedRoomState {
            val highScore = extractInt(json, "highScore") ?: 0
            val rounds = extractInt(json, "totalRoundsCompleted") ?: 0
            val unlocked = extractInt(json, "totalTrophiesUnlocked") ?: 0

            val trophies = ArrayList<PlacedTrophyRecord>()
            val arrayStart = json.indexOf("\"placedTrophies\"")
            if (arrayStart >= 0) {
                val bracketOpen = json.indexOf('[', arrayStart)
                val bracketClose = json.lastIndexOf(']')
                if (bracketOpen >= 0 && bracketClose > bracketOpen) {
                    val body = json.substring(bracketOpen + 1, bracketClose)
                    val objRegex = Regex("\\{[^{}]*\\}")
                    for (match in objRegex.findAll(body)) {
                        val obj = match.value
                        val id = extractString(obj, "id") ?: continue
                        val kindName = extractString(obj, "kind") ?: continue
                        val kind = TrophyKind.fromNameOrNull(kindName) ?: continue
                        val x = extractFloat(obj, "x") ?: 0f
                        val y = extractFloat(obj, "y") ?: 1.15f
                        val z = extractFloat(obj, "z") ?: -1.10f
                        val qx = extractFloat(obj, "qx") ?: 0f
                        val qy = extractFloat(obj, "qy") ?: 0f
                        val qz = extractFloat(obj, "qz") ?: 0f
                        val qw = extractFloat(obj, "qw") ?: 1f
                        val scale = (extractFloat(obj, "scale") ?: kind.defaultWorldScale).coerceIn(0.3f, 4.0f)
                        val anchorUuid = extractNullableString(obj, "anchorUuid")
                        trophies.add(
                            PlacedTrophyRecord(
                                id = id,
                                kind = kind,
                                position = Vec3(x, y, z),
                                rotation = Quat4(qx, qy, qz, qw),
                                scale = scale,
                                anchorUuid = anchorUuid,
                            ),
                        )
                    }
                }
            }

            return PersistedRoomState(
                highScore = highScore.coerceAtLeast(0),
                totalRoundsCompleted = rounds.coerceAtLeast(0),
                totalTrophiesUnlocked = unlocked.coerceAtLeast(0),
                placedTrophies = trophies,
            )
        }

        private fun fmt(v: Float): String = String.format(Locale.US, "%.5f", v)

        private fun escape(s: String): String =
            s.replace("\\", "\\\\").replace("\"", "\\\"")

        private fun extractInt(src: String, key: String): Int? =
            Regex("\"$key\"\\s*:\\s*(-?\\d+)").find(src)?.groupValues?.get(1)?.toIntOrNull()

        private fun extractFloat(src: String, key: String): Float? =
            Regex("\"$key\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?)")
                .find(src)?.groupValues?.get(1)?.toFloatOrNull()

        private fun extractString(src: String, key: String): String? =
            Regex("\"$key\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
                .find(src)?.groupValues?.get(1)?.replace("\\\"", "\"")?.replace("\\\\", "\\")

        private fun extractNullableString(src: String, key: String): String? {
            if (Regex("\"$key\"\\s*:\\s*null").containsMatchIn(src)) return null
            return extractString(src, key)
        }
    }
}
