package com.mecheri636.offline.ui.catalog

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.TextOverflow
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

enum class UiExperienceMode(val code: String, val labelEn: String, val labelTa: String, val badge: String) {
    BASIC("BASIC", "Basic", "ஆரம்பம்", "1"),
    INTERMEDIATE("INTERMEDIATE", "Interm.", "நடுத்தரம்", "2"),
    PRO("PRO", "Pro", "நிபுணர்", "3");

    companion object {
        fun fromCode(raw: String?): UiExperienceMode =
            values().firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: BASIC
    }
}

val LocalUiExperienceMode = staticCompositionLocalOf { UiExperienceMode.BASIC }

fun tierCanvasColor(key: String): Color = when (key) {
    "B" -> Color(0xFFF9A825)
    "C" -> Color(0xFFEF6C00)
    "D" -> Color(0xFF5D4037)
    else -> Color(0xFF2E7D32)
}

fun tierNumberText(key: String): String = when (key) {
    "B" -> "2"; "C" -> "3"; "D" -> "4"; else -> "1"
}

@Composable
fun TierCanvasBadge(
    tierKey: String,
    bulkTier: Int = 0,
    soldOut: Boolean = false,
    sizeDp: Dp = 22.dp,
    modifier: Modifier = Modifier
) {
    val bg = if (soldOut) Color(0xFF9E9E9E) else tierCanvasColor(tierKey)
    val fg = if (!soldOut && tierKey == "B") Color(0xFF1A1A1A) else Color.White
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Box(Modifier.size(sizeDp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val pad = size.minDimension * 0.06f
                val dim = size.minDimension - pad * 2f
                if (bulkTier > 0) {
                    val cr = dim * 0.22f
                    drawRoundRect(bg, Offset(pad, pad), Size(dim, dim), CornerRadius(cr, cr))
                    drawRoundRect(Color.Black.copy(alpha = 0.22f), Offset(pad, pad), Size(dim, dim), CornerRadius(cr, cr), style = Stroke(width = 1.5f))
                } else {
                    drawCircle(bg, radius = dim / 2f)
                    drawCircle(Color.Black.copy(alpha = 0.22f), radius = dim / 2f, style = Stroke(width = 1.5f))
                }
                if (soldOut) {
                    drawLine(Color(0xFFD32F2F), Offset(pad, size.height - pad), Offset(size.width - pad, pad), strokeWidth = 2.6f)
                }
            }
            Text(tierNumberText(tierKey), color = fg, fontWeight = FontWeight.ExtraBold, fontSize = (sizeDp.value * 0.52f).sp, lineHeight = (sizeDp.value * 0.56f).sp)
        }
        if (bulkTier == 1) {
            Surface(color = Color(0xFF6D4C41), shape = RoundedCornerShape(4.dp)) {
                Text("B1", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp))
            }
        } else if (bulkTier == 2) {
            Surface(color = Color(0xFF1565C0), shape = RoundedCornerShape(4.dp)) {
                Text("B2", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp))
            }
        }
    }
}

@Composable
fun StockBatteryCanvas(status: Int, sizeDp: Dp = 18.dp, modifier: Modifier = Modifier) {
    val fillCol = when (status) { 1 -> Color(0xFF2E7D32); 2 -> Color(0xFFEF6C00); else -> Color(0xFFD32F2F) }
    Canvas(modifier.size(width = sizeDp * 0.72f, height = sizeDp)) {
        val capH = size.height * 0.14f
        val capW = size.width * 0.44f
        drawRect(fillCol, Offset((size.width - capW) / 2f, 0f), Size(capW, capH))
        val bodyTop = capH + 1f
        val bodyH = (size.height - bodyTop - 1f).coerceAtLeast(2f)
        drawRoundRect(fillCol, Offset(1f, bodyTop), Size(size.width - 2f, bodyH), CornerRadius(3f, 3f), style = Stroke(width = 2f))
        if (status == 1) {
            drawRect(fillCol, Offset(3.5f, bodyTop + 2.5f), Size((size.width - 7f).coerceAtLeast(1f), (bodyH - 5f).coerceAtLeast(1f)))
        } else if (status == 2) {
            val h = (bodyH * 0.35f).coerceAtLeast(2f)
            drawRect(fillCol, Offset(3.5f, bodyTop + bodyH - h - 2.5f), Size((size.width - 7f).coerceAtLeast(1f), h))
        } else {
            drawLine(fillCol, Offset(2f, bodyTop + bodyH - 2f), Offset(size.width - 2f, bodyTop + 2f), strokeWidth = 2.4f)
        }
    }
}

@Composable
fun VesselTareCanvas(sizeDp: Dp = 18.dp, color: Color = MaterialTheme.colorScheme.primary, modifier: Modifier = Modifier) {
    Canvas(modifier.size(sizeDp)) {
        val w = size.width; val h = size.height
        drawLine(color, Offset(w * 0.28f, h * 0.22f), Offset(w * 0.72f, h * 0.22f), strokeWidth = 2.4f)
        drawArc(color, 0f, 180f, useCenter = false, topLeft = Offset(w * 0.12f, h * 0.28f), size = Size(w * 0.76f, h * 0.58f), style = Stroke(width = 2.4f))
        drawLine(color, Offset(w * 0.12f, h * 0.57f), Offset(w * 0.88f, h * 0.57f), strokeWidth = 2.2f)
    }
}

private data class SymbolExplainItem(val key: String, val badgeText: String, val titleTa: String, val titleEn: String, val speakTa: String)

@Composable
fun TapToExplainDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val items = remember {
        listOf(
            SymbolExplainItem("T1", "1", "முதல் தரம் (0% தள்ளுபடி)", "No.1 Fresh Quality (Full Rate)", "முதல் தரம், புதிய சரக்கு, முழு விலை"),
            SymbolExplainItem("T2", "2", "இரண்டாம் தரம்", "No.2 Regular Quality", "இரண்டாம் தரம், சாதாரண தள்ளுபடி விலை"),
            SymbolExplainItem("T3", "3", "மூன்றாம் தரம் (சலுகை)", "No.3 Offer Quality", "மூன்றாம் தரம், சிறப்பு சலுகை விலை"),
            SymbolExplainItem("T4", "4", "நான்காம் தரம் (விரைவு விற்பனை)", "No.4 Clearance Quality", "நான்காம் தரம், விரைவு விற்பனை விலை"),
            SymbolExplainItem("B1", "B1", "மொத்த விலை 1 (மூட்டை)", "Bulk 1 Sack Rate", "மொத்த விலை ஒன்று, அதிக எடைக்கான சலுகை"),
            SymbolExplainItem("B2", "B2", "மொத்த விலை 2 (பெரிய லோடு)", "Bulk 2 Wholesale Rate", "மொத்த விலை இரண்டு, பெரிய அளவு சலுகை"),
            SymbolExplainItem("WT", "⚖️→₹", "எடை போட்டால் விலை", "Weight to Rupees", "எடை அளவு போட்டால் ரூபாய் காட்டும்"),
            SymbolExplainItem("RS", "₹→⚖️", "ரூபாய் போட்டால் எடை", "Rupees to Exact Grams", "ரூபாய் தொகை போட்டால் துல்லிய கிராம் காட்டும்"),
            SymbolExplainItem("TARE", "TARE", "பாத்திர எடை கழித்தல்", "Empty Vessel Weight Subtraction", "பாத்திர எடையை கழித்து நிகர எடை கணக்கிடும்"),
            SymbolExplainItem("STK", "STK", "இருப்பு நிலை (நிறைவு / குறைவு / இல்லை)", "Stock Full / Low / Out", "சரக்கு இருப்பு நிலை, பச்சை நிறைவு, சிவப்பு இல்லை"),
            SymbolExplainItem("QR", "🔒→📲", "இருப்பு சரிபார்த்து QR திறப்பு", "Stock Check & Unlock Cart QR", "இருப்பு சரியானதும் வாங்குபவர் க்யூ ஆர் திறக்கும்"),
            SymbolExplainItem("PAY", "💵/📱/📒", "பணம் / யூ.பி.ஐ / கடன்", "Cash / UPI / Udhaar Khata", "பணம், யூ பி ஐ அல்லது கடன் கணக்கு")
        )
    }
    var active by remember { mutableStateOf(items.first()) }
    val isSymSpeaking = OfflineVoiceHelper.isSpeakingNow()
    DisposableEffect(Unit) {
        onDispose { OfflineVoiceHelper.stop(ctx) }
    }
    Dialog(onDismissRequest = { OfflineVoiceHelper.stop(ctx); onDismiss() }) {
        Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 6.dp, modifier = Modifier.fillMaxWidth().heightIn(max = 580.dp)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(
                        com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🔊👁️ Tap Any Symbol / தொட்டு கேளுங்கள்", "🔊👁️ Tap Any Symbol / தொட்டு கேளுங்கள்"),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (isSymSpeaking) MaterialTheme.colorScheme.errorContainer else Color.Transparent
                    ) {
                        IconButton(
                            onClick = { OfflineVoiceHelper.stop(ctx) },
                            modifier = Modifier.size(32.dp)
                        ) { Text("🔇", fontSize = 14.sp) }
                    }
                    TextButton({ OfflineVoiceHelper.stop(ctx); onDismiss() }) { Text("✕") }
                }
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(active.titleTa, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(active.titleEn, fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items.forEach { itx ->
                        val sel = active.key == itx.key
                        Surface(
                            color = if (sel) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (sel && isSymSpeaking) {
                                    OfflineVoiceHelper.stop(ctx)
                                } else {
                                    active = itx
                                    val code = OfflineVoiceHelper.activeLangCode
                                    val spoken = if (code == "ta") itx.speakTa else PanIndiaStrings.bi(itx.titleEn, itx.speakTa, code)
                                    OfflineVoiceHelper.speakNow(ctx, spoken, code)
                                }
                            }
                        ) {
                            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                when (itx.key) {
                                    "T1" -> TierCanvasBadge("A", sizeDp = 24.dp)
                                    "T2" -> TierCanvasBadge("B", sizeDp = 24.dp)
                                    "T3" -> TierCanvasBadge("C", sizeDp = 24.dp)
                                    "T4" -> TierCanvasBadge("D", sizeDp = 24.dp)
                                    "B1" -> TierCanvasBadge("A", bulkTier = 1, sizeDp = 22.dp)
                                    "B2" -> TierCanvasBadge("A", bulkTier = 2, sizeDp = 22.dp)
                                    "TARE" -> VesselTareCanvas(22.dp)
                                    "STK" -> Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { StockBatteryCanvas(1, 18.dp); StockBatteryCanvas(2, 18.dp); StockBatteryCanvas(0, 18.dp) }
                                    else -> Text(itx.badgeText, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(itx.titleTa, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text(itx.titleEn, fontSize = 10.sp)
                                }
                                Text("🔊", fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
