package com.wasimaster.wmkeyboard.core.script

/**
 * Keyman asset layouts for Arabic, Bangla, and English.
 */
object KeymanLanguages {
    val all: List<LanguageDef> = emptyList()

    val extraLayoutIds: Map<String, List<String>> = mapOf(
        "ar" to listOf(
            "asset_kmn_arabic_flick",
            "asset_kmn_arabic_w_o_dots",
            "asset_kmn_basic_kbda1",
            "asset_kmn_basic_kbda2",
            "asset_kmn_basic_kbda3",
            "asset_kmn_rac_arabic",
            "asset_kmn_sil_arabic_phonetic",
            "asset_kmn_arabic_izza",
        ),
        "bn" to listOf(
            "asset_kmn_bangla_joy",
            "asset_kmn_bangla_munir",
            "asset_kmn_bangla_probhat",
            "asset_kmn_basic_kbdinbe2",
            "asset_kmn_basic_kbdinben",
            "asset_kmn_itrans_bengali",
            "asset_kmn_nlci_bengali_winscript",
            "asset_kmn_sil_bengali_phonetic",
        ),
        "en" to listOf(
            "asset_kmn_basic_kbddv",
            "asset_kmn_basic_kbdinen",
            "asset_kmn_basic_kbdir",
            "asset_kmn_basic_kbduk",
            "asset_kmn_basic_kbdus",
            "asset_kmn_basic_kbdusa",
            "asset_kmn_basic_kbdusl",
            "asset_kmn_basic_kbdusr",
            "asset_kmn_basic_kbdusx",
            "asset_kmn_engram",
            "asset_kmn_engram_en",
            "asset_kmn_indigenous_nt",
            "asset_kmn_mitterhofer",
            "asset_kmn_postmodern_english_uk_dualstroke",
            "asset_kmn_postmodern_english_uk_natural",
            "asset_kmn_postmodern_english_us_dualstroke",
            "asset_kmn_postmodern_english_us_natural",
            "asset_kmn_symbolic_logic",
            "asset_kmn_xpert",
        ),
    )

    val mergedInto: Map<String, String> = emptyMap()
}
