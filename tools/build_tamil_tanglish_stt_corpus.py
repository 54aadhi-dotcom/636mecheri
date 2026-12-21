#!/usr/bin/env python3
"""
Builds 100% offline Tamil & Tanglish 5-Dialect Phonetic STT Corpus covering ALL 834+ products
(MasterCatalogSeeder 1..160 + MultiShopStarterCatalog 201..820 + catalog_pack_v1.mpak 1001+).
Zero hardcoded third-party brands.
"""
import gzip
import json
import os
import re
import struct
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SEEDER1 = os.path.join(ROOT, "app/src/main/java/com/mecheri636/offline/data/db/MasterCatalogSeeder.kt")
SEEDER2 = os.path.join(ROOT, "app/src/main/java/com/mecheri636/offline/data/db/MultiShopStarterCatalog.kt")
MPAK = os.path.join(ROOT, "app/src/main/assets/catalog_pack_v1.mpak")
OUT_GZ = os.path.join(ROOT, "app/src/main/assets/tamil_tanglish_stt_v1.gz")
OUT_HOTWORDS = os.path.join(ROOT, "tools/generated_tamil_tanglish_hotwords.txt")

# Tamil Unicode -> Tanglish transliteration tables
UYIR = {
    "அ": "a", "ஆ": "aa", "இ": "i", "ஈ": "ee", "உ": "u", "ஊ": "oo",
    "எ": "e", "ஏ": "ae", "ஐ": "ai", "ஒ": "o", "ஓ": "oa", "ஔ": "au", "ஃ": "h",
}
MEI = {
    "க": "k", "ங": "ng", "ச": "ch", "ஞ": "nj", "ட": "t", "ண": "n",
    "த": "th", "ந": "n", "ன": "n", "ப": "p", "ம": "m", "ய": "y",
    "ர": "r", "ற": "r", "ல": "l", "ள": "l", "ழ": "zh", "வ": "v",
    "ஜ": "j", "ஷ": "sh", "ஸ": "s", "ஹ": "h",
}
VOWEL_SIGNS = {
    "ா": "aa", "ி": "i", "ீ": "ee", "ு": "u", "ூ": "oo",
    "ெ": "e", "ே": "ae", "ை": "ai", "ொ": "o", "ோ": "oa", "ௌ": "au", "்": "",
}

def tamil_to_tanglish(text: str) -> str:
    out = []
    i = 0
    n = len(text)
    while i < n:
        ch = text[i]
        if ch in UYIR:
            out.append(UYIR[ch])
            i += 1
        elif ch in MEI:
            base = MEI[ch]
            if i + 1 < n and text[i + 1] in VOWEL_SIGNS:
                out.append(base + VOWEL_SIGNS[text[i + 1]])
                i += 2
            else:
                out.append(base + "a")
                i += 1
        elif ch in VOWEL_SIGNS:
            out.append(VOWEL_SIGNS[ch])
            i += 1
        elif ch.isascii() and (ch.isalnum() or ch in " -"):
            out.append(ch.lower())
            i += 1
        else:
            out.append(" ")
            i += 1
    return re.sub(r"\s+", " ", "".join(out)).strip()

def to_phonetic_skeleton(text: str) -> str:
    """
    Articulatory sound-family skeleton matching Kotlin TamilPhoneticNormalizer:
    Collapses ழ/ள/ல/ய -> l, ண/ன/ந -> n, ற/ர -> r, stops (k/g, s/c/j, t/d, p/b/v/f),
    and drops duplicate letters & internal unstressed vowels for mispronunciation tolerance.
    """
    s = tamil_to_tanglish(text).lower()
    s = re.sub(r"[^a-z0-9 ]+", " ", s)
    # Multi-char Tanglish normalizations first
    for old, new in [
        ("zh", "l"), ("sh", "s"), ("ch", "s"), ("th", "t"), ("dh", "t"),
        ("bh", "p"), ("ph", "p"), ("kh", "k"), ("gh", "k"), ("ng", "n"),
        ("nj", "n"), ("aa", "a"), ("ee", "i"), ("ii", "i"), ("oo", "u"),
        ("uu", "u"), ("ae", "e"), ("oa", "o"), ("ai", "e"), ("au", "o"),
        ("ou", "o"), ("ow", "o"),
    ]:
        s = s.replace(old, new)
    # Single-char articulatory family collapses
    trans = str.maketrans({
        "g": "k", "c": "s", "j": "s", "z": "s",
        "d": "t", "b": "p", "v": "p", "f": "p", "w": "p",
        "y": "l", "h": "",
    })
    s = s.translate(trans)
    tokens = []
    for tok in s.split():
        # Deduplicate adjacent letters
        dedup = re.sub(r"(.)\1+", r"\1", tok)
        if len(dedup) <= 2:
            if dedup:
                tokens.append(dedup)
            continue
        # Keep leading vowel if word starts with vowel, strip internal vowels for skeleton stability
        lead = dedup[0]
        rest = re.sub(r"[aeiou]", "", dedup[1:])
        skel = (lead + rest) if rest else dedup
        skel = re.sub(r"(.)\1+", r"\1", skel)
        if skel:
            tokens.append(skel)
    return " ".join(tokens)

# 5-Dialect Tamil + Uneducated Fast-Speech + Rural English Accent Substring Rules
DIALECT_WORD_EXPANSIONS = {
    # Spices & Powders
    "turmeric": ["மஞ்சள்", "மஞ்ச", "மஞ்சலு", "மஞ்சத்தூள்", "மஞ்சப்பொடி", "manjal", "manja", "manjalu", "manja podi", "tarmarik", "termari"],
    "chilli": ["மிளகாய்", "மொளகா", "மெளகா", "மிளகா", "வத்தல்", "milagai", "molaga", "melaga", "vathal", "silli", "chilly"],
    "coriander": ["கொத்தமல்லி", "கொத்துமல்லி", "மல்லி", "தனியா", "kothamalli", "kothumalli", "malli", "dhaniya", "thaniyah", "koriyandar"],
    "pepper": ["மிளகு", "மெளகு", "மொளகு", "milagu", "melagu", "molagu", "peppar"],
    "cumin": ["சீரகம்", "ஜீரகம்", "சிரகம்", "seeragam", "jeeragam", "jeera"],
    "fennel": ["சோம்பு", "பெருஞ்சீரகம்", "sombu", "perunjeeragam"],
    "fenugreek": ["வெந்தயம்", "வெந்தயோ", "vendhayam", "venthiyam", "methi"],
    "mustard": ["கடுகு", "கடுவு", "kadugu", "kaduvu"],
    "asafoetida": ["பெருங்காயம்", "காயம்", "perungayam", "kayam", "hing"],
    "tamarind": ["புளி", "puli"],
    "cardamom": ["ஏலக்காய்", "ஏலக்கா", "elakkai", "elakka", "elaichi"],
    "clove": ["கிராம்பு", "லவங்கம்", "krambu", "kirambu", "lavangam"],
    "cinnamon": ["பட்டை", "லவங்கப்பட்டை", "pattai", "patta"],
    "garam masala": ["கரம் மசாலா", "கரமசாலா", "garam masala", "karam masala"],
    "sambar": ["சாம்பார்", "சாம்பாரு", "sambar", "sambaru"],
    "rasam": ["ரசம்", "ரசோ", "rasam"],
    "powder": ["தூள்", "தூல்", "பொடி", "பவுடர்", "thool", "thol", "podi", "pavudar", "powder"],

    # Oils & Ghee
    "oil": ["எண்ணெய்", "எண்ணெ", "என்னெ", "ஆயில்", "ennai", "enne", "yenna", "aayil", "oil"],
    "gingelly": ["நல்லெண்ணெய்", "நல்லெண்ணெ", "நல்லென்னெ", "எள்ளு எண்ணெய்", "nallennai", "nallenne", "nallenna", "sesame oil"],
    "groundnut": ["கடலை எண்ணெய்", "கடலெண்ணெய்", "கடலெண்ணெ", "மல்லாட்டை எண்ணெய்", "kadalai ennai", "kadalenne", "mallattai ennai"],
    "coconut": ["தேங்காய்", "தேங்கா", "thengai", "thenga", "koko"],
    "sunflower": ["சூரியகாந்தி", "சன்ஃபிளவர்", "சன்பிளவர்", "suryakanthi", "sunflavar"],
    "castor": ["விளக்கெண்ணெய்", "ஆமணக்கு", "vilakkennai", "vilakkenne"],
    "ghee": ["நெய்", "நெய்யி", "nei", "ney", "neyyi", "gee"],

    # Rice, Grains, Dals, Sugar, Jaggery, Salt
    "rice": ["அரிசி", "அருசி", "arisi", "arusi", "rais"],
    "ponni": ["பொன்னி", "பொன்னி அரிசி", "ponni", "ponni arisi"],
    "idli": ["இட்லி", "இட்டிலி", "idli", "ittili"],
    "toor": ["துவரம்", "தோரம்", "துவரம்பருப்பு", "தோரம்பருப்பு", "thuvaram", "thooram", "thovaram", "toor dal"],
    "urad": ["உளுந்து", "உளுத்தம்", "உளுத்தம்பருப்பு", "ulundhu", "ulutham", "urad dal"],
    "moong": ["பாசிப்பருப்பு", "பாசிப்பயறு", "பச்சைப்பயறு", "pasi paruppu", "pasi payaru", "pachai payaru", "payir"],
    "chana": ["கடலைப்பருப்பு", "கொண்டைக்கடலை", "kadalai paruppu", "kondakadalai", "kadala"],
    "dal": ["பருப்பு", "பருபு", "paruppu", "parupu", "daal"],
    "sugar": ["சர்க்கரை", "சக்கரை", "சக்கர", "சீனி", "sarkarai", "sakkarai", "sakkara", "seeni", "sogar", "sugar"],
    "jaggery": ["வெல்லம்", "மண்ட வெல்லம்", "மண்டை வெல்லம்", "நாட்டு வெல்லம்", "கருப்பட்டி", "vellam", "manda vellam", "karupatti"],
    "salt": ["உப்பு", "கல்லுப்பு", "தூள் உப்பு", "uppu", "kalluppu", "thool uppu", "saalt"],
    "flour": ["மாவு", "ஆட்டா", "மைதா", "maavu", "mavu", "aatta", "maida"],
    "wheat": ["கோதுமை", "கோதும", "godhumai", "kothumai", "gothuma", "veet"],
    "rava": ["ரவை", "ரவா", "சூஜி", "ravai", "rava", "sooji"],
    "ragi": ["கேழ்வரகு", "கேப்பை", "கேப்ப", "ராகி", "kelvaragu", "keppai", "keppa", "ragi"],

    # Vegetables, Tubers, Greens & Fruits
    "tomato": ["தக்காளி", "தக்காலி", "தக்காளிப்பழம்", "thakkali", "takkali", "thakali", "tomatto"],
    "onion": ["வெங்காயம்", "வெங்காயோ", "வங்காயம்", "vengayam", "venkayam", "vangayam", "aniyan"],
    "small onion": ["சின்ன வெங்காயம்", "சாம்பார் வெங்காயம்", "சின்ன வெங்காயோ", "chinna vengayam", "sambar vengayam"],
    "potato": ["உருளைக்கிழங்கு", "உருளை", "உருள", "கெழங்கு", "urulai", "urula", "urulakizhangu", "kelangu", "pottatto"],
    "garlic": ["பூண்டு", "பூடு", "வெள்ளைப்பூண்டு", "வெள்ளப்பூடு", "poondu", "poodu", "vellapoondu", "vellapoodu"],
    "ginger": ["இஞ்சி", "inji", "jinjar"],
    "ladies finger": ["வெண்டைக்காய்", "வெண்டக்கா", "வெண்டை", "vendakkai", "vendakka", "bhendi"],
    "brinjal": ["கத்திரிக்காய்", "கத்தரிக்கா", "கத்திரி", "kathirikkai", "kathirikka", "kathiri"],
    "drumstick": ["முருங்கைக்காய்", "முருங்கக்கா", "முருங்கை", "murungakkai", "murungakka", "murungai"],
    "curry leaves": ["கறிவேப்பிலை", "கருவேப்பிலை", "கருவப்ல", "கருவேப்பில", "karuveppilai", "kariveppilai", "karuvapla"],
    "green chilli": ["பச்சை மிளகாய்", "பச்ச மொளகா", "பச்சை மொளகா", "pachai milagai", "pacha molaga"],
    "cabbage": ["முட்டைகோஸ்", "கோஸ்", "muttaikos", "muttaikose", "kos", "kabej"],
    "cauliflower": ["காலிஃபிளவர்", "பூக்கோஸ்", "காலிபிளவர்", "cauliflower", "kaaliflavar", "pookos"],
    "carrot": ["கேரட்", "காரட்", "kerat", "kaarat", "carrot"],
    "beans": ["பீன்ஸ்", "பீன்சு", "beens", "beans"],
    "beetroot": ["பீட்ரூட்", "பீட்ரூட்டு", "beetroot", "beetruut"],
    "radish": ["முள்ளங்கி", "முல்லங்கி", "mullangi", "mulangi"],
    "snake gourd": ["புடலங்காய்", "புடலங்கா", "புடலை", "pudalangai", "pudalanga", "podalanga"],
    "bottle gourd": ["சுரைக்காய்", "சொரக்கா", "சுரக்கா", "suraikkai", "sorakkai", "sorakka"],
    "bitter gourd": ["பாகற்காய்", "பாவக்கா", "பாவக்காய்", "pagarkai", "pavakkai", "pavakka"],
    "ivy gourd": ["கோவக்காய்", "கோவக்கா", "kovakkai", "kovakka"],
    "ridge gourd": ["பீர்க்கங்காய்", "பீர்க்கங்கா", "peerkangai", "peerkanga"],
    "pumpkin": ["பூசணிக்காய்", "பூசணிக்கா", "பரங்கிக்காய்", "poosanikkai", "poosanikka", "parangikkai"],
    "banana": ["வாழைப்பழம்", "வாலப்பழம்", "வாயப்பயம்", "வாழப்பழம்", "பழம்", "vazhaipazham", "valapazham", "vayapayam", "pazham", "banana"],
    "lemon": ["எலுமிச்சை", "எலுமிச்சம்", "எலுமிச்சம்பழம்", "லெமன்", "elumichai", "elumicham", "leman"],
    "spinach": ["கீரை", "கீர", "keerai", "keera"],
    "greens": ["கீரை", "கீர", "keerai", "keera"],

    # Dairy, Eggs, Tea, Coffee, Bakery, Snacks, Meat, Fish, Home
    "milk": ["பால்", "பாலு", "paal", "paalu", "milk"],
    "curd": ["தயிர்", "தயிரு", "thayir", "thayiru", "kerd"],
    "buttermilk": ["மோர்", "மோரு", "mor", "moru"],
    "egg": ["முட்டை", "முட்ட", "muttai", "mutta", "eggu"],
    "tea": ["டீ", "தேயிலை", "டீத்தூள்", "tea", "theeyilai", "tea thool", "chaaya"],
    "coffee": ["காபி", "காஃபி", "காபித்தூள்", "kaapi", "kafi", "coffee"],
    "biscuit": ["பிஸ்கட்", "பிஸ்கெட்", "biskat", "bisket", "biscuit"],
    "bread": ["பிரெட்", "ரொட்டி", "bred", "rotti", "bread"],
    "bun": ["பன்", "பன்னு", "ban", "bannu", "bun"],
    "soap": ["சோப்பு", "சோப்", "soppu", "sop", "soap"],
    "shampoo": ["ஷாம்பு", "சாம்பு", "sampu", "saampu", "shampoo"],
    "detergent": ["சர்ப்", "துணி சோப்பு", "வாஷிங் பவுடர்", "sarf", "surf", "thuni soppu", "washing powder"],
    "toothpaste": ["பேஸ்ட்", "பற்பசை", "டூத்பேஸ்ட்", "pest", "paste", "parpasai"],
    "matchbox": ["தீப்பெட்டி", "தீப்பட்டி", "theepetti", "theepatti"],
    "candle": ["மெழுகுவர்த்தி", "மெலுகுவர்த்தி", "mezhuguvarththi", "kandil"],
    "camphor": ["கற்பூரம்", "சூடம்", "karpooram", "soodam", "choodam"],
    "incense": ["ஊதுபத்தி", "பத்தி", "oodhubathi", "bathi", "agarbatti"],
    "chicken": ["கோழி", "சிக்கன்", "கோழிக்கறி", "kozhi", "koli", "sikan", "chicken"],
    "mutton": ["ஆட்டுக்கறி", "மட்டன்", "கறி", "aattukari", "mattan", "mutton", "kari"],
    "fish": ["மீன்", "மீனு", "meen", "meenu", "fis"],
    "dry fish": ["கருவாடு", "கருவாட்டு", "karuvadu", "karuvaadu"],
    "water": ["தண்ணீர்", "தண்ணி", "கேன் தண்ணி", "வாட்டர்", "thanneer", "thanni", "can thanni", "vaattar"],
    "parotta": ["பரோட்டா", "புரோட்டா", "parotta", "purotta"],
    "dosa": ["தோசை", "தோச", "dhosai", "dosa", "thosa"],
    "pongal": ["பொங்கல்", "பொங்கலு", "pongal"],
    "vada": ["வடை", "வட", "vadai", "vada"],
    "biryani": ["பிரியாணி", "பிரியானி", "biryani", "biriyani"],
}

NON_EDIBLE_CATS = {"POOJA", "POOJ", "GROC_HOME", "HOME", "CLEAN", "CHEM", "PERSONAL", "STATIONERY", "HARDWARE", "PET"}
NON_EDIBLE_KEYWORDS = (
    "pooja", "puja", "lamp oil", "deepam", "camphor", "karpooram", "incense", "agarbatti",
    "vibhuti", "kumkum", "sandalwood", "javadhu", "soap", "shampoo", "detergent", "washing",
    "dishwash", "phenyl", "bleach", "acid", "cleaner", "mosquito", "coil", "rat ", "poison",
    "toothpaste", "toothbrush", "napkin", "sanitary", "diaper", "matchbox", "candle", "broom",
    "mop", "scrubber", "sponge", "battery", "bulb", "pen ", "pencil", "notebook", "tape",
    "glue", "blade", "razor", "talcum", "lotion", "hair oil", "hair dye", "disinfectant",
    "fabric", "starch", "blue liquid", "mothball", "naphthalene", "non-edible", "non edible"
)
EDIBLE_OVERRIDE_KEYWORDS = (
    "cooking", "edible", "drinking water", "mineral water", "soda", "milk", "curd", "ghee",
    "rice", "dal", "flour", "sugar", "salt", "jaggery", "pickle", "papad", "appalam",
    "vathal", "noodles", "vermicelli", "biscuit", "bread", "cake", "snack", "mixture",
    "murukku", "tea", "coffee", "juice", "honey", "jam", "sauce", "ketchup"
)

def is_non_edible_product(cat: str, en: str, ta: str) -> bool:
    en_l = f" {en.lower()} "
    ta_l = ta
    if "non-edible" in en_l or "non edible" in en_l or "pooja" in en_l or "பூஜை" in ta_l or "விளக்கு" in ta_l:
        return True
    if any(k in en_l for k in NON_EDIBLE_KEYWORDS):
        return True
    if cat.upper() in NON_EDIBLE_CATS and not any(k in en_l for k in EDIBLE_OVERRIDE_KEYWORDS):
        return True
    return False

def load_all_products():
    products = {}
    pat = re.compile(
        r'\b(?:p|item)\(\s*(\d+)\s*,\s*"([^"]*)"\s*,\s*"[^"]*"\s*,\s*"[^"]*"\s*,\s*"([^"]+)"\s*,\s*"([^"]+)"\s*,\s*"([^"]+)"'
    )
    c1 = c2 = c3 = 0
    for idx, path in enumerate((SEEDER1, SEEDER2), start=1):
        txt = open(path, "r", encoding="utf-8").read()
        for m in pat.finditer(txt):
            pid = int(m.group(1))
            cat, en, ta, unit = m.group(2), m.group(3), m.group(4), m.group(5)
            products[pid] = {"id": pid, "cat": cat, "en": en, "ta": ta, "unit": unit, "kw": ""}
            if idx == 1:
                c1 += 1
            else:
                c2 += 1

    raw = open(MPAK, "rb").read()
    cat3_len = struct.unpack(">4sHHIII", raw[:20])[3]
    data = json.loads(gzip.decompress(raw[20:20 + cat3_len]).decode("utf-8"))
    for row in data.get("items", []):
        pid = int(row[0])
        cat, en, ta, unit = str(row[1]), str(row[2]), str(row[3]), str(row[4])
        kw = str(row[6]) if len(row) > 6 else ""
        products[pid] = {"id": pid, "cat": cat, "en": en, "ta": ta, "unit": unit, "kw": kw}
        c3 += 1
    return products, (c1, c2, c3), data.get("packVersion", 0)

def generate_colloquial_tamil_variants(ta: str):
    out = set()
    clean = re.sub(r"\([^)]*\)", "", ta).strip()
    if not clean:
        return out
    out.add(clean)
    # 5-Dialect colloquial Tamil spelling reductions
    replacements = [
        ("ழ", "ல"), ("ழ", "ள"), ("ழ", "ய"),
        ("ள", "ல"), ("ண", "ன"), ("ற", "ர"),
        ("க்காய்", "க்கா"), ("க்காய்", "காய்"),
        ("க்கிழங்கு", "கெழங்கு"), ("க்கிழங்கு", ""),
        ("ப்பழம்", "ப்பயம்"), ("பழம்", "பயம்"),
        ("மிளகாய்", "மொளகா"), ("எண்ணெய்", "எண்ணெ"),
        ("சர்க்கரை", "சக்கர"), ("மஞ்சள்", "மஞ்ச"),
        ("பூண்டு", "பூடு"), ("வெங்காயம்", "வெங்காயோ"),
        ("துவரம்", "தோரம்"), ("பருப்பு", "பருபு"),
        ("தூள்", "பொடி"), ("தூள்", "தூல்"),
        ("ை", ""),
    ]
    for old, new in replacements:
        if old in clean:
            v = re.sub(r"\s+", " ", clean.replace(old, new)).strip()
            if len(v) >= 2:
                out.add(v)
    return out

def build_aliases_for(prod):
    en = prod["en"].strip()
    ta = prod["ta"].strip()
    kw = prod["kw"].strip()
    en_clean = re.sub(r"\([^)]*\)", "", en).strip()
    en_l = en_clean.lower()

    aliases = []
    seen = set()
    def add(x: str):
        c = re.sub(r"[|\r\n,]+", " ", x).strip()
        c = re.sub(r"\s+", " ", c)
        if len(c) < 2:
            return
        k = c.lower()
        if k not in seen:
            seen.add(k)
            aliases.append(c)

    # 1. Primary Tamil & English
    add(ta)
    add(en_clean)
    add(en)

    # 2. Automatic Tamil -> Tanglish + dialect Tamil variants
    ta_tang = tamil_to_tanglish(ta)
    add(ta_tang)
    add(ta_tang.replace(" ", ""))
    for tv in sorted(generate_colloquial_tamil_variants(ta)):
        add(tv)
        add(tamil_to_tanglish(tv))

    # 3. Existing catalog searchKeywords (cleaned)
    if kw:
        for tok in re.split(r"[,;/]+", kw):
            add(tok)

    # 4. Curated 5-dialect & rural accent expansions (only if whole phrase/word matches en_l)
    for key, exp_list in DIALECT_WORD_EXPANSIONS.items():
        if re.search(rf"\b{re.escape(key)}\b", en_l):
            # If product has multiple words (e.g. "Turmeric Powder"), add both specific combo & root if single-concept
            for e in exp_list:
                if len(en_l.split()) <= 2 or key in en_l:
                    add(e)
            # Combine powder/oil qualifiers explicitly so "manja podi" / "molaga podi" stay distinct
            if "powder" in en_l and key != "powder":
                add(f"{exp_list[0]} பொடி")
                add(f"{exp_list[0]} தூள்")
                for e in exp_list:
                    if e.isascii() and " " not in e:
                        add(f"{e} podi")
                        add(f"{e} thool")
                        break

    # Cap per-product aliases cleanly for lean RAM/disk while keeping highest-signal entries first
    aliases = aliases[:28]

    # Build deduplicated phonetic skeletons
    skels = []
    seen_sk = set()
    for a in aliases:
        sk = to_phonetic_skeleton(a)
        if sk and sk not in seen_sk:
            seen_sk.add(sk)
            skels.append(sk)
    skels = skels[:16]
    return aliases, skels

def main():
    products, (c1, c2, c3), pack_ver = load_all_products()
    assert len(products) >= 830, f"Expected >= 830 unique products, got {len(products)}"

    lines = [f"#M636STT1|packVersion={pack_ver}|count={len(products)}"]
    hotwords = set()
    non_edible_cnt = 0
    total_aliases = 0

    for pid in sorted(products.keys()):
        p = products[pid]
        non_ed = is_non_edible_product(p["cat"], p["en"], p["ta"])
        if non_ed:
            non_edible_cnt += 1
        aliases, skels = build_aliases_for(p)
        assert len(aliases) >= 2 and len(skels) >= 1, f"Empty aliases/skels for #{pid} {p['en']}"
        total_aliases += len(aliases)
        ta_safe = p["ta"].replace("|", " ").strip()
        en_safe = p["en"].replace("|", " ").strip()
        lines.append(f"{pid}|{1 if non_ed else 0}|{ta_safe}|{en_safe}|{','.join(aliases)}|{','.join(skels)}")
        for a in aliases[:8]:
            hotwords.add(a)

    raw_bytes = ("\n".join(lines) + "\n").encode("utf-8")
    comp = gzip.compress(raw_bytes, compresslevel=9)
    os.makedirs(os.path.dirname(OUT_GZ), exist_ok=True)
    with open(OUT_GZ, "wb") as f:
        f.write(comp)

    with open(OUT_HOTWORDS, "w", encoding="utf-8") as f:
        for hw in sorted(hotwords):
            f.write(hw + "\n")

    print("========== TAMIL & TANGLISH 834+ STT CORPUS GENERATED ==========")
    print(f"Products covered : {len(products)} (Seeder1={c1}, Seeder2={c2}, MPK3={c3}, packVersion={pack_ver})")
    print(f"Non-edible guard : {non_edible_cnt} Pooja/Home/Chemical items tagged safely")
    print(f"Total aliases    : {total_aliases} ({total_aliases / len(products):.1f} avg/product)")
    print(f"Compressed asset : {OUT_GZ} ({len(comp)/1024:.1f} KB gzipped from {len(raw_bytes)/1024:.1f} KB)")
    print(f"Colab hotwords   : {OUT_HOTWORDS} ({len(hotwords)} unique phrases)")

if __name__ == "__main__":
    main()
