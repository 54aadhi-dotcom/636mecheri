# 636mecheri (`com.mecheri636.offline`) — Complete Technical Blueprint

> **Repository Branch:** `clean-lite-ui` | **Latest Verified Head:** `8bafd86`
> **Posture:** 100% Offline-First, 0%-Network Security, Pure Data Sharing (No Runtime UPI/Network), Room DB v5, 23 Indian Languages (including 3 RTL), 2000+ Product MPAK + 10,000-SKU Variant Matrix V3.

---

## 1. Core Architecture & Offline-First Principles
- **App Package & Entry:** `com.mecheri636.offline` (`MecheriOfflineApp.kt`, `MainActivity.kt`, `MecheriViewModel.kt`).
- **Tech Stack:** Kotlin, Jetpack Compose (Material 3), Room SQLite v5, ZXing/Base45 Offline QR, LT-Fountain GF(2) Streaming, Pure-JVM Unit Tests.
- **Zero-Network & Play Store Security:**
  - `OfflineTrustVerifier.kt`, `TrustVerifierScreen.kt`, `AppLockManager.kt`, `AppLockScreen.kt`.
  - Runtime UPI QR scanning, generation, and external payment launch disabled (`818b0d3`, `d472709`).
  - Mandatory 5-checkbox post-language consent gate (`RuralConsentGateScreen.kt`, `ConsentAuditStore.kt`), bilingual legal disclaimer on all shares (`LegalShareDisclaimerHelper.kt`), and full local storage + Room DB DPDPA wipe (`211b660`).
- **Encrypted Backup Vault (`.m636`):** `BackupVault.kt`, `SimpleBackupVaultDialog.kt` — Room DB v5 WAL checkpoint support (`e6b67eb`), safe app relaunch without closed Room connection pool crash (`54c86a8`), accessible from both Buyer and Seller top utility strips (`eaf77e1`, `b41acee`).

---

## 2. 2000+ Products, MPAK Catalog Engine & Multi-Shop Taxonomy
- **Layered Catalog Seeding Pipeline:**
  1. **Core Fixed Products:** `MasterCatalogSeeder.kt` (`allFixedProducts()`).
  2. **Multi-Shop Starter Catalog:** `MultiShopStarterCatalog.kt` (`PRODUCE`, `GROCERY`, `HOTEL`, `MEAT_FISH`, `DAIRY_BAKERY` via `ShopTypeRegistry.kt`).
  3. **MPAK Compressed Offline Pack (2000+ SKU Scale):** `app/src/main/assets/catalog_pack_v1.mpak` loaded by `OfflineCatalogPackLoader.kt` (`MpakItemMeta`, `baseRootId` mapping) and safely upserted in 300-item chunks via `CatalogDao.upsertPackProductsSafely()`.
  4. **Rich V3 Metadata:** `CatalogMetadataV3.kt` (`shapeCode`, `colorCode`, `sizeRank`, `weightRank`, `searchKeywords`, `isPerishable`, `defBundleMilli`, `unitStepMode`).
  5. **Custom Shop Products:** `QuickCustomItemDialog.kt` + `CatalogDao.upsertMasterProduct()` (`CUSTOM` category) with Archive / Unhide support (`setMasterProductArchived`).
- **23-Language Produce & UI Localization:**
  - `app/src/main/assets/produce_i18n.tsv` + on-demand MPAK language loading (`PanIndiaProduceNames.registerMpakRoots()` & `loadActiveMpakLanguage()`).
  - `PanIndiaStrings.kt`, `PanIndiaLanguageEngine.kt`, `MultiLangEngine.kt`, `ConverterStrings.kt` — 23 languages (`en`, `ta`, `te`, `kn`, `ml`, `hi`, `pa`, `ur`, `mai`, `doi`, `ks`, `sa`, `mr`, `gu`, `kok`, `sd`, `bn`, `or`, `as`, `ne`, `brx`, `mni`, `sat`), with automatic `LocalLayoutDirection` RTL switching for `ur`, `ks`, `sd`.
- **Hybrid Visual Iconography:** `ProductIconMap.kt`, `ShopVectorRegistry.kt`, `SmartHybridIconEngine.kt`, `ShapeAndGreensCanvas.kt`, `EmojiVisualCodec.kt`, `MecheriSymbol.kt`.

---

## 3. Variant Matrix V3 (100+ Variants/Product & 10,000-SKU Math)
- **Database Schema (Room DB v5):** `AppDatabase.kt`, `DatabaseEntities.kt`, `CatalogDao.kt` — Seller, Buyer, and Cart variant tables with lossless legacy migration (`119b291`).
- **Pure-JVM Engines:**
  - `ProductVariantEngine.kt`: 100+ variants per product, multipack, bale, loose-weight, fixed-pack priority, whole-pack guard, sub-type safety (Pooja / non-edible guard).
  - `VariantMigrationAndStockHelper.kt` & `TierStockSyncHelper.kt`: Atomic single-pass variant stock deduction/restore (prevents double stock deduction) and Home-to-Shop Room quantity migration (`161fdb1`).
  - `VariantPackingEngine.kt`: Counter packing calculations with pack-scaled COGS (`effectiveSlotCostPaise`), Rupee-lock billing (`VariantBillingLock.LOCK_RUPEE`), and 23-language Brand/Size preservation (`14808dc`).
  - `TamilNaduUnitEngine.kt`, `UniversalConverterEngine.kt`, `AccountingMath.kt`, `SellerOperationsEngine.kt`, `ShopFloorPowerMath.kt`: Whole-pack enforcement, unit-safe cart conversions, exact Rupee-target gram weigh hints, and 10-slot/tier accounting.
- **UI Pickers & Matrix Editors:**
  - Seller: `SellerVariantMatrixSheet.kt` (Brand x Size Matrix, 1-tap Bale Break, custom fill-in-the-blank pack sizes with auto-suggestions), `SellerEditItemSheet.kt`, `SellerEditTierPopup.kt`.
  - Buyer: `BuyerVariantPickerSheet.kt` (adaptive 1–4 / 3-level picker, Pooja non-edible guard, exact ₹ lock, custom fill-in-the-blank quantity inputs), `SimpleVillageModeUi.kt` (auto-resolves single available shop variant automatically).

---

## 4. Offline Pure Data Sharing & High-Capacity QR Protocol Stack
- **Protocol Families:**
  - Legacy / Compact Binary: `B1` (Buyer Cart), `S1` (Seller Rate Board), `R1` (Receipt) — up to 2,000 items (`BinaryQrCodec.kt`, `BinaryQrCodecV3.kt`, `QrCodec.kt`).
  - Variant Matrix V3: `S2` (brand-dictionary shop catalog), `S2D` (10,000-SKU daily delta bitmask), `B2` (Buyer variant + mixed-item cart), `LTF` (LT-Fountain streaming) (`VariantMatrixQrCodec.kt`).
- **Fountain Streaming & Optical Reliability:**
  - `LtFountainQrCodec.kt`: Dense GF(2) repair droplets + Gauss-Jordan solver fallback (119/119 tests) for loss-tolerant multi-frame scanning (`252c3d0`, `4e89c7c`).
  - Base45 Alphanumeric QR mode, ISO margin=4, 24-frame cache (`40570d1`), `MultiFrameQrBox.kt`, `QrBitmapAsync.kt`, `QrBitmapGenerator.kt`.
  - Auto-boost sender screen brightness with clean restore & 6-second LTF stray-glance shield (`7812b5d`).
  - Optical & Camera stack: `QrScannerScreen.kt`, `ScannerCameraHelper.kt`, `ScannerOpticalMath.kt`, `ScaleBarcodeParser.kt`.
- **Zero-Trust Validation & Safety:**
  - `QrPreFilterGate.kt`, `QrFirewall.kt`, `ZeroTrustCartValidator.kt` (no silent Slot 0 fallback, `c15c3b1`).
  - Audible hazard double-beep / Pooja safety alert (`PosSoundFeedback.kt`, `40570d1`, `14808dc`).
- **Static Wall Posters & Offline Export:**
  - Category-Split static wall poster PDFs (`f77da0d`, `7392882`), `OfflineExportEngine.kt`, `UnifiedPrintSmsHubDialog.kt`, `OfflineSmsAndPrintMath.kt`.

---

## 5. Offline Voice, Phonetic Search & Tamil Mozhi-Muthal Wheel
- **Tamil/Tanglish Offline Voice & Phonetic Engine:**
  - Asset: `app/src/main/assets/tamil_tanglish_stt_v1.gz`.
  - Engines: `TamilTanglishCorpusLoader.kt`, `TamilPhoneticNormalizer.kt`, `TamilDialectLexicon.kt`, `PhoneticInvertedIndex.kt`, `OfflineVoicePosParser.kt`, `LocalVoiceAliasStore.kt`, `SmartSuggestionEngine.kt`.
  - Spoken/TTS Bridge: `BrahmiScriptBridge.kt`, `IndianSpokenNormalizer.kt`, `MpakTtsDictionaryLoader.kt`, `OfflineTtsManager.kt`, `OfflineVoicePluginContract.kt`, `OfflineVoiceHelper.kt`, `OfflineSpeechEngine.kt`, `VoiceDisambiguationSheet.kt`.
- **Mozhi-Muthal Tamil Wheel & Unified Picker:**
  - `MozhiMuthalEngine.kt`, `MozhiMuthalWheel.kt` (generic `<T>` composable supporting hardware volume-key stepping for wet-hand POS usage), `UnifiedWheelSearchPicker.kt`.

---

## 6. Seller Operations, POS, BI Analytics & Buyer Workflows
- **Seller Suite:**
  - `SellerSpeedPosScreen.kt`, `PosSlotBar.kt`, `PosWeightKeypad.kt`, `PosCheckoutSheet.kt`, `OrderPaymentReconcileDialog.kt` (multi-slot POS drafts, Park/Resume workflow).
  - `SellerScreens.kt`, `SellerPackingOverhaul.kt`, `SellerV2Screens.kt`, `SellerOpsV2Panels.kt`, `SellerOpsCrudDialogs.kt`.
  - Analytics & Staff: `FourMasterReportsScreen.kt`, `InsightsBiCanvasScreen.kt`, `OfflineBiInsightsEngine.kt`, `StaffBataAndRadarEngine.kt`, `StaffBataAndRadarUi.kt`, `HardwareSurvivalSuite.kt`, `AdminControlPanelScreen.kt`, `OfflineUserAccounts.kt`.
- **Buyer Suite:**
  - `SimpleVillageModeUi.kt`, `BuyerScreens.kt`, `BuyerV2Screens.kt`, `BuyerCartOverhaul.kt`, `BuyerRecipeAndTemplates.kt`, `BuyerBrowseOverlay.kt`, `CatalogViews.kt`, `CatalogItemCards.kt`, `CatalogFooterBar.kt`, `CatalogDialogs.kt`.

---

## 7. Multilingual 360dp Zero-Overlap & Order Organization (Commits 4, A, B, C)
- **360dp Layout Safety Standards:**
  - Two-row headers (Title + ₹ Total on Row 1; `horizontalScroll` actions on Row 2).
  - Minimum touch/glyph height `defaultMinSize(minHeight = 34.dp..36.dp)` (replaces `.height(26.dp)` clipping across Indic & RTL scripts).
  - `contentPadding = PaddingValues(bottom = 76.dp..80.dp)` on all scrollable lists/grids.
  - TopAppBar `TopBarUtilityStrip` (`96.dp` width, `38.dp` buttons) to prevent Tamil/Malayalam clipping (`cc5aefe`).
- **Completed Commits:**
  - **Commit A (`b7d76d6`):** 23-lang `OrganizerLabels` (`<=16` char chips, `<=18` char buttons), wired `⏸ Park` + `⏸ Parked` Resume/Discard bar, auto-pick single available shop variant, Seller Pack & Pay 2-row header, `Phase10MultilingualGuardTest.kt`.
  - **Commit B (`7dcf7ad` + `8bafd86`):** Shared `OrderListOrganizer.kt` (Tamil `அ-ன` base initials, JDK 17-safe Unicode combining-mark `firstGraphemeCluster()` for Indic/RTL scripts, locale `Collator`, category grouping, 5 sort modes), `OrderListOrganizerUi.kt` (`OrderOrganizerControlsBar`, `CollapsibleCategoryHeader`, `CompactBuyerCartRow`), Buyer Cart Tamil `MozhiMuthalWheelPanel` + Compact Recheck mode, `Phase10OrderOrganizerTest.kt`.
- **Next Pending Step — Commit C:**
  - Wire `OrderListOrganizer`, `OrderOrganizerControlsBar`, `MozhiMuthalWheelPanel<CounterPackingLine>`, `SellerPackFilter` (`Left` / `Packed` / `Issues` / `All`), `QTY_DESC` sort, and `CompactSellerPackRow` into `SellerScreens.kt` (Pack & Pay).
  - Replace remaining `.height(26.dp)` calls in `BuyerCartOverhaul.kt` and `SellerScreens.kt` (Expense/Waste/Inward rows) with `defaultMinSize(minHeight = 34.dp)`.
  - Add `Phase10SellerPackOrganizerTest.kt`.

---

## 8. CI/CD Quality Gates (`build-apk.yml` & `release-play-bundle.yml`)
- **Gate 0:** Pure-JVM Unit Tests (`:app:testDebugUnitTest`) — math, variant engine, LT-Fountain GF(2), BackupVault v5, 23-lang length guards, OrderListOrganizer.
- **Gate 1:** 0%-Network Security Audit (`aapt2` manifest verification).
- **Gate 2:** 16 KB Memory Page Alignment Audit (Android 15/16 ELF LOAD segments).
- **Gate 3:** Release APK Size Ceiling Audit + signed Play Store AAB & lean `arm64-v8a` / `armeabi-v7a` APKs.
