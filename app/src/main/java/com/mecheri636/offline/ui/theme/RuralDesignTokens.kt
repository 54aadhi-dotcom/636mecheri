package com.mecheri636.offline.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * RuralDesignTokens.kt — Outdoor Sunlight WCAG AAA Colors, Ergonomic Touch Targets & Shapes
 * for 636mecheri (com.mecheri636.offline).
 */
object RuralColors {
    val WarmCanvas = Color(0xFFFAF9F6)
    val CanvasWhite = Color(0xFFFFFFFF)
    val CardSurface = Color(0xFFFFFFFF)
    val CardBorder = Color(0xFFD1D5DB)

    val TextPrimary = Color(0xFF111111)
    val TextSecondary = Color(0xFF4B5563)
    val TextOnDark = Color(0xFFFFFFFF)

    val RetailPrimary = Color(0xFF14532D)
    val RetailSoftBg = Color(0xFFDCFCE7)

    val WholesalePrimary = Color(0xFF0D3B66)
    val WholesaleSoftBg = Color(0xFFE0F2FE)

    val SellerPrimary = Color(0xFF9A3412)
    val SellerSoftBg = Color(0xFFFFEDD5)

    val VoiceMicBlue = Color(0xFF1E3A8A)

    val WarningAmberBg = Color(0xFFFEF3C7)
    val WarningAmberText = Color(0xFF78350F)

    val DangerRed = Color(0xFF991B1B)
    val DangerSoftBg = Color(0xFFFEE2E2)

    val PriceGreen = Color(0xFF14532D)
    val PriceWholesale = Color(0xFF0D3B66)

    val DietVegGreen = Color(0xFF15803D)
    val DietEggAmber = Color(0xFFB45309)
    val DietNonVegRed = Color(0xFFB91C1C)
    val DietNaturalLeaf = Color(0xFF6B21A8)
}

object RuralTouch {
    val MinTapTarget = 48.dp
    val PrimaryCtaHeight = 56.dp
    val StepperHeight = 48.dp
    val FloatingAddSize = 44.dp
    val BottomNavHeight = 68.dp
    val LeftRailWidth = 92.dp
    val ActiveRailBarWidth = 4.dp

    val SpaceXS = 4.dp
    val SpaceSM = 8.dp
    val SpaceMD = 12.dp
    val SpaceLG = 16.dp
    val SpaceXL = 24.dp
}

object RuralShapes {
    val Card = RoundedCornerShape(14.dp)
    val Button = RoundedCornerShape(12.dp)
    val Pill = RoundedCornerShape(999.dp)
    val Badge = RoundedCornerShape(6.dp)
    val Sheet = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
}

object RuralTypography {
    val ScreenTitle = TextStyle(
        fontSize = 21.sp,
        lineHeight = 1.38.em,
        fontWeight = FontWeight.ExtraBold,
        color = RuralColors.TextPrimary
    )
    val SectionHeader = TextStyle(
        fontSize = 18.sp,
        lineHeight = 1.38.em,
        fontWeight = FontWeight.ExtraBold,
        color = RuralColors.TextPrimary
    )
    val ProductNameTamil = TextStyle(
        fontSize = 16.sp,
        lineHeight = 1.40.em,
        fontWeight = FontWeight.ExtraBold,
        color = RuralColors.TextPrimary
    )
    val ProductNameEnglish = TextStyle(
        fontSize = 13.sp,
        lineHeight = 1.38.em,
        fontWeight = FontWeight.Medium,
        color = RuralColors.TextSecondary
    )
    val PrimaryCtaLabel = TextStyle(
        fontSize = 17.sp,
        lineHeight = 1.38.em,
        fontWeight = FontWeight.ExtraBold,
        color = RuralColors.TextOnDark
    )
    val PillLabel = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.ExtraBold,
        color = RuralColors.TextPrimary
    )
    val NavTabLabel = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.ExtraBold,
        color = RuralColors.TextSecondary
    )
}

@Immutable
data class AdaptiveLayoutState(
    val isCompactHeight: Boolean,
    val isLargeFont: Boolean,
    val isTabletWidth: Boolean
)

@Composable
fun rememberAdaptiveLayout(): AdaptiveLayoutState {
    val cfg = LocalConfiguration.current
    val density = LocalDensity.current
    return AdaptiveLayoutState(
        isCompactHeight = cfg.screenHeightDp < 500,
        isLargeFont = density.fontScale >= 1.35f,
        isTabletWidth = cfg.screenWidthDp >= 600
    )
}
