#!/usr/bin/env python3
import csv
import gzip
import os
import re

MASTER_TSV = "docs/i18n/catalog_1922_complete.tsv"
OVERRIDES_TSV = "docs/i18n/manual_overrides.tsv"
OUT_DIR = "app/src/main/assets/i18n"
INDIC_10 = ["hi", "te", "kn", "ml", "mr", "gu", "bn", "or", "pa", "ur"]


def main():
    if not os.path.exists(MASTER_TSV):
        raise SystemExit(f"Missing {MASTER_TSV}")
    with open(MASTER_TSV, "r", encoding="utf-8-sig") as f:
        rows = list(csv.DictReader(f, delimiter="\t"))
    overrides = {}
    if os.path.exists(OVERRIDES_TSV):
        with open(OVERRIDES_TSV, "r", encoding="utf-8-sig") as f:
            for r in csv.DictReader(f, delimiter="\t"):
                pid = (r.get("id") or "").strip()
                lg = (r.get("lang") or "").strip().lower()
                nm = (r.get("name") or "").strip()
                if pid.isdigit() and lg in INDIC_10 and nm:
                    overrides[(pid, lg)] = nm
    os.makedirs(OUT_DIR, exist_ok=True)
    total_bytes = 0
    for lg in INDIC_10:
        lines = []
        seen = {}
        for r in rows:
            pid = r["id"].strip()
            val = overrides.get((pid, lg), (r.get(lg) or "").strip()).strip(" |।")
            assert val, f"Blank name in {lg} for id={pid}"
            assert not re.search(r"[A-Za-z]", val), f"Latin leak in {lg} id={pid}: {val}"
            assert len(val) <= 44, f"Too long in {lg} id={pid} ({len(val)}): {val}"
            seen[int(pid)] = val
            lines.append(f"{pid}\t{val}")
        assert len(seen) == 1922, f"{lg}: expected 1922 unique items, got {len(seen)}"
        out_gz = os.path.join(OUT_DIR, f"items_{lg}.tsv.gz")
        with gzip.open(out_gz, "wb", compresslevel=9) as gz:
            gz.write(("\n".join(lines) + "\n").encode("utf-8"))
        sz = os.path.getsize(out_gz)
        total_bytes += sz
        print(f"  {lg:2s}: {len(seen)} items | {sz:,} B | #1={seen.get(1)} | #2001={seen.get(2001)} | #9425={seen.get(9425)}")
    print(f"[OK] Packed 10 gzip assets ({total_bytes:,} B = {total_bytes / 1024:.1f} KB, overrides={len(overrides)})")


if __name__ == "__main__":
    main()
