package com.mecheri636.offline.ui.catalog

import androidx.annotation.DrawableRes
import com.mecheri636.offline.R
import java.util.Locale

/**
 * Deterministic, R8-safe Vector Icon Registry & Strict Word-Boundary Matcher:
 * - Directly maps Room's `iconResName` ("ic_shop_001".."ic_shop_085" and "ic_prod_001".."ic_prod_160").
 * - Uses strict word boundaries for English keywords and safe Tamil checks so:
 *   "boiled" NEVER triggers "oil", "grated"/"marathi" NEVER trigger "rat",
 *   "papad" NEVER triggers "pad", "steam" NEVER triggers "tea", "bundle" NEVER triggers "bun",
 *   and "தீப்பெட்டி" NEVER triggers "தீப".
 */
object ShopVectorRegistry {

    private val DIRECT_SHOP_KEYS: Set<String> = (1..85).map { "ic_shop_%03d".format(Locale.US, it) }.toSet()

    fun isDirectShopKey(key: String?): Boolean = key != null && key in DIRECT_SHOP_KEYS

    fun parseProdIconId(iconResName: String?): Int? {
        if (iconResName.isNullOrBlank() || !iconResName.startsWith("ic_prod_")) return null
        val n = iconResName.removePrefix("ic_prod_").toIntOrNull() ?: return null
        return if (n in 1..160) n else null
    }

    /**
     * Strict ASCII word-boundary check (pure Kotlin, zero regex overhead).
     * Returns true ONLY if `phrase` appears as whole word(s) inside `lowerText`.
     */
    fun hasWord(lowerText: String, phrase: String): Boolean {
        if (phrase.isEmpty() || lowerText.isEmpty()) return false
        var start = 0
        while (true) {
            val idx = lowerText.indexOf(phrase, start)
            if (idx < 0) return false
            val beforeOk = idx == 0 || !isAsciiWordChar(lowerText[idx - 1])
            val end = idx + phrase.length
            val afterOk = end >= lowerText.length || !isAsciiWordChar(lowerText[end])
            if (beforeOk && afterOk) return true
            start = idx + 1
        }
    }

    private fun isAsciiWordChar(ch: Char): Boolean =
        (ch in 'a'..'z') || (ch in '0'..'9')

    fun resolveIconKey(
        iconResName: String,
        nameEn: String,
        nameTa: String,
        categoryCode: String
    ): String {
        val cleanKey = iconResName.trim()
        if (isDirectShopKey(cleanKey) || parseProdIconId(cleanKey) != null) return cleanKey
        return resolveKeywordKey(nameEn, nameTa, categoryCode) ?: "ic_shop_085"
    }

    fun resolveKeywordKey(nameEn: String, nameTa: String, categoryCode: String): String? {
        val en = nameEn.lowercase(Locale.US)
        val ta = nameTa.lowercase(Locale.US)
        fun w(word: String): Boolean = hasWord(en, word)
        fun t(sub: String): Boolean = sub in ta

        return when {
            // 1. High-priority Safety / Pooja / Discreet / Baby / Personal Care / Cleaning
            w("acid") || w("bleach") || w("bleaching") || w("toilet") || w("drain") || t("ஆசிட்") -> "ic_shop_066"
            w("rat") || w("bait") || w("poison") || w("cockroach") || w("ant") || t("எலி") -> "ic_shop_068"
            w("agarbathi") || w("incense") || w("dhoop") || w("matchbox") || t("ஊதுபத்தி") || t("தீப்பெட்டி") -> "ic_shop_069"
            w("lamp") || w("deepam") || w("panchadeepam") || w("neem oil") || w("iluppai") || t("தீபம்") || t("தீப ") || t("விளக்கு") || t("விளக்கெண்ணெய்") -> "ic_shop_071"
            w("camphor") || w("sambrani") || w("loban") || t("கற்பூரம்") || t("சாம்பிராணி") -> "ic_shop_070"
            w("vibhuti") || w("kumkum") || w("sandhanam") || w("panneer") || w("rose water") || w("carry bag") || w("cloth bag") || w("garbage") || w("foil") || w("paper plates") || w("paper cups") || t("பன்னீர்") || t("மஞ்சப்பை") || t("திருநீறு") || t("குங்குமம்") -> "ic_shop_072"
            w("sanitary") || w("panty") || w("liner") || w("liners") || w("personal care") || t("சானிட்டரி") || t("தனிப்பட்ட பராமரிப்பு") -> "ic_shop_058"
            w("adult diaper") || w("adult care") || t("பெரியவர் கேர்") || t("பெரியவர் டயப்பர்") -> "ic_shop_059"
            w("formula") || w("infant") || w("cereal") || t("குழந்தை உணவு") -> "ic_shop_057"
            w("diaper") || w("wipes") || w("massage oil") || t("டயப்பர்") -> "ic_shop_056"
            w("front load") || w("front-load") || t("பிரண்ட் லோட்") -> "ic_shop_063"
            w("top load") || w("top-load") || t("டாப் லோட்") -> "ic_shop_062"
            w("phenyl") || w("floor") || w("broom") || w("mop") || w("naphthalene") || w("freshener") || t("பினாயில்") || t("துடைப்பம்") -> "ic_shop_065"
            w("mosquito") || w("coil") || t("கொசு") -> "ic_shop_067"
            w("dish") || w("dishwash") || w("scrubber") || w("sponge") || t("பாத்திரம்") -> "ic_shop_064"
            w("handwash") || w("sanitizer") || w("antiseptic") || w("bandage") || w("cotton roll") -> "ic_shop_060"
            w("washing") || w("detergent") || w("softener") || w("whitener") || t("சலவை") || t("துணி சோப்பு") -> "ic_shop_061"
            w("shampoo") || w("conditioner") || w("face wash") || w("body wash") || w("lotion") || t("ஷாம்பூ") -> "ic_shop_052"
            w("hair oil") || w("shikakai") || w("henna") || w("aloe") || t("தலை எண்ணெய்") || t("சீயக்காய்") -> "ic_shop_053"
            w("toothpaste") || w("toothbrush") || w("mouthwash") || w("tooth") || w("tongue") || t("பற்பசை") || t("பிரஷ்") -> "ic_shop_054"
            w("razor") || w("blades") || w("shaving") || w("talcum") || w("deodorant") || w("ear buds") -> "ic_shop_055"
            w("soap") || t("சோப்பு") -> "ic_shop_051"

            // 2. Snacks, Papad, Vadam, Bakery, Sweets & Beverages (Checked BEFORE raw ingredients like urad/rice/oil)
            w("chips") || w("mixture") || w("murukku") || w("papad") || w("appalam") || w("vadam") || w("fryums") || w("sev") || w("pakoda") || w("thattai") || w("seedai") || w("chikki") || w("makhana") || t("சிப்ஸ்") || t("மிக்சர்") || t("முறுக்கு") || t("அப்பளம்") -> "ic_shop_050"
            w("biscuit") || w("biscuits") || w("cookie") || w("cracker") || w("wafer") || t("பிஸ்கட்") -> "ic_shop_047"
            w("noodle") || w("noodles") || w("vermicelli") || w("semiya") || w("pasta") || w("corn flakes") || w("muesli") || t("நூடுல்ஸ்") || t("சேமியா") -> "ic_shop_048"
            w("sauce") || w("ketchup") || w("jam") || w("honey") || w("vinegar") || w("mayonnaise") || w("peanut butter") || t("சாஸ்") || t("தேன்") -> "ic_shop_049"
            w("water can") || w("water refill") || w("drinking water") || w("20l") || w("5l") || t("தண்ணி கேன்") || t("குடிநீர்") -> "ic_shop_046"
            w("coffee") || w("chicory") || t("காபி") -> "ic_shop_043"
            w("tea") || w("chai") || t("டீ") || t("தேயிலை") -> "ic_shop_042"
            w("malt") || w("health drink") || w("glucose") || w("cocoa") || w("ors") -> "ic_shop_044"
            w("juice") || w("soda") || w("sarbath") || w("syrup") || w("drink") || t("ஜூஸ்") || t("சோடா") -> "ic_shop_045"
            w("ice cream") || w("kulfi") || w("jigarthanda") || t("ஐஸ்") -> "ic_shop_041"
            w("sweet") || w("halwa") || w("laddu") || w("mysore pak") || w("palkova") || w("peda") || w("jangiri") || w("jamun") || w("rasgulla") || w("badusha") || w("katli") || w("papdi") || w("adhirasam") || t("அல்வா") || t("லட்டு") || t("பால்கோவா") -> "ic_shop_040"
            w("cake") || w("brownie") || t("கேக்") -> "ic_shop_039"
            w("puff") || w("puffs") || w("samosa") || w("cutlet") || t("பப்ஸ்") || t("சமோசா") -> "ic_shop_038"
            w("bun") || w("rusk") || w("pav") || w("pizza base") || t("பன்") || t("ரஸ்க்") -> "ic_shop_037"
            w("bread") || t("பிரெட்") || t("ரொட்டி") -> "ic_shop_036"

            // 3. Milk Fat Colors & Dairy (Guard t("பால்") against "பால் சுறா கருவாடு")
            (w("milk") || (t("பால்") && !t("கருவாடு"))) && (w("blue") || w("toned") || t("நீல")) -> "ic_shop_027"
            (w("milk") || (t("பால்") && !t("கருவாடு"))) && (w("green") || w("standard") || t("பச்சை")) -> "ic_shop_028"
            (w("milk") || (t("பால்") && !t("கருவாடு"))) && (w("orange") || w("full cream") || t("ஆரஞ்சு") || t("கிரீம்")) -> "ic_shop_029"
            (w("milk") || (t("பால்") && !t("கருவாடு"))) && (w("pink") || w("diet") || w("rose milk") || t("பிங்க்") || t("ரோஸ் மில்க்")) -> "ic_shop_030"
            w("cow milk") || w("loose milk") || t("பசும்பால்") -> "ic_shop_031"
            w("curd") || w("buttermilk") || w("lassi") || w("cream") || t("தயிர்") || t("மோர்") -> "ic_shop_032"
            w("paneer") || t("பனீர்") -> "ic_shop_033"
            w("butter") || w("cheese") || t("வெண்ணெய்") || t("சீஸ்") -> "ic_shop_034"
            w("batter") || w("ready chapati") || w("ready malabar") || t("தோசை மாவு") -> "ic_shop_035"
            w("ghee") || w("vanaspati") || t("நெய்") -> "ic_shop_026"
            w("milk") || (t("பால்") && !t("கருவாடு")) -> "ic_shop_027"

            // 4. Edible Oils (Strict whole-word `w("oil")` — NEVER matches "boiled"!)
            w("chekku") || w("gingelly") || w("sesame oil") || w("groundnut oil") || w("coconut oil") || (w("mustard") && w("oil")) || t("நல்லெண்ணெய்") || t("செக்கு") -> "ic_shop_024"
            w("oil") || t("எண்ணெய்") -> "ic_shop_025"

            // 5. Cooked Hotel Meals & Biryani (Checked BEFORE raw rice)
            w("biryani") || w("kuska") || t("பிரியாணி") || t("குஸ்கா") -> "ic_shop_083"
            w("meals") || w("meal") || w("sambar rice") || w("curd rice") || w("tomato rice") || w("lemon rice") || w("fried rice") || w("salna") || t("சாப்பாடு") || t("சாதம்") -> "ic_shop_084"

            // 6. Rice, Millets, Dals & Flours
            w("ragi") || w("kambu") || w("thinai") || w("samai") || w("varagu") || w("kuthiraivali") || w("cholam") || w("millet") || t("கேழ்வரகு") || t("கம்பு") || t("தினை") || t("சாமை") || t("வரகு") -> "ic_shop_004"
            w("basmati") || w("seeraga samba") || t("பாஸ்மதி") || t("சீரக சம்பா") -> "ic_shop_003"
            w("raw rice") || w("idli rice") || w("broken rice") || t("பச்சரிசி") || t("இட்லி அரிசி") -> "ic_shop_002"
            w("rice") || w("ponni") || w("samba") || t("அரிசி") || t("பொன்னி") -> "ic_shop_001"
            w("urad") || t("உளுந்து") || t("உளுத்தம்") -> "ic_shop_006"
            w("fried gram") || w("roasted gram") || w("pottukadalai") || w("groundnut") || w("peanut") || w("chickpeas") || w("chana") || w("kollu") || w("rajma") || w("soya") || t("பொட்டுக்கடலை") || t("வேர்க்கடலை") || t("கொண்டைக்கடலை") -> "ic_shop_007"
            w("dal") || w("gram") || w("lentil") || w("peas") || w("mochai") || w("karamani") || t("பருப்பு") || t("பயறு") -> "ic_shop_005"
            w("rava") || w("sooji") || w("aval") || w("poha") || w("oats") || w("sago") || w("javvarisi") || w("pori") || t("ரவை") || t("அவல்") || t("ஜவ்வரிசி") -> "ic_shop_009"
            w("atta") || w("flour") || w("maida") || w("besan") || w("wheat") || t("கோதுமை") || t("மைதா") -> "ic_shop_008"

            // 7. Spices, Masalas, Dry Fruits & Sugars
            w("turmeric") || t("மஞ்சள்") -> "ic_shop_013"
            w("chilli powder") || w("chili powder") || t("மிளகாய் தூள்") || t("மிளகாய்த் தூள்") -> "ic_shop_014"
            w("dry chilli") || w("red chilli") || w("mor milagai") || t("வரமிளகாய்") -> "ic_shop_016"
            w("sambar") || w("rasam") || w("masala") || w("coriander powder") || w("pepper powder") || w("cumin powder") || w("fennel powder") || w("ginger powder") || t("மல்லித் தூள்") || t("சாம்பார்") || t("ரசம்") || t("மசாலா") -> "ic_shop_015"
            w("podi") || w("pickle") || w("puliyodarai") || t("ஊறுகாய்") || t("பொடி") -> "ic_shop_021"
            w("hing") || w("asafoetida") || w("saffron") || w("custard") || w("essence") || t("பெருங்காயம்") -> "ic_shop_019"
            w("tamarind") || w("vathal") || w("vadagam") || t("புளி") || t("வத்தல்") -> "ic_shop_020"
            w("cardamom") || w("cloves") || w("clove") || w("cinnamon") || w("star anise") || w("bay leaf") || w("kalpasi") || w("moggu") || w("nutmeg") || w("mace") || t("ஏலக்காய்") || t("கிராம்பு") || t("பட்டை") -> "ic_shop_018"
            w("cumin") || w("jeera") || w("pepper") || w("mustard") || w("fenugreek") || w("methi") || w("fennel") || w("ajwain") || w("poppy") || w("sesame") || w("coriander seeds") || w("sukku") || w("kadukkai") || w("thandrikai") || t("சீரகம்") || t("மிளகு") || t("கடுகு") || t("வெந்தயம்") -> "ic_shop_017"
            w("cashew") || w("almond") || w("almonds") || w("badam") || w("pistachio") || w("walnut") || w("copra") || w("kopparai") || w("desiccated coconut") || t("முந்திரி") || t("பாதாம்") -> "ic_shop_022"
            w("raisin") || w("raisins") || w("dates") || w("figs") || w("apricots") || w("dry grapes") || t("திராட்சை") || t("பேரீச்சம்") -> "ic_shop_023"
            w("palm jaggery") || w("karupatti") || w("country sugar") || w("palm candy") || w("brown sugar") || t("கருப்பட்டி") || t("நாட்டுச் சர்க்கரை") -> "ic_shop_012"
            w("jaggery") || w("vellam") || t("வெல்லம்") -> "ic_shop_011"
            w("sugar") || w("salt") || w("baking soda") || w("baking powder") || w("yeast") || w("kalkandu") || w("stevia") || t("சர்க்கரை") || t("உப்பு") || t("கற்கண்டு") -> "ic_shop_010"

            // 8. Meat, Fish, Karuvadu, Eggs & Hotel Tiffin
            w("karuvadu") || w("dry fish") || w("dry shrimp") || t("கருவாடு") -> "ic_shop_078"
            w("rohu") || w("catla") || w("dam fish") || w("kendai") || w("tilapia") || w("murrel") || w("catfish") || t("ரோகு") || t("கட்லா") || t("அணை மீன்") -> "ic_shop_077"
            w("prawn") || w("prawns") || w("crab") || w("squid") || t("இறால்") || t("நண்டு") || t("கணவாய்") -> "ic_shop_079"
            w("fish") || w("vanjaram") || w("sankara") || w("mathi") || w("sardine") || w("mackerel") || w("pomfret") || w("anchovy") || w("barracuda") || w("tuna") || w("shark") || t("மீன்") -> "ic_shop_076"
            w("egg") || w("eggs") || w("omelette") || w("kalakki") || w("half-boil") || t("முட்டை") -> "ic_shop_080"
            w("country chicken") || w("naatu") || w("kadaknath") || w("quail") || w("duck") || t("நாட்டுக் கோழி") || t("நாட்டுக்கோழி") || t("காடை") -> "ic_shop_074"
            w("chicken") || w("broiler") || t("கோழி") || t("சிக்கன்") -> "ic_shop_073"
            w("mutton") || w("lamb") || w("goat") || t("ஆட்டு") || t("மட்டன்") -> "ic_shop_075"
            w("idli") || w("vada") || w("pongal") || w("kichadi") || w("poori") || w("paniyaram") || w("idiyappam") || w("appam") || w("puttu") || w("bajji") || w("tiffin") || t("இட்லி") || t("வடை") || t("பொங்கல்") -> "ic_shop_081"
            w("dosa") || w("uttapam") || w("parotta") || w("chapathi") || w("chapati") || w("adai") || w("thattuvadai") || w("norukkal") || t("தோசை") || t("பரோட்டா") || t("சப்பாத்தி") -> "ic_shop_082"

            // 9. Category Defaults
            categoryCode == "GROC_RICE" -> "ic_shop_001"
            categoryCode == "GROC_SPICE" -> "ic_shop_015"
            categoryCode == "GROC_OIL" -> "ic_shop_024"
            categoryCode == "GROC_SNACK" -> "ic_shop_050"
            categoryCode == "GROC_HOME" -> "ic_shop_061"
            categoryCode == "HOTEL_TIFFIN" -> "ic_shop_082"
            categoryCode == "HOTEL_MEAL" -> "ic_shop_084"
            categoryCode == "HOTEL_DRINK" -> "ic_shop_042"
            categoryCode == "MEAT" -> "ic_shop_073"
            categoryCode == "FISH" -> "ic_shop_076"
            categoryCode == "EGG" -> "ic_shop_080"
            categoryCode == "DAIRY" -> "ic_shop_027"
            categoryCode == "BAKERY" -> "ic_shop_036"
            categoryCode == "POOJA" -> "ic_shop_071"
            categoryCode == "CLEANING" || categoryCode == "PEST" -> "ic_shop_065"
            categoryCode == "PERSONAL_CARE" || categoryCode == "HYGIENE" -> "ic_shop_051"
            categoryCode == "BABY" -> "ic_shop_056"
            else -> null
        }
    }

    fun categoryTintArgb(categoryCode: String): Pair<Long, Long> = when (categoryCode) {
        "GROC_RICE" -> 0xFFFFF8E1L to 0xFFF57F17L
        "GROC_SPICE" -> 0xFFFBE9E7L to 0xFFD84315L
        "GROC_OIL" -> 0xFFFFFDE7L to 0xFFF9A825L
        "GROC_SNACK" -> 0xFFEFEBE9L to 0xFF6D4C41L
        "GROC_HOME" -> 0xFFE3F2FDL to 0xFF1565C0L
        "HOTEL_TIFFIN" -> 0xFFFFF3E0L to 0xFFEF6C00L
        "HOTEL_MEAL" -> 0xFFFCE4ECL to 0xFFC2185BL
        "HOTEL_DRINK" -> 0xFFE8F5E9L to 0xFF2E7D32L
        "MEAT" -> 0xFFFFEBEEL to 0xFFC62828L
        "FISH" -> 0xFFE0F7FAL to 0xFF00838FL
        "EGG" -> 0xFFFFF8E1L to 0xFFFF8F00L
        "DAIRY" -> 0xFFE8EAF6L to 0xFF283593L
        "BAKERY" -> 0xFFF3E5F5L to 0xFF6A1B9AL
        else -> 0xFFE8F5E9L to 0xFF2E7D32L
    }

    @DrawableRes
    fun drawableForKey(key: String?): Int? {
        if (key.isNullOrBlank()) return null
        parseProdIconId(key)?.let { return ProductIconMap.drawableFor(it) }
        return when (key) {
            "ic_shop_001" -> R.drawable.ic_shop_001
            "ic_shop_002" -> R.drawable.ic_shop_002
            "ic_shop_003" -> R.drawable.ic_shop_003
            "ic_shop_004" -> R.drawable.ic_shop_004
            "ic_shop_005" -> R.drawable.ic_shop_005
            "ic_shop_006" -> R.drawable.ic_shop_006
            "ic_shop_007" -> R.drawable.ic_shop_007
            "ic_shop_008" -> R.drawable.ic_shop_008
            "ic_shop_009" -> R.drawable.ic_shop_009
            "ic_shop_010" -> R.drawable.ic_shop_010
            "ic_shop_011" -> R.drawable.ic_shop_011
            "ic_shop_012" -> R.drawable.ic_shop_012
            "ic_shop_013" -> R.drawable.ic_shop_013
            "ic_shop_014" -> R.drawable.ic_shop_014
            "ic_shop_015" -> R.drawable.ic_shop_015
            "ic_shop_016" -> R.drawable.ic_shop_016
            "ic_shop_017" -> R.drawable.ic_shop_017
            "ic_shop_018" -> R.drawable.ic_shop_018
            "ic_shop_019" -> R.drawable.ic_shop_019
            "ic_shop_020" -> R.drawable.ic_shop_020
            "ic_shop_021" -> R.drawable.ic_shop_021
            "ic_shop_022" -> R.drawable.ic_shop_022
            "ic_shop_023" -> R.drawable.ic_shop_023
            "ic_shop_024" -> R.drawable.ic_shop_024
            "ic_shop_025" -> R.drawable.ic_shop_025
            "ic_shop_026" -> R.drawable.ic_shop_026
            "ic_shop_027" -> R.drawable.ic_shop_027
            "ic_shop_028" -> R.drawable.ic_shop_028
            "ic_shop_029" -> R.drawable.ic_shop_029
            "ic_shop_030" -> R.drawable.ic_shop_030
            "ic_shop_031" -> R.drawable.ic_shop_031
            "ic_shop_032" -> R.drawable.ic_shop_032
            "ic_shop_033" -> R.drawable.ic_shop_033
            "ic_shop_034" -> R.drawable.ic_shop_034
            "ic_shop_035" -> R.drawable.ic_shop_035
            "ic_shop_036" -> R.drawable.ic_shop_036
            "ic_shop_037" -> R.drawable.ic_shop_037
            "ic_shop_038" -> R.drawable.ic_shop_038
            "ic_shop_039" -> R.drawable.ic_shop_039
            "ic_shop_040" -> R.drawable.ic_shop_040
            "ic_shop_041" -> R.drawable.ic_shop_041
            "ic_shop_042" -> R.drawable.ic_shop_042
            "ic_shop_043" -> R.drawable.ic_shop_043
            "ic_shop_044" -> R.drawable.ic_shop_044
            "ic_shop_045" -> R.drawable.ic_shop_045
            "ic_shop_046" -> R.drawable.ic_shop_046
            "ic_shop_047" -> R.drawable.ic_shop_047
            "ic_shop_048" -> R.drawable.ic_shop_048
            "ic_shop_049" -> R.drawable.ic_shop_049
            "ic_shop_050" -> R.drawable.ic_shop_050
            "ic_shop_051" -> R.drawable.ic_shop_051
            "ic_shop_052" -> R.drawable.ic_shop_052
            "ic_shop_053" -> R.drawable.ic_shop_053
            "ic_shop_054" -> R.drawable.ic_shop_054
            "ic_shop_055" -> R.drawable.ic_shop_055
            "ic_shop_056" -> R.drawable.ic_shop_056
            "ic_shop_057" -> R.drawable.ic_shop_057
            "ic_shop_058" -> R.drawable.ic_shop_058
            "ic_shop_059" -> R.drawable.ic_shop_059
            "ic_shop_060" -> R.drawable.ic_shop_060
            "ic_shop_061" -> R.drawable.ic_shop_061
            "ic_shop_062" -> R.drawable.ic_shop_062
            "ic_shop_063" -> R.drawable.ic_shop_063
            "ic_shop_064" -> R.drawable.ic_shop_064
            "ic_shop_065" -> R.drawable.ic_shop_065
            "ic_shop_066" -> R.drawable.ic_shop_066
            "ic_shop_067" -> R.drawable.ic_shop_067
            "ic_shop_068" -> R.drawable.ic_shop_068
            "ic_shop_069" -> R.drawable.ic_shop_069
            "ic_shop_070" -> R.drawable.ic_shop_070
            "ic_shop_071" -> R.drawable.ic_shop_071
            "ic_shop_072" -> R.drawable.ic_shop_072
            "ic_shop_073" -> R.drawable.ic_shop_073
            "ic_shop_074" -> R.drawable.ic_shop_074
            "ic_shop_075" -> R.drawable.ic_shop_075
            "ic_shop_076" -> R.drawable.ic_shop_076
            "ic_shop_077" -> R.drawable.ic_shop_077
            "ic_shop_078" -> R.drawable.ic_shop_078
            "ic_shop_079" -> R.drawable.ic_shop_079
            "ic_shop_080" -> R.drawable.ic_shop_080
            "ic_shop_081" -> R.drawable.ic_shop_081
            "ic_shop_082" -> R.drawable.ic_shop_082
            "ic_shop_083" -> R.drawable.ic_shop_083
            "ic_shop_084" -> R.drawable.ic_shop_084
            "ic_shop_085" -> R.drawable.ic_shop_085
            else -> null
        }
    }
}
