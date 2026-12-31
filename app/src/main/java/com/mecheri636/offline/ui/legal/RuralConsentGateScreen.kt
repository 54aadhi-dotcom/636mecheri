package com.mecheri636.offline.ui.legal

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.legal.CURRENT_LEGAL_POLICY_VERSION
import com.mecheri636.offline.ui.theme.RuralColors
import com.mecheri636.offline.ui.theme.RuralShapes
import com.mecheri636.offline.ui.theme.RuralTouch
import com.mecheri636.offline.ui.theme.RuralTypography
import com.mecheri636.offline.ui.theme.rememberAdaptiveLayout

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
        "mr" to ConsentLanguagePack(
            langCode = "mr",
            screenTitle = "अनिवार्य वापरकर्ता संमती",
            screenSubtitle = "पुढे जाण्यासाठी खालील सर्व 5 बॉक्स वाचा किंवा ऐका आणि टिक करा",
            listenAllButton = "🔊 सर्व ऐका",
            fullTermsButton = "📄 पूर्ण अटी आणि गोपनीयता",
            agreeCtaLocked = "सर्व 5 बॉक्स टिक करा",
            agreeCtaUnlocked = "✅ सहमत आहे आणि पुढे जा",
            spokenMasterSummary = "636 मेचेरी हे 100 टक्के मोफत ऑफलाइन माहिती शेअरिंग साधन आहे. हे दुकान, दलाल किंवा पेमेंट अ‍ॅप नाही. वस्तूची गुणवत्ता, वजन, शाकाहारी किंवा मांसाहारी स्थिती आणि किंमत ग्राहक आणि दुकानदाराने स्वतः तपासावी. कोणत्याही आर्थिक किंवा आरोग्य नुकसानास अ‍ॅप जबाबदार नाही.",
            checkboxes = listOf(
                ConsentCheckboxClause(1, "DATA_SHARING_ONLY", "📝", "फक्त ऑफलाइन माहिती शेअरिंग साधन", "636मेचेरी हे 100% मोफत ऑफलाइन नोटपॅड आणि क्यूआर साधन आहे — हे दुकान, दलाल किंवा पेमेंट अ‍ॅप नाही.", "एक: हे 100 टक्के मोफत ऑफलाइन नोटपॅड आणि क्यूआर साधन आहे. हे दुकान किंवा पेमेंट अ‍ॅप नाही."),
                ConsentCheckboxClause(2, "ZERO_LIABILITY", "🛡️", "अ‍ॅपची कोणतीही जबाबदारी नाही", "कोणत्याही आर्थिक, व्यवसाय, वैयक्तिक, आरोग्य, वजन, गुणवत्ता किंवा फसवणूक नुकसानास किंवा फायद्यास विकसक जबाबदार नाही.", "दोन: कोणत्याही आर्थिक, व्यवसाय, आरोग्य, वजन किंवा गुणवत्ता नुकसानास अ‍ॅप जबाबदार नाही."),
                ConsentCheckboxClause(3, "DIRECT_VERIFY", "🤝", "थेट समोरासमोर तपासणी माझी जबाबदारी", "ग्राहक किंवा दुकानदार म्हणून मी स्वतः ताजेपणा, शाकाहारी-मांसाहारी स्थिती, वजन, दर आणि पेमेंट तपासेन.", "तीन: ग्राहक किंवा दुकानदार म्हणून मी स्वतः गुणवत्ता, वजन, दर आणि पेमेंट समोरासमोर तपासेन."),
                ConsentCheckboxClause(4, "REFERENCE_ONLY", "ℹ️", "फक्त सामान्य माहिती (प्रमाणपत्र नाही)", "यादीतील नावे, शुद्धता फिल्टर आणि औषधी वनस्पती माहिती फक्त संदर्भासाठी आहे — वैद्यकीय सल्ला किंवा प्रमाणपत्र नाही.", "चार: यादीतील नावे आणि वनस्पती माहिती फक्त सामान्य संदर्भासाठी आहे, वैद्यकीय सल्ला किंवा प्रमाणपत्र नाही."),
                ConsentCheckboxClause(5, "PRIVACY_LAWFUL_AGE", "🔒", "फक्त माझ्या फोनमध्ये डेटा आणि कायदेशीर वापर", "माझा डेटा फक्त माझ्या फोनमध्ये राहतो (सर्व्हर नाही). माझे वय 18+ आहे (किंवा पालकांसोबत) आणि मी कायदेशीर वापर करेन.", "पाच: माझा डेटा फक्त माझ्या फोनमध्ये राहतो. मी कायदेशीरपणे हे अ‍ॅप वापरेन.")
            )
        ),
        "gu" to ConsentLanguagePack(
            langCode = "gu",
            screenTitle = "ફરજિયાત વપરાશકર્તા સંમતિ",
            screenSubtitle = "આગળ વધવા માટે નીચેના તમામ 5 બોક્સ વાંચો અથવા સાંભળો અને ટિક કરો",
            listenAllButton = "🔊 બધું સાંભળો",
            fullTermsButton = "📄 સંપૂર્ણ નિયમો અને ગોપનીયતા",
            agreeCtaLocked = "બધા 5 બોક્સ ટિક કરો",
            agreeCtaUnlocked = "✅ સંમત છું અને આગળ વધો",
            spokenMasterSummary = "636 મેચેરી 100 ટકા મફત ઓફલાઇન માહિતી શેર કરવાનું સાધન છે. આ દુકાન, દલાલ કે પેમેન્ટ એપ નથી. ગુણવત્તા, વજન, શાકાહારી કે માંસાહારી સ્થિતિ અને ભાવ ગ્રાહક અને દુકાનદારે જાતે ચકાસવા. કોઈપણ આર્થિક કે આરોગ્ય નુકસાન માટે એપ જવાબદાર નથી.",
            checkboxes = listOf(
                ConsentCheckboxClause(1, "DATA_SHARING_ONLY", "📝", "માત્ર ઓફલાઇન માહિતી શેરિંગ સાધન", "636મેચેરી 100% મફત ઓફલાઇન નોટપેડ અને ક્યુઆર સાધન છે — આ દુકાન, દલાલ કે પેમેન્ટ એપ નથી.", "એક: આ 100 ટકા મફત ઓફલાઇન નોટપેડ અને ક્યુઆર સાધન છે. આ દુકાન કે પેમેન્ટ એપ નથી."),
                ConsentCheckboxClause(2, "ZERO_LIABILITY", "🛡️", "એપની કોઈ જવાબદારી નથી", "કોઈપણ આર્થિક, વ્યવસાયિક, વ્યક્તિગત, આરોગ્ય, વજન, ગુણવત્તા કે છેતરપિંડીના નુકસાન કે લાભ માટે ડેવલપર જવાબદાર નથી.", "બે: કોઈપણ આર્થિક, વ્યવસાયિક કે આરોગ્ય નુકસાન માટે એપ જવાબદાર નથી."),
                ConsentCheckboxClause(3, "DIRECT_VERIFY", "🤝", "સીધી રૂબરૂ ચકાસણી મારી જવાબદારી", "ગ્રાહક કે દુકાનદાર તરીકે હું જાતે તાજગી, શાકાહારી-માંસાહારી, વજન, ભાવ અને ચુકવણી ચકાસીશ.", "ત્રણ: હું જાતે ગુણવત્તા, વજન, ભાવ અને ચુકવણી રૂબરૂ ચકાસીશ."),
                ConsentCheckboxClause(4, "REFERENCE_ONLY", "ℹ️", "માત્ર સામાન્ય માહિતી (પ્રમાણપત્ર નથી)", "યાદીના નામો, શુદ્ધતા ફિલ્ટર અને આયુર્વેદિક નોંધો માત્ર સામાન્ય માહિતી છે — તબીબી સલાહ કે પ્રમાણપત્ર નથી.", "ચાર: યાદીના નામો અને વનસ્પતિ માહિતી માત્ર સામાન્ય સંદર્ભ છે, તબીબી સલાહ નથી."),
                ConsentCheckboxClause(5, "PRIVACY_LAWFUL_AGE", "🔒", "માત્ર મારા ફોનમાં ડેટા અને કાયદેસર ઉપયોગ", "મારો ડેટા માત્ર મારા ફોનમાં જ રહે છે (કોઈ સર્વર નથી). હું 18+ છું (અથવા વાલી સાથે) અને કાયદેસર ઉપયોગ કરીશ.", "પાંચ: મારો ડેટા માત્ર મારા ફોનમાં રહે છે. હું કાયદેસર રીતે એપ વાપરીશ.")
            )
        ),
        "bn" to ConsentLanguagePack(
            langCode = "bn",
            screenTitle = "বাধ্যতামূলক ব্যবহারকারী সম্মতি",
            screenSubtitle = "এগিয়ে যেতে নিচের ৫টি বক্স পড়ুন বা শুনুন এবং টিক দিন",
            listenAllButton = "🔊 সব শুনুন",
            fullTermsButton = "📄 সম্পূর্ণ শর্তাবলী ও গোপনীয়তা",
            agreeCtaLocked = "সব ৫টি বক্স টিক দিন",
            agreeCtaUnlocked = "✅ সম্মত ও এগিয়ে যান",
            spokenMasterSummary = "636 মেচেরি একটি ১০০ শতাংশ বিনামূল্যের অফলাইন তথ্য বিনিময় মাধ্যম মাত্র। এটি কোনো দোকান বা পেমেন্ট অ্যাপ নয়। মান, ওজন, নিরামিষ বা আমিষ এবং দাম ক্রেতা ও বিক্রেতাকে সরাসরি যাচাই করতে হবে। কোনো আর্থিক বা স্বাস্থ্য ক্ষতির জন্য অ্যাপ দায়ী নয়।",
            checkboxes = listOf(
                ConsentCheckboxClause(1, "DATA_SHARING_ONLY", "📝", "শুধুমাত্র অফলাইন তথ্য শেয়ারিং টুল", "636মেচেরি একটি ১০০% বিনামূল্যের অফলাইন নোটপ্যাড ও কিউআর টুল মাত্র — এটি দোকান, দালাল বা পেমেন্ট অ্যাপ নয়।", "এক: এটি ১০০ শতাংশ বিনামূল্যের অফলাইন নোটপ্যাড ও কিউআর টুল মাত্র, কোনো দোকান বা পেমেন্ট অ্যাপ নয়।"),
                ConsentCheckboxClause(2, "ZERO_LIABILITY", "🛡️", "অ্যাপের কোনো দায়বদ্ধতা নেই", "কোনো আর্থিক, ব্যবসায়িক, ব্যক্তিগত, স্বাস্থ্য, ওজন, মান বা প্রতারণাজনিত ক্ষতি বা লাভের জন্য নির্মাতা দায়ী নন।", "দুই: কোনো আর্থিক, ব্যবসায়িক বা স্বাস্থ্য ক্ষতির জন্য অ্যাপের কোনো দায় নেই।"),
                ConsentCheckboxClause(3, "DIRECT_VERIFY", "🤝", "সরাসরি মুখোমুখি যাচাই আমার দায়িত্ব", "ক্রেতা বা বিক্রেতা হিসেবে আমি নিজে পণ্যের মান, নিরামিষ-আমিষ, ওজন, দাম ও লেনদেন সরাসরি যাচাই করব।", "তিন: আমি নিজেই পণ্যের মান, ওজন, দাম ও লেনদেন সরাসরি যাচাই করব।"),
                ConsentCheckboxClause(4, "REFERENCE_ONLY", "ℹ️", "শুধুমাত্র সাধারণ তথ্য (সনদ নয়)", "তালিকার নাম, শুদ্ধতা ফিল্টার ও ভেষজ তথ্য শুধুমাত্র সাধারণ তথ্য — এটি ল্যাব পরীক্ষা বা চিকিৎসা পরামর্শ নয়।", "চার: তালিকার নাম ও ভেষজ তথ্য শুধুমাত্র সাধারণ তথ্য, চিকিৎসা পরামর্শ বা সনদ নয়।"),
                ConsentCheckboxClause(5, "PRIVACY_LAWFUL_AGE", "🔒", "শুধু আমার ফোনে তথ্য ও আইনসম্মত ব্যবহার", "আমার সব তথ্য শুধু আমার ফোনেই থাকে (সার্ভার নেই)। আমার বয়স ১৮+ (অথবা অভিভাবকের সাথে) এবং আইন মেনে ব্যবহার করব।", "পাঁচ: আমার তথ্য শুধু আমার ফোনেই থাকে এবং আমি আইনসম্মতভাবে অ্যাপটি ব্যবহার করব।")
            )
        ),
        "or" to ConsentLanguagePack(
            langCode = "or",
            screenTitle = "ବାଧ୍ୟତାମୂଳକ ବ୍ୟବହାରକାରୀ ସମ୍ମତି",
            screenSubtitle = "ଆଗକୁ ବଢ଼ିବାକୁ ତଳେ ଥିବା 5ଟି ବାକ୍ସ ପଢ଼ନ୍ତୁ କିମ୍ବା ଶୁଣନ୍ତୁ ଓ ଟିକ୍ କରନ୍ତୁ",
            listenAllButton = "🔊 ସବୁ ଶୁଣନ୍ତୁ",
            fullTermsButton = "📄 ସମ୍ପୂର୍ଣ୍ଣ ନିୟମ ଓ ଗୋପନୀୟତା",
            agreeCtaLocked = "ସବୁ 5ଟି ବାକ୍ସ ଟିକ୍ କରନ୍ତୁ",
            agreeCtaUnlocked = "✅ ସମ୍ମତ ଓ ଆଗକୁ ବଢ଼ନ୍ତୁ",
            spokenMasterSummary = "636 ମେଚେରୀ ଏକ 100 ପ୍ରତିଶତ ମାଗଣା ଅଫଲାଇନ୍ ତଥ୍ୟ ବିନିମୟ ସାଧନ ମାତ୍ର। ଏହା କୌଣସି ଦୋକାନ କିମ୍ବା ପେମେଣ୍ଟ ଆପ୍ ନୁହେଁ। ଗୁଣବତ୍ତା, ଓଜନ ଏବଂ ଦର କ୍ରେତା ଓ ବିକ୍ରେତା ସିଧାସଳଖ ଯାଞ୍ଚ କରିବେ। କୌଣସି ଆର୍ଥିକ ବା ସ୍ୱାସ୍ଥ୍ୟ କ୍ଷତି ପାଇଁ ଆପ୍ ଦାୟୀ ନୁହେଁ।",
            checkboxes = listOf(
                ConsentCheckboxClause(1, "DATA_SHARING_ONLY", "📝", "କେବଳ ଅଫଲାଇନ୍ ତଥ୍ୟ ବିନିମୟ ସାଧନ", "636ମେଚେରୀ 100% ମାଗଣା ଅଫଲାଇନ୍ ନୋଟପ୍ୟାଡ୍ ଓ କ୍ୟୁଆର୍ ସାଧନ ମାତ୍ର — ଏହା ଦୋକାନ, ଦଲାଲ କିମ୍ବା ପେମେଣ୍ଟ ଆପ୍ ନୁହେଁ।", "ଏକ: ଏହା 100 ପ୍ରତିଶତ ମାଗଣା ଅଫଲାଇନ୍ ନୋଟପ୍ୟାଡ୍ ଓ କ୍ୟୁଆର୍ ସାଧନ ମାତ୍ର।"),
                ConsentCheckboxClause(2, "ZERO_LIABILITY", "🛡️", "ଆପ୍‌ର କୌଣସି ଦାୟିତ୍ୱ ନାହିଁ", "କୌଣସି ଆର୍ଥିକ, ବ୍ୟବସାୟିକ, ବ୍ୟକ୍ତିଗତ, ସ୍ୱାସ୍ଥ୍ୟ, ଓଜନ କିମ୍ବା ଗୁଣବତ୍ତା କ୍ଷତି/ଲାଭ ପାଇଁ ନିର୍ମାତା ଦାୟୀ ନୁହଁନ୍ତି।", "ଦୁଇ: କୌଣସି ଆର୍ଥିକ, ବ୍ୟବସାୟିକ ବା ସ୍ୱାସ୍ଥ୍ୟ କ୍ଷତି ପାଇଁ ଆପ୍ ଦାୟୀ ନୁହେଁ।"),
                ConsentCheckboxClause(3, "DIRECT_VERIFY", "🤝", "ସିଧାସଳଖ ଯାଞ୍ଚ ମୋର ଦାୟିତ୍ୱ", "କ୍ରେତା ବା ବିକ୍ରେତା ଭାବରେ ମୁଁ ନିଜେ ସତେଜତା, ନିରାମିଷ-ଆମିଷ, ଓଜନ, ଦର ଓ ପେମେଣ୍ଟ ଯାଞ୍ଚ କରିବି।", "ତିନି: ମୁଁ ନିଜେ ଗୁଣବତ୍ତା, ଓଜନ, ଦର ଓ ପେମେଣ୍ଟ ସିଧାସଳଖ ଯାଞ୍ଚ କରିବି।"),
                ConsentCheckboxClause(4, "REFERENCE_ONLY", "ℹ️", "କେବଳ ସାଧାରଣ ସୂଚନା (ପ୍ରମାଣପତ୍ର ନୁହେଁ)", "ତାଲିକା ନାମ, ଶୁଦ୍ଧତା ଫିଲ୍ଟର ଓ ଆୟୁର୍ବେଦିକ ତଥ୍ୟ କେବଳ ସାଧାରଣ ସୂଚନା — ଚିକିତ୍ସା ପରାମର୍ଶ ବା ପ୍ରମାଣପତ୍ର ନୁହେଁ।", "ଚାରି: ତାଲିକା ନାମ ଓ ଔଷଧୀୟ ତଥ୍ୟ କେବଳ ସାଧାରଣ ସୂଚନା, ଚିକିତ୍ସା ପରାମର୍ଶ ନୁହେଁ।"),
                ConsentCheckboxClause(5, "PRIVACY_LAWFUL_AGE", "🔒", "କେବଳ ମୋ ଫୋନ୍‌ରେ ତଥ୍ୟ ଓ ଆଇନସମ୍ମତ ବ୍ୟବହାର", "ମୋ ତଥ୍ୟ କେବଳ ମୋ ଫୋନ୍‌ରେ ରହେ (ସର୍ଭର ନାହିଁ)। ମୁଁ 18+ (କିମ୍ବା ଅଭିଭାବକଙ୍କ ସହ) ଆଇନସମ୍ମତ ଭାବେ ବ୍ୟବହାର କରିବି।", "ପାଞ୍ଚ: ମୋ ତଥ୍ୟ କେବଳ ମୋ ଫୋନ୍‌ରେ ରହେ ଏବଂ ମୁଁ ଆଇନସମ୍ମତ ଭାବେ ବ୍ୟବହାର କରିବି।")
            )
        ),
        "pa" to ConsentLanguagePack(
            langCode = "pa",
            screenTitle = "ਲਾਜ਼ਮੀ ਵਰਤੋਂਕਾਰ ਸਹਿਮਤੀ",
            screenSubtitle = "ਅੱਗੇ ਵਧਣ ਲਈ ਹੇਠਾਂ ਦਿੱਤੇ ਸਾਰੇ 5 ਡੱਬੇ ਪੜ੍ਹੋ ਜਾਂ ਸੁਣੋ ਅਤੇ ਟਿੱਕ ਕਰੋ",
            listenAllButton = "🔊 ਸਭ ਸੁਣੋ",
            fullTermsButton = "📄 ਪੂਰੇ ਨਿਯਮ ਅਤੇ ਗੋਪਨੀਯਤਾ",
            agreeCtaLocked = "ਸਾਰੇ 5 ਡੱਬੇ ਟਿੱਕ ਕਰੋ",
            agreeCtaUnlocked = "✅ ਸਹਿਮਤ ਹਾਂ ਅਤੇ ਅੱਗੇ ਵਧੋ",
            spokenMasterSummary = "636 ਮੇਚੇਰੀ ਇੱਕ 100 ਫੀਸਦੀ ਮੁਫ਼ਤ ਆਫ਼ਲਾਈਨ ਜਾਣਕਾਰੀ ਸਾਂਝਾ ਕਰਨ ਵਾਲਾ ਸਾਧਨ ਹੈ। ਇਹ ਕੋਈ ਦੁਕਾਨ ਜਾਂ ਭੁਗਤਾਨ ਐਪ ਨਹੀਂ ਹੈ। ਗੁਣਵੱਤਾ, ਵਜ਼ਨ, ਸ਼ਾਕਾਹਾਰੀ ਜਾਂ ਮਾਸਾਹਾਰੀ ਅਤੇ ਕੀਮਤ ਖਰੀਦਦਾਰ ਅਤੇ ਦੁਕਾਨਦਾਰ ਖੁਦ ਜਾਂਚਣਗੇ। ਕਿਸੇ ਵੀ ਵਿੱਤੀ ਜਾਂ ਸਿਹਤ ਨੁਕਸਾਨ ਲਈ ਐਪ ਜ਼ਿੰਮੇਵਾਰ ਨਹੀਂ ਹੈ।",
            checkboxes = listOf(
                ConsentCheckboxClause(1, "DATA_SHARING_ONLY", "📝", "ਸਿਰਫ਼ ਆਫ਼ਲਾਈਨ ਜਾਣਕਾਰੀ ਸਾਂਝਾ ਸਾਧਨ", "636ਮੇਚੇਰੀ 100% ਮੁਫ਼ਤ ਆਫ਼ਲਾਈਨ ਨੋਟਪੈਡ ਅਤੇ ਕਿਊਆਰ ਸਾਧਨ ਹੈ — ਇਹ ਦੁਕਾਨ, ਦਲਾਲ ਜਾਂ ਭੁਗਤਾਨ ਐਪ ਨਹੀਂ ਹੈ।", "ਇੱਕ: ਇਹ 100 ਫੀਸਦੀ ਮੁਫ਼ਤ ਆਫ਼ਲਾਈਨ ਨੋਟਪੈਡ ਅਤੇ ਕਿਊਆਰ ਸਾਧਨ ਹੈ, ਕੋਈ ਦੁਕਾਨ ਜਾਂ ਭੁਗਤਾਨ ਐਪ ਨਹੀਂ।"),
                ConsentCheckboxClause(2, "ZERO_LIABILITY", "🛡️", "ਐਪ ਦੀ ਕੋਈ ਜ਼ਿੰਮੇਵਾਰੀ ਨਹੀਂ", "ਕਿਸੇ ਵੀ ਵਿੱਤੀ, ਵਪਾਰਕ, ਨਿੱਜੀ, ਸਿਹਤ, ਵਜ਼ਨ, ਗੁਣਵੱਤਾ ਜਾਂ ਧੋਖਾਧੜੀ ਦੇ ਨੁਕਸਾਨ ਜਾਂ ਲਾਭ ਲਈ ਡਿਵੈਲਪਰ ਜ਼ਿੰਮੇਵਾਰ ਨਹੀਂ ਹੈ।", "ਦੋ: ਕਿਸੇ ਵੀ ਵਿੱਤੀ, ਵਪਾਰਕ ਜਾਂ ਸਿਹਤ ਨੁਕਸਾਨ ਲਈ ਐਪ ਦੀ ਕੋਈ ਜ਼ਿੰਮੇਵਾਰੀ ਨਹੀਂ ਹੈ।"),
                ConsentCheckboxClause(3, "DIRECT_VERIFY", "🤝", "ਸਿੱਧੀ ਆਹਮੋ-ਸਾਹਮਣੇ ਜਾਂਚ ਮੇਰੀ ਜ਼ਿੰਮੇਵਾਰੀ", "ਖਰੀਦਦਾਰ ਜਾਂ ਦੁਕਾਨਦਾਰ ਵਜੋਂ ਮੈਂ ਖੁਦ ਤਾਜ਼ਗੀ, ਸ਼ਾਕਾਹਾਰੀ-ਮਾਸਾਹਾਰੀ, ਵਜ਼ਨ, ਰੇਟ ਅਤੇ ਭੁਗਤਾਨ ਦੀ ਜਾਂਚ ਕਰਾਂਗਾ।", "ਤਿੰਨ: ਮੈਂ ਖੁਦ ਗੁਣਵੱਤਾ, ਵਜ਼ਨ, ਰੇਟ ਅਤੇ ਭੁਗਤਾਨ ਦੀ ਸਿੱਧੀ ਜਾਂਚ ਕਰਾਂਗਾ।"),
                ConsentCheckboxClause(4, "REFERENCE_ONLY", "ℹ️", "ਸਿਰਫ਼ ਆਮ ਜਾਣਕਾਰੀ (ਸਰਟੀਫਿਕੇਟ ਨਹੀਂ)", "ਸੂਚੀ ਦੇ ਨਾਮ, ਸ਼ੁੱਧਤਾ ਫਿਲਟਰ ਅਤੇ ਜੜੀ-ਬੂਟੀ ਜਾਣਕਾਰੀ ਸਿਰਫ਼ ਆਮ ਹਵਾਲੇ ਲਈ ਹੈ — ਡਾਕਟਰੀ ਸਲਾਹ ਜਾਂ ਸਰਟੀਫਿਕੇਟ ਨਹੀਂ।", "ਚਾਰ: ਸੂਚੀ ਦੇ ਨਾਮ ਅਤੇ ਜੜੀ-ਬੂਟੀ ਜਾਣਕਾਰੀ ਸਿਰਫ਼ ਆਮ ਜਾਣਕਾਰੀ ਹੈ, ਡਾਕਟਰੀ ਸਲਾਹ ਨਹੀਂ।"),
                ConsentCheckboxClause(5, "PRIVACY_LAWFUL_AGE", "🔒", "ਸਿਰਫ਼ ਮੇਰੇ ਫ਼ੋਨ ਵਿੱਚ ਡੇਟਾ ਅਤੇ ਕਾਨੂੰਨੀ ਵਰਤੋਂ", "ਮੇਰਾ ਡੇਟਾ ਸਿਰਫ਼ ਮੇਰੇ ਫ਼ੋਨ ਵਿੱਚ ਰਹਿੰਦਾ ਹੈ (ਕੋਈ ਸਰਵਰ ਨਹੀਂ)। ਮੈਂ 18+ ਹਾਂ (ਜਾਂ ਮਾਪਿਆਂ ਨਾਲ) ਅਤੇ ਕਾਨੂੰਨੀ ਵਰਤੋਂ ਕਰਾਂਗਾ।", "ਪੰਜ: ਮੇਰਾ ਡੇਟਾ ਸਿਰਫ਼ ਮੇਰੇ ਫ਼ੋਨ ਵਿੱਚ ਰਹਿੰਦਾ ਹੈ ਅਤੇ ਮੈਂ ਕਾਨੂੰਨੀ ਢੰਗ ਨਾਲ ਵਰਤੋਂ ਕਰਾਂਗਾ।")
            )
        ),
        "ur" to ConsentLanguagePack(
            langCode = "ur",
            screenTitle = "لازمی صارف معاہدہ",
            screenSubtitle = "آگے بڑھنے کے لیے نیچے دیے گئے تمام 5 خانے پڑھیں یا سنیں اور ٹک کریں",
            listenAllButton = "🔊 سب سنیں",
            fullTermsButton = "📄 مکمل شرائط اور رازداری",
            agreeCtaLocked = "تمام 5 خانے ٹک کریں",
            agreeCtaUnlocked = "✅ میں متفق ہوں اور آگے بڑھیں",
            spokenMasterSummary = "636 میچیری ایک 100 فیصد مفت آف لائن معلومات بانٹنے کا آلہ ہے۔ یہ کوئی دکان یا ادائیگی کی ایپ نہیں ہے۔ معیار، وزن، سبزی خور یا گوشت اور قیمت کی تصدیق خریدار اور دکاندار خود روبرو کریں۔ کسی بھی مالی یا صحت کے نقصان کی ذمہ داری ایپ پر نہیں ہے۔",
            checkboxes = listOf(
                ConsentCheckboxClause(1, "DATA_SHARING_ONLY", "📝", "صرف آف لائن معلومات کا آلہ", "636میچیری صرف 100% مفت آف لائن نوٹ پیڈ اور کیو آر آلہ ہے — یہ دکان، بروکر یا ادائیگی کی ایپ نہیں ہے۔", "ایک: یہ صرف 100 فیصد مفت آف لائن نوٹ پیڈ اور کیو آر آلہ ہے، کوئی دکان یا ادائیگی کی ایپ نہیں۔"),
                ConsentCheckboxClause(2, "ZERO_LIABILITY", "🛡️", "ایپ کی کوئی ذمہ داری نہیں", "کسی بھی مالی، کاروباری، ذاتی، صحت، وزن، معیار یا دھوکہ دہی کے نقصان یا فائدے کے لیے ڈویلپر ذمہ دار نہیں ہے۔", "دو: کسی بھی مالی، کاروباری یا صحت کے نقصان کی ذمہ داری ایپ پر نہیں ہے۔"),
                ConsentCheckboxClause(3, "DIRECT_VERIFY", "🤝", "براہِ راست روبرو تصدیق میری ذمہ داری", "خریدار یا دکاندار کے طور پر میں خود تازگی، سبزی خور یا گوشت، وزن، قیمت اور ادائیگی کی تصدیق کروں گا۔", "تین: میں خود معیار، وزن، قیمت اور ادائیگی کی براہِ راست تصدیق کروں گا۔"),
                ConsentCheckboxClause(4, "REFERENCE_ONLY", "ℹ️", "صرف عمومی معلومات (سرٹیفکیٹ نہیں)", "فہرست کے نام، خالص پن فلٹر اور جڑی بوٹیوں کی معلومات صرف عمومی حوالے کے لیے ہیں — طبی مشورہ یا سرٹیفکیٹ نہیں۔", "چار: فہرست کے نام اور جڑی بوٹیوں کی معلومات صرف عمومی حوالہ ہیں، طبی مشورہ نہیں۔"),
                ConsentCheckboxClause(5, "PRIVACY_LAWFUL_AGE", "🔒", "صرف میرے فون میں ڈیٹا اور قانونی استعمال", "میرا ڈیٹا صرف میرے فون میں رہتا ہے (کوئی سرور نہیں)۔ میری عمر 18+ ہے (یا سرپرست کے ساتھ) اور میں قانونی استعمال کروں گا۔", "پانچ: میرا ڈیٹا صرف میرے فون میں رہتا ہے اور میں اسے قانونی طور پر استعمال کروں گا۔")
            )
        ),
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
                ConsentCheckboxClause(1, "DATA_SHARING_ONLY", "📝", "தகவல் பகிர்வுக் கருவி மட்டுமே", "636மேச்சேரி 100% இலவச ஆஃப்லைன் குறிப்பேடு மட்டுமே — இது கடை, தரகர் அல்லது பணம் வாங்கும் செயலி அல்ல.", "ஒன்று: இது 100 சதவீதம் இலவச ஆஃப்லைன் தகவல் பகிர்வுக் குறிப்பேடு மட்டுமே. கடை அல்லது பணம் வாங்கும் செயலி அல்ல."),
                ConsentCheckboxClause(2, "ZERO_LIABILITY", "🛡️", "செயலிக்கு எவ்விதப் பொறுப்பும் இல்லை", "பணம், தொழில், தனிப்பட்ட, உடல்நல, எடை, தரம் அல்லது ஏமாற்ற இழப்பு/லாபத்திற்கு செயலி பொறுப்பல்ல.", "இரண்டு: பணம், தொழில், உடல்நலம், எடை, தரம் அல்லது ஏமாற்றத்தால் ஏற்படும் எந்த இழப்புக்கும் லாபத்திற்கும் செயலிக்குப் பொறுப்பு இல்லை."),
                ConsentCheckboxClause(3, "DIRECT_VERIFY", "🤝", "நேரடிச் சரிபார்ப்பு என் பொறுப்பு", "பொருளின் தரம், சைவம்/அசைவம், எடை, விலை மற்றும் பணத்தை நானே நேரடியாகப் பார்த்து உறுதி செய்வேன்.", "மூன்று: பொருளின் தரம், சைவம் அசைவம், எடை, விலை மற்றும் பணத்தை நானே நேரடியாகப் பார்த்து உறுதி செய்வேன்."),
                ConsentCheckboxClause(4, "REFERENCE_ONLY", "ℹ️", "பொதுத் தகவல் மட்டுமே (சான்றிதழ் அல்ல)", "பட்டியல் பெயர்கள், தூய்மை வடிகட்டி, புவிசார் & மூலிகை குறிப்புகள் பொதுத் தகவல் மட்டுமே — மருத்துவ ஆலோசனையோ சான்றோ அல்ல.", "நான்கு: செயலியில் உள்ள பெயர்கள், தூய்மை வடிகட்டி, ஜி ஐ மற்றும் மூலிகை தகவல்கள் பொதுத் தகவல் மட்டுமே. சான்றிதழோ மருத்துவ ஆலோசனையோ அல்ல."),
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
                ConsentCheckboxClause(1, "DATA_SHARING_ONLY", "📝", "సమాచార మార్పిడి సాధనం మాత్రమే", "636మెచేరి 100% ఉచిత ఆఫ్‌లైన్ నోట్‌ప్యాడ్/క్యూఆర్ సాధనం మాత్రమే — ఇది దుకాణం, బ్రోకర్ లేదా పేమెంట్ యాప్ కాదు.", "ఒకటి: ఇది 100 శాతం ఉచిత ఆఫ్‌లైన్ సమాచార మార్పిడి సాధనం మాత్రమే."),
                ConsentCheckboxClause(2, "ZERO_LIABILITY", "🛡️", "యాప్‌కు ఎటువంటి బాధ్యత లేదు", "ఆర్థిక, వ్యాపార, వ్యక్తిగత, ఆరోగ్య, బరువు లేదా నాణ్యత నష్టం/లాభానికి డెవలపర్ బాధ్యులు కారు.", "రెండు: ఏ ఆర్థిక, వ్యాపార లేదా ఆరోగ్య నష్టానికి యాప్ బాధ్యత వహించదు."),
                ConsentCheckboxClause(3, "DIRECT_VERIFY", "🤝", "నేరుగా సరిచూసుకోవడం నా బాధ్యత", "వస్తువు నాణ్యత, వెజ్/నాన్-వెజ్, బరువు, ధర మరియు చెల్లింపును నేనే నేరుగా నిర్ధారించుకుంటాను.", "మూడు: నాణ్యత, బరువు, ధర మరియు చెల్లింపును నేనే నేరుగా సరిచూసుకుంటాను."),
                ConsentCheckboxClause(4, "REFERENCE_ONLY", "ℹ️", "సాధారణ సమాచారం మాత్రమే", "జాబితా పేర్లు, స్వచ్ఛత ఫిల్టర్లు, జిఐ మరియు మూలికా వివరాలు సాధారణ సమాచారం మాత్రమే — వైద్య సలహా లేదా సర్టిఫికెట్ కాదు.", "నాలుగు: జాబితా మరియు మూలికా వివరాలు సాధారణ సమాచారం మాత్రమే, వైద్య సలహా కాదు."),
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
                ConsentCheckboxClause(1, "DATA_SHARING_ONLY", "📝", "ಮಾಹಿತಿ ಹಂಚಿಕೆ ಸಾಧನ ಮಾತ್ರ", "636ಮೆಚೇರಿ 100% ಉಚಿತ ಆಫ್‌ಲೈನ್ ನೋಟ್‌ಪ್ಯಾಡ್/ಕ್ಯೂಆರ್ ಸಾಧನ ಮಾತ್ರ — ಇದು ಅಂಗಡಿ, ದಲ್ಲಾಳಿ ಅಥವಾ ಪಾವತಿ ಆ್ಯಪ್ ಅಲ್ಲ.", "ಒಂದು: ಇದು 100 ಪ್ರತಿಶತ ಉಚಿತ ಆಫ್‌ಲೈನ್ ಮಾಹಿತಿ ಹಂಚಿಕೆ ಸಾಧನ ಮಾತ್ರ."),
                ConsentCheckboxClause(2, "ZERO_LIABILITY", "🛡️", "ಆ್ಯಪ್‌ಗೆ ಯಾವುದೇ ಜವಾಬ್ದಾರಿ ಇಲ್ಲ", "ಹಣಕಾಸು, ವ್ಯಾಪಾರ, ವೈಯಕ್ತಿಕ, ಆರೋಗ್ಯ, ತೂಕ ಅಥವಾ ಗುಣಮಟ್ಟದ ನಷ್ಟ/ಲಾಭಕ್ಕೆ ಡೆವಲಪರ್ ಜವಾಬ್ದಾರರಲ್ಲ.", "ಎರಡು: ಯಾವುದೇ ಹಣ, ವ್ಯಾಪಾರ ಅಥವಾ ಆರೋಗ್ಯ ನಷ್ಟಕ್ಕೆ ಆ್ಯಪ್ ಜವಾಬ್ದಾರವಲ್ಲ."),
                ConsentCheckboxClause(3, "DIRECT_VERIFY", "🤝", "ನೇರ ಪರಿಶೀಲನೆ ನನ್ನ ಜವಾಬ್ದಾರಿ", "ವಸ್ತುವಿನ ಗುಣಮಟ್ಟ, ಸಸ್ಯಾಹಾರಿ/ಮಾಂಸಾಹಾರಿ, ತೂಕ, ಬೆಲೆ ಮತ್ತು ಪಾವತಿಯನ್ನು ನಾನೇ ನೇರವಾಗಿ ಪರಿಶೀಲಿಸುತ್ತೇನೆ.", "ಮೂರು: ಗುಣಮಟ್ಟ, ತೂಕ, ಬೆಲೆ ಮತ್ತು ಪಾವತಿಯನ್ನು ನಾನೇ ನೇರವಾಗಿ ಪರಿಶೀಲಿಸುತ್ತೇನೆ."),
                ConsentCheckboxClause(4, "REFERENCE_ONLY", "ℹ️", "ಸಾಮಾನ್ಯ ಮಾಹಿತಿ ಮಾತ್ರ", "ಪಟ್ಟಿ ಹೆಸರುಗಳು, ಶುದ್ಧತೆ ಫಿಲ್ಟರ್, ಜಿಐ ಮತ್ತು ಗಿಡಮೂಲಿಕೆ ಮಾಹಿತಿ ಸಾಮಾನ್ಯ ಉಲ್ಲೇಖ ಮಾತ್ರ — ಪ್ರಮಾಣಪತ್ರ ಅಥವಾ ವೈದ್ಯಕೀಯ ಸಲಹೆಯಲ್ಲ.", "ನಾಲ್ಕು: ಪಟ್ಟಿ ಮತ್ತು ಗಿಡಮೂಲಿಕೆ ವಿವರಗಳು ಸಾಮಾನ್ಯ ಮಾಹಿತಿ ಮಾತ್ರ, ವೈದ್ಯಕೀಯ ಸಲಹೆಯಲ್ಲ."),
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
                ConsentCheckboxClause(1, "DATA_SHARING_ONLY", "📝", "വിവര കൈമാറ്റ ഉപകരണം മാത്രം", "636മേച്ചേരി 100% സൗജന്യ ഓഫ്‌ലൈൻ നോട്ട്പാഡ്/ക്യുആർ ഉപകരണം മാത്രം — കടയോ ബ്രോക്കറോ പേയ്‌മെന്റ് ആപ്പോ അല്ല.", "ഒന്ന്: ഇത് 100 ശതമാനം സൗജന്യ ഓഫ്‌ലൈൻ വിവര കൈമാറ്റ ഉപകരണം മാത്രമാണ്."),
                ConsentCheckboxClause(2, "ZERO_LIABILITY", "🛡️", "ആപ്പിന് യാതൊരു ഉത്തരവാദിത്തവുമില്ല", "സാമ്പത്തിക, ബിസിനസ്, വ്യക്തിഗത, ആരോഗ്യ, തൂക്ക അല്ലെങ്കിൽ ഗുണനിലവാര നഷ്ട/ലാഭങ്ങൾക്ക് ഡെവലപ്പർ ഉത്തരവാദിയല്ല.", "രണ്ട്: സാമ്പത്തിക, ബിസിനസ് അല്ലെങ്കിൽ ആരോഗ്യ നഷ്ടങ്ങൾക്ക് ആപ്പിന് ഉത്തരവാദിത്തമില്ല."),
                ConsentCheckboxClause(3, "DIRECT_VERIFY", "🤝", "നേരിട്ടുള്ള പരിശോധന എന്റെ ഉത്തരവാദിത്തം", "സാധനത്തിന്റെ ഗുണമേന്മ, വെജ്/നോൺ-വെജ്, തൂക്കം, വില, പണം എന്നിവ ഞാൻ നേരിട്ട് പരിശോധിച്ച് ഉറപ്പുവരുത്തും.", "മൂന്ന്: ഗുണമേന്മ, തൂക്കം, വില, പണം എന്നിവ ഞാൻ നേരിട്ട് പരിശോധിച്ച് ഉറപ്പുവരുത്തും."),
                ConsentCheckboxClause(4, "REFERENCE_ONLY", "ℹ️", "പൊതുവായ വിവരങ്ങൾ മാത്രം", "പട്ടിക പേരുകൾ, ശുദ്ധി ഫിൽട്ടറുകൾ, ജിഐ, ഔഷധ വിവരങ്ങൾ പൊതുവായ അറിവിന് മാത്രം — സർട്ടിഫിക്കറ്റോ വൈദ്യോപദേശമോ അല്ല.", "നാല്: പട്ടികയും ഔഷധ വിവരങ്ങളും പൊതുവായ അറിവിന് മാത്രമാണ്, വൈദ്യോപദേശമല്ല."),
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
                ConsentCheckboxClause(1, "DATA_SHARING_ONLY", "📝", "केवल ऑफलाइन जानकारी साझा टूल", "636मेचेरी 100% मुफ्त ऑफलाइन नोटपैड/क्यूआर टूल मात्र है — यह दुकान, ब्रोकर या पेमेंट ऐप नहीं है।", "एक: यह 100 प्रतिशत मुफ्त ऑफलाइन जानकारी साझा करने का टूल मात्र है।"),
                ConsentCheckboxClause(2, "ZERO_LIABILITY", "🛡️", "ऐप की कोई जिम्मेदारी नहीं", "किसी भी पैसे, व्यापार, व्यक्तिगत, स्वास्थ्य, वजन, गुणवत्ता या धोखाधड़ी के नुकसान/लाभ के लिए डेवलपर जिम्मेदार नहीं है।", "दो: किसी भी पैसे, व्यापार या स्वास्थ्य नुकसान के लिए ऐप जिम्मेदार नहीं है।"),
                ConsentCheckboxClause(3, "DIRECT_VERIFY", "🤝", "सीधी जांच मेरी जिम्मेदारी", "सामान की ताजगी, शाकाहारी/मांसाहारी, वजन, कीमत और भुगतान मैं स्वयं सीधे आमने-सामने जांचूंगा।", "तीन: सामान की गुणवत्ता, वजन, कीमत और भुगतान मैं स्वयं सीधे जांचूंगा।"),
                ConsentCheckboxClause(4, "REFERENCE_ONLY", "ℹ️", "केवल सामान्य जानकारी (प्रमाणपत्र नहीं)", "सूची के नाम, शुद्धता फिल्टर, जीआई और जड़ी-बूटी जानकारी केवल सामान्य संदर्भ हैं — लैब टेस्ट या चिकित्सा सलाह नहीं।", "चार: सूची और जड़ी-बूटी विवरण केवल सामान्य जानकारी हैं, चिकित्सा सलाह या प्रमाणपत्र नहीं।"),
                ConsentCheckboxClause(5, "PRIVACY_LAWFUL_AGE", "🔒", "केवल मेरे फोन में डेटा व कानूनी उपयोग", "मेरा डेटा केवल मेरे फोन में रहता है (कोई सर्वर नहीं)। मेरी उम्र 18+ है (या अभिभावक के साथ) और मैं कानूनन उपयोग करूंगा।", "पांच: मेरा डेटा केवल मेरे फोन में रहता है। मैं इस ऐप का उपयोग कानून के अनुसार ही करूंगा।")
            )
        )
    )

    fun forLang(langCode: String): ConsentLanguagePack {
        val clean = langCode.trim().lowercase()
        val base = com.mecheri636.offline.ui.catalog.PanIndiaStrings.resolveBaseLang(clean)
        return BY_LANG[clean] ?: BY_LANG[base] ?: BY_LANG["en"]!!
    }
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

    val adaptive = rememberAdaptiveLayout()

    Scaffold(
        containerColor = RuralColors.WarmCanvas,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Surface(
                color = RuralColors.WarningAmberBg,
                shadowElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                        .padding(
                            horizontal = RuralTouch.SpaceLG,
                            vertical = if (adaptive.isCompactHeight) RuralTouch.SpaceSM else RuralTouch.SpaceMD
                        )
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
                                    .weight(0.42f, fill = false)
                                    .padding(end = 4.dp)
                                    .heightIn(min = 44.dp)
                                    .clickable(role = Role.Button, onClick = onBackToLanguage)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "🌐 " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Language", "மொழி மாற்று"),
                                        fontSize = 13.5.sp,
                                        lineHeight = 1.35.em,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = RuralColors.WarningAmberText,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else {
                            Surface(
                                shape = RuralShapes.Badge,
                                color = RuralColors.CanvasWhite,
                                border = BorderStroke(1.dp, RuralColors.WarningAmberText),
                                modifier = Modifier.padding(end = 8.dp)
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

                        val consentCtx = LocalContext.current
                        val consentSpeaking = com.mecheri636.offline.ui.catalog.OfflineVoiceHelper.isSpeakingNow()
                        DisposableEffect(Unit) {
                            onDispose { com.mecheri636.offline.ui.catalog.OfflineVoiceHelper.stop(consentCtx) }
                        }
                        Row(
                            modifier = Modifier
                                .weight(0.62f, fill = false)
                                .padding(start = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RuralShapes.Pill,
                                color = RuralColors.VoiceMicBlue,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .heightIn(min = RuralTouch.MinTapTarget)
                                    .semantics { contentDescription = pack.listenAllButton }
                                    .clickable(role = Role.Button) {
                                        onSpeak(pack.langCode, pack.spokenMasterSummary)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = pack.listenAllButton,
                                        fontSize = 13.5.sp,
                                        lineHeight = 1.35.em,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = RuralColors.TextOnDark,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Surface(
                                shape = RuralShapes.Pill,
                                color = if (consentSpeaking) RuralColors.WarningAmberText else RuralColors.CanvasWhite,
                                border = BorderStroke(1.5.dp, if (consentSpeaking) RuralColors.WarningAmberText else RuralColors.CardBorder),
                                modifier = Modifier
                                    .heightIn(min = RuralTouch.MinTapTarget)
                                    .widthIn(min = 44.dp)
                                    .semantics { contentDescription = "Stop Voice" }
                                    .clickable(role = Role.Button) {
                                        com.mecheri636.offline.ui.catalog.OfflineVoiceHelper.stop(consentCtx)
                                    }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "🔇",
                                        fontSize = 16.sp,
                                        lineHeight = 1.35.em,
                                        color = if (consentSpeaking) RuralColors.TextOnDark else RuralColors.TextPrimary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(if (adaptive.isCompactHeight) 4.dp else 10.dp))

                    Text(
                        text = "🛡️ ${pack.screenTitle}",
                        fontSize = if (adaptive.isCompactHeight) 16.sp else 20.sp,
                        lineHeight = 1.38.em,
                        fontWeight = FontWeight.ExtraBold,
                        color = RuralColors.TextPrimary,
                        maxLines = if (adaptive.isCompactHeight) 1 else 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!adaptive.isCompactHeight) {
                        Text(
                            text = pack.screenSubtitle,
                            fontSize = 14.sp,
                            lineHeight = 1.38.em,
                            fontWeight = FontWeight.SemiBold,
                            color = RuralColors.WarningAmberText,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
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
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                        .padding(
                            horizontal = RuralTouch.SpaceLG,
                            vertical = if (adaptive.isCompactHeight) RuralTouch.SpaceSM else RuralTouch.SpaceMD
                        ),
                    verticalArrangement = Arrangement.spacedBy(if (adaptive.isCompactHeight) 6.dp else 8.dp)
                ) {
                    if (adaptive.isLargeFont && !adaptive.isCompactHeight) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Verified", "சரிபார்த்தவை") + ": $checkedCount / $requiredCount",
                                fontSize = 15.sp,
                                lineHeight = 1.35.em,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (allVerified) RuralColors.RetailPrimary else RuralColors.WarningAmberText
                            )
                            TextButton(
                                onClick = { showFullLegalSheet = true },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                                modifier = Modifier.heightIn(min = 40.dp)
                            ) {
                                Text(
                                    text = pack.fullTermsButton,
                                    fontSize = 13.5.sp,
                                    lineHeight = 1.35.em,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = RuralColors.WholesalePrimary
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Verified", "சரிபார்த்தவை") + ": $checkedCount / $requiredCount",
                                fontSize = 14.5.sp,
                                lineHeight = 1.35.em,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (allVerified) RuralColors.RetailPrimary else RuralColors.WarningAmberText,
                                maxLines = 1,
                                softWrap = false
                            )

                            TextButton(
                                onClick = { showFullLegalSheet = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .padding(start = 8.dp)
                                    .heightIn(min = 40.dp)
                            ) {
                                Text(
                                    text = pack.fullTermsButton,
                                    fontSize = 13.5.sp,
                                    lineHeight = 1.35.em,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = RuralColors.WholesalePrimary,
                                    textAlign = TextAlign.End,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RuralShapes.Button,
                        color = if (allVerified) RuralColors.RetailPrimary else RuralColors.CardBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = if (adaptive.isCompactHeight) RuralTouch.MinTapTarget else RuralTouch.PrimaryCtaHeight)
                            .clickable(
                                enabled = allVerified,
                                role = Role.Button
                            ) {
                                if (allVerified) {
                                    onAllCheckboxesVerified(checkedKeys)
                                }
                            }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (allVerified) {
                                    pack.agreeCtaUnlocked
                                } else {
                                    "${pack.agreeCtaLocked} ($checkedCount/$requiredCount)"
                                },
                                fontSize = 17.sp,
                                lineHeight = 1.35.em,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (allVerified) RuralColors.TextOnDark else RuralColors.TextSecondary,
                                textAlign = TextAlign.Center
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
                    text = com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Policy Version", "கொள்கை பதிப்பு") + ": $policyVersion • " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("100% Free Offline Info-Sharing Tool", "100% இலவச ஆஃப்லைன் தகவல் பகிர்வுக் கருவி") + " • " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Salem, Tamil Nadu, India", "சேலம், தமிழ்நாடு, இந்தியா"),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RuralColors.TextSecondary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                )
            }
        }
    }

    if (showFullLegalSheet) {
        val legalSheetCtx = LocalContext.current
        val activeCodeNow = com.mecheri636.offline.ui.catalog.LocalIndiaLang.current.code.lowercase()
        val initLegalCode = remember(activeCodeNow, isTamil) {
            if (activeCodeNow == "en" && isTamil) "ta" else activeCodeNow
        }
        var hoistedLegalCode by remember(initLegalCode) { mutableStateOf(initLegalCode) }
        DisposableEffect(Unit) {
            onDispose { com.mecheri636.offline.ui.catalog.OfflineVoiceHelper.stop(legalSheetCtx) }
        }
        com.mecheri636.offline.ui.screens.RotationSafeModalBottomSheet(
            onDismissRequest = {
                com.mecheri636.offline.ui.catalog.OfflineVoiceHelper.stop(legalSheetCtx)
                showFullLegalSheet = false
            },
            shape = RuralShapes.Sheet,
            containerColor = RuralColors.CanvasWhite
        ) {
            FullOfflineLegalBottomSheetContent(
                initialTamil = isTamil,
                policyVersion = policyVersion,
                onClose = {
                    com.mecheri636.offline.ui.catalog.OfflineVoiceHelper.stop(legalSheetCtx)
                    showFullLegalSheet = false
                },
                selectedCodeOverride = hoistedLegalCode,
                onSelectedCodeChange = { hoistedLegalCode = it },
                stopVoiceOnDispose = false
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
                    lineHeight = 1.38.em,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (checked) RuralColors.RetailPrimary else RuralColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = clause.body,
                    fontSize = 14.sp,
                    lineHeight = 1.38.em,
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
    onClose: () -> Unit,
    selectedCodeOverride: String? = null,
    onSelectedCodeChange: ((String) -> Unit)? = null,
    stopVoiceOnDispose: Boolean = true
) {
    val activeSpec = com.mecheri636.offline.ui.catalog.LocalIndiaLang.current
    val activeCode = activeSpec.code.lowercase()
    val initCode = remember(activeCode, initialTamil) {
        if (activeCode == "en" && initialTamil) "ta" else activeCode
    }
    var internalSelectedCode by remember(initCode) { mutableStateOf(initCode) }
    val selectedCode = selectedCodeOverride ?: internalSelectedCode
    val updateSelectedCode: (String) -> Unit = { next ->
        val clean = next.lowercase()
        internalSelectedCode = clean
        onSelectedCodeChange?.invoke(clean)
    }
    val selectedSpec = remember(selectedCode) {
        com.mecheri636.offline.ui.catalog.PanIndiaLanguageEngine.byCode(selectedCode)
    }
    val orderedLangs = remember(activeCode) {
        val all = com.mecheri636.offline.ui.catalog.PanIndiaLanguageEngine.ALL_LANGUAGES
        val pinnedCodes = listOf(activeCode, "ta", "en").distinct()
        val pinned = pinnedCodes.mapNotNull { code -> all.firstOrNull { it.code.equals(code, ignoreCase = true) } }
        val rest = all.filter { spec -> pinnedCodes.none { it.equals(spec.code, ignoreCase = true) } }
        pinned + rest
    }
    val ctx = LocalContext.current
    val emptyPreviewMap: Map<String, String> = emptyMap()
    var previewUiMap by remember { mutableStateOf(emptyPreviewMap) }
    var previewLoadedFor by remember { mutableStateOf("") }
    val policySpeaking = com.mecheri636.offline.ui.catalog.OfflineVoiceHelper.isSpeakingNow()
    if (stopVoiceOnDispose) {
        DisposableEffect(Unit) {
            onDispose { com.mecheri636.offline.ui.catalog.OfflineVoiceHelper.stop(ctx) }
        }
    }
    LaunchedEffect(selectedCode) {
        if (selectedCode == "en" || selectedCode == "ta") {
            previewUiMap = emptyMap()
            previewLoadedFor = selectedCode
        } else {
            val loaded = withContext(Dispatchers.IO) {
                com.mecheri636.offline.ui.catalog.PanIndiaI18nStore.readUiMapForPreview(ctx, selectedCode)
            }
            previewUiMap = loaded
            previewLoadedFor = selectedCode
        }
    }

    fun legalStr(en: String, ta: String): String = when {
        selectedCode == "en" -> en
        selectedCode == "ta" -> ta
        else -> {
            val fromPreview = if (previewLoadedFor == selectedCode) previewUiMap[en]?.takeIf { it.isNotBlank() } else null
            fromPreview ?: com.mecheri636.offline.ui.catalog.PanIndiaStrings.bi(en, ta, selectedCode)
        }
    }

    val rev = com.mecheri636.offline.ui.catalog.PanIndiaI18nStore.currentRevision()
    if (rev < 0) return

    val sheetDir = if (selectedSpec.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    val isCompactLandscape = LocalConfiguration.current.screenHeightDp < 500
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = RuralTouch.SpaceLG)
            .padding(bottom = if (isCompactLandscape) RuralTouch.SpaceSM else RuralTouch.SpaceXL)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = if (isCompactLandscape) 4.dp else 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            orderedLangs.forEach { spec ->
                val isSel = selectedCode.equals(spec.code, ignoreCase = true)
                val isEn = spec.code.equals("en", ignoreCase = true)
                val accent = if (isEn) RuralColors.WholesalePrimary else RuralColors.RetailPrimary
                Surface(
                    shape = RuralShapes.Pill,
                    color = if (isSel) accent else RuralColors.WarmCanvas,
                    border = BorderStroke(if (isSel) 1.5.dp else 1.dp, if (isSel) accent else RuralColors.CardBorder),
                    modifier = Modifier
                        .heightIn(min = if (isCompactLandscape) 34.dp else 38.dp)
                        .clickable(role = Role.Tab) {
                            val nextCode = spec.code.lowercase()
                            if (!nextCode.equals(selectedCode, ignoreCase = true)) {
                                com.mecheri636.offline.ui.catalog.OfflineVoiceHelper.stop(ctx)
                                updateSelectedCode(nextCode)
                            }
                        }
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = spec.nativeName,
                            fontSize = 12.5.sp,
                            lineHeight = 1.35.em,
                            fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            color = if (isSel) RuralColors.TextOnDark else RuralColors.TextPrimary
                        )
                    }
                }
            }
        }

        val legalSections = listOf(
            legalStr("1. Pure Offline Data-Sharing Tool Only", "1. ஆஃப்லைன் தகவல் பகிர்வுக் கருவி மட்டுமே") to
                legalStr(
                    "636mecheri is a 100% free-forever, offline digital notepad and QR/text formatting utility. It is NOT a shop, seller, buyer, broker, e-commerce marketplace, Food Business Operator (FBO), delivery service, or payment platform.",
                    "636மேச்சேரி வாழ்நாள் முழுவதும் 100% இலவசமான, இணையம் இல்லாமல் இயங்கும் டிஜிட்டல் குறிப்பேடு & கியூஆர் கருவி மட்டுமே. இது கடை, தரகர், டெலிவரி நிறுவனம், வங்கி அல்லது பணம் வாங்கும் செயலி அல்ல."
                ),
            legalStr("2. Complete Zero-Liability & 'AS IS' Disclaimer", "2. முழுப் பொறுப்புத் துறப்பு") to
                legalStr(
                    "Provided strictly 'AS IS' without any warranty. The developer has ZERO responsibility or liability for any financial, business, personal, health, food spoilage, allergen, Veg/Non-Veg, weight, pricing, Udhaar/credit, tax/GST, FSSAI, Legal Metrology, or fraud loss or gain.",
                    "இந்தச் செயலி 'உள்ளபடியே' வழங்கப்படுகிறது. பண இழப்பு, தொழில் நஷ்டம், லாபம், கடன் பாக்கி, உணவுத் தரம், கலப்படம், ஒவ்வாமை, எடை குறைவு, சைவம்/அசைவம் தவறு, உணவுப் பாதுகாப்பு/ஜிஎஸ்டி விதிகள் அல்லது ஏமாற்றத்தால் ஏற்படும் எந்தப் பாதிப்புக்கும் செயலியை உருவாக்கியவருக்கு எவ்விதப் பொறுப்பும் இல்லை."
                ),
            legalStr("3. Mandatory Direct Verification Duty", "3. நேரடிச் சரிபார்ப்பு கடமை") to
                legalStr(
                    "Any QR code or WhatsApp text created in 636mecheri is an informal draft note only — NOT a binding contract, tax invoice, or payment receipt. Buyers and sellers must directly verify quality, ingredients, weight, and final price face-to-face.",
                    "கியூஆர் அல்லது வாட்ஸ்அப் மூலம் பகிரப்படும் பட்டியல் ஒரு சாதாரண தகவல் குறிப்பு மட்டுமே (சட்ட ஒப்பந்தமோ வரி பில்லோ அல்ல). வாங்குபவரும் விற்பவரும் பொருளின் தரம், எடை, சைவம்/அசைவம் மற்றும் விலையை நேரடியாகப் பார்த்து உறுதி செய்ய வேண்டும்."
                ),
            legalStr("4. Catalog Reference & Non-Medical Disclaimer", "4. பொதுப் பட்டியல் & மூலிகை துறப்பு") to
                legalStr(
                    "Bundled product names, ORG1 origins, purity filters, extraction ratios, GI notes, and Siddha/traditional herb listings are general static educational references only — NOT lab tests, FSSAI/GI certifications, or medical advice.",
                    "பட்டியல் பெயர்கள், மூலப்பொருள் தகவல்கள், வடிகட்டிகள், புவிசார் குறிப்புகள் மற்றும் சித்த/மூலிகை உணவுப் பெயர்கள் பொதுவான அறிமுகத் தகவல் மட்டுமே — ஆய்வகச் சான்றிதழோ மருத்துவ ஆலோசனையோ அல்ல."
                ),
            legalStr("5. 100% Offline Zero-Collection Privacy (DPDPA 2023)", "5. 100% ஆஃப்லைன் தனியுரிமை (தரவு சட்டம் 2023)") to
                legalStr(
                    "636mecheri has zero internet permission, zero servers, zero ads, and zero trackers. Zero personal data is collected or transmitted to the developer. Camera (QR) and Microphone (offline voice search) run strictly in transient RAM when tapped. You can permanently erase all local data in 1 tap or by uninstalling.",
                    "இந்தச் செயலிக்கு இணைய அனுமதி இல்லை; சர்வர் இல்லை; விளம்பரம்/கண்காணிப்பு இல்லை. உங்கள் தரவு உங்கள் போனில் மட்டுமே இருக்கும். கேமரா (கியூஆர்) மற்றும் மைக் (குரல் தேடல்) அந்த பட்டனை அழுத்தும்போது மட்டுமே தற்காலிகமாகப் பயன்படுத்தப்படும். 1 தட்டில் அனைத்துத் தரவையும் நிரந்தரமாக அழிக்கலாம்."
                ),
            legalStr("6. Lawful Use, Age & Governing Jurisdiction", "6. வயது, சட்டப் பயன்பாடு & நீதிமன்ற வரம்பு") to
                legalStr(
                    "Use strictly for lawful local data sharing. Users under 18 require parent/guardian supervision. Any transaction dispute is strictly between physical buyer and physical seller alone. Governed by Indian law; jurisdiction: Salem, Tamil Nadu, India.",
                    "18 வயதுக்குட்பட்டோர் பெற்றோர்/பாதுகாவலர் மேற்பார்வையில் மட்டுமே பயன்படுத்த வேண்டும். வாங்குபவர்–விற்பவர் தகராறுகள் அவர்களுக்குள் மட்டுமே தீர்க்கப்பட வேண்டும். சட்ட வரம்பு: சேலம், தமிழ்நாடு, இந்தியா."
                )
        )
        val fullSpokenPolicy = legalSections.joinToString(". ") { "${it.first}. ${it.second}" }

        CompositionLocalProvider(LocalLayoutDirection provides sheetDir) {
        Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "📄 " + legalStr("Terms & Privacy Policy", "விதிமுறைகள் & தனியுரிமை"),
                style = RuralTypography.SectionHeader,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RuralShapes.Pill,
                color = RuralColors.VoiceMicBlue,
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .widthIn(min = 42.dp)
                    .semantics { contentDescription = "Listen Policy" }
                    .clickable(role = Role.Button) {
                        if (policySpeaking) {
                            com.mecheri636.offline.ui.catalog.OfflineVoiceHelper.stop(ctx)
                        } else {
                            com.mecheri636.offline.ui.catalog.OfflineVoiceHelper.speakNow(ctx, fullSpokenPolicy, selectedCode)
                        }
                    }
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (policySpeaking) "⏹️" else "🔊",
                        fontSize = 15.sp,
                        lineHeight = 1.35.em,
                        color = RuralColors.TextOnDark
                    )
                }
            }
            Surface(
                shape = RuralShapes.Pill,
                color = if (policySpeaking) RuralColors.WarningAmberText else RuralColors.WarmCanvas,
                border = BorderStroke(1.5.dp, if (policySpeaking) RuralColors.WarningAmberText else RuralColors.CardBorder),
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .widthIn(min = 42.dp)
                    .semantics { contentDescription = "Stop Policy Voice" }
                    .clickable(role = Role.Button) {
                        com.mecheri636.offline.ui.catalog.OfflineVoiceHelper.stop(ctx)
                    }
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "🔇",
                        fontSize = 15.sp,
                        lineHeight = 1.35.em,
                        color = if (policySpeaking) RuralColors.TextOnDark else RuralColors.TextPrimary
                    )
                }
            }
        }

        val brandTxt = if (selectedCode == "en") "com.mecheri636.offline" else com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.brandName(selectedCode)
        val cleanVer = if (selectedCode == "en") "v$policyVersion" else policyVersion.replace("v", "")
        Text(
            text = "$brandTxt • " + legalStr("Policy Version", "கொள்கை பதிப்பு") + ": $cleanVer",
            fontSize = 12.5.sp,
            lineHeight = 1.35.em,
            fontWeight = FontWeight.Bold,
            color = RuralColors.TextSecondary,
            modifier = Modifier.padding(
                top = if (isCompactLandscape) 2.dp else 4.dp,
                bottom = if (isCompactLandscape) 4.dp else 8.dp
            )
        )

        HorizontalDivider(color = RuralColors.CardBorder)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(vertical = if (isCompactLandscape) 6.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompactLandscape) 8.dp else 12.dp)
        ) {
            legalSections.forEach { (heading, body) ->
                LegalParagraph(
                    heading = heading,
                    body = body,
                    onSpeak = {
                        com.mecheri636.offline.ui.catalog.OfflineVoiceHelper.speakNow(ctx, "$heading. $body", selectedCode)
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Surface(
            shape = RuralShapes.Button,
            color = RuralColors.RetailPrimary,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = RuralTouch.MinTapTarget)
                .clickable(role = Role.Button) {
                    com.mecheri636.offline.ui.catalog.OfflineVoiceHelper.stop(ctx)
                    onClose()
                }
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = legalStr("Close", "மூடு"),
                    style = RuralTypography.PrimaryCtaLabel,
                    textAlign = TextAlign.Center
                )
            }
        }
        }
        }
    }
}

@Composable
private fun LegalParagraph(heading: String, body: String, onSpeak: (() -> Unit)? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = heading,
                fontSize = 15.5.sp,
                lineHeight = 1.38.em,
                fontWeight = FontWeight.ExtraBold,
                color = RuralColors.RetailPrimary,
                modifier = Modifier.weight(1f)
            )
            if (onSpeak != null) {
                Surface(
                    shape = RuralShapes.Pill,
                    color = RuralColors.WarmCanvas,
                    border = BorderStroke(1.dp, RuralColors.CardBorder),
                    modifier = Modifier
                        .heightIn(min = 32.dp)
                        .widthIn(min = 36.dp)
                        .clickable(role = Role.Button, onClick = onSpeak)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "🔊",
                            fontSize = 13.sp,
                            lineHeight = 1.35.em
                        )
                    }
                }
            }
        }
        Text(
            text = body,
            fontSize = 14.sp,
            lineHeight = 1.40.em,
            color = RuralColors.TextPrimary
        )
    }
}
