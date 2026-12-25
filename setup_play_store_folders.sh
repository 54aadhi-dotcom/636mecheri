#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

# ==============================================================================
# setup_play_store_folders.sh — Zero-Backup Permanent Repo Structure for 636mecheri
# Run inside ~/636mecheri in Termux.
# Creates standard Fastlane/Play Store metadata + docs/legal + docs/play-store
# folders so EVERYTHING lives safely inside GitHub (never lost on phone reset!).
# ==============================================================================

echo ">>> Creating permanent Play Store & Legal folders inside $(pwd)..."
mkdir -p fastlane/metadata/android/en-US/changelogs
mkdir -p fastlane/metadata/android/ta-IN/changelogs
mkdir -p fastlane/metadata/android/en-US/images/phoneScreenshots
mkdir -p fastlane/metadata/android/ta-IN/images/phoneScreenshots
mkdir -p docs/legal
mkdir -p docs/play-store
mkdir -p tools/catalog_v8
mkdir -p .github/workflows

# --- 1. Write Verified English (en-US) Play Store Metadata ---
cat << 'EOF' > fastlane/metadata/android/en-US/title.txt
636mecheri: Offline Note & QR
EOF

cat << 'EOF' > fastlane/metadata/android/en-US/short_description.txt
Free offline notepad & QR price/item list sharing tool for village shops & users
EOF

cat << 'EOF' > fastlane/metadata/android/en-US/full_description.txt
636mecheri is a 100% free-forever, 100% offline digital notepad and QR text-sharing utility designed for rural Tamil Nadu buyers, households, small hotels, farmers, and local shops.

Its sole purpose is simple peer-to-peer information sharing between users—without internet, without servers, without ads, and without any fees.

WHAT 636MECHERI DOES (100% OFFLINE):
• Share Shop Rate Notes via QR or Text: Local sellers and farmers can set their daily retail or bulk rates using a giant, easy-to-tap number pad or offline Tamil voice entry, and display an offline QR code (M636|S1) or share a text note.
• Create & Share Item Lists: Households, tea shops, and small hotels can browse 2,357 standardized Tamil & English local food and natural bio-resource names across 74 visual shelves, build a draft item list, and share it face-to-face via offline QR (M636|N1) or via WhatsApp/SMS.
• Built for First-Time & Low-Literacy Smartphone Users: Large touch buttons, high-contrast outdoor sunlight colors, 2-pane visual shelf browsing, giant list view, and offline Tamil voice readout (listen aloud) plus offline voice search.
• Retail & Bulk Note Modes: Switch cleanly between daily household weights (100g, 250g, 500g, 1kg) and bulk bag notes (5kg, 10kg, 25kg, 50kg).
• Save Weekly & Daily Lists: Save recurring household or hotel item lists on your own phone and reuse them in one tap.

100% OFFLINE & ZERO DATA COLLECTION:
• Zero internet permission required—works completely in Airplane Mode.
• Zero developer servers, zero user accounts, zero OTP logins, zero ads, and zero tracking SDKs.
• All notes, saved lists, and shop rates stay strictly on your own phone. Erase everything locally in one tap anytime.
• Optional Camera (QR scanning only) and Microphone (offline voice search only) are requested only when tapped, with zero photo or audio storage.

IMPORTANT LEGAL & ZERO-LIABILITY NOTICE:
• Pure Information-Sharing Utility Only: 636mecheri is NOT an online shop, e-commerce marketplace, broker, delivery service, Food Business Operator (FBO), or payment app. It does not process or track any payments.
• Informal Draft Notes Only: QR codes and shared text notes are informal personal notes—NOT binding contracts, tax invoices, or payment receipts.
• Direct Verification Required: Buyers and sellers must directly inspect and verify item freshness, ingredients, Veg/Egg/Non-Veg status, weight, quality, and final price face-to-face.
• General Reference Catalog Only: Bundled catalog names, category filters, traditional GI references, and traditional herb/food listings are general static dictionary entries only—NOT lab tests, FSSAI/GI certifications, or medical advice.
• Zero Liability: Provided 100% free "AS IS" without warranty. The developer is not responsible for any financial, business, personal, health, weight, quality, or dispute loss or gain between users.
• Every user must review and tick all 5 mandatory agreement checkboxes in their chosen language before entering the app.
EOF

cat << 'EOF' > fastlane/metadata/android/en-US/changelogs/default.txt
• 100% Free-Forever & 100% Offline peer-to-peer item list & shop rate note sharing.
• 2,357 Tamil & English local food/bio-resource entries across 74 visual shelves.
• Mandatory 5-checkbox user agreement in your chosen language with offline audio readout.
• Giant seller number pad, offline voice search, and compact M636|N1 & M636|S1 QR notes.
• Zero internet permission, zero servers, zero ads, zero payments.
EOF

# --- 2. Write Verified Tamil (ta-IN) Play Store Metadata ---
cat << 'EOF' > fastlane/metadata/android/ta-IN/title.txt
636mecheri: ஆஃப்லைன் குறிப்பு
EOF

cat << 'EOF' > fastlane/metadata/android/ta-IN/short_description.txt
கிராமப்புற கடை & வாங்குபவருக்கான இலவச ஆஃப்லைன் விலைக் குறிப்பு, QR பகிர்வு
EOF

cat << 'EOF' > fastlane/metadata/android/ta-IN/full_description.txt
636mecheri என்பது வாழ்நாள் முழுவதும் 100% இலவசமான, இணையம் இல்லாமல் இயங்கும் டிஜிட்டல் குறிப்பேடு (Offline Notepad) மற்றும் QR தகவல் பகிர்வுக் கருவி மட்டுமே.

கிராமப்புற வாங்குபவர்கள், குடும்பங்கள், டீக்கடை/ஹோட்டல்கள், விவசாயிகள் மற்றும் சிறு கடைக்காரர்கள் எந்தக் கட்டணமும், விளம்பரமும், இணையமும் இல்லாமல் விலைக் குறிப்பு மற்றும் பொருள் பட்டியல்களை நேரடியாகப் பகிர்ந்து கொள்ள மட்டுமே இது உருவாக்கப்பட்டது.

முக்கிய வசதிகள் (100% ஆஃப்லைன்):
• கடை விலைக் குறிப்பு & QR பகிர்வு: சிறு கடைக்காரர்களும் விவசாயிகளும் பெரிய எண் விசைப்பலகை அல்லது தமிழ் குரல் மூலம் இன்றைய சில்லறை/மொத்த விலைகளைப் பதிவிட்டு, ஆஃப்லைன் QR (M636|S1) அல்லது WhatsApp குறிப்பாகப் பகிரலாம்.
• பொருள் பட்டியல் குறிப்பு: 74 படப் பிரிவுகளில் உள்ள 2,357 தமிழ் மற்றும் ஆங்கில உள்ளூர் உணவு மற்றும் இயற்கைப் பொருள் பெயர்களிலிருந்து எளிதாகக் குறிப்புப் பட்டியல் உருவாக்கி ஆஃப்லைன் QR (M636|N1) அல்லது WhatsApp/SMS வழியாகப் பகிரலாம்.
• படிக்கத் தெரியாதவர்களுக்கும் எளிமையான வடிவமைப்பு: கடும் வெயிலிலும் தெளிவாகத் தெரியும் வண்ணங்கள், பெரிய தொடு-பட்டன்கள், இடது-வலது 2-பக்கப் பிரிவுகள், பெரிய எழுத்து வரிசை, ஆஃப்லைன் தமிழ் குரல் வாசிப்பு மற்றும் குரல் தேடல்.
• சில்லறை & மொத்தக் குறிப்பு முறைகள்: வீட்டு அளவுகள் (100கி, 250கி, 500கி, 1கிலோ) மற்றும் மொத்த மூட்டை அளவுகள் (5கிலோ, 10கிலோ, 25கிலோ, 50கிலோ) என எளிதாக மாற்றிப் பார்க்கலாம்.
• வார / தினசரி சேமிப்புப் பட்டியல்: அடிக்கடி தேவைப்படும் மளிகை அல்லது ஹோட்டல் பட்டியல்களை உங்கள் போனிலேயே சேமித்து 1 தட்டில் மீண்டும் பயன்படுத்தலாம்.

100% ஆஃப்லைன் & பூஜ்யத் தரவு சேகரிப்பு:
• இணைய அனுமதி (Internet Permission) கிடையாது — Airplane Mode-இலும் முழுமையாக இயங்கும்.
• சர்வர் இல்லை, பயனர் கணக்கு/OTP இல்லை, விளம்பரம் இல்லை, கண்காணிப்பு (Tracking) இல்லை.
• உங்கள் பட்டியல்களும் விலைகளும் உங்கள் போனில் மட்டுமே இருக்கும்; எப்போது வேண்டுமானாலும் 1 தட்டில் அனைத்தையும் அழிக்கலாம்.
• கேமரா (QR ஸ்கேன் மட்டும்) மற்றும் மைக் (ஆஃப்லைன் குரல் தேடல் மட்டும்) அந்தப் பட்டனை அழுத்தும்போது மட்டுமே கேட்கப்படும்; புகைப்படமோ குரலோ சேமிக்கப்படாது.

முக்கியச் சட்ட & பொறுப்புத் துறப்பு அறிவிப்பு:
• தகவல் பகிர்வுக் கருவி மட்டுமே: 636mecheri எந்தக் கடையும், வர்த்தகத் தளமும், தரகரும், டெலிவரி சேவையும் அல்லது பணப் பரிமாற்றச் செயலியும் அல்ல.
• சாதாரண தகவல் குறிப்பு மட்டுமே: QR மற்றும் பகிரப்படும் பட்டியல்கள் சாதாரண தகவல் குறிப்புகளே — சட்ட ஒப்பந்தமோ, வரி பில்லோ, பண ரசீதோ அல்ல.
• நேரடிச் சரிபார்ப்பு கட்டாயம்: பொருளின் தரம், சுத்தம், சைவம்/முட்டை/அசைவம், எடை மற்றும் இறுதி விலையை வாங்குபவரும் விற்பவரும் நேரடியாகப் பார்த்து உறுதி செய்ய வேண்டும்.
• பொதுப் பட்டியல் குறிப்பு மட்டுமே: செயலியில் உள்ள பெயர்கள், பொது வகை வடிகட்டிகள், பாரம்பரிய GI மற்றும் மூலிகை குறிப்புகள் பொது அறிமுகத் தகவல் மட்டுமே — ஆய்வகச் சான்றிதழோ, FSSAI சான்றோ, மருத்துவ ஆலோசனையோ அல்ல.
• முழுப் பொறுப்புத் துறப்பு: "உள்ளபடியே" (AS IS) இலவசமாக வழங்கப்படுகிறது. பயனர்களுக்கு இடையேயான எந்தப் பண, தொழில், தனிப்பட்ட, உடல்நல, எடை அல்லது தர இழப்புக்கும் லாபத்திற்கும் செயலியை உருவாக்கியவருக்கு எவ்விதப் பொறுப்பும் இல்லை.
• செயலியைப் பயன்படுத்தும் முன் ஒவ்வொரு பயனரும் தங்கள் மொழியில் உள்ள 5 கட்டாய உறுதிமொழிப் பெட்டிகளையும் சரிபார்த்து டிக் செய்ய வேண்டும்.
EOF

cat << 'EOF' > fastlane/metadata/android/ta-IN/changelogs/default.txt
• வாழ்நாள் முழுவதும் 100% இலவச ஆஃப்லைன் விலைக் குறிப்பு & பொருள் பட்டியல் பகிர்வு.
• 74 படப் பிரிவுகளில் 2,357 தமிழ் & ஆங்கில உள்ளூர் உணவு/இயற்கைப் பொருள் பெயர்கள்.
• உங்கள் மொழியில் குரல் வாசிப்புடன் கூடிய 5 கட்டாய உறுதிமொழிப் பெட்டிகள்.
• பெரிய எண் விசைப்பலகை, ஆஃப்லைன் குரல் தேடல் & M636|N1 / M636|S1 QR குறிப்புகள்.
• இணைய அனுமதி இல்லை, சர்வர் இல்லை, விளம்பரம் இல்லை, பணப் பரிமாற்றம் இல்லை.
EOF

# --- 3. Verify Google Play Character Limits Locally ---
echo ">>> Verifying Google Play character limits..."
python3 - << 'PYEOF'
checks = [
    ("fastlane/metadata/android/en-US/title.txt", 30),
    ("fastlane/metadata/android/en-US/short_description.txt", 80),
    ("fastlane/metadata/android/en-US/full_description.txt", 4000),
    ("fastlane/metadata/android/en-US/changelogs/default.txt", 500),
    ("fastlane/metadata/android/ta-IN/title.txt", 30),
    ("fastlane/metadata/android/ta-IN/short_description.txt", 80),
    ("fastlane/metadata/android/ta-IN/full_description.txt", 4000),
    ("fastlane/metadata/android/ta-IN/changelogs/default.txt", 500),
]
for path, limit in checks:
    txt = open(path, "r", encoding="utf-8").read().strip()
    assert len(txt) <= limit, f"FAIL: {path} has {len(txt)} chars (limit {limit})"
    print(f"  [PASS] {path}: {len(txt)}/{limit} chars")
PYEOF

# --- 4. Check AndroidManifest.xml for Zero INTERNET Permission ---
if [ -f "app/src/main/AndroidManifest.xml" ]; then
    if grep -q "android.permission.INTERNET" app/src/main/AndroidManifest.xml; then
        echo "  [WARN] Found android.permission.INTERNET in AndroidManifest.xml — REMOVE before Play release!"
    else
        echo "  [PASS] Zero INTERNET permission in AndroidManifest.xml (100% offline verified)"
    fi
fi

# --- 5. Remind Where Downloaded Files Go ---
echo ""
echo ">>> Folder tree ready! Copy your downloaded files into these exact repo paths:"
echo "    docs/privacy_policy.html                             <- GitHub Pages live Privacy URL"
echo "    docs/legal/TERMS_AND_DISCLAIMER_EN_TA.md             <- Terms & Zero-Liability Disclaimer"
echo "    docs/legal/g01_indian_legal_shield_matrix.md         <- 12 NEVER-DO Red Lines"
echo "    docs/legal/g04_legal_copy_audit_patch_list.csv       <- 22 Legal Copy Audit Patches"
echo "    docs/play-store/PLAY_CONSOLE_READY_PACK.md           <- Master Play Console Sheet"
echo "    docs/play-store/u08_rural_field_test_scorecard_en_ta.md"
echo "    docs/play-store/g06_legal_share_verification_checklist.csv"
echo "    .github/workflows/release-play-bundle.yml            <- Automated AAB + Safety CI"
echo ""
echo ">>> Next: git add fastlane docs .github && git commit -m 'Add permanent Play Store metadata & legal pack' && git push"
