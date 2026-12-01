# 636mecheri Emergency Chat & Master Blueprint Backup (Dec 2026)

## 1. Device & Termux Rules (POCO M4 Pro 4G)
- Repo path: `~/636mecheri` | Active build branch: `v2.2-dev` (triggers GitHub Actions APK build).
- Keep Termux pastes under 25 lines; always run `printf '\033c'` before `More -> Share Transcript`.
- Never add INTERNET, WIFI, BLUETOOTH, NFC, or USB permissions (0%-network gate).

## 2. Core 2-Step QR Architecture (`S1: -> B1: -> R1:`)
- Buyer builds 160+ item price-blind cart at home -> scans Seller `S1:` QR at shop to hydrate Price, Stock & Quality Grade -> Buyer locks `B1:` Cart QR -> Seller scans `B1:` in 1s for Packing + Billing -> Seller shows `R1:` Receipt QR.

## 3. Completed Upgrades in `v2.2-dev`
- **4 Master Reports (`FourMasterReportsScreen.kt`):** 1. Itemwise (Revenue/Profit + Dead Stock), 2. Billwise (Filters + Exact Staff Search + Partial Single-Item Returns), 3. Daywise Stock (Valuation + Ledger Audit), 4. Userwise x Itemwise (Per-staff product breakdown).
- **Slot Generation Staff IDs (`MecheriViewModel.kt`):** `#1 Owner` permanent; staff get `#2a`, `#3a`; replacing a departed staffer advances `#2a -> #2b -> #2c` with zero historical collision.
- **Gram-per-Price (`₹ -> Auto Grams`) Toggle (`PosWeightKeypad.kt` & `SellerPackingOverhaul.kt`):** Toggle between `By Weight (g/kg)` and `₹ -> Auto Grams` (`₹10/15/20/25/30/50/100` or any custom rupee amount).

## 4. Remaining Planned Polish & Emergency What-If Safeguards
- Double-Tap Item Packing Gate + Double-Tap "Pack All Remaining" (`SellerV2Screens.kt`).
- Multi-Item Budget Split (`₹55` -> exact grams across 2-6 items), Coin-Substitute Change (`+₹2/₹5`), Drawer Petty Cash (`Tea/Charity`), `PRAGMA wal_checkpoint(TRUNCATE)` before `BackupVault`, and Stage 4 (`EAN-13`, Expiry, Mandi Khata).
