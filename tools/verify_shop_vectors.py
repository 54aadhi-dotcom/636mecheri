#!/usr/bin/env python3
import glob
import os
import sys
import xml.etree.ElementTree as ET

DRAWABLE_DIR = "app/src/main/res/drawable"
ANDROID_NS = "{http://schemas.android.com/apk/res/android}"

FORBIDDEN_BRANDS = [
    "aachi", "sakthi", "aavin", "colgate", "surf", "harpic", "vim",
    "maggi", "amul", "britannia", "parle", "tata", "ashirvaad", "aashirvaad",
    "mtr", "ponvandu", "dettol", "lifebuoy", "horlicks", "boost", "bru", "nescafe",
]

prod_files = sorted(glob.glob(os.path.join(DRAWABLE_DIR, "ic_prod_*.xml")))
shop_files = sorted(glob.glob(os.path.join(DRAWABLE_DIR, "ic_shop_*.xml")))
all_files = prod_files + shop_files

errors = []
if len(prod_files) != 160:
    errors.append(f"Expected 160 ic_prod_*.xml files, found {len(prod_files)}")
if len(shop_files) != 85:
    errors.append(f"Expected 85 ic_shop_*.xml files, found {len(shop_files)}")
if len(all_files) != 245:
    errors.append(f"Expected 245 total vector XMLs, found {len(all_files)}")

for path in shop_files:
    fname = os.path.basename(path).lower()
    with open(path, "r", encoding="utf-8") as f:
        raw = f.read()
    low = raw.lower()
    for brand in FORBIDDEN_BRANDS:
        if brand in fname or brand in low:
            errors.append(f"Trademark violation '{brand}' in {path}")
    try:
        root = ET.fromstring(raw)
        if root.tag != "vector":
            errors.append(f"{path}: root tag is {root.tag}, expected vector")
        for attr in ("width", "height", "viewportWidth", "viewportHeight"):
            if not root.attrib.get(ANDROID_NS + attr):
                errors.append(f"{path}: missing android:{attr}")
        paths = root.findall("path")
        if len(paths) < 2:
            errors.append(f"{path}: too few <path> elements ({len(paths)})")
        for p in paths:
            pd = p.attrib.get(ANDROID_NS + "pathData", "").strip()
            if not pd:
                errors.append(f"{path}: empty pathData")
    except Exception as ex:
        errors.append(f"{path}: XML parse error: {ex}")

if errors:
    print("VECTOR VERIFICATION FAILED:")
    for e in errors[:25]:
        print("  -", e)
    sys.exit(1)

total_kb = sum(os.path.getsize(p) for p in all_files) / 1024.0
print(f"VECTOR VERIFICATION PASSED: {len(prod_files)} prod + {len(shop_files)} shop = {len(all_files)} XMLs ({total_kb:.1f} KB raw, 0 trademarks)")
