# 636mecheri — Complete 100% Offline Master Blueprint & Engineering Backup

**Project:** `636mecheri` (`com.mecheri636.offline`)  
**Repository:** `54aadhi-dotcom/636mecheri` (Public)  
**Baseline Release:** `v2.1.0-offline` (Tag: `v2.1.0`, `versionCode 6` on `main` — keep untouched during dev)  
**Active Dev Branches:** `v2.1.1-dev` / `v2.2-dev`  
**Target OS Range:** Android 7.0 (API 24) through Android 17 (API 37)  
**Core Mandate:** Strict 0-bit network manifest, Room DB Schema v3 stability (Stages 1–3), bilingual/multi-language clarity, budget-phone reliability, and peak-hour shop-floor speed.

---

## 0. Fresh-Chat Handoff Prompt (Copy-Paste Into Any New Chat)

Attach `docs/MASTER_BLUEPRINT.md` + `full_app_code.txt` in a fresh chat and paste:

    Read the attached MASTER_BLUEPRINT.md and full_app_code.txt.
    Follow all strict rules:
    1. 0%-network manifest (CAMERA + USE_BIOMETRIC only; aapt2 verified).
    2. Preserve Room DB Schema v3 across Stages 1-3.
    3. Android 7 (API 24) to Android 17 (API 37) zero-crash guards.
    4. Short, self-contained Termux commands (20-45 lines max) with OK_ checks.
    5. Leave live main (v2.1.0-offline) untouched; work on dev branch.
    Continue from: [Stage 1 / Checkpoint A].

---

## 1. Non-Negotiable Architecture & Android 7–17 Zero-Crash Shield

### 1.1 Strict 0-Bit Network Manifest
* **Allowed Permissions:** `CAMERA` and `USE_BIOMETRIC` only.
* **Explicitly Stripped (`tools:node="remove"`):** `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `BLUETOOTH`, `BLUETOOTH_ADMIN`, `BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`, `NFC`, `SEND_SMS`, `READ_CONTACTS`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `VIBRATE`, `SYSTEM_ALERT_WINDOW`, `AD_ID`.
* **CI Enforcement:** `aapt2 dump permissions` gate in `.github/workflows/build-apk.yml` must remain Green on every release.

### 1.2 Universal Android 7 (API 24) to Android 17 (API 37) Safety Rules
1. **16 KB Memory Page Alignment (Android 15–17):** Use CameraX 1.5.x+ (always wrap `ProcessCameraProvider.getInstance()` in `try/catch` for legacy camera quirks) + **Pure-Java ZXing (`com.google.zxing:core`, ~500 KB, zero `.so` files)**. Keep `armeabi-v7a` intact so 32-bit older Indian budget phones run the exact same APK. Never use unbundled ML Kit (requires Play Services online model download).
2. **Frosted Blur Guard:** Apply `Modifier.blur()` strictly when `Build.VERSION.SDK_INT >= 31 && radius > 0.dp && !isLowRamDevice`. On Android 7–11 and low-RAM phones, render a crisp 60 fps translucent dark scrim (`alpha = 0.72f`) with card elevation.
3. **Pure Compose `Canvas` Sliders:** Draw all vertical and horizontal pill sliders in Jetpack Compose `Canvas` + `pointerInput` (zero inconsistent OEM SeekBar dependencies).
4. **Permission-Free Haptics:** Use `LocalHapticFeedback` + `View.performHapticFeedback(CLOCK_TICK / LONG_PRESS)` — works API 24–37 with zero `VIBRATE` permission and no API 26 `VibrationEffect` crash on Android 7.
5. **Mandatory Edge-to-Edge & Predictive Back:** Use `enableEdgeToEdge()`, dynamic `WindowInsets.systemBars`, `displayCutout`, and `imePadding()`, add `24 dp` horizontal gesture guards against system Back swipes, wire `BackHandler` on all mini popups (Android 16/17 Predictive Back), and use `BoxWithConstraints` + responsive weights for foldables, tablets, and `1.3x` accessibility font scaling.
6. **API 24 Safe Time & Date:** Use `Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata"))` natively instead of `java.time.LocalDate` to prevent `NoClassDefFoundError` on Android 7.0/7.1 without desugaring.
7. **In-App Overlays Only:** Build all Control Center panels and long-press mini popups as pure Compose overlays (`Box` + animated scale/alpha) — never `SYSTEM_ALERT_WINDOW`, preventing MIUI/Vivo/Oppo blocking.

---

## 2. Redesigned Critical Core & All 24 Prompts Audit (P1–P24 + CI Tests)

### 2.1 Accounting, Stock & CI Test Core (`v2.1.1-critical`)
* **CI Safety Gate (`./gradlew testDebugUnitTest`):** Add pure-JVM unit tests (no `android.util.*` dependencies) in `.github/workflows/build-apk.yml` before `assembleRelease`, covering expense edit/delete Z-Report sync, Udhaar delta math, IST midnight rollover, and `QrCodec` zip-bomb/malformed-token fuzzing. Also set `retention-days: 7` on GitHub Actions artifact uploads to stay safely under the 500 MB free cap.
* **P1 (Redesigned) — Atomic Expense Sync Preserving `is_cash`:** Keep Room DB Schema v3. Inside `@Transaction` for `editExpenseEntry()` and `deleteExpenseEntry()`, match `shop_expenses` by `epoch_ms = created_at AND amount_paise = oldAmount` and update/delete by primary key `expense_id` **only when `matches.size == 1`**, preserving `shop_expenses.is_cash` so UPI/bank rent expenses never corrupt physical Cash Drawer Z-Reports. Add an explicit `Cash / UPI` toggle on new expense entries.
* **P2 — Atomic Void `order_count` Decrement:** Inside `voidOrderAtomically()`, filter non-misc items (`productId > 0`) and group quantities per `productId` before updating `order_count = MAX(0, order_count - 1)` alongside restoring `stock_qty_milli` and recalculating `stock_status`.
* **P3 (Redesigned) — Full Bill Payment Edit & Udhaar Reconciliation:**
  * In `EditOrderPaymentDialog`, allow selecting/attaching a customer when switching a walk-in bill (`customerId == 0L`) to `UDHAAR` (eliminates ghost Udhaar).
  * Expose `varianceReason` (`SHORT_CASH`, `FAKE_UPI`, `DISCOUNT_GIVEN`, `NONE`) on split/partial payments.
  * Warn on overpayments (`cash + upi > totalPaise`) instead of silently clamping variance to 0.
  * Inside `@Transaction`, update `seller_orders` (`customer_id`, `buyer_alias`, `payment_mode`, `cash_paise`, `upi_paise`, `collected_paise`, `variance_paise`, `variance_reason`, `payment_status`), set `PAID` only when `collectedPaise >= totalPaise && mode != UDHAAR`, apply exact signed `customer_udhaar.balance_paise` delta without zero-floor masking, and warn if editing a bill from an already Z-reported day.
* **P4 (Redesigned) — Weighted-Average Safe Stock Inward Recompute:** On stock inward edit/delete inside `@Transaction`, recompute weighted-average `cost_price_paise` across active inward entries covering current on-hand stock — honoring newer manual Morning Rate edits and never snapping blindly to a single `LIMIT 1` row.
* **P5 (Redesigned) — Soft Warning + 1-Tap "Force Sell" `strictStockMode` & Low-Stock Badges:** Wire `strictStockMode` in `AdminControlPanelScreen`. Track aggregate reserved quantities across open POS slots, skip uninitialized zero-stock legacy items unless opted in, and display a clear warning banner + **1-tap "Force Sell"** override instead of hard-blocking checkout over 30g scale drift. Show color-coded low-stock badges on POS cards during billing.
* **P6 & P7 — Configurable Evening Discount & Full `ShopFeatureConfig` Wiring:**
  * Replace hardcoded 20% evening discount with `eveningDiscountPercent` (clamped `1..90%`) in both preview and `completePosCheckout()`, logging the applied percentage in receipt/audit note.
  * Auto-reset `eveningModeOn = false` when `eveningModeEnabled` is turned OFF or on IST midnight rollover.
  * Auto-reset active `pane` to `0` if `morningRateSweepEnabled` is turned OFF.
  * Never hide Udhaar completely if customers carry unpaid `balancePaise > 0` — switch to repayment-only view instead.
  * Validate custom tare/Kooru presets `> 0` before rendering buttons.
  * Enforce `soundFeedbackEnabled` inside the `PosSoundFeedback` singleton itself so no call site bypasses mute.
* **P8 (Redesigned) — Dynamic IST Midnight Rollover, SQLite `SUM(...)` Profit & X-Report:** Replace 200-row truncated flows in `profitReport` with indexed SQLite `SUM(...)` aggregate queries bounded by a reactive IST day key (`Calendar` `Asia/Kolkata`, refreshed on `ON_RESUME` + lightweight midnight coroutine alarm). Add `Today / Yesterday / 7 Days` view chips and a read-only **Mid-Shift X-Report** card.

### 2.2 Security, Privacy & Backup Hardening (P15–P18)
* **P15 (Redesigned) — Complete Staff Lock Hardening:** Gate `onSaveUpi` (Tab 1 `SellerLiveBoardQrScreen`), `onSellerToggleEnable`, and `onSellerBulkCategory` behind `if (adminLocked) adminOpen = true else ...` with subtle lock badges so locked staff cannot swap the shop's UPI VPA or hide items.
* **P16 (Redesigned) — Draft-Safe Auto-Dismiss on Lock:** `LaunchedEffect(isLocked, adminLocked)` saves any open `editItem` values to a temporary draft before dismissing `editItem`, root modals, child-screen dialogs, and `activeScanner` on timeout or Triple-Tap Panic Lock.
* **Corner "Eye Privacy Veil":** 1-tap toggle masking `Cost Rs`, `Margin`, `Net Profit`, and `Udhaar Totals` behind `****` across all screens while showing the phone to a buyer or supplier.
* **P17 (Redesigned) — WAL-Checkpointed Streaming `BackupVault`:** Run `PRAGMA wal_checkpoint(TRUNCATE)` and stream SQLite through AES-GCM `CipherOutputStream` / `CipherInputStream` (eliminating single-`ByteArray` RAM spikes and live WAL corruption). Zero out key/buffer arrays and `PBEKeySpec` char arrays in `finally` blocks, set `FLAG_SECURE`, and clear `vaultPass` only on success or screen exit (not on a typo). *(Known OS limit: Android ART GC compaction and third-party keyboard IME caches cannot be wiped from user space.)*
* **P18 (Redesigned) — Kernel Socket Self-Test (`192.0.2.1:80`):** Test raw TCP `Socket().connect` and UDP `DatagramSocket().send` on `Dispatchers.IO` with a strict `400 ms` timeout (treating `SocketTimeoutException` explicitly as **FAIL**), inspecting `ErrnoException.errno` (`EACCES` / `EPERM`) + `SecurityException`. Display a clear RFC 5737 local self-test notice for firewall users.

### 2.3 Startup, Performance, Touch & Custom Icons (P19, P20, P22, P23, P24)
* **P19 — Version-Guarded IO Startup Hydration:** Store an integer `metadata_version` preference so `hydrateMasterMetadataV3()` executes on `Dispatchers.IO` only when metadata changes (preventing stale future fixes while eliminating cold-start WAL writes), guarded by a brief first-launch seeding state to prevent empty-screen flashes.
* **P20 — Debounced Suggestion Refresh:** Remove redundant `refreshSuggestionScores()` from `setSellerItemEnabled()`, keep immediate refresh on checkout/void/receipt-scan, and debounce rapid calls with a single cancellable `Job`.
* **P22 — Unified `DAY_1_STAPLE_IDS` + Pin-Safe Top-12:** Unify `DAY_1_STAPLE_IDS` with `SmartSuggestionEngine.rankSuggestions(...)`, always pad to 12 from enabled items, and add an optional **"Pin Top-12 Order"** toggle so cashiers never lose muscle memory mid-shift.
* **P23 — Scroll-Safe `touchHoldSlideScrub`:** Add `requireHoldBeforeScrub: Boolean` (320 ms long-press haptic before horizontal scrubbing on seller price labels), `1.5x touchSlop` vertical forgiveness for moving market hands, an active scrub pill cue, and a **5-second Undo snackbar** on release.
* **P24 — R8-Safe Native Custom Product Icons (`10001+`):** Store a separate visual `iconShape` independent of product filter category (`VEG`, `BEAN`, `TUBER`, `GREEN`, `FRUIT`, `SPICE`, `SNACK`, `CUSTOM`) mapped via compile-time `when` to `ShapeCanvasIcon` (zero R8 `getIdentifier()` stripping, never placing a Tomato picture on Jaggery/Dal).

---

## 3. Single-Scan Unified Binary QR (`B1/S1/R1`), Atomic Sync & Optical Engine (P9–P14, P21)

### 3.1 4-Stage Binary Optical Pipeline (All Data in 1 Single Scan)
1. **Bit-Packed Binary Fields:** 10-digit Indian mobile number packed into **5 bytes** (40-bit unsigned integer, since $9{,}999{,}999{,}999 < 2^{34}$); sorted **Delta-VarInt** product IDs (1 byte/item); quantized weights (`10g` ticks) & prices (`Rs 0.50` / `Rs 1` VarInts); `Grade (2 bits) + StockStatus (2 bits) + Flags (4 bits)` in 1 byte.
2. **2 KB Pre-Shared Static Zlib Dictionary (`Deflater.setDictionary()`):** Bundled Tamil/English market terms, UPI handles (`@oksbi`, `@okaxis`, `@ybl`), and Mecheri/Salem landmarks (+20%–35% compression on short payloads).
3. **RFC 9285 Base45 (ISO Alphanumeric Mode):** Packs 2 bytes into 3 Alphanumeric chars (~22% denser than Base64).
4. **Hard Optical Ceiling (`<= QR Version 14`):**
   * `B1` Buyer Unified Card (Name + Mobile + Area + Lang + 30–50 Cart Items): **QR Version 7–9** (`45x45` to `53x53`), scans in `< 150 ms` on budget phones.
   * `S1` Seller Unified Board (Shop + Mobile + Area + UPI + Lang + 100 Items): **QR Version 11** (`61x61`), single scan.
   * `R1` Verified Receipt + Sync (Shop + Bill # + Timestamp + Payment + 25 Items + Udhaar + Hash): **QR Version 6** (`41x41`).
   * Auto-escalates to 2 frames only when ultra-large catalogs physically exceed ~440 compressed bytes.
5. **Security & Backward Compatibility:** Buyer privacy switch (`Include Name & Mobile in Cart QR`), `CRC-16` prefix, **64 KB (`65_536` bytes) streaming `Inflater` zip-bomb cap + `inflater.end()` in `finally`** (P14), safe `.getOrNull()` / `.toIntOrNull()` / `.toLongOrNull()` parsing (P14), per-line fault isolation on shop boards, non-destructive LWW upsert, and full backward compatibility with legacy `C2|` / `M636` QRs.

### 3.2 One Scan -> Atomic Room `@Transaction` Sync Bus (< 15 ms)
* **Seller scans `B1`:** Loads Counter Packing/POS cart + auto-matches customer in `customer_udhaar` by normalized 10-digit mobile (surfacing live pending due with zero duplicates) + binds mobile to Offline SMS/WhatsApp Share Hub + sets buyer's language for `Bill` Flip View + updates `SmartSuggestionEngine`.
* **Buyer scans `S1`:** Upserts Saved Shop (Name, Area, Mobile, UPI VPA) + hydrates prices/grades/stock in buyer's own selected language (zero extra QR bytes) + refreshes Multi-Shop Compare, `Rs -> Weight`, 7-day price trends, and Cart/Template re-pricing.
* **Buyer scans `R1` (P13):** Saves readable bilingual receipt (falling back to `"Custom #10001"` for unknown custom items) + delimiter-bounded product IDs (`|ids:1,3,14|`) preventing substring false positives (`Sweet Potato` vs `Potato`), updates buyer Udhaar balance, and increments Monthly Household Budget analytics.

### 3.3 Flicker-Free Low-RAM QR Rendering & Controls (P9, P10, P11, P12, P21)
* **P21 (Redesigned):** `rememberAsyncQrBitmap(content, sizePx)` on `Dispatchers.Default` rendering **`RGB_565` at `512px`** (~0.5 MB/bitmap) in a **4-entry `LruCache` (~2 MB max instead of 16.6 MB)** keyed by `"${content.hashCode()}_${content.length}_$sizePx"`, retaining the previous bitmap while the next renders (zero white flicker).
* **P10:** Scope `sellerShopBoardQrFrames` with `SharingStarted.WhileSubscribed(2_000)` + `debounce(150L)` so Zlib+Base45 encoding pauses off Tab 1.
* **P11:** Compact `36 dp` multi-frame control bar (`Prev | Pause/Auto | Next | 1.2s/2.0s`) on `SellerLiveBoardQrScreen` and `BatterySosRelayPanel` with clamped `frameIndex` and a **45-second auto-resume timer** on Pause.
* **P9 (Redesigned):** Gate Buyer Cart QR compression strictly on **UTF-8 byte count (`<= 380 bytes`)** rather than `.length <= 480`, with a `"Multi-Frame (v2.1+ Shop)"` badge and 1-tap **"Split into 2 Plain QRs"** legacy fallback.
* **P12:** Dual toggle in `BatterySosRelayPanel`: **"Fast SOS (Top 25 — 1 Frame)"** vs. **"Full Shop Board (All Priced Items + Grade/Stock)"**, parsing both 2-part and 3-part tokens safely.

---

## 4. Multi-Camera Sensor Switching, Peak-Hour Accelerators & Hardware-Damage Survival

### 4.1 4-Layer Seamless Multi-Camera Switching (0 New Permissions, 120–250 ms Rebind)
1. **Direct Sensor Discovery (`Camera2CameraInfo`):** Caches accessible Rear Main (`1x`), Ultrawide (`0.6x`), Macro (`<= 5 cm` focus), Telephoto (`2x+`), and Front lenses into a dynamic 1-tap HUD pill strip (zero dead buttons).
2. **Logical Zoom-Bridge Bypass:** Uses `cameraControl.setZoomRatio(minZoomRatio < 1.0f)` and `2x/3x` to route through undamaged Ultrawide/Telephoto physical sensors even on OEM ROMs that lock individual physical camera IDs.
3. **Front-Camera Tabletop Kiosk Mode + Screen Ring-Light:** Lay phone screen-up as a flatbed scanner if rear glass is shattered; toggling Flash illuminates a `95%` window-brightness white frame around the preview (zero front LED required). Keeps preview mirrored for eyes while feeding raw unmirrored `Y`-plane bytes to ZXing (with flip fallback).
4. **Persistent Last-Working-Lens Memory + Crash/Black-Frame Watchdog:** Saves the chosen working lens to `SharedPreferences` so rush-hour scans boot straight into it with 0 lag. Auto-prompts/switches to `Front`/`Wide` if a lens throws `CameraAccessException` or stays black/blurred for `> 2.5s`.

### 4.2 7 Peak-Hour Zero-Lag Scanner Accelerators
1. **Continuous Burst-Queue Multi-Slot Scanning:** Keep camera open during rush hour — scan Buyer #1 (auto-parks Slot 1) -> Buyer #2 (Slot 2) -> Buyer #3 (Slot 3) without camera restart lag.
2. **60% Center-ROI Crop First:** Cuts pixel work by 64% (3x faster on 2 GB RAM phones) and ignores counter UPI stickers; falls back to full frame every 3rd frame.
3. **Auto-Zoom Assist:** Auto-steps zoom (`1.0x -> 1.8x -> 2.5x`) when QR finder squares occupy `< 18%` of frame width.
4. **Glare-Adaptive Exposure Bracketing & Inversion:** Steps `-1 EV -> -2 EV -> 0 EV` every `900 ms` against noon sun glare, enables `DecodeHintType.ALSO_INVERTED` for forced dark-mode screens, and boosts sender `WindowManager.LayoutParams.screenBrightness = 0.95f` (zero `WRITE_SETTINGS` permission).
5. **Pre-Allocated Zero-GC `Y`-Plane Luminance Buffer:** Direct `imageProxy.planes[0]` -> `PlanarYUVLuminanceSource` + warm `MultiFormatReader` + `640x480` cap when `ActivityManager.isLowRamDevice` is true.
6. **40C Thermal Shield:** Caps `ImageAnalysis` to `12–15 fps` (slashes heat/battery >50%) + 20-second idle auto-pause ("Tap to Resume").
7. **Gallery / Screenshot QR Fallback:** 1-tap `From Image` via zero-permission `ACTION_OPEN_DOCUMENT` if every camera lens on the phone is dead.

### 4.3 Total Hardware-Damage Survival Suite
* **Cracked Lower Touchscreen:** 1-tap **`180-Degree Screen Flip`** (`SCREEN_ORIENTATION_REVERSE_PORTRAIT`) + **`Safe-Inset Mode`** (`16–48 dp` edge padding dodging cracked/ghost-touch strips).
* **Broken Speaker / Street Noise:** **`Edge Flash Alerts`** (`180 ms` full-screen Green/Blue/Amber border strobe) + distinct haptic checkout rhythms.
* **Broken Power Button:** **`OLED Dim Curtain`** (`#000000` double-tap-to-wake shield).
* **Dying Battery (`< 5%`):** 1-tap **Emergency Handoff** (delta backup + SOS Shop QR + 1-SMS Closing Summary to Owner).

---

## 5. Peak-Hour "What-If" Contingency Shield

### 5.1 Automatic 6-Stage QR Pre-Filter Gate (< 5 ms Before Touching Data)
1. **Noise & Clutter Filter:** Silently ignores counter GPay/PhonePe stickers, retail barcodes, and URLs lacking `636mecheri` magic headers (`B1`, `S1`, `R1`, `C2|`, `M636`).
2. **Role/Mode Whitelist:** Counter Packing rejects Shop Board/Receipt QRs with a non-blocking 1.5s toast and keeps scanning.
3. **Duplicate Scan Shield:** 60-second in-memory cache of the last 5 payload hashes prevents accidental duplicate orders.
4. **Different-Customer Collision Guard:** Never overwrites an active non-empty packing session — auto-parks incoming Customer B into the next free slot (`Slot 2`) with a name/count badge and 1-tap `Undo / Discard`.
5. **Wrong-Shop & Stale-Cart Filter:** Checks `shopId` and `createdAt`; flags rate changes (`Rs 240 -> Rs 265`) with 1-tap `Apply Live Rates` or `Honor Cart Rates`.
6. **Multi-Frame Cross-Talk Lock:** 2-byte `sessionId` prevents adjacent buyers' multi-frame QRs from merging + 50% Center-ROI crowd priority.

### 5.2 Buyer Confusion, Payment & Phone Interrupt Defenses
* **Wrong Cart Already Scanned:** Live editable packing rows + *Ordered vs. Packed* diff receipts; **1-tap `Void & Clone to POS`** (atomically voids wrong bill and reloads all lines for a 5-second fix); **1-tap `kg <-> Rs` flip**; **Instant `Budget-Trim` mode** (uncheck items against available cash); **Auto-Split Unavailable Items** (`Skip All` / `Swap Substitute`); **Hold/Park Slots 1–5**; **Visual 3-Item Preview** confirmation.
* **Pricing & Checkout Safeguards:** **Fat-Finger Sanity Guard** (soft warning on `> 5x` price or `> 25 kg` / `> Rs 5,000` retail line), centered packing tolerance chips (`-40g, -20g, +20g, +40g, +60g`), sticky colored **`TARE`** badge, **Dynamic UPI QR (`tn=Bill#X`)** + explicit `UPI Verified` / `FAKE_UPI` logging, 1-tap tender switch on UPI bank hangs, **1.5-second idempotent checkout UUID lock** (prevents double-tap bills), **`Last Bill` Tendered Recall** (`Given Rs 500, Returned Rs 363`), Udhaar disambiguation by **`Name + Area + Last 4 Mobile`**.
* **Interrupt & OS Safeguards:** **Auto-Persisted POS & Packing Drafts** on every tap (survives incoming calls & 0% battery shutoffs with `"Resume unfinished bill?"`), **Storage Space Guard (`< 150 MB` warning + temp cache auto-purge)**, and **Offline Monotonic Clock-Drift & Date-Reset Shield** (detects backward or `> 30`-day clock jumps on no-SIM phones before saving bills).

---

## 6. Non-Clipped Sheets, Universal Auto-Suggestions (~36 Blanks) & 10-Stop Dual-Axis Sliders

### 6.1 Non-Clipped Edit Sheets (Fixes Cut-Off Dialogs Like `Potato`)
* Replace cramped `AlertDialog` windows (where open keypad hides `Grade`, `Cancel`, `Save`) with `imePadding()`-aware `ModalBottomSheet` / `Dialog(decorFitsSystemWindows = false)` with pinned action bars and native `ImeAction.Next` / `ImeAction.Done`.

### 6.2 Universal Offline Auto-Suggestions (All ~36 Seller & Buyer Blanks, Zero Schema Change)
* One reusable `SmartSuggestTextField` composable + static bilingual `AutoSuggestCatalog` + distinct live SQLite history ranked: **1) Live DB History -> 2) Live Computed Math (`+15%/+20% Margin`, `Auto COGS`, `Exact Cash`, `Yesterday Closing Float`, `Clear Full Due`) -> 3) Context Bilingual Presets (`@oksbi/@okaxis/@ybl`, `Salem Mandi`, `Mecheri Bus Stand`, `Naatu`, `Daily Veg`, `Sambar`)**.
* Rendered as a compact 1-line horizontal 1-tap chip strip (zero keyboard focus theft) or non-focusable dropdown.
* **Strict Security Exclusions:** NEVER attach auto-suggestions or sliders to **AppLock PIN/Pattern** or **Backup Vault Passphrase**.

### 6.3 10-Stop (`10, 20, 30, 40, 50, 60, 70, 80, 90, 100%`) Dual-Axis Pill Sliders
* **Keyboard-Only Popup Gate:** Visible strictly when `isFocused && WindowInsets.ime.getBottom(density) > 0` (plus a small manual `"Sliders"` header toggle fallback for floating keyboards and hardware HID scanners that report `ime = 0`).
* **Non-Destructive Decimal Rule:** Text box `String` stays the sole source of truth — focusing a box (e.g., `Cost Rs/kg = 18.11`) positions the slider visually without overwriting the text until the user actively drags or taps `- / +`.
* **Physics:** 9 subtle detent dots along thick Android Settings capsule tracks, crisp micro-haptic tick within `+/- 2%` of each `10%` stop, `- / +` fine end-caps, double-tap reset, and `24 dp` horizontal edge guards.
* **7 Control Patterns:**
  1. Thick Horizontal Capsule Pill Slider (bounded numeric blanks).
  2. Discrete Stepped Tick Slider (standard market weights/rupees).
  3. Linked `Cash <-> UPI` Balance Slider (with **"Unlock Exact"** toggle for bargains/partial/Udhaar bills).
  4. Centered Zero-Offset Slider (`+/- 200g` packing, `+/- Rs 50` rates, Z-Report cash variance).
  5. Infinite Horizontal Ruler (unbounded Udhaar/Z-Report/Monthly Budget, step-capped against fling corruption).
  6. Vertical Pill Slider (Control Center style — zero Back-swipe conflict).
  7. Horizontal Text Pill-Carousel + **`Up / Down` Field-Jump Steppers** (modeled on `1/2` footer pills, safely wired via Compose `FocusManager.moveFocus()`).
* **10 Core `10%–100%` Slider Targets:** Seller Margin Dial (`Cost -> Selling Rs`), Evening Clearance (`10%–90%`), Udhaar Repayment Share, Split `Cash <-> UPI`, Waste `%` of Stock, Bulk Offer Discount, Catalog/History Fast-Scrub, UI Text Scale (`80%–150%`), QR Sunlight Brightness (`50%–100%`), Buyer Budget Alert & Sound/Haptic Level.

---

## 7. 636mecheri Control Center Overlay, Long-Press Mini Popups & 12 Shop-Floor Power Tools

### 7.1 Built-In Control Center Overlay (MIUI/HyperOS Inspired)
* **2 Top Hero Tiles:** Seller (`Shop Open / Evening Mode` + `Speed POS`); Buyer (`Active Shop Switcher` + `Instant QR Scanner`).
* **2x2 Live Pulse Widget:** Seller (`Today / Yesterday` live sales & net cash, auto-blurred under Staff Lock); Buyer (Active Cart + Monthly Budget `%`).
* **2 Tall Vertical Pill Sliders:** `QR Brightness (10%–100%)` + `UI Text Scale (80%–150%)` or `Sound/Haptic Level`.
* **Customizable Circular Toggle Grid + Bottom `Edit` Pill:** Torch/Flashlight (existing `CAMERA` perm), OLED Pitch-Black Battery Saver, Noon Sunlight High-Contrast Mode, `strictStockMode`, Sound Mute, Lock Now, Left/Right-Hand Mirror, `180-Degree Screen Flip`, Eye Privacy Veil, Language Flip, Practice Sandbox, Note-Counter Z-Report.

### 7.2 9 Long-Press Mini-View Settings Popups (320 ms Haptic, Zero Screen-Switching)
1. **Seller Product Card:** Twin vertical `Selling Rs` + `Stock kg` bars + Grade/Stock circles.
2. **Buyer Product Card:** Multi-shop price peek + weight/budget slider to add directly to cart.
3. **Language Pill:** Top 3 pinned languages + 1-tap `Counter Flip Language`.
4. **Evening Mode Chip:** `10%–90%` slider + Perishables-Only toggle.
5. **QR / Brightness Icon:** Vertical QR brightness bar + `1.2s/2.0s` speed + Pause/Auto.
6. **Cart Pill (`Cart Rs 0.00`):** Save Template, Clear Held, Budget Alert %, Jump to QR.
7. **`0% Net` Shield Tab:** Live 0%-Net proof badge, Lock App Now, Quick Backup.
8. **POS Cash / UPI / Total:** Instant Cash Change-Return (`Rs 50/100/200/500 -> Return Rs X`) or Split Ratio.
9. **POS Tare / Kooru Buttons:** Inline preset sliders (PIN-gated when `adminLocked`).

### 7.3 12 Extra 100% Offline Power Tools
1. Instant **Cash Change-Return Calculator** with exact Indian note breakdown (`Rs 200 + 100 + 50 + 10 + 2 + 1`).
2. **Note-Denomination Cash Drawer Counter** (`Rs 500/200/100/50/20/10/Coins`) for 15-second Z-Report tally.
3. **Morning Mandi Reorder Planner** (SQLite auto-buying checklist from yesterday's sales + low stock + waste %).
4. **7-Day Local Price Sparklines & Trend Badges** (`+Rs 10` / `-Rs 5`).
5. **Pure `#000000` OLED Battery Saver (`<15%` Auto-Lite Guardian)** & **Noon Sunlight High-Contrast Mode**.
6. **Left/Right-Hand Thumb-Zone Mirroring** + **3-Stop Visual Density Dial** (`Compact / Standard / Giant Elder-Friendly`).
7. **1-Tap Festival & Meal Combo Kits** (`Sambar`, `Rasam`, `Pongal`, `Biryani`, `Weekly Home Box`).
8. **Multi-Shop "Best Split-Cart" Optimizer** (Buyer compares 1 cheapest shop vs. splitting across 2 shops).
9. **Hardware Volume-Button Slider Driving** (wet/vegetable-stained hand control) + **Pull-Down Search & Command Palette**.
10. **Haptic Checkout Signatures** + **4-Second Undo Toast Pill** on all mini-popup edits.
11. **Zero-Risk Practice / Training Sandbox Mode** (in-memory isolated counter for new staff/beginners).
12. **Offline Paperless Loyalty Stamp Card** (verified signed receipt QR tokens, zero cloud/phone numbers).

---

## 8. 11-Mode Multi-Language Engine & Offline Audio

* **11 Modes (~25 KB total, zero DB migration):**
  * **6 Original:** Tamil, English, Hindi, Telugu, Kannada, Malayalam.
  * **5 Mixed (Bilingual + English):** Tamil+English, Hindi+English, Telugu+English, Kannada+English, Malayalam+English.
  * **Optional Border-Town Custom Pair:** Tamil+Telugu, Tamil+Kannada, Tamil+Malayalam, Tamil+Hindi.
* **Zero-Byte Cross-Language QR Sync:** Compact `productId`s translate automatically into any buyer's native language with 0 extra QR bytes.
* **1-Tap Counter Flip Language (`Bill` & SMS):** Show/send receipt in the buyer's language without altering the seller's UI language.
* **Offline Phonetic Cross-Script Search:** Typing `"thakkali"`, `"vengayam"`, `"pyaz"`, `"ullipaya"`, `"eerulli"` matches across all 6 languages; per-script adaptive `lineHeight` prevents clipping; built-in offline bilingual market word strip removes Gboard cloud dependency.
* **Offline `Read Aloud` TTS + Tone Fallback:** Verify `voice.isNetworkConnectionRequired == false` and `KEY_FEATURE_NETWORK_SYNTHESIS = "false"`; fall back cleanly to local `AudioTrack` / `ToneGenerator` chimes if no offline voice pack is installed.

---

## 9. Unified 100% Offline Print, PDF/HTML/PNG & Zero-Permission SMS/WhatsApp Hub

### 9.1 Offline Print & Document Suite (0 New Permissions)
* **Dual PDF Engine:** 1-Tap **Auto-Named Direct Save PDF** (`android.graphics.pdf.PdfDocument` + SAF, zero print-spooler lag) AND Android **`PrintManager` ("Save as PDF")**.
* **Printer & Paper Scaling + `Ink-Saver B&W Mode`:** `A4 Standard (210 x 297 mm)`, `A5 Half-Sheet (2 bills/page)`, `80mm Thermal`, `58mm Thermal`; strips shaded fills to `#000000` on `#FFFFFF` for laser/thermal/dot-matrix printers.
* **7 Ready Templates:** Bill Receipt PDF, 1-Page Daily Closing Z-Report & Staff Handover PDF, 1-Page Customer Udhaar Mini-Passbook (PDF + `.html`), A4 Bilingual Shop Rate Poster PDF, A4 Cut-Out Shelf Price Tags (12–16/page), 1-Page Paper Disaster-Recovery Sheet (Shop Profile + UPI + recovery QRs), and High-Contrast **Receipt PNG Card** (Gallery save).
* **Self-Contained Offline `.html` Dossiers:** Interactive 1-file Shop Catalog mini-app, Monthly Seller CA Ledger Workbook (`CSV + HTML`), Monthly Buyer Household Spend Dossier, Buyer Multi-Shop Price Comparison Sheet + local **Storage Hygiene Meter** (`Documents/636mecheri/`) with temp-cache auto-purge.

### 9.2 Zero-Permission Offline SMS & Messaging Hub
* **Direct Offline SMS (`Intent.ACTION_SENDTO`, `smsto:`):** **0 `SEND_SMS` / `READ_CONTACTS` / `INTERNET` permissions.** Delivers instantly on SIM with data OFF; saves draft/queue in Airplane Mode; native Dual-SIM; safe `ActivityNotFoundException` fallback to Clipboard copy on Wi-Fi-only tablets.
* **3-Mode Smart SMS Formatter + Live Segment Meter:**
  1. `1-SMS Saver (<= 160 chars, pure GSM-7)`: Replaces rupee symbol with `Rs.`, strips emojis -> 1 SMS credit.
  2. `Tanglish / Phonetic 1-SMS (<= 160 chars, GSM-7)`: Tamil words in English letters -> 1 SMS credit.
  3. `Native Script`: Full Tamil/Hindi/Telugu/Kannada/Malayalam with live UCS-2 segment meter (`67–70 chars/SMS`).
  * Appends a **4-char offline tamper hash (`#A7F2`)** verifiable against local SQLite.
* **12 Offline SMS Workflows:** Walk-in keypad-phone receipts, Udhaar `+Due / -Repay` confirmations, Staff -> Owner Daily Z-Report SMS, Morning Top-10 Rate broadcast, Void/Refund proof, Text-only UPI footer, Order-Ready pickup SMS, Low-Stock mandi reorder SMS, Buyer-language override, Buyer Family Shopping List SMS, Buyer Monthly Spend Recap SMS, and Zero-Permission Contact Picker (`ACTION_PICK` temp URI).
* **Zero-Permission Companion Channels:**
  * **WhatsApp Outbox Share (`Intent.ACTION_SEND` + `FileProvider`):** Works even in Airplane Mode (queues locally in WhatsApp with clock icon, auto-sends once internet returns). Skip online-only `wa.me` links and `upi://` deep links in 0%-net mode.
  * **OS Quick Share / OS Bluetooth (`Intent.createChooser`)**, **1-Tap Copy Summary (`ClipboardManager`)**, **1-Tap Udhaar Dialer (`ACTION_DIAL`)**, and **Offline Email Draft Queue**.

---

## 10. Complete 34-Rank Master Possibility Ranking & Commercial Offline POS Audit

| Rank | Possibility | Capability / Feature | DB Schema v3? | 0%-Net Safe? | Hard Ceiling / Notes |
| :---: | :---: | :--- | :---: | :---: | :--- |
| 1 | 100% | CI JVM Unit Tests (`testDebugUnitTest`) | Yes | Yes | Pure JVM math & codec tests |
| 2 | 100% | Atomic `order_count` Void Decrement (P2) | Yes | Yes | Grouped `productId > 0` |
| 3 | 99–100% | Staff Lock (`onSaveUpi`, toggles, auto-dismiss) (P15–16) | Yes | Yes | Draft-safe dialog dismissal |
| 4 | 99–100% | Configurable Evening % & `ShopFeatureConfig` (P6–7) | Yes | Yes | Singleton sound gate, safe resets |
| 5 | 99–100% | 64 KB Zip-Bomb & Crash-Proof `QrCodec` (P14) | Yes | Yes | Streaming `Inflater` + `end()` |
| 6 | 99–100% | Version-Gated IO Hydration & Debounced Scores (P19–20) | Yes | Yes | `metadata_version` preference |
| 7 | 99–100% | Non-Clipped `imePadding()` Edit Sheets (`Potato` fix) | Yes | Yes | Replaces cramped `AlertDialog` |
| 8 | 98–100% | IST Midnight Rollover, SQLite `SUM` Profit & X-Report (P8) | Yes | Yes | Native `Calendar` API 24–37 |
| 9 | 98–100% | Flicker-Free 2 MB QR Bitmaps & Lazy Tab 1 Sync (P10, P21) | Yes | Yes | `RGB_565` `512px`, 4-slot cache |
| 10 | 98–100% | Soft Warning + 1-Tap "Force Sell" `strictStockMode` (P5) | Yes | Yes | Cross-slot check + low-stock badge |
| 11 | 97–100% | Atomic Expense Sync Preserving `is_cash` (P1) | Yes | Yes | Unique PK match (`size == 1`) |
| 12 | 97–100% | Full Bill Payment Edit + Customer + `varianceReason` (P3) | Yes | Yes | Zero ghost Udhaar |
| 13 | 96–100% | Scroll-Safe `touchHoldSlideScrub` + 5s Undo (P23) | Yes | Yes | 320 ms hold + `1.5x touchSlop` |
| 14 | 96–100% | Universal Offline Auto-Suggestions (~36 Blanks) | Yes | Yes | History -> Math -> Presets |
| 15 | 96–100% | R8-Safe Native Custom Icons (`10001+`) (P24) | Yes | Yes | Compile-time `ShapeCanvasIcon` |
| 16 | 95–100% | Readable Receipts (`|ids:|`) & Pin-Safe POS Top-12 (P13, P22) | Yes | Yes | No substring false positives |
| 17 | 95–100% | Manual Multi-Frame QR Controls + 45s Auto-Resume (P11) | Yes | Yes | Clamped `frameIndex` |
| 18 | 93–100% | UTF-8 Byte-Gated (`<= 380B`) Adaptive Cart QR (P9) | Yes | Yes | 2-QR plain legacy fallback |
| 19 | 92–100% | Full SOS `X1` Relay With Fast-25 Emergency Toggle (P12) | Yes | Yes | 2-part & 3-part compatible |
| 20 | 91–100% | Weighted-Average Safe Stock Inward Cost Recompute (P4) | Yes | Yes | Honors Morning Rate edits |
| 21 | 90–96% | Kernel Socket Self-Test (`192.0.2.1:80`, 400ms) (P18) | Yes | Yes | OEM firewall alerts possible |
| 22 | 85–95% | Keyboard-Only Dual-Axis Pill Sliders & `Up/Down` Steppers | Yes | Yes | Floating IME reports `0` (toggle fallback) |
| 23 | 82–94% | `BackupVault` Streaming AES-GCM + RAM Wiping (P17) | Yes | Yes | ART GC compaction / IME cache limit |
| 24 | 82–94% | Multi-Cashier Staff PINs, Role Perms, Shifts & Commissions | v4 | Yes | Physical shoulder-surfing limit |
| 25 | 80–92% | Append-Only Tamper-Evident SHA-256 Invoice Hash Chain | v4 | Yes | Cannot stop unbilled cash skimming |
| 26 | 78–90% | Supplier Mandi Khata, Opt-In Batch/FIFO & Verified USB Backup | v4 | Yes | Requires staff discipline & FAT32 |
| 27 | 76–82% | Camera 1D Barcode + Configurable Scale Masks (`20–29`) & A4 Labels | v4 | Yes | 1D optical glare & scale variety |
| 28 | 65–75% | USB OTG Thermal Print (Class 7 + CH340/CP2102), RJ11 & HID Scanner | Yes | Yes | Single-port OTG+charge hardware wall |
| 29 | 60–75% | 50,000+ SKU Supermarket Scaling (SQLite FTS5 + Paging 3) | v4 | Yes | Cannot fit 50k SKUs in 1 QR |
| 30 | 55–65% | Offline Editable GST/HSN & GSTR-1 JSON Export | v4 | Yes | GST 2.0 (Sep 2025/2026) law changes; GSTR-2 defunct (GSTR-2B/IMS) |
| 31 | 45–55% | Hotel Tables, Tokens, Modifiers & 2m USB KOT | v4 | Yes | USB cable max ~2–3m; QR fails in kitchen |
| 32 | 0% *(in 0%-net)* | Local Wi-Fi/LAN Multi-Counter Sync & Wireless KOT | v4 | No | Blocked by `AID_INET` + Android 17 `ACCESS_LOCAL_NETWORK` (needs separate flavor) |
| 33 | 0% *(in 0%-net)* | Bluetooth Thermal Printers & NFC Staff Cards | Yes | No | Stripped manifest; Android Beam removed in Android 10 (use USB OTG + QR Badges) |
| 34 | 0% *(everywhere)* | Offline EMV Chip/Tap Card Store-and-Forward Queuing | N/A | Impossible | Barred by PCI MPoC v1.1 + RBI 2025 24h settlement mandate (use UPI QR + EDC tag) |

*(Also audited and rejected for core app: Wi-Fi Direct, Wi-Fi Aware/NAN, Ultrasonic Audio.)*

---

## 11. Phased Execution Roadmap, Beginner Timeline & Platform Limits

| Stage | Target Version | Scope Included | Beginner Phone-Only Time |
| :--- | :--- | :--- | :--- |
| **Stage 1: Critical Safety** | `v2.1.1-critical` | Redesigned Ranks 1–12 + Non-Clipped `Potato` Sheets + 6-Stage QR Pre-Filter + Auto-Persisted Drafts + CI `testDebugUnitTest` + `retention-days: 7` | **5–8 hrs** (2–4 days) |
| **Stage 2: Speed, Sliders, Sync & Languages** | `v2.2.0-ux` | Ranks 13–20 + ~36 Auto-Suggestions + `10%–100%` Dual-Axis Sliders + Control Center & Long-Press Popups + 11 Languages + Single-Scan Binary QR (`B1/S1/R1`) + 4-Layer Multi-Camera & Damage Survival | **12–18 hrs total** (6–9 days with Stage 1) |
| **Stage 3: Offline Docs, Print & Smart SMS** | `v2.3.0-docs` | Dual PDF (`A4/A5/80mm/58mm`, `Ink-Saver B&W`), Offline `.html` Dossiers & Interactive Catalog, Receipt PNG, 3-Mode Smart 1-SMS Hub, Airplane-Mode WhatsApp Outbox, Offline TTS + Tone Fallback, Clock-Drift Shield, Mandi Planner & Extra Power Tools | **8–12 hrs** (4–6 days) |
| **Stage 4: Optional Pro Hardware** | `v3.0.0-pro` | Controlled Room v4 migration behind Business Presets: Multi-Staff, Hash Chain, Mandi Khata, Opt-In Batch/FIFO, 1D/Scale Barcodes, USB OTG Tamil Printing | Optional future milestone |

### Platform Limits & Execution Rules
* **Jio Google AI Pro (Neon High):** Compute-metered across a **5-hour rolling window** + **weekly ceiling**; requires an active eligible Jio recharge. **Rule:** Open **1 fresh chat per Checkpoint** (cuts compute drain 60%–75%) and use lighter/Auto models for read-only Termux checks.
* **GitHub Actions:** Unlimited free Linux minutes on public repo (`4–7 min` per build); **500 MB free artifact storage cap** (set `retention-days: 7` in `build-apk.yml`); 10 GB Gradle cache.
* **Termux & 64 GB 4G Smartphone:** All Gradle builds run on CI; disable battery optimization for Termux (prevents Android 12+ Phantom Process Killer `Signal 9`); keep every Termux patch self-contained and short (`20–45 lines`) with `OK_` prints to prevent clipboard clipping; total 4G data usage is ~150–250 MB across Stages 1–2; save `full_app_code.txt` after every Green checkpoint.

---

## 12. Local & Cloud Backup Commands

### Lock Into GitHub Repo via Termux
    mkdir -p docs
    cp /sdcard/Download/MASTER_BLUEPRINT.md docs/MASTER_BLUEPRINT.md
    git add docs/MASTER_BLUEPRINT.md
    git commit -m "docs: add complete 100% offline master blueprint"
    git push

### Full Verbatim Chat Archive (Google Takeout)
1. Open `takeout.google.com` -> **Deselect all**.
2. Do **NOT** select only the standalone "Gemini" box (it omits chat transcripts).
3. Select **My Activity** -> **All activity data included** -> **Deselect all** -> check **ONLY `Gemini Apps`** -> **OK** -> **Next step** -> **Create export**.