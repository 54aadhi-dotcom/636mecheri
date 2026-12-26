# 636mecheri Amazon + Flipkart Mobile UI/UX Playbook & Master Prompt Library

**Target Device:** 360dp width Android smartphone (Poco M4 Pro 4G, 100% Offline, 60fps, Bilingual Tamil + English + 23 Indian languages)
**App Philosophy:** Pure Data Sharing (Rate List QR <-> Item List QR), Simple ON/OFF availability, Zero payment/stock/order clutter.

---

## 1. Core 10 Amazon + Flipkart UI/UX Systems Adapted for 636mecheri

1. **Viewport & Collapsing Chrome Physics (Flipkart 2-Stage Header):** Expanded header at scroll top -> collapse store banners/icons into a slim `44dp–48dp` sticky bar on scroll-down (`>16dp`) -> instant reveal on small scroll-up (`>12dp`) via `NestedScrollConnection` + `graphicsLayer`.
2. **Dual-Pane & Collapsible Side-Panel Optimization (Amazon APK + Flipkart Categories + Amazon Web Drawer):** Left vertical rail (`74dp–80dp`, active card + `3dp` edge bar) + right scrollable grid (`~78%`), with a **1-tap collapse toggle (`76dp <-> 0dp`)** to reclaim `100%` width for product cards, plus optional slide-over drawer.
3. **Scroll-Spy Bi-Directional Sync:** Tap left rail -> scroll right pane + auto-center left rail. Scroll right pane -> `derivedStateOf` updates left rail highlight without feedback loops.
4. **Horizontal Scrolling & Peek-Card Geometry:** Dynamic card width `= (screenWidth - padding) / 2.65f` (shows 25%–35% edge peek to signal scrollability) + `rememberSnapFlingBehavior` + `animateScrollToItem` centering for sticky pill/tab strips.
5. **L0 -> L1 -> L2 -> L3 Category Hierarchy:** `L0` Store Switcher -> `L1` Left Rail (`11` Shop Types) -> `L2` Right 3-Col Subcategory Grid / Horizontal Sub-Pills (`69` Subcategories) -> `L3` Product Grid/List.
6. **Flipkart 2-Pane Split Filter Sheet + Live Facet Counting:** Left facet list (`34%`: Category, Diet, Price, Unit, ON/OFF Status, Freshness/Safety) + right multi-select pane (`66%`, zero clipping, inline search for 10+ categories) + sticky bottom bar (`Clear All` + live green **`Show N items`** CTA).
7. **Amazon 1-Tap Sort Bottom Sheet + Top Quick Pills:** Thumb-zone `ModalBottomSheet` (1 tap applies & auto-closes; zero `Close` button; 6 honest sorts: Default Shop Order, Price Low->High, Price High->Low, Name A->Z, Tamil அ->ஃ, Recently Updated + Seller ON-First) + top 1-tap quick pills (`[Filter] [Sort] [Veg] [ON Only] [Price ↑]`).
8. **Smart Stepped Price Range Slider:** Dual-thumb `RangeSlider` (`₹0` to dynamic shop max `₹`) with non-linear snapping (`₹5` steps <=₹100, `₹25` steps <=₹500, `₹50` steps >₹500) + 1-tap preset chips (`≤₹20`, `₹20–₹50`, `₹50–₹100`, `₹100–₹250`, `₹250–₹500`, `>₹500`).
9. **Collapsible Search, Phonetic Ranking & Fast-Scroll Index:** Compact `🔍` icon expanding to instant offline Tanglish/Tamil/English multi-tier search (`<8ms`) + right-edge `20dp` `A–Z / அ–ஃ` scrubber.
10. **High-Density Cards & 60fps Thumb-Zone Ergonomics:** 4 view densities (`2-Col Grid`, `3-Col Mini`, `1-Line Compact List`, `2x2 Bento Shelf`), stable `key`/`contentType`/`@Immutable`, `44dp–48dp` touch targets, and zero overlapping pagination controls.

---

## 2. Complete 8 Copy-Pasteable Master Prompts

### Prompt 1 — Viewport Maximization & Flipkart-Style Collapsing Header Physics
```text
ROLE: Principal Android Jetpack Compose UI/UX Architect (360dp budget smartphone specialist, Poco M4 Pro 4G, 100% offline, 60fps).
GOAL: Design and engineer a Flipkart-style 2-stage scroll-collapsing header and auto-hiding chrome system for `636mecheri` to maximize the vertical product viewing area (target: >=80% screen height for products while scrolling).
ANALYZE & SPECIFY ALL LOGICS & ALGORITHMS:
1. 3-State Scroll Chrome Machine: State A (Scroll == 0: full header), State B (Scroll Down > 16dp: slim 44-48dp sticky bar), State C (Scroll Up > 12dp: instant reveal with hysteresis).
2. Compose NestedScrollConnection consuming onPreScroll smoothly via graphicsLayer/IntOffset with zero recomposition per frame, safe short-list behavior, and zero overlap with docked pagination.
3. Pure Data Sharing mode, 23-language 360dp safety, exact dp heights and runnable Kotlin/Compose blueprint.
```

### Prompt 2 — Side Panel Optimization & Dual-Pane Navigation
```text
ROLE: Principal Mobile E-Commerce Information Architect specializing in Amazon APK, Flipkart All Categories, and Amazon Web side-panel navigation systems.
GOAL: Design the complete Side-Panel & Dual-Pane Navigation Architecture for `636mecheri` scaling from 834 live items (18 categories) to 1,967 V2 items (11 Shop Types + 69 Subcategories) on 360dp.
ANALYZE & SPECIFY:
1. Mode 1 — Persistent Dual-Pane Split View (`74dp-80dp` Left Rail + `~78%` Right Grid, independent scroll states).
2. Mode 2 — 1-Tap Collapsible Side Rail (`76dp <-> 0dp` toggle, persisted per Role, expands grid width to 100%).
3. Mode 3 — Amazon Web Slide-Over Drawer (`~72%` modal drawer with collapsible `See all` accordions).
4. Scroll-Spy Bi-Directional Sync Algorithm using `derivedStateOf` without feedback loops.
```

### Prompt 3 — Horizontal Scrolling, Peek Carousels, Snap Physics & Sticky Pill Bars
```text
ROLE: Mobile Interaction Physics & Compose Scroll Performance Engineer.
GOAL: Architect every horizontal scrolling pattern used by Amazon and Flipkart (Web + APK) into a zero-jank system for `636mecheri` on 360dp.
COVER:
1. Peek-Card Geometry Formula (`2.65` visible cards for carousels, `3.3` for chips via BoxWithConstraints).
2. Snap-Fling (`rememberSnapFlingBehavior`) & diagonal nested-scroll disambiguation.
3. 5 Horizontal Rail Types: Sticky Category Tabs (auto-center), Quick Filter/Sort Pill Bar, 2-Row Compact Shelf, Suggested Product Strip, Bottom-Docked Quick Action Strip.
4. RTL / 23-language safety & 60fps LazyRow key/contentType rules.
```

### Prompt 4 — High-Density Product Grids, 2x2 Bento Clusters & Adaptive View Switcher
```text
ROLE: E-Commerce Merchandising & High-Density Mobile Grid Designer.
GOAL: Design a high-density, zero-jank product display engine for `636mecheri` on 360dp.
SPECIFY:
1. 4 View Modes: 2-Col Standard Grid, 3-Col Mini Grid (12-15 items/screen), 1-Line Compact List (48dp), 2x2 Bento Cluster Shelves.
2. Pure Data Sharing Card Anatomy: `dietDot`, `safetyClass` hazard warning, simple `ON/OFF`, variant/slot pack count — zero stock/payment/order clutter.
3. Compose 60fps Rules: bounded heights, strict `key`/`contentType`/`@Immutable` so toggling 1 item recomposes only 1 card.
```

### Prompt 5 — Flipkart 2-Pane Split Filter Sheet, Amazon 1-Tap Sort Sheet & Price Range Sliders
```text
ROLE: Search, Faceted Filtering & Mobile Conversion UX Architect.
GOAL: Replace legacy Sort/Filter dialogs in `636mecheri` with Amazon 1-Tap Sort Bottom Sheet, Flipkart 2-Pane Split Filter Sheet, and Smart Stepped Price Slider for 1,967 items.
SPECIFY:
1. Amazon 1-Tap Sort ModalBottomSheet (auto-close on tap, 6 honest sorts; remove 1->160, Grade A, In Stock First, Most Ordered).
2. Flipkart 2-Pane Filter Sheet (`34%` left facet rail + `66%` right checkboxes + inline category search + sticky `Clear All` & live `Show N items` CTA).
3. Non-linear Stepped Price RangeSlider (`₹5` / `₹25` / `₹50` steps + preset chips + Min/Max inputs).
4. `<5ms` offline faceted bitset/map counting algorithm across all 1,967 items.
```

### Prompt 6 — Collapsible Search, Offline Tanglish/Tamil Phonetic Ranking & Fast-Scroll Wheel
```text
ROLE: Offline Search & Indic Text-Indexing Engineer.
GOAL: Design an Amazon/Flipkart-grade 100% offline Search & Quick-Jump system for Tamil, English, Tanglish aliases, and 23 languages in `636mecheri`.
SPECIFY:
1. Collapsible `🔍` search trigger expanding to instant suggestion overlay (Recent, Matching Subcategories, Top 8 Products).
2. Multi-Tier Offline Relevance Ranking (`100` exact prefix, `80` tanglishAliases prefix, `60` phonetic/substring match, `40` subcategory match, `<8ms`).
3. Right-edge `20dp` `A-Z / அ-ஃ` fast-scroll scrubber with floating bubble and zero card overlap.
```

### Prompt 7 — Thumb-Zone Ergonomics, Bottom Docks & Pure Data Sharing Micro-Interactions
```text
ROLE: Mobile Thumb-Zone Ergonomics & Interaction Speed Engineer (360dp one-handed usage).
GOAL: Audit and design touch targets, gestures, bottom docks, and micro-interactions across Buyer and Seller screens in `636mecheri`.
SPECIFY:
1. Thumb-Zone Layout Map (Top 20% passive, Middle 55% pure grid, Bottom 25% primary controls).
2. `44dp-48dp` minimum touch targets, 1-tap Seller `ON/OFF` toggle, 1-tap Buyer `+/-` stepper with haptics, Undo snackbar.
3. Zero-overlap docked pagination cleanly separated from product cards.
```

### Prompt 8 — Master Implementation Roadmap & Automated Quality Audit Gate
```text
ROLE: Lead Android Release & QA Engineer for `636mecheri` (Termux + GitHub Actions CI/CD).
GOAL: Execute Prompts 1-7 safely via read-only pre-flight audits and atomic commits (E1 -> E2 -> E3 -> F -> E4) while keeping Room DB v5, `.m636` BackupVault, `MPK3`, and CI Gates 0-3 100% GREEN.
```
