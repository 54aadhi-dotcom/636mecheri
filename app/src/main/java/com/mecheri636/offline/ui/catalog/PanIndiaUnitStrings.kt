package com.mecheri636.offline.ui.catalog

import androidx.compose.runtime.Composable

/**
 * Commit G1: Pure native-script display formatters for:
 *  - All 22 canonical active catalog units + dynamic numeric-prefix packs (digits stay numeric, letters localize)
 *  - Brand header (636 + transliterated mecheri)
 *  - All 5 IndiaRegion titles (preserving numeric counts)
 *  - Quick-Pill bar, GridProductCard & ViewMode short labels (<= 16 chars, 360dp-safe)
 * Room DB and offline QR payloads continue storing canonical ASCII unit keys strictly unchanged.
 */
object PanIndiaUnitStrings {
    private val BASE_UNIT_MAP: Map<String, Map<String, String>> = mapOf(
        "kg" to mapOf("en" to "kg", "ta" to "கிலோ", "hi" to "किग्रा", "te" to "కిలో", "kn" to "ಕೆಜಿ", "ml" to "കിലോ", "bn" to "কেজি", "mr" to "किलो", "gu" to "કિલો", "pa" to "ਕਿਲੋ", "or" to "କିଲୋ", "ur" to "کلو"),
        "g" to mapOf("en" to "g", "ta" to "கி", "hi" to "ग्रा", "te" to "గ్రా", "kn" to "ಗ್ರಾಂ", "ml" to "ഗ്രാം", "bn" to "গ্রাম", "mr" to "ग्रॅम", "gu" to "ગ્રા", "pa" to "ਗ੍ਰਾਮ", "or" to "ଗ୍ରା", "ur" to "گرام"),
        "L" to mapOf("en" to "L", "ta" to "லி", "hi" to "ली", "te" to "లీ", "kn" to "ಲೀ", "ml" to "ലി", "bn" to "লি", "mr" to "लि", "gu" to "લિ", "pa" to "ਲੀ", "or" to "ଲି", "ur" to "لیٹر"),
        "ml" to mapOf("en" to "ml", "ta" to "மி.லி", "hi" to "मिली", "te" to "మి.లీ", "kn" to "ಮಿಲಿ", "ml" to "മില്ലി", "bn" to "মিলি", "mr" to "मिली", "gu" to "મિલી", "pa" to "ਮਿਲੀ", "or" to "ମିଲି", "ur" to "ملی"),
        "pc" to mapOf("en" to "pc", "ta" to "எண்", "hi" to "नग", "te" to "పీస్", "kn" to "ಪೀಸ್", "ml" to "എണ്ണം", "bn" to "টি", "mr" to "नग", "gu" to "નંગ", "pa" to "ਨਗ", "or" to "ଗୋଟି", "ur" to "عدد"),
        "bn" to mapOf("en" to "bn", "ta" to "கட்டு", "hi" to "गड्डी", "te" to "కట్ట", "kn" to "ಕಟ್ಟು", "ml" to "കെട്ട്", "bn" to "আঁটি", "mr" to "जुडी", "gu" to "જૂડી", "pa" to "ਗੁੱਟੀ", "or" to "ବିଡ଼ା", "ur" to "گڈی"),
        "set" to mapOf("en" to "set", "ta" to "தொகு", "hi" to "सेट", "te" to "సెట్", "kn" to "ಸೆಟ್", "ml" to "സെറ്റ്", "bn" to "সেট", "mr" to "संच", "gu" to "સેટ", "pa" to "ਸੈੱਟ", "or" to "ସେଟ୍", "ur" to "سیٹ"),
        "tray" to mapOf("en" to "tray", "ta" to "தட்டு", "hi" to "ट्रे", "te" to "ట్రే", "kn" to "ಟ್ರೇ", "ml" to "ട്രേ", "bn" to "ট্রে", "mr" to "ट्रे", "gu" to "ટ્રે", "pa" to "ਟ੍ਰੇ", "or" to "ଟ୍ରେ", "ur" to "ٹرے"),
        "pack" to mapOf("en" to "pack", "ta" to "பொதி", "hi" to "पैकेट", "te" to "ప్యాక్", "kn" to "ಪ್ಯಾಕ್", "ml" to "പാക്ക്", "bn" to "প্যাক", "mr" to "पॅक", "gu" to "પેક", "pa" to "ਪੈਕ", "or" to "ପ୍ୟାକ୍", "ur" to "پیک")
    )

    private val BRAND_MAP: Map<String, String> = mapOf("en" to "636mecheri", "ta" to "636மேச்சேரி", "hi" to "636मेचेरी", "te" to "636మెచేరి", "kn" to "636ಮೆಚೇರಿ", "ml" to "636മെച്ചേരി", "bn" to "636মেচেরি", "mr" to "636मेचेरी", "gu" to "636મેચેરી", "pa" to "636ਮੇਚੇਰੀ", "or" to "636ମେଚେରୀ", "ur" to "636میچیری")

    private val REGION_MAP: Map<String, Map<String, String>> = mapOf(
        "SOUTH" to mapOf("en" to "South (4)", "ta" to "தெற்கு (4)", "hi" to "दक्षिण (4)", "te" to "దక్షిణ (4)", "kn" to "ದಕ್ಷಿಣ (4)", "ml" to "തെക്ക് (4)", "bn" to "দক্ষিণ (4)", "mr" to "दक्षिण (4)", "gu" to "દક્ષિણ (4)", "pa" to "ਦੱਖਣ (4)", "or" to "ଦକ୍ଷିଣ (4)", "ur" to "جنوب (4)"),
        "NORTH" to mapOf("en" to "North & Central (7)", "ta" to "வடக்கு & மத்திய (7)", "hi" to "उत्तर व मध्य (7)", "te" to "ఉత్తర & మధ్య (7)", "kn" to "ಉತ್ತರ & ಮಧ್ಯ (7)", "ml" to "വടക്ക് & മധ്യ (7)", "bn" to "উত্তর ও মধ্য (7)", "mr" to "उत्तर व मध्य (7)", "gu" to "ઉત્તર અને મધ્ય (7)", "pa" to "ਉੱਤਰ ਤੇ ਮੱਧ (7)", "or" to "ଉତ୍ତର ଓ ମଧ୍ୟ (7)", "ur" to "شمال اور وسطی (7)"),
        "WEST" to mapOf("en" to "West (4)", "ta" to "மேற்கு (4)", "hi" to "पश्चिम (4)", "te" to "పశ్చిమ (4)", "kn" to "ಪಶ್ಚಿಮ (4)", "ml" to "പടിഞ്ഞാറ് (4)", "bn" to "পশ্চিম (4)", "mr" to "पश्चिम (4)", "gu" to "પશ્ચિમ (4)", "pa" to "ਪੱਛਮ (4)", "or" to "ପଶ୍ଚିମ (4)", "ur" to "مغرب (4)"),
        "EAST" to mapOf("en" to "East & NE (7)", "ta" to "கிழக்கு & வ.கி (7)", "hi" to "पूर्व व पू.उ. (7)", "te" to "తూర్పు & ఈశాన్య (7)", "kn" to "ಪೂರ್ವ & ಈಶಾನ್ಯ (7)", "ml" to "കിഴക്ക് & വ.കി (7)", "bn" to "পূর্ব ও উ.পূ. (7)", "mr" to "पूर्व व ईशान्य (7)", "gu" to "પૂર્વ અને ઉ.પૂ. (7)", "pa" to "ਪੂਰਬ ਤੇ ਉ.ਪੂ. (7)", "or" to "ପୂର୍ବ ଓ ଉ.ପୂ. (7)", "ur" to "مشرق و شمال مشرق (7)"),
        "GLOBAL" to mapOf("en" to "English (1)", "ta" to "ஆங்கிலம் (1)", "hi" to "अंग्रेज़ी (1)", "te" to "ఇంగ్లీష్ (1)", "kn" to "ಇಂಗ್ಲಿಷ್ (1)", "ml" to "ഇംഗ്ലീഷ് (1)", "bn" to "ইংরেজি (1)", "mr" to "इंग्रजी (1)", "gu" to "અંગ્રેજી (1)", "pa" to "ਅੰਗਰੇਜ਼ੀ (1)", "or" to "ଇଂରାଜୀ (1)", "ur" to "انگریزی (1)")
    )

    private val QUICK_MAP: Map<String, Map<String, String>> = mapOf(
        "Veg" to mapOf("en" to "Veg", "ta" to "சைவம்", "hi" to "शाकाहारी", "te" to "శాకాహారం", "kn" to "ಸಸ್ಯಹಾರಿ", "ml" to "സസ്യം", "bn" to "নিরামিষ", "mr" to "शाकाहारी", "gu" to "શાકાહારી", "pa" to "ਸ਼ਾਕਾਹਾਰੀ", "or" to "ନିରାମିଷ", "ur" to "سبزی خور"),
        "ON Only" to mapOf("en" to "ON Only", "ta" to "இருப்பில்", "hi" to "उपलब्ध", "te" to "ఉన్నవి", "kn" to "ಲಭ್ಯ", "ml" to "ലഭ്യമായവ", "bn" to "উপলব্ধ", "mr" to "उपलब्ध", "gu" to "ઉપલબ્ધ", "pa" to "ਉਪਲਬਧ", "or" to "ଉପଲବ୍ଧ", "ur" to "دستیاب"),
        "In Cart" to mapOf("en" to "In Cart", "ta" to "பையில்", "hi" to "झोले में", "te" to "సంచిలో", "kn" to "ಚೀಲದಲ್ಲಿ", "ml" to "സഞ്ചിയിൽ", "bn" to "ব্যাগে", "mr" to "पिशवीत", "gu" to "થેલીમાં", "pa" to "ਥੈਲੇ ਵਿੱਚ", "or" to "ଥଳିରେ", "ur" to "تھیلے میں"),
        "₹ Low" to mapOf("en" to "₹ Low", "ta" to "₹ குறைவு", "hi" to "₹ कम", "te" to "₹ తక్కువ", "kn" to "₹ ಕಡಿಮೆ", "ml" to "₹ കുറവ്", "bn" to "₹ কম", "mr" to "₹ कमी", "gu" to "₹ ઓછું", "pa" to "₹ ਘੱਟ", "or" to "₹ କମ୍", "ur" to "₹ کم"),
        "UI" to mapOf("en" to "UI", "ta" to "தோற்றம்", "hi" to "रूप", "te" to "రూపం", "kn" to "ನೋಟ", "ml" to "രൂപം", "bn" to "সাজ", "mr" to "रूप", "gu" to "દેખાવ", "pa" to "ਦਿੱਖ", "or" to "ରୂପ", "ur" to "شکل"),
        "Filter" to mapOf("en" to "Filter", "ta" to "வடிகட்டி", "hi" to "फ़िल्टर", "te" to "ఫిల్టర్", "kn" to "ಫಿಲ್ಟರ್", "ml" to "ഫിൽട്ടർ", "bn" to "ছাঁকনি", "mr" to "गाळणी", "gu" to "ફિલ્ટર", "pa" to "ਫਿਲਟਰ", "or" to "ଫିଲ୍ଟର୍", "ur" to "فلٹر"),
        "Sort" to mapOf("en" to "Sort", "ta" to "வரிசை", "hi" to "क्रम", "te" to "క్రమం", "kn" to "ಕ್ರಮ", "ml" to "ക്രമം", "bn" to "সাজান", "mr" to "क्रम", "gu" to "ક્રમ", "pa" to "ਕ੍ਰਮ", "or" to "କ୍ରମ", "ur" to "ترتیب"),
        "Hide" to mapOf("en" to "Hide", "ta" to "மறை", "hi" to "छुपाएं", "te" to "దాచు", "kn" to "ಮರೆಮಾಡಿ", "ml" to "മറയ്ക്കുക", "bn" to "লুকান", "mr" to "लपवा", "gu" to "છુપાવો", "pa" to "ਲੁਕਾਓ", "or" to "ଲୁଚାନ୍ତୁ", "ur" to "چھپائیں"),
        "+ Add" to mapOf("en" to "+ Add", "ta" to "+ சேர்", "hi" to "+ जोड़ें", "te" to "+ చేర్చు", "kn" to "+ ಸೇರಿಸಿ", "ml" to "+ ചേർക്കുക", "bn" to "+ যোগ", "mr" to "+ जोडा", "gu" to "+ ઉમેરો", "pa" to "+ ਜੋੜੋ", "or" to "+ ଯୋଗ", "ur" to "+ شامل"),
        "All" to mapOf("en" to "All", "ta" to "அனைத்து", "hi" to "सभी", "te" to "అన్నీ", "kn" to "ಎಲ್ಲಾ", "ml" to "എല്ലാം", "bn" to "সব", "mr" to "सर्व", "gu" to "બધું", "pa" to "ਸਭ", "or" to "ସବୁ", "ur" to "سب"),
        "Set ₹" to mapOf("en" to "Set ₹", "ta" to "விலை வை", "hi" to "₹ भाव रखें", "te" to "₹ ధర పెట్టు", "kn" to "₹ ಬೆಲೆ ಇಡಿ", "ml" to "₹ വില ഇടുക", "bn" to "₹ দাম দিন", "mr" to "₹ दर ठेवा", "gu" to "₹ ભાવ મૂકો", "pa" to "₹ ਭਾਅ ਰੱਖੋ", "or" to "₹ ଦର ଦିଅ", "ur" to "₹ قیمت"),
        "Not in shop" to mapOf("en" to "Not in shop", "ta" to "இல்லை", "hi" to "नहीं है", "te" to "లేదు", "kn" to "ಇಲ್ಲ", "ml" to "ഇല്ല", "bn" to "নেই", "mr" to "नाही", "gu" to "નથી", "pa" to "ਨਹੀਂ", "or" to "ନାହିଁ", "ur" to "نہیں"),
        "Picked" to mapOf("en" to "Picked", "ta" to "எடுத்தது", "hi" to "चुना गया", "te" to "ఎంపిక", "kn" to "ಆಯ್ಕೆ", "ml" to "തിരഞ്ഞെടുത്തു", "bn" to "নির্বাচিত", "mr" to "निवडले", "gu" to "પસંદ", "pa" to "ਚੁਣਿਆ", "or" to "ବଛା", "ur" to "منتخب"),
        "Grid" to mapOf("en" to "Grid", "ta" to "கட்டம்", "hi" to "ग्रिड", "te" to "గ్రిడ్", "kn" to "ಗ್ರಿಡ್", "ml" to "ഗ്രിഡ്", "bn" to "গ্রিড", "mr" to "ग्रिड", "gu" to "ગ્રીડ", "pa" to "ਗ੍ਰਿਡ", "or" to "ଗ୍ରିଡ୍", "ur" to "گرڈ"),
        "Compact" to mapOf("en" to "Compact", "ta" to "சுருக்கம்", "hi" to "संक्षिप्त", "te" to "చిన్నది", "kn" to "ಚಿಕ್ಕದು", "ml" to "ചെറുത്", "bn" to "ছোট", "mr" to "लहान", "gu" to "નાનું", "pa" to "ਛੋਟਾ", "or" to "ଛୋଟ", "ur" to "مختصر"),
        "List" to mapOf("en" to "List", "ta" to "பட்டியல்", "hi" to "सूची", "te" to "జాబితా", "kn" to "ಪಟ್ಟಿ", "ml" to "പട്ടിക", "bn" to "তালিকা", "mr" to "यादी", "gu" to "યાદી", "pa" to "ਸੂਚੀ", "or" to "ତାଲିକା", "ur" to "فہرست"),
        "Walk-in" to mapOf("en" to "Walk-in", "ta" to "நேரடி", "hi" to "सीधा ग्राहक", "te" to "నేరుగా", "kn" to "ನೇರ", "ml" to "നേരിട്ട്", "bn" to "সরাসরি", "mr" to "थेट ग्राहक", "gu" to "સીધા ગ્રાહક", "pa" to "ਸਿੱਧਾ ਗਾਹਕ", "or" to "ସିଧା ଗ୍ରାହକ", "ur" to "براہ راست"),
        "Clamped" to mapOf("en" to "Clamped", "ta" to "குறைப்பு", "hi" to "सीमित", "te" to "తగ్గింపు", "kn" to "ಮಿತಿ", "ml" to "കുറച്ചത്", "bn" to "সীমিত", "mr" to "मर्यादित", "gu" to "મર્યાદિત", "pa" to "ਸੀਮਤ", "or" to "ସୀମିତ", "ur" to "محدود"),
        "Bulk Rate" to mapOf("en" to "Bulk Rate", "ta" to "மொத்த விலை", "hi" to "थोक भाव", "te" to "హోల్‌సేల్", "kn" to "ಸಗಟು ದರ", "ml" to "മൊത്തവില", "bn" to "পাইকারি দর", "mr" to "घाऊक दर", "gu" to "જથ્થાબંધ ભાવ", "pa" to "ਥੋਕ ਰੇਟ", "or" to "ପାଇକାରୀ ଦର", "ur" to "تھوک قیمت"),
        "Sold Out" to mapOf("en" to "Sold Out", "ta" to "முடிந்தது", "hi" to "खत्म", "te" to "అయిపోయింది", "kn" to "ಮುಗಿದಿದೆ", "ml" to "തീർന്നു", "bn" to "শেষ", "mr" to "संपले", "gu" to "ખલાસ", "pa" to "ਖਤਮ", "or" to "ସରିଗଲା", "ur" to "ختم"),
        "Max" to mapOf("en" to "Max", "ta" to "அதிகம்", "hi" to "अधिकतम", "te" to "గరిష్టం", "kn" to "ಗರಿಷ್ಠ", "ml" to "പരമാവധി", "bn" to "সর্বোচ্চ", "mr" to "कमाल", "gu" to "મહત્તમ", "pa" to "ਵੱਧ ਤੋਂ ਵੱਧ", "or" to "ସର୍ବାଧିକ", "ur" to "زیادہ"),
        "Show" to mapOf("en" to "Show", "ta" to "காட்டு", "hi" to "दिखाएं", "te" to "చూపు", "kn" to "ತೋರಿಸು", "ml" to "കാണുക", "bn" to "দেখান", "mr" to "दाखवा", "gu" to "બતાવો", "pa" to "ਵੇਖੋ", "or" to "ଦେଖାନ୍ତୁ", "ur" to "دکھائیں"),
        "Show All" to mapOf("en" to "Show All", "ta" to "அனைத்தும்", "hi" to "सभी दिखाएं", "te" to "అన్నీ చూపు", "kn" to "ಎಲ್ಲಾ ತೋರಿಸು", "ml" to "എല്ലാം കാണുക", "bn" to "সব দেখান", "mr" to "सर्व दाखवा", "gu" to "બધું બતાવો", "pa" to "ਸਭ ਵੇਖੋ", "or" to "ସବୁ ଦେଖାନ୍ତୁ", "ur" to "سب دکھائیں")
    )

    private val DPAD_MAP: Map<String, Map<String, String>> = mapOf(
        "LEFT" to mapOf("en" to "L", "ta" to "இ", "hi" to "बा", "te" to "ఎ", "kn" to "ಎ", "ml" to "ഇ", "bn" to "বা", "mr" to "डा", "gu" to "ડા", "pa" to "ਖ", "or" to "ବା", "ur" to "ب"),
        "RIGHT" to mapOf("en" to "R", "ta" to "வ", "hi" to "दा", "te" to "కు", "kn" to "ಬ", "ml" to "വ", "bn" to "ডা", "mr" to "उ", "gu" to "જ", "pa" to "ਸ", "or" to "ଡା", "ur" to "د"),
        "GRID" to mapOf("en" to "G", "ta" to "ப", "hi" to "सू", "te" to "జా", "kn" to "ಪ", "ml" to "പ", "bn" to "তা", "mr" to "या", "gu" to "યા", "pa" to "ਸੂ", "or" to "ତା", "ur" to "ف")
    )

    private fun lookupBaseUnit(rawSuffix: String, baseLang: String): String? {
        val s = rawSuffix.trim()
        val key = when (s.lowercase()) {
            "kg", "kgs", "kilo" -> "kg"
            "g", "gm", "gms" -> "g"
            "l", "ltr", "ltrs", "liter", "litre" -> "L"
            "ml" -> "ml"
            "pc", "pcs", "piece", "nos" -> "pc"
            "bn", "bunch", "bundle" -> "bn"
            "set" -> "set"
            "tray" -> "tray"
            "pk", "pkt", "pack", "packet" -> "pack"
            else -> return null
        }
        val entry = BASE_UNIT_MAP[key] ?: return null
        return entry[baseLang] ?: entry["en"]
    }

    fun localizeUnit(rawUnit: String, langCode: String?): String {
        val clean = rawUnit.trim().ifBlank { "pc" }
        val base = PanIndiaStrings.resolveBaseLang(langCode)
        if (base == "en") return clean
        lookupBaseUnit(clean, base)?.let { return it }
        val digits = clean.takeWhile { it.isDigit() || it == '.' }
        val suffix = clean.substring(digits.length).trim()
        if (digits.isNotEmpty() && suffix.isNotEmpty()) {
            lookupBaseUnit(suffix, base)?.let { return "$digits $it" }
        }
        return clean
    }

    fun brandName(langCode: String?): String {
        val base = PanIndiaStrings.resolveBaseLang(langCode)
        return BRAND_MAP[base] ?: "636mecheri"
    }

    @Composable
    fun brandText(): String = brandName(LocalIndiaLang.current.code)

    fun regionLabel(regionKey: String, langCode: String?): String {
        val base = PanIndiaStrings.resolveBaseLang(langCode)
        val entry = REGION_MAP[regionKey.trim().uppercase()] ?: return regionKey
        return entry[base] ?: entry["en"] ?: regionKey
    }

    fun quickLabelOrNull(enKey: String, langCode: String?): String? {
        val base = PanIndiaStrings.resolveBaseLang(langCode)
        val entry = QUICK_MAP[enKey.trim()] ?: return null
        return entry[base] ?: entry["en"]
    }

    fun quickLabel(enKey: String, langCode: String?): String =
        quickLabelOrNull(enKey, langCode) ?: enKey

    @Composable
    fun quickText(enKey: String): String = quickLabel(enKey, LocalIndiaLang.current.code)

    @Composable
    fun quickTextOrFallback(enKey: String, taFallback: String): String {
        val code = LocalIndiaLang.current.code
        return quickLabelOrNull(enKey, code) ?: PanIndiaStrings.bi(enKey, taFallback, code)
    }

    fun dpadTag(slot: String, langCode: String?): String {
        val base = PanIndiaStrings.resolveBaseLang(langCode)
        val entry = DPAD_MAP[slot.trim().uppercase()] ?: return slot
        return entry[base] ?: entry["en"] ?: slot
    }

    fun allQuickKeys(): Set<String> = QUICK_MAP.keys
}
