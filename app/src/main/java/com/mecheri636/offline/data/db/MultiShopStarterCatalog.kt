package com.mecheri636.offline.data.db

object MultiShopStarterCatalog {
    private fun item(
        id: Int,
        catCode: String,
        catEn: String,
        catTa: String,
        nameEn: String,
        nameTa: String,
        unit: String,
        perish: Boolean = false,
        kw: String = ""
    ): MasterProductEntity {
        val m = CatalogMetadataV3.metaFor(id, unit)
        return MasterProductEntity(
            productId = id,
            categoryCode = catCode,
            categoryEn = catEn,
            categoryTa = catTa,
            nameEn = nameEn,
            nameTa = nameTa,
            defaultUnit = unit,
            iconResName = "ic_shop_${catCode.lowercase()}",
            catalogVersion = MasterCatalogSeeder.CURRENT_CATALOG_VERSION,
            shapeCode = m.shapeCode,
            colorCode = m.colorCode,
            sizeRank = m.sizeRank,
            weightRank = m.weightRank,
            searchKeywords = kw.ifBlank { m.searchKeywords },
            isPerishable = perish,
            defBundleMilli = m.defBundleMilli,
            unitStepMode = m.unitStepMode,
            isArchived = false
        )
    }

    fun allProducts(): List<MasterProductEntity> = listOf(
        // GROCERY: Rice, Grains & Flours (201-214)
        item(201, "GROC_RICE", "Rice, Dal & Flour", "அரிசி, பருப்பு & மாவு", "Ponni Boiled Rice", "பொன்னி புழுங்கல் அரிசி", "kg", false, "arisi ponni rice"),
        item(202, "GROC_RICE", "Rice, Dal & Flour", "அரிசி, பருப்பு & மாவு", "Ponni Raw Rice", "பொன்னி பச்சரிசி", "kg", false, "pacharisi raw rice"),
        item(203, "GROC_RICE", "Rice, Dal & Flour", "அரிசி, பருப்பு & மாவு", "Idli Rice", "இட்லி அரிசி", "kg", false, "idli arisi"),
        item(204, "GROC_RICE", "Rice, Dal & Flour", "அரிசி, பருப்பு & மாவு", "Basmati Rice", "பாஸ்மதி அரிசி", "kg", false, "basmati biryani rice"),
        item(205, "GROC_RICE", "Rice, Dal & Flour", "அரிசி, பருப்பு & மாவு", "Toor Dal", "துவரம் பருப்பு", "kg", false, "thuvaram paruppu dal"),
        item(206, "GROC_RICE", "Rice, Dal & Flour", "அரிசி, பருப்பு & மாவு", "Urad Dal (Whole)", "முழு உளுந்து", "kg", false, "ulundhu urad dal"),
        item(207, "GROC_RICE", "Rice, Dal & Flour", "அரிசி, பருப்பு & மாவு", "Moong Dal", "பாசிப் பருப்பு", "kg", false, "pasi paruppu moong"),
        item(208, "GROC_RICE", "Rice, Dal & Flour", "அரிசி, பருப்பு & மாவு", "Chana Dal", "கடலைப் பருப்பு", "kg", false, "kadalai paruppu"),
        item(209, "GROC_RICE", "Rice, Dal & Flour", "அரிசி, பருப்பு & மாவு", "Fried Gram", "பொட்டுக்கடலை", "kg", false, "pottukadalai"),
        item(210, "GROC_RICE", "Rice, Dal & Flour", "அரிசி, பருப்பு & மாவு", "Wheat Flour (Atta)", "கோதுமை மாவு", "kg", false, "gothumai maavu atta"),
        item(211, "GROC_RICE", "Rice, Dal & Flour", "அரிசி, பருப்பு & மாவு", "Rava (Sooji)", "ரவை", "kg", false, "ravai sooji"),
        item(212, "GROC_RICE", "Rice, Dal & Flour", "அரிசி, பருப்பு & மாவு", "Maida", "மைதா", "kg", false, "maida flour"),
        item(213, "GROC_RICE", "Rice, Dal & Flour", "அரிசி, பருப்பு & மாவு", "Jaggery (Vellam)", "வெல்லம்", "kg", false, "vellam jaggery"),
        item(214, "GROC_RICE", "Rice, Dal & Flour", "அரிசி, பருப்பு & மாவு", "Sugar", "சர்க்கரை", "kg", false, "sakkarai sugar"),

        // GROCERY: Spices & Masala (215-226)
        item(215, "GROC_SPICE", "Spices & Masala", "மசாலா & உப்பு", "Crystal Salt", "கல் உப்பு", "kg", false, "kal uppu salt"),
        item(216, "GROC_SPICE", "Spices & Masala", "மசாலா & உப்பு", "Powder Salt", "தூள் உப்பு", "pk", false, "thool uppu salt"),
        item(217, "GROC_SPICE", "Spices & Masala", "மசாலா & உப்பு", "Tamarind", "புளி", "kg", false, "puli tamarind"),
        item(218, "GROC_SPICE", "Spices & Masala", "மசாலா & உப்பு", "Dry Red Chilli", "வரமிளகாய்", "kg", false, "varamilagai chilli"),
        item(219, "GROC_SPICE", "Spices & Masala", "மசாலா & உப்பு", "Coriander Seeds", "கொத்தமல்லி விதை", "kg", false, "malli dhaniya"),
        item(220, "GROC_SPICE", "Spices & Masala", "மசாலா & உப்பு", "Turmeric Powder", "மஞ்சள் தூள்", "pk", false, "manjal thool"),
        item(221, "GROC_SPICE", "Spices & Masala", "மசாலா & உப்பு", "Chilli Powder", "மிளகாய் தூள்", "pk", false, "milagai thool"),
        item(222, "GROC_SPICE", "Spices & Masala", "மசாலா & உப்பு", "Sambar Powder", "சாம்பார் பொடி", "pk", false, "sambar podi masala"),
        item(223, "GROC_SPICE", "Spices & Masala", "மசாலா & உப்பு", "Black Pepper", "மிளகு", "kg", false, "milagu pepper"),
        item(224, "GROC_SPICE", "Spices & Masala", "மசாலா & உப்பு", "Cumin Seeds", "சீரகம்", "kg", false, "jeeragam cumin"),
        item(225, "GROC_SPICE", "Spices & Masala", "மசாலா & உப்பு", "Mustard Seeds", "கடுகு", "kg", false, "kadugu mustard"),
        item(226, "GROC_SPICE", "Spices & Masala", "மசாலா & உப்பு", "Fenugreek", "வெந்தயம்", "kg", false, "vendhayam methi"),

        // GROCERY: Oils (227-231)
        item(227, "GROC_OIL", "Cooking Oils", "சமையல் எண்ணெய்", "Gingelly Oil", "நல்லெண்ணெய்", "pk", false, "nallennai sesame oil"),
        item(228, "GROC_OIL", "Cooking Oils", "சமையல் எண்ணெய்", "Groundnut Oil", "கடலை எண்ணெய்", "pk", false, "kadalai ennai"),
        item(229, "GROC_OIL", "Cooking Oils", "சமையல் எண்ணெய்", "Sunflower Oil", "சூரியகாந்தி எண்ணெய்", "pk", false, "sunflower oil"),
        item(230, "GROC_OIL", "Cooking Oils", "சமையல் எண்ணெய்", "Coconut Oil", "தேங்காய் எண்ணெய்", "pk", false, "thengai ennai"),
        item(231, "GROC_OIL", "Cooking Oils", "சமையல் எண்ணெய்", "Cooking Oil Pouch", "சமையல் எண்ணெய்", "pk", false, "oil packet"),

        // GROCERY: Tea, Coffee & Snacks (232-236)
        item(232, "GROC_SNACK", "Tea & Snacks", "டீ & தின்பண்டம்", "Tea Powder", "டீ தூள்", "pk", false, "tea dust powder"),
        item(233, "GROC_SNACK", "Tea & Snacks", "டீ & தின்பண்டம்", "Coffee Powder", "காபி தூள்", "pk", false, "coffee powder"),
        item(234, "GROC_SNACK", "Tea & Snacks", "டீ & தின்பண்டம்", "Biscuits Pack", "பிஸ்கட் பாக்கெட்", "pk", false, "biscuit pack"),
        item(235, "GROC_SNACK", "Tea & Snacks", "டீ & தின்பண்டம்", "Mixture", "மிக்சர்", "pk", false, "mixture snacks"),
        item(236, "GROC_SNACK", "Tea & Snacks", "டீ & தின்பண்டம்", "Murukku", "முறுக்கு", "pk", false, "murukku snacks"),

        // GROCERY: Home Essentials (237-240)
        item(237, "GROC_HOME", "Home & Bath", "வீட்டுப் பொருட்கள்", "Bath Soap", "குளியல் சோப்பு", "pc", false, "soap bath"),
        item(238, "GROC_HOME", "Home & Bath", "வீட்டுப் பொருட்கள்", "Washing Detergent", "சலவைத் தூள்", "pk", false, "detergent surf powder"),
        item(239, "GROC_HOME", "Home & Bath", "வீட்டுப் பொருட்கள்", "Dishwash Bar", "பாத்திரம் தேய்க்கும் சோப்பு", "pc", false, "vim dish soap"),
        item(240, "GROC_HOME", "Home & Bath", "வீட்டுப் பொருட்கள்", "Toothpaste", "பற்பசை", "pc", false, "paste brush"),

        // HOTEL & TEA: Tiffin (401-412)
        item(401, "HOTEL_TIFFIN", "Tiffin & Dosa", "டிபன் & தோசை", "Idli", "இட்லி", "pc", true, "idly tiffin"),
        item(402, "HOTEL_TIFFIN", "Tiffin & Dosa", "டிபன் & தோசை", "Plain Dosa", "சாதா தோசை", "pc", true, "dosai plain"),
        item(403, "HOTEL_TIFFIN", "Tiffin & Dosa", "டிபன் & தோசை", "Roast Dosa", "ரோஸ்ட் தோசை", "pc", true, "roast dosai"),
        item(404, "HOTEL_TIFFIN", "Tiffin & Dosa", "டிபன் & தோசை", "Masala Dosa", "மசாலா தோசை", "pc", true, "masala dosai"),
        item(405, "HOTEL_TIFFIN", "Tiffin & Dosa", "டிபன் & தோசை", "Onion Uttapam", "வெங்காய ஊத்தப்பம்", "pc", true, "uthappam onion"),
        item(406, "HOTEL_TIFFIN", "Tiffin & Dosa", "டிபன் & தோசை", "Egg Dosa", "முட்டை தோசை", "pc", true, "muttai dosai egg"),
        item(407, "HOTEL_TIFFIN", "Tiffin & Dosa", "டிபன் & தோசை", "Ven Pongal", "வெண் பொங்கல்", "pc", true, "pongal breakfast"),
        item(408, "HOTEL_TIFFIN", "Tiffin & Dosa", "டிபன் & தோசை", "Poori Set", "பூரி செட்", "pc", true, "puri set"),
        item(409, "HOTEL_TIFFIN", "Tiffin & Dosa", "டிபன் & தோசை", "Medu Vada", "மெது வடை", "pc", true, "vadai ulundhu"),
        item(410, "HOTEL_TIFFIN", "Tiffin & Dosa", "டிபன் & தோசை", "Parotta", "பரோட்டா", "pc", true, "parota barotta"),
        item(411, "HOTEL_TIFFIN", "Tiffin & Dosa", "டிபன் & தோசை", "Chapathi", "சப்பாத்தி", "pc", true, "chapati roti"),
        item(412, "HOTEL_TIFFIN", "Tiffin & Dosa", "டிபன் & தோசை", "Kothu Parotta", "கொத்து பரோட்டா", "pc", true, "kothu parota"),

        // HOTEL & TEA: Meals & Rice (413-420)
        item(413, "HOTEL_MEAL", "Meals & Rice", "சாப்பாடு & சாதம்", "Full Meals", "முழு சாப்பாடு", "pc", true, "saapadu meals lunch"),
        item(414, "HOTEL_MEAL", "Meals & Rice", "சாப்பாடு & சாதம்", "Sambar Rice", "சாம்பார் சாதம்", "pc", true, "sambar sadam"),
        item(415, "HOTEL_MEAL", "Meals & Rice", "சாப்பாடு & சாதம்", "Curd Rice", "தயிர் சாதம்", "pc", true, "thayir sadam"),
        item(416, "HOTEL_MEAL", "Meals & Rice", "சாப்பாடு & சாதம்", "Tomato Rice", "தக்காளி சாதம்", "pc", true, "thakkali sadam"),
        item(417, "HOTEL_MEAL", "Meals & Rice", "சாப்பாடு & சாதம்", "Lemon Rice", "எலுமிச்சை சாதம்", "pc", true, "elumichai sadam"),
        item(418, "HOTEL_MEAL", "Meals & Rice", "சாப்பாடு & சாதம்", "Veg Fried Rice", "வெஜ் ஃப்ரைடு ரைஸ்", "pc", true, "fried rice veg"),
        item(419, "HOTEL_MEAL", "Meals & Rice", "சாப்பாடு & சாதம்", "Egg Fried Rice", "முட்டை ஃப்ரைடு ரைஸ்", "pc", true, "egg fried rice"),
        item(420, "HOTEL_MEAL", "Meals & Rice", "சாப்பாடு & சாதம்", "Chicken Biryani", "சிக்கன் பிரியாணி", "pc", true, "biriyani chicken"),

        // HOTEL & TEA: Drinks (421-425)
        item(421, "HOTEL_DRINK", "Tea & Drinks", "டீ & பானங்கள்", "Tea", "டீ", "pc", true, "chai tea"),
        item(422, "HOTEL_DRINK", "Tea & Drinks", "டீ & பானங்கள்", "Filter Coffee", "பில்டர் காபி", "pc", true, "kaapi coffee"),
        item(423, "HOTEL_DRINK", "Tea & Drinks", "டீ & பானங்கள்", "Hot Milk", "சூடான பால்", "pc", true, "paal milk"),
        item(424, "HOTEL_DRINK", "Tea & Drinks", "டீ & பானங்கள்", "Lemon Juice", "எலுமிச்சை ஜூஸ்", "pc", true, "lime juice"),
        item(425, "HOTEL_DRINK", "Tea & Drinks", "டீ & பானங்கள்", "Sugarcane Juice", "கரும்பு சாறு", "pc", true, "karumbu saaru juice"),

        // MEAT & FISH: Meat (601-608)
        item(601, "MEAT", "Chicken & Mutton", "கோழி & ஆட்டு இறைச்சி", "Broiler Chicken", "பிராய்லர் கோழி", "kg", true, "kozhi chicken"),
        item(602, "MEAT", "Chicken & Mutton", "கோழி & ஆட்டு இறைச்சி", "Country Chicken", "நாட்டுக்கோழி", "kg", true, "naatu kozhi"),
        item(603, "MEAT", "Chicken & Mutton", "கோழி & ஆட்டு இறைச்சி", "Chicken Boneless", "எலும்பில்லா சிக்கன்", "kg", true, "boneless chicken"),
        item(604, "MEAT", "Chicken & Mutton", "கோழி & ஆட்டு இறைச்சி", "Chicken Liver", "சிக்கன் ஈரல்", "kg", true, "eeral liver"),
        item(605, "MEAT", "Chicken & Mutton", "கோழி & ஆட்டு இறைச்சி", "Mutton Curry Cut", "ஆட்டு இறைச்சி", "kg", true, "aatu kari mutton"),
        item(606, "MEAT", "Chicken & Mutton", "கோழி & ஆட்டு இறைச்சி", "Mutton Keema", "மட்டன் கீமா", "kg", true, "kothukari keema"),
        item(607, "MEAT", "Chicken & Mutton", "கோழி & ஆட்டு இறைச்சி", "Mutton Bone (Soup)", "ஆட்டுக்கால் / எலும்பு", "kg", true, "elumbu soup"),
        item(608, "MEAT", "Chicken & Mutton", "கோழி & ஆட்டு இறைச்சி", "Mutton Liver", "ஆட்டு ஈரல்", "kg", true, "mutton eeral"),

        // MEAT & FISH: Fish & Seafood (609-617)
        item(609, "FISH", "Fish & Seafood", "மீன் & கடல் உணவு", "Seer Fish (Vanjaram)", "வஞ்சிரம் மீன்", "kg", true, "vanjaram meen"),
        item(610, "FISH", "Fish & Seafood", "மீன் & கடல் உணவு", "Sankara Fish", "சங்கரா மீன்", "kg", true, "sankara meen"),
        item(611, "FISH", "Fish & Seafood", "மீன் & கடல் உணவு", "Sardine (Mathi)", "மத்தி மீன்", "kg", true, "mathi meen"),
        item(612, "FISH", "Fish & Seafood", "மீன் & கடல் உணவு", "Mackerel (Ayala)", "அயிலா மீன்", "kg", true, "ayala meen"),
        item(613, "FISH", "Fish & Seafood", "மீன் & கடல் உணவு", "Dam Fish (Rohu)", "ரோகு அணை மீன்", "kg", true, "rohu anai meen"),
        item(614, "FISH", "Fish & Seafood", "மீன் & கடல் உணவு", "Catla Fish", "கட்லா மீன்", "kg", true, "katla meen"),
        item(615, "FISH", "Fish & Seafood", "மீன் & கடல் உணவு", "Prawns (Eral)", "இறால்", "kg", true, "eral prawns"),
        item(616, "FISH", "Fish & Seafood", "மீன் & கடல் உணவு", "Crab (Nandu)", "நண்டு", "kg", true, "nandu crab"),
        item(617, "FISH", "Fish & Seafood", "மீன் & கடல் உணவு", "Dry Fish (Karuvadu)", "கருவாடு", "kg", false, "karuvadu dry fish"),

        // MEAT & FISH: Eggs (618-620)
        item(618, "EGG", "Eggs", "முட்டை வகைகள்", "White Egg", "வெள்ளை முட்டை", "pc", true, "muttai egg"),
        item(619, "EGG", "Eggs", "முட்டை வகைகள்", "Country Egg", "நாட்டுக்கோழி முட்டை", "pc", true, "naatu muttai"),
        item(620, "EGG", "Eggs", "முட்டை வகைகள்", "Quail Egg", "காடை முட்டை", "pc", true, "kaadai muttai"),

        // DAIRY & BAKERY: Dairy (801-810)
        item(801, "DAIRY", "Milk & Dairy", "பால் & பால் பொருட்கள்", "Fresh Cow Milk", "பசும்பால்", "pk", true, "pasum paal milk"),
        item(802, "DAIRY", "Milk & Dairy", "பால் & பால் பொருட்கள்", "Toned Milk Packet", "பால் பாக்கெட்", "pk", true, "aavin milk packet"),
        item(803, "DAIRY", "Milk & Dairy", "பால் & பால் பொருட்கள்", "Full Cream Milk", "கிரீம் பால்", "pk", true, "cream milk"),
        item(804, "DAIRY", "Milk & Dairy", "பால் & பால் பொருட்கள்", "Curd Packet", "தயிர் பாக்கெட்", "pk", true, "thayir curd"),
        item(805, "DAIRY", "Milk & Dairy", "பால் & பால் பொருட்கள்", "Buttermilk", "மோர்", "pk", true, "mor buttermilk"),
        item(806, "DAIRY", "Milk & Dairy", "பால் & பால் பொருட்கள்", "Paneer", "பன்னீர்", "pk", true, "paneer"),
        item(807, "DAIRY", "Milk & Dairy", "பால் & பால் பொருட்கள்", "Butter", "வெண்ணெய்", "pk", true, "vennai butter"),
        item(808, "DAIRY", "Milk & Dairy", "பால் & பால் பொருட்கள்", "Ghee", "நெய்", "pk", false, "nei ghee"),
        item(809, "DAIRY", "Milk & Dairy", "பால் & பால் பொருட்கள்", "Palkova", "பால்கோவா", "pk", true, "palkova sweet"),
        item(810, "DAIRY", "Milk & Dairy", "பால் & பால் பொருட்கள்", "Badam Milk", "பாதாம் பால்", "pc", true, "badam paal"),

        // DAIRY & BAKERY: Bakery (811-820)
        item(811, "BAKERY", "Bakery & Bread", "பேக்கரி & ரொட்டி", "Milk Bread", "பால் ரொட்டி", "pk", true, "bread roti"),
        item(812, "BAKERY", "Bakery & Bread", "பேக்கரி & ரொட்டி", "Wheat Bread", "கோதுமை ரொட்டி", "pk", true, "wheat bread"),
        item(813, "BAKERY", "Bakery & Bread", "பேக்கரி & ரொட்டி", "Sweet Bun", "இனிப்பு பன்", "pc", true, "bun sweet"),
        item(814, "BAKERY", "Bakery & Bread", "பேக்கரி & ரொட்டி", "Butter Biscuit", "வெண்ணெய் பிஸ்கட்", "pk", false, "butter biscuit"),
        item(815, "BAKERY", "Bakery & Bread", "பேக்கரி & ரொட்டி", "Salt Biscuit", "உப்பு பிஸ்கட்", "pk", false, "salt biscuit"),
        item(816, "BAKERY", "Bakery & Bread", "பேக்கரி & ரொட்டி", "Veg Puff", "வெஜ் பப்ஸ்", "pc", true, "veg puffs"),
        item(817, "BAKERY", "Bakery & Bread", "பேக்கரி & ரொட்டி", "Egg Puff", "முட்டை பப்ஸ்", "pc", true, "egg puffs"),
        item(818, "BAKERY", "Bakery & Bread", "பேக்கரி & ரொட்டி", "Tea Cake", "டீ கேக்", "pc", true, "tea cake"),
        item(819, "BAKERY", "Bakery & Bread", "பேக்கரி & ரொட்டி", "Plum Cake", "பிளம் கேக்", "pk", false, "plum cake"),
        item(820, "BAKERY", "Bakery & Bread", "பேக்கரி & ரொட்டி", "Rusk Pack", "ரஸ்க் பாக்கெட்", "pk", false, "rusk biscuit")
    )
}
