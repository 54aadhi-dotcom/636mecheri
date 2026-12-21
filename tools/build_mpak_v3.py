#!/usr/bin/env python3
"""
Option A MPK3 Compiler (packVersion = 6):
- 100% UNIQUE Tamil Nadu retail products ONLY (1 row = 1 distinct product).
- ZERO size-suffix repetition ((10kg)/(1kg)/(250g)).
- ZERO overlap with MasterCatalogSeeder (1..160) or MultiShopStarterCatalog (201..820).
- ZERO "pk" units and ZERO third-party trademarks.
- Populates native Indian language names across 23 languages in TTS1 (zero raw English fallback).
"""
import gzip
import json
import os
import re
import struct
import sys

OUT_MPAK = "app/src/main/assets/catalog_pack_v1.mpak"
DRAWABLE_DIR = "app/src/main/res/drawable"
SEEDER_FILES = [
    "app/src/main/java/com/mecheri636/offline/data/db/MasterCatalogSeeder.kt",
    "app/src/main/java/com/mecheri636/offline/data/db/MultiShopStarterCatalog.kt",
]

VALID_UNIT_RE = re.compile(r"^(kg|L|pc|bn|set|tray|\d+(g|kg|ml|L))$")
SIZE_DUP_RE = re.compile(r"\s*\(\d+(g|kg|ml|L)\)$", re.IGNORECASE)
FORBIDDEN_BRANDS = [
    "aachi", "sakthi", "aavin", "colgate", "surf", "harpic", "vim",
    "maggi", "amul", "britannia", "parle", "tata", "ashirvaad", "aashirvaad",
    "mtr", "ponvandu", "dettol", "lifebuoy", "horlicks", "boost", "bru",
    "nescafe", "cerelac", "dalda", "oreo",
]

CATEGORIES = {
    "VEG": ["Vegetables & Gourds", "காய்கறிகள் & கொடிக்காய்கள்"],
    "GREEN": ["Fresh Greens (Keerai)", "கீரை வகைகள்"],
    "BEAN": ["Beans, Pods & Mushrooms", "அவரை, பயறு & காளான்"],
    "TUBER": ["Roots & Tubers", "கிழங்கு வகைகள்"],
    "FRUIT": ["Fruits & Flowers", "பழங்கள் & பூக்கள்"],
    "GROC_RICE": ["Rice, Millets, Dal & Flour", "அரிசி, சிறுதானியம், பருப்பு & மாவு"],
    "GROC_SPICE": ["Spices, Masala, Podis & Dry Fruits", "மசாலா, பொடி, ஊறுகாய் & உலர் பழம்"],
    "GROC_OIL": ["Chekku Oils & Ghee", "செக்கு எண்ணெய் & நெய்"],
    "GROC_SNACK": ["Tea, Coffee, Drinks & Snacks", "டீ, காபி, பானம் & தின்பண்டம்"],
    "GROC_HOME": ["Personal Care, Baby, Cleaning & Pooja", "சுத்தம், குழந்தை, பராமரிப்பு & பூஜை"],
    "DAIRY": ["Milk, Curd, Paneer & Batter", "பால், தயிர், பனீர் & மாவு"],
    "BAKERY": ["Bread, Bakery, Sweets & Ice Cream", "பேக்கரி, இனிப்பு & ஐஸ் கிரீம்"],
    "MEAT": ["Chicken & Mutton", "கோழி & ஆட்டுக்கறி"],
    "FISH": ["Sea Fish, Dam Fish & Karuvadu", "கடல் மீன், அணை மீன் & கருவாடு"],
    "EGG": ["Eggs", "முட்டை வகைகள்"],
    "HOTEL_TIFFIN": ["Tiffin & Parotta", "டிபன் & பரோட்டா"],
    "HOTEL_MEAL": ["Meals & Biryani", "சாப்பாடு & பிரியாணி"],
    "HOTEL_DRINK": ["Tea, Coffee & Juices", "டீ, காபி & ஜூஸ்"],
}

LANGUAGES_23 = [
    ("enIN", 0x10, 0), ("taIN", 0x11, 0), ("hiIN", 0x12, 0), ("teIN", 0x13, 0),
    ("knIN", 0x14, 0), ("mlIN", 0x15, 0), ("bnIN", 0x26, 2), ("mrIN", 0x22, 2),
    ("guIN", 0x27, 2), ("paIN", 0x28, 2), ("urIN", 0x29, 2), ("neIN", 0x22, 2),
    ("orIN", 0x2A, 6), ("asIN", 0x26, 6), ("kokI", 0x32, 7), ("maiI", 0x32, 2),
    ("doiI", 0x32, 2), ("brxI", 0x32, 2), ("saIN", 0x32, 2), ("satI", 0x32, 2),
    ("mniI", 0x36, 6), ("ksIN", 0x39, 10), ("sdIN", 0x32, 2),
]

SHARED_TOKENS = {
    "enIN": [
        "kilo", "gram", "litre", "millilitre", "piece", "bunch", "packet", "bag", "tray", "set",
        "quarter kilo", "half kilo", "three quarter kilo", "one and quarter kilo", "one and half kilo", "two and half kilo",
        "rupees", "old aged", "new crop", "unpolished", "wood pressed chekku", "refined",
        "not for cooking pooja lamp only", "pooja camphor do not eat", "poison hazard pack in separate bag",
        "front load machine only do not swap", "personal care item check screen", "parcel order", "dine in", "own vessel",
    ],
    "taIN": [
        "கிலோ", "கிராம்", "லிட்டர்", "மில்லி", "எண்ணிக்கை", "கட்டு", "பாக்கெட்", "பை", "தட்டு", "செட்",
        "கால் கிலோ", "அரை கிலோ", "முக்கால் கிலோ", "ஒன்றேகால் கிலோ", "ஒன்றரை கிலோ", "இரண்டரை கிலோ",
        "ரூபாய்", "பழைய அரிசி", "புது அரிசி", "பாலிஷ் இல்லாத", "மரச்செக்கு", "ரீபைண்ட்",
        "சமையலுக்கு அல்ல விளக்கு பூஜைக்கு மட்டும்", "பூஜை கற்பூரம் சாப்பிடக் கூடாது", "ஆபத்தான ரசாயனம் தனிப் பையில் கட்டவும்",
        "பிரண்ட் லோட் மெஷின் மட்டும் மாற்ற வேண்டாம்", "தனிப்பட்ட பராமரிப்புப் பொருள் திரையில் பார்க்கவும்", "பார்சல் ஆர்டர்", "கடையில் சாப்பிட", "சொந்த தூக்கு",
    ],
    "hiIN": [
        "किलो", "ग्राम", "लीटर", "मिलीलीटर", "पीस", "गड्डी", "पैकेट", "थैला", "ट्रे", "सेट",
        "पाव किलो", "आधा किलो", "तीन पाव", "सवा किलो", "डेढ़ किलो", "ढाई किलो",
        "रुपये", "पुराना चावल", "नया चावल", "बिना पॉलिश", "कच्ची घानी", "रिफाइंड",
        "खाने का नहीं सिर्फ पूजा दीये के लिए", "पूजा कपूर खाने के लिए नहीं", "खतरनाक केमिकल अलग थैली में रखें",
        "सिर्फ फ्रंट लोड मशीन के लिए न बदलें", "पर्सनल केयर पैक स्क्रीन देखें", "पार्सल पैक करें", "यहीं खाने के लिए", "ग्राहक का बर्तन",
    ],
    "teIN": [
        "కిలో", "గ్రాము", "లీటర్", "మిల్లీ", "పీస్", "కట్ట", "ప్యాకెట్", "సంచి", "ట్రే", "సెట్",
        "పావు కిలో", "అర కిలో", "ముప్పావు కిలో", "ఒకటింపావు కిలో", "ఒకటిన్నర కిలో", "రెండున్నర కిలో",
        "రూపాయలు", "పాత బియ్యం", "కొత్త బియ్యం", "పాలిష్ లేని", "గానుగ నూనె", "రిఫైన్డ్",
        "వంటకు కాదు పూజ దీపానికి మాత్రమే", "పూజ కర్పూరం తినకూడదు", "ప్రమాదకర రసாயనం వేరే బ్యాగ్ లో కట్టండి",
        "ఫ్రంట్ లోడ్ మెషీన్ మాత్రమే మార్చవద్దు", "పర్సనల్ కేర్ ప్యాక్ స్క్రీన్ చూడండి", "పార్సెల్ ప్యాక్ చేయండి", "ఇక్కడే తినడానికి", "సొంత క్యారియర్",
    ],
    "knIN": [
        "ಕಿಲೋ", "ಗ್ರಾಂ", "ಲೀಟರ್", "ಮಿಲಿ", "ಪೀಸ್", "ಕಟ್ಟು", "ಪ್ಯಾಕೆಟ್", "ಚೀಲ", "ಟ್ರೇ", "ಸೆಟ್",
        "ಕಾಲು ಕಿಲೋ", "ಅರ್ಧ ಕಿಲೋ", "ಮುಕ್ಕಾಲು ಕಿಲೋ", "ಒಂದೂಕಾಲು ಕಿಲೋ", "ಒಂದೂವರೆ ಕಿಲೋ", "ಎರಡೂವರೆ ಕಿಲೋ",
        "ರೂಪಾಯಿ", "ಹಳೆ ಅಕ್ಕಿ", "ಹೊಸ ಅಕ್ಕಿ", "ಪಾಲಿಶ್ ಇಲ್ಲದ", "ಗಾಣದ ಎಣ್ಣೆ", "ರಿಫೈನ್ಡ್",
        "ಅಡುಗೆಗೆ ಅಲ್ಲ ಪೂಜೆ ದೀಪಕ್ಕೆ ಮಾತ್ರ", "ಪೂಜೆ ಕರ್ಪೂರ ತಿನ್ನಬಾರದು", "ಅಪಾಯಕಾರಿ ರಾಸಾಯನಿಕ ಬೇರೆ ಚೀಲದಲ್ಲಿ ಕಟ್ಟಿ",
        "ಫ್ರಂಟ್ ಲೋಡ್ ಮೆಷಿನ್ ಮಾತ್ರ ಬದಲಿಸಬೇಡಿ", "ಪರ್ಸನಲ್ ಕೇರ್ ಪ್ಯಾಕ್ ಸ್ಕ್ರೀన్ ನೋಡಿ", "ಪಾರ್ಸೆಲ್ ಪ್ಯಾಕ್ ಮಾಡಿ", "ಇಲ್ಲೇ ಊಟಕ್ಕೆ", "ಸ್ವಂತ ಕ್ಯಾರಿಯರ್",
    ],
    "mlIN": [
        "കിലോ", "ഗ്രാം", "ലിറ്റർ", "മില്ലി", "പീസ്", "കെട്ട്", "പാക്കറ്റ്", "സഞ്ചി", "ട്രേ", "സെറ്റ്",
        "കാൽ കിലോ", "അര കിലോ", "മുക്കാൽ കിലോ", "ഒന്നേകാൽ കിലോ", "ഒന്നര കിലോ", "രണ്ടര കിലോ",
        "രൂപ", "പഴയ അരി", "പുതിയ അരി", "പോളിഷ് ചെയ്യാത്ത", "ചക്കിലാട്ടിയ", "റിഫൈൻഡ്",
        "പാചകത്തിന് അല്ല പൂജ വിളക്കിന് മാത്രം", "പൂജ കർപ്പൂരം കഴിക്കരുത്", "അപകടകരമായ രാസവസ്തു വേറെ കവറിൽ കെട്ടുക",
        "ഫ്രണ്ട് ലോഡ് മെഷീൻ മാത്രം മാറ്റരുത്", "പേഴ്സണൽ കെയർ പാക്ക് സ്ക്രീൻ നോക്കുക", "പാഴ്സൽ പാക്ക് ചെയ്യുക", "ഇവിടെ കഴിക്കാൻ", "സ്വന്തം പാത്രം",
    ],
    "bnIN": [
        "কিলো", "গ্রাম", "লিটার", "মিলি", "পিস", "আঁটি", "প্যাকেট", "ব্যাগ", "ট্রে", "সেট",
        "এক পোয়া", "হাফ কিলো", "তিন পোয়া", "সোয়া এক কিলো", "দেড় কিলো", "আড়াই কিলো",
        "টাকা", "পুরনো চাল", "নতুন চাল", "পালিশ ছাড়া", "ঘানি ভাঙা", "রিফাইন্ড",
        "রান্নার নয় শুধু পুজোর প্রদীপের জন্য", "পুজোর কর্পূর খাওয়ার নয়", "বিপজ্জনক কেমিক্যাল আলাদা ব্যাগে প্যাক করুন",
        "শুধু ফ্রন্ট লোড মেশিনের জন্য বদলাবেন না", "পার্সোনাল কেয়ার প্যাক স্ক্রিন দেখুন", "পার্সেল প্যাক করুন", "এখানে খাবে", "নিজের টিফিন",
    ],
    "mrIN": [
        "किलो", "ग्रॅम", "लिटर", "मिली", "नग", "जुडी", "पॅकेट", "पिशवी", "ट्रे", "सेट",
        "पाव किलो", "अर्धा किलो", "पाऊण किलो", "सव्वा किलो", "दीड किलो", "अडीच किलो",
        "रुपये", "जुना तांदूळ", "नवीन तांदूळ", "बिना पॉलिश", "लाकडी घाण्याचे", "रिफाइंड",
        "स्वयंपाकासाठी नाही फक्त पूजा दिव्यासाठी", "पूजेचा कापूर खाऊ नये", "धोकादायक रसायन वेगळ्या पिशवीत पॅक करा",
        "फक्त फ्रंट लोड मशीनसाठी बदलू नका", "पर्सनल केअर पॅक स्क्रीन पहा", "पार्सल पॅक करा", "इथे जेवण्यासाठी", "स्वतःचा डबा",
    ],
    "guIN": [
        "કિલો", "ગ્રામ", "લિટર", "મિલી", "નંગ", "ઝૂડી", "પેકેટ", "થેલી", "ટ્રે", "સેટ",
        "પા કિલો", "અડધો કિલો", "પોણો કિલો", "સવા કિલો", "દોઢ કિલો", "અઢી કિલો",
        "રૂપિયા", "જૂના ચોખા", "નવા ચોખા", "પોલિશ વગરની", "લાકડાની ઘાણીનું", "રિફાઇન્ડ",
        "રસોઈ માટે નથી ફક્ત પૂજા દીવા માટે", "પૂજાનો કપૂર ખાવા માટે નથી", "જોખમી કેમિકલ અલગ થેલીમાં પેક કરો",
        "ફક્ત ફ્રન્ટ લોડ મશીન માટે બદલશો નહીં", "પર્સનલ કેર પેક સ્ક્રીન જુઓ", "પાર્સલ પેક કરો", "અહીં જમવા માટે", "પોતાનું વાસણ",
    ],
}

SAFE_NONE, SAFE_POOJA, SAFE_HAZARD, SAFE_INFANT, SAFE_FRONT_LOAD, SAFE_PRIVACY = 0, 1, 2, 3, 4, 5
COLD_NONE, COLD_CHILLED, COLD_FROZEN, COLD_HOT = 0, 1, 2, 3
DIET_NA, DIET_VEG, DIET_EGG, DIET_NONVEG = 0, 1, 2, 3

CATALOG_GROUPS = [
    ("GROC_RICE", "ic_shop_001", 0, 0, 0, 1, 0, [
        ("Old Ponni Boiled Rice", "பழைய பொன்னி அரிசி", "kg", "पुराना पोन्नी चावल", "old palaya ponni arisi", None, {"te": "పాత పొన్ని బియ్యం", "kn": "ಹಳೆ ಪೊನ್ನಿ ಅಕ್ಕಿ", "ml": "പഴയ പൊന്നി അരി", "bn": "পুরনো পোন্নি চাল", "mr": "जुना पोन्नी तांदूळ", "gu": "જૂના પોન્ની ચોખા"}),
        ("New Ponni Boiled Rice", "புது பொன்னி அரிசி", "kg", "नया पोन्नी चावल", "new puthu ponni arisi", None, {"te": "కొత్త పొన్ని బియ్యం", "kn": "ಹೊಸ ಪೊನ್ನಿ ಅಕ್ಕಿ", "ml": "പുതിയ പൊന്നി അരി", "bn": "নতুন পোন্নি চাল", "mr": "नवीन पोन्नी तांदूळ", "gu": "નવા પોન્ની ચોખા"}),
        ("Sona Masoori Steam Rice", "சோனா மசூரி அரிசி", "kg", "सोना मसूरी चावल", "sona masoori steam arisi", None, {"te": "సోనా మసూరి బియ్యం", "kn": "ಸೋನಾ ಮಸೂರಿ ಅಕ್ಕಿ", "ml": "സോന മസൂരി അരി", "bn": "সোনা মসুরি চাল", "mr": "सोना मसुरी तांदूळ", "gu": "સોના મસૂરી ચોખા"}),
        ("Seeraga Samba Rice", "சீரக சம்பா அரிசி", "kg", "जीरा सांबा चावल", "seeraga samba biryani arisi", "ic_shop_003", {"te": "జీలకర్ర సాంబా బియ్యం", "kn": "ಜೀರಿಗೆ ಸಾಂಬಾ ಅಕ್ಕಿ", "ml": "ജീരകശാല അരി"}),
        ("Mapillai Samba Red Rice", "மாப்பிள்ளை சம்பா அரிசி", "kg", "मापिल्लई सांबा लाल चावल", "mapillai samba red rice", "ic_shop_004", {"te": "మాపిళ్ళై సాంబా ఎర్ర బియ్యం", "kn": "ಮಾಪಿಳ್ಳೈ ಸಾಂಬಾ ಕೆಂಪು ಅಕ್ಕಿ", "ml": "മാപ്പിളൈ സാമ്പ ചുവന്ന അരി"}),
        ("Karuppu Kavuni Black Rice", "கருப்பு கவுனி அரிசி", "kg", "काला चावल कवुनी", "karuppu kavuni black rice", "ic_shop_004", {"te": "నల్ల బియ్యం కవుని", "kn": "ಕಪ್ಪು ಕವುನಿ ಅಕ್ಕಿ", "ml": "കറുത്ത കവുനി അരി"}),
        ("Poongar Traditional Rice", "பூங்கார் அரிசி", "kg", "पुंगार पारंपरिक चावल", "poongar traditional rice", "ic_shop_004", None),
        ("Kattuyanam Heritage Rice", "காட்டுயானம் அரிசி", "kg", "काट्टूयानम चावल", "kattuyanam heritage rice", "ic_shop_004", None),
        ("Thooyamalli Heritage Rice", "தூயமல்லி அரிசி", "kg", "तूयमल्ली चावल", "thooyamalli traditional rice", "ic_shop_002", None),
        ("Garudan Samba Rice", "கருடன் சம்பா அரிசி", "kg", "गरुड़न सांबा चावल", "garudan samba rice", "ic_shop_002", None),
        ("Iluppai Poo Samba Rice", "இலுப்பைப்பூ சம்பா அரிசி", "kg", "इलुप्पई पू सांबा चावल", "iluppai poo samba rice", "ic_shop_002", None),
        ("Matta Red Boiled Rice", "மட்டா சிவப்பு அரிசி", "kg", "मट्टा लाल चावल", "matta palakkad kerala red rice", "ic_shop_004", {"te": "మట్టా ఎర్ర బియ్యం", "kn": "ಮಟ್ಟಾ ಕೆಂಪು ಅಕ್ಕಿ", "ml": "മട്ട അരി"}),
        ("Broken Rice (Kurunai)", "குருணை அரிசி", "kg", "टूटा चावल कनकी", "kurunai broken rice", "ic_shop_002", {"te": "నూకలు బియ్యం", "kn": "ನುಚ್ಚಕ್ಕಿ", "ml": "നുറുക്കരി"}),
        ("Hand-Pounded Brown Rice", "கைக்குத்தல் பழுப்பு அரிசி", "kg", "ब्राउन राइस", "kaikuthal brown rice", "ic_shop_004", {"te": "దంపుడు బియ్యం", "kn": "ಕಂದು ಅಕ್ಕಿ", "ml": "തവിട് അരി"}),
        ("ADT-43 Boiled Rice", "ஏடிடி 43 அரிசி", "kg", "एडीटी 43 उसना चावल", "adt43 boiled rice", "ic_shop_001", {"te": "ఏడిటి 43 ఉప్పుడు బియ్యం", "kn": "ಎಡಿಟಿ 43 ಕುಚ್ಚಲಕ್ಕಿ", "ml": "എഡിടി 43 പുഴുക്കലരി", "bn": "এডিটি ৪৩ সিদ্ধ চাল", "mr": "एडीटी 43 उकडा तांदूळ", "gu": "એડીટી 43 ઉકડા ચોખા"}),
        ("CR-1009 Idli Rice", "சிஆர் 1009 இட்லி அரிசி", "kg", "सीआर 1009 इडली चावल", "cr1009 idli arisi", "ic_shop_002", {"te": "సిఆర్ 1009 ఇడ్లీ బియ్యం", "kn": "ಸಿಆರ್ 1009 ಇಡ್ಲಿ ಅಕ್ಕಿ", "ml": "സിആർ 1009 ഇഡ്ഡലി അരി"}),
        ("BPT-5204 Sona Rice", "பிபிடி சோனா அரிசி", "kg", "बीपीटी सोना चावल", "bpt sona rice", "ic_shop_001", {"te": "బిపిటి సోనా బియ్యం", "kn": "ಬಿಪಿಟಿ ಸೋನಾ ಅಕ್ಕಿ", "ml": "ബിപിടി സോന അരി"}),
        ("Bamboo Rice (Moongil Arisi)", "மூங்கில் அரிசி", "kg", "बांस का चावल", "moongil arisi bamboo rice", "ic_shop_004", {"te": "వెదురు బియ్యం", "kn": "ಬಿದಿರು ಅಕ್ಕಿ", "ml": "മുളയരി"}),
        ("Ragi Whole (Finger Millet)", "கேழ்வரகு", "kg", "रागी साबुत", "ragi kelvaragu keppai millet", "ic_shop_004", {"te": "రాగులు", "kn": "ರಾಗಿ", "ml": "റാഗി", "mr": "नाचणी", "gu": "રાગી", "bn": "রাগি"}),
        ("Kambu (Pearl Millet)", "கம்பு", "kg", "बाजरा", "kambu bajra millet", "ic_shop_004", {"te": "సజ్జలు", "kn": "ಸಜ್ಜೆ", "ml": "കമ്പം", "mr": "बाजरी", "gu": "બાજરી", "bn": "বাজরা"}),
        ("Thinai (Foxtail Millet)", "தினை", "kg", "कंगनी", "thinai foxtail siruthaniyam", "ic_shop_004", {"te": "కొర్రలు", "kn": "ನವಣೆ", "ml": "തിന"}),
        ("Samai (Little Millet)", "சாமை", "kg", "कुटकी", "samai little millet", "ic_shop_004", {"te": "సామలు", "kn": "ಸಾಮೆ", "ml": "ചാമ"}),
        ("Varagu (Kodo Millet)", "வரகு", "kg", "कोदो", "varagu kodo millet", "ic_shop_004", {"te": "అరికెలు", "kn": "ಅರ್ಕ", "ml": "വരക്"}),
        ("Kuthiraivali (Barnyard Millet)", "குதிரைவாலி", "kg", "सांवा", "kuthiraivali barnyard millet", "ic_shop_004", {"te": "ఊదలు", "kn": "ಊದಲು", "ml": "കുതിരവാലി"}),
        ("Panivaragu (Proso Millet)", "பனிவரகு", "kg", "चेना बाजरा", "panivaragu proso millet", "ic_shop_004", {"te": "వరిగలు", "kn": "ಬರಗು"}),
        ("White Cholam (Sorghum)", "வெள்ளை சோளம்", "kg", "सफेद ज्वार", "vellai cholam jowar", "ic_shop_004", {"te": "తెల్ల జొన్నలు", "kn": "ಬಿಳಿ ಜೋಳ", "mr": "पांढरी ज्वारी"}),
        ("Red Cholam (Sorghum)", "சிவப்பு சோளம்", "kg", "लाल ज्वार", "sivappu cholam red jowar", "ic_shop_004", {"te": "ఎర్ర జొన్నలు", "kn": "ಕೆಂಪು ಜೋಳ"}),
        ("Whole Wheat Grain", "முழு கோதுமை", "kg", "साबुत गेहूं", "mulu godhumai whole wheat", "ic_shop_008", {"te": "గోధుమలు", "kn": "ಗೋಧಿ", "ml": "ഗോതമ്പ്"}),
        ("Samba Wheat Whole", "சம்பா கோதுமை", "kg", "सांबा गेहूं", "samba wheat grain", "ic_shop_008", None),
        ("Ragi Flour", "கேழ்வரகு மாவு", "kg", "रागी आटा", "ragi kelvaragu maavu flour", "ic_shop_008", {"te": "రాగి పిండి", "kn": "ರಾಗಿ ಹಿಟ್ಟು", "ml": "റാഗി പൊടി"}),
        ("Kambu Flour", "கம்பு மாவு", "kg", "बाजरा आटा", "kambu bajra flour", "ic_shop_008", {"te": "సజ్జ పిండి", "kn": "ಸಜ್ಜೆ ಹಿಟ್ಟು"}),
        ("Cholam Flour", "சோள மாவு", "kg", "ज्वार आटा", "cholam jowar flour", "ic_shop_008", {"te": "జొన్న పిండి", "kn": "ಜೋಳದ ಹಿಟ್ಟು"}),
        ("Gram Flour (Besan)", "கடலை மாவு", "kg", "बेसन", "kadalai maavu besan bajji", "ic_shop_008", {"te": "శనగపిండి", "kn": "ಕಡಲೆ ಹಿಟ್ಟು", "ml": "കടലമാവ്", "bn": "বেসন", "mr": "बेसन", "gu": "ચણાનો લોટ"}),
        ("Idiyappam Rice Flour", "இடியாப்பம் அரிசி மாவு", "kg", "चावल का आटा", "arisi maavu idiyappam flour", "ic_shop_008", {"te": "బియ్యం పిండి", "kn": "ಅಕ್ಕಿ ಹಿಟ್ಟು", "ml": "അരിപ്പൊടി"}),
        ("Puttu Rice Flour", "புட்டு மாவு", "kg", "पुट्टु आटा", "puttu rice flour", "ic_shop_008", {"ml": "പുട്ടുപൊടി"}),
        ("Appam Flour", "ஆப்பம் மாவு", "kg", "अप्पम आटा", "appam rice flour", "ic_shop_008", None),
        ("Corn Flour (Makka Cholam)", "மக்காச்சோள மாவு", "kg", "कॉर्न फ्लोर", "makka cholam cornflour", "ic_shop_008", {"te": "మొక్కజొన్న పిండి", "kn": "ಕಾರ್ನ್ ಫ್ಲೋರ್"}),
        ("Multi-Millet Health Mix", "சிறுதானிய சத்துமாவு", "500g", "मल्टी मिलेट सत्तू", "siruthaniyam sathu maavu health mix", "ic_shop_004", None),
        ("Samba Wheat Rava", "சம்பா கோதுமை ரவை", "kg", "दलिया गेहूं रवा", "samba godhumai ravai broken wheat", "ic_shop_009", {"te": "గోధుమ రవ్వ", "kn": "ಗೋಧಿ ರವೆ", "ml": "നുറുക്ക് ഗോതമ്പ്"}),
        ("Roasted Bombay Rava", "வறுத்த ரவை", "kg", "भुनी सूजी", "varutha rava roasted sooji", "ic_shop_009", {"te": "వేయించిన రవ్వ", "kn": "ಹುರಿದ ರವೆ"}),
        ("Thinai Millet Rava", "தினை ரவை", "500g", "कंगनी रवा", "thinai millet rava", "ic_shop_009", None),
        ("Samai Millet Rava", "சாமை ரவை", "500g", "कुटकी रवा", "samai millet rava", "ic_shop_009", None),
        ("Rolled Oats", "ஓட்ஸ்", "500g", "ओट्स", "rolled instant oats", "ic_shop_009", {"te": "ఓట్స్", "kn": "ಓಟ್ಸ್", "ml": "ഓട്സ്"}),
        ("White Thick Aval (Poha)", "வெள்ளை அவல்", "kg", "मोटा पोहा", "vellai thick aval poha", "ic_shop_009", {"te": "అటుకులు", "kn": "ಅವಲಕ್ಕಿ", "ml": "അവിൽ", "mr": "पोहे", "gu": "પૌઆ", "bn": "চিঁড়ে"}),
        ("Red Rice Aval (Poha)", "சிவப்பு அவல்", "kg", "लाल पोहा", "sivappu red aval poha", "ic_shop_009", {"te": "ఎర్ర అటుకులు", "kn": "ಕೆಂಪು ಅವಲಕ್ಕಿ", "ml": "ചുവന്ന അവിൽ"}),
        ("Thin White Aval", "மெல்லிய அவல்", "kg", "पतला पोहा", "thin paper aval poha", "ic_shop_009", None),
        ("Nylon Javvarisi (Sago)", "நைலான் ஜவ்வரிசி", "kg", "साबूदाना", "javvarisi sabudana sago", "ic_shop_009", {"te": "సగ్గుబియ్యం", "kn": "ಸಬ್ಬಕ್ಕಿ", "ml": "ചൗവരി"}),
        ("Maavu Javvarisi", "மாவு ஜவ்வரிசி", "kg", "मोटा साबूदाना", "maavu javvarisi sago", "ic_shop_009", None),
        ("Puffed Rice (Pori)", "பொரி", "250g", "मुरमुरा", "pori murmura puffed rice", "ic_shop_009", {"te": "మరమరాలు", "kn": "ಮಂಡಕ್ಕಿ", "ml": "പൊരി"}),
        ("Popcorn Maize Kernels", "பாப்கார்ன் சோளம்", "250g", "पॉपकॉर्न मक्का", "popcorn maize corn", "ic_shop_009", None),
        ("Unpolished Toor Dal", "பாலிஷ் இல்லாத துவரம் பருப்பு", "kg", "बिना पॉलिश तूर दाल", "unpolished toor dal", "ic_shop_005", {"te": "పాలిష్ లేని కందిపప్పు", "kn": "ಪಾಲಿಶ್ ಇಲ್ಲದ ತೊಗರಿ ಬೇಳೆ"}),
        ("Split White Urad Dal", "உடைத்த வெள்ளை உளுந்து", "kg", "धुली उड़द दाल", "udaitha vellai ulundhu split urad", "ic_shop_006", {"te": "మినప్పప్పు", "kn": "ಉದ್ದಿನ ಬೇಳೆ", "ml": "ഉഴുന്ന് പരിപ്പ്"}),
        ("Black Whole Urad Dal", "கருப்பு முழு உளுந்து", "kg", "साबुत काली उड़द", "karuppu ulundhu black urad", "ic_shop_006", {"te": "నల్ల మినుములు", "kn": "ಕಪ್ಪು ಉದ್ದು"}),
        ("Split Black Urad Dal", "உடைத்த கருப்பு உளுந்து", "kg", "छिलका उड़द दाल", "karuppu udaitha ulundhu", "ic_shop_006", None),
        ("Green Gram Whole (Pachai Payaru)", "பச்சைப் பயறு", "kg", "साबुत मूंग", "pachai payaru whole green moong", "ic_shop_005", {"te": "పెసలు", "kn": "ಹೆಸರು ಕಾಳು", "ml": "ചെറുപയർ"}),
        ("Red Masoor Dal", "மைசூர் பருப்பு", "kg", "लाल मसूर दाल", "mysore masoor red dal", "ic_shop_005", {"te": "ఎర్ర కందిపప్పు", "kn": "ಮಸೂರ್ ಬೇಳೆ", "bn": "মসুর ডাল"}),
        ("Whole Brown Masoor", "முழு மைசூர் பருப்பு", "kg", "साबुत मसूर", "whole brown masoor", "ic_shop_005", None),
        ("Black Chickpeas (Kondakadalai)", "கருப்பு கொண்டைக்கடலை", "kg", "काला चना", "karuppu kondakadalai sundal chana", "ic_shop_007", {"te": "నల్ల శనగలు", "kn": "ಕಪ್ಪು ಕಡಲೆ", "ml": "കടല"}),
        ("White Kabuli Chana", "வெள்ளை கொண்டைக்கடலை", "kg", "काबुली चना", "vellai kondakadalai kabuli chana", "ic_shop_007", {"te": "తెల్ల శనగలు", "kn": "ಕಾಬೂಲಿ ಕಡಲೆ"}),
        ("Horse Gram (Kollu)", "கொள்ளு", "kg", "कुलथी दाल", "kollu horse gram", "ic_shop_007", {"te": "ఉలవలు", "kn": "ಹುರುಳಿ", "ml": "മുതിര"}),
        ("White Karamani (Cowpea)", "வெள்ளை காராமணி", "kg", "सफेद लोबिया", "vellai karamani cowpea", "ic_shop_007", {"te": "అలసందలు", "kn": "ಅಲಸಂದೆ"}),
        ("Red Thatta Payaru", "தட்டைப் பயறு", "kg", "लाल लोबिया", "thatta payaru red cowpea", "ic_shop_007", None),
        ("Dry Green Peas (Pattani)", "காய்ந்த பச்சை பட்டாணி", "kg", "सूखे हरे मटर", "pachai pattani dry peas", "ic_shop_005", {"te": "ఎండు బఠాణీ", "kn": "ಒಣ ಹಸಿರು ಬಟಾಣಿ"}),
        ("Dry White Peas", "வெள்ளை பட்டாணி", "kg", "सफेद मटर", "vellai pattani sundal peas", "ic_shop_007", {"te": "తెల్ల బఠాణీ", "kn": "ಬಿಳಿ ಬಟಾಣಿ"}),
        ("Red Rajma Beans", "ராஜ்மா", "kg", "राजमा", "rajma red kidney beans", "ic_shop_007", {"te": "రాజ్మా", "kn": "ರಾಜ್ಮಾ", "ml": "രാജ്മ"}),
        ("Dry Mochai (Field Beans)", "காய்ந்த மொச்சை", "kg", "सूखा वाल", "mochai dry field beans", "ic_shop_007", {"te": "అనుములు", "kn": "ಒಣ ಅವರೆಕಾಳು"}),
        ("Soyabean Whole", "சோயா பீன்ஸ்", "kg", "सोयाबीन", "soyabean whole", "ic_shop_007", {"te": "సోయాబీన్", "kn": "ಸೋಯಾಬೀನ್"}),
        ("Soya Chunks (Meal Maker)", "மீல் மேக்கர்", "200g", "सोया बड़ी", "meal maker soya chunks", "ic_shop_007", {"te": "మీల్ మేకర్", "kn": "ಸೋಯಾ ಚಂಕ್ಸ್", "ml": "സോയ ചങ്ക്സ്"}),
        ("Soya Granules", "சோயா துகள்", "200g", "सोया ग्रैन्यूल्स", "soya keema granules", "ic_shop_007", None),
        ("Raw Groundnut Kernels", "வேர்க்கடலை பருப்பு", "kg", "कच्ची मूंगफली", "verkadalai mallatta raw groundnut peanut", "ic_shop_007", {"te": "పల్లీలు", "kn": "ಶೇಂಗಾ", "ml": "നിലക്കടല"}),
        ("Roasted Groundnut Kernels", "வறுத்த வேர்க்கடலை", "kg", "भुनी मूंगफली", "varutha verkadalai roasted peanut", "ic_shop_007", {"te": "వేయించిన పల్లీలు", "kn": "ಹುರಿದ ಶೇಂಗಾ"}),
        ("Flax Seeds (Aali Vidhai)", "ஆளி விதை", "250g", "अलसी बीज", "aali vidhai flax seeds", "ic_shop_007", {"te": "అవిసె గింజలు", "kn": "ಅಗಸೆ ಬೀಜ"}),
        ("Chia Seeds", "சியா விதை", "250g", "चिया सीड्स", "chia seeds", "ic_shop_007", {"te": "చియా విత్తనాలు", "kn": "ಚಿಯಾ ಬೀಜ"}),
        ("Sabja Basil Seeds", "சப்ஜா விதை", "100g", "सब्जा बीज", "sabja basil seeds", "ic_shop_007", {"te": "సబ్జా గింజలు", "kn": "ಸಬ್ಜಾ ಬೀಜ"}),
        ("Pumpkin Seeds", "பூசணி விதை", "250g", "कद्दू के बीज", "poosani pumpkin seeds", "ic_shop_007", None),
        ("Sunflower Seeds", "சூரியகாந்தி விதை", "250g", "सूरजमुखी बीज", "sunflower seeds", "ic_shop_007", None),
        ("Palm Jaggery (Karupatti)", "கருப்பட்டி", "kg", "ताड़ का गुड़", "karupatti panai vellam palm jaggery", "ic_shop_012", {"te": "తాటి బెల్లం", "kn": "ತಾಳೆ ಬೆಲ್ಲ", "ml": "കരിപ്പെട്ടി"}),
        ("Country Sugar (Nattu Sakkarai)", "நாட்டுச் சர்க்கரை", "kg", "देसी खांड", "nattu sakkarai cane brown sugar", "ic_shop_012", {"te": "నాటు చక్కెర", "kn": "ನಾಟಿ ಸಕ್ಕರೆ", "ml": "നാടൻ ശർക്കര"}),
        ("Palm Candy (Panangkarkandu)", "பனங்கற்கண்டு", "250g", "ताल मिश्री", "panangkarkandu palm candy", "ic_shop_012", {"te": "తాటి కలకండ", "kn": "ತಾಳೆ ಕಲ್ಲುಸಕ್ಕರೆ"}),
        ("Diamond Sugar Candy (Kalkandu)", "கற்கண்டு", "250g", "मिश्री", "kalkandu rock candy mishri", "ic_shop_010", {"te": "కలకండ", "kn": "ಕಲ್ಲುಸಕ್ಕರೆ", "ml": "കൽക്കണ്ടം"}),
        ("Organic Jaggery Powder", "வெல்லப் பொடி", "500g", "गुड़ पाउडर", "vellam podi jaggery powder", "ic_shop_011", {"te": "బెల్లం పొడి", "kn": "ಬೆಲ್ಲದ ಪುಡಿ"}),
        ("Achu Vellam Mold Jaggery", "அச்சு வெல்லம்", "kg", "अच्चू गुड़", "achu vellam mold jaggery", "ic_shop_011", None),
        ("Mandai Vellam Round Jaggery", "மண்டை வெல்லம்", "kg", "गोल गुड़", "mandai vellam round jaggery", "ic_shop_011", None),
        ("Brown Sugar", "பிரவுன் சுகர்", "500g", "ब्राउन शुगर", "brown cane sugar", "ic_shop_012", None),
        ("Icing Sugar", "ஐசிங் சர்க்கரை", "250g", "आइसिंग शुगर", "icing cake sugar", "ic_shop_010", None),
        ("Stevia Natural Sweetener", "ஸ்டீவியா சர்க்கரை", "100g", "स्टीविया", "stevia sugar free sweetener", "ic_shop_010", None),
    ]),
    ("GROC_SPICE", "ic_shop_015", 0, 0, 0, 1, 1, [
        ("Coriander Powder", "மல்லித் தூள்", "100g", "धनिया पाउडर", "malli dhaniya thool coriander powder", None, {"te": "ధనియాల పొడి", "kn": "ಧನಿಯಾ ಪುಡಿ", "ml": "മല്ലിപ്പൊടി"}),
        ("Rasam Powder", "ரசம் பொடி", "100g", "रसम पाउडर", "rasam podi masala", None, {"te": "రసం పొడి", "kn": "ರಸಂ ಪುಡಿ", "ml": "രസം പൊടി"}),
        ("Kulambu Chilli Masala", "குழம்பு மிளகாய்த் தூள்", "200g", "करी मसाला पाउडर", "kulambu milagai thool masala", None, None),
        ("Garam Masala Powder", "கரம் மசாலா", "100g", "गरम मसाला", "garam masala powder", None, {"te": "గరం మసాలా", "kn": "ಗರಂ ಮಸಾಲಾ", "ml": "ഗരം മസാല"}),
        ("Chicken Masala", "சிக்கன் மசாலா", "100g", "चिकन मसाला", "chicken curry masala", None, {"te": "చికెన్ మసాలా", "kn": "ಚಿಕನ್ ಮಸಾಲಾ"}),
        ("Mutton Masala", "மட்டன் மசாலா", "100g", "मटन मसाला", "mutton curry masala", None, {"te": "మటన్ మసాలా", "kn": "ಮಟನ್ ಮಸಾಲಾ"}),
        ("Fish Fry Masala", "மீன் வறுவல் மசாலா", "100g", "फिश फ्राई मसाला", "meen varuval fish fry masala", None, None),
        ("Fish Curry Masala", "மீன் குழம்பு மசாலா", "100g", "फिश करी मसाला", "meen kulambu masala", None, None),
        ("Biryani Masala", "பிரியாணி மசாலா", "100g", "बिरयानी मसाला", "biryani masala", None, {"te": "బిర్యానీ మసాలా", "kn": "ಬಿರಿಯಾನಿ ಮಸಾಲಾ"}),
        ("Chicken 65 Masala", "சிக்கன் 65 மசாலா", "100g", "चिकन 65 मसाला", "chicken 65 chilli masala", None, None),
        ("Channa Masala", "சன்னா மசாலா", "100g", "चना मसाला", "channa chole masala", None, None),
        ("Pav Bhaji Masala", "பாவ் பாஜி மசாலா", "100g", "पाव भाजी मसाला", "pav bhaji masala", None, None),
        ("Chaat Masala", "சாட் மசாலா", "100g", "चाट मसाला", "chaat masala", None, None),
        ("Kitchen King Masala", "கிச்சன் கிங் மசாலா", "100g", "किचन किंग मसाला", "kitchen king veg masala", None, None),
        ("Black Pepper Powder", "மிளகுத் தூள்", "100g", "काली मिर्च पाउडर", "milagu thool pepper powder", None, {"te": "మిరియాల పొడి", "kn": "ಕಾಳುಮೆಣಸಿನ ಪುಡಿ"}),
        ("Cumin Powder", "சீரகத் தூள்", "100g", "जीरा पाउडर", "seeraga thool cumin powder", None, {"te": "జీలకర్ర పొడి", "kn": "ಜೀರಿಗೆ ಪುಡಿ"}),
        ("Fennel Powder", "சோம்புத் தூள்", "100g", "सौंफ पाउडर", "sombu thool fennel powder", None, None),
        ("Dry Ginger Powder (Sukku)", "சுக்குத் தூள்", "100g", "सोंठ पाउडर", "sukku dry ginger powder", None, {"te": "శొంఠి పొడి", "kn": "ಶುಂಠಿ ಪುಡಿ"}),
        ("Kashmiri Chilli Powder", "காஷ்மீரி மிளகாய்த் தூள்", "100g", "कश्मीरी लाल मिर्च पाउडर", "kashmiri chilli powder", "ic_shop_014", None),
        ("Amchur Mango Powder", "மாங்காய் தூள்", "100g", "अमचूर पाउडर", "amchur dry mango powder", None, None),
        ("Bajji Bonda Instant Mix", "பஜ்ஜி போண்டா மாவு", "200g", "पकौड़ा मिक्स", "bajji bonda batter mix", "ic_shop_008", None),
        ("Vada Instant Mix", "வடை மிக்ஸ்", "200g", "वड़ा मिक्स", "medu vada instant mix", "ic_shop_008", None),
        ("Rava Idli Instant Mix", "ரவை இட்லி மிக்ஸ்", "200g", "रवा इडली मिक्स", "rava idli mix", "ic_shop_009", None),
        ("Gulab Jamun Instant Mix", "குலாப் ஜாமுன் மிக்ஸ்", "200g", "गुलाब जामुन मिक्स", "gulab jamun mix", "ic_shop_040", None),
        ("Payasam Instant Mix", "பாயசம் மிக்ஸ்", "200g", "खीर पायसम मिक्स", "payasam semiya mix", "ic_shop_040", None),
        ("Vathal Kulambu Podi", "வத்தக்குழம்பு பொடி", "100g", "वत्तल कुळंबु पोडी", "vathal kulambu podi", "ic_shop_021", None),
        ("Puliyodarai Mix", "புளியோதரை மிக்ஸ்", "100g", "पुलियोदराई मिक्स", "puliyodarai tamarind rice mix", "ic_shop_021", None),
        ("Bisibelebath Powder", "சாம்பார் சாதப் பொடி", "100g", "बिसीबेलेबात पाउडर", "bisibelebath sambar sadam podi", "ic_shop_021", None),
        ("Idli Chilli Podi", "இட்லி மிளகாய்ப் பொடி", "100g", "इडली पोडी", "idli milagai podi", "ic_shop_021", {"te": "ఇడ్లీ కారం పొడి", "kn": "ಇಡ್ಲಿ ಚಟ್ನಿ ಪುಡಿ"}),
        ("Paruppu Podi", "பருப்புப் பொடி", "100g", "दाल पोडी", "paruppu podi dal chutney", "ic_shop_021", {"te": "కంది పొడి"}),
        ("Curry Leaf Podi", "கறிவேப்பிலைப் பொடி", "100g", "कड़ी पत्ता पोडी", "kariveppilai curry leaf podi", "ic_shop_021", {"te": "కరివేపాకు పొడి"}),
        ("Sesame Ellu Podi", "எள்ளுப் பொடி", "100g", "तिल पोडी", "ellu sesame podi", "ic_shop_021", None),
        ("Garlic Poondu Podi", "பூண்டுப் பொடி", "100g", "लहसुन पोडी", "poondu garlic podi", "ic_shop_021", None),
        ("Kollu Horsegram Podi", "கொள்ளுப் பொடி", "100g", "कुलथी पोडी", "kollu podi", "ic_shop_021", None),
        ("Drumstick Leaf Podi", "முருங்கைக்கீரை பொடி", "100g", "सहजन पत्ता पोडी", "murungai keerai podi", "ic_shop_021", None),
        ("Green Cardamom (Elakkai)", "ஏலக்காய்", "kg", "हरी इलायची", "elakkai elakka cardamom", "ic_shop_018", {"te": "యాలకులు", "kn": "ಏಲಕ್ಕಿ", "ml": "ഏലക്കായ", "bn": "ছোট এলাচ"}),
        ("Black Cardamom", "கருப்பு ஏலக்காய்", "kg", "बड़ी इलायची", "badi black cardamom", "ic_shop_018", None),
        ("Cloves (Krambu)", "கிராம்பு", "kg", "लौंग", "krambu kirambu laung cloves", "ic_shop_018", {"te": "లవంగాలు", "kn": "ಲವಂಗ", "ml": "ഗ്രാമ്പൂ"}),
        ("Cinnamon Bark (Pattai)", "பட்டை", "kg", "दालचीनी", "pattai dalchini cinnamon", "ic_shop_018", {"te": "దాల్చిన చెక్క", "kn": "ಚಕ್ಕೆ", "ml": "കറുവപ്പട്ട"}),
        ("Star Anise (Annasi Poo)", "அன்னாசிப் பூ", "kg", "चक्र फूल", "annasi poo star anise", "ic_shop_018", {"te": "అనాస పువ్వు", "kn": "ಚಕ್ರಮೊಗ್ಗು"}),
        ("Bay Leaf (Brinji Ilai)", "பிரியாணி இலை", "kg", "तेज पत्ता", "brinji ilai tej patta bay leaf", "ic_shop_018", {"te": "బిర్యానీ ఆకు", "kn": "ಪಲಾವ್ ಎಲೆ"}),
        ("Stone Flower (Kalpasi)", "கல்பாசி", "kg", "पत्थर फूल", "kalpasi stone flower", "ic_shop_018", None),
        ("Marathi Moggu (Kapok Buds)", "மராட்டி மொக்கு", "kg", "मराठी मोग्गू", "marathi moggu", "ic_shop_018", None),
        ("Nutmeg (Jathikkai)", "ஜாதிக்காய்", "kg", "जायफल", "jathikkai nutmeg jaiphal", "ic_shop_018", {"te": "జాజికాయ", "kn": "ಜಾಯಿಕಾಯಿ"}),
        ("Mace (Jathipathiri)", "ஜாதிபத்திரி", "kg", "जावित्री", "jathipathiri mace javitri", "ic_shop_018", {"te": "జాపత్రి", "kn": "ಜಾಪತ್ರೆ"}),
        ("Black Cumin (Karunjeeragam)", "கருஞ்சீரகம்", "kg", "कलौंजी", "karunjeeragam kalonji black cumin", "ic_shop_017", {"te": "నల్ల జీలకర్ర", "kn": "ಕಪ್ಪು ಜೀರಿಗೆ"}),
        ("Fennel Seeds (Sombu)", "சோம்பு", "kg", "सौंफ", "sombu saunf fennel", "ic_shop_017", {"te": "సోంపు", "kn": "ಸೋಂಪು", "ml": "പെരുംജീരകം"}),
        ("Ajwain (Omam)", "ஓமம்", "kg", "अजवाइन", "omam ajwain carom", "ic_shop_017", {"te": "వాము", "kn": "ಓಂ ಕಾಳು"}),
        ("Poppy Seeds (Kasakasa)", "கசகசா", "kg", "खसखस", "kasakasa poppy seeds", "ic_shop_017", {"te": "గసగసాలు", "kn": "ಗಸಗಸೆ"}),
        ("Black Sesame Seeds", "கருப்பு எள்", "kg", "काला तिल", "karuppu ellu black sesame", "ic_shop_017", {"te": "నల్ల నువ్వులు", "kn": "ಕಪ್ಪು ಎಳ್ಳು"}),
        ("White Sesame Seeds", "வெள்ளை எள்", "kg", "सफेद तिल", "vellai ellu white sesame", "ic_shop_017", {"te": "తెల్ల నువ్వులు", "kn": "ಬಿಳಿ ಎಳ್ಳು"}),
        ("Guntur Dry Chilli", "குண்டூர் வரமிளகாய்", "kg", "गुंटूर सूखी मिर्च", "guntur dry chilli", "ic_shop_016", {"te": "గుంటూరు ఎండు మిర్చి"}),
        ("Byadgi Dry Chilli", "பியாடகி வரமிளகாய்", "kg", "ब्याडगी सूखी मिर्च", "byadgi kashmiri chilli", "ic_shop_016", {"kn": "ಬ್ಯಾಡಗಿ ಮೆಣಸಿನಕಾಯಿ"}),
        ("Ramnad Mundu Chilli", "ராமநாதபுரம் குண்டு மிளகாய்", "kg", "गोल सूखी मिर्च", "ramnad gundu mundu chilli", "ic_shop_016", None),
        ("Dry Ginger Whole (Sukku)", "முழு சுக்கு", "kg", "साबुत सोंठ", "mulu sukku dry ginger", "ic_shop_017", {"te": "శొంఠి", "kn": "ಒಣ ಶುಂಠಿ"}),
        ("Long Pepper (Thippili)", "திப்பிலி", "kg", "पिप्पली", "thippili long pepper", "ic_shop_017", None),
        ("Licorice Root (Athimadhuram)", "அதிமதுரம்", "kg", "मुलेठी", "athimadhuram mulethi licorice", "ic_shop_017", None),
        ("Kadukkai Haritaki Whole", "கடுக்காய்", "kg", "हरड़", "kadukkai haritaki siddha", "ic_shop_017", {"te": "కరక్కాయ", "kn": "ಅಳಲೆಕಾಯಿ"}),
        ("Thandrikai Bibhitaki Whole", "தான்றிக்காய்", "kg", "बहेड़ा", "thandrikai bibhitaki siddha", "ic_shop_017", {"te": "తానికాయ", "kn": "ತಾರೆಕಾಯಿ"}),
        ("Dry Amla (Nellikai)", "காய்ந்த நெல்லிக்காய்", "kg", "सूखा आंवला", "dry amla nellikai", "ic_shop_017", None),
        ("Asafoetida Cake (Katti Perungayam)", "கட்டிப் பெருங்காயம்", "50g", "डली हींग", "katti perungayam hing cake", "ic_shop_019", {"te": "ఇంగువ గడ్డ", "kn": "ಇಂಗು"}),
        ("Asafoetida Powder", "பெருங்காயத் தூள்", "50g", "हींग पाउडर", "perungayam hing powder", "ic_shop_019", {"te": "ఇంగువ పొడి", "kn": "ಇಂಗು ಪುಡಿ"}),
        ("Saffron Strands (Kungumapoo)", "குங்குமப்பூ", "1g", "केसर", "kungumapoo kesar saffron", "ic_shop_019", {"te": "కుంకుమపువ్వు", "kn": "ಕೇಸರಿ"}),
        ("Edible Pachai Karpooram", "சமையல் பச்சைக் கற்பூரம்", "25g", "खाने का पचाई कपूर", "pachai karpooram edible camphor", "ic_shop_019", None),
        ("Seedless Old Tamarind", "கொட்டை இல்லாத பழைய புளி", "kg", "बिना बीज इमली", "seedless old puli tamarind", "ic_shop_020", {"te": "గింజ లేని చింతపండు", "kn": "ಬೀಜ ಇಲ್ಲದ ಹುಣಸೆಹಣ್ಣು"}),
        ("Himalayan Pink Salt", "இந்துப்பு", "500g", "सेंधा नमक", "indhuppu pink rock salt", "ic_shop_010", {"te": "సైంధవ లవణం", "kn": "ಸೈಂಧವ ಉಪ್ಪು"}),
        ("Black Salt (Kala Namak)", "கருப்பு உப்பு", "200g", "काला नमक", "karuppu uppu kala namak", "ic_shop_010", {"te": "నల్ల ఉప్పు", "kn": "ಕಪ್ಪು ಉಪ್ಪು"}),
        ("Cooking Baking Soda", "சமையல் சோடா", "100g", "मीठा सोडा", "samayal baking soda", "ic_shop_010", {"te": "వంట సోడా", "kn": "ಅಡುಗೆ ಸೋಡಾ"}),
        ("Baking Powder", "பேக்கிங் பவுடர்", "100g", "बेकिंग पाउडर", "baking powder cake", "ic_shop_010", None),
        ("Dry Active Yeast", "ஈஸ்ட்", "50g", "यीस्ट", "dry yeast bread", "ic_shop_010", None),
        ("Vanilla Custard Powder", "கஸ்டர்ட் பவுடர்", "100g", "कस्टर्ड पाउडर", "custard powder", "ic_shop_019", None),
        ("Vanilla Baking Essence", "வெண்ணிலா எசன்ஸ்", "20ml", "वनीला एसेंस", "vanilla essence", "ic_shop_019", None),
        ("Sundakkai Vathal", "சுண்டைக்காய் வத்தல்", "100g", "सुंडक्काई वत्तल", "sundakkai turkey berry vathal", "ic_shop_020", None),
        ("Manathakkali Vathal", "மணத்தக்காளி வத்தல்", "100g", "मनथक्काली वत्तल", "manathakkali vathal", "ic_shop_020", None),
        ("Mithukku Vathal", "மிதுக்கு வத்தல்", "100g", "मिथुक्कू वत्तल", "mithukku kovakkai vathal", "ic_shop_020", None),
        ("Mor Milagai (Curd Chilli)", "மோர் மிளகாய்", "100g", "दही मिर्च", "mor milagai curd chilli", "ic_shop_016", {"te": "చల్ల మిరపకాయలు"}),
        ("Onion Vadagam", "வெங்காய வடகம்", "100g", "प्याज वड़गम", "vengaya vadagam", "ic_shop_020", None),
        ("Urad Appalam (Papad)", "அப்பளம்", "100g", "पापड़", "appalam papad", "ic_shop_050", {"te": "అప్పడాలు", "kn": "ಹಪ್ಪಳ", "ml": "പപ്പടം"}),
        ("Rice Fryums (Arisi Vadam)", "அரிசி வடம்", "200g", "चावल पापड़", "arisi vadam fryums", "ic_shop_050", {"te": "బియ్యం వడియాలు", "kn": "ಅಕ್ಕಿ ಸಂಡಿಗೆ"}),
        ("Sago Vadam (Javvarisi)", "ஜவ்வரிசி வடம்", "200g", "साबूदाना पापड़", "javvarisi sago vadam", "ic_shop_050", None),
        ("Mango Pickle", "மாங்காய் ஊறுகாய்", "200g", "आम का अचार", "mangai mango oorugai pickle", "ic_shop_021", {"te": "మామిడికాయ ఊరగాయ", "kn": "ಮಾವಿನ ಉಪ್ಪಿನಕಾಯಿ", "ml": "മാങ്ങ അച്ചാർ"}),
        ("Lemon Pickle", "எலுமிச்சை ஊறுகாய்", "200g", "नींबू का अचार", "elumichai lemon pickle", "ic_shop_021", {"te": "నిమ్మకాయ ఊరగాయ", "kn": "ನಿಂಬೆ ಉಪ್ಪಿನಕಾಯಿ", "ml": "നാരങ്ങ അച്ചാർ"}),
        ("Garlic Pickle", "பூண்டு ஊறுகாய்", "200g", "लहसुन का अचार", "poondu garlic pickle", "ic_shop_021", {"te": "వెల్లుల్లి ఊరగాయ", "kn": "ಬೆಳ್ಳುಳ್ಳಿ ಉಪ್ಪಿನಕಾಯಿ"}),
        ("Citron Pickle (Narthangai)", "நார்த்தங்காய் ஊறுகாய்", "200g", "नारंगी अचार", "narthangai citron pickle", "ic_shop_021", None),
        ("Ginger Pickle (Inji)", "இஞ்சி ஊறுகாய்", "200g", "अदरक का अचार", "inji ginger pickle", "ic_shop_021", {"te": "అల్లం పచ్చడి"}),
        ("Avakkai Mango Pickle", "ஆவக்காய் ஊறுகாய்", "200g", "अवकाई अचार", "avakkai mango pickle", "ic_shop_021", {"te": "ఆవకాయ"}),
        ("Gongura Pickle", "புளிச்சகீரை ஊறுகாய்", "200g", "गोंगुरा अचार", "gongura pulichakeerai pickle", "ic_shop_021", {"te": "గోంగూర పచ్చడి"}),
        ("Mixed Veg Pickle", "கலவை ஊறுகாய்", "200g", "मिक्स अचार", "mixed veg pickle", "ic_shop_021", None),
        ("Whole Cashew (W240)", "முழு முந்திரி", "kg", "साबुत काजू", "mundhiri kaju whole cashew", "ic_shop_022", {"te": "జీడిపప్పు", "kn": "ಗೋಡಂಬಿ", "ml": "കശുവണ്ടി", "bn": "কাজুবাদাম"}),
        ("Split Cashew (2-Piece)", "உடைத்த பாதி முந்திரி", "kg", "दो टुकड़ा काजू", "split cashew udaitha mundhiri", "ic_shop_022", {"te": "జీడిపప్పు బద్దలు"}),
        ("Broken Payasam Cashew", "பொடி முந்திரி", "kg", "टुकड़ा काजू", "podi broken cashew", "ic_shop_022", None),
        ("Badam (Almonds)", "பாதாம்", "kg", "बादाम", "badam almond dry fruit", "ic_shop_022", {"te": "బాదం", "kn": "ಬಾದಾಮಿ", "ml": "ബദാം"}),
        ("Golden Dry Raisins", "உலர் திராட்சை", "kg", "किशमिश", "ular dratchai kishmish raisins", "ic_shop_023", {"te": "కిస్మిస్", "kn": "ಒಣ ದ್ರಾಕ್ಷಿ", "ml": "ഉണക്കമുന്തിരി"}),
        ("Black Dry Grapes", "கருப்பு உலர் திராட்சை", "kg", "काली किशमिश", "karuppu dratchai black raisin", "ic_shop_023", None),
        ("Salted Pistachio", "பிஸ்தா", "kg", "पिस्ता", "pista pistachio", "ic_shop_022", {"te": "పిస్తా", "kn": "ಪಿಸ್ತಾ"}),
        ("Walnut Kernels", "அக்ரூட்", "kg", "अखरोट", "walnut akroot", "ic_shop_022", {"te": "వాల్నట్", "kn": "ಅಕ್ರೋಟ್"}),
        ("Dry Figs (Athi Pazham)", "அத்திப்பழம்", "kg", "अंजीर", "athi pazham dry fig", "ic_shop_023", {"te": "అంజీర", "kn": "ಅಂಜೂರ"}),
        ("Dry Apricots", "உலர் ஆப்ரிகாட்", "250g", "सूखी खुबानी", "dry apricot", "ic_shop_023", None),
        ("Dry Coconut (Kopparai)", "கொப்பரைத் தேங்காய்", "kg", "सूखा नारियल खोपरा", "kopparai dry coconut", "ic_shop_022", {"te": "ఎండు కొబ్బరి", "kn": "ಒಣ ಕೊಬ್ಬರಿ"}),
        ("Desiccated Coconut Powder", "தேங்காய் துருவல் பவுடர்", "250g", "नारियल बुरादा", "desiccated coconut powder", "ic_shop_022", None),
    ]),
    ("GROC_OIL", "ic_shop_024", 0, 0, 0, 1, 1, [
        ("Chekku Gingelly Oil", "மரச்செக்கு நல்லெண்ணெய்", "L", "कच्ची घानी तिल का तेल", "marachekku nallennai wood pressed sesame oil", None, {"te": "గానుగ నువ్వుల నూనె", "kn": "ಗಾಣದ ಎಳ್ಳೆಣ್ಣೆ", "ml": "ചക്കിലാട്ടിയ നല്ലെണ്ണ"}),
        ("Chekku Black Sesame Oil", "கருப்பு எள் செக்கு எண்ணெய்", "L", "काले तिल का तेल", "karuppu ellu chekku oil", None, None),
        ("Chekku Groundnut Oil", "மரச்செக்கு கடலை எண்ணெய்", "L", "कच्ची घानी मूंगफली तेल", "marachekku kadalai ennai groundnut oil", None, {"te": "గానుగ వేరుశనగ నూనె", "kn": "ಗಾಣದ ಶೇಂಗಾ ಎಣ್ಣೆ"}),
        ("Chekku Coconut Oil", "மரச்செக்கு தேங்காய் எண்ணெய்", "L", "कच्ची घानी नारियल तेल", "marachekku thengai ennai coconut oil", None, {"te": "గానుగ కొబ్బరి నూనె", "ml": "ചക്കിലാട്ടിയ വെളിച്ചെണ്ണ"}),
        ("Virgin Coconut Cooking Oil", "கன்னி தேங்காய் எண்ணெய்", "500ml", "वर्जिन नारियल तेल", "virgin coconut oil", None, None),
        ("Refined Rice Bran Oil", "தவிட்டு எண்ணெய்", "1L", "राइस ब्रान तेल", "rice bran heart oil", "ic_shop_025", {"te": "రైస్ బ్రాన్ నూనె", "kn": "ರೈಸ್ ಬ್ರಾನ್ ಎಣ್ಣೆ"}),
        ("Mustard Cooking Oil", "கடுகு எண்ணெய்", "1L", "सरसों का तेल", "kadugu ennai sarso mustard oil", None, {"te": "ఆవ నూనె", "bn": "সরষের তেল"}),
        ("Palmolein Cooking Oil", "பாமாயில் சமையல் எண்ணெய்", "1L", "पामोलीन तेल", "palmolein oil", "ic_shop_025", {"te": "పామాయిల్", "kn": "ಪಾಮ್ ಎಣ್ಣೆ"}),
        ("Cold-Pressed Safflower Oil", "குசுமா செக்கு எண்ணெய்", "1L", "कुसुम तेल", "safflower kusuma oil", None, None),
        ("Corn Cooking Oil", "சோள எண்ணெய்", "1L", "कॉर्न ऑयल", "corn cooking oil", "ic_shop_025", None),
        ("Olive Cooking Oil", "ஆலிவ் எண்ணெய்", "500ml", "ऑलिव ऑयल", "olive cooking oil", "ic_shop_025", None),
        ("Extra Virgin Olive Oil", "எக்ஸ்ட்ரா விர்ஜின் ஆலிவ் எண்ணெய்", "500ml", "एक्स्ट्रा वर्जिन ऑलिव ऑयल", "extra virgin olive oil", "ic_shop_025", None),
        ("Edible Castor Oil", "சமையல் ஆமணக்கு எண்ணெய்", "200ml", "खाने का अरंडी तेल", "edible castor oil", None, {"te": "ఆముదం నూనె", "kn": "ಹರಳೆಣ್ಣೆ"}),
        ("Pure Cow Ghee", "பசு நெய்", "500ml", "गाय का घी", "pasu nei cow ghee", "ic_shop_026", {"te": "ఆవు నెయ్యి", "kn": "ಹಸುವಿನ ತುಪ್ಪ", "ml": "പശുവിൻ നെയ്യ്"}),
        ("Buffalo Ghee", "எருமை நெய்", "500ml", "भैंस का घी", "erumai buffalo ghee", "ic_shop_026", {"te": "గేదె నెయ్యి", "kn": "ಎಮ್ಮೆ ತುಪ್ಪ"}),
        ("Vanaspati Shortening", "வனஸ்பதி", "500g", "वनस्पति घी", "vanaspati vegetable ghee", "ic_shop_026", None),
    ]),
    ("GROC_SNACK", "ic_shop_042", 0, 0, 0, 1, 2, [
        ("Leaf Assam Tea", "இலை டீ தூள்", "250g", "पत्ती चाय", "leaf assam tea", None, {"te": "ఆకు టీ పొడి", "kn": "ಎಲೆ ಚಹಾ ಪುಡಿ"}),
        ("Cardamom Tea Powder", "ஏலக்காய் டீ தூள்", "250g", "इलायची चाय", "elakkai cardamom tea", None, None),
        ("Masala Chai Mix", "மசாலா டீ தூள்", "250g", "मसाला चाय", "masala chai powder", None, None),
        ("Green Tea Bags", "கிரீன் டீ பேக்", "set", "ग्रीन टी बैग्स", "green tea bags", None, None),
        ("Filter Coffee 80:20", "பில்டர் காபி 80 20", "200g", "फिल्टर कॉफी 80 20", "filter coffee 80 20 chicory", "ic_shop_043", {"te": "ఫిల్టర్ కాఫీ 80 20"}),
        ("Filter Coffee 70:30", "பில்டர் காபி 70 30", "200g", "फिल्टर कॉफी 70 30", "filter coffee 70 30", "ic_shop_043", None),
        ("Pure Roast Coffee 100%", "சுத்தமான காபி தூள் 100", "200g", "शुद्ध कॉफी 100", "pure 100 coffee", "ic_shop_043", None),
        ("Instant Coffee Pouch", "இன்ஸ்டன்ட் காபி", "50g", "इंस्टेंट कॉफी", "instant coffee pouch jar", "ic_shop_043", None),
        ("Sukku Malli Coffee Mix", "சுக்கு மல்லி காபி", "100g", "सोंठ धनिया कॉफी", "sukku malli coffee", "ic_shop_043", None),
        ("Roasted Chicory Powder", "சிக்கரி தூள்", "100g", "चिकरी पाउडर", "chicory coffee powder", "ic_shop_043", None),
        ("Malt Health Drink", "சத்து மாவு பானம்", "500g", "हेल्थ ड्रिंक", "malt health drink powder", "ic_shop_044", {"te": "హెల్త్ డ్రింక్"}),
        ("Chocolate Milk Mix", "சாக்லேட் மில்க் மிக்ஸ்", "500g", "चॉकलेट मिल्क मिक्स", "chocolate health drink", "ic_shop_044", None),
        ("Badam Drink Mix", "பாதாம் பால் மிக்ஸ்", "200g", "बादाम ड्रिंक मिक्स", "badam milk mix powder", "ic_shop_044", None),
        ("Baking Cocoa Powder", "கோகோ பவுடர்", "100g", "कोको पाउडर", "cocoa powder", "ic_shop_044", None),
        ("20L Drinking Water Refill", "இருபது லிட்டர் தண்ணி கேன் ரீபில்", "20L", "बीस लीटर पानी रिफिल", "20l water can refill", "ic_shop_046", {"te": "20 లీటర్ల నీళ్ల క్యాన్", "kn": "20 ಲೀಟರ್ ನೀರಿನ ಕ್ಯಾನ್", "ml": "20 ലിറ്റർ വെള്ളം ക്യാൻ"}),
        ("20L New Water Can Deposit", "புது இருபது லிட்டர் கேன் டெபாசிட்", "20L", "नया बीस लीटर कैन डिपॉजिट", "20l new water can deposit", "ic_shop_046", None),
        ("1L Packaged Drinking Water", "ஒரு லிட்டர் குடிநீர் பாட்டில்", "1L", "एक लीटर पानी बोतल", "1l water bottle", "ic_shop_046", {"te": "1 లీటర్ నీళ్ల బాటిల్"}),
        ("5L Water Can", "ஐந்து லிட்டர் குடிநீர் கேன்", "5L", "पांच लीटर पानी जार", "5l water jar", "ic_shop_046", None),
        ("Ginger Lemon Soda", "இஞ்சி எலுமிச்சை சோடா", "200ml", "अदरक नींबू सोडा", "ginger lemon soda", "ic_shop_045", None),
        ("Goli Soda Bottle", "கோலி சோடா", "200ml", "गोली सोडा", "goli paneer soda", "ic_shop_045", None),
        ("Nannari Sarbath Syrup", "நன்னாரி சர்பத்", "500ml", "नन्नारी शरबत", "nannari sarbath syrup", "ic_shop_045", {"te": "నన్నారి షర్బత్"}),
        ("Rose Syrup Bottle", "ரோஸ் சிரப்", "500ml", "रोज़ शरबत", "rose milk syrup", "ic_shop_045", None),
        ("Mango Fruit Drink", "மாம்பழ ஜூஸ் பாட்டில்", "500ml", "मैंगो ड्रिंक", "mango juice drink", "ic_shop_045", None),
        ("Mixed Fruit Juice Pack", "கலவை பழ ஜூஸ்", "1L", "मिक्स फ्रूट जूस", "mixed fruit juice", "ic_shop_045", None),
        ("Energy Glucose Powder", "குளுக்கோஸ் பவுடர்", "250g", "ग्लूकोज़ पाउडर", "glucose energy drink powder", "ic_shop_044", None),
        ("ORS Electrolyte Pack", "ஓஆர்எஸ் பவுடர்", "pc", "ओआरएस पैकेट", "ors oral rehydration pack", "ic_shop_044", None),
        ("Marie Biscuit", "மேரி பிஸ்கட்", "200g", "मैरी बिस्किट", "marie tea biscuit", "ic_shop_047", {"te": "మేరీ బిస్కెట్"}),
        ("Glucose Biscuit", "குளுக்கோஸ் பிஸ்கட்", "100g", "ग्लूकोज़ बिस्किट", "glucose biscuit", "ic_shop_047", None),
        ("Cream Sandwich Biscuit", "கிரீம் பிஸ்கட்", "100g", "क्रीम बिस्किट", "cream sandwich biscuit", "ic_shop_047", None),
        ("Chocolate Biscuit", "சாக்லேட் பிஸ்கட்", "100g", "चॉकलेट बिस्किट", "chocolate cookie biscuit", "ic_shop_047", None),
        ("Digestive Oat Biscuit", "டைஜெஸ்டிவ் பிஸ்கட்", "200g", "डाइजेस्टिव बिस्किट", "digestive high fiber biscuit", "ic_shop_047", None),
        ("Sugar-Free Biscuit", "சர்க்கரை இல்லாத பிஸ்கட்", "100g", "शुगर फ्री बिस्किट", "sugar free diabetic biscuit", "ic_shop_047", None),
        ("Sweet & Salty Cracker", "இனிப்பு உப்பு பிஸ்கட்", "100g", "मीठा नमकीन बिस्किट", "sweet salty cracker biscuit", "ic_shop_047", None),
        ("Ragi Millet Biscuit", "ராகி பிஸ்கட்", "100g", "रागी बिस्किट", "ragi millet biscuit", "ic_shop_047", None),
        ("Wafer Biscuit Rolls", "வேபர் பிஸ்கட்", "100g", "वेफर बिस्किट", "wafer cream rolls", "ic_shop_047", None),
        ("Instant Masala Noodles", "மசாலா நூடுல்ஸ்", "100g", "मसाला नूडल्स", "masala instant noodles", "ic_shop_048", {"te": "మసాలా నూడిల్స్", "kn": "ಮಸಾಲಾ ನೂಡಲ್ಸ್"}),
        ("Atta Veg Noodles", "கோதுமை நூடுல்ஸ்", "100g", "आटा नूडल्स", "atta wheat noodles", "ic_shop_048", None),
        ("Hakka Chowmein Noodles", "ஹக்கா நூடுல்ஸ்", "200g", "हक्का नूडल्स", "hakka chowmein noodles", "ic_shop_048", None),
        ("Roasted Vermicelli (Semiya)", "வறுத்த சேமியா", "200g", "भुनी सेवई", "varutha roasted semiya vermicelli", "ic_shop_048", {"te": "వేయించిన సేమియా", "kn": "ಹುರಿದ ಶಾವಿಗೆ"}),
        ("Wheat Vermicelli", "கோதுமை சேமியா", "200g", "गेहूं सेवई", "godhumai wheat semiya", "ic_shop_048", None),
        ("Ragi Vermicelli", "கேழ்வரகு சேமியா", "200g", "रागी सेवई", "ragi semiya", "ic_shop_048", None),
        ("Kambu Vermicelli", "கம்பு சேமியா", "200g", "बाजरा सेवई", "kambu semiya", "ic_shop_048", None),
        ("Macaroni Pasta", "மக்ரோனி பாஸ்தா", "200g", "मैकरोनी पास्ता", "macaroni pasta", "ic_shop_048", None),
        ("Penne Pasta", "பென்னே பாஸ்தா", "200g", "पेन्ने पास्ता", "penne pasta", "ic_shop_048", None),
        ("Corn Flakes", "கார்ன் பிளேக்ஸ்", "250g", "कॉर्न फ्लेक्स", "corn flakes breakfast", "ic_shop_048", None),
        ("Fruit & Nut Muesli", "மியூஸ்லி", "250g", "म्यूसली", "muesli breakfast", "ic_shop_048", None),
        ("Tomato Ketchup", "டொமேட்டோ சாஸ்", "500g", "टोमैटो सॉस", "tomato sauce ketchup", "ic_shop_049", {"te": "టొమాటో సాస్", "kn": "ಟೊಮೆಟೊ ಸಾಸ್"}),
        ("Green Chilli Sauce", "கிரீன் சில்லி சாஸ்", "200g", "ग्रीन चिली सॉस", "green chilli sauce", "ic_shop_049", None),
        ("Red Chilli Sauce", "ரெட் சில்லி சாஸ்", "200g", "रेड चिली सॉस", "red chilli sauce", "ic_shop_049", None),
        ("Dark Soy Sauce", "சோயா சாஸ்", "200ml", "सोया सॉस", "dark soy sauce", "ic_shop_049", None),
        ("Cooking Vinegar", "வினிகர்", "200ml", "सिरका", "vinegar sirka", "ic_shop_049", None),
        ("Veg Mayonnaise", "மயோனைஸ்", "250g", "मेयोनीज़", "veg mayonnaise", "ic_shop_049", None),
        ("Schezwan Chutney", "செஸ்வான் சட்னி", "250g", "शेज़वान चटनी", "schezwan sauce chutney", "ic_shop_049", None),
        ("Mixed Fruit Jam", "பழ ஜாம்", "200g", "मिक्स फ्रूट जैम", "mixed fruit jam", "ic_shop_049", {"te": "ఫ్రూట్ జామ్"}),
        ("Pure Forest Honey", "தேன் பாட்டில்", "250g", "शुद्ध शहद", "then honey bottle", "ic_shop_049", {"te": "తేనె", "kn": "ಜೇನುತುಪ್ಪ", "ml": "തേൻ"}),
        ("Peanut Butter", "பீநட் பட்டர்", "350g", "पीनट बटर", "peanut butter creamy crunchy", "ic_shop_049", None),
        ("Coconut-Oil Nendran Chips", "தேங்காய் எண்ணெய் வாழைக்காய் சிப்ஸ்", "250g", "नारियल तेल केला चिप्स", "coconut oil nendran banana chips", "ic_shop_050", {"ml": "നേന്ത്രക്കായ ചിപ്സ്"}),
        ("Salted Potato Chips", "உருளைக்கிழங்கு சிப்ஸ்", "100g", "आलू चिप्स", "salted potato chips", "ic_shop_050", {"te": "బంగాళదుంప చిప్స్"}),
        ("Tapioca Chips (Maravalli)", "மரவள்ளி சிப்ஸ்", "200g", "कसावा चिप्स", "maravalli tapioca chips", "ic_shop_050", None),
        ("Madras Kara Mixture", "கார மிக்சர்", "250g", "तीखा मिक्सचर", "kara mixture snacks", "ic_shop_050", None),
        ("Sweet Cornflakes Mixture", "இனிப்பு மிக்சர்", "250g", "मीठा मिक्सचर", "sweet mixture", "ic_shop_050", None),
        ("Kai Murukku", "கை முறுக்கு", "250g", "मुरुक्कू चकली", "kai murukku", "ic_shop_050", None),
        ("Butter Murukku", "வெண்ணெய் முறுக்கு", "250g", "बटर मुरुक्कू", "butter murukku", "ic_shop_050", None),
        ("Thenkuzhal Murukku", "தேன்குழல் முறுக்கு", "250g", "थेनकुझल मुरुक्कू", "thenkuzhal murukku", "ic_shop_050", None),
        ("Omapodi Sev", "ஓமப்பொடி", "250g", "ओमपोड़ी सेव", "omapodi sev", "ic_shop_050", None),
        ("Kara Sev", "காரா சேவ்", "250g", "तीखा सेव", "kara sev pepper", "ic_shop_050", None),
        ("Ribbon Pakoda", "ரிப்பன் பக்கோடா", "250g", "रिबन पकोड़ा", "ribbon pakoda", "ic_shop_050", None),
        ("Masala Peanuts (Kara Kadalai)", "கார வேர்க்கடலை", "250g", "मसाला मूंगफली", "kara verkadalai masala peanut", "ic_shop_050", None),
        ("Thattai Crispy", "தட்டை", "250g", "थट्टई", "thattai nipattu", "ic_shop_050", None),
        ("Uppu Seedai", "உப்பு சீடை", "250g", "नमकीन सीडई", "uppu seedai", "ic_shop_050", None),
        ("Vella Seedai", "வெல்ல சீடை", "250g", "मीठी सीडई", "vella sweet seedai", "ic_shop_050", None),
        ("Adhirasam Traditional", "அதிரசம்", "250g", "अतिरसम", "adhirasam sweet", "ic_shop_040", None),
        ("Peanut Chikki (Kadalai Mittai)", "கடலை மிட்டாய்", "200g", "मूंगफली चिक्की", "kadalai mittai kovilpatti chikki", "ic_shop_050", {"te": "పల్లీ పట్టీ", "kn": "ಕಡಲೆಕಾಯಿ ಚಿಕ್ಕಿ"}),
        ("Sesame Chikki (Ellu Mittai)", "எள்ளு மிட்டாய்", "200g", "तिल चिक्की", "ellu mittai sesame chikki", "ic_shop_050", None),
        ("Roasted Fox Nuts (Makhana)", "தாமரை விதை மக்கானா", "100g", "मखाना", "makhana fox nut", "ic_shop_050", None),
    ]),
    ("GROC_HOME", "ic_shop_051", 0, 0, 0, 0, 3, [
        ("Neem Herbal Bath Soap", "வேப்பிலை குளியல் சோப்பு", "100g", "नीम साबुन", "neem herbal bath soap", None, {"te": "వేప సబ్బు", "kn": "ಬೇವಿನ ಸಾಬೂನು"}),
        ("Sandalwood Bath Soap", "சந்தன குளியல் சோப்பு", "100g", "चंदन साबुन", "sandal chandan bath soap", None, {"te": "గంధం సబ్బు", "kn": "ಗಂಧದ ಸಾಬೂನು"}),
        ("Turmeric Bath Soap", "மஞ்சள் குளியல் சோப்பு", "100g", "हल्दी साबुन", "manjal bath soap", None, None),
        ("Baby Mild Soap", "குழந்தை குளியல் சோப்பு", "75g", "बेबी साबुन", "baby mild soap", None, None),
        ("Antiseptic Bath Soap", "கிருமிநாசினி சோப்பு", "100g", "एंटीसेप्टिक साबुन", "antiseptic soap", None, None),
        ("Glycerine Bath Soap", "கிளிசரின் சோப்பு", "100g", "ग्लिसरीन साबुन", "glycerine soap", None, None),
        ("Body Wash Gel", "பாடி வாஷ் ஜெல்", "250ml", "बॉडी वॉश", "body wash shower gel", "ic_shop_052", None),
        ("Kasturi Bath Turmeric", "குளியல் கஸ்தூரி மஞ்சள்", "100g", "कस्तूरी हल्दी उबटन", "kasturi bath manjal", "ic_shop_071", None),
        ("Nalangu Maavu Bath Powder", "நலங்கு மாவு", "250g", "उबटन पाउडर", "nalangu maavu bath powder", "ic_shop_071", None),
        ("Body Moisturizer Lotion", "பாடி லோஷன்", "200ml", "बॉडी लोशन", "body lotion moisturizer", "ic_shop_052", None),
        ("Petroleum Jelly", "பெட்ரோலியம் ஜெல்லி", "50g", "पेट्रोलियम जेली", "petroleum jelly", "ic_shop_052", None),
        ("Cooling Talcum Powder", "டால்கம் பவுடர்", "100g", "टैल्कम पाउडर", "talcum cooling powder", "ic_shop_055", None),
        ("Prickly Heat Powder", "வேர்க்குரு பவுடர்", "100g", "घमौरी पाउडर", "prickly heat powder", "ic_shop_055", None),
        ("Deodorant Body Spray", "பாடி ஸ்ப்ரே", "150ml", "डिओडोरेंट स्प्रे", "deodorant body spray", "ic_shop_055", None),
        ("Aloe Vera Skin Gel", "கற்றாழை ஜெல்", "100g", "एलोवेरा जेल", "aloe vera katrazhai gel", "ic_shop_053", None),
        ("Neem Face Wash", "வேப்பிலை பேஸ் வாஷ்", "100ml", "नीम फेस वॉश", "neem face wash", "ic_shop_052", None),
        ("Herbal Shampoo", "மூலிகை ஷாம்பூ", "200ml", "हर्बल शैम्पू", "herbal shampoo", "ic_shop_052", {"te": "హెర్బల్ షాంపూ", "kn": "ಹರ್ಬಲ್ ಶಾಂಪೂ"}),
        ("Anti-Dandruff Shampoo", "பொடுகு நீக்கும் ஷாம்பூ", "200ml", "एंटी डैंड्रफ शैम्पू", "anti dandruff shampoo", "ic_shop_052", None),
        ("Hair Conditioner", "ஹேர் கண்டிஷனர்", "200ml", "हेयर कंडीशनर", "hair conditioner", "ic_shop_052", None),
        ("Shikakai Hair Wash Powder", "சீயக்காய் தூள்", "250g", "शिकाकाई पाउडर", "seekakai shikakai hair powder", "ic_shop_053", {"te": "సీకాయ పొడి", "kn": "ಸೀಗೆಕಾಯಿ ಪುಡಿ"}),
        ("Henna Mehndi Powder", "மருதாணி தூள்", "100g", "मेहंदी पाउडर", "marudhani henna mehndi powder", "ic_shop_053", None),
        ("Jasmine Hair Oil", "மல்லிகை தலை எண்ணெய்", "200ml", "चमेली तेल", "jasmine malligai hair oil", "ic_shop_053", None),
        ("Amla Hair Oil", "நெல்லிக்காய் தலை எண்ணெய்", "200ml", "आंवला तेल", "amla hair oil", "ic_shop_053", None),
        ("Cooling Menthol Hair Oil", "குளிர்ச்சி தலை எண்ணெய்", "200ml", "ठंडा तेल", "cooling menthol hair oil", "ic_shop_053", None),
        ("Coconut Hair Oil Bottle", "தேங்காய் தலை எண்ணெய்", "200ml", "नारियल हेयर ऑयल", "coconut hair oil bottle", "ic_shop_053", None),
        ("Adult Soft Toothbrush", "டூத் பிரஷ்", "pc", "टूथब्रश", "adult toothbrush soft medium", "ic_shop_054", {"te": "టూత్ బ్రష్", "kn": "ಟೂತ್ ಬ್ರಷ್"}),
        ("Kids Toothbrush", "குழந்தை டூத் பிரஷ்", "pc", "बच्चों का टूथब्रश", "kids toothbrush", "ic_shop_054", None),
        ("Herbal Toothpaste", "மூலிகை டூத் பேஸ்ட்", "100g", "हर्बल टूथपेस्ट", "herbal toothpaste", "ic_shop_054", None),
        ("Sensitivity Toothpaste", "பல் கூச்சம் பேஸ்ட்", "100g", "सेंसिटिव टूथपेस्ट", "sensitivity toothpaste", "ic_shop_054", None),
        ("Traditional Tooth Powder", "பல்பொடி", "100g", "दंत मंजन", "palpodi tooth powder", "ic_shop_054", None),
        ("Mint Mouthwash", "மவுத் வாஷ்", "250ml", "माउथवॉश", "mouthwash mint", "ic_shop_054", None),
        ("Steel Tongue Cleaner", "நாக்கு வழிப்பான்", "pc", "टंग क्लीनर", "tongue cleaner steel", "ic_shop_054", None),
        ("Shaving Razor", "ஷேவிங் ரேசர்", "pc", "शेविंग रेज़र", "shaving razor", "ic_shop_055", None),
        ("Double Edge Razor Blades", "ஷேவிங் பிளேடு", "set", "ब्लेड पैकेट", "razor blades pack", "ic_shop_055", None),
        ("Shaving Cream Tube", "ஷேவிங் கிரீம்", "70g", "शेविंग क्रीम", "shaving cream foam", "ic_shop_055", None),
        ("Cotton Ear Buds", "காட்டன் பட்ஸ்", "set", "कॉटन बड्स", "ear buds cotton", "ic_shop_055", None),
        ("Absorbent Cotton Roll", "மருத்துவப் பஞ்சு", "100g", "रूई रोल", "medical cotton roll", "ic_shop_060", None),
        ("Adhesive Bandage Strips", "பாண்டேஜ் பிளாஸ்டர்", "set", "बैंडेज पट्टी", "bandage plaster strip", "ic_shop_060", None),
        ("Antiseptic First-Aid Liquid", "கிருமிநாசினி திரவம்", "100ml", "एंटीसेप्टिक लिक्विड", "antiseptic first aid liquid", "ic_shop_060", None),
        ("Liquid Handwash", "கை கழுவும் திரவம்", "200ml", "हैंडवॉश", "handwash liquid", "ic_shop_060", {"te": "హ్యాండ్ వాష్", "kn": "ಹ್ಯಾಂಡ್ ವಾಶ್"}),
        ("Hand Sanitizer Gel", "சானிடைசர் ஜெல்", "100ml", "सैनिटाइज़र", "hand sanitizer gel", "ic_shop_060", None),
        ("Baby Diaper Newborn Tape", "பிறந்த குழந்தை டேப் டயப்பர்", "set", "नवजात टेप डायपर", "nb newborn tape diaper", "ic_shop_056", None),
        ("Baby Diaper Small Pant", "ஸ்மால் பேண்ட் டயப்பர்", "set", "स्मॉल पैंट डायपर", "small s pant diaper", "ic_shop_056", None),
        ("Baby Diaper Medium Pant", "மீடியம் பேண்ட் டயப்பர்", "set", "मीडियम पैंट डायपर", "medium m pant diaper", "ic_shop_056", None),
        ("Baby Diaper Large Pant", "லார்ஜ் பேண்ட் டயப்பர்", "set", "लार्ज पैंट डायपर", "large l pant diaper", "ic_shop_056", None),
        ("Baby Diaper XL Pant", "எக்ஸ் எல் பேண்ட் டயப்பர்", "set", "एक्स एल पैंट डायपर", "xl pant diaper", "ic_shop_056", None),
        ("Baby Diaper XXL Pant", "டபுள் எக்ஸ் எல் பேண்ட் டயப்பர்", "set", "डबल एक्स एल पैंट डायपर", "xxl pant diaper", "ic_shop_056", None),
        ("Baby Wet Wipes", "பேபி வெட் வைப்ஸ்", "set", "बेबी वेट वाइप्स", "baby wet wipes", "ic_shop_056", None),
        ("Baby Massage Oil", "குழந்தை மசாஜ் எண்ணெய்", "200ml", "बेबी मसाज ऑयल", "baby massage oil", "ic_shop_056", None),
        ("Baby Cereal Rice & Wheat", "குழந்தை சத்து உணவு", "300g", "बेबी अनाज आहार", "baby rice wheat cereal", "ic_shop_057", None),
        ("Top-Load Matic Powder", "டாப் லோட் வாஷிங் பவுடர்", "1kg", "टॉप लोड पाउडर", "top load matic washing powder", "ic_shop_062", None),
        ("Top-Load Matic Liquid", "டாப் லோட் வாஷிங் திரவம்", "1L", "टॉप लोड लिक्विड", "top load matic liquid", "ic_shop_062", None),
        ("Detergent Washing Bar", "துணி சோப்பு கட்டி", "pc", "कपड़े का साबुन", "thuni washing bar soap", "ic_shop_061", {"te": "బట్టల సబ్బు", "kn": "ಬಟ್ಟೆ ಸಾಬೂನು"}),
        ("Liquid Fabric Softener", "துணி வாசனை திரவம்", "500ml", "फैब्रिक सॉफ्टनर", "fabric conditioner softener", "ic_shop_061", None),
        ("Liquid Blue Whitener (Neelam)", "நீலம் திரவம்", "100ml", "कपड़े का नील", "neelam fabric whitener blue", "ic_shop_061", None),
        ("Dishwash Liquid Gel", "பாத்திரம் கழுவும் திரவம்", "500ml", "बर्तन धोने का लिक्विड", "dishwash gel liquid", "ic_shop_064", {"te": "గిన్నెల డిష్ వాష్"}),
        ("Steel Scrubber Pad", "ஸ்டீல் ஸ்க்ரப்பர்", "pc", "स्टील जूना", "steel scrubber pad", "ic_shop_064", None),
        ("Green Scrub Sponge", "பச்சை ஸ்க்ரப் ஸ்பாஞ்ச்", "pc", "स्क्रब पैड", "green scrub sponge", "ic_shop_064", None),
        ("Brass & Copper Cleaning Powder", "பித்தளை சுத்தம் பவுடர்", "200g", "पीतल सफाई पाउडर", "brass copper vessel cleaner", "ic_shop_064", None),
        ("Pine Floor Phenyl", "பைன் தரை பினாயில்", "1L", "पाइन फिनाइल", "pine floor phenyl cleaner", "ic_shop_065", {"te": "ఫ్లోర్ ఫినాయిల్"}),
        ("Citrus Floor Cleaner", "லெமன் தரை சுத்தம்", "1L", "लेमन फ्लोर क्लीनर", "lemon citrus floor cleaner", "ic_shop_065", None),
        ("Glass Surface Cleaner", "கண்ணாடி சுத்தம் ஸ்ப்ரே", "500ml", "ग्लास क्लीनर", "glass mirror cleaner", "ic_shop_065", None),
        ("Kitchen Stove Degreaser", "அடுப்பு சுத்தம் ஸ்ப்ரே", "500ml", "किचन क्लीनर", "kitchen stove degreaser", "ic_shop_065", None),
        ("Naphthalene Moth Balls", "அந்துருண்டை", "100g", "फिनाइल की गोली", "andhurundai naphthalene balls", "ic_shop_065", None),
        ("Room Air Freshener", "ரூம் பிரெஷ்னர்", "250ml", "रूम फ्रेशनर", "room air freshener", "ic_shop_065", None),
        ("Garbage Trash Bags", "குப்பைப் பை", "set", "कचरे की थैली", "garbage trash bags", "ic_shop_072", None),
        ("Aluminium Foil Roll", "அலுமினியம் பாயில்", "pc", "एल्युमिनियम फॉयल", "aluminium foil wrap", "ic_shop_072", None),
        ("Food Cling Wrap", "உணவு கிளிங் ராப்", "pc", "क्लिंग रैप", "food cling wrap", "ic_shop_072", None),
        ("Paper Plates Pack", "காகித தட்டு பேக்", "set", "पेपर प्लेट", "paper plates disposable", "ic_shop_072", None),
        ("Paper Cups Pack", "காகித கப் பேக்", "set", "पेपर कप", "paper cups disposable", "ic_shop_072", None),
        ("Cotton Floor Mop", "தரை மாப்", "pc", "पोछा", "cotton floor mop", "ic_shop_065", None),
        ("Coconut Leaf Broom", "தென்னை துடைப்பம்", "pc", "सींक झाड़ू", "thudaippam coconut broom", "ic_shop_065", {"te": "చీపురు", "kn": "ಪೊರಕೆ"}),
        ("Soft Grass Broom", "பூந்துடைப்பம்", "pc", "फूल झाड़ू", "soft grass broom", "ic_shop_065", None),
        ("Cloth Clips Set", "துணி கிளிப் செட்", "set", "कपड़े की क्लिप", "cloth clips set", "ic_shop_072", None),
        ("Cloth Carry Bag (Manjappai)", "மஞ்சப்பை துணிப் பை", "pc", "कपड़े का थैला", "manjappai cloth carry bag", "ic_shop_072", None),
        ("Agarbathi Incense Sticks", "ஊதுபத்தி", "pc", "अगरबत्ती", "agarbathi oodhubathi incense", "ic_shop_069", {"te": "అగరబత్తి", "kn": "ಅಗರಬತ್ತಿ", "ml": "ചന്ദനത്തിരി"}),
        ("Dhoop Cones", "தூபக் கூம்பு", "pc", "धूप कोन", "dhoop cones pooja", "ic_shop_069", None),
        ("Sambrani Cup Pack", "சாம்பிராணி கப்", "set", "लोबान कप", "sambrani dhoop cup", "ic_shop_070", {"te": "సాంబ్రాణి కప్పులు"}),
        ("Natural Loban Sambrani Resin", "பால் சாம்பிராணி", "100g", "असली लोबान", "paal sambrani resin", "ic_shop_070", None),
        ("Matchbox Bundle", "தீப்பெட்டி கட்டு", "set", "माचिस बंडल", "theepetti matchbox bundle", "ic_shop_069", {"te": "అగ్గిపెట్టెలు", "kn": "ಬೆಂಕಿಪೊಟ್ಟಣ"}),
        ("Cotton Lamp Wicks (Thiri)", "விளக்குத் திரி", "set", "दीये की बाती", "vilakku thiri cotton wick", "ic_shop_071", {"te": "వత్తులు"}),
        ("Vibhuti Sacred Ash", "திருநீறு", "100g", "विभूति", "vibhuti thiruneeru pooja", "ic_shop_072", {"te": "విభూతి", "kn": "ವಿಭೂತಿ"}),
        ("Kumkum Vermilion", "குங்குமம்", "50g", "कुमकुम", "kumkum pooja", "ic_shop_072", {"te": "కుంకుమ", "kn": "ಕುಂಕುಮ"}),
        ("Sandhanam Sandal Paste", "சந்தனம்", "50g", "चंदन पेस्ट", "sandhanam sandal pooja", "ic_shop_072", {"te": "గంధం"}),
        ("Javadhu Fragrance Powder", "ஜவ்வாது பவுடர்", "10g", "जवादु पाउडर", "javadhu pooja powder", "ic_shop_072", None),
        ("Pooja Rose Water (Panneer)", "பூஜை பன்னீர்", "200ml", "पूजा गुलाब जल", "pooja panneer rose water", "ic_shop_072", None),
        ("Clay Agal Vilakku Lamp", "மண் அகல் விளக்கு", "set", "मिट्टी का दीया", "clay agal vilakku lamp", "ic_shop_071", None),
        ("Betel Nut Pack (Paaku)", "பாக்கு", "100g", "सुपारी", "paaku supari betel nut", "ic_shop_072", {"te": "వక్కలు", "kn": "ಅಡಿಕೆ"}),
    ]),
    ("GROC_HOME", "ic_shop_057", 0, SAFE_INFANT, 0, 1, 1, [
        ("Infant Formula Stage 1 (0-6M)", "குழந்தை உணவு ஸ்டேஜ் 1", "400g", "शिशु दूध स्टेज 1", "infant formula stage 1 0-6 months", None, None),
        ("Infant Formula Stage 2 (6-12M)", "குழந்தை உணவு ஸ்டேஜ் 2", "400g", "शिशु दूध स्टेज 2", "infant formula stage 2 6-12 months", None, None),
        ("Infant Formula Stage 3 (12-18M)", "குழந்தை உணவு ஸ்டேஜ் 3", "400g", "शिशु दूध स्टेज 3", "infant formula stage 3 12-18 months", None, None),
        ("Infant Formula Stage 4 (18-24M)", "குழந்தை உணவு ஸ்டேஜ் 4", "400g", "शिशु दूध स्टेज 4", "infant formula stage 4 18-24 months", None, None),
    ]),
    ("GROC_HOME", "ic_shop_058", 0, SAFE_PRIVACY, 0, 0, 0, [
        ("Personal Care Pack Regular", "தனிப்பட்ட பராமரிப்பு ரெகுலர்", "set", "पर्सनल केयर रेगुलर", "sanitary pad regular", None, {"te": "పర్సనల్ కేర్ రెగ్యులర్"}),
        ("Personal Care Pack XL Cottony", "தனிப்பட்ட பராமரிப்பு எக்ஸ் எல்", "set", "पर्सनल केयर एक्स एल", "sanitary pad xl cottony", None, {"te": "పర్సనల్ కేర్ ఎక్స్ ఎల్"}),
        ("Personal Care Pack XXL Night", "தனிப்பட்ட பராமரிப்பு எக்ஸ் எக்ஸ் எல்", "set", "पर्सनल केयर डबल एक्स एल", "sanitary pad xxl night", None, None),
        ("Personal Care Panty Liners", "தனிப்பட்ட பராமரிப்பு லைனர்", "set", "पर्सनल केयर लाइनर", "panty liner discreet", None, None),
        ("Adult Care Diaper Medium", "பெரியவர் கேர் பேக் மீடியம்", "set", "बड़ों का केयर मीडियम", "adult diaper medium", "ic_shop_059", None),
        ("Adult Care Diaper Large", "பெரியவர் கேர் பேக் லார்ஜ்", "set", "बड़ों का केयर लार्ज", "adult diaper large", "ic_shop_059", None),
        ("Adult Care Diaper XL", "பெரியவர் கேர் பேக் எக்ஸ் எல்", "set", "बड़ों का केयर एक्स एल", "adult diaper xl", "ic_shop_059", None),
    ]),
    ("GROC_HOME", "ic_shop_063", 0, SAFE_FRONT_LOAD, 0, 0, 3, [
        ("Front-Load Matic Powder", "பிரண்ட் லோட் வாஷிங் பவுடர்", "1kg", "फ्रंट लोड पाउडर", "front load matic detergent powder", None, None),
        ("Front-Load Matic Liquid", "பிரண்ட் லோட் வாஷிங் திரவம்", "1L", "फ्रंट लोड लिक्विड", "front load matic liquid", None, None),
    ]),
    ("GROC_HOME", "ic_shop_066", 0, SAFE_HAZARD, 0, 0, 3, [
        ("Bathroom Acid Cleaner", "பாத்ரூம் ஆசிட்", "500ml", "बाथरूम एसिड", "bathroom toilet acid hazard", None, {"te": "బాత్రూమ్ యాసిడ్"}),
        ("Bleaching Powder", "பிளீச்சிங் பவுடர்", "500g", "ब्लीचिंग पाउडर", "bleaching powder hazard", None, {"te": "బ్లీచింగ్ పౌడర్"}),
        ("Drain Pipe Opener", "குழாய் அடைப்பு நீக்கி", "100g", "ड्रेन क्लीनर", "drain opener acid hazard", None, None),
        ("Mosquito Coil Pack", "கொசு வத்தி", "set", "मच्छर कॉइल", "mosquito coil repellent", "ic_shop_067", {"te": "దోమల కాయిల్"}),
        ("Mosquito Liquid Refill", "கொசு லிக்விட் ரீபில்", "pc", "मच्छर लिक्विड रिफिल", "mosquito vaporizer refill", "ic_shop_067", None),
        ("Cockroach Chalk & Spray", "கரப்பான் பூச்சி மருந்து", "pc", "कॉकरोच दवा", "cockroach spray chalk", "ic_shop_068", None),
        ("Ant Killer Powder", "எறும்பு மருந்து", "100g", "चींटी पाउडर", "ant erumbu killer powder", "ic_shop_068", None),
        ("Rat Bait Cake (Poison)", "எலி மருந்து", "pc", "चूहे की दवा", "rat bait poison eli marundhu", "ic_shop_068", {"te": "ఎలుకల మందు"}),
    ]),
    ("GROC_HOME", "ic_shop_071", 0, SAFE_POOJA, 0, 0, 1, [
        ("Deepam Lamp Oil (Non-Edible)", "விளக்கு தீப எண்ணெய்", "500ml", "पूजा दीये का तेल", "deepam vilakku lamp oil non edible", None, {"te": "పూజ దీపం నూనె"}),
        ("Panchadeepam Lamp Oil", "பஞ்சதீபம் விளக்கு எண்ணெய்", "500ml", "पंचदीपम दीया तेल", "panchadeepam lamp oil", None, None),
        ("Neem Lamp Oil (Non-Edible)", "வேப்பெண்ணெய் விளக்குக்கு", "500ml", "नीम का दीया तेल", "veppennai neem lamp oil", None, None),
        ("Iluppai Lamp Oil (Non-Edible)", "இலுப்பை எண்ணெய் விளக்குக்கு", "500ml", "महुआ दीया तेल", "iluppai mahua lamp oil", None, None),
        ("Castor Lamp Oil (Non-Edible)", "விளக்கெண்ணெய் தீபத்திற்கு", "500ml", "दीये का अरंडी तेल", "vilakkennai castor lamp oil", None, None),
        ("Pooja Camphor (Non-Edible)", "பூஜை சூடம் கற்பூரம்", "50g", "पूजा कपूर", "soodam pooja camphor", "ic_shop_070", {"te": "పూజ కర్పూరం"}),
        ("Pooja Turmeric Powder (Non-Edible)", "பூஜை மஞ்சள்", "100g", "पूजा हल्दी", "pooja manjal non edible", "ic_shop_072", {"te": "పూజ పసుపు"}),
    ]),
    ("DAIRY", "ic_shop_027", 1, 0, COLD_CHILLED, 1, 0, [
        ("Blue Pouch Toned Milk 3%", "நீல பாக்கெட் பால்", "500ml", "नीला पैकेट टोंड दूध", "blue milk toned paal", "ic_shop_027", {"te": "నీలం ప్యాకెట్ పాలు", "kn": "ನೀಲಿ ಪ್ಯಾಕೆಟ್ ಹಾಲು", "ml": "നീല പാക്കറ്റ് പാൽ"}),
        ("Green Pouch Standard Milk 4.5%", "பச்சை பாக்கெட் பால்", "500ml", "हरा पैकेट मीडियम दूध", "green milk standard paal", "ic_shop_028", {"te": "ఆకుపచ్చ ప్యాకెట్ పాలు", "kn": "ಹಸಿರು ಪ್ಯಾಕೆಟ್ ಹಾಲು", "ml": "പച്ച പാക്കറ്റ് പാൽ"}),
        ("Orange Pouch Full Cream Milk 6%", "ஆரஞ்சு கெட்டிப் பால்", "500ml", "ऑरेंज पैकेट फुल क्रीम दूध", "orange full cream milk", "ic_shop_029", {"te": "ఆరెంజ్ ఫుల్ క్రీమ్ పాలు", "kn": "ಕಿತ್ತಳೆ ಹಾಲು", "ml": "ഓറഞ്ച് കട്ടിപ്പാൽ"}),
        ("Pink Pouch Diet Milk 1.5%", "பிங்க் கொழுப்பு குறைந்த பால்", "500ml", "गुलाबी पैकेट कम फैट दूध", "pink diet double toned milk", "ic_shop_030", None),
        ("A2 Country Cow Milk", "நாட்டுப் பசும்பால்", "L", "देसी गाय का दूध", "a2 naatu pasumpaal", "ic_shop_031", None),
        ("UHT Tetra Pack Milk", "டெட்ரா பேக் பால்", "1L", "टेट्रा पैक दूध", "uht tetra pack milk", "ic_shop_027", None),
        ("Thick Set Curd Cup", "கெட்டித் தயிர் கப்", "400g", "गाढ़ा दही कप", "ketti thayir cup curd", "ic_shop_032", {"te": "గట్టి పెరుగు కప్పు"}),
        ("Spiced Buttermilk (Neer Mor)", "மசாலா மோர்", "200ml", "मसाला छाछ", "masala neer mor buttermilk", "ic_shop_032", {"te": "మసాలా మజ్జిగ"}),
        ("Sweet Lassi Bottle", "இனிப்பு லஸ்ஸி", "200ml", "मीठी लस्सी", "sweet lassi", "ic_shop_032", None),
        ("Chilled Rose Milk Bottle", "ரோஸ் மில்க் பாட்டில்", "200ml", "रोज़ मिल्क", "rose milk chilled", "ic_shop_030", None),
        ("Fresh Cooking Cream", "பிரெஷ் கிரீம்", "200ml", "फ्रेश क्रीम", "fresh cooking cream", "ic_shop_032", None),
        ("Unsalted White Butter", "உப்பு இல்லாத வெண்ணெய்", "200g", "सफेद मक्खन", "unsalted white butter", "ic_shop_034", None),
        ("Processed Cheese Cubes", "சீஸ் கியூப்", "200g", "चीज़ क्यूब्स", "cheese cubes", "ic_shop_034", None),
        ("Cheese Slices Pack", "சீஸ் ஸ்லைஸ்", "200g", "चीज़ स्लाइस", "cheese slices", "ic_shop_034", None),
        ("Mozzarella Pizza Cheese", "மொசரெல்லா சீஸ்", "200g", "मोज़ेरेला चीज़", "mozzarella pizza cheese", "ic_shop_034", None),
        ("Sweetened Condensed Milk", "கண்டென்ஸ்டு மில்க்", "400g", "कंडेंस्ड मिल्क", "condensed milk payasam", "ic_shop_032", None),
        ("Dairy Whitener Milk Powder", "பால் பவுடர்", "200g", "मिल्क पाउडर", "milk powder dairy whitener", "ic_shop_032", None),
        ("Fresh Idli Dosa Batter", "இட்லி தோசை மாவு", "1kg", "इडली डोसा का घोल", "idli dosa maavu batter", "ic_shop_035", {"te": "ఇడ్లీ దోస పిండి", "kn": "ಇಡ್ಲಿ ದೋಸೆ ಹಿಟ್ಟು", "ml": "ഇഡ്ഡലി ദോശ മാവ്"}),
        ("Adai Dosa Batter", "அடை தோசை மாவு", "500g", "अडाई डोसा घोल", "adai dosa batter", "ic_shop_035", None),
        ("Ragi Dosa Batter", "கேழ்வரகு தோசை மாவு", "500g", "रागी डोसा घोल", "ragi dosa batter", "ic_shop_035", None),
        ("Appam Batter", "ஆப்பம் மாவு", "500g", "अप्पम घोल", "appam batter", "ic_shop_035", None),
        ("Paniyaram Batter", "பணியாரம் மாவு", "500g", "पनियारम घोल", "paniyaram batter", "ic_shop_035", None),
        ("Ready Chapati Pack", "ரெடி சப்பாத்தி", "set", "रेडी चपाती", "ready chapati pack", "ic_shop_035", None),
        ("Ready Malabar Parotta Pack", "ரெடி பரோட்டா", "set", "रेडी परोटा", "ready malabar parotta pack", "ic_shop_035", None),
        ("Milk Peda Sweet", "பால் பேடா", "250g", "दूध पेड़ा", "milk peda sweet", "ic_shop_040", {"te": "పాల్ కోవా పేడా"}),
    ]),
    ("BAKERY", "ic_shop_036", 1, 0, 0, 1, 1, [
        ("Multigrain Bread", "மல்டிகிரைன் பிரெட்", "400g", "मल्टीग्रेन ब्रेड", "multigrain bread", None, None),
        ("Sandwich Bread", "சாண்ட்விச் பிரெட்", "400g", "सैंडविच ब्रेड", "sandwich jumbo bread", None, None),
        ("Sweet Coconut Bun", "தேங்காய் பன்", "pc", "नारियल बन", "thengai coconut bun", "ic_shop_037", None),
        ("Butter Cream Bun", "பட்டர் பன்", "pc", "बटर बन", "butter cream bun", "ic_shop_037", None),
        ("Pav Bread Pack", "பாவ் பிரெட்", "set", "पाव ब्रेड", "pav bhaji bread", "ic_shop_037", None),
        ("Burger Bun Pack", "பர்கர் பன்", "set", "बर्गर बन", "burger bun", "ic_shop_037", None),
        ("Pizza Base Pack", "பீட்சா பேஸ்", "set", "पिज़्ज़ा बेस", "pizza base", "ic_shop_037", None),
        ("Mushroom Puff", "காளான் பப்ஸ்", "pc", "मशरूम पफ", "mushroom kaalan puff", "ic_shop_038", None),
        ("Paneer Puff", "பனீர் பப்ஸ்", "pc", "पनीर पफ", "paneer puff", "ic_shop_038", None),
        ("Chicken Puff", "சிக்கன் பப்ஸ்", "pc", "चिकन पफ", "chicken puff", "ic_shop_038", None),
        ("Onion Samosa", "வெங்காய சமோசா", "pc", "प्याज समोसा", "vengaya onion samosa", "ic_shop_038", {"te": "ఉల్లిపాయ సమోసా"}),
        ("Potato Samosa", "உருளை சமோசா", "pc", "आलू समोसा", "aloo potato samosa", "ic_shop_038", {"te": "ఆలూ సమోసా"}),
        ("Veg Cutlet", "வெஜ் கட்லெட்", "pc", "वेज कटलेट", "veg cutlet bakery", "ic_shop_038", None),
        ("Eggless Vanilla Cake", "முட்டை இல்லாத வெண்ணிலா கேக்", "500g", "एगलेस वनीला केक", "eggless vanilla cake", "ic_shop_039", None),
        ("Chocolate Truffle Cake", "சாக்லேட் கேக்", "500g", "चॉकलेट केक", "chocolate truffle cake", "ic_shop_039", None),
        ("Black Forest Cake", "பிளாக் பாரஸ்ட் கேக்", "500g", "ब्लैक फॉरेस्ट केक", "black forest cake", "ic_shop_039", None),
        ("Honey Cake Slice", "ஹனி கேக்", "pc", "हनी केक", "honey jam cake", "ic_shop_039", None),
        ("Chocolate Brownie", "பிரவுனி கேக்", "pc", "ब्राउनी", "chocolate brownie", "ic_shop_039", None),
        ("Tirunelveli Wheat Halwa", "திருநெல்வேலி கோதுமை அல்வா", "250g", "गेहूं हलवा", "wheat halwa alva", "ic_shop_040", None),
        ("Karupatti Halwa", "கருப்பட்டி அல்வா", "250g", "करुपट्टी हलवा", "karupatti palm halwa alva", "ic_shop_040", None),
        ("Ghee Mysore Pak", "நெய் மைசூர் பாக்", "250g", "घी मैसूर पाक", "ghee mysore pak", "ic_shop_040", {"te": "నెయ్యి మైసూర్ పాక్", "kn": "ತುಪ್ಪದ ಮೈಸೂರು ಪಾಕ್"}),
        ("Boondi Laddu", "லட்டு", "250g", "बूंदी लड्डू", "boondi laddu sweet", "ic_shop_040", {"te": "బూందీ లడ్డూ", "kn": "ಬೂಂದಿ ಲಾಡು"}),
        ("Jangiri Sweet", "ஜாங்கிரி", "250g", "इमरती जांगिरी", "jangiri imarti sweet", "ic_shop_040", {"te": "జాంగ్రీ"}),
        ("Gulab Jamun Tin", "குலாப் ஜாமுன்", "500g", "गुलाब जामुन", "gulab jamun sweet", "ic_shop_040", {"te": "గులాబ్ జామూన్"}),
        ("Rasgulla Tin", "ரசகுல்லா", "500g", "रसगुल्ला", "rasgulla sweet", "ic_shop_040", None),
        ("Badusha Sweet", "பாதுஷா", "250g", "बालूशाही", "badusha balushahi sweet", "ic_shop_040", None),
        ("Kaju Katli Sweet", "காஜு கத்லி", "250g", "काजू कतली", "kaju katli cashew sweet", "ic_shop_040", None),
        ("Soan Papdi Box", "சோன் பப்டி", "250g", "सोन पापड़ी", "soan papdi sweet", "ic_shop_040", None),
        ("Sugar-Free Diabetic Sweet", "சர்க்கரை இல்லாத இனிப்பு", "250g", "शुगर फ्री मिठाई", "sugar free diabetic sweet", "ic_shop_040", None),
        ("Malai Kulfi Stick", "குல்பி ஐஸ்", "pc", "मलाई कुल्फी", "kulfi malai ice cream", "ic_shop_041", None),
        ("Vanilla Cup Ice Cream", "வெண்ணிலா ஐஸ் கிரீம்", "pc", "वनीला आइसक्रीम", "vanilla cup ice cream", "ic_shop_041", None),
        ("Chocolate Cone Ice Cream", "சாக்லேட் கோன் ஐஸ்", "pc", "चॉकलेट कोन आइसक्रीम", "chocolate cone ice cream", "ic_shop_041", None),
        ("Family Tub Ice Cream", "பேமிலி பேக் ஐஸ் கிரீம்", "1L", "फैमिली आइसक्रीम", "family tub ice cream", "ic_shop_041", None),
    ]),
    ("MEAT", "ic_shop_073", 1, 0, COLD_CHILLED, DIET_NONVEG, 0, [
        ("Broiler Skinless Curry Cut", "தோல் இல்லாத பிராய்லர் கோழி", "kg", "बिना चमड़ी चिकन", "broiler skinless curry cut", None, {"te": "స్కిన్ లెస్ చికెన్"}),
        ("Broiler With-Skin Curry Cut", "தோலுடன் பிராய்லர் கோழி", "kg", "चमड़ी सहित चिकन", "broiler with skin curry cut", None, None),
        ("Chicken Lollipop", "சிக்கன் லாலிபாப்", "kg", "चिकन लॉलीपॉप", "chicken lollipop", None, None),
        ("Chicken Wings & Drumstick", "சிக்கன் லெக் பீஸ்", "kg", "चिकन लेग पीस", "chicken wings drumstick leg piece", None, None),
        ("Chicken Mince (Keema)", "சிக்கன் கீமா", "kg", "चिकन कीमा", "chicken keema mince", None, None),
        ("Live Broiler Chicken", "உயிர் பிராய்லர் கோழி", "kg", "ज़िंदा ब्रॉयलर मुर्गा", "live broiler chicken", None, None),
        ("Live Country Chicken", "உயிர் நாட்டுக் கோழி", "kg", "ज़िंदा देसी मुर्गा", "live naatu kozhi", "ic_shop_074", None),
        ("Kadaknath Black Chicken", "கருங்கோழி", "kg", "कड़कनाथ मुर्गा", "karungozhi kadaknath", "ic_shop_074", None),
        ("Quail Meat (Kaadai)", "காடை இறைச்சி", "pc", "बटेर मांस", "kaadai quail meat", "ic_shop_074", None),
        ("Duck Meat (Vaathu)", "வாத்து இறைச்சி", "kg", "बत्तख मांस", "vaathu duck meat", "ic_shop_074", None),
        ("Mutton Biryani Cut", "மட்டன் பிரியாணி வெட்டு", "kg", "मटन बिरयानी कट", "mutton biryani cut", "ic_shop_075", None),
        ("Mutton Boneless", "எலும்பு இல்லாத மட்டன்", "kg", "बोनलेस मटन", "mutton boneless", "ic_shop_075", None),
        ("Mutton Paya (Trotters)", "ஆட்டுக்கால் பாயா", "set", "बकरे के पाये", "aattukal paya trotters", "ic_shop_075", None),
        ("Mutton Head & Boti", "ஆட்டுத் தலை & போட்டி", "kg", "सिर और बोटी", "aattu thalai boti", "ic_shop_075", None),
        ("Mutton Brain (Moolai)", "ஆட்டு மூளை", "pc", "बकरे का भेजा", "aattu moolai brain", "ic_shop_075", None),
        ("Mutton Spleen (Suvarotti)", "சுவரொட்டி", "pc", "तिल्ली", "suvarotti mutton spleen", "ic_shop_075", None),
    ]),
    ("FISH", "ic_shop_076", 1, 0, COLD_CHILLED, DIET_NONVEG, 0, [
        ("Vanjaram Fry Slices", "வஞ்சிரம் வறுவல் துண்டு", "kg", "सुरमई फ्राई स्लाइस", "vanjaram fry slice", None, None),
        ("White Pomfret (Vavval)", "வெள்ளை வவ்வால் மீன்", "kg", "सफेद पापलेट", "vavval white pomfret", None, {"te": "తెల్ల చందువ చేప"}),
        ("Black Pomfret", "கருப்பு வவ்வால் மீன்", "kg", "काला पापलेट", "karuppu vavval black pomfret", None, None),
        ("Emperor Fish (Vilameen)", "விளமீன்", "kg", "विलामीन मछली", "vilameen emperor fish", None, None),
        ("Barracuda (Sheela)", "சீலா மீன்", "kg", "शीला मछली", "sheela barracuda", None, None),
        ("Lady Fish (Kilangan)", "கிழங்கான் மீன்", "kg", "किलंगान मछली", "kilangan lady fish", None, None),
        ("Fresh Anchovy (Nethili)", "பச்சை நெத்திலி மீன்", "kg", "ताज़ी नेथिली मछली", "nethili anchovy fresh", None, {"te": "నెత్తళ్ళు చేప"}),
        ("Red Mullet (Navarai)", "நவரை மீன்", "kg", "नवरई मछली", "navarai red mullet", None, None),
        ("Tuna Fish (Soorai)", "சூரை மீன்", "kg", "टूना मछली", "soorai tuna fish", None, None),
        ("Shark Meat (Sura)", "சுறா மீன்", "kg", "शार्क मछली", "sura puttu shark fish", None, None),
        ("Fresh Squid (Kanava)", "கணவாய் மீன்", "kg", "स्क्विड मछली", "kanava squid calamari", "ic_shop_079", None),
        ("Mettur Kendai Carp Fish", "மேட்டூர் கெண்டை மீன்", "kg", "केंडई मछली", "mettur kendai carp fish", "ic_shop_077", None),
        ("Jilebi Tilapia Fish", "ஜிலேபி மீன்", "kg", "तिलापिया मछली", "jilebi tilapia dam fish", "ic_shop_077", None),
        ("Viral Murrel Fish", "விரால் மீன்", "kg", "मुरेल मछली", "viral murrel fish", "ic_shop_077", {"te": "కొరమీను చేప"}),
        ("Keluthi Catfish", "கெளுத்தி மீன்", "kg", "कैटफ़िश", "keluthi catfish", "ic_shop_077", None),
        ("Cleaned Deveined Prawns", "சுத்தம் செய்த இறால்", "kg", "साफ झींगा", "cleaned peeled prawns", "ic_shop_079", {"te": "శుభ్రం చేసిన రొయ్యలు"}),
        ("Tiger Prawns Large", "பெரிய இறால்", "kg", "बड़ा झींगा", "tiger jumbo prawns", "ic_shop_079", None),
        ("Mud Crab (Kazhi Nandu)", "கழி நண்டு", "kg", "मड केकड़ा", "kazhi mud crab", "ic_shop_079", None),
        ("Nethili Karuvadu Dry Fish", "நெத்திலி கருவாடு", "kg", "सूखी नेथिली मछली", "nethili karuvadu dry fish", "ic_shop_078", {"te": "ఎండు నెత్తళ్ళు"}),
        ("Vaalai Karuvadu Dry Fish", "வாளை கருவாடு", "kg", "सूखी फीता मछली", "vaalai karuvadu dry fish", "ic_shop_078", None),
        ("Kilangan Karuvadu Dry Fish", "கிழங்கான் கருவாடு", "kg", "सूखी किलंगान", "kilangan karuvadu", "ic_shop_078", None),
        ("Paal Sura Karuvadu", "பால் சுறா கருவாடு", "kg", "सूखी शार्क मछली", "paal sura karuvadu", "ic_shop_078", None),
        ("Kooni Dry Shrimp", "கூனி இறால் கருவாடு", "kg", "सूखा छोटा झींगा", "kooni dry shrimp", "ic_shop_078", None),
        ("Seela Karuvadu Dry Fish", "சீலா கருவாடு", "kg", "सूखी शीला मछली", "seela karuvadu", "ic_shop_078", None),
    ]),
    ("EGG", "ic_shop_080", 1, 0, 0, DIET_EGG, 0, [
        ("White Egg Tray (30)", "முட்டை தட்டு 30", "tray", "अंडे की ट्रे 30", "egg tray 30", None, {"te": "గుడ్ల ట్రే 30", "kn": "ಮೊಟ್ಟೆ ಟ್ರೇ 30"}),
        ("Brown Farm Egg", "பிரவுன் முட்டை", "pc", "ब्राउन अंडा", "brown farm egg", None, None),
        ("Duck Egg", "வாத்து முட்டை", "pc", "बत्तख का अंडा", "vaathu muttai duck egg", None, {"te": "బాతు గుడ్డు"}),
    ]),
    ("HOTEL_TIFFIN", "ic_shop_081", 1, 0, COLD_HOT, 1, 1, [
        ("Ghee Podi Idli", "நெய் பொடி இட்லி", "set", "घी पोडी इडली", "ghee podi idli", None, {"te": "నెయ్యి పొడి ఇడ్లీ"}),
        ("Mini Sambar Idli", "மினி சாம்பார் இட்லி", "set", "मिनी सांभर इडली", "mini sambar idli", None, None),
        ("Masala Paruppu Vada", "மசாலா வடை", "pc", "मसाला वड़ा", "masala paruppu vada", None, {"te": "మసాలా వడ"}),
        ("Rava Kichadi", "ரவை கிச்சடி", "pc", "रवा खिचड़ी", "rava kichadi", None, None),
        ("Ghee Roast Dosa", "நெய் ரோஸ்ட்", "pc", "घी रोस्ट डोसा", "ghee nei roast dosa", "ic_shop_082", {"te": "నెయ్యి రోస్ట్ దోస"}),
        ("Rava Dosa", "ரவை தோசை", "pc", "रवा डोसा", "rava dosa", "ic_shop_082", {"te": "రవ్వ దోస"}),
        ("Podi Dosa", "பொடி தோசை", "pc", "पोडी डोसा", "podi dosa", "ic_shop_082", None),
        ("Kal Dosa (2 Pc)", "கல் தோசை", "set", "कल डोसा", "kal dosa soft", "ic_shop_082", None),
        ("Madurai Kari Dosa", "கறி தோசை", "pc", "मटन करी डोसा", "kari dosa mutton", "ic_shop_082", None),
        ("Ragi Dosa", "கேழ்வரகு தோசை", "pc", "रागी डोसा", "ragi dosa", "ic_shop_082", None),
        ("Adai Avial Set", "அடை அவியல்", "set", "अडाई अवियल", "adai avial", "ic_shop_082", None),
        ("Kuzhi Paniyaram", "குழி பணியாரம்", "set", "पनियारम", "kuzhi paniyaram", "ic_shop_081", {"te": "గుంత పొంగనాలు"}),
        ("Idiyappam Coconut Milk", "இடியாப்பம்", "set", "इडियाप्पम", "idiyappam", "ic_shop_081", None),
        ("Appam Stew", "ஆப்பம்", "set", "अप्पम", "appam", "ic_shop_081", None),
        ("Puttu Kadala Curry", "புட்டு கடலைக்கறி", "set", "पुट्टु", "puttu kadala", "ic_shop_081", None),
        ("Bun Parotta", "பன் பரோட்டா", "pc", "बन परोटा", "bun parotta", "ic_shop_082", None),
        ("Veechu Parotta", "வீச்சு பரோட்டா", "pc", "वीचु परोटा", "veechu egg parotta", "ic_shop_082", None),
        ("Chicken Kothu Parotta", "சிக்கன் கொத்து பரோட்டா", "pc", "चिकन कोत्तु परोटा", "chicken kothu parotta", "ic_shop_082", None),
        ("Chilly Parotta", "சில்லி பரோட்டா", "pc", "चिली परोटा", "chilly parotta", "ic_shop_082", None),
        ("Half-Boil Egg", "ஹாப் பாயில் முட்டை", "pc", "हाफ बॉयल अंडा", "half boil egg", "ic_shop_080", None),
        ("Egg Kalakki", "முட்டை கலக்கி", "pc", "अंडा कलक्की", "egg kalakki", "ic_shop_080", None),
        ("Onion Omelette", "வெங்காய ஆம்லெட்", "pc", "प्याज ऑमलेट", "onion omelette", "ic_shop_080", {"te": "ఉల్లిపాయ ఆమ్లెట్"}),
        ("Extra Salna Cup", "எக்ஸ்ட்ரா சால்னா", "pc", "एक्स्ट्रा सालना", "extra salna gravy", "ic_shop_084", None),
        ("Salem Thattuvadai Set", "சேலம் தட்டுவடை செட்", "set", "सेलम थट्टू वड़ा सेट", "salem mecheri thattuvadai set", "ic_shop_082", None),
        ("Salem Norukkal Set", "சேலம் நொறுக்கல்", "set", "सेलम नोरुक्कल", "salem norukkal snack", "ic_shop_082", None),
        ("Hot Bajji Plate", "பஜ்ஜி பிளேட்", "set", "पकौड़ा प्लेट", "vazhakkai onion bajji", "ic_shop_081", None),
        ("Mini Tiffin Combo", "மினி டிபன்", "set", "मिनी टिफिन", "mini tiffin combo", "ic_shop_081", None),
    ]),
    ("HOTEL_MEAL", "ic_shop_083", 1, 0, COLD_HOT, DIET_NONVEG, 1, [
        ("Mutton Biryani", "மட்டன் பிரியாணி", "pc", "मटन बिरयानी", "mutton biryani", None, {"te": "మటన్ బిర్యానీ", "kn": "ಮಟನ್ ಬಿರಿಯಾನಿ"}),
        ("Egg Biryani", "முட்டை பிரியாணி", "pc", "अंडा बिरयानी", "egg muttai biryani", None, {"te": "ఎగ్ బిర్యానీ"}),
        ("Veg Biryani", "வெஜ் பிரியாணி", "pc", "वेज बिरयानी", "veg biryani", None, {"te": "వెజ్ బిర్యానీ"}),
        ("Plain Kuska Biryani", "குஸ்கா", "pc", "कुस्का राइस", "kuska plain biryani", None, None),
        ("Family Bucket Biryani", "பக்கெட் பிரியாணி", "set", "बकेट बिरयानी", "bucket family biryani", None, None),
        ("Chicken Fried Rice", "சிக்கன் பிரைட் ரைஸ்", "pc", "चिकन फ्राइड राइस", "chicken fried rice", None, {"te": "చికెన్ ఫ్రైడ్ రైస్"}),
        ("Chicken 65 Plate", "சிக்கன் 65", "pc", "चिकन 65", "chicken 65 fry", None, {"te": "చికెన్ 65"}),
        ("Pepper Chicken Roast", "மிளகு சிக்கன்", "pc", "पेपर चिकन", "pepper milagu chicken", None, None),
        ("Mutton Chukka Fry", "மட்டன் சுக்கா", "pc", "मटन चुक्का", "mutton chukka fry", None, None),
        ("Tawa Fish Fry Slice", "மீன் வறுவல்", "pc", "फिश फ्राई", "meen varuval fish fry", None, {"te": "చేప వేపుడు"}),
        ("Meals Parcel Box", "சாப்பாடு பார்சல்", "pc", "थाली पार्सल", "meals parcel lunch", "ic_shop_084", None),
    ]),
    ("HOTEL_DRINK", "ic_shop_042", 1, 0, COLD_HOT, 1, 1, [
        ("Strong Ginger Tea", "இஞ்சி டீ", "pc", "कड़क अदरक चाय", "inji ginger tea", None, {"te": "అల్లం టీ", "kn": "ಶುಂಠಿ ಚಹಾ"}),
        ("Masala Tea Cup", "மசாலா டீ", "pc", "मसाला चाय", "masala tea cup", None, None),
        ("Lemon Tea Cup", "லெமன் டீ", "pc", "लेमन टी", "lemon tea cup", None, None),
        ("Degree Filter Coffee", "டிகிரி பில்டர் காபி", "pc", "डिग्री फिल्टर कॉफी", "degree filter coffee", "ic_shop_043", None),
        ("Sukku Malli Coffee Cup", "சுக்கு காபி", "pc", "सोंठ कॉफी", "sukku coffee cup", "ic_shop_043", None),
        ("Watermelon Fresh Juice", "தர்பூசணி ஜூஸ்", "pc", "तरबूज जूस", "watermelon juice", "ic_shop_045", None),
        ("Muskmelon Fresh Juice", "கிர்ணி ஜூஸ்", "pc", "खरबूजा जूस", "kirni muskmelon juice", "ic_shop_045", None),
        ("Pomegranate Fresh Juice", "மாதுளை ஜூஸ்", "pc", "अनार जूस", "madhulai pomegranate juice", "ic_shop_045", None),
        ("Sweet Lime Mosambi Juice", "சாத்துக்குடி ஜூஸ்", "pc", "मौसंबी जूस", "sathukudi mosambi juice", "ic_shop_045", None),
        ("Madurai Jigarthanda", "ஜிகர்தண்டா", "pc", "जिगरठंडा", "madurai jigarthanda", "ic_shop_041", None),
    ]),
    ("FRUIT", "ic_prod_125", 1, 0, 0, 1, 0, [
        ("Poovan Banana", "பூவன் வாழைப்பழம்", "kg", "पूवन केला", "poovan banana", None, {"te": "పూవన్ అరటిపండు"}),
        ("Rasthali Banana", "ரஸ்தாளி வாழைப்பழம்", "kg", "रस्थाली केला", "rasthali banana", None, None),
        ("Karpooravalli Banana", "கற்பூரவல்லி வாழைப்பழம்", "kg", "कपूरवल्ली केला", "karpooravalli banana", None, None),
        ("Nendran Banana", "நேந்திரன் வாழைப்பழம்", "kg", "नेंद्रन केला", "nendran banana", None, {"ml": "നേന്ത്രപ്പഴം"}),
        ("Red Sevvazhai Banana", "செவ்வாழைப்பழம்", "kg", "लाल केला", "sevvazhai red banana", None, {"te": "ఎర్ర అరటిపండు"}),
        ("Yelakki Small Banana", "ஏலக்கி வாழைப்பழம்", "kg", "इलायची केला", "yelakki banana", None, {"kn": "ಏಲಕ್ಕಿ ಬಾಳೆಹಣ್ಣು"}),
        ("Hill Malai Banana", "மலை வாழைப்பழம்", "kg", "पहाड़ी केला", "malai vazhaipazham", None, None),
        ("Salem Imam Pasand Mango", "சேலம் இமாம் பசந்த் மாம்பழம்", "kg", "सेलम इमाम पसंद आम", "salem imam pasand mango", "ic_prod_129", None),
        ("Salem Malgova Mango", "சேலம் மல்கோவா மாம்பழம்", "kg", "मलगोवा आम", "malgova mango", "ic_prod_129", None),
        ("Banganapalli Mango", "பங்கனப்பள்ளி மாம்பழம்", "kg", "बैंगनपल्ली आम", "banganapalli mango", "ic_prod_129", {"te": "బంగినపల్లి మామిడి"}),
        ("Tender Palm Fruit (Nungu)", "நுங்கு", "set", "ताड़गोला", "nungu ice apple palm fruit", "ic_prod_148", {"te": "తాటి ముంజలు"}),
        ("Fresh Jasmine Garland (Mallipoo)", "மல்லிப்பூ", "bn", "मोगरा फूल", "mallipoo jasmine flower", "ic_prod_158", {"te": "మల్లెపూలు", "kn": "ಮಲ್ಲಿಗೆ ಹೂವು"}),
        ("Mullai Flower Garland", "முல்லைப் பூ", "bn", "जूही फूल", "mullai flower", "ic_prod_158", None),
        ("Kanakambaram Flower", "கனகாம்பரம் பூ", "bn", "अबोली फूल", "kanakambaram flower", "ic_prod_158", {"te": "కనకాంబరాలు"}),
        ("Marigold Garland (Samanthi)", "சாமந்திப் பூ", "bn", "गेंदा फूल", "samanthi marigold flower", "ic_prod_158", {"te": "బంతిపూలు"}),
        ("Red Rose Garland", "ரோஜாப் பூ", "bn", "गुलाब फूल", "roja rose flower", "ic_prod_158", {"te": "గులాబీ పూలు"}),
        ("Sacred Lotus Flower", "தாமரைப் பூ", "pc", "कमल फूल", "thamarai lotus flower", "ic_prod_158", {"te": "తామరపువ్వు"}),
        ("Tulasi Garland", "துளசி மாலை", "bn", "तुलसी माला", "tulasi garland pooja", "ic_prod_158", None),
        ("Betel Leaves Bundle (Vetrilai)", "வெற்றிலை கட்டு", "bn", "पान का पत्ता", "vetrilai betel leaves", "ic_prod_026", {"te": "తమలపాకులు"}),
        ("Fresh Banana Leaf (Vazhai Ilai)", "வாழை இலை", "pc", "केले का पत्ता", "vazhai ilai banana leaf", "ic_prod_026", {"te": "అరటి ఆకు", "kn": "ಬಾಳೆ ಎಲೆ", "ml": "വാഴയില"}),
    ]),
    ("VEG", "ic_prod_001", 1, 0, 0, 1, 0, [
        ("Sprouted Moong Pack", "முளைகட்டிய பாசிப்பயறு", "250g", "अंकुरित मूंग", "sprouted moong pack", "ic_prod_046", {"te": "మొలకెత్తిన పెసలు"}),
        ("Sprouted Chana Pack", "முளைகட்டிய கொண்டைக்கடலை", "250g", "अंकुरित चना", "sprouted chana pack", "ic_prod_046", None),
        ("Peeled Small Onion Pack", "உரித்த சின்ன வெங்காயம்", "250g", "छिला छोटा प्याज़", "peeled shallots small onion", "ic_prod_003", None),
        ("Peeled Garlic Pack", "உரித்த பூண்டு", "200g", "छिला लहसुन", "peeled garlic poondu", "ic_prod_010", None),
        ("Fresh Grated Coconut Pack", "தேங்காய் துருவல்", "200g", "कसा नारियल", "grated coconut fresh", "ic_prod_148", {"te": "కొబ్బరి తురుము"}),
        ("Cut Sambar Veg Mix", "வெட்டிய சாம்பார் காய்கறி", "500g", "कटी सांभर सब्जी", "cut sambar veg pack", "ic_prod_001", None),
        ("Cut Avial Veg Mix", "வெட்டிய அவியல் காய்கறி", "500g", "कटी अवियल सब्जी", "cut avial veg pack", "ic_prod_001", None),
        ("Fresh Sweet Corn Kernels", "உதிர்த்த இனிப்பு சோளம்", "250g", "स्वीट कॉर्न दाने", "sweet corn kernels", "ic_prod_052", None),
        ("Red Bell Pepper", "சிவப்பு குடைமிளகாய்", "kg", "लाल शिमला मिर्च", "red capsicum bell pepper", "ic_prod_014", None),
        ("Yellow Bell Pepper", "மஞ்சள் குடைமிளகாய்", "kg", "पीली शिमला मिर्च", "yellow capsicum bell pepper", "ic_prod_014", None),
        ("Cherry Tomato Pack", "செர்ரி தக்காளி", "250g", "चेरी टमाटर", "cherry tomato", "ic_prod_001", None),
        ("Green Zucchini", "சுக்கினி", "kg", "जुकिनी", "zucchini green", "ic_prod_018", None),
        ("Fresh Lotus Stem", "தாமரைத் தண்டு", "250g", "कमल ककड़ी", "thamarai thandu lotus stem", "ic_prod_064", None),
        ("Fresh Green Tamarind", "பச்சைப் புளி", "kg", "कच्ची इमली", "pachai puli fresh green tamarind", "ic_prod_047", None),
        ("Arugampul Bermuda Grass", "அருகம்புல்", "bn", "दूर्वा घास", "arugampul grass pooja", "ic_prod_026", None),
    ]),
]

# Brahmi offset transliterator (Devanagari -> Telugu/Kannada/Malayalam/Bengali/Gujarati/Gurmukhi/Odia)
# Used ONLY when a product lacks an explicit curated regional string so NO Indian script ever dumps raw English!
TARGET_SCRIPT_BASE = {
    "teIN": 0x0C00, "knIN": 0x0C80, "mlIN": 0x0D00, "bnIN": 0x0980,
    "guIN": 0x0A80, "paIN": 0x0A00, "orIN": 0x0B00, "asIN": 0x0980, "mniI": 0x0980,
}

# Common Hindi retail nouns -> authentic regional equivalents before script-bridging remaining words
HI_WORD_MAP = {
    "teIN": {
        "चावल": "బియ్యం", "दाल": "పప్పు", "आटा": "పిండి", "पाउडर": "పొడి", "मसाला": "మసाला",
        "तेल": "నూనె", "दूध": "పాలు", "दही": "పెరుగు", "घी": "నెయ్యి", "अचार": "ఊరగాయ",
        "चाय": "టీ", "कॉफी": "కాఫీ", "बिस्किट": "బిస్కెట్", "साबुन": "సబ్బు", "मछली": "చేప",
        "चिकन": "చికెన్", "मटन": "మటన్", "अंडा": "గుడ్డు", "ब्रेड": "బ్రెడ్", "केक": "కేక్",
        "केला": "అరటిపండు", "आम": "మామిడి", "फूल": "పూలు", "नमक": "ఉప్పు", "चीनी": "చక్కెర",
        "गुड़": "బెల్లం", "मिर्च": "మిర్చి", "हल्दी": "పసుపు", "पानी": "నీళ్లు", "नारियल": "కొబ్బరి",
        "इमली": "చింతపండు", "पनीर": "పనీర్", "मक्खन": "వెన్న", "जूस": "జ్యూస్", "बिरयानी": "బిర్యానీ",
        "डोसा": "దోస", "इडली": "ఇడ్లీ", "परोटा": "పరోటా", "पूजा": "పూజ", "पैक": "ప్యాక్",
    },
    "knIN": {
        "चावल": "ಅಕ್ಕಿ", "दाल": "ಬೇಳೆ", "आटा": "ಹಿಟ್ಟು", "पाउडर": "ಪುಡಿ", "मसाला": "ಮಸಾಲಾ",
        "तेल": "ಎಣ್ಣೆ", "दूध": "ಹಾಲು", "दही": "ಮೊಸರು", "घी": "ತುಪ್ಪ", "अचार": "ಉಪ್ಪಿನಕಾಯಿ",
        "चाय": "ಚಹಾ", "कॉफी": "ಕಾಫಿ", "बिस्किट": "ಬಿಸ್ಕೆಟ್", "साबुन": "ಸಾಬೂನು", "मछली": "ಮೀನು",
        "चिकन": "ಚಿಕನ್", "मटन": "ಮಟನ್", "अंडा": "ಮೊಟ್ಟೆ", "ब्रेड": "ಬ್ರೆಡ್", "केक": "ಕೇಕ್",
        "केला": "ಬಾಳೆಹಣ್ಣು", "आम": "ಮಾವಿನಹಣ್ಣು", "फूल": "ಹೂವು", "नमक": "ಉಪ್ಪು", "चीनी": "ಸಕ್ಕರೆ",
        "गुड़": "ಬೆಲ್ಲ", "मिर्च": "ಮೆಣಸು", "हल्दी": "ಅರಿಶಿನ", "पानी": "ನೀರು", "नारियल": "ತೆಂಗಿನಕಾಯಿ",
        "इमली": "ಹುಣಸೆಹಣ್ಣು", "पनीर": "ಪನೀರ್", "मक्खन": "ಬೆಣ್ಣೆ", "जूस": "ಜ್ಯೂಸ್", "बिरयानी": "ಬಿರಿಯಾನಿ",
        "डोसा": "ದೋಸೆ", "इडली": "ಇಡ್ಲಿ", "परोटा": "ಪರೋಟ", "पूजा": "ಪೂಜೆ", "पैक": "ಪ್ಯಾಕ್",
    },
    "mlIN": {
        "चावल": "അരി", "दाल": "പരിപ്പ്", "आटा": "പൊടി", "पाउडर": "പൊടി", "मसाला": "മസാല",
        "तेल": "എണ്ണ", "दूध": "പാൽ", "दही": "തൈര്", "घी": "നെയ്യ്", "अचार": "അച്ചാർ",
        "चाय": "ചായ", "कॉफी": "കാപ്പി", "बिस्किट": "ബിസ്കറ്റ്", "साबुन": "സോപ്പ്", "मछली": "മീൻ",
        "चिकन": "ചിക്കൻ", "मटन": "മട്ടൺ", "अंडा": "മുട്ട", "ब्रेड": "ബ്രെഡ്", "केक": "കേക്ക്",
        "केला": "വാഴപ്പഴം", "आम": "മാമ്പഴം", "फूल": "പൂവ്", "नमक": "ഉപ്പ്", "चीनी": "പഞ്ചസാര",
        "गुड़": "ശർക്കര", "मिर्च": "മുളക്", "हल्दी": "മഞ്ഞൾ", "पानी": "വെള്ളം", "नारियल": "തേങ്ങ",
        "इमली": "പുളി", "पनीर": "പനീർ", "मक्खन": "വെണ്ണ", "जूस": "ജ്യൂസ്", "बिरयानी": "ബിരിയാണി",
        "डोसा": "ദോശ", "इडली": "ഇഡ്ഡലി", "परोटा": "പൊറോട്ട", "पूजा": "പൂജ", "पैक": "പാക്ക്",
    },
    "bnIN": {
        "चावल": "চাল", "दाल": "ডাল", "आटा": "আটা", "पाउडर": "গুঁড়ো", "मसाला": "মশলা",
        "तेल": "তেল", "दूध": "দুধ", "दही": "দই", "घी": "ঘি", "अचार": "আচার",
        "चाय": "চা", "कॉफी": "কফি", "बिस्किट": "বিস্কুট", "साबुन": "সাবান", "मछली": "মাছ",
        "चिकन": "মুরগি", "मटन": "খাসি", "अंडा": "ডিম", "ब्रेड": "পাউরুটি", "केक": "কেক",
        "केला": "কলা", "आम": "আম", "फूल": "ফুল", "नमक": "নুন", "चीनी": "চিনি",
        "गुड़": "গুড়", "मिर्च": "লঙ্কা", "हल्दी": "হলুদ", "पानी": "জল", "नारियल": "নারকেল",
    },
    "guIN": {
        "चावल": "ચોખા", "दाल": "દાળ", "आटा": "લોટ", "पाउडर": "પાવડર", "मसाला": "મસાલો",
        "तेल": "તેલ", "दूध": "દૂધ", "दही": "દહીં", "घी": "ઘી", "अचार": "અથાણું",
        "चाय": "ચા", "कॉफी": "કોફી", "बिस्किट": "બિસ્કિટ", "साबुन": "સાબુ", "मछली": "માછલી",
        "चिकन": "ચિકન", "मटन": "મટન", "अंडा": "ઈંડું", "ब्रेड": "બ્રેડ", "केक": "કેક",
        "केला": "કેળા", "आम": "કેરી", "फूल": "ફૂલ", "नमक": "મીઠું", "चीनी": "ખાંડ",
        "गुड़": "ગોળ", "मिर्च": "મરચું", "हल्दी": "હળદર", "पानी": "પાણી", "नारियल": "નાળિયેર",
    },
    "mrIN": {
        "चावल": "तांदूळ", "दाल": "डाळ", "आटा": "पीठ", "पाउडर": "पावडर", "मसाला": "मसाला",
        "तेल": "तेल", "दूध": "दूध", "दही": "दही", "घी": "तूप", "अचार": "लोणचे",
        "चाय": "चहा", "कॉफी": "कॉफी", "बिस्किट": "बिस्किट", "साबुन": "साबण", "मछली": "मासा",
        "चिकन": "चिकन", "मटन": "मटण", "अंडा": "अंडे", "ब्रेड": "ब्रेड", "केक": "केक",
        "केला": "केळी", "आम": "आंबा", "फूल": "फूल", "नमक": "मीठ", "चीनी": "साखर",
        "गुड़": "गूळ", "मिर्च": "मिरची", "हल्दी": "हळद", "पानी": "पाणी", "नारियल": "नारळ",
    },
}


def deva_to_brahmi(text, target_iso):
    base = TARGET_SCRIPT_BASE.get(target_iso)
    wmap = HI_WORD_MAP.get(target_iso, {})
    words = text.split()
    out_words = []
    for w in words:
        if w in wmap:
            out_words.append(wmap[w])
            continue
        if not base:
            out_words.append(w)
            continue
        buf = []
        for ch in w:
            cp = ord(ch)
            if 0x0900 <= cp < 0x0980:
                off = cp - 0x0900
                # Map Devanagari nukta/extended/special safely
                if off in (0x01, 0x02, 0x03) or (0x05 <= off <= 0x14) or (0x15 <= off <= 0x39) or (0x3E <= off <= 0x4D):
                    if off in (0x0D, 0x11, 0x45, 0x49):
                        off += 2
                    if off == 0x29:
                        off = 0x28
                    if off == 0x31:
                        off = 0x30
                    if off == 0x34:
                        off = 0x33
                    if target_iso == "paIN" and off in (0x0B, 0x0C, 0x37):
                        off = 0x38 if off == 0x37 else 0x07
                    if target_iso in ("bnIN", "asIN", "mniI") and off == 0x35:
                        off = 0x2C
                    buf.append(chr(base + off))
            else:
                buf.append(ch)
        out_words.append("".join(buf) or w)
    return " ".join(out_words)


PHONES_56 = [
    "a", "aa", "i", "ii", "u", "uu", "e", "ee", "o", "oo", "ai", "au", "ae", "aw",
    "k", "kh", "g", "gh", "c", "ch", "j", "jh", "T", "Th", "D", "Dh",
    "t", "th", "d", "dh", "p", "ph", "b", "bh", "ng", "nj", "N", "n", "m",
    "y", "r", "R", "l", "L", "zh", "v", "dx", "s", "sh", "h", "f", "z",
    "~", "sil", "spn", "<blk>",
]
PHONE_TO_ID = {p: i for i, p in enumerate(PHONES_56)}
CHAR_TO_PHONES = {
    "அ": ["a"], "ஆ": ["aa"], "இ": ["i"], "ஈ": ["ii"], "உ": ["u"], "ஊ": ["uu"],
    "எ": ["e"], "ஏ": ["ee"], "ஐ": ["ai"], "ஒ": ["o"], "ஓ": ["oo"], "ஔ": ["au"],
    "ா": ["aa"], "ி": ["i"], "ீ": ["ii"], "ு": ["u"], "ூ": ["uu"],
    "ெ": ["e"], "ே": ["ee"], "ை": ["ai"], "ொ": ["o"], "ோ": ["oo"], "ௌ": ["au"],
    "க": ["k"], "ங": ["ng"], "ச": ["c"], "ஜ": ["j"], "ஞ": ["nj"], "ட": ["T"],
    "ண": ["N"], "த": ["t"], "ந": ["n"], "ன": ["n"], "ப": ["p"], "ம": ["m"],
    "ய": ["y"], "ர": ["r"], "ற": ["R"], "ல": ["l"], "ள": ["L"], "ழ": ["zh"],
    "வ": ["v"], "ஸ": ["s"], "ஷ": ["sh"], "ஹ": ["h"], "ஃ": ["h"],
}
BRAHMI_BASES = [0x0900, 0x0980, 0x0A00, 0x0A80, 0x0B00, 0x0C00, 0x0C80, 0x0D00]
BRAHMI_OFFSET_PHONES = {
    0x05: ["a"], 0x06: ["aa"], 0x07: ["i"], 0x08: ["ii"], 0x09: ["u"], 0x0A: ["uu"],
    0x0E: ["e"], 0x0F: ["ee"], 0x10: ["ai"], 0x12: ["o"], 0x13: ["oo"], 0x14: ["au"],
    0x15: ["k"], 0x16: ["kh"], 0x17: ["g"], 0x18: ["gh"], 0x19: ["ng"],
    0x1A: ["c"], 0x1B: ["ch"], 0x1C: ["j"], 0x1D: ["jh"], 0x1E: ["nj"],
    0x1F: ["T"], 0x20: ["Th"], 0x21: ["D"], 0x22: ["Dh"], 0x23: ["N"],
    0x24: ["t"], 0x25: ["th"], 0x26: ["d"], 0x27: ["dh"], 0x28: ["n"],
    0x2A: ["p"], 0x2B: ["ph"], 0x2C: ["b"], 0x2D: ["bh"], 0x2E: ["m"],
    0x2F: ["y"], 0x30: ["r"], 0x31: ["R"], 0x32: ["l"], 0x33: ["L"], 0x34: ["zh"],
    0x35: ["v"], 0x36: ["sh"], 0x37: ["sh"], 0x38: ["s"], 0x39: ["h"],
    0x3E: ["aa"], 0x3F: ["i"], 0x40: ["ii"], 0x41: ["u"], 0x42: ["uu"],
    0x46: ["e"], 0x47: ["ee"], 0x48: ["ai"], 0x4A: ["o"], 0x4B: ["oo"], 0x4C: ["au"],
    0x02: ["n"], 0x01: ["~"],
}
LATIN_DIGRAPHS = {
    "aa": "aa", "ee": "ii", "oo": "uu", "ai": "ai", "au": "au", "kh": "kh", "gh": "gh",
    "ch": "c", "jh": "jh", "th": "t", "dh": "d", "ph": "f", "bh": "bh", "sh": "sh",
    "zh": "zh", "ng": "ng", "nj": "nj",
}
LATIN_SINGLES = {
    "a": "a", "b": "b", "c": "k", "d": "d", "e": "e", "f": "f", "g": "g", "h": "h",
    "i": "i", "j": "j", "k": "k", "l": "l", "m": "m", "n": "n", "o": "o", "p": "p",
    "q": "k", "r": "r", "s": "s", "t": "t", "u": "u", "v": "v", "w": "v", "x": "k",
    "y": "y", "z": "z",
}


def norm_key(s):
    return re.sub(r"\s+", " ", s.strip().lower())


def load_starter_names():
    en_set, ta_set = set(), set()
    row_re = re.compile(r'(?:p|item)\(\s*\d+\s*,\s*"[^"]*"\s*,\s*"[^"]*"\s*,\s*"[^"]*"\s*,\s*"([^"]+)"\s*,\s*"([^"]+)"')
    for path in SEEDER_FILES:
        if not os.path.exists(path):
            continue
        with open(path, "r", encoding="utf-8") as f:
            for m in row_re.finditer(f.read()):
                en_set.add(norm_key(m.group(1)))
                ta_set.add(norm_key(m.group(2)))
    return en_set, ta_set


def text_to_phone_ids(text):
    out = []
    s = text.strip().lower()
    i, n = 0, len(s)
    while i < n:
        ch = s[i]
        if ch.isspace() or ch in ",-()/":
            if out and out[-1] != PHONE_TO_ID["sil"]:
                out.append(PHONE_TO_ID["sil"])
            i += 1
            continue
        if ch in CHAR_TO_PHONES:
            for p in CHAR_TO_PHONES[ch]:
                out.append(PHONE_TO_ID[p])
            i += 1
            continue
        cp = ord(ch)
        matched = False
        for base in BRAHMI_BASES:
            if base <= cp < base + 0x80:
                off = cp - base
                if off in BRAHMI_OFFSET_PHONES:
                    for p in BRAHMI_OFFSET_PHONES[off]:
                        out.append(PHONE_TO_ID[p])
                matched = True
                break
        if matched:
            i += 1
            continue
        if i + 1 < n and s[i:i + 2] in LATIN_DIGRAPHS:
            out.append(PHONE_TO_ID[LATIN_DIGRAPHS[s[i:i + 2]]])
            i += 2
            continue
        if ch in LATIN_SINGLES:
            out.append(PHONE_TO_ID[LATIN_SINGLES[ch]])
        i += 1
    while out and out[-1] == PHONE_TO_ID["sil"]:
        out.pop()
    return bytes(out[:48])


def colloquial_tamil(ta_text):
    t = ta_text
    for src, dst in [
        ("துவரம்", "தொவரம்"), ("மிளகாய்", "மொளகா"), ("மிளகு", "மெளகு"),
        ("நல்லெண்ணெய்", "நல்லெண்ண"), ("வெங்காயம்", "வெங்காயோ"),
        ("சர்க்கரை", "சக்கர"), ("பழைய", "பளய"),
    ]:
        t = t.replace(src, dst)
    return t



FLEX_WEIGHT_CATS = {"GROC_SPICE", "GROC_RICE", "GROC_SNACK", "VEG", "BEAN", "TUBER", "FRUIT", "DAIRY", "BAKERY", "MEAT", "FISH"}
FLEX_WEIGHT_UNITS = {"50g", "100g", "200g", "250g", "500g", "1kg"}
FLEX_LIQUID_UNITS = {"100ml", "200ml", "250ml", "500ml", "1L"}

def normalize_flexible_unit(cat, unit):
    u = unit.strip()
    if u in FLEX_LIQUID_UNITS:
        return "L"
    if cat in FLEX_WEIGHT_CATS and u in FLEX_WEIGHT_UNITS:
        return "kg"
    if cat == "GROC_HOME" and u in {"500g", "1kg"}:
        return "kg"
    return u


def build_unique_catalog(starter_en, starter_ta):
    items = []
    roots = []
    seen_en, seen_ta = set(), set()
    skipped = []
    next_id = 1001
    next_group = 1

    for cat, def_icon, perish, safety, cold, diet, gst, entries in CATALOG_GROUPS:
        for entry in entries:
            en, ta, unit, hi, kw, icon_ovr, extra_langs = entry
            unit = normalize_flexible_unit(cat, unit)
            ke, kt = norm_key(en), norm_key(ta)
            if ke in starter_en or kt in starter_ta or ke in seen_en or kt in seen_ta:
                skipped.append(f"{en} / {ta}")
                continue
            seen_en.add(ke)
            seen_ta.add(kt)

            icon = icon_ovr or def_icon
            extra = extra_langs or {}
            root_id = len(roots) + 1
            grp_id = next_group
            next_group += 1

            names = {"enIN": en, "taIN": ta, "hiIN": hi}
            iso_map = {"te": "teIN", "kn": "knIN", "ml": "mlIN", "bn": "bnIN", "mr": "mrIN", "gu": "guIN"}
            for short_k, val in extra.items():
                if short_k in iso_map and val:
                    names[iso_map[short_k]] = val

            # Auto-populate native regional names for any missing Tier 1/2 scripts from hiIN (zero English fallback!)
            for iso_target in ("teIN", "knIN", "mlIN", "bnIN", "mrIN", "guIN", "paIN", "orIN", "asIN"):
                if iso_target not in names or not names[iso_target]:
                    names[iso_target] = deva_to_brahmi(hi, iso_target)

            roots.append({"rootId": root_id, "names": names, "kw": kw, "safety": safety})
            items.append([
                next_id, cat, en, ta, unit, perish, kw,
                names["hiIN"], names["teIN"], names["knIN"], names["mlIN"],
                icon, grp_id, safety, cold, diet, root_id, gst,
            ])
            next_id += 1
    return items, roots, skipped


def build_tts1(roots):
    chunks = []
    for iso4, tier_b, fb_idx in LANGUAGES_23:
        fb_iso = LANGUAGES_23[fb_idx][0]
        tokens = SHARED_TOKENS.get(iso4) or SHARED_TOKENS.get(fb_iso) or SHARED_TOKENS["enIN"]
        buf = bytearray()
        buf.append(min(255, len(tokens)))
        for tok in tokens[:255]:
            tb = tok.encode("utf-8")[:250]
            buf.append(len(tb))
            buf.extend(tb)
        buf.extend(struct.pack(">H", len(roots)))
        for r in roots:
            disp = r["names"].get(iso4) or r["names"].get(fb_iso) or r["names"]["hiIN"]
            if iso4 == "enIN":
                disp = r["names"]["enIN"]
            db = disp.encode("utf-8")[:250]
            buf.append(0)
            buf.append(len(db))
            buf.extend(db)
        chunks.append((iso4, tier_b, fb_idx, gzip.compress(bytes(buf), compresslevel=9)))

    header = struct.pack(">4sBBH", b"TTS1", 1, len(chunks), len(roots))
    cur_off = len(header) + len(chunks) * 12
    index, payload = bytearray(), bytearray()
    for iso4, tier_b, fb_idx, comp in chunks:
        assert len(comp) < 65535, f"TTS1 chunk {iso4} too large: {len(comp)}"
        index.extend(struct.pack(">4sBBIH", iso4.encode("ascii"), tier_b, fb_idx, cur_off, len(comp)))
        payload.extend(comp)
        cur_off += len(comp)
    return bytes(header + index + payload)


def build_stt1(roots):
    chunks = []
    for iso4, tier_b, fb_idx in LANGUAGES_23:
        fb_iso = LANGUAGES_23[fb_idx][0]
        tokens = SHARED_TOKENS.get(iso4) or SHARED_TOKENS.get(fb_iso) or SHARED_TOKENS["enIN"]
        buf = bytearray()
        buf.append(min(255, len(tokens)))
        for tok in tokens[:255]:
            ph = text_to_phone_ids(tok)
            buf.append(len(ph))
            buf.extend(ph)
        buf.extend(struct.pack(">H", len(roots)))
        for r in roots:
            disp = r["names"].get(iso4) or r["names"].get(fb_iso) or r["names"]["hiIN"]
            if iso4 == "enIN":
                disp = r["names"]["enIN"]
            variants = [text_to_phone_ids(disp)]
            if iso4 == "taIN":
                col = colloquial_tamil(disp)
                if col != disp:
                    variants.append(text_to_phone_ids(col))
            if iso4 == "enIN" and r.get("kw"):
                variants.append(text_to_phone_ids(r["kw"].split()[0]))
            uniq = []
            for v in variants:
                if v and v not in uniq:
                    uniq.append(v)
            if not uniq:
                uniq = [bytes([0])]
            buf.append(len(uniq))
            for v in uniq[:4]:
                buf.append(len(v))
                buf.extend(v)
        chunks.append((iso4, tier_b, fb_idx, gzip.compress(bytes(buf), compresslevel=9)))

    header = struct.pack(">4sBBH", b"STT1", 1, len(chunks), len(roots))
    cur_off = len(header) + len(chunks) * 12
    index, payload = bytearray(), bytearray()
    for iso4, tier_b, fb_idx, comp in chunks:
        assert len(comp) < 65535, f"STT1 chunk {iso4} too large: {len(comp)}"
        index.extend(struct.pack(">4sBBIH", iso4.encode("ascii"), tier_b, fb_idx, cur_off, len(comp)))
        payload.extend(comp)
        cur_off += len(comp)
    return bytes(header + index + payload)


def validate_strict(items, starter_en, starter_ta, cat3_json, total_bytes):
    seen_en, seen_ta, seen_ids = set(), set(), set()
    errors = []

    if len(items) < 350:
        errors.append(f"Too few unique MPK3 items: {len(items)} (expected >= 350)")

    low_json = cat3_json.lower()
    for b in FORBIDDEN_BRANDS:
        if re.search(rf"\b{re.escape(b)}\b", low_json):
            errors.append(f"Trademark word '{b}' detected in CAT3 JSON!")

    for row in items:
        pid, cat, en, ta, unit, icon = row[0], row[1], row[2], row[3], row[4], row[11]
        if pid in seen_ids:
            errors.append(f"Duplicate productId {pid}")
        seen_ids.add(pid)
        if SIZE_DUP_RE.search(en):
            errors.append(f"Size-suffix padding forbidden in Option A: {en}")
        ke, kt = norm_key(en), norm_key(ta)
        if ke in starter_en:
            errors.append(f"Duplicates starter EN name: {en}")
        if kt in starter_ta:
            errors.append(f"Duplicates starter TA name: {ta}")
        if ke in seen_en:
            errors.append(f"Duplicate EN name inside MPK3: {en}")
        if kt in seen_ta:
            errors.append(f"Duplicate TA name inside MPK3: {ta}")
        seen_en.add(ke)
        seen_ta.add(kt)
        if unit == "pk" or not VALID_UNIT_RE.match(unit):
            errors.append(f"Invalid unit '{unit}' on {pid} ({en})")
        if cat not in CATEGORIES:
            errors.append(f"Unknown category '{cat}' on {pid}")
        if not os.path.exists(os.path.join(DRAWABLE_DIR, f"{icon}.xml")):
            errors.append(f"Missing drawable '{icon}.xml' on {pid}")
        # Verify non-empty Hindi, Telugu, Kannada, Malayalam
        for idx, code in ((7, "hi"), (8, "te"), (9, "kn"), (10, "ml")):
            if not str(row[idx]).strip():
                errors.append(f"Missing {code} translation on {pid} ({en})")

    if total_bytes > 1300 * 1024:
        errors.append(f"MPK3 exceeds 1.3 MB cap: {total_bytes} bytes")

    if errors:
        print("OPTION A MPAK V5 VALIDATION FAILED:")
        for e in errors[:25]:
            print("  -", e)
        sys.exit(1)


def main():
    starter_en, starter_ta = load_starter_names()
    items, roots, skipped = build_unique_catalog(starter_en, starter_ta)
    cat3_obj = {"packVersion": 6, "categories": CATEGORIES, "items": items}
    cat3_json = json.dumps(cat3_obj, ensure_ascii=False, separators=(",", ":"))
    cat3_gz = gzip.compress(cat3_json.encode("utf-8"), compresslevel=9)
    tts1_bin = build_tts1(roots)
    stt1_bin = build_stt1(roots)
    header = struct.pack(">4sHHIII", b"MPK3", 3, len(LANGUAGES_23), len(cat3_gz), len(tts1_bin), len(stt1_bin))
    blob = header + cat3_gz + tts1_bin + stt1_bin

    validate_strict(items, starter_en, starter_ta, cat3_json, len(blob))
    os.makedirs(os.path.dirname(OUT_MPAK), exist_ok=True)
    with open(OUT_MPAK, "wb") as f:
        f.write(blob)

    print("========== OPTION A MPAK V5 VALIDATION PASSED ==========")
    print(f"Auto-skipped starter overlaps : {len(skipped)}")
    print(f"Starter unique items (1..820) : {len(starter_en)}")
    print(f"New unique MPK3 items (1001+) : {len(items)} (IDs 1001..{1000 + len(items)})")
    print(f"TOTAL 100% UNIQUE PRODUCTS    : {len(starter_en) + len(items)} (ZERO size duplicates!)")
    print(f"CAT3: {len(cat3_gz)/1024:.1f} KB | TTS1 (23 langs): {len(tts1_bin)/1024:.1f} KB | STT1 (23 langs): {len(stt1_bin)/1024:.1f} KB")
    print(f"TOTAL .mpak size              : {len(blob)/1024:.1f} KB -> {OUT_MPAK}")


if __name__ == "__main__":
    main()
