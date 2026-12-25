package com.mecheri636.offline.legal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.ui.legal.FullOfflineLegalBottomSheetContent
import com.mecheri636.offline.ui.theme.RuralColors
import com.mecheri636.offline.ui.theme.RuralShapes
import com.mecheri636.offline.ui.theme.RuralTouch
import com.mecheri636.offline.ui.theme.RuralTypography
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showFullLegalDoc by remember { mutableStateOf(false) }
    var confirmingErase by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RuralShapes.Sheet,
        containerColor = RuralColors.CanvasWhite
    ) {
        if (showFullLegalDoc) {
            FullOfflineLegalBottomSheetContent(
                initialTamil = isTamil,
                policyVersion = CURRENT_LEGAL_POLICY_VERSION,
                onClose = { showFullLegalDoc = false }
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
                    text = if (isTamil) "🛡️ சட்டம், தனியுரிமை & தரவுப் பாதுகாப்பு"
                    else "🛡️ Legal, Privacy & Data Safety",
                    style = RuralTypography.ScreenTitle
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
                            text = if (isTamil) "🌿 100% இலவச ஆஃப்லைன் தகவல் பகிர்வுக் கருவி"
                            else "🌿 100% Free Offline Info-Sharing Tool",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = RuralColors.RetailPrimary
                        )
                        Text(
                            text = if (isTamil) {
                                "0 சர்வர் • 0 இணைய அனுமதி • 0 விளம்பரம் • 0 பணப் பரிமாற்றம். உங்கள் தரவு உங்கள் போனில் மட்டுமே உள்ளது."
                            } else {
                                "0 Servers • 0 Internet Permission • 0 Ads • 0 Payment Handling. All data stays strictly on your own phone."
                            },
                            fontSize = 13.5.sp,
                            lineHeight = 18.sp,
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
                            text = if (isTamil) "✅ உங்கள் உள்ளூர் உறுதிமொழிப் பதிவு"
                            else "✅ Local Consent Verification Receipt",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = RuralColors.TextPrimary
                        )
                        HorizontalDivider(color = RuralColors.CardBorder)
                        LegalReceiptRow(
                            label = if (isTamil) "கொள்கை பதிப்பு" else "Policy Version",
                            value = receipt.policyVersion.ifBlank { CURRENT_LEGAL_POLICY_VERSION }
                        )
                        LegalReceiptRow(
                            label = if (isTamil) "சரிபார்த்த பெட்டிகள்" else "Verified Boxes",
                            value = "${receipt.verifiedCheckboxKeys.size} / ${ConsentAuditReceipt.REQUIRED_CHECKBOX_KEYS.size}"
                        )
                        LegalReceiptRow(
                            label = if (isTamil) "மொழி" else "Language",
                            value = receipt.langCode.uppercase(Locale.ENGLISH)
                        )
                        LegalReceiptRow(
                            label = if (isTamil) "கடைசி சரிபார்ப்பு" else "Last Verified",
                            value = LegalShareDisclaimerHelper.formatLocalTimestamp(receipt.acceptedEpochMs)
                        )
                        LegalReceiptRow(
                            label = if (isTamil) "சரிபார்ப்பு முறை" else "Gate Mode",
                            value = if (gateMode == ConsentGateMode.EVERY_LAUNCH_ALL_CHECKBOXES) {
                                if (isTamil) "ஒவ்வொரு திறப்பிலும் (5/5)" else "Every Launch (5/5)"
                            } else {
                                if (isTamil) "பதிப்பு + விரைவு உறுதி" else "Versioned + Quick Confirm"
                            }
                        )
                    }
                }

                Surface(
                    shape = RuralShapes.Button,
                    color = RuralColors.WholesalePrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(RuralTouch.PrimaryCtaHeight)
                        .clickable(role = Role.Button) { showFullLegalDoc = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isTamil) "📄 முழு விதிமுறைகள் & தனியுரிமைப் படி"
                            else "📄 Read Full Terms & Privacy Policy",
                            style = RuralTypography.PrimaryCtaLabel
                        )
                    }
                }

                Surface(
                    shape = RuralShapes.Button,
                    color = RuralColors.CanvasWhite,
                    border = BorderStroke(1.8.dp, RuralColors.RetailPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(RuralTouch.MinTapTarget)
                        .clickable(role = Role.Button) {
                            onDismiss()
                            onReverifyConsentNow()
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isTamil) "🔁 5 உறுதிமொழிப் பெட்டிகளை மீண்டும் சரிபார்"
                            else "🔁 Re-Verify 5 Agreement Boxes Now",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = RuralColors.RetailPrimary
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
                            .height(RuralTouch.PrimaryCtaHeight)
                            .clickable(role = Role.Button) { confirmingErase = true }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (isTamil) "🗑️ அனைத்து உள்ளூர் தரவையும் அழி (DPDPA)"
                                else "🗑️ Erase All Local Data (DPDPA 2023)",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RuralColors.DangerRed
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
                                text = if (isTamil) {
                                    "⚠️ சேமித்த பட்டியல்கள், கடை விலைகள் & உறுதிமொழிப் பதிவுகள் அனைத்தும் இந்த போனிலிருந்து நிரந்தரமாக அழியும். தொடரவா?"
                                } else {
                                    "⚠️ All saved lists, seller prices, and local consent records on this phone will be permanently deleted. Continue?"
                                },
                                fontSize = 14.sp,
                                lineHeight = 19.sp,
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
                                        .height(RuralTouch.MinTapTarget)
                                        .clickable(role = Role.Button) { confirmingErase = false }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (isTamil) "இல்லை (ரத்து)" else "No, Cancel",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = RuralColors.TextPrimary
                                        )
                                    }
                                }
                                Surface(
                                    shape = RuralShapes.Button,
                                    color = RuralColors.DangerRed,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(RuralTouch.MinTapTarget)
                                        .clickable(role = Role.Button) {
                                            confirmingErase = false
                                            onEraseAllLocalAppData()
                                            onDismiss()
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (isTamil) "ஆம், அழி" else "Yes, Erase All",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = RuralColors.TextOnDark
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = RuralColors.TextSecondary
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = RuralColors.TextPrimary
        )
    }
}
