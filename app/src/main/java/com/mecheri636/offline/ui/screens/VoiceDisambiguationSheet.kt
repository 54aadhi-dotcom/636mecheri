package com.mecheri636.offline.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.domain.*
import com.mecheri636.offline.ui.catalog.*
import com.mecheri636.offline.voice.OfflineVoicePluginContract
import com.mecheri636.offline.voice.VoicePluginStatus

/**
 * Uneducated-User Offline Voice Input & Top-3 Picture Disambiguation Dialog:
 * - Connects cleanly to the optional 636mecheri Tamil Voice Companion APK (0% network).
 * - HIGH confidence (>= 85%) -> 1-tap confirm + offline 🔊 TTS readout.
 * - MEDIUM confidence (55..84%) -> Top-3 large ProductVectorIcon picture cards; tapping
 *   the right picture permanently teaches LocalVoiceAliasStore that user's pronunciation!
 * - Non-Edible hazard badge prevents mixing Pooja/Lamp items into cooking orders.
 */
@Composable
fun VoiceDisambiguationSheet(
    initialQuery: String,
    catalog: List<CatalogDisplayItem>,
    corpusEntries: List<SttProductEntry>,
    onConfirmLines: (List<VoicePosLine>) -> Unit,
    onAliasLearned: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val L = PanIndiaStrings.current()
    val activeLang = LocalIndiaLang.current.code
    val catalogMap = remember(catalog) { catalog.associateBy { it.productId } }
    val phoneticIndex = remember(catalog, corpusEntries) {
        if (catalog.size > 400) PhoneticInvertedIndex.build(catalog, corpusEntries) else null
    }

    // Resolve @Composable strings once here so non-composable callbacks only touch plain Strings
    val msgNoSpeech = PanIndiaStrings.biText(
        "No speech detected. Tap 🎤 and try again.",
        "குரல் கேட்கவில்லை. 🎤 தட்டி மீண்டும் சொல்லுங்கள்."
    )
    val msgSpeakPrompt = PanIndiaStrings.biText(
        "Speak item & qty or ₹",
        "பொருள் + அளவு அல்லது ₹ சொல்லுங்கள்"
    )
    val msgInstallPlugin = PanIndiaStrings.biText(
        "Install 636mecheri Tamil Voice APK for 100% offline Tamil mic.",
        "100% ஆஃப்லைன் தமிழ் மைக்கிற்கு 636mecheri Tamil Voice ஆப்பை நிறுவவும்."
    )
    val msgCompanionMissing = PanIndiaStrings.biText(
        "Offline Tamil Voice Companion APK not installed yet. Type Tamil/Tanglish below or share the Companion APK offline.",
        "636mecheri தமிழ் குரல் துணை ஆப் இன்னும் நிறுவப்படவில்லை. கீழே தமிழ்/தங்கிலீஷ் தட்டச்சு செய்யலாம் அல்லது துணை ஆப்பை ஆஃப்லைனில் நிறுவவும்."
    )

    var queryText by remember(initialQuery) { mutableStateOf(initialQuery) }
    var aliasTick by remember { mutableIntStateOf(0) }
    var statusNotice by remember { mutableStateOf("") }
    val personalAliases = remember(ctx, aliasTick) { LocalVoiceAliasStore.getAll(ctx) }
    val pluginStatus = remember(ctx) { OfflineVoicePluginContract.detectStatus(ctx) }

    val parseResult = remember(queryText, catalog, corpusEntries, personalAliases, phoneticIndex) {
        if (queryText.isBlank()) null
        else if (phoneticIndex != null) {
            OfflineVoicePosParser.parseWithIndex(queryText, catalog, phoneticIndex, corpusEntries, personalAliases)
        } else {
            OfflineVoicePosParser.parse(queryText, catalog, corpusEntries, personalAliases)
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val transcripts = OfflineVoicePluginContract.extractTranscriptsFromResult(res.data)
            val best = transcripts.firstOrNull().orEmpty()
            if (best.isNotBlank()) {
                queryText = best
                statusNotice = ""
            } else {
                statusNotice = msgNoSpeech
            }
        }
    }

    fun launchOfflineMic() {
        val intent = OfflineVoicePluginContract.buildBestAvailableIntent(
            ctx = ctx,
            langCode = activeLang,
            prompt = msgSpeakPrompt
        )
        if (intent != null) {
            runCatching { voiceLauncher.launch(intent) }.onFailure {
                statusNotice = msgInstallPlugin
            }
        } else {
            statusNotice = msgCompanionMissing
        }
    }

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(0.95f).imePadding().heightIn(max = 660.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            PanIndiaStrings.biText("🎤 Offline Tamil & Tanglish Voice", "🎤 ஆஃப்லைன் தமிழ் & தங்கிலீஷ் குரல்"),
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val badgeTxt = when (pluginStatus) {
                            VoicePluginStatus.COMPANION_READY -> PanIndiaStrings.biText("✅ Tamil Voice Plugin Ready (0% Net)", "✅ தமிழ் குரல் துணை ஆப் தயார் (0% நெட்)")
                            VoicePluginStatus.SYSTEM_OFFLINE_FALLBACK -> PanIndiaStrings.biText("📱 Device Mic Ready • Install Tamil Plugin for full offline", "📱 போன் மைக் தயார் • முழு தமிழுக்கு துணை ஆப் நிறுவவும்")
                            VoicePluginStatus.NEEDS_COMPANION -> PanIndiaStrings.biText("📥 Companion APK Optional • Type or Tap Pictures", "📥 துணை ஆப் விருப்பம் • தட்டச்சு அல்லது படத்தைத் தட்டவும்")
                        }
                        Text(badgeTxt, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onDismiss, Modifier.size(30.dp)) { Text("✕", fontSize = 14.sp) }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = ::launchOfflineMic,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 52.dp)
                    ) {
                        Text("🎤", fontSize = 20.sp)
                    }
                    OutlinedTextField(
                        value = queryText,
                        onValueChange = { queryText = it },
                        label = { Text(PanIndiaStrings.biText("e.g. manja podi 50g / 20 rooba", "எ.கா. மஞ்ச பொடி 50g / 20 ரூபா")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (statusNotice.isNotBlank()) {
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(statusNotice, fontSize = 11.sp, modifier = Modifier.padding(8.dp))
                    }
                }

                Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val pv = parseResult
                    if (pv != null) {
                        if (pv.lines.isNotEmpty()) {
                            val firstMatchedLine = pv.lines.first()
                            val firstMatchedProd = catalogMap[firstMatchedLine.productId]
                            val firstMatchedName = firstMatchedProd?.let {
                                PanIndiaProduceNames.displayName(it.productId, it.nameEn, it.nameTa)
                            } ?: firstMatchedLine.displayName

                            Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        PanIndiaStrings.biText("✅ Matched (${pv.lines.size})", "✅ பொருந்தியவை (${pv.lines.size})"),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    pv.lines.forEach { ln ->
                                        val prod = catalogMap[ln.productId]
                                        val dispName = prod?.let { PanIndiaProduceNames.displayName(it.productId, it.nameEn, it.nameTa) } ?: ln.displayName
                                        val qtyTxt = TamilNaduUnitEngine.formatQty(ln.qtyMilli, ln.unit)
                                        val rsTxt = "₹${SellerSlotEditorMath.formatPaiseCompact(ln.estimatedPaise)}"
                                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                                if (prod != null) {
                                                    ProductVectorIcon(prod.productId, prod.nameEn, 36, prod.categoryCode, prod.nameTa, prod.iconResName)
                                                }
                                                Column {
                                                    Text(dispName, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    val sub = buildString {
                                                        append("$qtyTxt • $rsTxt")
                                                        if (ln.matchedViaPersonalMemory) append(" • ★")
                                                        if (ln.isNonEdible) append(" • ⚠️")
                                                    }
                                                    Text(sub, fontSize = 11.sp, color = if (ln.isNonEdible) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                            IconButton(
                                                onClick = {
                                                    OfflineVoiceHelper.speakCoreProductLine(ctx, dispName, "", ln.estimatedPaise, qtyTxt, ln.isNonEdible)
                                                },
                                                modifier = Modifier.size(34.dp)
                                            ) { Text("🔊", fontSize = 16.sp) }
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            OfflineVoiceHelper.speakCoreProductLine(
                                                ctx, firstMatchedName, "", firstMatchedLine.estimatedPaise,
                                                TamilNaduUnitEngine.formatQty(firstMatchedLine.qtyMilli, firstMatchedLine.unit),
                                                firstMatchedLine.isNonEdible
                                            )
                                            onConfirmLines(pv.lines)
                                            onDismiss()
                                        },
                                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 46.dp)
                                    ) {
                                        Text("✅ ${PanIndiaStrings.biText("Add All to Cart / Bill", "அனைத்தையும் சேர்")}", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        val uncertainGroups = pv.suggestions.filter { it.confidenceTier != VoiceConfidenceTier.HIGH }
                        uncertainGroups.forEach { grp ->
                            if (grp.topCandidates.isNotEmpty()) {
                                Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            PanIndiaStrings.biText(
                                                "Tap the right picture for \"${grp.spokenPhrase}\" (saved for next time):",
                                                "\"${grp.spokenPhrase}\" — சரியான படத்தைத் தட்டவும் (அடுத்த முறை தானாகப் புரியும்):"
                                            ),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                        if (grp.hasNonEdibleConflict) {
                                            Text(
                                                PanIndiaStrings.biText("⚠️ Cooking & Non-Edible items separated below.", "⚠️ சமையல் மற்றும் பூஜை/சுத்தம் பொருட்கள் கீழே பிரிக்கப்பட்டுள்ளன."),
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.error,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        grp.topCandidates.forEach { cand ->
                                            val prod = catalogMap[cand.productId]
                                            val dispName = prod?.let { PanIndiaProduceNames.displayName(it.productId, it.nameEn, it.nameTa) } ?: cand.displayName
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface,
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                modifier = Modifier.fillMaxWidth().clickable {
                                                    LocalVoiceAliasStore.learn(ctx, grp.spokenPhrase, cand.productId)
                                                    aliasTick++
                                                    onAliasLearned()
                                                    if (prod != null) {
                                                        val line = OfflineVoicePosParser.buildLineForCandidate(
                                                            prod = prod,
                                                            amount = grp.qtyAmount,
                                                            unitKindName = grp.unitKindName,
                                                            preferLoose = grp.preferLoose,
                                                            isNonEdible = cand.isNonEdible
                                                        )
                                                        OfflineVoiceHelper.speakCoreProductLine(
                                                            ctx, dispName, "", line.estimatedPaise,
                                                            TamilNaduUnitEngine.formatQty(line.qtyMilli, line.unit), cand.isNonEdible
                                                        )
                                                        onConfirmLines(listOf(line))
                                                        onDismiss()
                                                    }
                                                }
                                            ) {
                                                Row(Modifier.fillMaxWidth().padding(10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                                                        if (prod != null) {
                                                            ProductVectorIcon(prod.productId, prod.nameEn, 44, prod.categoryCode, prod.nameTa, prod.iconResName)
                                                        }
                                                        Column {
                                                            Text(dispName, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                            val priceTxt = if (cand.pricePaise > 0L) "₹${SellerSlotEditorMath.formatPaiseCompact(cand.pricePaise)}/${cand.unit}" else cand.unit
                                                            val tag = if (cand.isNonEdible) " • ⚠️ Non-Edible" else ""
                                                            Text("$priceTxt$tag", fontSize = 11.sp, color = if (cand.isNonEdible) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                                                        }
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            OfflineVoiceHelper.speakCoreProductLine(ctx, dispName, "", cand.pricePaise, "", cand.isNonEdible)
                                                        },
                                                        modifier = Modifier.size(36.dp)
                                                    ) { Text("🔊", fontSize = 16.sp) }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Surface(color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        PanIndiaStrings.biText(
                                            "Could not understand \"${grp.spokenPhrase}\". Speak slowly or tap 🎤 again.",
                                            "\"${grp.spokenPhrase}\" புரியவில்லை. மெதுவாக மீண்டும் சொல்லுங்கள்."
                                        ),
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), Arrangement.End) {
                    TextButton(onDismiss) { Text(L.cancel) }
                }
            }
        }
    }
}
