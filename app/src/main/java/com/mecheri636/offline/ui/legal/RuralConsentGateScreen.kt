package com.mecheri636.offline.ui.legal

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.legal.CURRENT_LEGAL_POLICY_VERSION
import com.mecheri636.offline.ui.theme.RuralColors
import com.mecheri636.offline.ui.theme.RuralShapes
import com.mecheri636.offline.ui.theme.RuralTouch
import com.mecheri636.offline.ui.theme.RuralTypography

@Immutable
data class ConsentCheckboxClause(
    val id: Int,
    val key: String,
    val icon: String,
    val title: String,
    val body: String,
    val spokenText: String
)

@Immutable
data class ConsentLanguagePack(
    val langCode: String,
    val screenTitle: String,
    val screenSubtitle: String,
    val listenAllButton: String,
    val fullTermsButton: String,
    val agreeCtaLocked: String,
    val agreeCtaUnlocked: String,
    val spokenMasterSummary: String,
    val checkboxes: List<ConsentCheckboxClause>
)

object RuralConsentPacks {
    val BY_LANG: Map<String, ConsentLanguagePack> = mapOf(
        "ta" to ConsentLanguagePack(
            langCode = "ta",
            screenTitle = "பயன்பாட்டு உறுதிமொழி (கட்டாயம்)",
            screenSubtitle = "தொடர கீழே உள்ள 5 பெட்டிகளையும் படித்து / கேட்டு டிக் செய்க",
            listenAllButton = "🔊 அனைத்தையும் கேள்",
            fullTermsButton = "📄 முழு விதிமுறைகள் & தனியுரிமை",
            agreeCtaLocked = "5 பெட்டிகளையும் டிக் செய்யவும்",
            agreeCtaUnlocked = "✅ ஒப்புக்கொண்டு தொடரவும்",
            spokenMasterSummary = "வணக்கம். 636 மேச்சேரி வாழ்நாள் முழுவதும் 100 சதவீதம் இலவசமான, இணையம் இல்லாத தகவல் பகிர்வுக் கருவி மட்டுமே. இது எந்தக் கடையும் இல்லை, பணம் வாங்கும் செயலியும் இல்லை. பொருளின் தரம், எடை, சைவம் அசைவம் மற்றும் விலையை வாங்குபவரும் விற்பவரும் நேரடியாகச் சரிபார்க்க வேண்டும். எந்தப் பண, தொழில் அல்லது உடல்நல இழப்புக்கும் செயலிக்குப் பொறுப்பு இல்லை. சம்மதம் என்றால் கீழே உள்ள 5 பெட்டிகளையும் டிக் செய்து உள்ளே செல்லவும்.",
            checkboxes = listOf(
                ConsentCheckboxClause(1, "DATA_SHARING_ONLY", "📝", "தகவல் பகிர்வுக் கருவி மட்டுமே", "636mecheri 100% இலவச ஆஃப்லைன் குறிப்பேடு மட்டுமே — இது கடை, தரகர் அல்லது பணம் வாங்கும் செயலி அல்ல.", "ஒன்று: இது 100 சதவீதம் இலவச ஆஃப்லைன் தகவல் பகிர்வுக் குறிப்பேடு மட்டுமே. கடை அல்லது பணம் வாங்கும் செயலி அல்ல."),
                ConsentCheckboxClause(2, "ZERO_LIABILITY", "🛡️", "செயலிக்கு எவ்விதப் பொறுப்பும் இல்லை", "பணம், தொழில், தனிப்பட்ட, உடல்நல, எடை, தரம் அல்லது ஏமாற்ற இழப்பு/லாபத்திற்கு செயலி பொறுப்பல்ல.", "இரண்டு: பணம், தொழில், உடல்நலம், எடை, தரம் அல்லது ஏமாற்றத்தால் ஏற்படும் எந்த இழப்புக்கும் லாபத்திற்கும் செயலிக்குப் பொறுப்பு இல்லை."),
                ConsentCheckboxClause(3, "DIRECT_VERIFY", "🤝", "நேரடிச் சரிபார்ப்பு என் பொறுப்பு", "பொருளின் தரம், சைவம்/அசைவம், எடை, விலை மற்றும் பணத்தை நானே நேரடியாகப் பார்த்து உறுதி செய்வேன்.", "மூன்று: பொருளின் தரம், சைவம் அசைவம், எடை, விலை மற்றும் பணத்தை நானே நேரடியாகப் பார்த்து உறுதி செய்வேன்."),
                ConsentCheckboxClause(4, "REFERENCE_ONLY", "ℹ️", "பொதுத் தகவல் மட்டுமே (சான்றிதழ் அல்ல)", "பட்டியல் பெயர்கள், தூய்மை வடிகட்டி, GI & மூலிகை குறிப்புகள் பொதுத் தகவல் மட்டுமே — மருத்துவ ஆலோசனையோ சான்றோ அல்ல.", "நான்கு: செயலியில் உள்ள பெயர்கள், தூய்மை வடிகட்டி, ஜி ஐ மற்றும் மூலிகை தகவல்கள் பொதுத் தகவல் மட்டுமே. சான்றிதழோ மருத்துவ ஆலோசனையோ அல்ல."),
                ConsentCheckboxClause(5, "PRIVACY_LAWFUL_AGE", "🔒", "என் போனில் மட்டுமே தரவு & சட்டப் பயன்பாடு", "என் தரவு என் போனில் மட்டுமே இருக்கும் (சர்வர் இல்லை). நான் 18+ (அல்லது பெற்றோர் துணையுடன்) சட்டப்படி பயன்படுத்துவேன்.", "ஐந்து: என் தரவு என் போனில் மட்டுமே இருக்கும், சர்வர் இல்லை. நான் 18 வயதுக்கு மேற்பட்டவர் அல்லது பெற்றோர் துணையுடன் சட்டப்படி பயன்படுத்துவேன்.")
            )
        ),
        "en" to ConsentLanguagePack(
            langCode = "en",
            screenTitle = "Mandatory User Agreement",
            screenSubtitle = "Read or listen and tick all 5 boxes to continue",
            listenAllButton = "🔊 Listen All",
            fullTermsButton = "📄 Full Terms & Privacy",
            agreeCtaLocked = "Tick all 5 boxes to continue",
            agreeCtaUnlocked = "✅ I Agree & Continue",
            spokenMasterSummary = "Welcome. 636 Mecheri is a 100 percent free, lifetime offline data-sharing notepad tool only. It is not a shop, broker, or payment app. Buyers and sellers must directly verify quality, weight, Veg or Non-Veg status, and final price face to face. The app creator has zero responsibility for any money, business, or health loss. If you agree, please tick all 5 boxes below to continue.",
            checkboxes = listOf(
                ConsentCheckboxClause(1, "DATA_SHARING_ONLY", "📝", "Offline Info-Sharing Tool Only", "636mecheri is a 100% free offline notepad/QR tool only — NOT a shop, broker, delivery, or payment app.", "One: 636 Mecheri is a 100 percent free offline notepad and QR sharing tool only. It is not a shop, broker, or payment app."),
                ConsentCheckboxClause(2, "ZERO_LIABILITY", "🛡️", "Zero App Liability", "The developer has ZERO responsibility for any financial, business, personal, health, weight, quality, or fraud loss or gain.", "Two: The developer has zero responsibility for any financial, business, personal, health, weight, quality, or fraud loss or gain."),
                ConsentCheckboxClause(3, "DIRECT_VERIFY", "🤝", "Direct Face-to-Face Verification", "As buyer or seller, I will directly verify item freshness, Veg/Non-Veg status, weight, price, and payment myself.", "Three: As buyer or seller, I will directly verify item freshness, Veg or Non-Veg status, weight, price, and payment face to face."),
                ConsentCheckboxClause(4, "REFERENCE_ONLY", "ℹ️", "General Reference Only (Not Certified)", "Catalog names, purity filters, GI notes, and herbal entries are general references only — NOT lab tests, FSSAI/GI proof, or medical advice.", "Four: Catalog names, purity filters, GI notes, and herbal entries are general references only, not lab tests, FSSAI proof, or medical advice."),
                ConsentCheckboxClause(5, "PRIVACY_LAWFUL_AGE", "🔒", "Offline Local Privacy & Lawful Use", "My data stays only on my phone (zero servers). I am 18+ (or with a parent/guardian) and will use this app lawfully.", "Five: My data stays only on my phone with zero servers. I am 18 or older, or with a guardian, and will use this app lawfully.")
            )
        ),
        "te" to ConsentLanguagePack(
            langCode = "te",
            screenTitle = "తప్పనిసరి వినియోగదారు అంగీకారం",
            screenSubtitle = "కొనసాగడానికి క్రింది 5 బాక్సులను టిక్ చేయండి",
            listenAllButton = "🔊 అన్నీ వినండి",
            fullTermsButton = "📄 పూర్తి నిబంధనలు & గోప్యత",
            agreeCtaLocked = "అన్ని 5 బాక్సులను టిక్ చేయండి",
            agreeCtaUnlocked = "✅ అంగీకరించి కొనసాగండి",
            spokenMasterSummary = "636 మేచేరి 100 శాతం ఉచిత ఆఫ్‌లైన్ సమాచార మార్పిడి సాధనం మాత్రమే. ఇది దుకాణం లేదా పేమెంట్ యాప్ కాదు. నాణ్యత, బరువు మరియు ధరను కొనుగోలుదారు మరియు విక్రేత నేరుగా పరిశీలించుకోవాలి.",
            checkboxes = listOf(
                ConsentCheckboxClause(1, "DATA_SHARING_ONLY", "📝", "సమాచార మార్పిడి సాధనం మాత్రమే", "636mecheri 100% ఉచిత ఆఫ్‌లైన్ నోట్‌ప్యాడ్/QR సాధనం మాత్రమే — ఇది దుకాణం, బ్రోకర్ లేదా పేమెంట్ యాప్ కాదు.", "ఒకటి: ఇది 100 శాతం ఉచిత ఆఫ్‌లైన్ సమాచార మార్పిడి సాధనం మాత్రమే."),
                ConsentCheckboxClause(2, "ZERO_LIABILITY", "🛡️", "యాప్‌కు ఎటువంటి బాధ్యత లేదు", "ఆర్థిక, వ్యాపార, వ్యక్తిగత, ఆరోగ్య, బరువు లేదా నాణ్యత నష్టం/లాభానికి డెవలపర్ బాధ్యులు కారు.", "రెండు: ఏ ఆర్థిక, వ్యాపార లేదా ఆరోగ్య నష్టానికి యాప్ బాధ్యత వహించదు."),
                ConsentCheckboxClause(3, "DIRECT_VERIFY", "🤝", "నేరుగా సరిచూసుకోవడం నా బాధ్యత", "వస్తువు నాణ్యత, వెజ్/నాన్-వెజ్, బరువు, ధర మరియు చెల్లింపును నేనే నేరుగా నిర్ధారించుకుంటాను.", "మూడు: నాణ్యత, బరువు, ధర మరియు చెల్లింపును నేనే నేరుగా సరిచూసుకుంటాను."),
                ConsentCheckboxClause(4, "REFERENCE_ONLY", "ℹ️", "సాధారణ సమాచారం మాత్రమే", "జాబితా పేర్లు, స్వచ్ఛత ఫిల్టర్లు, GI మరియు మూలికా వివరాలు సాధారణ సమాచారం మాత్రమే — వైద్య సలహా లేదా సర్టిఫికెట్ కాదు.", "నాలుగు: జాబితా మరియు మూలికా వివరాలు సాధారణ సమాచారం మాత్రమే, వైద్య సలహా కాదు."),
                ConsentCheckboxClause(5, "PRIVACY_LAWFUL_AGE", "🔒", "నా ఫోన్‌లో మాత్రమే డేటా & చట్టబద్ధ వినియోగం", "నా డేటా నా ఫోన్‌లోనే ఉంటుంది (సర్వర్ లేదు). నాకు 18+ (లేదా సంరక్షకుల పర్యవేక్షణలో) చట్టబద్ధంగా వాడతాను.", "ఐదు: నా డేటా నా ఫోన్‌లోనే ఉంటుంది. చట్టబద్ధంగా మాత్రమే ఉపయోగిస్తాను.")
            )
        ),
        "kn" to ConsentLanguagePack(
            langCode = "kn",
            screenTitle = "ಕಡ್ಡಾಯ ಬಳಕೆದಾರರ ಒಪ್ಪಿಗೆ",
            screenSubtitle = "ಮುಂದುವರಿಯಲು ಕೆಳಗಿನ ಎಲ್ಲಾ 5 ಪೆಟ್ಟಿಗೆಗಳನ್ನು ಟಿಕ್ ಮಾಡಿ",
            listenAllButton = "🔊 ಎಲ್ಲವನ್ನೂ ಕೇಳಿ",
            fullTermsButton = "📄 ಪೂರ್ಣ ನಿಯಮಗಳು ಮತ್ತು ಗೌಪ್ಯತೆ",
            agreeCtaLocked = "ಎಲ್ಲಾ 5 ಪೆಟ್ಟಿಗೆಗಳನ್ನು ಟಿಕ್ ಮಾಡಿ",
            agreeCtaUnlocked = "✅ ಒಪ್ಪಿ ಮುಂದುವರಿಯಿರಿ",
            spokenMasterSummary = "636 ಮೇಚೇರಿ 100 ಪ್ರತಿಶತ ಉಚಿತ ಆಫ್‌ಲೈನ್ ಮಾಹಿತಿ ಹಂಚಿಕೆ ಸಾಧನ ಮಾತ್ರ. ಇದು ಅಂಗಡಿ ಅಥವಾ ಪಾವತಿ ಆ್ಯಪ್ ಅಲ್ಲ. ಗುಣಮಟ್ಟ, ತೂಕ ಮತ್ತು ಬೆಲೆಯನ್ನು ಖರೀದಿದಾರರು ಮತ್ತು ಮಾರಾಟಗಾರರು ನೇರವಾಗಿ ಪರಿಶೀಲಿಸಬೇಕು.",
            checkboxes = listOf(
                ConsentCheckboxClause(1, "DATA_SHARING_ONLY", "📝", "ಮಾಹಿತಿ ಹಂಚಿಕೆ ಸಾಧನ ಮಾತ್ರ", "636mecheri 100% ಉಚಿತ ಆಫ್‌ಲೈನ್ ನೋಟ್‌ಪ್ಯಾಡ್/QR ಸಾಧನ ಮಾತ್ರ — ಇದು ಅಂಗಡಿ, ದಲ್ಲಾಳಿ ಅಥವಾ ಪಾವತಿ ಆ್ಯಪ್ ಅಲ್ಲ.", "ಒಂದು: ಇದು 100 ಪ್ರತಿಶತ ಉಚಿತ ಆಫ್‌ಲೈನ್ ಮಾಹಿತಿ ಹಂಚಿಕೆ ಸಾಧನ ಮಾತ್ರ."),
                ConsentCheckboxClause(2, "ZERO_LIABILITY", "🛡️", "ಆ್ಯಪ್‌ಗೆ ಯಾವುದೇ ಜವಾಬ್ದಾರಿ ಇಲ್ಲ", "ಹಣಕಾಸು, ವ್ಯಾಪಾರ, ವೈಯಕ್ತಿಕ, ಆರೋಗ್ಯ, ತೂಕ ಅಥವಾ ಗುಣಮಟ್ಟದ ನಷ್ಟ/ಲಾಭಕ್ಕೆ ಡೆವಲಪರ್ ಜವಾಬ್ದಾರರಲ್ಲ.", "ಎರಡು: ಯಾವುದೇ ಹಣ, ವ್ಯಾಪಾರ ಅಥವಾ ಆರೋಗ್ಯ ನಷ್ಟಕ್ಕೆ ಆ್ಯಪ್ ಜವಾಬ್ದಾರವಲ್ಲ."),
                ConsentCheckboxClause(3, "DIRECT_VERIFY", "🤝", "ನೇರ ಪರಿಶೀಲನೆ ನನ್ನ ಜವಾಬ್ದಾರಿ", "ವಸ್ತುವಿನ ಗುಣಮಟ್ಟ, ಸಸ್ಯಾಹಾರಿ/ಮಾಂಸಾಹಾರಿ, ತೂಕ, ಬೆಲೆ ಮತ್ತು ಪಾವತಿಯನ್ನು ನಾನೇ ನೇರವಾಗಿ ಪರಿಶೀಲಿಸುತ್ತೇನೆ.", "ಮೂರು: ಗುಣಮಟ್ಟ, ತೂಕ, ಬೆಲೆ ಮತ್ತು ಪಾವತಿಯನ್ನು ನಾನೇ ನೇರವಾಗಿ ಪರಿಶೀಲಿಸುತ್ತೇನೆ."),
                ConsentCheckboxClause(4, "REFERENCE_ONLY", "ℹ️", "ಸಾಮಾನ್ಯ ಮಾಹಿತಿ ಮಾತ್ರ", "ಪಟ್ಟಿ ಹೆಸರುಗಳು, ಶುದ್ಧತೆ ಫಿಲ್ಟರ್, GI ಮತ್ತು ಗಿಡಮೂಲಿಕೆ ಮಾಹಿತಿ ಸಾಮಾನ್ಯ ಉಲ್ಲೇಖ ಮಾತ್ರ — ಪ್ರಮಾಣಪತ್ರ ಅಥವಾ ವೈದ್ಯಕೀಯ ಸಲಹೆಯಲ್ಲ.", "ನಾಲ್ಕು: ಪಟ್ಟಿ ಮತ್ತು ಗಿಡಮೂಲಿಕೆ ವಿವರಗಳು ಸಾಮಾನ್ಯ ಮಾಹಿತಿ ಮಾತ್ರ, ವೈದ್ಯಕೀಯ ಸಲಹೆಯಲ್ಲ."),
                ConsentCheckboxClause(5, "PRIVACY_LAWFUL_AGE", "🔒", "ನನ್ನ ಫೋನ್‌ನಲ್ಲಿ ಮಾತ್ರ ಡೇಟಾ & ಕಾನೂನುಬದ್ಧ ಬಳಕೆ", "ನನ್ನ ಡೇಟಾ ನನ್ನ ಫೋನ್‌ನಲ್ಲಿ ಮಾತ್ರ ಇರುತ್ತದೆ (ಸರ್ವರ್ ಇಲ್ಲ). ನಾನು 18+ (ಅಥವಾ ಪೋಷಕರೊಂದಿಗೆ) ಕಾನೂನುಬದ್ಧವಾಗಿ ಬಳಸುತ್ತೇನೆ.", "ಐದು: ನನ್ನ ಡೇಟಾ ನನ್ನ ಫೋನ್‌ನಲ್ಲಿ ಮಾತ್ರ ಇರುತ್ತದೆ. ಕಾನೂನುಬದ್ಧವಾಗಿ ಬಳಸುತ್ತೇನೆ.")
            )
        ),
        "ml" to ConsentLanguagePack(
            langCode = "ml",
            screenTitle = "നിർബന്ധിത ഉപയോക്തൃ സമ്മതം",
            screenSubtitle = "തുടരാൻ താഴെയുള്ള 5 ബോക്സുകളും ടിക്ക് ചെയ്യുക",
            listenAllButton = "🔊 എല്ലാം കേൾക്കുക",
            fullTermsButton = "📄 പൂർണ്ണ നിബന്ധനകളും സ്വകാര്യതയും",
            agreeCtaLocked = "എല്ലാ 5 ബോക്സുകളും ടിക്ക് ചെയ്യുക",
            agreeCtaUnlocked = "✅ സമ്മതിച്ച് തുടരുക",
            spokenMasterSummary = "636 മേച്ചേരി 100 ശതമാനം സൗജന്യ ഓഫ്‌ലൈൻ വിവര കൈമാറ്റ ഉപകരണം മാത്രമാണ്. ഇത് കടയോ പേയ്‌മെന്റ് ആപ്പോ അല്ല. ഗുണനിലവാരം, തൂക്കം, വില എന്നിവ വാങ്ങുന്നവരും വിൽക്കുന്നവരും നേരിട്ട് പരിശോധിക്കണം.",
            checkboxes = listOf(
                ConsentCheckboxClause(1, "DATA_SHARING_ONLY", "📝", "വിവര കൈമാറ്റ ഉപകരണം മാത്രം", "636mecheri 100% സൗജന്യ ഓഫ്‌ലൈൻ നോട്ട്പാഡ്/QR ഉപകരണം മാത്രം — കടയോ ബ്രോക്കറോ പേയ്‌മെന്റ് ആപ്പോ അല്ല.", "ഒന്ന്: ഇത് 100 ശതമാനം സൗജന്യ ഓഫ്‌ലൈൻ വിവര കൈമാറ്റ ഉപകരണം മാത്രമാണ്."),
                ConsentCheckboxClause(2, "ZERO_LIABILITY", "🛡️", "ആപ്പിന് യാതൊരു ഉത്തരവാദിത്തവുമില്ല", "സാമ്പത്തിക, ബിസിനസ്, വ്യക്തിഗത, ആരോഗ്യ, തൂക്ക അല്ലെങ്കിൽ ഗുണനിലവാര നഷ്ട/ലാഭങ്ങൾക്ക് ഡെവലപ്പർ ഉത്തരവാദിയല്ല.", "രണ്ട്: സാമ്പത്തിക, ബിസിനസ് അല്ലെങ്കിൽ ആരോഗ്യ നഷ്ടങ്ങൾക്ക് ആപ്പിന് ഉത്തരവാദിത്തമില്ല."),
                ConsentCheckboxClause(3, "DIRECT_VERIFY", "🤝", "നേരിട്ടുള്ള പരിശോധന എന്റെ ഉത്തരവാദിത്തം", "സാധനത്തിന്റെ ഗുണമേന്മ, വെജ്/നോൺ-വെജ്, തൂക്കം, വില, പണം എന്നിവ ഞാൻ നേരിട്ട് പരിശോധിച്ച് ഉറപ്പുവരുത്തും.", "മൂന്ന്: ഗുണമേന്മ, തൂക്കം, വില, പണം എന്നിവ ഞാൻ നേരിട്ട് പരിശോധിച്ച് ഉറപ്പുവരുത്തും."),
                ConsentCheckboxClause(4, "REFERENCE_ONLY", "ℹ️", "പൊതുവായ വിവരങ്ങൾ മാത്രം", "പട്ടിക പേരുകൾ, ശുദ്ധി ഫിൽട്ടറുകൾ, GI, ഔഷധ വിവരങ്ങൾ പൊതുവായ അറിവിന് മാത്രം — സർട്ടിഫിക്കറ്റോ വൈദ്യോപദേശമോ അല്ല.", "നാല്: പട്ടികയും ഔഷധ വിവരങ്ങളും പൊതുവായ അറിവിന് മാത്രമാണ്, വൈദ്യോപദേശമല്ല."),
                ConsentCheckboxClause(5, "PRIVACY_LAWFUL_AGE", "🔒", "എന്റെ ഫോണിൽ മാത്രം ഡാറ്റ & നിയമപരമായ ഉപയോഗം", "എന്റെ ഡാറ്റ എന്റെ ഫോണിൽ മാത്രമാണ് (സെർവർ ഇല്ല). ഞാൻ 18+ (അല്ലെങ്കിൽ രക്ഷിതാവിനൊപ്പം) നിയമപരമായി ഉപയോഗിക്കും.", "അഞ്ച്: എന്റെ ഡാറ്റ എന്റെ ഫോണിൽ മാത്രമാണ്. നിയമപരമായി മാത്രം ഉപയോഗിക്കും.")
            )
        ),
        "hi" to ConsentLanguagePack(
            langCode = "hi",
            screenTitle = "अनिवार्य उपयोगकर्ता सहमति",
            screenSubtitle = "आगे बढ़ने के लिए नीचे दिए सभी 5 बॉक्स टिक करें",
            listenAllButton = "🔊 सब सुनें",
            fullTermsButton = "📄 पूरी शर्तें और गोपनीयता",
            agreeCtaLocked = "सभी 5 बॉक्स टिक करें",
            agreeCtaUnlocked = "✅ सहमत हैं, आगे बढ़ें",
            spokenMasterSummary = "636 मेचेरी 100 प्रतिशत मुफ्त ऑफलाइन जानकारी साझा करने का टूल मात्र है। यह कोई दुकान, ब्रोकर या पेमेंट ऐप नहीं है। सामान की गुणवत्ता, वजन और कीमत की जांच खरीदार और विक्रेता स्वयं सीधे करें। किसी भी नुकसान के लिए ऐप जिम्मेदार नहीं है।",
            checkboxes = listOf(
                ConsentCheckboxClause(1, "DATA_SHARING_ONLY", "📝", "केवल ऑफलाइन जानकारी साझा टूल", "636mecheri 100% मुफ्त ऑफलाइन नोटपैड/QR टूल मात्र है — यह दुकान, ब्रोकर या पेमेंट ऐप नहीं है।", "एक: यह 100 प्रतिशत मुफ्त ऑफलाइन जानकारी साझा करने का टूल मात्र है।"),
                ConsentCheckboxClause(2, "ZERO_LIABILITY", "🛡️", "ऐप की कोई जिम्मेदारी नहीं", "किसी भी पैसे, व्यापार, व्यक्तिगत, स्वास्थ्य, वजन, गुणवत्ता या धोखाधड़ी के नुकसान/लाभ के लिए डेवलपर जिम्मेदार नहीं है।", "दो: किसी भी पैसे, व्यापार या स्वास्थ्य नुकसान के लिए ऐप जिम्मेदार नहीं है।"),
                ConsentCheckboxClause(3, "DIRECT_VERIFY", "🤝", "सीधी जांच मेरी जिम्मेदारी", "सामान की ताजगी, शाकाहारी/मांसाहारी, वजन, कीमत और भुगतान मैं स्वयं सीधे आमने-सामने जांचूंगा।", "तीन: सामान की गुणवत्ता, वजन, कीमत और भुगतान मैं स्वयं सीधे जांचूंगा।"),
                ConsentCheckboxClause(4, "REFERENCE_ONLY", "ℹ️", "केवल सामान्य जानकारी (प्रमाणपत्र नहीं)", "सूची के नाम, शुद्धता फिल्टर, GI और जड़ी-बूटी जानकारी केवल सामान्य संदर्भ हैं — लैब टेस्ट या चिकित्सा सलाह नहीं।", "चार: सूची और जड़ी-बूटी विवरण केवल सामान्य जानकारी हैं, चिकित्सा सलाह या प्रमाणपत्र नहीं।"),
                ConsentCheckboxClause(5, "PRIVACY_LAWFUL_AGE", "🔒", "केवल मेरे फोन में डेटा व कानूनी उपयोग", "मेरा डेटा केवल मेरे फोन में रहता है (कोई सर्वर नहीं)। मेरी उम्र 18+ है (या अभिभावक के साथ) और मैं कानूनन उपयोग करूंगा।", "पांच: मेरा डेटा केवल मेरे फोन में रहता है। मैं इस ऐप का उपयोग कानून के अनुसार ही करूंगा।")
            )
        )
    )

    fun forLang(langCode: String): ConsentLanguagePack =
        BY_LANG[langCode.lowercase()] ?: BY_LANG["en"]!!
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RuralConsentGateScreen(
    langCode: String,
    policyVersion: String = CURRENT_LEGAL_POLICY_VERSION,
    allowBackToLanguage: Boolean = true,
    onBackToLanguage: () -> Unit = {},
    onSpeak: (langCode: String, text: String) -> Unit = { _, _ -> },
    onAllCheckboxesVerified: (verifiedKeys: Set<String>) -> Unit
) {
    val pack = remember(langCode) { RuralConsentPacks.forLang(langCode) }
    val isTamil = pack.langCode == "ta"

    var checkedKeys by remember(langCode, policyVersion) { mutableStateOf(emptySet<String>()) }
    var showFullLegalSheet by remember { mutableStateOf(false) }

    val requiredCount = pack.checkboxes.size
    val checkedCount = checkedKeys.size
    val allVerified = checkedCount == requiredCount &&
        pack.checkboxes.all { it.key in checkedKeys }

    BackHandler(enabled = true) {
        if (allowBackToLanguage) {
            onBackToLanguage()
        }
    }

    Scaffold(
        containerColor = RuralColors.WarmCanvas,
        topBar = {
            Surface(
                color = RuralColors.WarningAmberBg,
                shadowElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = RuralTouch.SpaceLG, vertical = RuralTouch.SpaceMD)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (allowBackToLanguage) {
                            Surface(
                                shape = RuralShapes.Button,
                                color = RuralColors.CanvasWhite,
                                border = BorderStroke(1.5.dp, RuralColors.WarningAmberText),
                                modifier = Modifier
                                    .height(44.dp)
                                    .clickable(role = Role.Button, onClick = onBackToLanguage)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isTamil) "🌐 மொழி மாற்று" else "🌐 Language",
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = RuralColors.WarningAmberText
                                    )
                                }
                            }
                        } else {
                            Surface(
                                shape = RuralShapes.Badge,
                                color = RuralColors.CanvasWhite,
                                border = BorderStroke(1.dp, RuralColors.WarningAmberText)
                            ) {
                                Text(
                                    text = "v$policyVersion",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = RuralColors.WarningAmberText,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RuralShapes.Pill,
                            color = RuralColors.VoiceMicBlue,
                            modifier = Modifier
                                .height(RuralTouch.MinTapTarget)
                                .semantics { contentDescription = pack.listenAllButton }
                                .clickable(role = Role.Button) {
                                    onSpeak(pack.langCode, pack.spokenMasterSummary)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = pack.listenAllButton,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = RuralColors.TextOnDark
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "🛡️ ${pack.screenTitle}",
                        fontSize = 20.sp,
                        lineHeight = 25.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = RuralColors.TextPrimary
                    )
                    Text(
                        text = pack.screenSubtitle,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RuralColors.WarningAmberText,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        },
        bottomBar = {
            Surface(
                color = RuralColors.CanvasWhite,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, RuralColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = RuralTouch.SpaceLG, vertical = RuralTouch.SpaceMD),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isTamil) {
                                "சரிபார்த்தவை: $checkedCount / $requiredCount"
                            } else {
                                "Verified: $checkedCount / $requiredCount"
                            },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (allVerified) RuralColors.RetailPrimary else RuralColors.WarningAmberText
                        )

                        TextButton(
                            onClick = { showFullLegalSheet = true },
                            modifier = Modifier.height(40.dp)
                        ) {
                            Text(
                                text = pack.fullTermsButton,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RuralColors.WholesalePrimary
                            )
                        }
                    }

                    Surface(
                        shape = RuralShapes.Button,
                        color = if (allVerified) RuralColors.RetailPrimary else RuralColors.CardBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(RuralTouch.PrimaryCtaHeight)
                            .clickable(
                                enabled = allVerified,
                                role = Role.Button
                            ) {
                                if (allVerified) {
                                    onAllCheckboxesVerified(checkedKeys)
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (allVerified) {
                                    pack.agreeCtaUnlocked
                                } else {
                                    "${pack.agreeCtaLocked} ($checkedCount/$requiredCount)"
                                },
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (allVerified) RuralColors.TextOnDark else RuralColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                horizontal = RuralTouch.SpaceLG,
                vertical = RuralTouch.SpaceMD
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(pack.checkboxes, key = { it.key }) { clause ->
                val isChecked = clause.key in checkedKeys
                ConsentCheckboxCard(
                    clause = clause,
                    checked = isChecked,
                    onToggle = {
                        checkedKeys = if (isChecked) {
                            checkedKeys - clause.key
                        } else {
                            checkedKeys + clause.key
                        }
                    },
                    onSpeakClause = { onSpeak(pack.langCode, clause.spokenText) }
                )
            }

            item(key = "policy_footer_meta") {
                Text(
                    text = if (isTamil) {
                        "கொள்கை பதிப்பு: $policyVersion • 100% இலவச ஆஃப்லைன் தகவல் பகிர்வுக் கருவி • சேலம், தமிழ்நாடு"
                    } else {
                        "Policy Version: $policyVersion • 100% Free Offline Info-Sharing Tool • Salem, Tamil Nadu, India"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RuralColors.TextSecondary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                )
            }
        }
    }

    if (showFullLegalSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFullLegalSheet = false },
            sheetState = sheetState,
            shape = RuralShapes.Sheet,
            containerColor = RuralColors.CanvasWhite
        ) {
            FullOfflineLegalBottomSheetContent(
                initialTamil = isTamil,
                policyVersion = policyVersion,
                onClose = { showFullLegalSheet = false }
            )
        }
    }
}

@Composable
private fun ConsentCheckboxCard(
    clause: ConsentCheckboxClause,
    checked: Boolean,
    onToggle: () -> Unit,
    onSpeakClause: () -> Unit
) {
    Surface(
        shape = RuralShapes.Card,
        color = if (checked) RuralColors.RetailSoftBg else RuralColors.CardSurface,
        border = BorderStroke(
            width = if (checked) 2.2.dp else 1.5.dp,
            color = if (checked) RuralColors.RetailPrimary else RuralColors.CardBorder
        ),
        shadowElevation = if (checked) 2.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Checkbox, onClick = onToggle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = RuralColors.RetailPrimary,
                    uncheckedColor = RuralColors.TextPrimary,
                    checkmarkColor = RuralColors.TextOnDark
                ),
                modifier = Modifier.size(RuralTouch.MinTapTarget)
            )

            Spacer(modifier = Modifier.width(6.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${clause.icon} ${clause.id}. ${clause.title}",
                    fontSize = 16.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (checked) RuralColors.RetailPrimary else RuralColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = clause.body,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Medium,
                    color = RuralColors.TextPrimary
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RuralShapes.Button,
                color = RuralColors.VoiceMicBlue,
                modifier = Modifier
                    .size(44.dp)
                    .semantics { contentDescription = "Read clause ${clause.id} aloud" }
                    .clickable(role = Role.Button, onClick = onSpeakClause)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "🔊",
                        fontSize = 18.sp,
                        color = RuralColors.TextOnDark
                    )
                }
            }
        }
    }
}

@Composable
fun FullOfflineLegalBottomSheetContent(
    initialTamil: Boolean,
    policyVersion: String = CURRENT_LEGAL_POLICY_VERSION,
    onClose: () -> Unit
) {
    var showTamil by remember { mutableStateOf(initialTamil) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = RuralTouch.SpaceLG)
            .padding(bottom = RuralTouch.SpaceXL)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (showTamil) "📄 விதிமுறைகள் & தனியுரிமை" else "📄 Terms & Privacy Policy",
                style = RuralTypography.SectionHeader
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = RuralShapes.Pill,
                    color = if (showTamil) RuralColors.RetailPrimary else RuralColors.WarmCanvas,
                    border = BorderStroke(1.5.dp, RuralColors.RetailPrimary),
                    modifier = Modifier
                        .height(36.dp)
                        .clickable(role = Role.Tab) { showTamil = true }
                ) {
                    Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "தமிழ்",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (showTamil) RuralColors.TextOnDark else RuralColors.RetailPrimary
                        )
                    }
                }
                Surface(
                    shape = RuralShapes.Pill,
                    color = if (!showTamil) RuralColors.WholesalePrimary else RuralColors.WarmCanvas,
                    border = BorderStroke(1.5.dp, RuralColors.WholesalePrimary),
                    modifier = Modifier
                        .height(36.dp)
                        .clickable(role = Role.Tab) { showTamil = false }
                ) {
                    Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "English",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (!showTamil) RuralColors.TextOnDark else RuralColors.WholesalePrimary
                        )
                    }
                }
            }
        }

        Text(
            text = "com.mecheri636.offline • Policy v$policyVersion",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = RuralColors.TextSecondary,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
        )

        HorizontalDivider(color = RuralColors.CardBorder)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (showTamil) {
                LegalParagraph("1. ஆஃப்லைன் தகவல் பகிர்வுக் கருவி மட்டுமே", "636mecheri வாழ்நாள் முழுவதும் 100% இலவசமான, இணையம் இல்லாமல் இயங்கும் டிஜிட்டல் குறிப்பேடு (Notepad) & QR கருவி மட்டுமே. இது கடை, தரகர், டெலிவரி நிறுவனம், வங்கி அல்லது பணம் வாங்கும் செயலி அல்ல.")
                LegalParagraph("2. முழுப் பொறுப்புத் துறப்பு (Zero Liability)", "இந்தச் செயலி 'உள்ளபடியே' (AS IS) வழங்கப்படுகிறது. பண இழப்பு, தொழில் நஷ்டம், லாபம், கடன் பாக்கி, உணவுத் தரம், கலப்படம், ஒவ்வாமை, எடை குறைவு, சைவம்/அசைவம் தவறு, FSSAI/GST விதிகள் அல்லது ஏமாற்றத்தால் ஏற்படும் எந்தப் பாதிப்புக்கும் செயலியை உருவாக்கியவருக்கு எவ்விதப் பொறுப்பும் இல்லை.")
                LegalParagraph("3. நேரடிச் சரிபார்ப்பு கடமை", "QR அல்லது WhatsApp மூலம் பகிரப்படும் பட்டியல் ஒரு சாதாரண தகவல் குறிப்பு மட்டுமே (சட்ட ஒப்பந்தமோ வரி பில்லோ அல்ல). வாங்குபவரும் விற்பவரும் பொருளின் தரம், எடை, சைவம்/அசைவம் மற்றும் விலையை நேரடியாகப் பார்த்து உறுதி செய்ய வேண்டும்.")
                LegalParagraph("4. பொதுப் பட்டியல் & மூலிகை துறப்பு", "பட்டியல் பெயர்கள், ORG1 மூலப்பொருள் தகவல்கள், வடிகட்டிகள், GI குறிப்புகள் மற்றும் சித்த/மூலிகை உணவுப் பெயர்கள் பொதுவான அறிமுகத் தகவல் மட்டுமே — ஆய்வகச் சான்றிதழோ மருத்துவ ஆலோசனையோ அல்ல.")
                LegalParagraph("5. 100% ஆஃப்லைன் தனியுரிமை (DPDPA 2023)", "இந்தச் செயலிக்கு இணைய அனுமதி இல்லை; சர்வர் இல்லை; விளம்பரம்/கண்காணிப்பு இல்லை. உங்கள் தரவு உங்கள் போனில் மட்டுமே இருக்கும். கேமரா (QR) மற்றும் மைக் (குரல் தேடல்) அந்த பட்டனை அழுத்தும்போது மட்டுமே தற்காலிகமாகப் பயன்படுத்தப்படும். 1 தட்டில் அனைத்துத் தரவையும் நிரந்தரமாக அழிக்கலாம்.")
                LegalParagraph("6. வயது, சட்டப் பயன்பாடு & நீதிமன்ற வரம்பு", "18 வயதுக்குட்பட்டோர் பெற்றோர்/பாதுகாவலர் மேற்பார்வையில் மட்டுமே பயன்படுத்த வேண்டும். வாங்குபவர்–விற்பவர் தகராறுகள் அவர்களுக்குள் மட்டுமே தீர்க்கப்பட வேண்டும். சட்ட வரம்பு: சேலம், தமிழ்நாடு, இந்தியா.")
            } else {
                LegalParagraph("1. Pure Offline Data-Sharing Tool Only", "636mecheri is a 100% free-forever, offline digital notepad and QR/text formatting utility. It is NOT a shop, seller, buyer, broker, e-commerce marketplace, Food Business Operator (FBO), delivery service, or payment platform.")
                LegalParagraph("2. Complete Zero-Liability & 'AS IS' Disclaimer", "Provided strictly 'AS IS' without any warranty. The developer has ZERO responsibility or liability for any financial, business, personal, health, food spoilage, allergen, Veg/Non-Veg, weight, pricing, Udhaar/credit, tax/GST, FSSAI, Legal Metrology, or fraud loss or gain.")
                LegalParagraph("3. Mandatory Direct Verification Duty", "Any QR code or WhatsApp text created in 636mecheri is an informal draft note only — NOT a binding contract, tax invoice, or payment receipt. Buyers and sellers must directly verify quality, ingredients, weight, and final price face-to-face.")
                LegalParagraph("4. Catalog Reference & Non-Medical Disclaimer", "Bundled product names, ORG1 origins, purity filters, extraction ratios, GI notes, and Siddha/traditional herb listings are general static educational references only — NOT lab tests, FSSAI/GI certifications, or medical advice.")
                LegalParagraph("5. 100% Offline Zero-Collection Privacy (DPDPA 2023)", "636mecheri has zero internet permission, zero servers, zero ads, and zero trackers. Zero personal data is collected or transmitted to the developer. Camera (QR) and Microphone (offline voice search) run strictly in transient RAM when tapped. You can permanently erase all local data in 1 tap or by uninstalling.")
                LegalParagraph("6. Lawful Use, Age & Governing Jurisdiction", "Use strictly for lawful local data sharing. Users under 18 require parent/guardian supervision. Any transaction dispute is strictly between physical buyer and physical seller alone. Governed by Indian law; jurisdiction: Salem, Tamil Nadu, India.")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Surface(
            shape = RuralShapes.Button,
            color = RuralColors.RetailPrimary,
            modifier = Modifier
                .fillMaxWidth()
                .height(RuralTouch.MinTapTarget)
                .clickable(role = Role.Button, onClick = onClose)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = if (showTamil) "மூடு (Close)" else "Close",
                    style = RuralTypography.PrimaryCtaLabel
                )
            }
        }
    }
}

@Composable
private fun LegalParagraph(heading: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = heading,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = RuralColors.RetailPrimary
        )
        Text(
            text = body,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = RuralColors.TextPrimary
        )
    }
}
