#!/usr/bin/env python3
import csv
import gzip
import os
import re

MASTER_TSV = "docs/i18n/ui_strings_complete.tsv"
OVERRIDES_TSV = "docs/i18n/ui_manual_overrides.tsv"
OUT_DIR = "app/src/main/assets/i18n"
INDIC_11 = ["ta", "hi", "te", "kn", "ml", "mr", "gu", "bn", "or", "pa", "ur"]


def main():
    if not os.path.exists(MASTER_TSV):
        raise SystemExit(f"Missing {MASTER_TSV}")
    tab = chr(9)
    nl = chr(10)
    with open(MASTER_TSV, "r", encoding="utf-8-sig") as f:
        rows = list(csv.DictReader(f, delimiter=tab))
    overrides = {}
    if os.path.exists(OVERRIDES_TSV):
        with open(OVERRIDES_TSV, "r", encoding="utf-8-sig") as f:
            for r in csv.DictReader(f, delimiter=tab):
                k = (r.get("en") or "").strip()
                lg = (r.get("lang") or "").strip().lower()
                v = (r.get("val") or "").strip()
                if k and lg in INDIC_11 and v:
                    overrides[(k, lg)] = v
    os.makedirs(OUT_DIR, exist_ok=True)
    total_bytes = 0
    for lg in INDIC_11:
        lines = []
        seen = {}
        for r in rows:
            k = (r.get("en") or "").strip()
            if not k or k in seen:
                continue
            val = overrides.get((k, lg), (r.get(lg) or "").strip()).strip(" |।")
            assert val, f"Blank UI translation in {lg} for key={k!r}"
            assert not re.search(r"[A-Za-z]", val), f"Latin leak in {lg} for key={k!r}: {val!r}"
            seen[k] = val
            lines.append(f"{k}{tab}{val}")
        out_gz = os.path.join(OUT_DIR, f"ui_{lg}.tsv.gz")
        with gzip.open(out_gz, "wb", compresslevel=9) as gz:
            gz.write((nl.join(lines) + nl).encode("utf-8"))
        sz = os.path.getsize(out_gz)
        total_bytes += sz
        print(f"  ui_{lg:2s}: {len(seen):3d} keys | {sz:6,d} B | Letter={seen.get('Letter')} | Sort By={seen.get('Sort By')}")
    print(f"[OK] Packed 11 ZERO-LATIN UI gzip assets ({total_bytes:,} B = {total_bytes / 1024:.1f} KB, overrides={len(overrides)})")


if __name__ == "__main__":
    main()
