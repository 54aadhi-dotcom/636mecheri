package com.mecheri636.offline.ui.catalog

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.R

data class HybridVisualSpec(
    val symbol: String,
    val bgColor: Color,
    val borderColor: Color,
    val isMonogram: Boolean = false,
    @DrawableRes val vectorResId: Int? = null
)

object SmartHybridIconEngine {

    private val BY_ID_VECTOR: Map<Int, Int> = mapOf(
        // Grocery: Rice, Dal & Flour (201-214)
        201 to R.drawable.ic_shop_001,
        202 to R.drawable.ic_shop_002,
        203 to R.drawable.ic_shop_003,
        204 to R.drawable.ic_shop_004,
        205 to R.drawable.ic_shop_005,
        206 to R.drawable.ic_shop_006,
        207 to R.drawable.ic_shop_005,
        208 to R.drawable.ic_shop_005,
        209 to R.drawable.ic_shop_007,
        210 to R.drawable.ic_shop_008,
        211 to R.drawable.ic_shop_009,
        212 to R.drawable.ic_shop_008,
        213 to R.drawable.ic_shop_011,
        214 to R.drawable.ic_shop_010,
        // Grocery: Spices & Masala (215-226)
        215 to R.drawable.ic_shop_010,
        216 to R.drawable.ic_shop_010,
        217 to R.drawable.ic_shop_020,
        218 to R.drawable.ic_shop_016,
        219 to R.drawable.ic_shop_017,
        220 to R.drawable.ic_shop_013,
        221 to R.drawable.ic_shop_014,
        222 to R.drawable.ic_shop_015,
        223 to R.drawable.ic_shop_017,
        224 to R.drawable.ic_shop_018,
        225 to R.drawable.ic_shop_019,
        226 to R.drawable.ic_shop_021,
        // Grocery: Oils (227-231)
        227 to R.drawable.ic_shop_024,
        228 to R.drawable.ic_shop_024,
        229 to R.drawable.ic_shop_025,
        230 to R.drawable.ic_shop_024,
        231 to R.drawable.ic_shop_026,
        // Grocery: Tea, Coffee & Snacks (232-236)
        232 to R.drawable.ic_shop_042,
        233 to R.drawable.ic_shop_043,
        234 to R.drawable.ic_shop_047,
        235 to R.drawable.ic_shop_050,
        236 to R.drawable.ic_shop_048,
        // Grocery: Home Essentials (237-240)
        237 to R.drawable.ic_shop_051,
        238 to R.drawable.ic_shop_061,
        239 to R.drawable.ic_shop_064,
        240 to R.drawable.ic_shop_054,
        // Hotel: Tiffin (401-412)
        401 to R.drawable.ic_shop_081,
        402 to R.drawable.ic_shop_082,
        403 to R.drawable.ic_shop_082,
        404 to R.drawable.ic_shop_082,
        405 to R.drawable.ic_shop_082,
        406 to R.drawable.ic_shop_080,
        407 to R.drawable.ic_shop_081,
        408 to R.drawable.ic_shop_082,
        409 to R.drawable.ic_shop_081,
        410 to R.drawable.ic_shop_082,
        411 to R.drawable.ic_shop_082,
        412 to R.drawable.ic_shop_083,
        // Hotel: Meals & Rice (413-420)
        413 to R.drawable.ic_shop_084,
        414 to R.drawable.ic_shop_083,
        415 to R.drawable.ic_shop_084,
        416 to R.drawable.ic_shop_084,
        417 to R.drawable.ic_shop_084,
        418 to R.drawable.ic_shop_002,
        419 to R.drawable.ic_shop_080,
        420 to R.drawable.ic_shop_083,
        // Hotel: Drinks (421-425)
        421 to R.drawable.ic_shop_042,
        422 to R.drawable.ic_shop_043,
        423 to R.drawable.ic_shop_031,
        424 to R.drawable.ic_shop_045,
        425 to R.drawable.ic_shop_045,
        // Meat & Fish (601-620)
        601 to R.drawable.ic_shop_073,
        602 to R.drawable.ic_shop_074,
        603 to R.drawable.ic_shop_073,
        604 to R.drawable.ic_shop_074,
        605 to R.drawable.ic_shop_075,
        606 to R.drawable.ic_shop_075,
        607 to R.drawable.ic_shop_075,
        608 to R.drawable.ic_shop_075,
        609 to R.drawable.ic_shop_076,
        610 to R.drawable.ic_shop_076,
        611 to R.drawable.ic_shop_076,
        612 to R.drawable.ic_shop_077,
        613 to R.drawable.ic_shop_077,
        614 to R.drawable.ic_shop_078,
        615 to R.drawable.ic_shop_079,
        616 to R.drawable.ic_shop_079,
        617 to R.drawable.ic_shop_078,
        618 to R.drawable.ic_shop_080,
        619 to R.drawable.ic_shop_080,
        620 to R.drawable.ic_shop_080,
        // Dairy & Bakery (801-820)
        801 to R.drawable.ic_shop_027,
        802 to R.drawable.ic_shop_028,
        803 to R.drawable.ic_shop_029,
        804 to R.drawable.ic_shop_032,
        805 to R.drawable.ic_shop_030,
        806 to R.drawable.ic_shop_033,
        807 to R.drawable.ic_shop_034,
        808 to R.drawable.ic_shop_026,
        809 to R.drawable.ic_shop_040,
        810 to R.drawable.ic_shop_041,
        811 to R.drawable.ic_shop_036,
        812 to R.drawable.ic_shop_036,
        813 to R.drawable.ic_shop_037,
        814 to R.drawable.ic_shop_047,
        815 to R.drawable.ic_shop_037,
        816 to R.drawable.ic_shop_038,
        817 to R.drawable.ic_shop_038,
        818 to R.drawable.ic_shop_039,
        819 to R.drawable.ic_shop_039,
        820 to R.drawable.ic_shop_035
    )

    private fun inferredCategory(productId: Int, categoryCode: String): String {
        if (categoryCode.isNotBlank()) return categoryCode
        return when (productId) {
            in 201..214 -> "GROC_RICE"
            in 215..226 -> "GROC_SPICE"
            in 227..231 -> "GROC_OIL"
            in 232..236 -> "GROC_SNACK"
            in 237..240 -> "GROC_HOME"
            in 401..412 -> "HOTEL_TIFFIN"
            in 413..420 -> "HOTEL_MEAL"
            in 421..425 -> "HOTEL_DRINK"
            in 601..608 -> "MEAT"
            in 609..617 -> "FISH"
            in 618..620 -> "EGG"
            in 801..810 -> "DAIRY"
            in 811..820 -> "BAKERY"
            else -> if (productId >= 10001) "CUSTOM" else "VEG"
        }
    }

    private fun categoryColors(categoryCode: String): Pair<Color, Color> = when (categoryCode) {
        "GROC_RICE" -> Color(0xFFFFF8E1) to Color(0xFFF57F17)
        "GROC_SPICE" -> Color(0xFFFBE9E7) to Color(0xFFD84315)
        "GROC_OIL" -> Color(0xFFFFFDE7) to Color(0xFFF9A825)
        "GROC_SNACK" -> Color(0xFFEFEBE9) to Color(0xFF6D4C41)
        "GROC_HOME" -> Color(0xFFE3F2FD) to Color(0xFF1565C0)
        "HOTEL_TIFFIN" -> Color(0xFFFFF3E0) to Color(0xFFEF6C00)
        "HOTEL_MEAL" -> Color(0xFFFCE4EC) to Color(0xFFC2185B)
        "HOTEL_DRINK" -> Color(0xFFE8F5E9) to Color(0xFF2E7D32)
        "MEAT" -> Color(0xFFFFEBEE) to Color(0xFFC62828)
        "FISH" -> Color(0xFFE0F7FA) to Color(0xFF00838F)
        "EGG" -> Color(0xFFFFF8E1) to Color(0xFFFF8F00)
        "DAIRY" -> Color(0xFFE8EAF6) to Color(0xFF283593)
        "BAKERY" -> Color(0xFFF3E5F5) to Color(0xFF6A1B9A)
        "PERSONAL_CARE", "HYGIENE", "BABY" -> Color(0xFFF3E5F5) to Color(0xFF6A1B9A)
        "CLEANING", "PEST" -> Color(0xFFE3F2FD) to Color(0xFF1565C0)
        "POOJA" -> Color(0xFFFFF3E0) to Color(0xFFE65100)
        "CUSTOM" -> Color(0xFFEDE7F6) to Color(0xFF4527A0)
        else -> Color(0xFFE8F5E9) to Color(0xFF2E7D32)
    }

    @DrawableRes
    private fun keywordVector(nameEn: String, nameTa: String, categoryCode: String): Int? =
        ShopVectorRegistry.drawableForKey(
            ShopVectorRegistry.resolveKeywordKey(nameEn, nameTa, categoryCode)
        )

    fun resolve(
        productId: Int,
        categoryCode: String,
        nameEn: String,
        nameTa: String,
        iconKey: String? = null
    ): HybridVisualSpec {
        val cat = inferredCategory(productId, categoryCode)
        val (bg, border) = categoryColors(cat)

        if (!iconKey.isNullOrBlank() && (iconKey.startsWith("ic_shop_") || iconKey.startsWith("ic_prod_"))) {
            return HybridVisualSpec("", bg, border, false, ProductIconMap.drawableForIconKey(iconKey))
        }
        if (productId in 1..160) {
            return HybridVisualSpec("", bg, border, false, ProductIconMap.drawableFor(productId))
        }
        val exact = BY_ID_VECTOR[productId]
        if (exact != null) {
            return HybridVisualSpec("", bg, border, false, exact)
        }
        val kw = keywordVector(nameEn, nameTa, cat)
        if (kw != null) {
            return HybridVisualSpec("", bg, border, false, kw)
        }
        val monoSource = nameEn.trim().ifBlank { nameTa.trim() }
        val letters = monoSource.take(2).uppercase().ifBlank { "63" }
        return HybridVisualSpec(letters, bg, border, true, R.drawable.ic_shop_085)
    }

    fun usesBrandPackMode(categoryCode: String): Boolean =
        categoryCode.startsWith("GROC_") ||
            categoryCode.startsWith("HOTEL_") ||
            categoryCode == "DAIRY" ||
            categoryCode == "BAKERY" ||
            categoryCode == "PERSONAL_CARE" ||
            categoryCode == "CLEANING" ||
            categoryCode == "BABY"
}

@Composable
fun SmartHybridProductIcon(
    productId: Int,
    categoryCode: String,
    nameEn: String,
    nameTa: String,
    sizeDp: Dp,
    modifier: Modifier = Modifier,
    iconKey: String? = null
) {
    val spec = SmartHybridIconEngine.resolve(productId, categoryCode, nameEn, nameTa, iconKey)
    val shape = RoundedCornerShape((sizeDp.value * 0.24f).dp)
    Box(
        modifier = modifier
            .size(sizeDp)
            .clip(shape)
            .background(spec.bgColor)
            .border(1.dp, spec.borderColor.copy(alpha = 0.45f), shape),
        contentAlignment = Alignment.Center
    ) {
        if (spec.vectorResId != null && !spec.isMonogram) {
            Image(
                painter = painterResource(id = spec.vectorResId),
                contentDescription = nameEn.ifBlank { nameTa },
                contentScale = ContentScale.Fit,
                modifier = Modifier.size((sizeDp.value * 0.84f).dp)
            )
        } else {
            Text(
                text = spec.symbol,
                fontSize = (if (spec.isMonogram) sizeDp.value * 0.36f else sizeDp.value * 0.56f).sp,
                fontWeight = FontWeight.ExtraBold,
                color = spec.borderColor,
                maxLines = 1
            )
        }
    }
}
