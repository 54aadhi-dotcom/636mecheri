package com.mecheri636.offline.ui.catalog

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

enum class IndiaRegion(val title: String, val icon: String) {
    SOUTH("South (4)", "🌴"),
    NORTH("North & Central (7)", "🏔️"),
    WEST("West (4)", "🌅"),
    EAST("East & NE (7)", "🌾"),
    GLOBAL("English (1)", "🔤");

    fun localizedTitle(langCode: String?): String = PanIndiaUnitStrings.regionLabel(name, langCode)

    @Composable
    fun displayTitle(): String = localizedTitle(LocalIndiaLang.current.code)
}

data class IndiaLangSpec(
    val code: String,
    val nativeName: String,
    val enName: String,
    val region: IndiaRegion,
    val ttsTag: String,
    val isRtl: Boolean = false,
    val sellerWord: String,
    val buyerWord: String,
    val payWord: String,
    val saveWord: String,
    val qrWord: String
)

object PanIndiaLanguageEngine {
    val ALL_LANGUAGES: List<IndiaLangSpec> = listOf(
        // South (4)
        IndiaLangSpec("ta", "தமிழ்", "Tamil", IndiaRegion.SOUTH, "ta", false, "விற்பனையாளர்", "வாங்குபவர்", "பில்", "சேமி", "கியூ.ஆர்"),
        IndiaLangSpec("te", "తెలుగు", "Telugu", IndiaRegion.SOUTH, "te", false, "విక్రేత", "కొనుగోలుదారు", "బిల్", "సేవ్", "క్యూఆర్"),
        IndiaLangSpec("kn", "ಕನ್ನಡ", "Kannada", IndiaRegion.SOUTH, "kn", false, "ಮಾರಾಟಗಾರ", "ಖರೀದಿದಾರ", "ಬಿಲ್", "ಉಳಿಸಿ", "ಕ್ಯೂಆರ್"),
        IndiaLangSpec("ml", "മലയാളം", "Malayalam", IndiaRegion.SOUTH, "ml", false, "വിൽപ്പനക്കാരൻ", "വാങ്ങുന്നയാൾ", "ബിൽ", "സേവ്", "ക്യുആർ"),
        // North & Central (7)
        IndiaLangSpec("hi", "हिन्दी", "Hindi", IndiaRegion.NORTH, "hi", false, "दुकानदार", "ग्राहक", "बिल", "सेव", "क्यूआर"),
        IndiaLangSpec("pa", "ਪੰਜਾਬੀ", "Punjabi", IndiaRegion.NORTH, "pa", false, "ਦੁਕਾਨਦਾਰ", "ਗਾਹਕ", "ਬਿੱਲ", "ਸੇਵ", "ਕਿਊਆਰ"),
        IndiaLangSpec("ur", "اردو", "Urdu", IndiaRegion.NORTH, "ur", true, "دکاندار", "گاہک", "بل", "محفوظ", "کیو آر"),
        IndiaLangSpec("mai", "मैथिली", "Maithili", IndiaRegion.NORTH, "hi", false, "दोकानदार", "ग्राहक", "बिल", "सेव", "क्यूआर"),
        IndiaLangSpec("doi", "डोगरी", "Dogri", IndiaRegion.NORTH, "hi", false, "दुकानदार", "गाहक", "बिल", "सेव", "क्यूआर"),
        IndiaLangSpec("ks", "کٲشُر", "Kashmiri", IndiaRegion.NORTH, "ur", true, "دکاندار", "گراہک", "بل", "محفوظ", "کیو آر"),
        IndiaLangSpec("sa", "संस्कृतम्", "Sanskrit", IndiaRegion.NORTH, "hi", false, "विक्रेता", "क्रेता", "देयम्", "रक्षतु", "क्यूआर"),
        // West (4)
        IndiaLangSpec("mr", "मराठी", "Marathi", IndiaRegion.WEST, "mr", false, "विक्रेता", "ग्राहक", "बिल", "जतन", "क्यूआर"),
        IndiaLangSpec("gu", "ગુજરાતી", "Gujarati", IndiaRegion.WEST, "gu", false, "વેપારી", "ગ્રાહક", "બિલ", "સેવ", "ક્યુઆર"),
        IndiaLangSpec("kok", "कोंकणी", "Konkani", IndiaRegion.WEST, "mr", false, "विकपी", "गिरायक", "बिल", "जतन", "क्यूआर"),
        IndiaLangSpec("sd", "سنڌي", "Sindhi", IndiaRegion.WEST, "ur", true, "دڪاندار", "گراهڪ", "بل", "محفوظ", "ڪيو آر"),
        // East & North-East (7) — Devanagari/Bengali safe fallback on Android 7-10
        IndiaLangSpec("bn", "বাংলা", "Bengali", IndiaRegion.EAST, "bn", false, "বিক্রেতা", "ক্রেতা", "বিল", "সেভ", "কিউআর"),
        IndiaLangSpec("or", "ଓଡ଼ିଆ", "Odia", IndiaRegion.EAST, "or", false, "ବିକ୍ରେତା", "ଗ୍ରାହକ", "ବିଲ୍", "ସେଭ୍", "କ୍ୟୁଆର୍"),
        IndiaLangSpec("as", "অসমীয়া", "Assamese", IndiaRegion.EAST, "bn", false, "বিক্ৰেতা", "গ্ৰাহক", "বিল", "ছেভ", "কিউআৰ"),
        IndiaLangSpec("ne", "नेपाली", "Nepali", IndiaRegion.EAST, "ne", false, "पसले", "ग्राहक", "बिल", "सेभ", "क्युआर"),
        IndiaLangSpec("brx", "बोड़ो", "Bodo", IndiaRegion.EAST, "hi", false, "फालिग्रा", "बायग्रा", "बिल", "सेव", "क्यूआर"),
        IndiaLangSpec("mni", "মণিপুরী", "Manipuri", IndiaRegion.EAST, "bn", false, "যোনবা", "লৈবা", "বিল", "সেভ", "কিউআর"),
        IndiaLangSpec("sat", "संताली", "Santali", IndiaRegion.EAST, "hi", false, "आखरिञिच्", "किरिञिच्", "बिल", "सेव", "क्यूआर"),
        // Universal English
        IndiaLangSpec("en", "English", "English", IndiaRegion.GLOBAL, "en", false, "Seller", "Buyer", "Pay", "Save", "QR")
    )

    fun byCode(code: String?): IndiaLangSpec =
        ALL_LANGUAGES.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ALL_LANGUAGES.first()

    fun stepCode(currentCode: String, delta: Int): IndiaLangSpec {
        val idx = ALL_LANGUAGES.indexOfFirst { it.code.equals(currentCode, ignoreCase = true) }.coerceAtLeast(0)
        val nxt = (idx + delta + ALL_LANGUAGES.size) % ALL_LANGUAGES.size
        return ALL_LANGUAGES[nxt]
    }

    fun ltrAmount(text: String): String = "\u2066$text\u2069"
}

val LocalIndiaLang = staticCompositionLocalOf { PanIndiaLanguageEngine.ALL_LANGUAGES.first() }

object DirectionalRemoteBus {
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 12)
    val events = _events.asSharedFlow()
    fun emit(dir: String) { _events.tryEmit(dir) }
}

@Composable
fun MarketBagCanvasIcon(sizeDp: Dp = 20.dp, color: Color = LocalContentColor.current, modifier: Modifier = Modifier) {
    Canvas(modifier.size(sizeDp)) {
        val w = size.width; val h = size.height
        val topY = h * 0.32f
        drawArc(
            color = color, startAngle = 180f, sweepAngle = 180f, useCenter = false,
            topLeft = Offset(w * 0.28f, h * 0.08f), size = Size(w * 0.44f, h * 0.44f),
            style = Stroke(width = w * 0.11f)
        )
        drawRoundRect(
            color = color, topLeft = Offset(w * 0.14f, topY),
            size = Size(w * 0.72f, h * 0.58f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            style = Stroke(width = w * 0.11f)
        )
    }
}

@Composable
fun LagFreeTextScaleDialog(currentPct: Int, onCommitPct: (Int) -> Unit, onDismiss: () -> Unit) {
    var draftPct by remember(currentPct) { mutableIntStateOf(currentPct.coerceIn(80, 150)) }
    val presets = listOf(85, 100, 115, 130, 145)
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(18.dp), tonalElevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("Aa Text Scale", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    TextButton(onDismiss) { Text("✕") }
                }
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("🍅 ${PanIndiaProduceNames.displayName(1, "Tomato", "தக்காளி")} • ${PanIndiaLanguageEngine.ltrAmount("₹40/kg")}", fontSize = (15f * draftPct / 100f).sp, fontWeight = FontWeight.Bold)
                        Text("Preview $draftPct% (0 lag)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                    FilledTonalButton({ draftPct = (draftPct - 5).coerceIn(80, 150) }) { Text("← -5%", fontWeight = FontWeight.Bold) }
                    Text("$draftPct%", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
                    FilledTonalButton({ draftPct = (draftPct + 5).coerceIn(80, 150) }) { Text("+5% →", fontWeight = FontWeight.Bold) }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { p ->
                        FilterChip(draftPct == p, { draftPct = p; onCommitPct(p); onDismiss() }, { Text("$p%", fontSize = 12.sp) })
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    TextButton({ onCommitPct(100); onDismiss() }) { Text("100%") }
                    Button({ onCommitPct(draftPct); onDismiss() }) { Text("✅ Apply") }
                }
            }
        }
    }
}

@Composable
fun PanIndiaLanguagePickerDialog(
    activeCode: String,
    bilingualEn: Boolean,
    onSelect: (String) -> Unit,
    onToggleBilingualEn: () -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val active = remember(activeCode) { PanIndiaLanguageEngine.byCode(activeCode) }
    var openRegion by remember(activeCode) { mutableStateOf<IndiaRegion?>(active.region) }
    val isLangSpeaking = OfflineVoiceHelper.isSpeakingNow()
    var showVoicePicker by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        onDispose { OfflineVoiceHelper.stop(ctx) }
    }
    Dialog(onDismissRequest = { OfflineVoiceHelper.stop(ctx); onDismiss() }) {
        Surface(shape = RoundedCornerShape(18.dp), tonalElevation = 6.dp, modifier = Modifier.fillMaxWidth().heightIn(max = 580.dp)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("🌐 " + PanIndiaStrings.biText("22 India Languages + EN", "22 இந்திய மொழிகள் + EN"), fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = { OfflineVoiceHelper.stop(ctx); showVoicePicker = true },
                        modifier = Modifier.size(32.dp)
                    ) { Text("🎙️", fontSize = 14.sp) }
                    Surface(
                        shape = CircleShape,
                        color = if (isLangSpeaking) MaterialTheme.colorScheme.errorContainer else Color.Transparent
                    ) {
                        IconButton(
                            onClick = { OfflineVoiceHelper.stop(ctx) },
                            modifier = Modifier.size(32.dp)
                        ) { Text("🔇", fontSize = 14.sp) }
                    }
                    TextButton({ OfflineVoiceHelper.stop(ctx); onDismiss() }) { Text("✕") }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    FilledTonalButton({ OfflineVoiceHelper.stop(ctx); val nxt = PanIndiaLanguageEngine.stepCode(activeCode, -1); onSelect(nxt.code); openRegion = nxt.region }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) { Text("←", fontWeight = FontWeight.Bold) }
                    Text(
                        "${active.nativeName} (${active.enName})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                    )
                    FilledTonalButton({ OfflineVoiceHelper.stop(ctx); val nxt = PanIndiaLanguageEngine.stepCode(activeCode, 1); onSelect(nxt.code); openRegion = nxt.region }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) { Text("→", fontWeight = FontWeight.Bold) }
                }
                FilterChip(bilingualEn, onToggleBilingualEn, { Text(if (bilingualEn) "✓ " + PanIndiaStrings.biText("+ English Bilingual ON", "+ ஆங்கில இருமொழி ஆன்") else PanIndiaStrings.biText("+ English Bilingual OFF", "+ ஆங்கில இருமொழி ஆஃப்"), fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) })
                Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    IndiaRegion.values().forEach { reg ->
                        val langs = remember(reg) { PanIndiaLanguageEngine.ALL_LANGUAGES.filter { it.region == reg } }
                        val expanded = openRegion == reg
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth().clickable { openRegion = if (expanded) null else reg }, Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Text("${reg.icon} ${reg.displayTitle()}", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text(if (expanded) "▾" else "▸", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                                if (expanded) {
                                    langs.chunked(2).forEach { pair ->
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            pair.forEach { lg ->
                                                FilterChip(
                                                    selected = lg.code == activeCode,
                                                    onClick = {
                                                        onSelect(lg.code)
                                                        if (OfflineVoiceHelper.enabled) {
                                                            OfflineVoiceHelper.speakNow(ctx, lg.nativeName, lg.code)
                                                        }
                                                    },
                                                    label = { Text("${lg.nativeName} • ${lg.enName}", fontSize = 10.5.sp, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showVoicePicker) {
        com.mecheri636.offline.ui.screens.OfflineVoicePickerDialog(
            langCode = activeCode,
            onDismiss = { showVoicePicker = false }
        )
    }
}
