package com.wasimaster.wmkeyboard.core.script

import com.wasimaster.wmkeyboard.core.layout.AssetLayouts
import com.wasimaster.wmkeyboard.core.layout.BuiltInLayouts

/**
 * A language the keyboard offers, and everything language-level that used to hang
 * off the `InputMode`/`KeyboardLanguage` enums: the dictionary folder, the
 * dictation/hint locale, which layouts belong to it, and which script it writes.
 */
data class LanguageDef(
    val id: String,
    val displayName: String,
    val englishName: String,
    val script: ScriptId,
    val localeTag: String,
    val layoutIds: List<String>,
    val bundledDictionary: Boolean = false,
    val numeralSystem: NumeralSystem = NumeralSystem.LATIN,
    val spacedPunctuation: String = "",
    val spacedOpeners: String = "",
    val letterCaseIsSpelling: Boolean = false,
    val apostropheIsLetter: Boolean = false,
    val periodAlternates: List<String>? = null,
) {
    /** English-language convenience, preserving the old `InputMode.isEnglish` reads. */
    val isEnglish: Boolean get() = id == "en"
}

/**
 * Stripped-down language registry offering English, Bangla (including Banglish),
 * and Arabic (including Arabizi) with all their layouts and features.
 */
object LanguageRegistry {

    private val handWritten: List<LanguageDef> = listOf(
        LanguageDef(
            id = "en",
            displayName = "English",
            englishName = "English",
            script = ScriptId.LATIN,
            localeTag = "en-US",
            layoutIds = listOf(
                BuiltInLayouts.QWERTY_ID,
                AssetLayouts.EN_QWERTZ_ID,
                BuiltInLayouts.AZERTY_ID,
                BuiltInLayouts.DVORAK_ID,
                BuiltInLayouts.COLEMAK_ID,
                BuiltInLayouts.WORKMAN_ID,
                BuiltInLayouts.HALMAK_ID,
                BuiltInLayouts.T9_ID,
                BuiltInLayouts.COMPACT_ID,
                AssetLayouts.EN_ONE_ROW_ID,
                AssetLayouts.EN_HEX_QWERTY_ID,
                AssetLayouts.EN_HEX_ABC_ID,
                AssetLayouts.EN_HEX_LARGE_ID,
                AssetLayouts.EN_COLEMAK_DH_ID,
                AssetLayouts.EN_NALMY_ID,
                AssetLayouts.EN_SANGALINE_ID,
                AssetLayouts.EN_CLEARFLOW_ID,
                AssetLayouts.EN_KASROZ_ID,
                AssetLayouts.EN_COLEMAK_DH_ANSI_ID,
                AssetLayouts.EN_UNEXPECTED_QWERTY_ID,
            ),
            bundledDictionary = true,
        ),
        LanguageDef(
            id = "bn",
            displayName = "বাংলা · Bangla",
            englishName = "Bangla",
            script = ScriptId.BENGALI,
            localeTag = "bn-BD",
            layoutIds = listOf(
                BuiltInLayouts.AVRO_ID,
                BuiltInLayouts.BORNO_ID,
                BuiltInLayouts.KHIPRO_ID,
                BuiltInLayouts.KHIPRO_DARK_ID,
                BuiltInLayouts.PROBHAT_ID,
                BuiltInLayouts.JATIYA_ID,
                BuiltInLayouts.BSTI_ID,
                AssetLayouts.BN_BAISHAKHI_ID,
                AssetLayouts.BN_BORNONA_ID,
                AssetLayouts.BN_INSCRIPT_ID,
                AssetLayouts.BN_MAYABI_ID,
                AssetLayouts.BN_SAMSUNG_ID,
                AssetLayouts.BN_AKKHOR_ID,
                AssetLayouts.BN_UNIJOY_ID,
                AssetLayouts.BN_OLD_ID,
                AssetLayouts.BN_T9_ID,
                AssetLayouts.BN_AVRO_ONE_ROW_ID,
            ),
            bundledDictionary = true,
            numeralSystem = NumeralSystem.BENGALI,
        ),
        LanguageDef(
            id = "ar",
            displayName = "العربية · Arabic",
            englishName = "Arabic",
            script = ScriptId.ARABIC,
            localeTag = "ar-SA",
            layoutIds = listOf(
                BuiltInLayouts.ARABIC_ID,
                BuiltInLayouts.ARABIC_PHONETIC_ID,
                AssetLayouts.AR_HIJAI_ID,
                AssetLayouts.AR_LEGACY_ID,
                AssetLayouts.AR_LETTERS_ID,
                AssetLayouts.AR_LULUA_ID,
                AssetLayouts.AR_T9_ID,
            ),
            numeralSystem = NumeralSystem.ARABIC_INDIC,
        ),
    )

    private val handWrittenMore: List<LanguageDef> = listOf(
        LanguageDef(
            id = "ar_rom",
            displayName = "Arabizi · Arabic (Romanized)",
            englishName = "Arabic (Romanized)",
            script = ScriptId.LATIN,
            localeTag = "ar-Latn",
            layoutIds = listOf(AssetLayouts.AR_ROM_ID, AssetLayouts.AR_ROM_T9_ID),
        ),
        LanguageDef(
            id = "bn_rom",
            displayName = "Banglish · Bangla (Romanized)",
            englishName = "Bangla (Romanized)",
            script = ScriptId.LATIN,
            localeTag = "bn-Latn",
            layoutIds = listOf(
                AssetLayouts.BN_ROM_ID,
                AssetLayouts.BN_ROM_SHOROLIPI_ID,
                AssetLayouts.BN_ROM_T9_ID,
                AssetLayouts.BN_ROM_ONE_ROW_ID,
            ),
        ),
    )

    private val handWrittenAll: List<LanguageDef> =
        (handWritten + handWrittenMore + CorpusLanguages.all).map(::withOtherTables)

    private val generatedAll: List<LanguageDef> by lazy {
        val viewer = ContestedRegionNames.viewerRegion()
        (KeymanLanguages.all + GboardLanguages.all + SamsungLanguages.all + RomanizedLanguages.all)
            .map { withOtherTables(ContestedRegionNames.forViewer(it, viewer)) }
    }

    /** [lang] with the layouts the tables of layouts by language give it. */
    private fun withOtherTables(lang: LanguageDef): LanguageDef {
        val extra = KeymanLanguages.extraLayoutIds[lang.id].orEmpty() + GboardLanguages.extraLayoutIds[lang.id].orEmpty() +
            SamsungExtraLayouts.byLanguage[lang.id].orEmpty() + RomanizedLanguages.extraLayoutIds[lang.id].orEmpty() +
            PortedLayouts.extraLayoutIds[lang.id].orEmpty() + GridLayouts.extraLayoutIds[lang.id].orEmpty() +
            CompactLayouts.extraLayoutIds[lang.id].orEmpty() + HandwritingLanguages.layoutIds(lang.id)
        return if (extra.isEmpty()) lang else lang.copy(layoutIds = lang.layoutIds + extra)
    }

    val all: List<LanguageDef> by lazy { handWrittenAll + generatedAll }

    /** The stand-in for an id this build does not recognise. Never surfaced in UI. */
    val GENERIC: LanguageDef = LanguageDef(
        id = "und",
        displayName = "Unknown",
        englishName = "Unknown",
        script = ScriptId.LATIN,
        localeTag = "und",
        layoutIds = emptyList(),
    )

    private val index: Map<String, LanguageDef> = handWrittenAll.associateBy { it.id }

    private val byLayout: Map<String, LanguageDef> = buildMap {
        for (lang in handWrittenAll) for (layoutId in lang.layoutIds) putIfAbsent(layoutId, lang)
    }

    private val keymanIndex: Map<String, LanguageDef> by lazy {
        generatedAll.associateBy { it.id }
    }

    private val keymanByLayout: Map<String, LanguageDef> by lazy {
        buildMap {
            for (lang in generatedAll) for (layoutId in lang.layoutIds) putIfAbsent(layoutId, lang)
        }
    }

    fun byId(id: String): LanguageDef =
        index[id]
            ?: keymanIndex[id]
            ?: KeymanLanguages.mergedInto[id]?.let(index::get)
            ?: replacedBy[id]?.let { keymanIndex[it] }
            ?: GENERIC

    private val replacedBy = emptyMap<String, String>()

    fun byLocale(tag: String): LanguageDef? {
        val primary = tag.replace('_', '-').substringBefore('-').lowercase()
        if (primary.isEmpty()) return null
        fun match(lang: LanguageDef) =
            lang.id == primary || lang.localeTag.substringBefore('-').lowercase() == primary
        return handWrittenAll.firstOrNull(::match) ?: generatedAll.firstOrNull(::match)
    }

    fun languageOf(layoutId: String): LanguageDef =
        byLayout[layoutId] ?: keymanByLayout[layoutId] ?: GENERIC
}
