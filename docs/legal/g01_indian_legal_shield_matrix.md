# 636mecheri — Indian Legal Shield Matrix & "Pure Offline Data-Sharing Tool" Architecture (G1)

> **Important Note:** This document is a technical compliance and legal-risk engineering blueprint for an open-source, 100% free, zero-server offline Android utility (`com.mecheri636.offline`). It is not formal legal representation; review final public legal notices with a qualified Tamil Nadu advocate before large-scale distribution.

## Core Legal Identity of `636mecheri`
- **Classification:** 100% Free-Forever, Zero-Revenue, Zero-Server, Offline Personal Notepad & Peer-to-Peer QR/Text Data-Sharing Utility.
- **Strictly NOT:** An e-commerce marketplace, inventory seller, food business operator (FBO), broker, payment aggregator, delivery service, cloud intermediary, or price/purity certifier.

---

## 1. Master Risk -> Mitigation -> Mandatory App Rule Matrix

| # | Indian Law / Platform Policy | Specific Legal Risk / Trap | Architectural & Legal Mitigation | Mandatory App Rule in `636mecheri` |
| :-: | :--- | :--- | :--- | :--- |
| 1 | **Consumer Protection Act, 2019 & E-Commerce Rules, 2020** (Rules 2, 3, 5, 7) | Being classified as a "marketplace e-commerce entity" or "inventory entity" (triggers mandatory grievance officer, nodal officer, return/refund tracking, seller KYC, and vicarious consumer complaints). | Maintain **0% network/server**, **0% payment/checkout execution**, **0% commission/ads** (no consideration under CPA 2019), and **0% transaction facilitation over a digital network**. The app only creates local notes/QR text like a paper notepad or calculator. | Never use words like *"Buy Now"*, *"Place Order"*, *"Order Confirmed"*, *"Cash/UPI Payment"*, or *"Best Deal"*. Use **"Create Note / Share Item List (`பட்டியல் பகிர்`)"** and **"Price Card (`விலை அட்டை`)"** only. |
| 2 | **Digital Personal Data Protection Act (DPDPA), 2023 & DPDP Rules, 2025** (Full Phase 3 enforcement: May 13, 2027) | Being treated as a "Data Fiduciary" collecting/storing user personal data on servers, triggering breach-reporting, retention, consent-manager, and penalty obligations. | **Zero-Collection Architecture:** Zero developer servers, zero analytics, zero cloud sync, zero user accounts/OTPs. Every byte stays solely on the user's own phone under their direct physical control. | Ship `0` internet permissions (`INTERNET` absent in `AndroidManifest.xml`), show clear Privacy Notice in the user's own language, and provide a 1-tap **"Erase All Local Data (`அனைத்துத் தரவையும் அழி`)"** button. |
| 3 | **Information Technology Act, 2000** (Section 2(1)(w), Section 79) | Being treated as an "intermediary" hosting unlawful user listings, prohibited items, or defamatory content on a platform. | Zero hosting, zero server relay, zero central database. When users share a QR code face-to-face or paste text into WhatsApp/SMS, the app is not transmitting or hosting records on behalf of anyone. | Never add a central server, cloud directory, public shop feed, chat room, or remote sync API. All sharing remains 100% user-initiated peer-to-peer. |
| 4 | **FSSAI Act, 2006 & Legal Metrology Act, 2009** (+ Packaged Commodities Rules, 2011; GI of Goods Act, 1999) | Liability if a buyer claims food poisoning, adulteration, wrong weight, missing MRP, fake GI tag, or wrong Veg/Non-Veg food after viewing a seller's shared price card. | Clearly separate **static generic dictionary labels** (bundled catalog reference) from **physical goods sold by independent sellers**. Physical FBO licensing, hygiene, exact weighing, MRP, and GI authenticity remain 100% the seller's and buyer's direct responsibility. | Mark `dietDot`, `GI`, `ORG1` purity filters, and `SIDDHA_EDIBLE` labels as **"General catalog reference only — physically verify with seller; not FSSAI/GI certification or medical advice."** |
| 5 | **Indian Contract Act, 1872 (Secs. 10, 11) & Bharatiya Nyaya Sanhita (BNS), 2023 (Sec. 356 Defamation)** | (a) Buyer/seller claiming the app created a binding contract or guaranteed delivery/price; (b) Seller filing a **Section 356 BNS defamation / trade-libel** claim if the app labels their low price as *"Adulteration Alert"*; (c) Minor entering transactions without guardian. | (a) App outputs are non-binding draft lists only; (b) Replace all accusatory warnings with neutral educational estimates; (c) Include 18+ / guardian supervision checkbox in mandatory consent gate. | **Hard Ban:** NEVER display *"Adulteration Alert"*, *"Fake"*, *"Cheat"*, or *"Best Seller"* against any user's price. Require mandatory multilingual consent checkboxes before app entry. |
| 6 | **Google Play Store Policies & GitHub Open-Source Release Compliance** | App rejection or suspension for missing Privacy Policy URL, inaccurate Data Safety form, undeclared Camera/Mic permissions, or unverified health/food claims. | Host a matching static `privacy.html` on GitHub Pages (`54aadhi-dotcom.github.io/636mecheri/`), mirror exact text offline inside the app, declare "No data collected / No data shared" in Data Safety, and ship under an explicit **"AS IS, WITHOUT WARRANTY"** open-source license (`MIT` / `Apache 2.0` + `DISCLAIMER.md`). | Request `CAMERA` (QR scan only) and `RECORD_AUDIO` (offline voice search only) strictly just-in-time on button tap — never on launch. |

---

## 2. The 12 "NEVER DO" Engineering Red Lines (Permanent Guardrails)

Break any one of these 12 rules in a future update and you risk turning a safe offline notepad into a regulated commercial marketplace:

1. **NEVER** add `android.permission.INTERNET` or any cloud server, Firebase, Supabase, or REST API to the core offline APK.
2. **NEVER** process, route, verify, or record payments (no UPI intent deep-links, no payment gateway, no wallet, no escrow, no Cash/UPI settlement tracking).
3. **NEVER** charge money, commissions, listing fees, subscriptions, or run third-party ads (preserve 100% free lifetime, zero-consideration status).
4. **NEVER** create user accounts, phone-number OTP logins, or a central seller directory/discovery server.
5. **NEVER** host user-generated reviews, star ratings, complaints, or public seller rankings (instant intermediary & defamation trap).
6. **NEVER** label any seller's price as *"Adulterated"*, *"Fake"*, *"Suspicious"*, or *"Overpriced"* (BNS Section 356 defamation risk).
7. **NEVER** promise *"100% Pure"*, *"Guaranteed Maida-Free"*, *"FSSAI Approved"*, or *"Certified GI"* on a specific seller's physical item — always label catalog attributes as general reference only.
8. **NEVER** offer medical, curative, or dosage claims on `SIDDHA_EDIBLE` or herbal items (Drugs & Magic Remedies / FSSAI trap).
9. **NEVER** arrange delivery, assign riders, calculate delivery fees, or promise delivery times.
10. **NEVER** include pre-ticked consent checkboxes or a "Skip" loophole on the mandatory Post-Language Legal Consent Gate.
11. **NEVER** store or upload Camera frames or Microphone audio clips (process QR/voice strictly in transient RAM and discard immediately).
12. **NEVER** collect or calculate GST/tax invoices on behalf of sellers as an official tax intermediary — keep outputs strictly labeled as **"Informal Draft Note / தகவல் குறிப்பு மட்டும்"**.
