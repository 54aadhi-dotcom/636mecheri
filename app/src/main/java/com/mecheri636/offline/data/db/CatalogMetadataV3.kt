package com.mecheri636.offline.data.db

data class ProductMetaV3(
    val shapeCode: String,
    val colorCode: String,
    val sizeRank: Int,
    val weightRank: Int,
    val searchKeywords: String,
    val isPerishable: Boolean,
    val defBundleMilli: Long,
    val unitStepMode: String
)

object CatalogMetadataV3 {
    const val STEP_WEIGHT_GRAMS = "WEIGHT_GRAMS"
    const val STEP_FINE_GRAMS = "FINE_GRAMS"
    const val STEP_LIQUID_ML = "LIQUID_ML"
    const val STEP_HALF_ALLOWED_PC = "HALF_ALLOWED_PC"
    const val STEP_WHOLE_ONLY = "WHOLE_ONLY"

    // TN half-piece items specified in V2_MASTER_SPEC Section 3A
    private val HALF_ALLOWED_IDS = setOf(16, 17, 26, 27, 73, 122, 125)

    private val FINE_GRAM_CATS = setOf(
        "GROC_SPICE", "GROC_SNACK", "BAKERY", "KARUVADU",
        "SPICE_DAILY_CHILLI", "SPICE_GARAM_AROMATIC", "MASALA_CURRY_POWDER",
        "PODI_INSTANT_MIX", "SIDDHA_EDIBLE", "DRY_FRUIT_NUT_SEED",
        "DRY_FISH_KARUVADU", "SAVOURY_CHIPS_SNACK", "SNACKS_TN_TRADITIONAL",
        "TRADITIONAL_TN_SWEETS", "SWEETS_FESTIVAL_MILK", "VATHAL_APPALAM",
        "BAKERY_BREAD_PUFFS", "CAKES_ICE_CONFECTION"
    )

    fun resolveStepMode(productId: Int, defaultUnit: String, categoryCode: String = ""): String = when {
        productId in HALF_ALLOWED_IDS -> STEP_HALF_ALLOWED_PC
        defaultUnit == "L" -> STEP_LIQUID_ML
        defaultUnit == "kg" && categoryCode.uppercase() in FINE_GRAM_CATS -> STEP_FINE_GRAMS
        defaultUnit == "kg" -> STEP_WEIGHT_GRAMS
        else -> STEP_WHOLE_ONLY
    }

    private data class RawMeta(
        val shape: String,
        val color: String,
        val size: Int,
        val weight: Int,
        val kw: String,
        val perish: Boolean,
        val bundle: Long
    )

    private val BY_ID: Map<Int, RawMeta> = mapOf(
        1 to RawMeta("ROUND", "RED", 2, 2, "thakkali takkali naatu", true, 500L),
        2 to RawMeta("OVAL", "RED", 2, 2, "thakkali takkali bangalore hybrid", true, 500L),
        3 to RawMeta("ROUND", "RED", 1, 2, "chinna vengayam sambar", false, 500L),
        4 to RawMeta("ROUND", "RED", 2, 2, "periya vengayam bellary pyaz", false, 1000L),
        5 to RawMeta("OVAL", "BROWN", 2, 2, "urulai urulaikizhangu aloo", false, 500L),
        6 to RawMeta("ROUND", "BROWN", 1, 2, "siru urulai baby aloo", false, 500L),
        7 to RawMeta("LONG", "ORANGE", 2, 2, "carrot ooty kerot", false, 250L),
        8 to RawMeta("ROOT", "PURPLE", 2, 2, "beetroot beet", false, 250L),
        9 to RawMeta("LONG", "WHITE", 2, 2, "mullangi vellai mooli", false, 250L),
        10 to RawMeta("ROOT", "RED", 1, 2, "sivappu mullangi red mooli", false, 250L),
        11 to RawMeta("OVAL", "PURPLE", 2, 2, "kathirikai kathirikkai brinjal ootha", true, 250L),
        12 to RawMeta("OVAL", "GREEN", 2, 2, "pachai kathirikai vari brinjal", true, 250L),
        13 to RawMeta("OVAL", "PURPLE", 2, 2, "mullu kathirikai thorny", true, 250L),
        14 to RawMeta("LONG", "GREEN", 2, 1, "vendakkai vendaikkai bhindi", true, 250L),
        15 to RawMeta("LONG", "GREEN", 3, 2, "murungaikai murungaikkai", true, 2000L),
        16 to RawMeta("ROUND", "GREEN", 3, 3, "muttaikose muttaikos gobi", false, 500L),
        17 to RawMeta("ROUND", "PURPLE", 3, 3, "ootha muttaikose red cabbage", false, 500L),
        18 to RawMeta("ROUND", "WHITE", 3, 3, "cauliflower gobi poo", true, 1000L),
        19 to RawMeta("ROOT", "GREEN", 2, 2, "noolkol knolkhol", false, 250L),
        20 to RawMeta("ROOT", "WHITE", 2, 2, "turnip shalgam", false, 250L),
        21 to RawMeta("LONG", "GREEN", 2, 2, "pavakkai pagarkai karela", true, 250L),
        22 to RawMeta("OVAL", "GREEN", 1, 1, "mithi pavakkai chinna pagarkai", true, 250L),
        23 to RawMeta("LONG", "GREEN", 3, 2, "pudalangai pudalankai", true, 250L),
        24 to RawMeta("LONG", "GREEN", 3, 2, "peerkangai peerkankai", true, 250L),
        25 to RawMeta("LONG", "GREEN", 3, 3, "suraikai suraikkai sorakkai lauki", false, 1000L),
        26 to RawMeta("ROUND", "WHITE", 3, 3, "vellai poosani poosanikai", false, 1000L),
        27 to RawMeta("ROUND", "ORANGE", 3, 3, "manjal poosani parangikai parangikkai", false, 1000L),
        28 to RawMeta("OVAL", "GREEN", 1, 1, "kovakkai kovaikkai tendli", true, 250L),
        29 to RawMeta("OVAL", "GREEN", 2, 2, "chowchow seemai kathirikai", false, 250L),
        30 to RawMeta("LONG", "GREEN", 2, 2, "vellarikai vellarikkai kakdi", true, 250L),
        31 to RawMeta("OVAL", "YELLOW", 2, 2, "manjal vellari dosakai", false, 500L),
        32 to RawMeta("OVAL", "GREEN", 1, 1, "athalakkai pazhupagarkai", true, 250L),
        33 to RawMeta("LONG", "GREEN", 2, 2, "nurai peerkangai sponge", true, 250L),
        34 to RawMeta("ROUND", "GREEN", 2, 2, "tinda apple gourd", true, 250L),
        35 to RawMeta("POD", "GREEN", 2, 1, "beans french", true, 250L),
        36 to RawMeta("POD", "GREEN", 2, 1, "kothavarangai gawar", true, 250L),
        37 to RawMeta("POD", "GREEN", 2, 1, "avaraikai avaraikkai", true, 250L),
        38 to RawMeta("POD", "GREEN", 2, 1, "pattai avarai flat", true, 250L),
        39 to RawMeta("POD", "GREEN", 3, 1, "karamani thattapayaru long beans", true, 250L),
        40 to RawMeta("POD", "WHITE", 1, 2, "double beans", true, 250L),
        41 to RawMeta("POD", "WHITE", 1, 2, "butter beans", true, 250L),
        42 to RawMeta("POD", "GREEN", 1, 1, "pachai pattani matar", true, 250L),
        43 to RawMeta("POD", "GREEN", 1, 1, "mochai mochaikottai", true, 250L),
        44 to RawMeta("LONG", "GREEN", 2, 2, "vazhaikai vazhaikkai plantain", false, 2000L),
        45 to RawMeta("OVAL", "PURPLE", 3, 2, "vazhaipoo banana flower", true, 1000L),
        46 to RawMeta("LONG", "WHITE", 3, 2, "vazhaithandu banana stem", true, 1000L),
        47 to RawMeta("ROUND", "GREEN", 1, 1, "sundakkai pachai", true, 100L),
        48 to RawMeta("ROUND", "GREEN", 1, 1, "manathakkali kai", true, 100L),
        49 to RawMeta("OVAL", "GREEN", 3, 3, "palapinchu ilampala raw jackfruit", false, 500L),
        50 to RawMeta("ROUND", "GREEN", 3, 3, "seemaipala breadfruit", false, 1000L),
        51 to RawMeta("POD", "YELLOW", 2, 2, "solam makka cholam sweet corn", true, 2000L),
        52 to RawMeta("POD", "YELLOW", 1, 1, "baby corn", true, 1000L),
        53 to RawMeta("ROUND", "WHITE", 1, 1, "kalan kaalan mushroom", true, 1000L),
        54 to RawMeta("LEAFY", "WHITE", 1, 1, "sippi kalan oyster", true, 1000L),
        55 to RawMeta("ROOT", "BROWN", 3, 3, "senai senaikizhangu karunai yam", false, 500L),
        56 to RawMeta("ROOT", "BROWN", 2, 2, "seppankizhangu arbi taro", false, 250L),
        57 to RawMeta("ROOT", "RED", 2, 2, "sakkaravalli sakkaraivalli sweet potato", false, 500L),
        58 to RawMeta("ROOT", "BROWN", 3, 3, "maravalli kuchikizhangu tapioca", false, 500L),
        59 to RawMeta("ROOT", "BROWN", 1, 2, "sirukizhangu koorkankizhangu", false, 250L),
        60 to RawMeta("ROOT", "WHITE", 2, 2, "koova koovaikizhangu arrowroot", false, 250L),
        61 to RawMeta("POD", "GREEN", 1, 1, "pachai milagai milakai chilli", true, 50L),
        62 to RawMeta("POD", "GREEN", 2, 1, "bajji milagai milakai", true, 100L),
        63 to RawMeta("POD", "GREEN", 1, 1, "kanthari milagai birds eye", true, 50L),
        64 to RawMeta("ROUND", "GREEN", 2, 2, "kudaimilagai shimla mirch capsicum", true, 250L),
        65 to RawMeta("ROUND", "RED", 2, 2, "kudaimilagai red yellow bell pepper", true, 250L),
        66 to RawMeta("ROOT", "BROWN", 1, 2, "inji adrak ginger", false, 50L),
        67 to RawMeta("ROOT", "YELLOW", 1, 2, "maainji mango ginger", false, 100L),
        68 to RawMeta("ROOT", "WHITE", 1, 1, "poondu vellaipoondu lahsun", false, 100L),
        69 to RawMeta("ROOT", "WHITE", 2, 1, "malai poondu hill garlic", false, 100L),
        70 to RawMeta("ROOT", "YELLOW", 1, 1, "pachai manjal haldi turmeric", false, 100L),
        71 to RawMeta("ROUND", "YELLOW", 1, 1, "elumichai nimbu lemon", false, 3000L),
        72 to RawMeta("ROUND", "YELLOW", 2, 2, "narthangai citron", false, 1000L),
        73 to RawMeta("ROUND", "BROWN", 3, 3, "thengai thengaai nariyal coconut", false, 1000L),
        74 to RawMeta("LEAFY", "GREEN", 2, 1, "vengayathal spring onion", true, 1000L),
        75 to RawMeta("POD", "BROWN", 1, 2, "nilakadalai verkadalai groundnut", false, 250L),
        76 to RawMeta("POD", "GREEN", 2, 1, "puliyankai puli kai tamarind", false, 250L),
        77 to RawMeta("LEAFY", "GREEN", 1, 1, "kothamalli malli thazhai dhania", true, 1000L),
        78 to RawMeta("LEAFY", "GREEN", 1, 1, "pudina puthina mint", true, 1000L),
        79 to RawMeta("LEAFY", "GREEN", 1, 1, "karuveppilai kariveppilai curry", true, 1000L),
        80 to RawMeta("LEAFY", "GREEN", 2, 1, "murungai keerai drumstick leaves", true, 1000L),
        81 to RawMeta("LEAFY", "GREEN", 2, 1, "arai araikeerai", true, 1000L),
        82 to RawMeta("LEAFY", "GREEN", 2, 1, "siru sirukeerai", true, 1000L),
        83 to RawMeta("LEAFY", "GREEN", 2, 1, "mulai mulaikeerai", true, 1000L),
        84 to RawMeta("LEAFY", "RED", 2, 1, "thandu thandukeerai", true, 1000L),
        85 to RawMeta("LEAFY", "GREEN", 2, 1, "palak palakkeerai spinach", true, 1000L),
        86 to RawMeta("LEAFY", "GREEN", 2, 1, "pasalai pasalaikeerai", true, 1000L),
        87 to RawMeta("LEAFY", "GREEN", 2, 1, "manathakkali keerai", true, 1000L),
        88 to RawMeta("LEAFY", "GREEN", 2, 1, "ponnanganni keerai", true, 1000L),
        89 to RawMeta("LEAFY", "RED", 2, 1, "sivappu ponnanganni red", true, 1000L),
        90 to RawMeta("LEAFY", "GREEN", 2, 1, "agathi agathikeerai", true, 1000L),
        91 to RawMeta("LEAFY", "GREEN", 2, 1, "pulicha gongura keerai", true, 1000L),
        92 to RawMeta("LEAFY", "GREEN", 2, 1, "paruppu paruppukeerai", true, 1000L),
        93 to RawMeta("LEAFY", "GREEN", 1, 1, "vendhaya methi keerai", true, 1000L),
        94 to RawMeta("LEAFY", "GREEN", 2, 1, "mudakathan keerai", true, 1000L),
        95 to RawMeta("LEAFY", "GREEN", 1, 1, "vallarai brahmi keerai", true, 1000L),
        96 to RawMeta("LEAFY", "GREEN", 2, 1, "thoothuvalai keerai", true, 1000L),
        97 to RawMeta("LEAFY", "GREEN", 2, 1, "pirandai perandai", true, 1000L),
        98 to RawMeta("LEAFY", "GREEN", 2, 1, "karisalankanni bhringraj keerai", true, 1000L),
        99 to RawMeta("LEAFY", "GREEN", 2, 1, "kuppaimeni keerai", true, 1000L),
        100 to RawMeta("LEAFY", "GREEN", 2, 1, "saranai keerai", true, 1000L),
        101 to RawMeta("LEAFY", "GREEN", 2, 1, "thuthi keerai", true, 1000L),
        102 to RawMeta("LEAFY", "GREEN", 2, 1, "pannai keerai", true, 1000L),
        103 to RawMeta("LEAFY", "GREEN", 2, 1, "mullangi keerai radish", true, 1000L),
        104 to RawMeta("LEAFY", "GREEN", 1, 1, "vetrilai vethalai betel paan", true, 1000L),
        105 to RawMeta("LEAFY", "GREEN", 3, 1, "vazhai ilai sapattu leaf", true, 2000L),
        106 to RawMeta("BUNCH", "YELLOW", 2, 2, "vazhaipazham poovan banana", true, 500L),
        107 to RawMeta("BUNCH", "YELLOW", 2, 2, "vazhaipazham rasthali banana", true, 500L),
        108 to RawMeta("BUNCH", "YELLOW", 1, 2, "yelakki elakki vazhaipazham", true, 500L),
        109 to RawMeta("BUNCH", "RED", 2, 2, "sevvazhai red banana", true, 500L),
        110 to RawMeta("BUNCH", "YELLOW", 3, 2, "nendran nendhiran vazhaipazham", true, 500L),
        111 to RawMeta("BUNCH", "GREEN", 2, 2, "pachai robusta vazhaipazham", true, 500L),
        112 to RawMeta("BUNCH", "YELLOW", 2, 2, "karpooravalli vazhaipazham", true, 500L),
        113 to RawMeta("BUNCH", "YELLOW", 3, 2, "monthan vazhaipazham", true, 500L),
        114 to RawMeta("BUNCH", "YELLOW", 2, 2, "malai vazhai hill banana", true, 500L),
        115 to RawMeta("ROUND", "RED", 2, 2, "apple shimla kashmir", false, 500L),
        116 to RawMeta("ROUND", "GREEN", 2, 2, "pachai apple green", false, 500L),
        117 to RawMeta("ROUND", "RED", 2, 2, "mathulai madhulai pomegranate anar", false, 500L),
        118 to RawMeta("ROUND", "ORANGE", 2, 2, "kamala orange nagpur", false, 500L),
        119 to RawMeta("ROUND", "GREEN", 2, 2, "sathukudi mosambi sweet lime", false, 500L),
        120 to RawMeta("ROUND", "GREEN", 2, 2, "koyya koyyapazham guava", true, 500L),
        121 to RawMeta("ROUND", "RED", 2, 2, "sivappu koyya pink guava", true, 500L),
        122 to RawMeta("OVAL", "ORANGE", 3, 3, "pappali papaya", true, 1000L),
        123 to RawMeta("OVAL", "BROWN", 1, 2, "sapota chikoo", true, 500L),
        124 to RawMeta("OVAL", "YELLOW", 3, 3, "annasi annachi pineapple", false, 1000L),
        125 to RawMeta("OVAL", "GREEN", 3, 3, "tharpoosani dharpoosani watermelon", false, 1000L),
        126 to RawMeta("ROUND", "YELLOW", 3, 3, "kirni mulampazham muskmelon", true, 1000L),
        127 to RawMeta("BUNCH", "PURPLE", 1, 2, "karuppu drakshai black grapes", true, 500L),
        128 to RawMeta("BUNCH", "GREEN", 1, 2, "pachai drakshai green grapes", true, 500L),
        129 to RawMeta("ROUND", "GREEN", 2, 2, "seethapazham custard apple", true, 500L),
        130 to RawMeta("ROUND", "BROWN", 2, 2, "ramaseetha ramaphalam", true, 500L),
        131 to RawMeta("OVAL", "YELLOW", 2, 2, "mampazham maambazham malgova salem", true, 1000L),
        132 to RawMeta("OVAL", "YELLOW", 3, 2, "mampazham imam pasand himayat", true, 1000L),
        133 to RawMeta("OVAL", "YELLOW", 3, 2, "mampazham banganapalli", true, 1000L),
        134 to RawMeta("OVAL", "YELLOW", 2, 2, "mampazham bangalora salem", true, 1000L),
        135 to RawMeta("OVAL", "RED", 2, 2, "mampazham senthura", true, 1000L),
        136 to RawMeta("OVAL", "ORANGE", 2, 2, "mampazham alphonso gundu", true, 1000L),
        137 to RawMeta("OVAL", "YELLOW", 2, 2, "mampazham neelam", true, 1000L),
        138 to RawMeta("OVAL", "GREEN", 2, 2, "mampazham kilimooku totapuri", true, 1000L),
        139 to RawMeta("OVAL", "GREEN", 2, 2, "pachai mangai raw mango", false, 500L),
        140 to RawMeta("OVAL", "YELLOW", 2, 2, "palapazham sulai jackfruit", true, 500L),
        141 to RawMeta("ROUND", "GREEN", 3, 3, "elaneer ilaneer tender coconut", false, 1000L),
        142 to RawMeta("ROUND", "WHITE", 1, 2, "nungu ice apple palm", true, 3000L),
        143 to RawMeta("ROUND", "PURPLE", 3, 3, "panampazham palmyra", true, 1000L),
        144 to RawMeta("ROUND", "GREEN", 1, 1, "nellikai nellikkai amla", false, 250L),
        145 to RawMeta("ROUND", "YELLOW", 1, 1, "arai nellikai star gooseberry", true, 250L),
        146 to RawMeta("OVAL", "PURPLE", 1, 1, "naaval naval jamun", true, 250L),
        147 to RawMeta("ROUND", "RED", 1, 1, "ilanthai jujube ber", true, 250L),
        148 to RawMeta("ROUND", "BROWN", 2, 2, "vilampazham wood apple", false, 1000L),
        149 to RawMeta("OVAL", "PURPLE", 1, 1, "athipazham fig anjeer", true, 250L),
        150 to RawMeta("OVAL", "RED", 2, 2, "dragon fruit", true, 1000L),
        151 to RawMeta("OVAL", "BROWN", 1, 1, "kiwi", true, 2000L),
        152 to RawMeta("OVAL", "GREEN", 2, 2, "venneipazham avocado butter fruit", true, 1000L),
        153 to RawMeta("OVAL", "GREEN", 2, 2, "berikkai pear", false, 500L),
        154 to RawMeta("ROUND", "RED", 1, 1, "plum alpagoda", true, 250L),
        155 to RawMeta("OVAL", "RED", 1, 1, "strawberry", true, 1000L),
        156 to RawMeta("BUNCH", "BROWN", 1, 2, "perichampazham dates khajoor", false, 1000L),
        157 to RawMeta("OVAL", "YELLOW", 2, 1, "thamaratham star fruit", true, 250L),
        158 to RawMeta("OVAL", "GREEN", 3, 3, "mullu seetha soursop", true, 500L),
        159 to RawMeta("POD", "GREEN", 1, 1, "kodukkapuli sweet tamarind", true, 250L),
        160 to RawMeta("BUNCH", "GREEN", 3, 3, "karumbu sugarcane", false, 1000L)
    )

    fun metaFor(productId: Int, defaultUnit: String, categoryCode: String = ""): ProductMetaV3 {
        val raw = BY_ID[productId]
        val stepMode = resolveStepMode(productId, defaultUnit, categoryCode)
        return if (raw != null) {
            ProductMetaV3(
                shapeCode = raw.shape,
                colorCode = raw.color,
                sizeRank = raw.size,
                weightRank = raw.weight,
                searchKeywords = raw.kw,
                isPerishable = raw.perish,
                defBundleMilli = raw.bundle,
                unitStepMode = stepMode
            )
        } else {
            ProductMetaV3(
                shapeCode = "ROUND",
                colorCode = "GREEN",
                sizeRank = 2,
                weightRank = 2,
                searchKeywords = "",
                isPerishable = false,
                defBundleMilli = when {
                    stepMode == STEP_FINE_GRAMS -> 50L
                    defaultUnit == "kg" -> 250L
                    defaultUnit == "L" -> 500L
                    else -> 1000L
                },
                unitStepMode = stepMode
            )
        }
    }
}
