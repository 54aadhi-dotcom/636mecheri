package com.mecheri636.offline.legal

import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.ui.legal.FullOfflineLegalBottomSheetContent
import com.mecheri636.offline.ui.theme.RuralColors
import com.mecheri636.offline.ui.theme.RuralShapes
import com.mecheri636.offline.ui.theme.RuralTouch
import com.mecheri636.offline.ui.theme.RuralTypography
import com.mecheri636.offline.ui.theme.rememberAdaptiveLayout
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object LegalShareDisclaimerHelper {
    const val QR_POLICY_TAG = "PV:$CURRENT_LEGAL_POLICY_VERSION"

    const val SHARE_FOOTER_TA =
        "ℹ️ 636mecheri இலவச ஆஃப்லைன் தகவல் பகிர்வுக் கருவி மட்டுமே (ஆர்டர்/ரசீது அல்ல). விலை, எடை, தரம் மற்றும் பணப் பரிமாற்றத்தை வாங்குபவரும் விற்பவரும் நேரடியாகச் சரிபார்க்கவும். செயலிக்கு எவ்விதப் பொறுப்பும் இல்லை."

    const val SHARE_FOOTER_EN =
        "ℹ️ 636mecheri is a 100% free offline info-sharing notepad only (not a binding agreement or receipt). Buyer & seller must directly verify price, weight, quality & settlement face-to-face. Zero app liability."

    val BILINGUAL_SHARE_FOOTER: String =
        "$SHARE_FOOTER_TA\n$SHARE_FOOTER_EN\n[Policy $CURRENT_LEGAL_POLICY_VERSION]"

    fun appendBilingualDisclaimer(rawShareText: String): String {
        val clean = rawShareText.trim()
        if (clean.contains(CURRENT_LEGAL_POLICY_VERSION)) return clean
        return "$clean\n\n------------------------------\n$BILINGUAL_SHARE_FOOTER"
    }

    fun formatLocalTimestamp(epochMs: Long): String {
        if (epochMs <= 0L) return "Not recorded"
        val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
        return fmt.format(Date(epochMs))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RuralLegalAndPrivacyStatusSheet(
    isTamil: Boolean,
    receipt: ConsentAuditReceipt,
    gateMode: ConsentGateMode = ConsentGateMode.EVERY_LAUNCH_ALL_CHECKBOXES,
    onReverifyConsentNow: () -> Unit,
    onEraseAllLocalAppData: () -> Unit,
    onDismiss: () -> Unit
) {
    val legalCtx = LocalContext.current
    val activeCodeNow = com.mecheri636.offline.ui.catalog.LocalIndiaLang.current.code.lowercase()
    val initLegalCode = remember(activeCodeNow, isTamil) {
        if (activeCodeNow == "en" && isTamil) "ta" else activeCodeNow
    }
    var showFullLegalDoc by remember { mutableStateOf(false) }
    var confirmingErase by remember { mutableStateOf(false) }
    var hoistedLegalCode by remember(initLegalCode) { mutableStateOf(initLegalCode) }
    DisposableEffect(Unit) {
        onDispose { com.mecheri636.offline.ui.catalog.OfflineVoiceHelper.stop(legalCtx) }
    }

    com.mecheri636.offline.ui.screens.RotationSafeModalBottomSheet(
        onDismissRequest = {
            com.mecheri636.offline.ui.catalog.OfflineVoiceHelper.stop(legalCtx)
            onDismiss()
        },
        shape = RuralShapes.Sheet,
        containerColor = RuralColors.CanvasWhite
    ) {
        if (showFullLegalDoc) {
            FullOfflineLegalBottomSheetContent(
                initialTamil = isTamil,
                policyVersion = CURRENT_LEGAL_POLICY_VERSION,
                onClose = {
                    com.mecheri636.offline.ui.catalog.OfflineVoiceHelper.stop(legalCtx)
                    showFullLegalDoc = false
                },
                selectedCodeOverride = hoistedLegalCode,
                onSelectedCodeChange = { hoistedLegalCode = it },
                stopVoiceOnDispose = false
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = RuralTouch.SpaceLG)
                    .padding(bottom = RuralTouch.SpaceXL),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "🛡️ " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Legal, Privacy & Data Safety", "சட்டம், தனியுரிமை & தரவுப் பாதுகாப்பு"),
                    style = RuralTypography.ScreenTitle,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )

                Surface(
                    shape = RuralShapes.Card,
                    color = RuralColors.RetailSoftBg,
                    border = BorderStroke(1.5.dp, RuralColors.RetailPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "🌿 " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("100% Free Offline Info-Sharing Tool", "100% இலவச ஆஃப்லைன் தகவல் பகிர்வுக் கருவி"),
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = RuralColors.RetailPrimary
                        )
                        Text(
                            text = com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText(
                                "0 Servers • 0 Internet Permission • 0 Ads • 0 Payment Handling. All data stays strictly on your own phone.",
                                "0 சர்வர் • 0 இணைய அனுமதி • 0 விளம்பரம் • 0 பணப் பரிமாற்றம். உங்கள் தரவு உங்கள் போனில் மட்டுமே உள்ளது."
                            ),
                            fontSize = 13.5.sp,
                            lineHeight = 1.40.em,
                            color = RuralColors.TextPrimary
                        )
                    }
                }

                Surface(
                    shape = RuralShapes.Card,
                    color = RuralColors.WarmCanvas,
                    border = BorderStroke(1.5.dp, RuralColors.CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "✅ " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Local Consent Verification Receipt", "உங்கள் உள்ளூர் உறுதிமொழிப் பதிவு"),
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = RuralColors.TextPrimary
                        )
                        HorizontalDivider(color = RuralColors.CardBorder)
                        LegalReceiptRow(
                            label = com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Policy Version", "கொள்கை பதிப்பு"),
                            value = receipt.policyVersion.ifBlank { CURRENT_LEGAL_POLICY_VERSION }
                        )
                        LegalReceiptRow(
                            label = com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Verified Boxes", "சரிபார்த்த பெட்டிகள்"),
                            value = "${receipt.verifiedCheckboxKeys.size} / ${ConsentAuditReceipt.REQUIRED_CHECKBOX_KEYS.size}"
                        )
                        LegalReceiptRow(
                            label = com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Language", "மொழி"),
                            value = receipt.langCode.uppercase(Locale.ENGLISH)
                        )
                        LegalReceiptRow(
                            label = com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Last Verified", "கடைசி சரிபார்ப்பு"),
                            value = LegalShareDisclaimerHelper.formatLocalTimestamp(receipt.acceptedEpochMs)
                        )
                        LegalReceiptRow(
                            label = com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Gate Mode", "சரிபார்ப்பு முறை"),
                            value = if (gateMode == ConsentGateMode.EVERY_LAUNCH_ALL_CHECKBOXES) {
                                com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Every Launch (5/5)", "ஒவ்வொரு திறப்பிலும் (5/5)")
                            } else {
                                com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Versioned + Quick Confirm", "பதிப்பு + விரைவு உறுதி")
                            }
                        )
                    }
                }

                Surface(
                    shape = RuralShapes.Button,
                    color = RuralColors.WholesalePrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = RuralTouch.PrimaryCtaHeight)
                        .clickable(role = Role.Button) { showFullLegalDoc = true }
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "📄 " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Read Full Terms & Privacy Policy", "முழு விதிமுறைகள் & தனியுரிமைப் படி"),
                            style = RuralTypography.PrimaryCtaLabel,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Surface(
                    shape = RuralShapes.Button,
                    color = RuralColors.CanvasWhite,
                    border = BorderStroke(1.8.dp, RuralColors.RetailPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = RuralTouch.MinTapTarget)
                        .clickable(role = Role.Button) {
                            onDismiss()
                            onReverifyConsentNow()
                        }
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "🔁 " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Re-Verify 5 Agreement Boxes Now", "5 உறுதிமொழிப் பெட்டிகளை மீண்டும் சரிபார்"),
                            fontSize = 15.sp,
                            lineHeight = 1.38.em,
                            fontWeight = FontWeight.ExtraBold,
                            color = RuralColors.RetailPrimary,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                HorizontalDivider(color = RuralColors.CardBorder)

                if (!confirmingErase) {
                    Surface(
                        shape = RuralShapes.Button,
                        color = RuralColors.DangerSoftBg,
                        border = BorderStroke(1.8.dp, RuralColors.DangerRed),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = RuralTouch.PrimaryCtaHeight)
                            .clickable(role = Role.Button) { confirmingErase = true }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "🗑️ " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Erase All Local Data (DPDPA 2023)", "அனைத்து உள்ளூர் தரவையும் அழி (DPDPA)"),
                                fontSize = 16.sp,
                                lineHeight = 1.38.em,
                                fontWeight = FontWeight.ExtraBold,
                                color = RuralColors.DangerRed,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RuralShapes.Card,
                        color = RuralColors.DangerSoftBg,
                        border = BorderStroke(2.dp, RuralColors.DangerRed),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "⚠️ " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText(
                                    "All saved lists, seller prices, and local consent records on this phone will be permanently deleted. Continue?",
                                    "சேமித்த பட்டியல்கள், கடை விலைகள் & உறுதிமொழிப் பதிவுகள் அனைத்தும் இந்த போனிலிருந்து நிரந்தரமாக அழியும். தொடரவா?"
                                ),
                                fontSize = 14.sp,
                                lineHeight = 1.38.em,
                                fontWeight = FontWeight.ExtraBold,
                                color = RuralColors.DangerRed
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RuralShapes.Button,
                                    color = RuralColors.CanvasWhite,
                                    border = BorderStroke(1.5.dp, RuralColors.TextPrimary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = RuralTouch.MinTapTarget)
                                        .clickable(role = Role.Button) { confirmingErase = false }
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = com.mecheri636.offline.ui.catalog.PanIndiaStrings.biAuto("No, Cancel", "இல்லை (ரத்து)"),
                                            fontSize = 15.sp,
                                            lineHeight = 1.35.em,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = RuralColors.TextPrimary,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                                Surface(
                                    shape = RuralShapes.Button,
                                    color = RuralColors.DangerRed,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = RuralTouch.MinTapTarget)
                                        .clickable(role = Role.Button) {
                                            confirmingErase = false
                                            onEraseAllLocalAppData()
                                            onDismiss()
                                        }
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = com.mecheri636.offline.ui.catalog.PanIndiaStrings.biAuto("Yes, Erase All", "ஆம், அழி"),
                                            fontSize = 15.sp,
                                            lineHeight = 1.35.em,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = RuralColors.TextOnDark,
                                            textAlign = TextAlign.Center
                                        )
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

@Composable
private fun LegalReceiptRow(label: String, value: String) {
    val adaptive = rememberAdaptiveLayout()
    if (adaptive.isLargeFont) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                fontSize = 13.5.sp,
                lineHeight = 1.38.em,
                fontWeight = FontWeight.SemiBold,
                color = RuralColors.TextSecondary
            )
            Text(
                text = value,
                fontSize = 14.sp,
                lineHeight = 1.38.em,
                fontWeight = FontWeight.ExtraBold,
                color = RuralColors.TextPrimary
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 13.5.sp,
                lineHeight = 1.38.em,
                fontWeight = FontWeight.SemiBold,
                color = RuralColors.TextSecondary,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = value,
                fontSize = 14.sp,
                lineHeight = 1.38.em,
                fontWeight = FontWeight.ExtraBold,
                color = RuralColors.TextPrimary,
                textAlign = TextAlign.End
            )
        }
    }
}
