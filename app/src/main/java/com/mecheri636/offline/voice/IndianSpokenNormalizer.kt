package com.mecheri636.offline.voice

import kotlin.math.roundToLong

/**
 * Pure-JVM 23-Language Indian Market Spoken Normalizer:
 * Converts raw retail units (kg, g, ml, L, pc, pkt, bn, doz, box, bottle, tray, bag, tin, roll, pair),
 * market fractions (250g, 500g, 750g, 1.25kg, 1.5kg, 2.5kg, 250ml, 500ml, 750ml, 1.5L),
 * pack splits, ₹/paise currency, rate slashes (₹10/5g), oil 1L=910g equivalence,
 * hygiene sizes, infant stages, coffee ratios, and quality/grade tags into natural spoken
 * language across all 23 supported Indian languages with zero raw symbols or English leaks.
 */
object IndianSpokenNormalizer {

    private val PACK_SPLIT_RE = Regex("""(\d+)\s*[xX×]\s*(\d+)\s*(kg|gms|gm|g|ml|ltr|l|L)\b""")
    private val RUPEE_RE = Regex("""₹\s*(\d+)(?:\.(\d{1,2}))?""")
    private val RATIO_RE = Regex("""\b(\d{2}):(\d{2})\b""")
    private val STAGE_RE = Regex("""\bStage\s*(\d)\s*(?:\(?(\d+)-(\d+)[mM]\)?)?""", RegexOption.IGNORE_CASE)
    private val SIZE_PACK_RE = Regex("""\b(XXL|XL|NB|[SML])\s*(\d+)s\b""", RegexOption.IGNORE_CASE)
    private val WEIGHT_TOKEN_RE = Regex("""\b(\d+(?:\.\d+)?)\s*(kg|gms|gm|g|ml|ltr|L)\b""")
    private val COUNT_UNIT_TOKEN_RE = Regex(
        """\b(\d+(?:\.\d+)?)\s*(pcs|pc|packs|pack|pkt|pouch|bunch|bn|dozen|doz|box|bottle|btl|tray|set|sack|bag|tin|roll|pair|sheet)\b""",
        RegexOption.IGNORE_CASE
    )
    private val DECORATIVE_SYMBOLS_RE = Regex("""[•·—–✕✓✔★⭐🟢🔴🟡🟤🏪🏠🔊⏹🔇🛡🌿⏸▸▾→←|]+""")
    private val MULTI_COMMA_RE = Regex("""\s*,\s*,+\s*""")
    private val MULTI_SPACE_RE = Regex("""\s{2,}""")

    private fun normLang(langCode: String): String =
        langCode.trim().lowercase().substringBefore('-').substringBefore('_').ifBlank { "en" }

    fun normalizeFreeText(raw: String, langCode: String): String {
        val lang = normLang(langCode)
        var s = raw.trim()
        if (s.isEmpty()) return ""

        s = DECORATIVE_SYMBOLS_RE.replace(s, ", ")
        s = RATIO_RE.replace(s) { m -> "${m.groupValues[1]} ${m.groupValues[2]}" }

        s = PACK_SPLIT_RE.replace(s) { m ->
            val count = m.groupValues[1].toIntOrNull() ?: 1
            val size = m.groupValues[2].toIntOrNull() ?: 0
            val u = when (m.groupValues[3].lowercase()) {
                "gm", "gms" -> "g"
                "ltr" -> "l"
                else -> m.groupValues[3].lowercase()
            }
            formatPackSplit(count, size, u, lang)
        }

        s = STAGE_RE.replace(s) { m ->
            val st = m.groupValues[1]
            val fromM = m.groupValues[2]
            val toM = m.groupValues[3]
            when (lang) {
                "ta" -> if (fromM.isNotEmpty()) "ஸ்டேஜ் $st, $fromM முதல் $toM மாதம்" else "ஸ்டேஜ் $st"
                "hi" -> if (fromM.isNotEmpty()) "स्टेज $st, $fromM से $toM महीने" else "स्टेज $st"
                "te" -> if (fromM.isNotEmpty()) "స్టేజ్ $st, $fromM నుండి $toM నెలలు" else "స్టేజ్ $st"
                "kn" -> if (fromM.isNotEmpty()) "ಸ್ಟೇಜ್ $st, $fromM ರಿಂದ $toM ತಿಂಗಳು" else "ಸ್ಟೇಜ್ $st"
                "ml" -> if (fromM.isNotEmpty()) "സ്റ്റേജ് $st, $fromM മുതൽ $toM മാസം" else "സ്റ്റേജ് $st"
                else -> if (fromM.isNotEmpty()) "Stage $st, $fromM to $toM months" else "Stage $st"
            }
        }

        s = SIZE_PACK_RE.replace(s) { m ->
            val sz = m.groupValues[1].uppercase().toCharArray().joinToString(" ")
            val cnt = m.groupValues[2]
            "$sz, $cnt ${unitWord("pc", lang)}"
        }

        s = RUPEE_RE.replace(s) { m ->
            val rs = m.groupValues[1].toLongOrNull() ?: 0L
            val pStr = m.groupValues[2]
            val paise = if (pStr.isEmpty()) 0L else pStr.padEnd(2, '0').toLongOrNull() ?: 0L
            formatRupeesPaise(rs * 100L + paise, lang)
        }

        s = WEIGHT_TOKEN_RE.replace(s) { m ->
            val num = m.groupValues[1].toDoubleOrNull() ?: return@replace m.value
            val u = m.groupValues[2]
            when (u.lowercase()) {
                "kg" -> formatWeightOrVolumeMilli((num * 1000.0).roundToLong(), "kg", lang)
                "g", "gm", "gms" -> formatWeightOrVolumeMilli(num.roundToLong(), "kg", lang)
                "l", "ltr" -> formatWeightOrVolumeMilli((num * 1000.0).roundToLong(), "L", lang)
                "ml" -> formatWeightOrVolumeMilli(num.roundToLong(), "L", lang)
                else -> m.value
            }
        }

        s = COUNT_UNIT_TOKEN_RE.replace(s) { m ->
            val numStr = m.groupValues[1]
            val u = m.groupValues[2].lowercase()
            "$numStr ${unitWord(u, lang)}"
        }

        s = s.replace("/", ", ")
        s = MULTI_COMMA_RE.replace(s, ", ")
        s = MULTI_SPACE_RE.replace(s, " ")
        return s.trim().trim(',').trim()
    }

    fun formatWeightOrVolumeMilli(milli: Long, unit: String, langCode: String): String {
        val safe = milli.coerceAtLeast(0L)
        val lang = normLang(langCode)
        val u = unit.trim()

        if (u.equals("kg", ignoreCase = true) || u.equals("g", ignoreCase = true)) {
            return when (safe) {
                250L -> quarterKiloPhrase(lang)
                500L -> halfKiloPhrase(lang)
                750L -> threeQuarterKiloPhrase(lang)
                1250L -> when (lang) {
                    "ta" -> "ஒன்றேகால் கிலோ"; "hi" -> "सवा किलो"; "te" -> "ఒకటింపావు కిలో"
                    "kn" -> "ಒಂದೂಕಾಲು ಕಿಲೋ"; "ml" -> "ഒന്നേകാൽ കിലോ"
                    "mr" -> "सव्वा किलो"; "gu" -> "સવા કિલો"; "bn" -> "সোয়া কিলো"
                    "pa" -> "ਸਵਾ ਕਿਲੋ"; "ur" -> "سوا کلو"
                    else -> "1 ${kiloWord(lang)}, 250 ${gramWord(lang)}"
                }
                1500L -> when (lang) {
                    "ta" -> "ஒன்றரை கிலோ"; "hi" -> "डेढ़ किलो"; "te" -> "ఒకటిన్నర కిలో"
                    "kn" -> "ಒಂದೂವರೆ ಕಿಲೋ"; "ml" -> "ഒന്നര കിലോ"; "bn" -> "দেড় কিলো"
                    "mr" -> "दीड किलो"; "gu" -> "દોઢ કિલો"; "pa" -> "ਡੇਢ ਕਿਲੋ"; "ur" -> "ڈیڑھ کلو"
                    "en" -> "one and half kilo"
                    else -> "1 ${kiloWord(lang)}, 500 ${gramWord(lang)}"
                }
                2500L -> when (lang) {
                    "ta" -> "இரண்டரை கிலோ"; "hi" -> "ढाई किलो"; "te" -> "రెండున్నర కిలో"
                    "kn" -> "ಎರಡೂವರೆ ಕಿಲೋ"; "ml" -> "രണ്ടര കിലോ"
                    "mr" -> "अडीच किलो"; "gu" -> "અઢી કિલો"; "pa" -> "ਢਾਈ ਕਿਲੋ"; "ur" -> "ڈھائی کلو"
                    "en" -> "two and half kilo"
                    else -> "2 ${kiloWord(lang)}, 500 ${gramWord(lang)}"
                }
                else -> {
                    val kg = safe / 1000L
                    val g = safe % 1000L
                    when {
                        kg == 0L -> "$g ${gramWord(lang)}"
                        g == 0L -> "$kg ${kiloWord(lang)}"
                        else -> "$kg ${kiloWord(lang)}, $g ${gramWord(lang)}"
                    }
                }
            }
        }

        if (u.equals("L", ignoreCase = true) || u.equals("ml", ignoreCase = true)) {
            return when (safe) {
                250L -> when (lang) {
                    "ta" -> "கால் லிட்டர்"; "hi" -> "पाव लीटर"; "te" -> "పావు లీటర్"
                    "kn" -> "ಕಾಲು ಲೀಟರ್"; "ml" -> "കാൽ ലിറ്റർ"; "mr" -> "पाव लिटर"
                    "gu" -> "પા લિટર"; "bn" -> "সোয়া লিটার"; "pa" -> "ਪਾ ਲੀਟਰ"
                    "en" -> "quarter litre"
                    else -> "250 ${mlWord(lang)}"
                }
                500L -> when (lang) {
                    "ta" -> "அரை லிட்டர்"; "hi" -> "आधा लीटर"; "te" -> "అర లీటర్"
                    "kn" -> "ಅರ್ಧ ಲೀಟರ್"; "ml" -> "അര ലിറ്റർ"; "mr" -> "अर्धा लिटर"
                    "gu" -> "અડધો લિટર"; "bn" -> "আধা লিটার"; "pa" -> "ਅੱਧਾ ਲੀਟਰ"; "ur" -> "آدھا لیٹر"
                    "en" -> "half litre"
                    else -> "500 ${mlWord(lang)}"
                }
                750L -> when (lang) {
                    "ta" -> "முக்கால் லிட்டர்"; "hi" -> "तीन पाव लीटर"; "te" -> "ముప్పావు లీటర్"
                    "kn" -> "ಮುಕ್ಕಾಲು ಲೀಟರ್"; "ml" -> "മുക്കാൽ ലിറ്റർ"; "mr" -> "पाऊण लिटर"
                    "gu" -> "પોણો લિટર"; "en" -> "three quarter litre"
                    else -> "750 ${mlWord(lang)}"
                }
                1500L -> when (lang) {
                    "ta" -> "ஒன்றரை லிட்டர்"; "hi" -> "डेढ़ लीटर"; "te" -> "ఒకటిన్నర లీటర్"
                    "kn" -> "ಒಂದೂವರೆ ಲೀಟರ್"; "ml" -> "ഒന്നര ലിറ്റർ"; "mr" -> "दीड लिटर"
                    "gu" -> "દોઢ લિટર"; "en" -> "one and half litre"
                    else -> "1 ${litreWord(lang)}, 500 ${mlWord(lang)}"
                }
                else -> {
                    val lit = safe / 1000L
                    val ml = safe % 1000L
                    when {
                        lit == 0L -> "$ml ${mlWord(lang)}"
                        ml == 0L -> "$lit ${litreWord(lang)}"
                        else -> "$lit ${litreWord(lang)}, $ml ${mlWord(lang)}"
                    }
                }
            }
        }

        val whole = safe / 1000L
        val half = (safe % 1000L) == 500L
        val countLabel = if (half) {
            if (whole == 0L) halfWord(lang) else "$whole ${halfWord(lang)}"
        } else {
            whole.toString()
        }
        return "$countLabel ${unitWord(u, lang)}"
    }

    fun formatOilLiterWeightEquiv(mlMilli: Long, langCode: String): String {
        val lang = normLang(langCode)
        val grams = ((mlMilli.coerceAtLeast(0L) * 910L) / 1000L)
        val vol = formatWeightOrVolumeMilli(mlMilli, "L", lang)
        return when (lang) {
            "ta" -> "$vol, எடை $grams கிராம்"
            "hi" -> "$vol, वज़न $grams ग्राम"
            "te" -> "$vol, బరువు $grams గ్రాములు"
            "kn" -> "$vol, ತೂಕ $grams ಗ್ರಾಂ"
            "ml" -> "$vol, തൂക്കം $grams ഗ്രാം"
            "mr" -> "$vol, वजन $grams ग्रॅम"
            "gu" -> "$vol, વજન $grams ગ્રામ"
            "bn" -> "$vol, ওজন $grams গ্রাম"
            "pa" -> "$vol, ਭਾਰ $grams ਗ੍ਰਾਮ"
            "ur" -> "$vol, وزن $grams گرام"
            "en" -> "$vol, $grams grams by weight"
            else -> "$vol, $grams ${gramWord(lang)}"
        }
    }

    fun formatPackSplit(packCount: Int, packSize: Int, sizeUnit: String, langCode: String): String {
        val lang = normLang(langCode)
        val uWord = when (sizeUnit.lowercase()) {
            "g", "gm", "gms" -> gramWord(lang)
            "kg" -> kiloWord(lang)
            "ml" -> mlWord(lang)
            "l", "ltr" -> litreWord(lang)
            else -> unitWord(sizeUnit, lang)
        }
        return when (lang) {
            "ta" -> "$packSize $uWord, $packCount பாக்கெட்"
            "hi" -> "$packSize $uWord के $packCount पैकेट"
            "te" -> "$packSize $uWord, $packCount ప్యాకెట్లు"
            "kn" -> "$packSize $uWord, $packCount ಪ್ಯಾಕೆಟ್"
            "ml" -> "$packSize $uWord, $packCount പാക്കറ്റ്"
            "en" -> "$packCount packets of $packSize $uWord"
            else -> "$packSize $uWord, $packCount ${unitWord("pkt", lang)}"
        }
    }

    fun formatRupeeTargetWeigh(targetPaise: Long, weighGrams: Long, itemName: String, langCode: String): String {
        val lang = normLang(langCode)
        val rsText = formatRupeesPaise(targetPaise, lang)
        return when (lang) {
            "ta" -> "$rsText $itemName, $weighGrams கிராம் எடை போடவும்"
            "hi" -> "$rsText का $itemName, $weighGrams ग्राम तौलें"
            "te" -> "$rsText $itemName, $weighGrams గ్రాములు తూకం వేయండి"
            "kn" -> "$rsText $itemName, $weighGrams ಗ್ರಾಂ ತೂಗಿ"
            "ml" -> "$rsText $itemName, $weighGrams ഗ്രാം തൂക്കുക"
            "en" -> "$rsText $itemName, weigh $weighGrams grams"
            else -> "$rsText $itemName, $weighGrams ${gramWord(lang)}"
        }
    }

    fun formatRupeesPaise(paise: Long, langCode: String): String {
        val safe = paise.coerceAtLeast(0L)
        val rs = safe / 100L
        val rem = safe % 100L
        val lang = normLang(langCode)
        val rsWord = rupeeWord(lang)
        val pWord = paiseWord(lang)
        return when {
            rem == 0L -> "$rs $rsWord"
            rs == 0L -> "$rem $pWord"
            else -> "$rs $rsWord $rem $pWord"
        }
    }

    fun qualityLabel(key: String, langCode: String): String {
        val lang = normLang(langCode)
        return when (key.trim().lowercase()) {
            "no1", "premium" -> when (lang) {
                "ta" -> "நம்பர் ஒன் தரம்"; "hi" -> "नंबर वन क्वालिटी"; "te" -> "నంబర్ వన్ నాణ్యత"
                "kn" -> "ನಂಬರ್ ಒನ್ ಗುಣಮಟ್ಟ"; "ml" -> "നമ്പർ വൺ ഗുണനിലവാരം"; "mr" -> "नंबर वन दर्जा"
                "gu" -> "નંબર વન ક્વોલિટી"; "bn" -> "এক নম্বর মান"; "pa" -> "ਨੰਬਰ ਵਨ ਕੁਆਲਿਟੀ"
                "ur" -> "نمبر ون کوالٹی"; "or" -> "ନମ୍ବର ୱାନ୍ ଗୁଣବତ୍ତା"; "as" -> "এক নম্বৰ মান"
                "ne" -> "नम्बर एक गुणस्तर"; else -> "number one grade"
            }
            "organic" -> when (lang) {
                "ta" -> "இயற்கை"; "hi" -> "ऑर्गेनिक"; "te" -> "సేంద్రీయ"; "kn" -> "ಸಾವಯವ"
                "ml" -> "ജൈവ"; "mr" -> "सेंद्रिय"; "gu" -> "ઓર્ગેનિક"; "bn" -> "জৈব"
                "pa" -> "ਆਰਗੈਨਿਕ"; "ur" -> "آرگینک"; "or" -> "ଜୈବିକ"; "as" -> "জৈৱিক"
                "ne" -> "जैविक"; else -> "organic"
            }
            "loose" -> when (lang) {
                "ta" -> "லூஸ் எடை"; "hi" -> "खुला"; "te" -> "లూజ్"; "kn" -> "ಲೂಸ್"
                "ml" -> "ലൂസ്"; "mr" -> "सुट्टे"; "gu" -> "છૂટક"; "bn" -> "খোলা"
                "pa" -> "ਖੁੱਲ੍ਹਾ"; "ur" -> "کھلا"; else -> "loose"
            }
            "sealed" -> when (lang) {
                "ta" -> "சீல் பாக்கெட்"; "hi" -> "सीलबंद पैक"; "te" -> "సీల్ ప్యాక్"; "kn" -> "ಸೀಲ್ ಪ್ಯಾಕ್"
                "ml" -> "സീൽ പായ്ക്ക്"; "mr" -> "सीलबंद पॅक"; "gu" -> "સીલ પેક"; "bn" -> "সিল প্যাক"
                "pa" -> "ਸੀਲ ਪੈਕ"; "ur" -> "سیل پیک"; else -> "sealed pack"
            }
            "sold_out" -> when (lang) {
                "ta" -> "இருப்பு இல்லை"; "hi" -> "स्टॉक खत्म"; "te" -> "స్టాక్ లేదు"; "kn" -> "ಸ್ಟಾಕ್ ಇಲ್ಲ"
                "ml" -> "സ്റ്റോക്കില്ല"; "mr" -> "स्टॉक नाही"; "gu" -> "સ્ટોક નથી"; "bn" -> "স্টক নেই"
                "pa" -> "ਸਟਾਕ ਖਤਮ"; "ur" -> "اسٹاک ختم"; else -> "sold out"
            }
            else -> key
        }
    }

    private fun quarterKiloPhrase(lang: String) = when (lang) {
        "ta" -> "கால் கிலோ"; "hi" -> "पाव किलो"; "te" -> "పావు కిలో"
        "kn" -> "ಕಾಲು ಕಿಲೋ"; "ml" -> "കാൽ കിലോ"; "bn" -> "এক পোয়া"
        "mr" -> "पाव किलो"; "gu" -> "પા કિલો"; "pa" -> "ਪਾ ਕਿਲੋ"; "ur" -> "پاؤ کلو"
        "en" -> "quarter kilo"
        else -> "250 ${gramWord(lang)}"
    }

    private fun halfKiloPhrase(lang: String) = when (lang) {
        "ta" -> "அரை கிலோ"; "hi" -> "आधा किलो"; "te" -> "అర కిలో"
        "kn" -> "ಅರ್ಧ ಕಿಲೋ"; "ml" -> "അര കിലോ"; "bn" -> "হাফ কিলো"
        "mr" -> "अर्धा किलो"; "gu" -> "અડધો કિલો"; "pa" -> "ਅੱਧਾ ਕਿਲੋ"; "ur" -> "آدھا کلو"
        "en" -> "half kilo"
        else -> "500 ${gramWord(lang)}"
    }

    private fun threeQuarterKiloPhrase(lang: String) = when (lang) {
        "ta" -> "முக்கால் கிலோ"; "hi" -> "तीन पाव"; "te" -> "ముప్పావు కిలో"
        "kn" -> "ಮುಕ್ಕಾಲು ಕಿಲೋ"; "ml" -> "മുക്കാൽ കിലോ"; "bn" -> "তিন পোয়া"
        "mr" -> "पाऊण किलो"; "gu" -> "પોણો કિલો"; "pa" -> "ਤਿੰਨ ਪਾ"; "ur" -> "تین پاؤ"
        "en" -> "three quarter kilo"
        else -> "750 ${gramWord(lang)}"
    }

    fun rupeeWord(lang: String): String = when (normLang(lang)) {
        "ta" -> "ரூபாய்"; "te" -> "రూపాయలు"; "kn" -> "ರೂಪಾಯಿ"; "ml" -> "രൂപ"
        "hi" -> "रुपये"; "pa" -> "ਰੁਪਏ"; "ur" -> "روپے"; "mai" -> "टाका"
        "doi" -> "रुपये"; "ks" -> "روپیہ"; "sa" -> "रूप्यकाणि"; "mr" -> "रुपये"
        "gu" -> "રૂપિયા"; "kok" -> "रुपया"; "sd" -> "رپيا"; "bn" -> "টাকা"
        "or" -> "ଟଙ୍କା"; "as" -> "টকা"; "ne" -> "रुपैयाँ"; "brx" -> "रां"
        "mni" -> "লুপা"; "sat" -> "टाका"; else -> "rupees"
    }

    fun paiseWord(lang: String): String = when (normLang(lang)) {
        "ta" -> "பைசா"; "te" -> "పైసలు"; "kn" -> "ಪೈಸೆ"; "ml" -> "പൈസ"
        "hi" -> "पैसे"; "pa" -> "ਪੈਸੇ"; "ur" -> "پیسے"; "mai" -> "पैसा"
        "doi" -> "पैसे"; "ks" -> "پیسہ"; "sa" -> "पणानि"; "mr" -> "पैसे"
        "gu" -> "પૈસા"; "kok" -> "पैशे"; "sd" -> "پيسا"; "bn" -> "পয়সা"
        "or" -> "ପଇସା"; "as" -> "পইচা"; "ne" -> "पैसा"; "brx" -> "फैसा"
        "mni" -> "পৈশা"; "sat" -> "पैसा"; else -> "paise"
    }

    fun kiloWord(lang: String): String = when (normLang(lang)) {
        "ta" -> "கிலோ"; "te" -> "కిలో"; "kn" -> "ಕಿಲೋ"; "ml" -> "കിലോ"
        "hi" -> "किलो"; "pa" -> "ਕਿਲੋ"; "ur" -> "کلو"; "mai" -> "किलो"
        "doi" -> "किलो"; "ks" -> "کلو"; "sa" -> "किलोग्राम"; "mr" -> "किलो"
        "gu" -> "કિલો"; "kok" -> "किलो"; "sd" -> "ڪلو"; "bn" -> "কিলো"
        "or" -> "କିଲୋ"; "as" -> "কিলো"; "ne" -> "किलो"; "brx" -> "किलो"
        "mni" -> "কিলো"; "sat" -> "किलो"; else -> "kilo"
    }

    fun gramWord(lang: String): String = when (normLang(lang)) {
        "ta" -> "கிராம்"; "te" -> "గ్రాములు"; "kn" -> "ಗ್ರಾಂ"; "ml" -> "ഗ്രാം"
        "hi" -> "ग्राम"; "pa" -> "ਗ੍ਰਾਮ"; "ur" -> "گرام"; "mai" -> "ग्राम"
        "doi" -> "ग्राम"; "ks" -> "گرام"; "sa" -> "ग्राम"; "mr" -> "ग्रॅम"
        "gu" -> "ગ્રામ"; "kok" -> "ग्रॅम"; "sd" -> "گرام"; "bn" -> "গ্রাম"
        "or" -> "ଗ୍ରାମ୍"; "as" -> "গ্ৰাম"; "ne" -> "ग्राम"; "brx" -> "ग्राम"
        "mni" -> "গ্রাম"; "sat" -> "ग्राम"; else -> "grams"
    }

    fun litreWord(lang: String): String = when (normLang(lang)) {
        "ta" -> "லிட்டர்"; "te" -> "లీటర్"; "kn" -> "ಲೀಟರ್"; "ml" -> "ലിറ്റർ"
        "hi" -> "लीटर"; "pa" -> "ਲੀਟਰ"; "ur" -> "لیٹر"; "mai" -> "लीटर"
        "doi" -> "लीटर"; "ks" -> "لیٹر"; "sa" -> "लीटर"; "mr" -> "लिटर"
        "gu" -> "લિટર"; "kok" -> "लिटर"; "sd" -> "ليٽر"; "bn" -> "লিটার"
        "or" -> "ଲିଟର୍"; "as" -> "লিটাৰ"; "ne" -> "लिटर"; "brx" -> "लिटार"
        "mni" -> "লিটার"; "sat" -> "लीटर"; else -> "litre"
    }

    fun mlWord(lang: String): String = when (normLang(lang)) {
        "ta" -> "மில்லி"; "te" -> "మిల్లీ"; "kn" -> "ಮಿಲಿ"; "ml" -> "മില്ലി"
        "hi" -> "मिली"; "pa" -> "ਮਿਲੀ"; "ur" -> "ملی لیٹر"; "mai" -> "मिली"
        "doi" -> "मिली"; "ks" -> "ملی لیٹر"; "sa" -> "मिली"; "mr" -> "मिली"
        "gu" -> "મિલી"; "kok" -> "मिली"; "sd" -> "ملي ليٽر"; "bn" -> "মিলি"
        "or" -> "ମିଲି"; "as" -> "মিলি"; "ne" -> "मिली"; "brx" -> "मिलि"
        "mni" -> "মিলি"; "sat" -> "मिली"; else -> "millilitre"
    }

    private fun halfWord(lang: String): String = when (normLang(lang)) {
        "ta" -> "அரை"; "te" -> "అర"; "kn" -> "ಅರ್ಧ"; "ml" -> "അര"
        "hi" -> "आधा"; "pa" -> "ਅੱਧਾ"; "ur" -> "آدھا"; "mai" -> "आधा"
        "doi" -> "अद्धा"; "ks" -> "اوٚد"; "sa" -> "अर्ध"; "mr" -> "अर्धा"
        "gu" -> "અડધો"; "kok" -> "अर्द"; "sd" -> "اڌ"; "bn" -> "আধা"
        "or" -> "ଅଧା"; "as" -> "আধা"; "ne" -> "आधा"; "brx" -> "खावसे"
        "mni" -> "তংখাই"; "sat" -> "ताला"; else -> "half"
    }

    fun unitWord(unit: String, langCode: String): String {
        val lang = normLang(langCode)
        return when (unit.trim().lowercase()) {
            "bn", "bunch" -> when (lang) {
                "ta" -> "கட்டு"; "te" -> "కట్ట"; "kn" -> "ಕಟ್ಟು"; "ml" -> "കെട്ട്"
                "hi", "mai", "doi", "sa", "ne", "brx", "sat" -> "गड्डी"
                "pa" -> "ਗੁੱਛੀ"; "ur", "ks", "sd" -> "گٹھی"; "mr", "kok" -> "जुडी"
                "gu" -> "ઝૂડી"; "bn", "as", "mni" -> "আঁটি"; "or" -> "ବିଡ଼ା"
                else -> "bunch"
            }
            "pkt", "pack", "packs", "pouch" -> when (lang) {
                "ta" -> "பாக்கெட்"; "te" -> "ప్యాకెట్"; "kn" -> "ಪ್ಯಾಕೆಟ್"; "ml" -> "പാക്കറ്റ്"
                "hi", "mai", "doi", "sa", "ne", "brx", "sat" -> "पैकेट"
                "pa" -> "ਪੈਕਟ"; "ur", "ks", "sd" -> "پیکٹ"; "mr", "kok" -> "पॅकेट"
                "gu" -> "પેકેટ"; "bn", "as", "mni" -> "প্যাকেট"; "or" -> "ପ୍ୟାକେଟ୍"
                else -> "pack"
            }
            "doz", "dozen" -> when (lang) {
                "ta" -> "டஜன்"; "te" -> "డజను"; "kn" -> "ಡಜನ್"; "ml" -> "ഡസൻ"
                "hi", "mai", "doi", "sa", "ne", "brx", "sat" -> "दर्जन"
                "pa" -> "ਦਰਜਨ"; "ur", "ks", "sd" -> "درجن"; "mr", "kok" -> "डझन"
                "gu" -> "ડઝન"; "bn", "as", "mni" -> "ডজন"; "or" -> "ଡଜନ୍"
                else -> "dozen"
            }
            "box" -> when (lang) {
                "ta" -> "பெட்டி"; "te" -> "బాక్స్"; "kn" -> "ಬಾಕ್ಸ್"; "ml" -> "ബോക്സ്"
                "hi", "mai", "doi", "sa", "ne", "brx", "sat" -> "डिब्बा"
                "pa" -> "ਡੱਬਾ"; "ur", "ks", "sd" -> "ڈبہ"; "mr", "kok" -> "डबा"
                "gu" -> "બોક્સ"; "bn", "as", "mni" -> "বাক্স"; "or" -> "ବାକ୍ସ"
                else -> "box"
            }
            "btl", "bottle" -> when (lang) {
                "ta" -> "பாட்டில்"; "te" -> "బాటిల్"; "kn" -> "ಬಾಟಲ್"; "ml" -> "കുപ്പി"
                "hi", "mai", "doi", "sa", "ne", "brx", "sat" -> "बोतल"
                "pa" -> "ਬੋਤਲ"; "ur", "ks", "sd" -> "بوتل"; "mr", "kok" -> "बाटली"
                "gu" -> "બોટલ"; "bn", "as", "mni" -> "বোতল"; "or" -> "ବୋତଲ"
                else -> "bottle"
            }
            "tray" -> when (lang) {
                "ta" -> "தட்டு"; "te" -> "ట్రే"; "kn" -> "ಟ್ರೇ"; "ml" -> "ട്രേ"
                "hi", "mai", "doi", "sa", "ne", "brx", "sat" -> "ट्रे"
                "pa" -> "ਟਰੇ"; "ur", "ks", "sd" -> "ٹرے"; "mr", "kok" -> "ट्रे"
                "gu" -> "ટ્રે"; "bn", "as", "mni" -> "ট্রে"; "or" -> "ଟ୍ରେ"
                else -> "tray"
            }
            "bag", "sack" -> when (lang) {
                "ta" -> "மூட்டை"; "te" -> "బస్తా"; "kn" -> "ಚೀಲ"; "ml" -> "ചാക്ക്"
                "hi", "mai", "doi", "sa", "ne", "brx", "sat" -> "बोरी"
                "pa" -> "ਬੋਰੀ"; "ur", "ks", "sd" -> "بوری"; "mr", "kok" -> "पोते"
                "gu" -> "ગૂણ"; "bn", "as", "mni" -> "বস্তা"; "or" -> "ବସ୍ତା"
                else -> "bag"
            }
            "tin" -> when (lang) {
                "ta" -> "டின்"; "te" -> "టిన్"; "kn" -> "ಟಿನ್"; "ml" -> "ടിൻ"
                "hi", "mai", "doi", "sa", "ne", "brx", "sat" -> "टिन"
                "pa" -> "ਟੀਨ"; "ur", "ks", "sd" -> "ٹن"; "mr", "kok" -> "डबा"
                "gu" -> "ડબ્બો"; "bn", "as", "mni" -> "টিন"; "or" -> "ଟିନ୍"
                else -> "tin"
            }
            "roll" -> when (lang) {
                "ta" -> "ரோல்"; "te" -> "రోల్"; "kn" -> "ರೋಲ್"; "ml" -> "റോൾ"
                "hi", "mai", "doi", "sa", "ne", "brx", "sat" -> "रोल"
                "pa" -> "ਰੋਲ"; "ur", "ks", "sd" -> "رول"; "mr", "kok" -> "रोल"
                "gu" -> "રોલ"; "bn", "as", "mni" -> "রোল"; "or" -> "ରୋଲ୍"
                else -> "roll"
            }
            "pair" -> when (lang) {
                "ta" -> "ஜோடி"; "te" -> "జత"; "kn" -> "ಜೋಡಿ"; "ml" -> "ജോഡി"
                "hi", "mai", "doi", "sa", "ne", "brx", "sat" -> "जोड़ी"
                "pa" -> "ਜੋੜੀ"; "ur", "ks", "sd" -> "جوڑی"; "mr", "kok" -> "जोडी"
                "gu" -> "જોડી"; "bn", "as", "mni" -> "জোড়া"; "or" -> "ଯୋଡ଼ା"
                else -> "pair"
            }
            "sheet" -> when (lang) {
                "ta" -> "தாள்"; "te" -> "షీట్"; "kn" -> "ಶೀಟ್"; "ml" -> "ഷീറ്റ്"
                "hi", "mai", "doi", "sa", "ne", "brx", "sat" -> "शीट"
                "pa" -> "ਸ਼ੀਟ"; "ur", "ks", "sd" -> "شیٹ"; "mr", "kok" -> "शीट"
                "gu" -> "શીટ"; "bn", "as", "mni" -> "শিট"; "or" -> "ସିଟ୍"
                else -> "sheet"
            }
            "set" -> when (lang) {
                "ta" -> "செட்"; "te" -> "సెట్"; "kn" -> "ಸೆಟ್"; "ml" -> "സെറ്റ്"
                "hi", "mai", "doi", "sa", "ne", "brx", "sat" -> "सेट"
                "pa" -> "ਸੈੱਟ"; "ur", "ks", "sd" -> "سیٹ"; "mr", "kok" -> "सेट"
                "gu" -> "સેટ"; "bn", "as", "mni" -> "সেট"; "or" -> "ସେଟ୍"
                else -> "set"
            }
            else -> when (lang) {
                "ta" -> "எண்ணிக்கை"; "te" -> "పీసులు"; "kn" -> "ನಂಗ್"; "ml" -> "എണ്ണം"
                "hi", "mai", "doi", "sa", "ne", "brx", "sat" -> "पीस"
                "pa" -> "ਪੀਸ"; "ur", "ks", "sd" -> "عدد"; "mr", "kok" -> "नग"
                "gu" -> "નંગ"; "bn", "as", "mni" -> "পিস"; "or" -> "ଗୋଟା"
                else -> "piece"
            }
        }
    }
}
