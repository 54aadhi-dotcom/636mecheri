package com.mecheri636.offline.ui.catalog

enum class LangMode(
    val code: String,
    val label: String,
    val primaryLang: String,
    val secondaryLang: String?,
    val lineHeightSp: Int
) {
    TA("ta", "தமிழ்", "ta", null, 18),
    EN("en", "English", "en", null, 16),
    HI("hi", "हिन्दी", "hi", null, 18),
    TE("te", "తెలుగు", "te", null, 19),
    KN("kn", "ಕನ್ನಡ", "kn", null, 19),
    ML("ml", "മലയാളം", "ml", null, 20),
    TA_EN("ta_en", "தமிழ்+EN", "ta", "en", 18),
    HI_EN("hi_en", "हिन्दी+EN", "hi", "en", 18),
    TE_EN("te_en", "తెలుగు+EN", "te", "en", 19),
    KN_EN("kn_en", "ಕನ್ನಡ+EN", "kn", "en", 19),
    ML_EN("ml_en", "മലയാളം+EN", "ml", "en", 20),
    TA_TE("ta_te", "தமிழ்+తెలుగు", "ta", "te", 19),
    TA_KN("ta_kn", "தமிழ்+ಕನ್ನಡ", "ta", "kn", 19),
    TA_ML("ta_ml", "தமிழ்+മലയാളം", "ta", "ml", 20),
    TA_HI("ta_hi", "தமிழ்+हिन्दी", "ta", "hi", 18);

    companion object {
        fun fromCode(code: String?): LangMode =
            values().firstOrNull { it.code.equals(code, ignoreCase = true) } ?: TA_EN
    }
}

object MultiLangEngine {
    // Offline phonetic aliases across Tamil, Hindi, Telugu, Kannada, Malayalam & English.
    private val PHONETIC_GROUPS: List<List<String>> = listOf(
        listOf("tomato", "thakkali", "takali", "tamatar", "tamata", "തക്കാളി", "தக்காளி", "टमाटर", "టమాటా", "ಟೊಮೇಟೊ"),
        listOf("onion", "vengayam", "pyaz", "pyaaz", "ullipaya", "eerulli", "ulli", "savala", "வெங்காயம்", "प्याज", "ఉల్లిపాయ", "ಈರುಳ್ಳಿ", "സവാള"),
        listOf("potato", "urulai", "urulaikizhangu", "aloo", "alu", "bangaladumpa", "alugadde", "urulakizhangu", "உருளை", "आलू", "ఆలూ", "ಆಲೂಗಡ್ಡೆ"),
        listOf("chilli", "milagai", "mirchi", "mirapakaya", "menasinakayi", "mulaku", "மிளகாய்", "मिर्च", "మిర్చి"),
        listOf("coriander", "kothamalli", "dhaniya", "kothimeera", "kothambari", "malliyila", "கொத்தமல்லி", "धनिया"),
        listOf("ginger", "inji", "adrak", "allam", "shunti", "இஞ்சி", "अदरक", "అల్లం", "ಶುಂಠಿ"),
        listOf("garlic", "poondu", "lahsun", "vellulli", "bellulli", "veluthulli", "பூண்டு", "लहसुन", "వెల్లుల్లి"),
        listOf("brinjal", "kathirikai", "baingan", "vankaya", "badanekayi", "vazhuthananga", "கத்திரிக்காய்", "बैंगन"),
        listOf("carrot", "gajar", "கேரட்", "गाजर", "క్యారెట్"),
        listOf("rice", "arisi", "chawal", "biyyam", "akki", "ari", "அரிசி", "चावल", "బియ్యం", "ಅಕ್ಕಿ"),
        listOf("sugar", "sarkarai", "cheeni", "chini", "panchadara", "sakkare", "பஞ்சதாரா", "சர்க்கரை", "चीनी"),
        listOf("oil", "ennai", "tel", "nune", "enne", "எண்ணெய்", "तेल", "నూనె", "ಎಣ್ಣೆ")
    )

    fun matchesPhoneticQuery(query: String, nameEn: String, nameTa: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return true
        val hay = "${nameEn.lowercase()} ${nameTa.lowercase()}"
        if (hay.contains(q)) return true
        for (grp in PHONETIC_GROUPS) {
            if (grp.any { it.contains(q) || q.contains(it) }) {
                if (grp.any { hay.contains(it) }) return true
            }
        }
        return false
    }

    fun billHeaderFor(langCode: String): String = when (langCode) {
        "ta" -> "ரசீது"
        "hi" -> "बिल रसीद"
        "te" -> "బిల్లు రసీదు"
        "kn" -> "ಬಿಲ್ ರಸೀದಿ"
        "ml" -> "ബിൽ രസീത്"
        else -> "Bill Receipt"
    }

    fun totalLabelFor(langCode: String): String = when (langCode) {
        "ta" -> "மொத்தம்"
        "hi" -> "कुल"
        "te" -> "మొత్తం"
        "kn" -> "ಒಟ್ಟು"
        "ml" -> "ആകെ"
        else -> "Total"
    }

    // 1-Tap Counter Flip Language: formats buyer bill without changing seller UI language.
    fun formatCounterFlipSummary(shopName: String, itemCount: Int, totalPaise: Long, targetMode: LangMode): String {
        val hdr = billHeaderFor(targetMode.primaryLang)
        val tot = totalLabelFor(targetMode.primaryLang)
        val rs = CatalogFilterEngine.formatRs(totalPaise)
        return "$shopName • $hdr ($itemCount) | $tot: $rs"
    }
}
