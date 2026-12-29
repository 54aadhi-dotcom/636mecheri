# 636mecheri — Master Technical Blueprint (v2.0)

## 1. Permanent System Charter (8 Unbreakable Invariants)
1. **Pure Offline Data-Sharing Only (NOT a Shopping App):** Zero online ordering, zero checkout, zero payment processing, zero UPI collection, zero delivery tracking, zero tax invoicing, zero commission, zero middlemen.
2. **Strict 0%-Network Security Forever:** Zero INTERNET, WIFI, BLUETOOTH, LOCATION, NFC, AD_ID, or telemetry permissions; CAMERA remains optional (android:required="false") for camera-less tablets and PCs.
3. **100% Pure Respective Language (Except 0-9 Numerals):** Every user-visible word (products, brands, filters, sorts, tools, lists, categories, subcategories, units, QR guidance, wheels, alphabet scrubbers, dialogs, error messages) renders strictly in the user's chosen native language.
4. **Zero Currency Conversion (Visual Identification Only):** Zero exchange rates and zero FX math. Currency symbols exist strictly for native visual recognition; any scanned Shop QR always displays that shop's own currency symbol unchanged.
5. **Invariant Internal Protocols:** Room DB IDs, enum codes (VEG_DAILY, kg), and QR binary bytes stay 100% ASCII/numeric so a seller's Shop QR decodes natively on a buyer's phone in any language.
6. **Poor-User & 2 GB Hardware Floor:** Runs smoothly on 2 GB RAM Android 7 (API 24) phones outdoors in bright sunlight, base Android APK < 3.6 MB, 200% font safety, Offline TTS guidance, and Undo protection against mis-taps.
7. **Zero Silent Feature Deletion & Zero Data Loss:** Never silently drop active tools, icons, Room tables, .m636 encrypted backups, or legacy QR codecs (C2|, M636S3:, S2:, S2D:, LTF:).
8. **Gatekeeper Before Every Edit:** Every batch stays small, passes all 40 unit tests + CI Gate 0A + Automated Anti-Garble Translation Gate + R8 release minify, and carries a 1-command git revert rollback.

## 2. Target 4-Layer Architecture (One Core -> Every OS)
- **Layer 1 (:core-domain, 100% Pure Kotlin):** CurrencyDisplayEngine (zero conversion, 0/2/3 decimals, auto LTR BiDi shield), AsciiDigitNormalizer (Arabic/Persian/Indic -> 0-9), Locale.ROOT Case Engine, UniversalScriptWheelEngine, BinaryQrCodecV3, VariantMatrixQrCodec (S2/S2D), LtFountainQrCodec (GF2).
- **Layer 2 (:core-data):** Room (2.6 -> 3.0 KMP + @Fts5 + Paging 3), Single-Language Lazy Loader (filesDir/i18n/ override -> assets/i18n/*.tsv.gz), Pluggable Regional .mpak Packs, Portable AES-256-GCM BackupVault (.m636).
- **Layer 3 (:shared-ui):** Compose Multiplatform Material 3, adaptive 320dp-1280dp layouts, Edge-to-Edge, IME safety, 200% font cap, tall-script lineHeight, 5-language RTL/BiDi, Offline TTS hooks.
- **Layer 4 (Thin Platform Shells via 7 expect/actual Bridges):** :androidApp (Play AAB/APK < 3.6 MB), :desktopApp (Linux/Windows/macOS), :iosApp, :webApp (Offline PWA, also serves HarmonyOS until native KMP matures).

## 3. Global Languages & Display-Only Currencies
- **Existing Base:** 23 Indian languages (7 already in Top 30: en, hi, bn, ur [RTL], mr, te, ta + 16 more Indian languages).
- **+21 New External World Packs (~660 KB total for UI + 1,922 items):**
  - Wave 1: zh-Hans (Mandarin + Wu), es, ar (MSA + Egyptian, RTL), fr, pt, id, ru
  - Wave 2: zh-Hant (Cantonese), de, ja, vi, tr, tl, ko
  - Wave 3: pcm (Nigerian Pidgin), sw, ha, pnb (Western Punjabi Shahmukhi, RTL), fa (RTL), am, th
- **Zero-Conversion Currency Engine:** Pure-Kotlin integer formatter supporting 0-decimal (IDR, VND, JPY, KRW, IRR, UGX, TZS, COP, XOF/XAF), 2-decimal (INR, USD, EUR, GBP, BRL, MXN, PKR, BDT, LKR, SGD, MYR, NGN, KES, EGP, SAR, AED, TRY, RUB, PHP, ETB, THB, CNY), and 3-decimal (KWD, BHD, OMR) currencies with automatic \u2066...\u2069 BiDi isolation and compact grid formatting.

## 4. Zero-Regression 7-Batch Execution Sequence
1. **Batch 1A (Play Store & Android 7-16 Core - 3 files):** AndroidManifest.xml, MainActivity.kt, qr/QrScannerScreen.kt (unlock orientation/tablets/Folds, Edge-to-Edge, nav-bar contrast, consumeWindowInsets, QrScanner safeDrawingPadding + imePadding, RoleChoiceStartScreen verticalScroll + 520dp cap, 200% font clamp, rememberSaveable dialog flags, init() on Dispatchers.IO, shopName TextOverflow.Ellipsis).
2. **Batch 1B (Tablets, Landscape & IME Safety - 6 files):** CatalogDialogs.kt landscape floor, 5 wide tablet 600dp dialog caps, verticalScroll on QuickCustomItemDialog, SimpleBackupVaultDialog, SimpleSellerRateDialog.
3. **Batch 2A (Global Engine Safety):** AsciiDigitNormalizer (9 .isDigit() sites), 151 Turkish-I Locale.ROOT fixes, Locale.US formatting fixes, OfflineTtsManager global TTS fallback, 11 tall-script lineHeight fixes.
4. **Batch 2B (Pure Native & Anti-Garble Cleanup):** india_bilingual_en default false, 173 hardcoded English lines + 71 duplicate biText + 8 raw e.message errors + AutoSuggestCatalog + NON-EDIBLE warnings, clean all 11 ui_*.tsv.gz packs (remove @-garbles & 28 shopping/UPI keys), hide live Seller UPI inputs, add Python CI Anti-Garble Gate, verify signed Play .aab.
5. **Batch 3A (Zero-Conversion Currency Engine + Universal Script Wheel):** CurrencyDisplayEngine, migrate 213 hardcoded Rupee symbols in sub-batches, MozhiMuthalEngine v2 (Indic, 5 RTL, Thai, Korean, Amharic, CJK fallback), 68 RTL arrows, 5 fraction badges.
6. **Batch 3B (+21 Top 30 World Language Packs):** 3 CI-verified waves + filesDir/i18n/ external pack override.
7. **Batch 4 (Hyper-Scale 10,000+ x 100+) -> Batch 5-6 (KMP Multi-OS):** Room v5->v6 migration (remove 9,999 ID ceiling), on-demand Shop QR, MultiFrameQrBox Slow/Fast toggle, SAF regional .mpak import, then isolated kmp-foundation branch after Android Play Store v1 is live.
