# 636mecheri Technical Blueprint v2.0 (Pure Data Sharing + V2.1 Catalog Spec)

**Repository:** `54aadhi-dotcom/636mecheri` | **Active Branch:** `clean-lite-ui` | **Baseline GREEN Build:** `b2fd471` (Run `51960328278`)
**Core Principle:** 100% Offline, Zero Network Permissions, **Pure Data Sharing** (Rate List QR <-> Item List QR), Stateless Seller Counter Checklist, Pure OLED / Sunlight Dual Theme, 360dp Smartphone-First UX.

---

## 1. Pure Data Sharing Architecture (Locked Rule)

`636mecheri` is **NOT** a billing, payment, stock-accounting, or POS app. It is a **2-step offline data-sharing bridge**:
1. **Seller -> Buyer (Rate List QR):** Seller shares active items (`ON`), rates, pack options, and bulk tiers.
2. **Buyer -> Seller (Item List QR):** Buyer shares their organized shopping list and quantities.
3. **Zero-Pause Continuity:** Even if either smartphone powers off immediately after QR exchange, both people finish packing and settling face-to-face with zero digital friction.

### What Was Permanently Removed (Commits D1 & D2 — Verified GREEN at `b2fd471`)
* **Removed in Commit D1 (`272f50b`):** `1-Tap Payment` form (`CASH / UPI / SPLIT / UDHAAR`), `Udhaar` alert banner, forced `unpacked == 0` lock, and `Receipts QR` display in `SellerCounterPackingScreen` (`SellerScreens.kt`). Replaced with a single stateless **`Done • Next Customer`** button (`0` DB bill writes, `0` stock writes).
* **Removed in Commit D2 (`c47f0b0` + `b2fd471`):** All stock quantity inputs, `Stock Qty` tab, `Track Stock Count` switch, and buyer stock caps/badges (`✋ Max`, `≤`, `Left:`). Retained **only** simple **`ON / OFF`** availability switches across `SellerEditItemSheet.kt`, `SellerVariantMatrixSheet.kt`, `BuyerCartOverhaul.kt`, `CatalogItemCards.kt`, and `BuyerVariantPickerSheet.kt`. Renamed `"Pack & Pay"` -> `"Pack List"` (`பேக் பட்டியல்`) across all 23 Indian languages in `PanIndiaStrings.kt`.
* **Backward Compatibility Rule:** Room DB v5 schema (`stock_qty_milli`, `stock_status`), `.m636` BackupVault format, and pure-JVM `QrCodec` / `BinaryQrCodec` / `SellerOperationsEngine` remain intact so Gate 0 unit tests and existing backups never break; UI always saves `stockTracked = false, stockQtyMilli = 0L`.

---

## 2. MPK3 Binary Asset Specification (`app/src/main/assets/catalog_pack_v1.mpak`)

Verified against `OfflineCatalogPackLoader.kt` and live asset (`266,530` bytes):

| Segment | Offset / Length | Format & Role |
| :--- | :--- | :--- |
| **Header** | `20` bytes | `MPK3` (4B ASCII) + `version` (`0x0003`, 2B) + `langCount` (`23`, 2B) + `cat3Len` (`47,618` B, 4B) + `tts1Len` (`127,480` B, 4B) + `stt1Len` (`91,412` B, 4B) |
| **CAT3** | `47,618` bytes | GZIP-compressed UTF-8 JSON (`packVersion`, `categories`, `items` array with 18 columns per item) |
| **TTS1** | `127,480` bytes | Indexed 23-language per-language GZIP chunks (O(1) single-language load, ~10–25 KB RAM) |
| **STT1** | `91,412` bytes | Indexed 23-language voice/phonetic search chunks (O(1) single-language load) |

### CAT3 Item Array Schema (Already Supported by `OfflineCatalogPackLoader.kt`)
* Valid ID range: **`1..9999`** (covers all V2.1 IDs up to `9425` with zero loader changes).
* Parsed fields per item: `[0] productId`, `[1] catCode`, `[2] nameEn`, `[3] nameTa`, `[4] unit`, `[5] isPerishable`, `[6] searchKeywords`, `[7..10] hi/te/kn/ml`, `[11] iconKey`, `[12] groupId`, `[13] safetyClass`, `[14] coldChainClass`, `[15] dietDot`, `[16] baseRootId`, `[17] gstBits`.

---

## 3. Golden Master V2.1 Catalog Schema (`golden_master_v2_1_catalog.csv`)

Lossless merge of `p12_unified_636mecheri_master_catalog_v2.csv` (1,967 items) + `all_834_products_FULL.csv` (834 live items):
* **Total Unique Products:** **1,967** (`265` KOTLIN + `569` MPAK + `1,133` new V2 items across `P01`–`P13`)
* **Zero-Mismatch Guarantee:** 100% of 834 live IDs preserve exact `nameEn`, `nameTa`, `defaultUnit`, `legacyCategoryCode`, `coldChainClass`, and `groupId`.
* **19 Columns:** `productId`, `status`, `replaceWithId`, `shopType`, `subCategoryCode`, `subCategoryEn`, `subCategoryTa`, `legacyCategoryCode`, `nameEn`, `nameTa`, `tanglishAliases`, `defaultUnit`, `dietDot`, `safetyClass`, `coldChainClass`, `isPerishable`, `groupId`, `source`, `auditNote`.

### Governance & Facet Distributions (1,967 Items)
* **Status (`4` values):**
  * `ACTIVE_RENEWABLE`: **1,888**
  * `OPTIONAL_CONVENTIONAL_TOGGLE`: **34** (`OPTIONAL_FMCG`)
  * `ARCHIVE_NON_RENEWABLE`: **37** (excluded from active catalog)
  * `ARCHIVE_DUPLICATE`: **8** (mapped via `replaceWithId`)
* **Shop Types (`11` total — 9 Active Renewable + 1 Optional + 1 Archived):**
  * `COOKED_BAKERY_DRINKS` (536), `SPICES_OILS` (300), `GRAINS_DALS` (203), `MEAT_SEAFOOD` (197), `VEG_TUBER` (161), `NATURAL_USAGE` (152), `FRUITS_NUTS` (151), `DAIRY_EGGS` (99), `GREENS_HERBS` (89), `ARCHIVED` (45), `OPTIONAL_FMCG` (34).
* **Subcategories:** **69** bilingual Tamil + English subcategories.
* **Diet Dot (`dietDot`):** `1` Veg (1,472) | `3` Non-Veg (257) | `0` Non-Food (216) | `2` Egg (22).
* **Safety Class (`safetyClass`):** `0` Safe Edible (1,891) | `1` Non-Edible Bio (29) | `2` Mild Hazard (10) | `3` Corrosive/Chemical (4) | `4` Toxic/Poison (2) | `5` Optional Conventional/Caution (31).
* **Cold Chain (`coldChainClass`):** `0` Ambient (1,447) | `1` Chilled/Cold (309) | `3` Hot Cooked (211).
* **Perishability (`isPerishable`):** `1` Perishable/Fresh (1,008) | `0` Shelf-Stable (959).

---

## 4. CI/CD Quality Gates (GitHub Actions `build-apk.yml`)

Every commit on `clean-lite-ui` MUST pass all 4 gates:
* **Gate 0:** Pure-JVM Unit Tests (`100%` pass, including binary codecs, unit/pack math, and `OrderListOrganizer`).
* **Gate 1:** Zero Network Permissions Audit (`INTERNET`, `ACCESS_NETWORK_STATE` strictly absent).
* **Gate 2:** 16 KB ELF Page Alignment Verification.
* **Gate 3:** Offline APK Size Ceiling Check.

---

## 5. Active 6-Step Execution Roadmap

1. **Step 1 (Phase 0 — Current):** Lock `golden_master_v2_1_catalog.csv`, `docs/TECHNICAL_BLUEPRINT.md` v2.0, and `docs/AMAZON_FLIPKART_UIUX_PLAYBOOK.md` in Git.
2. **Step 2 (Commit E1):** Replace legacy Sort/Filter dialogs (`CatalogUiState.kt` + `CatalogDialogs.kt`) with Amazon 1-Tap Sort Bottom Sheet + Flipkart 2-Pane Split Filter Sheet + Stepped Price Range Slider (removing `1->160`, `Grade A/B/C`, `In Stock First`, `Most Ordered`).
3. **Step 3 (Commit E2):** Amazon 1-Tap Quick-Pill Bar + Flipkart 2-Stage Scroll-Collapsing Header (`NestedScrollConnection`) + Collapsible Search trigger (`>=80%` product viewport).
4. **Step 4 (Commit E3):** Dual-Pane Collapsible Left Side Rail (`76dp <-> 0dp`) + Scroll-Spy Bi-Directional Sync + 3-Column Subcategory Icon Grid (built for 11 Shop Types / 69 Subcategories).
5. **Step 5 (Commit F):** Compile Golden Master V2.1 CSV into `catalog_pack_v1.mpak` (`MPK3`) + backward-compatible `ShopTypeRegistry.kt` upgrade (9 Active + 1 Optional FMCG toggle + Archived exclusion).
6. **Step 6 (Commit E4):** Horizontal Peek Carousels (`2.65` card width) + Optional `2x2` Bento Shelf + 3-Col Mini Grid polish verified on Poco M4 Pro 4G.
