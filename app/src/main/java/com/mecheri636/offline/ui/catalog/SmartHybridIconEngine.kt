package com.mecheri636.offline.ui.catalog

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class HybridVisualSpec(
    val symbol: String,
    val bgColor: Color,
    val borderColor: Color,
    val isMonogram: Boolean = false
)

object SmartHybridIconEngine {
    private val BY_ID: Map<Int, String> = mapOf(
        // Grocery: Rice, Dal & Flour (201-214)
        201 to "🍚", 202 to "🍚", 203 to "🍚", 204 to "🌾",
        205 to "🫘", 206 to "🫘", 207 to "🫘", 208 to "🫘", 209 to "🥜",
        210 to "🌾", 211 to "🥣", 212 to "🌾", 213 to "🍯", 214 to "🧂",
        // Grocery: Spices & Masala (215-226)
        215 to "🧂", 216 to "🧂", 217 to "🫘", 218 to "🌶️", 219 to "🌿",
        220 to "🟡", 221 to "🌶️", 222 to "🥘", 223 to "⚫", 224 to "🌿",
        225 to "🟡", 226 to "🌿",
        // Grocery: Oils (227-231)
        227 to "🫒", 228 to "🥜", 229 to "🌻", 230 to "🥥", 231 to "🧴",
        // Grocery: Tea, Coffee & Snacks (232-236)
        232 to "🍵", 233 to "☕", 234 to "🍪", 235 to "🥨", 236 to "🥨",
        // Grocery: Home Essentials (237-240)
        237 to "🧼", 238 to "🫧", 239 to "🧽", 240 to "🪥",
        // Hotel: Tiffin (401-412)
        401 to "⚪", 402 to "🥞", 403 to "🥞", 404 to "🥞", 405 to "🫓", 406 to "🍳",
        407 to "🍲", 408 to "🫓", 409 to "🍩", 410 to "🫓", 411 to "🫓", 412 to "🥘",
        // Hotel: Meals & Rice (413-420)
        413 to "🍱", 414 to "🍛", 415 to "🥣", 416 to "🍅", 417 to "🍋",
        418 to "🍚", 419 to "🍳", 420 to "🍗",
        // Hotel: Drinks (421-425)
        421 to "☕", 422 to "☕", 423 to "🥛", 424 to "🍋", 425 to "🎋",
        // Meat & Fish (601-620)
        601 to "🍗", 602 to "🐓", 603 to "🍗", 604 to "🍖",
        605 to "🥩", 606 to "🥩", 607 to "🍖", 608 to "🥩",
        609 to "🐟", 610 to "🐠", 611 to "🐟", 612 to "🐟",
        613 to "🐟", 614 to "🐟", 615 to "🦐", 616 to "🦀", 617 to "🐟",
        618 to "🥚", 619 to "🥚", 620 to "🥚",
        // Dairy & Bakery (801-820)
        801 to "🥛", 802 to "🥛", 803 to "🥛", 804 to "🥣", 805 to "🥛",
        806 to "🧀", 807 to "🧈", 808 to "🍯", 809 to "🍮", 810 to "🥤",
        811 to "🍞", 812 to "🍞", 813 to "🥯", 814 to "🍪", 815 to "🍪",
        816 to "🥐", 817 to "🥐", 818 to "🍰", 819 to "🍰", 820 to "🥖"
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
        "CUSTOM" -> Color(0xFFEDE7F6) to Color(0xFF4527A0)
        else -> Color(0xFFE8F5E9) to Color(0xFF2E7D32)
    }

    private fun keywordEmoji(nameEn: String, categoryCode: String): String? {
        val n = nameEn.lowercase()
        return when {
            "rice" in n || "biryani" in n -> "🍚"
            "dal" in n || "gram" in n -> "🫘"
            "oil" in n -> "🫒"
            "chilli" in n || "chili" in n -> "🌶️"
            "salt" in n -> "🧂"
            "tea" in n -> "🍵"
            "coffee" in n -> "☕"
            "milk" in n -> "🥛"
            "egg" in n -> "🥚"
            "chicken" in n -> "🍗"
            "mutton" in n || "lamb" in n -> "🥩"
            "fish" in n -> "🐟"
            "prawn" in n -> "🦐"
            "crab" in n -> "🦀"
            "bread" in n -> "🍞"
            "cake" in n -> "🍰"
            "biscuit" in n -> "🍪"
            "dosa" in n || "idli" in n -> "🥞"
            "soap" in n -> "🧼"
            categoryCode == "GROC_RICE" -> "🌾"
            categoryCode == "GROC_SPICE" -> "🌶️"
            categoryCode == "GROC_OIL" -> "🧴"
            categoryCode == "GROC_SNACK" -> "🍪"
            categoryCode == "GROC_HOME" -> "🧼"
            categoryCode == "HOTEL_TIFFIN" -> "🥞"
            categoryCode == "HOTEL_MEAL" -> "🍛"
            categoryCode == "HOTEL_DRINK" -> "☕"
            categoryCode == "MEAT" -> "🍗"
            categoryCode == "FISH" -> "🐟"
            categoryCode == "EGG" -> "🥚"
            categoryCode == "DAIRY" -> "🥛"
            categoryCode == "BAKERY" -> "🍞"
            else -> null
        }
    }

    fun resolve(productId: Int, categoryCode: String, nameEn: String, nameTa: String): HybridVisualSpec {
        val cat = inferredCategory(productId, categoryCode)
        val (bg, border) = categoryColors(cat)
        val exact = BY_ID[productId]
        if (exact != null) return HybridVisualSpec(exact, bg, border, false)
        val kw = keywordEmoji(nameEn, cat)
        if (kw != null && productId < 10001) return HybridVisualSpec(kw, bg, border, false)
        val monoSource = nameEn.trim().ifBlank { nameTa.trim() }
        val letters = monoSource.take(2).uppercase().ifBlank { "🛒" }
        return HybridVisualSpec(letters, bg, border, true)
    }

    fun usesBrandPackMode(categoryCode: String): Boolean =
        categoryCode.startsWith("GROC_") || categoryCode.startsWith("HOTEL_") || categoryCode == "DAIRY" || categoryCode == "BAKERY"
}

@Composable
fun SmartHybridProductIcon(
    productId: Int,
    categoryCode: String,
    nameEn: String,
    nameTa: String,
    sizeDp: Dp,
    modifier: Modifier = Modifier
) {
    val spec = SmartHybridIconEngine.resolve(productId, categoryCode, nameEn, nameTa)
    val shape = RoundedCornerShape((sizeDp.value * 0.24f).dp)
    Box(
        modifier = modifier
            .size(sizeDp)
            .clip(shape)
            .background(spec.bgColor)
            .border(1.dp, spec.borderColor.copy(alpha = 0.45f), shape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = spec.symbol,
            fontSize = (if (spec.isMonogram) sizeDp.value * 0.36f else sizeDp.value * 0.56f).sp,
            fontWeight = FontWeight.ExtraBold,
            color = spec.borderColor,
            maxLines = 1
        )
    }
}
