package com.mecheri636.offline.domain

/**
 * Pure-JVM Master Tamil & Tanglish Shop Speech Lexicon:
 * - Covers all 5 Tamil Nadu dialects (Kongu/Salem, Madurai, Chennai, Nellai, Delta),
 *   colloquial spoken numbers (1..1000), rural fractions, units (kg/g/L/ml/pc/bn/dozen/tray),
 *   and pure Selling ₹ keywords (zero MRP/brand words).
 */
object TamilDialectLexicon {

    val TAMIL_DIGITS: Map<Char, Char> = mapOf(
        '௦' to '0', '௧' to '1', '௨' to '2', '௩' to '3', '௪' to '4',
        '௫' to '5', '௬' to '6', '௭' to '7', '௮' to '8', '௯' to '9'
    )

    val SPOKEN_FRACTIONS: Map<String, Double> = mapOf(
        // Quarter (0.25)
        "kaal" to 0.25, "kal" to 0.25, "kaa" to 0.25, "quarter" to 0.25, "qtr" to 0.25,
        "கால்" to 0.25, "கா" to 0.25, "காலு" to 0.25,
        // Half (0.5)
        "arai" to 0.5, "ara" to 0.5, "half" to 0.5, "haaf" to 0.5,
        "அரை" to 0.5, "அர" to 0.5,
        // Three-quarter (0.75)
        "mukkaal" to 0.75, "mukkal" to 0.75, "mukka" to 0.75, "three quarter" to 0.75,
        "முக்கால்" to 0.75, "முக்கா" to 0.75,
        // 1.25 / 1.5 / 2.5 / 3.5
        "onnekkaal" to 1.25, "ஒன்னேகால்" to 1.25, "ஒன்றேகால்" to 1.25,
        "onnarai" to 1.5, "onnara" to 1.5, "ondrarai" to 1.5, "ஒன்னரை" to 1.5, "ஒன்னர" to 1.5, "ஒன்றரை" to 1.5,
        "rendarai" to 2.5, "rendara" to 2.5, "ரெண்டரை" to 2.5, "ரெண்டர" to 2.5, "இரண்டரை" to 2.5,
        "moonarai" to 3.5, "மூனரை" to 3.5, "மூன்றரை" to 3.5
    )

    val SPOKEN_NUMBERS: Map<String, Double> = mapOf(
        "oru" to 1.0, "onnu" to 1.0, "ondru" to 1.0, "one" to 1.0, "ஒரு" to 1.0, "ஒன்னு" to 1.0, "ஒன்று" to 1.0,
        "rendu" to 2.0, "irandu" to 2.0, "two" to 2.0, "ரெண்டு" to 2.0, "இரண்டு" to 2.0,
        "moonu" to 3.0, "moondru" to 3.0, "three" to 3.0, "மூணு" to 3.0, "மூனு" to 3.0, "மூன்று" to 3.0,
        "naalu" to 4.0, "nalu" to 4.0, "naangu" to 4.0, "four" to 4.0, "நாலு" to 4.0, "நான்கு" to 4.0,
        "anju" to 5.0, "aindhu" to 5.0, "five" to 5.0, "அஞ்சு" to 5.0, "அஞ்சி" to 5.0, "ஐந்து" to 5.0,
        "aaru" to 6.0, "aru" to 6.0, "six" to 6.0, "ஆறு" to 6.0,
        "ezhu" to 7.0, "elu" to 7.0, "yezhu" to 7.0, "seven" to 7.0, "ஏழு" to 7.0, "ஏலு" to 7.0,
        "ettu" to 8.0, "eight" to 8.0, "எட்டு" to 8.0,
        "onbadhu" to 9.0, "ombadhu" to 9.0, "nine" to 9.0, "ஒன்பது" to 9.0, "ஒம்பது" to 9.0,
        "pathu" to 10.0, "paththu" to 10.0, "ten" to 10.0, "பத்து" to 10.0,
        "padhinonnu" to 11.0, "eleven" to 11.0, "பதினொன்னு" to 11.0, "பதினொன்று" to 11.0,
        "pannendu" to 12.0, "panirendu" to 12.0, "twelve" to 12.0, "பன்னெண்டு" to 12.0, "பன்னிரண்டு" to 12.0,
        "padhinanju" to 15.0, "fifteen" to 15.0, "பதினஞ்சு" to 15.0, "பதினைந்து" to 15.0,
        "irupathu" to 20.0, "iruvathu" to 20.0, "iruvadhu" to 20.0, "twenty" to 20.0, "இருபது" to 20.0, "இருவது" to 20.0,
        "iruvathanju" to 25.0, "twentyfive" to 25.0, "இருபத்தைந்து" to 25.0, "இருவத்தஞ்சு" to 25.0,
        "muppathu" to 30.0, "muppadhu" to 30.0, "thirty" to 30.0, "முப்பது" to 30.0,
        "naappathu" to 40.0, "napathu" to 40.0, "forty" to 40.0, "நாற்பது" to 40.0, "நாப்பது" to 40.0,
        "aimbathu" to 50.0, "ambathu" to 50.0, "ambadhu" to 50.0, "fifty" to 50.0, "ஐம்பது" to 50.0, "அம்பது" to 50.0,
        "aruvathu" to 60.0, "arupathu" to 60.0, "sixty" to 60.0, "அறுபது" to 60.0, "அறுவது" to 60.0,
        "ezhuvathu" to 70.0, "eluvathu" to 70.0, "seventy" to 70.0, "எழுபது" to 70.0, "எழுவது" to 70.0,
        "ezhuvathanju" to 75.0, "எழுபத்தைந்து" to 75.0, "எழுவத்தஞ்சு" to 75.0,
        "embathu" to 80.0, "enbathu" to 80.0, "eighty" to 80.0, "எண்பது" to 80.0, "எம்பது" to 80.0,
        "thonnooru" to 90.0, "ninety" to 90.0, "தொண்ணூறு" to 90.0, "தொன்னூறு" to 90.0,
        "nooru" to 100.0, "noor" to 100.0, "hundred" to 100.0, "நூறு" to 100.0,
        "nooranji" to 105.0, "noothambathu" to 150.0, "நூற்றைம்பது" to 150.0, "நூத்தம்பது" to 150.0,
        "irunooru" to 200.0, "இருநூறு" to 200.0,
        "irunoothambathu" to 250.0, "இருநூற்றைம்பது" to 250.0, "இருநூத்தம்பது" to 250.0,
        "munnooru" to 300.0, "முன்னூறு" to 300.0,
        "naanooru" to 400.0, "நானூறு" to 400.0,
        "ainooru" to 500.0, "anjinooru" to 500.0, "ஐநூறு" to 500.0, "அஞ்நூறு" to 500.0,
        "aayiram" to 1000.0, "thousand" to 1000.0, "ஆயிரம்" to 1000.0
    )

    val UNIT_KG: Set<String> = setOf("kg", "kgs", "kilo", "kilos", "kilogram", "கிலோ", "கிலோவுக்கு", "கி")
    val UNIT_G: Set<String> = setOf("g", "gm", "gms", "gram", "grams", "giraam", "graam", "கிராம்", "கிராமு")
    val UNIT_L: Set<String> = setOf("l", "lt", "ltr", "litre", "liter", "litres", "liters", "littar", "litru", "லிட்டர்", "லிட்டரு", "லி")
    val UNIT_ML: Set<String> = setOf("ml", "milli", "millilitre", "milliliter", "மில்லி", "மி.லி")
    val UNIT_PC: Set<String> = setOf("pc", "pcs", "piece", "pieces", "pees", "peesu", "no", "nos", "பீஸ்", "பீசு", "எண்ணிக்கை", "ஒன்னு")
    val UNIT_BN: Set<String> = setOf("bn", "bunch", "bunches", "kattu", "kattai", "கட்டு", "கட்டுகள்")
    val UNIT_DOZ: Set<String> = setOf("dozen", "doz", "dajan", "டஜன்")
    val UNIT_PACK: Set<String> = setOf("pack", "packet", "packets", "pakket", "pakit", "pouch", "sachet", "பாக்கெட்", "பாக்கெட்டு", "பவுச்")
    val UNIT_RS: Set<String> = setOf(
        "rs", "inr", "rupee", "rupees", "rooba", "roobai", "roova", "roovai", "ruva", "ruba", "roobis",
        "ரூபாய்", "ரூபா", "ரூவா", "ரூவாய்க்கு", "ரூபாக்கு", "ரூவாக்கு", "ரூ"
    )

    val LOOSE_HINTS: Set<String> = setOf("loose", "loosu", "udhiri", "uthiri", "உதிரி", "லூஸ்", "லூசு")

    // Conversational Tamil filler words ignored during product matching
    val FILLER_WORDS: Set<String> = setOf(
        "kodunga", "kudunga", "thaanga", "podunga", "venum", "onum", "vendum", "kudu", "tha", "anna", "akka", "please", "give", "want", "for", "of",
        "கொடுங்க", "குடுங்க", "தாங்க", "போடுங்க", "வேணும்", "ஒணும்", "வேண்டும்", "குடு", "தா", "அண்ணா", "அக்கா", "மட்டும்", "கூட"
    )

    fun resolveNumberOrFraction(token: String): Double? {
        val k = token.trim().lowercase()
        return SPOKEN_FRACTIONS[k] ?: SPOKEN_NUMBERS[k]
    }
}
