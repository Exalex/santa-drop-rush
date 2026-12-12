package com.picoapp.santadroprush.engine

/**
 * Canonical V3 asset manifest for Santa Drop Rush MR (《圣诞老人空投大作战 MR》).
 * All paths map 1:1 to `app/app/src/main/assets/` verified by `assets-src/validate_assets.py`.
 */
object AssetManifest {
    const val ASSET_URI_PREFIX: String = "asset://"

    fun toAssetUri(relativePath: String): String =
        if (relativePath.startsWith(ASSET_URI_PREFIX)) relativePath else "$ASSET_URI_PREFIX$relativePath"

    object EnvMaps {
        const val HOLIDAY_STUDIO = "envmaps/holiday_studio.hdr"
    }

    object Models {
        const val AURORA_PORTAL = "models/aurora_portal.glb"
        const val SANTA_SLEIGH = "models/santa_sleigh.glb"
        const val GIFT_BOX_RED = "models/gift_box_red.glb"
        const val GIFT_BOX_GOLD = "models/gift_box_gold.glb"
        const val GIFT_LID_BURST = "models/gift_lid_burst.glb"
        const val CANDY_CANE = "models/candy_cane.glb"
        const val BOMB_SNOW_IMP = "models/bomb_snow_imp.glb"
        const val TROPHY_CROWN = "models/trophy_crown.glb"
        const val FLOOR_RING = "models/floor_ring.glb"

        val ALL = listOf(
            AURORA_PORTAL,
            SANTA_SLEIGH,
            GIFT_BOX_RED,
            GIFT_BOX_GOLD,
            GIFT_LID_BURST,
            CANDY_CANE,
            BOMB_SNOW_IMP,
            TROPHY_CROWN,
            FLOOR_RING,
        )
    }

    /** Exact bulb coordinates inside `floor_ring.glb` for warm Victorian lantern PointLights. */
    val FLOOR_RING_LANTERN_BULBS_LOCAL: List<Vec3> = listOf(
        Vec3(0.2015f, 0.1271f, 0.2015f),
        Vec3(-0.2753f, 0.1271f, 0.0738f),
        Vec3(-0.2015f, 0.1271f, -0.2015f),
        Vec3(0.2753f, 0.1271f, -0.0738f),
    )

    object Audio {
        const val BGM_RUSH = "audio/bgm_rush.wav"
        const val SFX_CATCH_1 = "audio/sfx_catch_1.wav"
        const val SFX_CATCH_2 = "audio/sfx_catch_2.wav"
        const val SFX_CATCH_3 = "audio/sfx_catch_3.wav"
        const val SFX_GOLD_GIFT = "audio/sfx_gold_gift.wav"
        const val SFX_BOMB_HIT = "audio/sfx_bomb_hit.wav"
        const val SFX_FEVER_START = "audio/sfx_fever_start.wav"
        const val SFX_ROUND_END = "audio/sfx_round_end.wav"
        const val SFX_UI_CLICK = "audio/sfx_ui_click.wav"

        val ALL = listOf(
            BGM_RUSH,
            SFX_CATCH_1,
            SFX_CATCH_2,
            SFX_CATCH_3,
            SFX_GOLD_GIFT,
            SFX_BOMB_HIT,
            SFX_FEVER_START,
            SFX_ROUND_END,
            SFX_UI_CLICK,
        )
    }

    fun catchSfxForCombo(combo: Int): String = when {
        combo >= 6 -> Audio.SFX_CATCH_3
        combo >= 3 -> Audio.SFX_CATCH_2
        else -> Audio.SFX_CATCH_1
    }

    fun modelForDropType(type: DropItemType): String = when (type) {
        DropItemType.GIFT_RED -> Models.GIFT_BOX_RED
        DropItemType.GIFT_GOLD -> Models.GIFT_BOX_GOLD
        DropItemType.CANDY_CANE -> Models.CANDY_CANE
        DropItemType.BOMB_SNOW_IMP -> Models.BOMB_SNOW_IMP
    }

    fun modelForTrophyKind(kind: TrophyKind): String = when (kind) {
        TrophyKind.ROYAL_CROWN -> Models.TROPHY_CROWN
        TrophyKind.GOLD_GIFT -> Models.GIFT_BOX_GOLD
        TrophyKind.RED_GIFT -> Models.GIFT_BOX_RED
        TrophyKind.CANDY_CANE -> Models.CANDY_CANE
    }
}
