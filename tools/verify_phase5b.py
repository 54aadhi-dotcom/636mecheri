#!/usr/bin/env python3
import os
import re
import sys

errors = []
pk_hits = []
for root, _, files in os.walk("app/src/main/java"):
    for fn in files:
        if not fn.endswith(".kt"):
            continue
        p = os.path.join(root, fn)
        with open(p, "r", encoding="utf-8") as f:
            for idx, line in enumerate(f, 1):
                if '"pk"' in line:
                    pk_hits.append(f"{p}:{idx}: {line.strip()}")

if pk_hits:
    errors.append(f"Found {len(pk_hits)} legacy \"pk\" strings:\n  " + "\n  ".join(pk_hits[:10]))

FORBIDDEN = [
    "aachi", "sakthi", "aavin", "colgate", "surf", "harpic", "vim",
    "maggi", "amul", "britannia", "parle", "ashirvaad", "aashirvaad",
    "ponvandu", "dettol", "lifebuoy", "horlicks", "boost", "nescafe",
]
for check_file in [
    "app/src/main/java/com/mecheri636/offline/data/db/MasterCatalogSeeder.kt",
    "app/src/main/java/com/mecheri636/offline/data/db/MultiShopStarterCatalog.kt",
]:
    with open(check_file, "r", encoding="utf-8") as f:
        low = f.read().lower()
    for b in FORBIDDEN:
        if re.search(rf"\b{re.escape(b)}\b", low):
            errors.append(f"Trademark word '{b}' found in {check_file}")

with open("app/src/main/java/com/mecheri636/offline/data/db/AppDatabase.kt", "r", encoding="utf-8") as f:
    db_src = f.read()
if "version = 4" not in db_src or "MIGRATION_3_4" not in db_src:
    errors.append("AppDatabase.kt missing version = 4 or MIGRATION_3_4")

if errors:
    print("PHASE 5B-2 VERIFICATION FAILED:")
    for e in errors:
        print("  -", e)
    sys.exit(1)

print("PHASE 5B-2 VERIFICATION PASSED: 0 legacy 'pk' units | 0 trademarks | Room v4 MIGRATION_3_4 ready!")
