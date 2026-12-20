package com.mecheri636.offline.voice

import kotlin.math.roundToLong

/**
 * Converts raw retail units, market fractions, pack splits, ₹20 weigh-gram targets,
 * oil 1L=910g equivalence, hygiene sizes, infant stages, and coffee ratios into
 * natural spoken Indian market language with zero raw symbols.
 */
object IndianSpokenNormalizer {

    private val PACK_SPLIT_RE = Regex("(\\d+)\\s*[xX×]\\s*(\\d+)\\s*(g|kg|ml|l|L)\\b")
    private val RUPEE_RE = Regex("₹\\s*(\\d+)(?:\\.(\\d{1,2}))?")
    private val RATIO_RE = Regex("\\b(\\d{2}):(\\d{2})\\b")
    private val STAGE_RE = Regex("\\bStage\\s*(\\d)\\s*(?:\\(?(\\d+)-(\\d+)[mM]\\)?)?", RegexOption.IGNORE_CASE)
    private val SIZE_PACK_RE = Regex("\\b(XXL|XL|NB|[SML])\\s*(\\d+)s\\b", RegexOption.IGNORE_CASE)
    private val WEIGHT_TOKEN_RE = Regex("\\b(\\d+(?:\\.\\d+)?)\\s*(kg|g|ml|L)\\b")

    fun normalizeFreeText(raw: String, langCode: String): String {
        val lang = langCode.trim().lowercase()
        var s = raw.trim()
        if (s.isEmpty()) return ""

        // 1. Coffee ratios like 80:20 -> "80 20"
        s = RATIO_RE.replace(s) { m -> "${m.groupValues[1]} ${m.groupValues[2]}" }

        // 2. Pack splits like 2x50g / 4×100g
        s = PACK_SPLIT_RE.replace(s) { m ->
            val count = m.groupValues[1].toIntOrNull() ?: 1
            val size = m.groupValues[2].toIntOrNull() ?: 0
            val u = m.groupValues[3].lowercase()
            formatPackSplit(count, size, u, lang)
        }

        // 3. Infant stages like Stage 1 0-6M
        s = STAGE_RE.replace(s) { m ->
            val st = m.groupValues[1]
            val fromM = m.groupValues[2]
            val toM = m.groupValues[3]
            when (lang) {
                "ta" -> if (fromM.isNotEmpty()) "ஸ்டேஜ் $st, $fromM முதல் $toM மாதம்" else "ஸ்டேஜ் $st"
                "hi" -> if (fromM.isNotEmpty()) "स्टेज $st, $fromM से $toM महीने" else "स्टेज $st"
                else -> if (fromM.isNotEmpty()) "Stage $st, $fromM to $toM months" else "Stage $st"
            }
        }

        // 4. Hygiene / Diaper counts like XL 15s
        s = SIZE_PACK_RE.replace(s) { m ->
            val sz = m.groupValues[1].uppercase().toCharArray().joinToString(" ")
            val cnt = m.groupValues[2]
            when (lang) {
                "ta" -> "$sz, $cnt எண்ணிக்கை"
                "hi" -> "$sz, $cnt पीस"
                else -> "$sz, $cnt pieces"
            }
        }

        // 5. Rupee amounts like ₹145.00 or ₹20.50
        s = RUPEE_RE.replace(s) { m ->
            val rs = m.groupValues[1].toLongOrNull() ?: 0L
            val pStr = m.groupValues[2]
            val paise = if (pStr.isEmpty()) 0L else pStr.padEnd(2, '0').toLongOrNull() ?: 0L
            formatRupeesPaise(rs * 100L + paise, lang)
        }

        // 6. Standalone weight/volume tokens (250g, 500g, 750g, 1.5kg, 1.08kg, 500ml, 1L)
        s = WEIGHT_TOKEN_RE.replace(s) { m ->
            val num = m.groupValues[1].toDoubleOrNull() ?: return@replace m.value
            val u = m.groupValues[2]
            when (u) {
                "kg" -> formatWeightOrVolumeMilli((num * 1000.0).roundToLong(), "kg", lang)
                "g" -> formatWeightOrVolumeMilli(num.roundToLong(), "kg", lang)
                "L" -> formatWeightOrVolumeMilli((num * 1000.0).roundToLong(), "L", lang)
                "ml" -> formatWeightOrVolumeMilli(num.roundToLong(), "L", lang)
                else -> m.value
            }
        }

        return s.replace("/", " ").replace("  ", " ").trim()
    }

    fun formatWeightOrVolumeMilli(milli: Long, unit: String, langCode: String): String {
        val safe = milli.coerceAtLeast(0L)
        val lang = langCode.trim().lowercase()
        val u = unit.trim()

        if (u == "kg") {
            return when (safe) {
                250L -> when (lang) {
                    "ta" -> "கால் கிலோ"; "hi" -> "पाव किलो"; "te" -> "పావు కిలో"
                    "kn" -> "ಕಾಲು ಕಿಲೋ"; "ml" -> "കാൽ കിലോ"; "bn" -> "এক পোয়া"
                    "mr" -> "पाव किलो"; "gu" -> "પા કિલો"; else -> "quarter kilo"
                }
                500L -> when (lang) {
                    "ta" -> "அரை கிலோ"; "hi" -> "आधा किलो"; "te" -> "అర కిలో"
                    "kn" -> "ಅರ್ಧ ಕಿಲೋ"; "ml" -> "അര കിലോ"; "bn" -> "হাফ কিলো"
                    "mr" -> "अर्धा किलो"; "gu" -> "અડધો કિલો"; else -> "half kilo"
                }
                750L -> when (lang) {
                    "ta" -> "முக்கால் கிலோ"; "hi" -> "तीन पाव"; "te" -> "ముప్పావు కిలో"
                    "kn" -> "ಮುಕ್ಕಾಲು ಕಿಲೋ"; "ml" -> "മുക്കാൽ കിലോ"; "bn" -> "তিন পোয়া"
                    "mr" -> "पाऊण किलो"; "gu" -> "પોણો કિલો"; else -> "three quarter kilo"
                }
                1250L -> when (lang) {
                    "ta" -> "ஒன்றேகால் கிலோ"; "hi" -> "सवा किलो"; "te" -> "ఒకటింపావు కిలో"
                    "kn" -> "ಒಂದೂಕಾಲು ಕಿಲೋ"; "ml" -> "ഒന്നേകാൽ കിലോ"; else -> "one and quarter kilo"
                }
                1500L -> when (lang) {
                    "ta" -> "ஒன்றரை கிலோ"; "hi" -> "डेढ़ किलो"; "te" -> "ఒకటిన్నర కిలో"
                    "kn" -> "ಒಂದೂವರೆ ಕಿಲೋ"; "ml" -> "ഒന്നര കിലോ"; "bn" -> "দেড় কিলো"
                    "mr" -> "दीड किलो"; "gu" -> "દોઢ કિલો"; else -> "one and half kilo"
                }
                2500L -> when (lang) {
                    "ta" -> "இரண்டரை கிலோ"; "hi" -> "ढाई किलो"; "te" -> "రెండున్నర కిలో"
                    "kn" -> "ಎರಡೂವರೆ ಕಿಲೋ"; "ml" -> "രണ്ടര കിലോ"; else -> "two and half kilo"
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

        if (u == "L") {
            return when (safe) {
                250L -> when (lang) {
                    "ta" -> "கால் லிட்டர்"; "hi" -> "पाव लीटर"; "te" -> "పావు లీటర్"
                    "kn" -> "ಕಾಲು ಲೀಟರ್"; "ml" -> "കാൽ ലിറ്റർ"; else -> "quarter litre"
                }
                500L -> when (lang) {
                    "ta" -> "அரை லிட்டர்"; "hi" -> "आधा लीटर"; "te" -> "అర లీటర్"
                    "kn" -> "ಅರ್ಧ ಲೀಟರ್"; "ml" -> "അര ലിറ്റർ"; else -> "half litre"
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

    /**
     * Explains oil density transparently for Tamil Nadu shops: 1 Litre edible oil = 910 grams.
     */
    fun formatOilLiterWeightEquiv(mlMilli: Long, langCode: String): String {
        val grams = ((mlMilli.coerceAtLeast(0L) * 910L) / 1000L)
        val vol = formatWeightOrVolumeMilli(mlMilli, "L", langCode)
        return when (langCode.trim().lowercase()) {
            "ta" -> "$vol, எடை $grams கிராம்"
            "hi" -> "$vol, वज़न $grams ग्राम"
            "te" -> "$vol, బరువు $grams గ్రాములు"
            "kn" -> "$vol, ತೂಕ $grams ಗ್ರಾಂ"
            "ml" -> "$vol, തൂക്കം $grams ഗ്രാം"
            else -> "$vol, $grams grams by weight"
        }
    }

    fun formatPackSplit(packCount: Int, packSize: Int, sizeUnit: String, langCode: String): String {
        val uWord = when (sizeUnit.lowercase()) {
            "g" -> gramWord(langCode)
            "kg" -> kiloWord(langCode)
            "ml" -> mlWord(langCode)
            "l" -> litreWord(langCode)
            else -> sizeUnit
        }
        return when (langCode.trim().lowercase()) {
            "ta" -> "$packSize $uWord, $packCount பாக்கெட்"
            "hi" -> "$packSize $uWord के $packCount पैकेट"
            "te" -> "$packSize $uWord, $packCount ప్యాకెట్లు"
            "kn" -> "$packSize $uWord, $packCount ಪ್ಯಾಕೆಟ್"
            "ml" -> "$packSize $uWord, $packCount പാക്കറ്റ്"
            else -> "$packCount packets of $packSize $uWord"
        }
    }

    fun formatRupeeTargetWeigh(targetPaise: Long, weighGrams: Long, itemName: String, langCode: String): String {
        val rsText = formatRupeesPaise(targetPaise, langCode)
        return when (langCode.trim().lowercase()) {
            "ta" -> "$rsText $itemName, $weighGrams கிராம் எடை போடவும்"
            "hi" -> "$rsText का $itemName, $weighGrams ग्राम तौलें"
            "te" -> "$rsText $itemName, $weighGrams గ్రాములు తూకం వేయండి"
            "kn" -> "$rsText $itemName, $weighGrams ಗ್ರಾಂ ತೂಗಿ"
            "ml" -> "$rsText $itemName, $weighGrams ഗ്രാം തൂക്കുക"
            else -> "$rsText $itemName, weigh $weighGrams grams"
        }
    }

    fun formatRupeesPaise(paise: Long, langCode: String): String {
        val safe = paise.coerceAtLeast(0L)
        val rs = safe / 100L
        val rem = safe % 100L
        val lang = langCode.trim().lowercase()
        val rsWord = when (lang) {
            "ta" -> "ரூபாய்"; "hi" -> "रुपये"; "te" -> "రూపాయలు"
            "kn" -> "ರೂಪಾಯಿ"; "ml" -> "രൂപ"; "bn" -> "টাকা"
            "mr" -> "रुपये"; "gu" -> "રૂપિયા"; else -> "rupees"
        }
        return if (rem == 0L) "$rs $rsWord" else "$rs $rsWord $rem"
    }

    private fun kiloWord(lang: String) = when (lang) {
        "ta" -> "கிலோ"; "hi" -> "किलो"; "te" -> "కిలో"; "kn" -> "ಕಿಲೋ"
        "ml" -> "കിലോ"; "bn" -> "কিলো"; "mr" -> "किलो"; "gu" -> "કિલો"; else -> "kilo"
    }

    private fun gramWord(lang: String) = when (lang) {
        "ta" -> "கிராம்"; "hi" -> "ग्राम"; "te" -> "గ్రాములు"; "kn" -> "ಗ್ರಾಂ"
        "ml" -> "ഗ്രാം"; "bn" -> "গ্রাম"; "mr" -> "ग्रॅम"; "gu" -> "ગ્રામ"; else -> "grams"
    }

    private fun litreWord(lang: String) = when (lang) {
        "ta" -> "லிட்டர்"; "hi" -> "लीटर"; "te" -> "లీటర్"; "kn" -> "ಲೀಟರ್"
        "ml" -> "ലിറ്റർ"; "bn" -> "লিটার"; "mr" -> "लिटर"; "gu" -> "લિટર"; else -> "litre"
    }

    private fun mlWord(lang: String) = when (lang) {
        "ta" -> "மில்லி"; "hi" -> "मिली"; "te" -> "మిల్లీ"; "kn" -> "ಮಿಲಿ"
        "ml" -> "മില്ലി"; "bn" -> "মিলি"; "mr" -> "मिली"; "gu" -> "મિલી"; else -> "millilitre"
    }

    private fun halfWord(lang: String) = when (lang) {
        "ta" -> "அரை"; "hi" -> "आधा"; "te" -> "అర"; "kn" -> "ಅರ್ಧ"; "ml" -> "അര"; else -> "half"
    }

    private fun unitWord(unit: String, lang: String) = when (unit.lowercase()) {
        "bn" -> when (lang) { "ta" -> "கட்டு"; "hi" -> "गड्डी"; else -> "bunch" }
        "tray" -> when (lang) { "ta" -> "தட்டு"; "hi" -> "ट्रे"; else -> "tray" }
        "set" -> when (lang) { "ta" -> "செட்"; "hi" -> "सेट"; else -> "set" }
        else -> when (lang) { "ta" -> "எண்ணிக்கை"; "hi" -> "पीस"; else -> "piece" }
    }
}
