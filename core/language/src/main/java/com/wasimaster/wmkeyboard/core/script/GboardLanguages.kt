package com.wasimaster.wmkeyboard.core.script

/**
 * Gboard asset layouts for Arabic, Bangla, and English.
 */
object GboardLanguages {
    val all: List<LanguageDef> = emptyList()

    val extraLayoutIds: Map<String, List<String>> = mapOf(
        "ar" to listOf("asset_gb_ar_arabic_two"),
        "bn" to listOf("asset_gb_bn_bengali_bangladesh"),
        "en" to listOf(
            "asset_gb_en_qwerty",
            "asset_gb_en_english_philippines",
            "asset_gb_en_pcqwerty",
        ),
    )
}
