#!/usr/bin/env python3
import os

OUT_DIR = "app/src/main/res/drawable"
os.makedirs(OUT_DIR, exist_ok=True)


def make_xml(paths):
    lines = [
        '<?xml version="1.0" encoding="utf-8"?>',
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
        '    android:width="48dp"',
        '    android:height="48dp"',
        '    android:viewportWidth="48"',
        '    android:viewportHeight="48">',
    ]
    for p in paths:
        fill = p.get("fill")
        stroke = p.get("stroke")
        sw = p.get("sw", "2")
        d = p["d"]
        attrs = []
        if fill:
            attrs.append(f'android:fillColor="{fill}"')
        if stroke:
            attrs.append(f'android:strokeColor="{stroke}"')
            attrs.append(f'android:strokeWidth="{sw}"')
            attrs.append('android:strokeLineCap="round"')
            attrs.append('android:strokeLineJoin="round"')
        attrs.append(f'android:pathData="{d}"')
        lines.append("    <path")
        for idx, attr in enumerate(attrs):
            end = " />" if idx == len(attrs) - 1 else ""
            lines.append(f"        {attr}{end}")
    lines.append("</vector>")
    return "\n".join(lines) + "\n"


def bg_circle(color):
    return {
        "fill": color,
        "d": "M24,3 C35.6,3 45,12.4 45,24 C45,35.6 35.6,45 24,45 C12.4,45 3,35.6 3,24 C3,12.4 12.4,3 24,3 Z",
    }


def sack_icon(bg, body, tie, stripe, accent):
    return [
        bg_circle(bg),
        {"fill": tie, "d": "M18,11 L30,11 L28,16 L20,16 Z"},
        {"fill": body, "d": "M17,16 L31,16 C35,20 37,27 36,34 C35,37 32,39 24,39 C16,39 13,37 12,34 C11,27 13,20 17,16 Z"},
        {"fill": stripe, "d": "M15,24 L33,24 L33,28 L15,28 Z"},
        {"fill": accent, "d": "M18,15 L30,15 L30,17.5 L18,17.5 Z"},
        {"stroke": accent, "sw": "1.6", "d": "M20,32 L28,32"},
    ]


def bowl_icon(bg, bowl, rim, content, grain):
    return [
        bg_circle(bg),
        {"fill": content, "d": "M12,24 C14,17 19,14 24,14 C29,14 34,17 36,24 Z"},
        {"fill": grain, "d": "M18,19 L21,19 L20,22 L17,22 Z M24,17 L27,17 L26,20 L23,20 Z M28,20 L31,20 L30,23 L27,23 Z"},
        {"fill": bowl, "d": "M10,24 L38,24 C37,33 32,38 24,38 C16,38 11,33 10,24 Z"},
        {"fill": rim, "d": "M10,23 L38,23 L38,26 L10,26 Z"},
    ]


def pouch_icon(bg, body, top_band, label, badge):
    return [
        bg_circle(bg),
        {"fill": body, "d": "M14,10 L34,10 L36,38 L12,38 Z"},
        {"fill": top_band, "d": "M14,10 L34,10 L34.4,15 L13.6,15 Z"},
        {"fill": label, "d": "M16,19 L32,19 L32,31 L16,31 Z"},
        {"fill": badge, "d": "M24,21 C26.2,21 28,22.8 28,25 C28,27.2 26.2,29 24,29 C21.8,29 20,27.2 20,25 C20,22.8 21.8,21 24,21 Z"},
    ]


def milk_pouch_icon(bg, pouch_color, band_color, drop_color):
    return [
        bg_circle(bg),
        {"fill": pouch_color, "d": "M13,11 L35,11 L36,37 L12,37 Z"},
        {"fill": band_color, "d": "M13,11 L35,11 L35.2,16 L12.8,16 Z"},
        {"fill": "#FFFFFF", "d": "M16,19 L32,19 L32,33 L16,33 Z"},
        {"fill": drop_color, "d": "M24,21 C24,21 28.5,25.5 28.5,28.2 C28.5,30.5 26.5,32 24,32 C21.5,32 19.5,30.5 19.5,28.2 C19.5,25.5 24,21 24,21 Z"},
    ]


def bottle_icon(bg, cap, body, label, drop):
    return [
        bg_circle(bg),
        {"fill": cap, "d": "M20,8 L28,8 L28,12 L20,12 Z"},
        {"fill": body, "d": "M21,12 L27,12 L29,17 L32,20 L32,38 C32,39.5 30.5,40 24,40 C17.5,40 16,39.5 16,38 L16,20 L19,17 Z"},
        {"fill": label, "d": "M17,22 L31,22 L31,34 L17,34 Z"},
        {"fill": drop, "d": "M24,24 C24,24 27,27.5 27,29.5 C27,31.2 25.7,32.5 24,32.5 C22.3,32.5 21,31.2 21,29.5 C21,27.5 24,24 24,24 Z"},
    ]


def jar_icon(bg, lid, body, label, detail):
    return [
        bg_circle(bg),
        {"fill": lid, "d": "M16,10 L32,10 L32,15 L16,15 Z"},
        {"fill": body, "d": "M14,16 L34,16 C35.5,18 36,22 36,34 C36,37 33.5,39 24,39 C14.5,39 12,37 12,34 C12,22 12.5,18 14,16 Z"},
        {"fill": label, "d": "M15,21 L33,21 L33,33 L15,33 Z"},
        {"fill": detail, "d": "M19,25 L29,25 L29,29 L19,29 Z"},
    ]


def block_icon(bg, main, shade, highlight):
    return [
        bg_circle(bg),
        {"fill": shade, "d": "M12,18 L34,18 L36,34 L14,34 Z"},
        {"fill": main, "d": "M11,15 L33,15 L35,31 L13,31 Z"},
        {"fill": highlight, "d": "M14,17 L30,17 L30,21 L14,21 Z"},
    ]


def fish_icon(bg, body, fin, tail, eye):
    return [
        bg_circle(bg),
        {"fill": tail, "d": "M33,24 L41,16 L39,24 L41,32 Z"},
        {"fill": fin, "d": "M18,16 L27,13 L25,19 Z M19,31 L27,35 L25,29 Z"},
        {"fill": body, "d": "M8,24 C12,17 20,15 28,18 C32,19.5 34,22 35,24 C34,26 32,28.5 28,30 C20,33 12,31 8,24 Z"},
        {"fill": eye, "d": "M14,21.5 C15.1,21.5 16,22.4 16,23.5 C16,24.6 15.1,25.5 14,25.5 C12.9,25.5 12,24.6 12,23.5 C12,22.4 12.9,21.5 14,21.5 Z"},
        {"stroke": "#FFFFFF", "sw": "1.6", "d": "M21,20 L23,28 M26,20 L28,28"},
    ]


def meat_icon(bg, outer, inner, bone):
    return [
        bg_circle(bg),
        {"fill": outer, "d": "M11,22 C11,15 18,11 26,12 C34,13 38,18 37,26 C36,33 29,37 20,36 C13,35 11,29 11,22 Z"},
        {"fill": inner, "d": "M15,23 C15,18 20,15 26,16 C31,17 33,21 32,26 C31,30 26,33 20,32 C16,31 15,27 15,23 Z"},
        {"fill": bone, "d": "M21,21 C23,21 25,22.5 25,24.5 C25,26.5 23,28 21,28 C19,28 17.5,26.5 17.5,24.5 C17.5,22.5 19,21 21,21 Z"},
    ]


def plate_icon(bg, plate, rim, food1, food2):
    return [
        bg_circle(bg),
        {"fill": rim, "d": "M24,10 C32.8,10 40,16.3 40,24 C40,31.7 32.8,38 24,38 C15.2,38 8,31.7 8,24 C8,16.3 15.2,10 24,10 Z"},
        {"fill": plate, "d": "M24,13 C31,13 37,17.9 37,24 C37,30.1 31,35 24,35 C17,35 11,30.1 11,24 C11,17.9 17,13 24,13 Z"},
        {"fill": food1, "d": "M16,20 C19,17 24,17 27,20 C27,25 24,29 19,29 C15,29 14,24 16,20 Z"},
        {"fill": food2, "d": "M29,21 C31.5,21 33.5,22.8 33.5,25 C33.5,27.2 31.5,29 29,29 C26.5,29 24.5,27.2 24.5,25 C24.5,22.8 26.5,21 29,21 Z"},
    ]


def hazard_bottle_icon(bg, bottle, cap, tri_bg, mark):
    return [
        bg_circle(bg),
        {"fill": cap, "d": "M20,8 L28,8 L28,12 L20,12 Z"},
        {"fill": bottle, "d": "M18,12 L30,12 L34,20 L34,38 L14,38 L14,20 Z"},
        {"fill": tri_bg, "d": "M24,18 L32,33 L16,33 Z"},
        {"fill": mark, "d": "M23,23 L25,23 L25,28 L23,28 Z M23,29.5 L25,29.5 L25,31.5 L23,31.5 Z"},
    ]


def machine_detergent_icon(bg, machine, drum_ring, drum_fill, mode_bar):
    return [
        bg_circle(bg),
        {"fill": machine, "d": "M12,10 L36,10 L36,38 L12,38 Z"},
        {"fill": mode_bar, "d": "M12,10 L36,10 L36,16 L12,16 Z"},
        {"fill": drum_ring, "d": "M24,19 C28.4,19 32,22.6 32,27 C32,31.4 28.4,35 24,35 C19.6,35 16,31.4 16,27 C16,22.6 19.6,19 24,19 Z"},
        {"fill": drum_fill, "d": "M24,22 C26.8,22 29,24.2 29,27 C29,29.8 26.8,32 24,32 C21.2,32 19,29.8 19,27 C19,24.2 21.2,22 24,22 Z"},
    ]


def pack_box_icon(bg, box, flap, stripe, dot):
    return [
        bg_circle(bg),
        {"fill": box, "d": "M11,14 L37,14 L37,35 L11,35 Z"},
        {"fill": flap, "d": "M11,14 L37,14 L34,19 L14,19 Z"},
        {"fill": stripe, "d": "M14,23 L34,23 L34,27 L14,27 Z"},
        {"fill": dot, "d": "M22,29 L26,29 L26,32 L22,32 Z"},
    ]


ICONS = {
    # Group 1: Staples, Rice, Millets, Dals, Flours & Sweeteners (001-012)
    "ic_shop_001": sack_icon("#FFF8E1", "#D7B377", "#8D6E63", "#EFE2C6", "#6D4C41"),
    "ic_shop_002": bowl_icon("#F5F5F5", "#5D4037", "#8D6E63", "#FFFFFF", "#E0E0E0"),
    "ic_shop_003": sack_icon("#FFF3E0", "#E8C58E", "#BF360C", "#FFFFFF", "#D84315"),
    "ic_shop_004": bowl_icon("#EFEBE9", "#6D4C41", "#8D6E63", "#A1887F", "#5D4037"),
    "ic_shop_005": bowl_icon("#FFFDE7", "#D84315", "#FF7043", "#FBC02D", "#F57F17"),
    "ic_shop_006": bowl_icon("#ECEFF1", "#455A64", "#78909C", "#FFF8E1", "#CFD8DC"),
    "ic_shop_007": bowl_icon("#FFF8E1", "#8D6E63", "#A1887F", "#FFD54F", "#BF360C"),
    "ic_shop_008": sack_icon("#FFF8E1", "#E0B973", "#795548", "#FFF3E0", "#5D4037"),
    "ic_shop_009": pouch_icon("#FFFDE7", "#F9A825", "#F57F17", "#FFF8E1", "#E65100"),
    "ic_shop_010": pouch_icon("#E3F2FD", "#1E88E5", "#1565C0", "#FFFFFF", "#90CAF9"),
    "ic_shop_011": block_icon("#FFF3E0", "#C67C2B", "#8D4E16", "#E5A852"),
    "ic_shop_012": block_icon("#EFEBE9", "#4E2715", "#2D140A", "#7B442A"),

    # Group 2: Spices, Masalas, Podis, Pickles, Dry Fruits, Oils & Ghee (013-026)
    "ic_shop_013": pouch_icon("#FFFDE7", "#FBC02D", "#F57F17", "#FFF8E1", "#F9A825"),
    "ic_shop_014": pouch_icon("#FFEBEE", "#D32F2F", "#B71C1C", "#FFCDD2", "#C62828"),
    "ic_shop_015": pouch_icon("#FBE9E7", "#E64A19", "#BF360C", "#FFE0B2", "#2E7D32"),
    "ic_shop_016": [
        bg_circle("#FFEBEE"),
        {"fill": "#C62828", "d": "M14,28 C16,18 24,14 34,15 C32,24 25,33 14,34 Z"},
        {"fill": "#E53935", "d": "M18,32 C21,23 28,19 36,21 C34,29 28,36 18,36 Z"},
        {"stroke": "#2E7D32", "sw": "2.4", "d": "M34,15 L38,11 M36,21 L40,18"},
    ],
    "ic_shop_017": jar_icon("#EFEBE9", "#5D4037", "#A1887F", "#FFF8E1", "#4E342E"),
    "ic_shop_018": [
        bg_circle("#E8F5E9"),
        {"fill": "#43A047", "d": "M14,25 C14,19 19,15 24,17 C24,23 20,28 14,25 Z"},
        {"fill": "#2E7D32", "d": "M24,29 C24,23 29,19 35,21 C35,27 30,32 24,29 Z"},
        {"stroke": "#5D4037", "sw": "2.6", "d": "M15,34 L33,14"},
    ],
    "ic_shop_019": jar_icon("#FFFDE7", "#E65100", "#FFB300", "#FFFFFF", "#D84315"),
    "ic_shop_020": block_icon("#EFEBE9", "#5D3A24", "#3B2214", "#8D5A3C"),
    "ic_shop_021": jar_icon("#FFEBEE", "#B71C1C", "#D84315", "#FFF3E0", "#FF8F00"),
    "ic_shop_022": [
        bg_circle("#FFF8E1"),
        {"fill": "#F3D39C", "d": "M14,24 C14,16 22,13 26,17 C23,19 21,23 23,27 C26,30 22,35 17,33 C14,31 14,27 14,24 Z"},
        {"fill": "#C68B59", "d": "M27,19 C31,15 36,18 35,25 C34,31 29,34 26,30 C25,26 25,22 27,19 Z"},
    ],
    "ic_shop_023": [
        bg_circle("#F3E5F5"),
        {"fill": "#6A1B9A", "d": "M15,20 C19,17 24,19 23,25 C22,30 16,30 14,25 C13,22 14,21 15,20 Z"},
        {"fill": "#4A148C", "d": "M25,18 C30,16 35,20 34,26 C33,32 27,34 24,29 C23,25 23,20 25,18 Z"},
        {"fill": "#8E24AA", "d": "M20,28 C24,27 27,31 25,35 C22,37 18,35 18,31 Z"},
    ],
    "ic_shop_024": bottle_icon("#FFF8E1", "#5D4037", "#B86B1A", "#FFF3E0", "#6D4C41"),
    "ic_shop_025": bottle_icon("#FFFDE7", "#F57F17", "#FBC02D", "#FFFFFF", "#F9A825"),
    "ic_shop_026": jar_icon("#FFFDE7", "#F57F17", "#FFD54F", "#FFF8E1", "#FF8F00"),

    # Group 3: Dairy, Milk Fat Colors, Bakery & Traditional TN Sweets (027-041)
    "ic_shop_027": milk_pouch_icon("#E3F2FD", "#1976D2", "#0D47A1", "#1976D2"),
    "ic_shop_028": milk_pouch_icon("#E8F5E9", "#2E7D32", "#1B5E20", "#2E7D32"),
    "ic_shop_029": milk_pouch_icon("#FFF3E0", "#EF6C00", "#E65100", "#EF6C00"),
    "ic_shop_030": milk_pouch_icon("#FCE4EC", "#D81B60", "#AD1457", "#D81B60"),
    "ic_shop_031": [
        bg_circle("#ECEFF1"),
        {"fill": "#90A4AE", "d": "M18,12 L30,12 L32,18 L34,37 L14,37 L16,18 Z"},
        {"fill": "#607D8B", "d": "M17,10 L31,10 L31,13 L17,13 Z"},
        {"fill": "#FFFFFF", "d": "M18,22 L30,22 L30,32 L18,32 Z"},
        {"stroke": "#455A64", "sw": "2.2", "d": "M19,12 C19,7 29,7 29,12"},
    ],
    "ic_shop_032": bowl_icon("#E8EAF6", "#3949AB", "#5C6BC0", "#FFFFFF", "#C5CAE9"),
    "ic_shop_033": block_icon("#FFFDE7", "#FFFFFF", "#CFD8DC", "#FFF8E1"),
    "ic_shop_034": block_icon("#FFFDE7", "#FFD54F", "#F9A825", "#FFF9C4"),
    "ic_shop_035": pouch_icon("#ECEFF1", "#CFD8DC", "#546E7A", "#FFFFFF", "#78909C"),
    "ic_shop_036": [
        bg_circle("#FFF3E0"),
        {"fill": "#A16228", "d": "M11,21 C11,14 17,12 24,12 C31,12 37,14 37,21 L35,36 L13,36 Z"},
        {"fill": "#FFE0B2", "d": "M14,22 C14,17 18,15 24,15 C30,15 34,17 34,22 L32.5,33.5 L15.5,33.5 Z"},
        {"stroke": "#C68B59", "sw": "1.6", "d": "M19,22 L29,22 M19,27 L29,27"},
    ],
    "ic_shop_037": [
        bg_circle("#FFF8E1"),
        {"fill": "#D4883B", "d": "M10,27 C10,18 16,14 24,14 C32,14 38,18 38,27 L36,33 L12,33 Z"},
        {"fill": "#8D5524", "d": "M11,29 L37,29 L36,34 L12,34 Z"},
        {"fill": "#FFF8E1", "d": "M19,19 L21,19 L21,21 L19,21 Z M25,18 L27,18 L27,20 L25,20 Z M29,21 L31,21 L31,23 L29,23 Z"},
    ],
    "ic_shop_038": [
        bg_circle("#FFF3E0"),
        {"fill": "#D9822B", "d": "M10,33 L24,13 L38,33 Z"},
        {"fill": "#F2B05E", "d": "M14,31 L24,17 L34,31 Z"},
        {"stroke": "#8D4E16", "sw": "1.5", "d": "M17,27 L31,27"},
    ],
    "ic_shop_039": [
        bg_circle("#FCE4EC"),
        {"fill": "#F48FB1", "d": "M12,21 L36,21 L36,35 L12,35 Z"},
        {"fill": "#FFFFFF", "d": "M12,26 L36,26 L36,29 L12,29 Z"},
        {"fill": "#AD1457", "d": "M12,18 L36,18 L36,22 L12,22 Z"},
        {"fill": "#D32F2F", "d": "M24,11 C26,11 27.5,12.5 27.5,14.5 C27.5,16.5 26,18 24,18 C22,18 20.5,16.5 20.5,14.5 C20.5,12.5 22,11 24,11 Z"},
    ],
    "ic_shop_040": [
        bg_circle("#FFF8E1"),
        {"fill": "#FFB300", "d": "M18,22 C21.3,22 24,24.7 24,28 C24,31.3 21.3,34 18,34 C14.7,34 12,31.3 12,28 C12,24.7 14.7,22 18,22 Z"},
        {"fill": "#FF8F00", "d": "M30,22 C33.3,22 36,24.7 36,28 C36,31.3 33.3,34 30,34 C26.7,34 24,31.3 24,28 C24,24.7 26.7,22 30,22 Z"},
        {"fill": "#FFA000", "d": "M24,13 C27.3,13 30,15.7 30,19 C30,22.3 27.3,25 24,25 C20.7,25 18,22.3 18,19 C18,15.7 20.7,13 24,13 Z"},
    ],
    "ic_shop_041": [
        bg_circle("#E1F5FE"),
        {"fill": "#D49B54", "d": "M17,24 L31,24 L24,40 Z"},
        {"fill": "#F48FB1", "d": "M16,23 C16,17 20,13 24,13 C28,13 32,17 32,23 Z"},
        {"fill": "#FFF8E1", "d": "M19,16 C21,12 27,12 29,16 C26,18 22,18 19,16 Z"},
    ],

    # Group 4: Beverages, 20L Water Can, Biscuits, Noodles & Snacks (042-050)
    "ic_shop_042": pouch_icon("#E8F5E9", "#2E7D32", "#1B5E20", "#FFF8E1", "#6D4C41"),
    "ic_shop_043": [
        bg_circle("#EFEBE9"),
        {"fill": "#D49B38", "d": "M15,18 L33,18 L31,34 L17,34 Z"},
        {"fill": "#5D4037", "d": "M17,19 L31,19 L30.5,23 L17.5,23 Z"},
        {"fill": "#B87D20", "d": "M13,34 L35,34 L33,38 L15,38 Z"},
        {"stroke": "#8D6E63", "sw": "1.8", "d": "M20,14 L20,10 M24,14 L24,9 M28,14 L28,10"},
    ],
    "ic_shop_044": jar_icon("#EFEBE9", "#4E342E", "#795548", "#FFE082", "#D84315"),
    "ic_shop_045": bottle_icon("#E8F5E9", "#D32F2F", "#43A047", "#FFF59D", "#FFFFFF"),
    "ic_shop_046": [
        bg_circle("#E1F5FE"),
        {"fill": "#0277BD", "d": "M20,8 L28,8 L28,12 L20,12 Z"},
        {"fill": "#29B6F6", "d": "M18,12 L30,12 L34,17 L34,37 C34,39 32,40 24,40 C16,40 14,39 14,37 L14,17 Z"},
        {"stroke": "#0288D1", "sw": "2.0", "d": "M15,22 L33,22 M15,28 L33,28 M15,34 L33,34"},
        {"fill": "#E1F5FE", "d": "M29,18 L32,18 L32,25 L29,25 Z"},
    ],
    "ic_shop_047": pack_box_icon("#FFF8E1", "#D87A2B", "#A65417", "#FFE082", "#6D4C41"),
    "ic_shop_048": [
        bg_circle("#FFFDE7"),
        {"fill": "#FBC02D", "d": "M12,13 L36,13 L36,35 L12,35 Z"},
        {"fill": "#D32F2F", "d": "M12,13 L36,13 L36,18 L12,18 Z"},
        {"stroke": "#E65100", "sw": "2.2", "d": "M16,23 Q20,20 24,23 Q28,26 32,23 M16,29 Q20,26 24,29 Q28,32 32,29"},
    ],
    "ic_shop_049": bottle_icon("#FFEBEE", "#2E7D32", "#D32F2F", "#FFF8E1", "#C62828"),
    "ic_shop_050": pouch_icon("#FFF3E0", "#FB8C00", "#E65100", "#FFF8E1", "#D84315"),

    # Group 5: Personal Care, Baby, Hygiene & Discreet Packs (051-060)
    "ic_shop_051": block_icon("#FCE4EC", "#F06292", "#C2185B", "#F8BBD0"),
    "ic_shop_052": bottle_icon("#EDE7F6", "#4527A0", "#7E57C2", "#FFFFFF", "#B39DDB"),
    "ic_shop_053": bottle_icon("#E8F5E9", "#1B5E20", "#388E3C", "#FFFDE7", "#2E7D32"),
    "ic_shop_054": [
        bg_circle("#E3F2FD"),
        {"fill": "#1976D2", "d": "M10,20 L33,16 L33,32 L10,28 Z"},
        {"fill": "#FFFFFF", "d": "M16,21 L28,19.5 L28,28.5 L16,27 Z"},
        {"fill": "#0D47A1", "d": "M33,21 L38,21 L38,27 L33,27 Z"},
    ],
    "ic_shop_055": [
        bg_circle("#ECEFF1"),
        {"fill": "#455A64", "d": "M15,12 L33,12 L33,19 L15,19 Z"},
        {"fill": "#90A4AE", "d": "M17,14 L31,14 L31,16.5 L17,16.5 Z"},
        {"fill": "#1976D2", "d": "M22,19 L26,19 L26,38 L22,38 Z"},
    ],
    "ic_shop_056": [
        bg_circle("#E1F5FE"),
        {"fill": "#FFFFFF", "d": "M12,15 L36,15 L36,24 C36,31 30,36 24,36 C18,36 12,31 12,24 Z"},
        {"fill": "#29B6F6", "d": "M12,15 L36,15 L36,20 L12,20 Z"},
        {"fill": "#0288D1", "d": "M12,20 L18,20 L18,24 L12,24 Z M30,20 L36,20 L36,24 L30,24 Z"},
    ],
    "ic_shop_057": jar_icon("#FFF8E1", "#0288D1", "#FFFFFF", "#FFE082", "#1976D2"),
    "ic_shop_058": pack_box_icon("#F3E5F5", "#8E24AA", "#6A1B9A", "#E1BEE7", "#FFFFFF"),
    "ic_shop_059": pack_box_icon("#E0F2F1", "#00897B", "#00695C", "#B2DFDB", "#FFFFFF"),
    "ic_shop_060": [
        bg_circle("#E0F7FA"),
        {"fill": "#00838F", "d": "M22,11 L26,11 L26,16 L22,16 Z M19,10 L30,10 L30,12.5 L19,12.5 Z"},
        {"fill": "#26C6DA", "d": "M16,16 L32,16 L34,37 L14,37 Z"},
        {"fill": "#FFFFFF", "d": "M18,23 L30,23 L30,32 L18,32 Z"},
    ],

    # Group 6: Cleaning, Detergents, Hazards, Pest & Pooja (061-072)
    "ic_shop_061": pouch_icon("#E3F2FD", "#1E88E5", "#0D47A1", "#FFFFFF", "#FFC107"),
    "ic_shop_062": machine_detergent_icon("#E3F2FD", "#1565C0", "#FFFFFF", "#42A5F5", "#FFC107"),
    "ic_shop_063": machine_detergent_icon("#EDE7F6", "#4527A0", "#FFFFFF", "#FF7043", "#D84315"),
    "ic_shop_064": bottle_icon("#E8F5E9", "#FBC02D", "#43A047", "#FFF9C4", "#2E7D32"),
    "ic_shop_065": bottle_icon("#E0F2F1", "#004D40", "#26A69A", "#FFFFFF", "#00796B"),
    "ic_shop_066": hazard_bottle_icon("#FFEBEE", "#B71C1C", "#212121", "#FFEB3B", "#B71C1C"),
    "ic_shop_067": [
        bg_circle("#E8F5E9"),
        {"stroke": "#2E7D32", "sw": "3.0", "d": "M24,24 C24,20 28,20 28,24 C28,29 20,30 19,24 C18,17 26,14 32,18 C36,22 35,32 26,35 C18,37 12,31 13,22"},
        {"fill": "#FF5722", "d": "M12,20 L15,20 L15,23 L12,23 Z"},
    ],
    "ic_shop_068": hazard_bottle_icon("#FFEBEE", "#424242", "#D32F2F", "#FFC107", "#212121"),
    "ic_shop_069": [
        bg_circle("#FFF3E0"),
        {"fill": "#6D4C41", "d": "M14,34 L34,34 L32,38 L16,38 Z"},
        {"stroke": "#5D4037", "sw": "2.2", "d": "M20,34 L16,16 M24,34 L24,14 M28,34 L32,16"},
        {"stroke": "#FF8F00", "sw": "1.8", "d": "M24,12 Q26,9 23,7"},
    ],
    "ic_shop_070": [
        bg_circle("#FFF8E1"),
        {"fill": "#8D6E63", "d": "M13,28 L35,28 L32,36 L16,36 Z"},
        {"fill": "#FFFFFF", "d": "M18,22 L30,22 L30,28 L18,28 Z"},
        {"fill": "#FF6F00", "d": "M24,11 C24,11 28,16 28,19 C28,21 26.2,22.5 24,22.5 C21.8,22.5 20,21 20,19 C20,16 24,11 24,11 Z"},
    ],
    "ic_shop_071": [
        bg_circle("#FFF3E0"),
        {"fill": "#E65100", "d": "M10,28 L38,28 C35,34 30,37 24,37 C18,37 13,34 10,28 Z"},
        {"fill": "#FFB300", "d": "M24,11 C24,11 29,18 29,22 C29,25 26.8,27 24,27 C21.2,27 19,25 19,22 C19,18 24,11 24,11 Z"},
        {"fill": "#FFF59D", "d": "M24,16 C24,16 26.5,20 26.5,22.5 C26.5,24 25.4,25 24,25 C22.6,25 21.5,24 21.5,22.5 C21.5,20 24,16 24,16 Z"},
    ],
    "ic_shop_072": [
        bg_circle("#FFFDE7"),
        {"fill": "#FBC02D", "d": "M13,18 L35,18 L34,38 L14,38 Z"},
        {"stroke": "#F57F17", "sw": "2.6", "d": "M19,18 C19,11 29,11 29,18"},
        {"fill": "#D32F2F", "d": "M24,24 C26.2,24 28,25.8 28,28 C28,30.2 26.2,32 24,32 C21.8,32 20,30.2 20,28 C20,25.8 21.8,24 24,24 Z"},
    ],

    # Group 7: Meat, Fish, Karuvadu, Eggs & Hotel/Mess (073-085)
    "ic_shop_073": meat_icon("#FFEBEE", "#EF9A9A", "#E57373", "#FFF8E1"),
    "ic_shop_074": meat_icon("#FBE9E7", "#C62828", "#8E0000", "#FFE0B2"),
    "ic_shop_075": meat_icon("#FFEBEE", "#B71C1C", "#D32F2F", "#FFFFFF"),
    "ic_shop_076": fish_icon("#E0F7FA", "#0288D1", "#01579B", "#0277BD", "#FFFFFF"),
    "ic_shop_077": fish_icon("#E0F2F1", "#00897B", "#004D40", "#00695C", "#FFFFFF"),
    "ic_shop_078": fish_icon("#EFEBE9", "#8D6E63", "#5D4037", "#6D4C41", "#FFF8E1"),
    "ic_shop_079": [
        bg_circle("#FFEBEE"),
        {"fill": "#F4511E", "d": "M14,26 C14,16 22,12 31,15 C35,17 36,22 33,25 C30,27 26,25 25,22 C22,22 20,25 22,29 C24,32 29,31 32,33 C26,37 14,35 14,26 Z"},
        {"fill": "#FFFFFF", "d": "M28,17 C29,17 29.8,17.8 29.8,18.8 C29.8,19.8 29,20.6 28,20.6 C27,20.6 26.2,19.8 26.2,18.8 C26.2,17.8 27,17 28,17 Z"},
    ],
    "ic_shop_080": [
        bg_circle("#FFF8E1"),
        {"fill": "#FFE0B2", "d": "M18,14 C22,14 25,20 25,27 C25,32 22,35 18,35 C14,35 11,32 11,27 C11,20 14,14 18,14 Z"},
        {"fill": "#FFFFFF", "d": "M30,16 C34,16 37,22 37,28 C37,33 34,36 30,36 C26,36 23,33 23,28 C23,22 26,16 30,16 Z"},
    ],
    "ic_shop_081": plate_icon("#FFF3E0", "#2E7D32", "#1B5E20", "#FFFFFF", "#FFF8E1"),
    "ic_shop_082": plate_icon("#FFF3E0", "#FFE0B2", "#E65100", "#D9822B", "#D84315"),
    "ic_shop_083": bowl_icon("#FCE4EC", "#AD1457", "#880E4F", "#FFB300", "#D84315"),
    "ic_shop_084": plate_icon("#E8F5E9", "#43A047", "#2E7D32", "#FFFFFF", "#FBC02D"),
    "ic_shop_085": pack_box_icon("#ECEFF1", "#455A64", "#263238", "#90A4AE", "#FFFFFF"),
}

assert len(ICONS) == 85, f"Expected 85 icons, found {len(ICONS)}"

for name, paths in sorted(ICONS.items()):
    path = os.path.join(OUT_DIR, f"{name}.xml")
    with open(path, "w", encoding="utf-8") as f:
        f.write(make_xml(paths))

print(f"Generated {len(ICONS)} South Indian Vector XML drawables in {OUT_DIR}")
