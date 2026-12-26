# 636mecheri — Complete Technical Blueprint (v2.1 Master Edition)

**Application:** `636mecheri` (`com.mecheri636.offline`)
**Repository:** `54aadhi-dotcom/636mecheri` | **Active Branch:** `clean-lite-ui`
**Verified GREEN Baseline:** Commit `b2fd471` (CI Run `51960328278`) + Phase 0 Lock (`6b91ba9`) + Commit E1 Patch Ready
**Target Hardware:** Budget Android smartphones (`360dp` screen width, Poco M4 Pro 4G, 64 GB storage, Android 7–17)
**Build Environment:** 100% Smartphone-Based Development (Termux + GitHub + GitHub Actions CI/CD)

---

## 1. Core Architectural Philosophy: Pure Data Sharing (Non-Negotiable Rules)

`636mecheri` is **strictly a 100% offline Pure Data Sharing utility** — NOT a payment app, NOT a billing/POS ledger, NOT an e-commerce store, and NOT an inventory accounting system.

### 1.1 The 2-Step Offline Handshake
1. **Seller → Buyer (`Rate List QR`):** Seller toggles items **ON/OFF**, sets honest prices, pack sizes/variants, and optional bulk rates, and displays a compressed binary QR (or multi-frame QR).
2. **Buyer → Seller (`Item List QR`):** Buyer scans the Shop Rate QR offline, organizes their shopping list with exact pack quantities, and shows their compact Cart QR to the seller.
3. **Zero-Pause Real-World Continuity:** Once the Cart QR is scanned on the seller's screen, both phones have completed their job. Even if either smartphone switches off immediately afterward, buyer and seller complete packing and face-to-face settlement with zero digital locks or corrupted database states.

### 1.2 Hard Architectural Invariants
* **0% Network Permissions:** `INTERNET`, `ACCESS_NETWORK_STATE`, and `ACCESS_WIFI_STATE` are strictly prohibited and enforced by CI Gate 1.
* **Stateless Seller Counter Checklist (`Commit D1`, `272f50b`):**
  * Zero `1-Tap Payment` forms (`CASH / UPI / SPLIT / UDHAAR`).
  * Zero `Udhaar` alerts or pending-due banners.
  * Zero forced `unpacked == 0` confirmation locks.
  * Zero `Receipts QR` display after packing.
  * One stateless **`Done • Next Customer`** button (`0` Room DB bill writes, `0` stock deductions).
* **Simple `ON / OFF` Availability Only (`Commit D2`, `c47f0b0` + `b2fd471`):**
  * All stock quantity input boxes, `Stock Qty` tabs, `Track Stock Count` switches, and buyer stock-cap badges (`✋ Max`, `≤`, `Left:`) are removed from the UI.
  * Sellers control visibility solely via simple **`ON / OFF`** availability switches (`isEnabledInShop` / `stockStatus > 0` / `isAvailable`).
  * All seller edits persist `stockTracked = false` and `stockQtyMilli = 0L`.
  * Bottom tab renamed from `"Pack & Pay"` to **`"Pack List"` (`பேக் பட்டியல்`)** across all 23 Indian languages.
* **Backward Compatibility Rule (Zero Migration Risk):**
  * Room DB v5 columns (`stock_qty_milli`, `stock_status`), `.m636` BackupVault format, and pure-JVM codecs (`QrCodec`, `BinaryQrCodec`, `SellerOperationsEngine`) stay intact internally so Gate 0 pure-JVM tests and older `.m636` backups never break.

---

## 2. Technology Stack & Codebase Architecture

### 2.1 Build & Library Stack
* **Language:** Kotlin (Android + Pure-JVM unit-testable domain layer)
* **UI Framework:** Jetpack Compose (`androidx.compose:compose-bom:2024.06.00`, Material 3 `1.2.1`, `material-icons-extended`)
* **Lifecycle:** `lifecycle-runtime-compose:2.8.2`, `lifecycle-viewmodel-compose:2.8.2`, `activity-compose:1.9.0`
* **Local Storage:** Room SQLite (v5) + SharedPreferences/local stores for UI preferences and multi-tier cart slots
* **Languages:** 23 Indian languages (`en`, `ta`, `hi`, `te`, `kn`, `ml`, `mr`, `gu`, `bn`, `ur`, `pa`, `or`, `as`, `ne`, `kok`, `mai`, `doi`, `ks`, `sa`, `sd`, `brx`, `mni`, `sat`) + Bilingual Tamil/English mode
* **Themes:** Dual-mode **Sunlight High-Contrast Light** + **Pure OLED Dark**

### 2.2 Core Module & File Map

| Layer | Key Files | Responsibility |
| :--- | :--- | :--- |
| **Entry & Navigation** | `MainActivity.kt`, `MecheriViewModel.kt` | Role switching (`SELLER` / `BUYER`), 3-tab Simple Mode bottom bar, QR scanner routing, state flows |
| **Database & Seeding** | `AppDatabase.kt`, `DatabaseEntities.kt`, `CatalogDao.kt`, `MasterCatalogSeeder.kt` (160 items), `MultiShopStarterCatalog.kt` (105 items), `CatalogMetadataV3.kt` | Room DB v5 tables (`MasterProductEntity`, `CatalogDisplayItem`, `SellerProductVariantEntity`, `BuyerCartItemEntity`) + 265 Kotlin-seeded items |
| **Binary Asset Loader** | `OfflineCatalogPackLoader.kt`, `assets/catalog_pack_v1.mpak`, `assets/produce_i18n.tsv`, `assets/tamil_tanglish_stt_v1.gz` | Loads `MPK3` container (`CAT3` catalog JSON + `TTS1` + `STT1` O(1) per-language chunks) |
| **Domain & Pure-JVM Math** | `SellerOperationsEngine.kt`, `VariantPackingEngine.kt`, `SmartSuggestionEngine.kt`, `TamilTanglishCorpusLoader.kt`, `OrderListOrganizer.kt` | Unit/pack math, multi-slot formatting, search matching, order grouping/sorting (100% pure JVM) |
| **Catalog UI State & Engines** | `CatalogUiState.kt`, `ShopTypeRegistry.kt`, `PanIndiaStrings.kt`, `BuyerMultiTierCartStore.kt`, `SellerSlotEditorMath.kt`, `BuyerSlotPickerMath.kt`, `ShopVectorRegistry.kt`, `SmartHybridIconEngine.kt` | Filter/sort state, 23-language strings, offline vector icons, multi-slot pack math |
| **Screens & Sheets** | `CatalogViews.kt`, `CatalogDialogs.kt`, `CatalogItemCards.kt`, `SimpleVillageModeUi.kt`, `SellerScreens.kt`, `SellerEditItemSheet.kt`, `SellerVariantMatrixSheet.kt`, `BuyerCartOverhaul.kt`, `BuyerVariantPickerSheet.kt`, `AdminControlPanelScreen.kt` | Product grids, Amazon 1-tap Sort BottomSheet, Flipkart 2-pane Filter Sheet, Buyer Cart, Seller Pack List |

---

## 3. Data Layer & Key Entity Specifications

### 3.1 `MasterProductEntity` (Loaded from Kotlin Seeders + `MPK3`)
Already carries full V2-ready metadata fields parsed directly by `OfflineCatalogPackLoader.kt`:
* `productId: Int` (`1..9999` supported natively)
* `categoryCode`, `categoryEn`, `categoryTa`
* `nameEn`, `nameTa`, `defaultUnit`, `iconResName`
* `catalogVersion`, `shapeCode`, `colorCode`, `sizeRank`, `weightRank`
* `searchKeywords`, `isPerishable: Boolean`, `defBundleMilli`, `unitStepMode`, `isArchived: Boolean`
* **V2 Governance Metadata (already present on `MasterProductEntity`):** `groupId`, `safetyClass`, `coldChainClass`, `dietDot`, `baseRootId`, `gstBits`

### 3.2 `CatalogDisplayItem` (Joined UI Projection)
* Currently projects: `productId`, `categoryCode`, `categoryEn`, `categoryTa`, `nameEn`, `nameTa`, `unit`, `iconResName`, `isEnabledInShop`, `pricePaise`, `costPricePaise`, `qualityGrade`, `stockStatus`, `stockQtyMilli`, `orderCount`, `updatedAt`, `buyerCartQtyMilli`, `bulkMinQtyMilli`, `bulkPricePaise`, `minOrderMilli`, `stepQtyMilli`, `varietyTag`, `shapeCode`, `colorCode`, `sizeRank`, `weightRank`, `searchKeywords`, `isPerishable`, `defBundleMilli`, `unitStepMode`, `isArchived`.
* **Commit F Planned Extension:** Expose `dietDot`, `safetyClass`, `coldChainClass`, `shopType`, and `subCategoryCode` directly on `CatalogDisplayItem` (replacing runtime inference in `CatalogFilterEngine`).

### 3.3 Slot-Unit & Multi-Tier Pack Formatting Rule (Fixed at `5ccbde5`)
* Buyer Cart Compact Mode (`cartItemCompactQty` in `SimpleVillageModeUi.kt`) resolves both V3 variants (`shopVariantsByProduct`) and legacy multi-tier slots (`EmojiVisualCodec.slotUnitFor` + `BuyerMultiTierCartStore.resolveLines` + `TamilNaduUnitEngine.formatQty`).
* Guarantees exact pack display (`5×5g`, `2×50ml`, `6 pc`) matching Expanded Cards and Seller Pack List 100%.

---

## 4. MPK3 Binary Container Specification (`catalog_pack_v1.mpak`)

Verified byte-for-byte against `OfflineCatalogPackLoader.kt` and live asset (`266,530` bytes):

| Segment | Size (Live v1) | Exact Binary Layout |
| :--- | :--- | :--- |
| **Header** | `20` bytes | `4B` Magic `"MPK3"` (`4d 50 4b 33`) + `2B` uint16 version (`3`) + `2B` uint16 langCount (`23`) + `4B` int32 `cat3Len` (`47,618`) + `4B` int32 `tts1Len` (`127,480`) + `4B` int32 `stt1Len` (`91,412`) |
| **CAT3 Block** | `47,618` bytes | GZIP-compressed UTF-8 JSON: `{"packVersion": 7, "categories": {"CODE": ["En", "Ta"]}, "items": [[...18 fields...]]}` |
| **TTS1 Block** | `127,480` bytes | Indexed block (`"TTS1"` + schema byte + langCount + rootCount + 12-byte index entries `[iso4, tierScript, fallbackIdx, offset, compLen]`). Decompresses **only 1 active language** into RAM (~10–25 KB, O(1) seek). |
| **STT1 Block** | `91,412` bytes | Same indexed O(1) per-language GZIP layout for offline phonetic/voice matching across 23 languages. |

### 4.1 CAT3 Item Row Array (18 Columns)
`[0] id (1..9999)` | `[1] catCode` | `[2] nameEn` | `[3] nameTa` | `[4] unit ("pk"→"pc")` | `[5] isPerishable (0/1)` | `[6] keywords` | `[7] hi` | `[8] te` | `[9] kn` | `[10] ml` | `[11] iconKey` | `[12] groupId` | `[13] safetyClass` | `[14] coldChainClass` | `[15] dietDot` | `[16] baseRootId` | `[17] gstBits`

---

## 5. Golden Master V2.1 Catalog Specification (`docs/catalog/golden_master_v2_1_catalog.csv`)

Lossless union of live v1 catalog (`834` items: `265` KOTLIN `1..820` + `569` MPAK `1001..1569`, **0 overlaps**) and V2 expansion (`1,133` new items `2001..9425` across batches `P01`–`P13`):

* **Total Unique Products:** **1,967** (`0` duplicate IDs, `0` duplicate EN names, `0` duplicate TA names, `0` UTF-8 errors)
* **Total Columns:** **19** (`productId`, `status`, `replaceWithId`, `shopType`, `subCategoryCode`, `subCategoryEn`, `subCategoryTa`, `legacyCategoryCode`, `nameEn`, `nameTa`, `tanglishAliases`, `defaultUnit`, `dietDot`, `safetyClass`, `coldChainClass`, `isPerishable`, `groupId`, `source`, `auditNote`)
* **100% Legacy Continuity:** Every one of the `834` live IDs matches `all_834_products_FULL.csv` with **0 mismatches** on `nameEn`, `nameTa`, `defaultUnit`, `legacyCategoryCode`, `coldChainClass`, and `groupId`.
* **Tanglish Aliases:** Populated for **1,141 / 1,967** rows (100% of all 1,133 new V2 items + 8 merged KOTLIN items; legacy MPAK/KOTLIN aliases remain backed by `tamil_tanglish_stt_v1.gz`).
* **Units:** `23` unique units (top: `kg` 1,185 | `pc` 383 | `L` 156 | `bn` 118 | `set` 71 | fixed packs `100g`, `400g`, `50g`, etc.).

### 5.1 Governance Status Breakdown
| Status | Count | App Behavior |
| :--- | :---: | :--- |
| `ACTIVE_RENEWABLE` | **1,888** | Enabled by default across 9 active renewable shop types |
| `OPTIONAL_CONVENTIONAL_TOGGLE` | **34** | Hidden by default; enabled only if seller turns ON `OPTIONAL_FMCG` toggle |
| `ARCHIVE_NON_RENEWABLE` | **37** | Excluded from active browsing; IDs reserved for backward QR compatibility |
| `ARCHIVE_DUPLICATE` | **8** | Excluded from browsing; mapped cleanly via `replaceWithId` |

### 5.2 Duplicate ID Remapping Table (`replaceWithId`)
| Old Archived ID | Legacy Name | Canonical `replaceWithId` | Audit Note |
| :---: | :--- | :---: | :--- |
| `1541` | Poovan Banana | `106` | Exact duplicate of #106; merged aliases into #106 |
| `1542` | Rasthali Banana | `107` | Exact duplicate of #107; merged aliases into #107 |
| `1543` | Karpooravalli Banana | `112` | Exact duplicate of #112; merged aliases into #112 |
| `1544` | Salem Imam Pasand Mango | `132` | Exact duplicate of #132; merged aliases into #132 |
| `1545` | Salem Malgova Mango | `131` | Exact duplicate of #131; merged aliases into #131 |
| `1546` | Banganapalli Mango | `133` | Exact duplicate of #133; merged aliases into #133 |
| `1554` | Betel Leaves Bundle (Vetrilai) | `104` | Exact duplicate of #104; merged aliases into #104 |
| `1568` | Fresh Green Tamarind | `76` | Exact duplicate of #76; merged aliases into #76 |

### 5.3 Shop Type Breakdown (11 Shop Types: 9 Active + 1 Optional + 1 Archived)
| `shopType` | Total Items | Subcategories | Active | Perishable | Chilled (`1`) | Hot (`3`) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| `COOKED_BAKERY_DRINKS` | 536 | 19 | 536 | 340 | 52 | 211 |
| `SPICES_OILS` | 300 | 10 | 300 | 3 | 0 | 0 |
| `GRAINS_DALS` | 203 | 6 | 203 | 7 | 0 | 0 |
| `MEAT_SEAFOOD` | 197 | 8 | 197 | 175 | 174 | 0 |
| `VEG_TUBER` | 161 | 6 | 161 | 159 | 0 | 0 |
| `NATURAL_USAGE` | 152 | 5 | 152 | 25 | 0 | 0 |
| `FRUITS_NUTS` | 151 | 5 | 151 | 112 | 0 | 0 |
| `DAIRY_EGGS` | 99 | 5 | 99 | 90 | 83 | 0 |
| `GREENS_HERBS` | 89 | 3 | 89 | 89 | 0 | 0 |
| `ARCHIVED` | 45 | 1 | 0 | 8 | 0 | 0 |
| `OPTIONAL_FMCG` | 34 | 1 | 0 | 0 | 0 | 0 |

### 5.4 Classification Facet Totals (All 1,967 Items)
* **`dietDot`:** `1` Veg (**1,472**) | `3` Non-Veg (**257**) | `0` Non-Food (**216**) | `2` Egg (**22**)
* **`safetyClass`:** `0` Safe Edible (**1,891**) | `5` Optional Conventional/Caution (**31**) | `1` Non-Edible Bio (**29**) | `2` Mild Hazard (**10**) | `3` Corrosive/Chemical (**4**) | `4` Toxic/Poison (**2**)
* **`coldChainClass`:** `0` Ambient (**1,447**) | `1` Chilled/Cold (**309**) | `3` Hot Cooked (**211**)
* **`isPerishable`:** `1` Perishable/Fresh (**1,008**) | `0` Shelf-Stable (**959**)

### 5.5 Complete 69-Subcategory Directory
| `shopType` | `subCategoryCode` | English Title | Tamil Title | Items |
| :--- | :--- | :--- | :--- | :---: |
| `ARCHIVED` | `ARCHIVED_LEGACY` | Archived Duplicates & Non-Renewables | மறைக்கப்பட்ட பழைய பதிவுகள் | 45 |
| `COOKED_BAKERY_DRINKS` | `BAKERY_BREAD_PUFFS` | Bread, Buns, Puffs & Biscuits | ரொட்டி, பன், பப்ஸ் & பிஸ்கட் | 40 |
| `COOKED_BAKERY_DRINKS` | `BAKERY_CAFE_FAST` | Cafe Rolls, Burgers, Pizza & Biscuits | பன் பட்டர் ஜாம், ரோல், பீட்சா & பிஸ்கட் | 18 |
| `COOKED_BAKERY_DRINKS` | `BEVERAGE_COLD_DRINK` | Water, Juices, Syrups & Coolers | குடிநீர், ஜூஸ், பதநீர் & சர்பத் | 45 |
| `COOKED_BAKERY_DRINKS` | `BEVERAGE_HOT_BASE` | Tea, Coffee, Herbal Tea & Mixes | டீ, காபி & மூலிகை தேநீர் | 44 |
| `COOKED_BAKERY_DRINKS` | `CAKES_ICE_CONFECTION` | Cakes, Ice Cream & Chocolates | கேக், ஐஸ் கிரீம் & சாக்லேட் | 25 |
| `COOKED_BAKERY_DRINKS` | `COOKED_MEALS_GRAVIES` | Meals, Biryani & Curry Parcels | சாப்பாடு, பிரியாணி & குழம்பு | 40 |
| `COOKED_BAKERY_DRINKS` | `COOKED_PAROTTA_FAST` | Parotta, Egg & Night Fast Food | பரோட்டா, முட்டை & ஃபாஸ்ட் ஃபுட் | 35 |
| `COOKED_BAKERY_DRINKS` | `COOKED_SOUPS_BROTHS` | Herbal, Veg, Mutton & Crab Soups | ஆட்டுக்கால், மூலிகை & வெஜ் சூப் | 12 |
| `COOKED_BAKERY_DRINKS` | `JUICE_MILKSHAKE_FALOODA` | Fresh Juices, Sarbath, Shakes & Falooda | ஜூஸ், சர்பத், மில்க் ஷேக் & பலூடா | 25 |
| `COOKED_BAKERY_DRINKS` | `NUTRITION_BABY_SPECIAL` | Baby, Maternal & Special Mixes | குழந்தை & சிறப்பு ஊட்டச்சத்து | 10 |
| `COOKED_BAKERY_DRINKS` | `PANTRY_FROZEN_INSTANT` | Frozen Foods, Sauces, Mixes & Beeda | ஃப்ரோசன், சாஸ், இன்ஸ்டன்ட் & பீடா | 25 |
| `COOKED_BAKERY_DRINKS` | `SAVOURY_CHIPS_SNACK` | Murukku, Mixture, Chips & Noodles | முறுக்கு, மிக்சர் & சிப்ஸ் | 25 |
| `COOKED_BAKERY_DRINKS` | `SNACKS_TN_TRADITIONAL` | Traditional TN Murukku, Chips & Candies | முறுக்கு, சிப்ஸ் & பாரம்பரிய மிட்டாய் | 27 |
| `COOKED_BAKERY_DRINKS` | `STREET_CHAAT_SUNDAL` | Evening Bajji, Sundal & Chaat | பஜ்ஜி, போண்டா, சுண்டல் & சாட் | 23 |
| `COOKED_BAKERY_DRINKS` | `SWEETS_FESTIVAL_MILK` | Festival, Milk & 90s TN Sweets | பண்டிகை, பால் & 90ஸ் தமிழ் இனிப்பு | 18 |
| `COOKED_BAKERY_DRINKS` | `TANDOOR_REGIONAL_HOTEL` | Tandoor Breads & Iconic TN Non-Veg Fry | நான், ரொட்டி & தமிழ்நாடு கறி வறுவல் | 24 |
| `COOKED_BAKERY_DRINKS` | `TIFFIN_IDLI_DOSA` | Idli, Dosa, Pongal & Vada | இட்லி, தோசை, பொங்கல் & வடை | 37 |
| `COOKED_BAKERY_DRINKS` | `TIFFIN_PUTTU_KOOZH` | Puttu, Appam, Kozhukattai & Koozh | புட்டு, ஆப்பம், கொழுக்கட்டை & கூழ் | 26 |
| `COOKED_BAKERY_DRINKS` | `TRADITIONAL_TN_SWEETS` | Traditional TN Sweets & Payasam | பாரம்பரிய தமிழ் இனிப்புகள் | 37 |
| `DAIRY_EGGS` | `BATTER_FRESH_DOUGH` | Fresh Idli/Dosa Batters & Rotis | இட்லி/தோசை மாவு & ரெடி ரொட்டி | 21 |
| `DAIRY_EGGS` | `DAIRY_MILK_CULTURED` | Milk, Curd, Buttermilk & Lassi | பால், தயிர், மோர் & லஸ்ஸி | 36 |
| `DAIRY_EGGS` | `DAIRY_SOLIDS_CHEESE` | Paneer, Butter, Cheese & Khoa | பனீர், வெண்ணெய், சீஸ் & கோவா | 22 |
| `DAIRY_EGGS` | `EGG_SPECIALTY` | Poultry, Country & Duck Eggs | முட்டை வகைகள் | 12 |
| `DAIRY_EGGS` | `PLANT_MILK_TOFU` | Coconut Milk, Soy Milk & Tofu | தேங்காய்ப் பால் & சோயா பனீர் | 8 |
| `FRUITS_NUTS` | `DRY_FRUIT_NUT_SEED` | Dry Fruits, Nuts & Edible Seeds | உலர் பழம், கொட்டை & விதை | 41 |
| `FRUITS_NUTS` | `FRUIT_BANANA_MANGO` | Bananas & Mangoes (TN Varieties) | வாழை & மாம்பழ வகைகள் | 36 |
| `FRUITS_NUTS` | `FRUIT_HILL_BERRY` | Hill, Citrus & Berry Fruits | மலைப் பழங்கள் & பெர்ரி | 21 |
| `FRUITS_NUTS` | `FRUIT_TROPICAL_LOCAL` | Daily & Local Tamil Nadu Fruits | உள்ளூர் & பருவப் பழங்கள் | 45 |
| `FRUITS_NUTS` | `PALM_COCONUT_EDIBLE` | Coconut & Palmyra Edibles | தென்னை & பனை உணவுகள் | 8 |
| `GRAINS_DALS` | `FLOUR_MEAL` | Rice, Millet, Wheat & Dal Flours | மாவு வகைகள் | 36 |
| `GRAINS_DALS` | `MILLET_GRAIN` | Millets, Wheat & Native Grains | சிறுதானியங்கள் & தானியம் | 21 |
| `GRAINS_DALS` | `PULSES_DAL` | Dals, Grams, Beans & Sprouts | பருப்பு, பயறு & முளைகட்டியவை | 43 |
| `GRAINS_DALS` | `RAVA_FLAKES_SEMIYA` | Rava, Aval, Pori & Vermicelli | ரவை, அவல், பொரி & சேமியா | 43 |
| `GRAINS_DALS` | `RICE_HERITAGE` | Traditional Heritage TN Rice | பாரம்பரிய நாட்டு அரிசி | 33 |
| `GRAINS_DALS` | `RICE_MODERN` | Daily & Modern Rice Varieties | தினசரி பொன்னி & அரிசி | 27 |
| `GREENS_HERBS` | `KEERAI_MARKET` | Market Keerai & Greens | தினசரி கீரை வகைகள் | 36 |
| `GREENS_HERBS` | `KEERAI_TRADITIONAL` | Traditional & Siddha Keerai | பாரம்பரிய & மூலிகைக் கீரை | 29 |
| `GREENS_HERBS` | `LEAF_AROMATIC_HERB` | Culinary Leaves & Fresh Herbs | சமையல் & வாசனை இலைகள் | 24 |
| `MEAT_SEAFOOD` | `BEEF_PORK_DRIED` | Beef, Pork, Farmed & Uppu Kandam | மாடு, பன்றி & உப்புக்கண்டம் | 28 |
| `MEAT_SEAFOOD` | `DRY_FISH_KARUVADU` | Sun-Dried Fish (Karuvadu) | கருவாடு வகைகள் | 25 |
| `MEAT_SEAFOOD` | `FISH_FRESHWATER` | Dam, River & Tank Fish | ஆற்று & அணை மீன் வகைகள் | 22 |
| `MEAT_SEAFOOD` | `FISH_MARINE_LARGE` | Large Sea Fish & Steak Cuts | பெரிய கடல் மீன்கள் | 23 |
| `MEAT_SEAFOOD` | `FISH_MARINE_SMALL` | Small & Coastal Curry Fish | சிறு கடல் & குழம்பு மீன்கள் | 23 |
| `MEAT_SEAFOOD` | `MUTTON_LAMB_OFFAL` | Mutton, Lamb & Goat Offal | ஆட்டு இறைச்சி & உள் உறுப்புகள் | 26 |
| `MEAT_SEAFOOD` | `POULTRY_CUTS_OFFAL` | Chicken, Country Fowl & Poultry | கோழி & பறவை இறைச்சி | 30 |
| `MEAT_SEAFOOD` | `SEAFOOD_SHELLFISH` | Prawns, Crab, Squid & Shellfish | இறால், நண்டு, கணவாய் & சிப்பி | 20 |
| `NATURAL_USAGE` | `BIO_FUEL_AGRO_FEED` | Bio-Fuel, Heirloom Seeds & Cattle Feed | எரிபொருள், விதை & கால்நடை தீவனம் | 26 |
| `NATURAL_USAGE` | `BIO_PERSONAL_CARE` | Natural Bath, Hair & Oral Bio-Care | இயற்கை குளியல் & கூந்தல் பராமரிப்பு | 42 |
| `NATURAL_USAGE` | `FLOWERS_FRESH` | Fresh Flowers & Sacred Leaves | பூக்கள் & மங்கல இலைகள் | 21 |
| `NATURAL_USAGE` | `HOME_BIO_UTILITY` | Leaf Plates, Clay, Bamboo & Handloom | இலைத்தட்டு, மண், மூங்கில் & பருத்தி | 32 |
| `NATURAL_USAGE` | `POOJA_BIO_ITEMS` | Natural Pooja & Non-Edible Lamp Oils | பூஜை & தீப எண்ணெய் (உண்ணாதவை) | 31 |
| `OPTIONAL_FMCG` | `CONVENTIONAL_FMCG` | Conventional Kirana Cleaners/Toiletries | வழக்கமான சலவை/சுத்தம் (விருப்பம்) | 34 |
| `SPICES_OILS` | `MASALA_CURRY_POWDER` | Spice & Curry Masala Powders | மசாலா & குழம்புப் பொடிகள் | 39 |
| `SPICES_OILS` | `OIL_FAT_EDIBLE` | Chekku Cooking Oils & Ghee | மரச்செக்கு எண்ணெய் & நெய் | 40 |
| `SPICES_OILS` | `PICKLE_CONDIMENT` | Pickles, Thokku & Sauces | ஊறுகாய், தொக்கு & சாஸ் | 36 |
| `SPICES_OILS` | `PODI_INSTANT_MIX` | Idli/Rice Podis & Instant Mixes | இட்லி/சாதப் பொடி & மிக்ஸ் | 24 |
| `SPICES_OILS` | `SALT_LEAVENER` | Edible Salts & Baking Basics | உப்பு & சமையல் துணைப்பொருள் | 17 |
| `SPICES_OILS` | `SIDDHA_EDIBLE` | Edible Siddha & Nattu Marundhu | உண்ணும் நாட்டு மருந்து மூலிகை | 35 |
| `SPICES_OILS` | `SPICE_DAILY_CHILLI` | Daily Spices, Chillies & Tamarind | தினசரி தாளிப்பு, மிளகாய் & புளி | 22 |
| `SPICES_OILS` | `SPICE_GARAM_AROMATIC` | Biryani & Aromatic Whole Spices | பிரியாணி & வாசனை மசாலா | 29 |
| `SPICES_OILS` | `SWEETENER_HONEY` | Jaggery, Karupatti, Sugar & Honey | வெல்லம், கருப்பட்டி & தேன் | 31 |
| `SPICES_OILS` | `VATHAL_APPALAM` | Vathal, Vadagam & Appalam | வத்தல், வடகம் & அப்பளம் | 27 |
| `VEG_TUBER` | `BEAN_POD` | Beans, Pods & Fresh Corn | அவரை, பயறு & சோளம் | 21 |
| `VEG_TUBER` | `MUSHROOM_FUNGI` | Edible Mushrooms & Fungi | உண்ணக்கூடிய காளான்கள் | 10 |
| `VEG_TUBER` | `STEM_SALAD_CUT` | Stems, Salads, Cut Veg & Flowers | தண்டு, சாலட் & வெட்டிய காய் | 29 |
| `VEG_TUBER` | `TUBER_ROOT` | Tubers, Yams, Ginger & Garlic | கிழங்குகள், இஞ்சி & பூண்டு | 34 |
| `VEG_TUBER` | `VEG_DAILY` | Daily Vegetables & Chillies | தினசரி காய்கறிகள் & மிளகாய் | 43 |
| `VEG_TUBER` | `VEG_GOURD` | Gourds & Pumpkins | கொடிக்காய்கள் & பூசணி | 24 |

---

## 6. Amazon + Flipkart Mobile UI/UX Architecture (360dp 60fps Standard)

Designed specifically for budget `360dp` Android phones to handle `1,967` items and `69` subcategories with zero text clipping and maximum product viewing area (`>=80%` viewport height):

1. **Amazon 1-Tap Sort Bottom Sheet (`Commit E1` — Ready):** Thumb-zone `ModalBottomSheet` that applies and auto-closes in 1 tap (no `Close` button). Replaces outdated `1→160`, `Grade A`, `In Stock First`, and `Most Ordered` with 6 honest sorts (+ Seller `ON / Available First`).
2. **Flipkart 2-Pane Split Filter Bottom Sheet (`Commit E1` — Ready):** `34%` left facet rail (`Category`, `Price ₹`, `Diet`, `Unit`, `Status`, `Type`) with active badge dots + `66%` right pane with vertical multi-select checkboxes, inline category search (8+ categories), live cross-facet item counts, dual-thumb stepped **`RangeSlider`** (`₹5` / `₹25` / `₹50` snapping) + 2-column presets (`≤₹20` to `>₹500`), and sticky **`Show N items`** live CTA.
3. **Amazon Quick-Pill Bar + Flipkart 2-Stage Collapsing Header (`Commit E2`):** `NestedScrollConnection` + `graphicsLayer` smoothly collapses banners/icon strips on downward scroll (`>16dp`) into a `44dp–48dp` sticky bar (Search + Quick Pills + Sort/Filter) and reveals immediately on upward scroll (`>12dp`).
4. **Collapsible Dual-Pane Side Rail + Scroll-Spy (`Commit E3`):** Left vertical rail (`76dp` ↔ `0dp` 1-tap collapse toggle, persisted per role) for all 11 Shop Types + right 3-column subcategory icon grid / 2-column product grid with bi-directional `derivedStateOf` Scroll-Spy sync.
5. **High-Density Views & Horizontal Peek Carousels (`Commit E4`):** Peek geometry (`2.65` visible cards) + `rememberSnapFlingBehavior`, 4 view densities (`2-Col Grid`, `3-Col Mini`, `1-Line Compact List`, optional `2×2 Bento Shelf`), `44dp–48dp` minimum touch targets, zero overlapping pagination buttons, and strict `key`/`contentType` recomposition isolation.

---

## 7. CI/CD Verification & Release Quality Gates

GitHub Actions workflow `.github/workflows/build-apk.yml` enforces **4 mandatory gates** on every push to `clean-lite-ui`:

| Gate | Name | Pass Requirement |
| :---: | :--- | :--- |
| **Gate 0** | Pure-JVM Unit Tests | `100%` pass (`CriticalAccountingTest`, `PhaseCResilienceTest`, `Phase7CleanSimpleUiTest`, `Phase8MultiSlotQrSyncTest`, `Phase10UnitPackMathAuditTest`, `PhaseBStockLockTest`, `OrderListOrganizerTest`) |
| **Gate 1** | Zero Network Permissions | Manifest strictly contains `0` internet/network permissions |
| **Gate 2** | 16 KB ELF Page Alignment | All native `.so` libraries pass Android 15+/16+ 16 KB alignment check |
| **Gate 3** | Offline APK Size Ceiling | Signed/debug APK remains strictly under the offline size ceiling (critical check during Commit F MPK3 upgrade) |

---

## 8. Verified Commit History & Active 6-Step Execution Roadmap

### Completed Milestones (Verified GREEN)
* **`8bafd86`:** Indic combining-mark grouping fix in `OrderListOrganizer` (JDK 17)
* **`d553e10` (Commit C):** `OrderListOrganizer`, Tamil Wheel, status/qty sort, compact mode in Seller Pack screen
* **`5ccbde5`:** Buyer Cart Compact Mode slot-unit fix (`5×5g`, `2×50ml`)
* **`272f50b` (Commit D1):** Pure Data Sharing Seller Pack List (removed payment form, Udhaar alert, forced lock, Receipts QR; added stateless Done button)
* **`c47f0b0` + `b2fd471` (Commit D2):** Removed stock quantity inputs & buyer stock caps across 6 files (kept simple `ON/OFF` only) + renamed `Pack & Pay` → `Pack List` in 23 languages
* **`6b91ba9` (Phase 0):** Locked `golden_master_v2_1_catalog.csv`, `TECHNICAL_BLUEPRINT.md`, and `AMAZON_FLIPKART_UIUX_PLAYBOOK.md` in Git

### Active Next Steps
1. **Commit E1 (Ready to Apply Now — `apply_commit_e1.py`):** Amazon 1-Tap Sort BottomSheet + Flipkart 2-Pane Split Filter Sheet + Stepped Price RangeSlider.
2. **Commit E2:** Amazon 1-Tap Quick-Pill Bar + Flipkart 2-Stage Scroll-Collapsing Header (`NestedScrollConnection`).
3. **Commit E3:** Dual-Pane Collapsible Left Side Rail (`76dp ↔ 0dp`) + Scroll-Spy Sync + 3-Col Subcategory Grid.
4. **Commit F:** Compile `golden_master_v2_1_catalog.csv` into `catalog_pack_v1.mpak` (`MPK3`) + upgrade `ShopTypeRegistry.kt` (9 Active Renewable + 1 `OPTIONAL_FMCG` toggle + `ARCHIVED`/`replaceWithId` mapping) + expose `dietDot`/`safetyClass`/`coldChainClass` on `CatalogDisplayItem`.
5. **Commit E4:** Horizontal Peek Carousels (`2.65` width) + optional `2×2` Bento Shelf + 60fps Poco M4 Pro 4G verification.
