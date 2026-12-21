package com.mecheri636.offline.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.qr.ZeroTrustCartValidator
import com.mecheri636.offline.ui.catalog.PanIndiaLanguageEngine
import com.mecheri636.offline.ui.catalog.PanIndiaStrings

/**
 * Core 6-Field Design System Tokens & Reusable Atoms:
 * - Sunlight Light (#F5F5F5 / #333333) + Pitch-Black OLED (#000000) palette.
 * - Tabular numerals ("tnum") for crisp ₹ price alignment.
 * - Semantic Veg/Non-Veg/Safety/Milk-fat badges + Locked Black-on-White QR Banner.
 */
object Core6Palette {
    val LightBg = Color(0xFFF5F5F5)
    val LightInk = Color(0xFF333333)
    val OledPitchBlack = Color(0xFF000000)
    val QrPureWhite = Color(0xFFFFFFFF)
    val QrPureBlack = Color(0xFF000000)

    val VegGreen = Color(0xFF1B8A3D)
    val EggAmber = Color(0xFFD97706)
    val NonVegRed = Color(0xFFC62828)

    val HazardRedBg = Color(0xFFFFEBEE)
    val HazardRedInk = Color(0xFFB71C1C)
    val PoojaSaffronBg = Color(0xFFFFF3E0)
    val PoojaSaffronInk = Color(0xFFE65100)
    val DiscreetVioletBg = Color(0xFFF3E5F5)
    val DiscreetVioletInk = Color(0xFF6A1B9A)
    val SafeBannerBg = Color(0xFFE8F5E9)
    val SafeBannerInk = Color(0xFF1B5E20)

    val MilkBlue = Color(0xFF1976D2)
    val MilkGreen = Color(0xFF2E7D32)
    val MilkOrange = Color(0xFFEF6C00)
    val MilkPink = Color(0xFFD81B60)
}

@Composable
fun TabularRupeeText(
    paise: Long,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 15.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    val rs = paise / 100L
    val rem = kotlin.math.abs(paise % 100L)
    val formatted = if (rem == 0L) "₹$rs" else "₹$rs.%02d".format(rem)
    Text(
        text = PanIndiaLanguageEngine.ltrAmount(formatted),
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        style = TextStyle(fontFeatureSettings = "tnum")
    )
}

@Composable
fun DietDotBadge(dietDot: Int, modifier: Modifier = Modifier) {
    if (dietDot == ZeroTrustCartValidator.DIET_NA) return
    val dotColor = when (dietDot) {
        ZeroTrustCartValidator.DIET_VEG -> Core6Palette.VegGreen
        ZeroTrustCartValidator.DIET_EGG -> Core6Palette.EggAmber
        ZeroTrustCartValidator.DIET_NONVEG -> Core6Palette.NonVegRed
        else -> return
    }
    val desc = when (dietDot) {
        ZeroTrustCartValidator.DIET_VEG -> "Veg"
        ZeroTrustCartValidator.DIET_EGG -> "Egg"
        else -> "Non-Veg"
    }
    Box(
        modifier = modifier
            .size(14.dp)
            .border(1.5.dp, dotColor, RoundedCornerShape(3.dp))
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
    }
}

@Composable
fun SafetyClassChip(safetyClass: Int, modifier: Modifier = Modifier) {
    val core = PanIndiaStrings.core6Current()
    val (bg, fg, label) = when (safetyClass) {
        ZeroTrustCartValidator.SAFE_HAZARD_CHEM -> Triple(Core6Palette.HazardRedBg, Core6Palette.HazardRedInk, "🔴 ${core.separateHazardBag}")
        ZeroTrustCartValidator.SAFE_NON_EDIBLE_POOJA -> Triple(Core6Palette.PoojaSaffronBg, Core6Palette.PoojaSaffronInk, "🪔 POOJA — NOT EDIBLE")
        ZeroTrustCartValidator.SAFE_PRIVACY -> Triple(Core6Palette.DiscreetVioletBg, Core6Palette.DiscreetVioletInk, "🔒 ${core.discreetPaperWrap}")
        else -> return
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

/**
 * Locked high-contrast safety banner shown on QR cards so rural buyers & elders never
 * confuse Catalog/Cart QR codes with UPI payment QRs.
 */
@Composable
fun CatalogOnlyQrSafetyBanner(modifier: Modifier = Modifier) {
    val core = PanIndiaStrings.core6Current()
    Surface(
        color = Core6Palette.SafeBannerBg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = "📋 ${core.catalogOnlyBanner}",
            color = Core6Palette.SafeBannerInk,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

/**
 * Quiet, respectful 48dp+ thumb button for silent 2-tap hygiene access without speaking aloud.
 */
@Composable
fun DiscreetPersonalCareShortcutButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val core = PanIndiaStrings.core6Current()
    FilledTonalButton(
        onClick = onClick,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = Core6Palette.DiscreetVioletBg,
            contentColor = Core6Palette.DiscreetVioletInk
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("🔒", fontSize = 14.sp)
            Text(core.personalCareSilent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
