package com.mecheri636.offline

import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.data.db.MasterCatalogSeeder
import com.mecheri636.offline.data.db.MultiShopStarterCatalog
import com.mecheri636.offline.domain.LocalVoiceAliasStore
import com.mecheri636.offline.domain.OfflineVoicePosParser
import com.mecheri636.offline.domain.SttProductEntry
import com.mecheri636.offline.domain.TamilPhoneticNormalizer
import com.mecheri636.offline.domain.TamilTanglishCorpusLoader
import com.mecheri636.offline.domain.VoiceConfidenceTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Phase8VoicePhoneticParserTest {

    private fun resolveAsset(name: String): File {
        val candidates = listOf(File("src/main/assets/$name"), File("app/src/main/assets/$name"))
        return candidates.firstOrNull { it.exists() }
            ?: throw AssertionError("Asset not found: $name")
    }

    private fun loadFullCatalogAndCorpus(): Pair<List<CatalogDisplayItem>, List<SttProductEntry>> {
        val corpus = TamilTanglishCorpusLoader.loadFromFile(resolveAsset(TamilTanglishCorpusLoader.ASSET_NAME))
        val starter1 = MasterCatalogSeeder.allFixedProducts().associateBy { it.productId }
        val starter2 = MultiShopStarterCatalog.allProducts().associateBy { it.productId }

        val catalog = corpus.map { e ->
            val p1 = starter1[e.productId]
            val p2 = starter2[e.productId]
            val cat = p1?.categoryCode ?: p2?.categoryCode ?: if (e.isNonEdible) "POOJA" else "GROC"
            val unit = p1?.defaultUnit ?: p2?.defaultUnit ?: when {
                e.primaryEn.contains("Oil", true) || e.primaryEn.contains("Milk", true) -> "L"
                else -> "kg"
            }
            val priceP = when (unit) {
                "kg" -> 20000L // ₹200/kg
                "L" -> 20000L  // ₹200/L
                else -> 2000L  // ₹20/pc
            }
            CatalogDisplayItem(
                productId = e.productId,
                categoryCode = cat,
                categoryEn = cat,
                categoryTa = cat,
                nameEn = e.primaryEn,
                nameTa = e.primaryTa,
                unit = unit,
                iconResName = "ic_shop_001",
                isEnabledInShop = true,
                pricePaise = priceP,
                costPricePaise = 0L,
                qualityGrade = "A",
                stockStatus = 1,
                stockQtyMilli = 10_000L,
                orderCount = 0,
                updatedAt = 0L,
                searchKeywords = p1?.searchKeywords ?: p2?.searchKeywords.orEmpty()
            )
        }
        return catalog to corpus
    }

    @Test
    fun articulatorySkeleton_collapsesUneducatedTamilAndTanglishPronunciations() {
        // ழ / ள / ல / ய collapse: வாழைப்பழம் == வாலப்பழம் == வாயப்பயம்
        val skBanana1 = TamilPhoneticNormalizer.toSkeleton("வாழைப்பழம்")
        val skBanana2 = TamilPhoneticNormalizer.toSkeleton("வாலப்பழம்")
        val skBanana3 = TamilPhoneticNormalizer.toSkeleton("வாயப்பயம்")
        assertEquals(skBanana1, skBanana2)
        assertEquals(skBanana1, skBanana3)

        // ண / ன collapse: எண்ணெ == என்னெ
        assertEquals(
            TamilPhoneticNormalizer.toSkeleton("எண்ணெ"),
            TamilPhoneticNormalizer.toSkeleton("என்னெ")
        )

        // Tamil script == Tanglish: தக்காளி == தக்காலி == thakkali == takali
        val skTom = TamilPhoneticNormalizer.toSkeleton("தக்காளி")
        assertEquals(skTom, TamilPhoneticNormalizer.toSkeleton("தக்காலி"))
        assertEquals(skTom, TamilPhoneticNormalizer.toSkeleton("thakkali"))
        assertEquals(skTom, TamilPhoneticNormalizer.toSkeleton("takali"))

        // மஞ்சள் == manjal
        assertEquals(
            TamilPhoneticNormalizer.toSkeleton("மஞ்சள்"),
            TamilPhoneticNormalizer.toSkeleton("manjal")
        )
    }

    @Test
    fun allFourWordOrders_compoundNumbers_andLiquids_parseAccurately() {
        val (catalog, corpus) = loadFullCatalogAndCorpus()

        // Order 1: [Product + Qty]
        val r1 = OfflineVoicePosParser.parse("மஞ்சள் தூள் அம்பது கிராம் கொடுங்க", catalog, corpus)
        assertEquals(1, r1.lines.size)
        assertEquals(220, r1.lines[0].productId)
        assertEquals(50L, r1.lines[0].qtyMilli)
        assertEquals(1000L, r1.lines[0].estimatedPaise) // 50g @ ₹200/kg = ₹10

        // Order 2: [Qty + Product] (liquid)
        val r2 = OfflineVoicePosParser.parse("அரை லிட்டரு கடலெண்ணெ", catalog, corpus)
        assertEquals(1, r2.lines.size)
        assertTrue(catalog.first { it.productId == r2.lines[0].productId }.nameEn.contains("Groundnut", true))
        assertEquals(500L, r2.lines[0].qtyMilli)

        // Order 3: [Product + Selling ₹]
        val r3 = OfflineVoicePosParser.parse("மிளகாய் தூள் பத்து ரூபா", catalog, corpus)
        assertEquals(1, r3.lines.size)
        assertTrue(catalog.first { it.productId == r3.lines[0].productId }.nameEn.contains("Chilli", true))
        assertEquals(1000L, r3.lines[0].overridePaise)
        assertEquals(50L, r3.lines[0].qtyMilli) // ₹10 @ ₹200/kg = 50g

        // Order 4: [Selling ₹ + Product] with compound number (20 + 5 = 25)
        val r4 = OfflineVoicePosParser.parse("இருவது அஞ்சு ரூவா நல்லெண்ணெ", catalog, corpus)
        assertEquals(1, r4.lines.size)
        assertTrue(catalog.first { it.productId == r4.lines[0].productId }.nameEn.contains("Gingelly", true))
        assertEquals(2500L, r4.lines[0].overridePaise)
        assertEquals(125L, r4.lines[0].qtyMilli) // ₹25 @ ₹200/L = 125ml

        // Compound weight: 2 kg 500 g -> 2500 milli
        val r5 = OfflineVoicePosParser.parse("ரெண்டு கிலோ அஞ்நூறு கிராம் தக்காளி", catalog, corpus)
        assertEquals(1, r5.lines.size)
        assertEquals(2500L, r5.lines[0].qtyMilli)
    }

    @Test
    fun hundredPlusRealDialectTanglishAndMispronouncedPhrases_across834Catalog() {
        val (catalog, corpus) = loadFullCatalogAndCorpus()
        val byId = catalog.associateBy { it.productId }

        val cases: List<Pair<String, String>> = listOf(
            // Spices & Powders (20 phrases)
            "மஞ்சள் தூள் 50g" to "turmeric",
            "மஞ்ச பொடி 10 ரூபா" to "turmeric",
            "மஞ்சத்தூள் 100 கிராம்" to "turmeric",
            "manjal podi 50g" to "turmeric",
            "manja thool 20 rooba" to "turmeric",
            "tarmarik powder 100g" to "turmeric",
            "மிளகாய் தூள் 50g" to "chilli",
            "மொளகா பொடி 20 ரூபா" to "chilli",
            "மெளகா தூள் 100 கிராம்" to "chilli",
            "molaga podi 50g" to "chilli",
            "silli pavudar 20 roova" to "chilli",
            "மல்லி தூள் 100g" to "coriander",
            "கொத்தமல்லி தூள் 50 கிராம்" to "coriander",
            "malli podi 20 rs" to "coriander",
            "koriyandar powder 50g" to "coriander",
            "மிளகு 50g" to "pepper",
            "மெளகு 10 ரூபா" to "pepper",
            "சீரகம் 50g" to "cumin",
            "ஜீரகம் 20 ரூபா" to "cumin",
            "வெந்தயம் 100g" to "fenugreek",

            // Oils & Ghee (12 phrases)
            "நல்லெண்ணெய் அரை லிட்டர்" to "gingelly",
            "நல்லெண்ணெ 250ml" to "gingelly",
            "nallenne 50 rooba" to "gingelly",
            "கடலை எண்ணெய் 1 லிட்டர்" to "groundnut",
            "கடலெண்ணெ 500ml" to "groundnut",
            "kadalenne 1 litre" to "groundnut",
            "தேங்காய் எண்ணெய் 200ml" to "coconut",
            "thengai ennai 100ml" to "coconut",
            "சூரியகாந்தி எண்ணெய் 1L" to "sunflower",
            "sunflavar oil 500ml" to "sunflower",
            "நெய் 100ml" to "ghee",
            "neyyi 50 roova" to "ghee",

            // Rice, Dal, Sugar, Jaggery, Salt, Flour (18 phrases)
            "பொன்னி அரிசி 5 கிலோ" to "ponni",
            "ponni arisi 2kg" to "ponni",
            "இட்லி அரிசி 1 கிலோ" to "idli",
            "துவரம் பருப்பு 500g" to "toor",
            "தோரம் பருப்பு அரை கிலோ" to "toor",
            "thooram paruppu 250g" to "toor",
            "உளுத்தம் பருப்பு 500g" to "urad",
            "ulundhu 1kg" to "urad",
            "பாசிப்பருப்பு 250g" to "moong",
            "கடலைப்பருப்பு 500g" to "chana",
            "சர்க்கரை 1 கிலோ" to "sugar",
            "சக்கர அரை கிலோ" to "sugar",
            "சீனி 1 கிலோ" to "sugar",
            "seeni 500g" to "sugar",
            "வெல்லம் 500g" to "jaggery",
            "மண்ட வெல்லம் 1 கிலோ" to "jaggery",
            "கல்லுப்பு 1 கிலோ" to "salt",
            "கோதுமை மாவு 1 கிலோ" to "wheat",

            // Vegetables, Tubers, Greens & Fruits (32 phrases)
            "தக்காளி 1 கிலோ" to "tomato",
            "தக்காலி அரை கிலோ" to "tomato",
            "thakkali 500g" to "tomato",
            "takali 20 rooba" to "tomato",
            "வெங்காயம் 1 கிலோ" to "onion",
            "வெங்காயோ 2 கிலோ" to "onion",
            "vengayam 1kg" to "onion",
            "சின்ன வெங்காயம் 500g" to "onion",
            "சாம்பார் வெங்காயம் கால் கிலோ" to "onion",
            "உருளைக்கிழங்கு 1 கிலோ" to "potato",
            "உருள அரை கிலோ" to "potato",
            "urulai 500g" to "potato",
            "பூண்டு 250g" to "garlic",
            "பூடு கால் கிலோ" to "garlic",
            "poodu 20 rs" to "garlic",
            "இஞ்சி 100g" to "ginger",
            "inji 10 rooba" to "ginger",
            "வெண்டைக்காய் 500g" to "ladies finger",
            "வெண்டக்கா அரை கிலோ" to "ladies finger",
            "கத்திரிக்காய் 500g" to "brinjal",
            "kathiri 250g" to "brinjal",
            "முருங்கைக்காய் 5" to "drumstick",
            "கறிவேப்பிலை 5 ரூபா" to "curry",
            "கருவப்ல 1 கட்டு" to "curry",
            "பச்சை மிளகாய் 100g" to "chilli",
            "பச்ச மொளகா 10 ரூபா" to "chilli",
            "முட்டைகோஸ் 1" to "cabbage",
            "கேரட் 500g" to "carrot",
            "பீன்ஸ் 250g" to "beans",
            "வாழைப்பழம் 1 டஜன்" to "banana",
            "வாயப்பயம் 6" to "banana",
            "வாலப்பழம் 10" to "banana",

            // Dairy, Eggs, Tea, Coffee, Bakery, Meat, Fish, Home & Pooja (22 phrases)
            "எலுமிச்சை 5" to "lemon",
            "தேங்காய் 2" to "coconut",
            "பால் 500ml" to "milk",
            "பாலு அரை லிட்டர்" to "milk",
            "தயிர் 500ml" to "curd",
            "முட்டை 6" to "egg",
            "முட்ட 10" to "egg",
            "mutta 12" to "egg",
            "டீத்தூள் 100g" to "tea",
            "காபித்தூள் 100g" to "coffee",
            "பிஸ்கட் 2" to "biscuit",
            "biskat 1" to "biscuit",
            "பிரெட் 1" to "bread",
            "கோழி 1 கிலோ" to "chicken",
            "சிக்கன் அரை கிலோ" to "chicken",
            "மட்டன் 500g" to "mutton",
            "மீன் 1 கிலோ" to "fish",
            "கருவாடு 250g" to "dry",
            "சோப்பு 2" to "soap",
            "soppu 1" to "soap",
            "ஷாம்பு 5" to "shampoo",
            "தீப்பெட்டி 1" to "matchbox"
        )

        assertTrue("Suite must test >= 100 phrases (got ${cases.size})", cases.size >= 100)
        var passed = 0
        val failures = ArrayList<String>()
        for ((spoken, expectedEnSub) in cases) {
            val res = OfflineVoicePosParser.parse(spoken, catalog, corpus)
            val topLine = res.lines.firstOrNull()
            val matchedName = topLine?.let { byId[it.productId]?.nameEn }.orEmpty()
            if (topLine != null && matchedName.contains(expectedEnSub, ignoreCase = true)) {
                passed++
            } else {
                val topCand = res.suggestions.firstOrNull()?.topCandidates?.firstOrNull()
                failures.add("'$spoken' -> expected '$expectedEnSub', got line=$matchedName (topCand=${topCand?.nameEn}:${topCand?.score})")
            }
        }
        assertTrue(
            "Passed $passed/${cases.size}. Failures:\n${failures.take(10).joinToString("\n")}",
            passed >= (cases.size * 95) / 100
        )
    }

    @Test
    fun nonEdibleSafetyGuard_separatesCookingFromPoojaAndLampOil() {
        val (catalog, corpus) = loadFullCatalogAndCorpus()
        val byId = catalog.associateBy { it.productId }

        // Ambiguous "மஞ்சள் 50g" MUST pick edible cooking turmeric, NEVER Pooja turmeric!
        val rCook = OfflineVoicePosParser.parse("மஞ்சள் 50g", catalog, corpus)
        assertEquals(1, rCook.lines.size)
        assertFalse("Ambiguous manjal must NOT auto-pick non-edible Pooja turmeric", rCook.lines[0].isNonEdible)
        assertTrue(byId.getValue(rCook.lines[0].productId).nameEn.contains("Turmeric", true))

        // Explicit "பூஜை மஞ்சள் 50g" or "விளக்கு எண்ணெய் 1L" MUST pick the non-edible item safely
        val rLamp = OfflineVoicePosParser.parse("விளக்கு எண்ணெய் 1 லிட்டர்", catalog, corpus)
        assertEquals(1, rLamp.lines.size)
        assertTrue("Explicit lamp oil must be marked isNonEdible=true", rLamp.lines[0].isNonEdible)
        assertTrue(byId.getValue(rLamp.lines[0].productId).nameEn.contains("Lamp", true))
    }

    @Test
    fun confidenceTiers_andPersonalOneTapVoiceAliasLearning_workEndToEnd() {
        val (catalog, corpus) = loadFullCatalogAndCorpus()

        // 1. Medium-confidence typo ("tomatx 1kg") -> does NOT blindly auto-add; offers Top-3 picture suggestions!
        val rMed = OfflineVoicePosParser.parse("tomatx 1kg", catalog, corpus)
        assertTrue("Uncertain typo must not blindly auto-add", rMed.lines.isEmpty())
        assertEquals(1, rMed.suggestions.size)
        assertEquals(VoiceConfidenceTier.MEDIUM, rMed.suggestions[0].confidenceTier)
        assertTrue(rMed.suggestions[0].topCandidates.isNotEmpty())
        assertTrue(rMed.suggestions[0].topCandidates.first().nameEn.contains("Tomato", true))

        // 2. Low-confidence gibberish -> LOW retry
        val rLow = OfflineVoicePosParser.parse("zzzzxq 1kg", catalog, corpus)
        assertTrue(rLow.lines.isEmpty())
        assertEquals(VoiceConfidenceTier.LOW, rLow.suggestions.first().confidenceTier)

        // 3. Personal 1-tap voice memory: speaker says custom local phrase "பாட்டி பொடி 50g"
        val rBefore = OfflineVoicePosParser.parse("பாட்டி பொடி 50g", catalog, corpus)
        assertTrue("Unknown personal nickname shouldn't falsely match #220 before learning", rBefore.lines.none { it.productId == 220 })

        // User taps Turmeric Powder (#220) once -> saved locally!
        val learnedMap = LocalVoiceAliasStore.learnInMap(emptyMap(), "பாட்டி பொடி", 220)
        val roundTripped = LocalVoiceAliasStore.parseSerialized(LocalVoiceAliasStore.serialize(learnedMap))
        val rAfter = OfflineVoicePosParser.parse("பாட்டி பொடி 50g", catalog, corpus, roundTripped)
        assertEquals(1, rAfter.lines.size)
        assertEquals(220, rAfter.lines[0].productId)
        assertEquals(50L, rAfter.lines[0].qtyMilli)
        assertTrue(rAfter.lines[0].matchedViaPersonalMemory)
    }

    @Test
    fun backwardCompatibility_twoArgParseAndPluShortcutsStillPass() {
        val (catalog, _) = loadFullCatalogAndCorpus()

        // 2-argument legacy call (used by SellerSpeedPosScreen)
        val r2Arg = OfflineVoicePosParser.parse("thakkali arai kilo, vengayam 1kg", catalog)
        assertEquals(2, r2Arg.lines.size)
        assertEquals(500L, r2Arg.lines[0].qtyMilli)
        assertEquals(1000L, r2Arg.lines[1].qtyMilli)

        // PLU shortcut #220@20 (₹20 of Turmeric #220 @ ₹200/kg -> 100g)
        val rPlu = OfflineVoicePosParser.parse("#220@20", catalog)
        assertEquals(1, rPlu.lines.size)
        assertEquals(220, rPlu.lines[0].productId)
        assertEquals(2000L, rPlu.lines[0].overridePaise)
        assertEquals(100L, rPlu.lines[0].qtyMilli)
    }
}
