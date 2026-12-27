#!/usr/bin/env python3
"""
Deterministic MPK3 Catalog Pack Builder (packVersion = 8) for 636mecheri.
- Preserves existing 23-language TTS1 and STT1 binary chunks inside catalog_pack_v1.mpak verbatim.
- Compiles all active rows from docs/catalog/golden_master_v2_1_catalog.csv (1,922 active items across
  68 active subcategories) plus archivedIds (45 deprecated IDs) into CAT3 (packVersion = 8).
- Preserves existing ic_prod_* / ic_shop_* icons, v7 hi/te/kn/ml translations, baseRootId, gstBits,
  and produce_i18n.tsv translations, plus supports optional docs/catalog/translations_extra.csv for
  unlimited future language upgrades.
"""
import collections
import csv
import gzip
import json
import os
import re
import struct
import sys

ROOT = os.getcwd()
MPAK_PATH = os.path.join(ROOT, "app", "src", "main", "assets", "catalog_pack_v1.mpak")
CSV_PATH = os.path.join(ROOT, "docs", "catalog", "golden_master_v2_1_catalog.csv")
TSV_PATH = os.path.join(ROOT, "app", "src", "main", "assets", "produce_i18n.tsv")
EXTRA_TRANS_CSV = os.path.join(ROOT, "docs", "catalog", "translations_extra.csv")
DRAWABLE_DIR = os.path.join(ROOT, "app", "src", "main", "res", "drawable")
SEEDER_PATHS = [
    os.path.join(ROOT, "app", "src", "main", "java", "com", "mecheri636", "offline", "data", "db", "MasterCatalogSeeder.kt"),
    os.path.join(ROOT, "app", "src", "main", "java", "com", "mecheri636", "offline", "data", "db", "MultiShopStarterCatalog.kt"),
]

PACK_VERSION = 8
EXTRA_LANGS = ("hi", "te", "kn", "ml")
FALLBACK_ICON = "ic_shop_085"


def load_valid_drawables():
    valid = set()
    if os.path.isdir(DRAWABLE_DIR):
        for fn in os.listdir(DRAWABLE_DIR):
            stem, ext = os.path.splitext(fn)
            if ext in (".xml", ".png", ".webp", ".jpg") and (stem.startswith("ic_prod_") or stem.startswith("ic_shop_")):
                valid.add(stem)
    return valid


def load_kotlin_seeder_icons():
    icons = {}
    pat = re.compile(r'\bp\(\s*(\d+)\s*,[^\n]*"(ic_(?:prod|shop)_\d+)"\s*\)')
    for path in SEEDER_PATHS:
        if not os.path.isfile(path):
            continue
        src = open(path, "r", encoding="utf-8").read()
        for m in pat.finditer(src):
            pid = int(m.group(1))
            icons[pid] = m.group(2)
    return icons


def load_tsv_translations():
    trans = {}
    if not os.path.isfile(TSV_PATH):
        return trans
    with open(TSV_PATH, "r", encoding="utf-8-sig") as f:
        reader = csv.DictReader(f, delimiter="\t")
        for r in reader:
            raw_id = (r.get("id") or "").strip()
            if not raw_id.isdigit():
                continue
            pid = int(raw_id)
            tmap = {}
            for lg in EXTRA_LANGS:
                val = (r.get(lg) or "").strip()
                if val:
                    tmap[lg] = val
            if tmap:
                trans[pid] = tmap
    return trans


def load_extra_csv_translations():
    trans = {}
    if not os.path.isfile(EXTRA_TRANS_CSV):
        return trans
    with open(EXTRA_TRANS_CSV, "r", encoding="utf-8-sig") as f:
        for r in csv.DictReader(f):
            raw_id = (r.get("productId") or r.get("id") or "").strip()
            if not raw_id:
                continue
            try:
                pid = int(float(raw_id))
            except ValueError:
                continue
            tmap = {}
            for lg in EXTRA_LANGS:
                val = (r.get(lg) or "").strip()
                if val:
                    tmap[lg] = val
            if tmap:
                trans[pid] = tmap
    return trans


def read_existing_mpak():
    if not os.path.isfile(MPAK_PATH):
        raise FileNotFoundError(f"Existing MPK3 asset not found: {MPAK_PATH}")
    raw = open(MPAK_PATH, "rb").read()
    magic = raw[:4]
    if magic != b"MPK3":
        raise ValueError(f"Expected MPK3 magic, got {magic!r}")
    container_ver, lang_count, cat3_len, tts1_len, stt1_len = struct.unpack(">HHIII", raw[4:20])
    off_cat = 20
    off_tts = off_cat + cat3_len
    off_stt = off_tts + tts1_len
    cat3_gz = raw[off_cat:off_tts]
    tts1_raw = raw[off_tts:off_stt]
    stt1_raw = raw[off_stt:off_stt + stt1_len]
    if len(tts1_raw) != tts1_len or len(stt1_raw) != stt1_len:
        raise ValueError("Truncated TTS1/STT1 chunk in existing MPK3 file")

    cat3_data = json.loads(gzip.decompress(cat3_gz).decode("utf-8"))
    v7_by_id = {}
    for row in cat3_data.get("items", []):
        if isinstance(row, list) and len(row) >= 12:
            v7_by_id[int(row[0])] = row
    return {
        "orig_size": len(raw),
        "container_ver": container_ver,
        "lang_count": lang_count,
        "tts1_raw": tts1_raw,
        "stt1_raw": stt1_raw,
        "v7_by_id": v7_by_id,
        "old_pack_version": cat3_data.get("packVersion", 0),
    }


def parse_int(val, default=0):
    s = (val or "").strip()
    if not s:
        return default
    try:
        return int(float(s))
    except ValueError:
        return default


def safe_icon(key, valid_drawables):
    if not key:
        return FALLBACK_ICON
    if valid_drawables and key not in valid_drawables:
        return FALLBACK_ICON
    return key


def pick_keyword_icon(name_en, name_ta, subcat, legacy_cat, subcat_modes, legacy_modes, valid_drawables):
    lo = name_en.lower()
    checks = [
        (("rice", "ponni", "sona masoori", "basmati", "seeraga samba", "idli rice"), "ic_shop_001"),
        (("lamp oil", "deepam", "vilakku"), "ic_shop_071"),
        (("chekku", "gingelly oil", "sesame oil", "groundnut oil", "coconut oil"), "ic_shop_024"),
        (("sunflower oil", "refined oil", "mustard oil", "rice bran oil"), "ic_shop_025"),
        (("appalam", "papad", "vathal", "vadagam"), "ic_shop_050"),
        (("matchbox", "agarbathi", "incense", "dhoop", "camphor"), "ic_shop_069"),
        (("egg", "omelette", "kalakki", "half-boil"), "ic_shop_080"),
        (("tea", "chai", "coffee"), "ic_shop_042"),
    ]
    for words, icon in checks:
        for w in words:
            if re.search(r"\b" + re.escape(w) + r"\b", lo):
                return safe_icon(icon, valid_drawables)
    if subcat in subcat_modes:
        return safe_icon(subcat_modes[subcat], valid_drawables)
    if legacy_cat in legacy_modes:
        return safe_icon(legacy_modes[legacy_cat], valid_drawables)
    return safe_icon(FALLBACK_ICON, valid_drawables)


def build_mpak_v8():
    existing = read_existing_mpak()
    valid_drawables = load_valid_drawables()
    kotlin_icons = load_kotlin_seeder_icons()
    tsv_trans = load_tsv_translations()
    extra_trans = load_extra_csv_translations()
    v7_by_id = existing["v7_by_id"]

    if not os.path.isfile(CSV_PATH):
        raise FileNotFoundError(f"Golden master CSV not found: {CSV_PATH}")

    with open(CSV_PATH, "r", encoding="utf-8-sig") as f:
        csv_rows = list(csv.DictReader(f))

    # Pass 1: Collect curated icon modes per subCategoryCode and legacyCategoryCode from known IDs
    subcat_icon_counts = collections.defaultdict(collections.Counter)
    legacy_icon_counts = collections.defaultdict(collections.Counter)
    for r in csv_rows:
        st = (r.get("status") or "").strip()
        if st.startswith("ARCHIVE"):
            continue
        pid = parse_int(r.get("productId"), -1)
        subcat = (r.get("subCategoryCode") or "").strip()
        legacy = (r.get("legacyCategoryCode") or "").strip()
        known_icon = None
        if pid in kotlin_icons:
            known_icon = kotlin_icons[pid]
        elif pid in v7_by_id:
            known_icon = str(v7_by_id[pid][11]).strip()
        if known_icon and (not valid_drawables or known_icon in valid_drawables):
            if subcat:
                subcat_icon_counts[subcat][known_icon] += 1
            if legacy:
                legacy_icon_counts[legacy][known_icon] += 1

    subcat_modes = {k: cnt.most_common(1)[0][0] for k, cnt in subcat_icon_counts.items() if cnt}
    legacy_modes = {k: cnt.most_common(1)[0][0] for k, cnt in legacy_icon_counts.items() if cnt}

    # Pass 2: Build active items, categories map, and archivedIds
    categories = {}
    archived_ids = []
    active_items = []
    seen_active_ids = set()

    for r in csv_rows:
        pid = parse_int(r.get("productId"), -1)
        if not (1 <= pid <= 9999):
            continue
        st = (r.get("status") or "").strip()
        shop_type = (r.get("shopType") or "").strip().upper()
        subcat = (r.get("subCategoryCode") or "").strip().upper()

        if st.startswith("ARCHIVE") or shop_type == "ARCHIVED" or subcat == "ARCHIVED_LEGACY":
            archived_ids.append(pid)
            continue

        if pid in seen_active_ids:
            raise ValueError(f"Duplicate active productId in CSV: {pid}")
        seen_active_ids.add(pid)

        sub_en = (r.get("subCategoryEn") or "").strip() or subcat
        sub_ta = (r.get("subCategoryTa") or "").strip() or sub_en
        if subcat not in categories:
            categories[subcat] = [sub_en, sub_ta]

        name_en = (r.get("nameEn") or "").strip()
        name_ta = (r.get("nameTa") or "").strip() or name_en
        if not name_en:
            raise ValueError(f"Blank nameEn on productId {pid}")

        raw_unit = (r.get("defaultUnit") or "pc").strip() or "pc"
        unit = "pc" if raw_unit == "pk" else raw_unit
        perish = 1 if parse_int(r.get("isPerishable"), 0) == 1 else 0
        legacy_cat = (r.get("legacyCategoryCode") or "").strip().upper()

        v7_row = v7_by_id.get(pid)
        csv_kw = (r.get("tanglishAliases") or "").strip()
        v7_kw = str(v7_row[6]).strip() if (v7_row and len(v7_row) > 6) else ""
        kw = csv_kw if csv_kw else v7_kw

        # Merge hi, te, kn, ml translations (priority: extra_trans > v7 > produce_i18n.tsv)
        langs_out = []
        for idx, lg in enumerate(EXTRA_LANGS):
            val = ""
            if pid in extra_trans and lg in extra_trans[pid]:
                val = extra_trans[pid][lg]
            elif v7_row and len(v7_row) > 7 + idx and str(v7_row[7 + idx]).strip():
                val = str(v7_row[7 + idx]).strip()
            elif pid in tsv_trans and lg in tsv_trans[pid]:
                val = tsv_trans[pid][lg]
            if val == name_en:
                val = ""
            langs_out.append(val)

        # Icon preservation & smart assignment
        if pid in kotlin_icons:
            icon_key = safe_icon(kotlin_icons[pid], valid_drawables)
        elif v7_row and len(v7_row) > 11 and str(v7_row[11]).strip():
            icon_key = safe_icon(str(v7_row[11]).strip(), valid_drawables)
        else:
            icon_key = pick_keyword_icon(name_en, name_ta, subcat, legacy_cat, subcat_modes, legacy_modes, valid_drawables)

        grp_id = parse_int(r.get("groupId"), 0)
        safe_cls = parse_int(r.get("safetyClass"), 0)
        cold_cls = parse_int(r.get("coldChainClass"), 0)
        diet_dot = parse_int(r.get("dietDot"), 1)
        base_root_id = int(v7_row[16]) if (v7_row and len(v7_row) >= 18) else 0
        gst_bits = int(v7_row[17]) if (v7_row and len(v7_row) >= 18) else 0

        active_items.append([
            pid,
            subcat,
            name_en,
            name_ta,
            unit,
            perish,
            kw,
            langs_out[0],
            langs_out[1],
            langs_out[2],
            langs_out[3],
            icon_key,
            grp_id,
            safe_cls,
            cold_cls,
            diet_dot,
            base_root_id,
            gst_bits,
        ])

    active_items.sort(key=lambda x: x[0])
    archived_ids = sorted(set(archived_ids) - seen_active_ids)

    payload = {
        "packVersion": PACK_VERSION,
        "categories": dict(sorted(categories.items())),
        "archivedIds": archived_ids,
        "items": active_items,
    }
    cat3_json = json.dumps(payload, ensure_ascii=False, separators=(",", ":"))

    # Pre-write contract assertions (matches Phase5CatalogAndIconIntegrityTest + CatalogPackV8Test)
    assert not re.search(r"\(\d+(?:g|kg|ml|L)\)", cat3_json), "Found forbidden size-suffix (NNg/kg/ml/L) in CAT3"
    assert ',"pk",' not in cat3_json, "Found forbidden legacy pk unit in CAT3"
    adt_cnt = cat3_json.count("ADT-43 Boiled Rice")
    assert adt_cnt == 1, f"Expected exactly 1 ADT-43 Boiled Rice, got {adt_cnt}"
    assert "ARCHIVED_LEGACY" not in cat3_json, "ARCHIVED_LEGACY leaked into CAT3 active categories/items"

    # Compress deterministically (mtime=0 so git diffs stay clean)
    cat3_gz = gzip.compress(cat3_json.encode("utf-8"), compresslevel=9, mtime=0)
    tts1_raw = existing["tts1_raw"]
    stt1_raw = existing["stt1_raw"]

    header = b"MPK3" + struct.pack(
        ">HHIII",
        existing["container_ver"],
        existing["lang_count"],
        len(cat3_gz),
        len(tts1_raw),
        len(stt1_raw),
    )
    out_bytes = header + cat3_gz + tts1_raw + stt1_raw

    with open(MPAK_PATH, "wb") as f:
        f.write(out_bytes)

    print(
        f"[OK] Rebuilt {os.path.relpath(MPAK_PATH, ROOT)}: "
        f"packVersion {existing['old_pack_version']} -> {PACK_VERSION} | "
        f"activeItems={len(active_items)} | activeSubcats={len(categories)} | archivedIds={len(archived_ids)} | "
        f"size {existing['orig_size']:,} -> {len(out_bytes):,} bytes "
        f"(CAT3={len(cat3_gz):,}, TTS1={len(tts1_raw):,}, STT1={len(stt1_raw):,})"
    )


if __name__ == "__main__":
    build_mpak_v8()
