package com.wasimaster.wmkeyboard.core.script

/**
 * The languages with a handwriting pad of their own (English, Bangla, Arabic).
 */
object HandwritingLanguages {

    private val ids: Set<String> = setOf("ar", "bn", "en")

    /** The pad of the language [languageId], or nothing. */
    fun layoutIds(languageId: String): List<String> =
        if (languageId in ids) listOf("asset_hw_$languageId") else emptyList()
}
