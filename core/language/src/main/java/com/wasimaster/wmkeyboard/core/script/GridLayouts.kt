package com.wasimaster.wmkeyboard.core.script

/**
 * Grid/flick/thumbkey asset layouts for Arabic, Bangla, and English.
 */
object GridLayouts {
    val extraLayoutIds: Map<String, List<String>> = mapOf(
        "ar" to listOf("asset_ar_levant_thumbkey"),
        "bn" to listOf("asset_bn_avro_flick", "asset_bn_khipro_flick", "asset_bn_avro_thumbkey", "asset_bn_thumbkey"),
        "en" to listOf("asset_en_flick", "asset_en_europe_thumbkey", "asset_en_thumbkey"),
    )
}
