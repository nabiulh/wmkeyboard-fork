package com.wasimaster.wmkeyboard.core.script

/**
 * Samsung languages (stripped to English, Bangla, Arabic only).
 */
object SamsungLanguages {
    val all: List<LanguageDef> = emptyList()
}

/**
 * Samsung asset layouts for Arabic, Bangla, and English.
 */
object SamsungExtraLayouts {
    val byLanguage: Map<String, List<String>> = mapOf(
        "ar" to listOf("asset_sam_ar_arabic_2", "asset_sam_ar_arabic_2_western"),
        "bn" to listOf("asset_sam_bn_alphabetical", "asset_sam_bn_columns"),
        "en" to listOf("asset_sam_en_qwerty"),
    )
}
