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
    private fun keywordVector(nameEn: String, nameTa: String, categoryCode: String): Int? {
        val n = "${nameEn.lowercase()} ${nameTa.lowercase()}"
        return when {
            // Safety / Discreet / Pooja / Cleaning priority matches
            "acid" in n || "bleach" in n || "toilet" in n || "ஆசிட்" in n -> R.drawable.ic_shop_066
            "rat" in n || "bait" in n || "poison" in n || "எலி" in n -> R.drawable.ic_shop_068
            "lamp" in n || "deepam" in n || "neem oil" in n || "தீப" in n || "விளக்கெண்ணெய்" in n -> R.drawable.ic_shop_071
            "camphor" in n || "sambrani" in n || "கற்பூரம்" in n || "சாம்பிராணி" in n -> R.drawable.ic_shop_070
            "agarbathi" in n || "incense" in n || "ஊதுபத்தி" in n -> R.drawable.ic_shop_069
            "vibhuti" in n || "kumkum" in n || "carry bag" in n || "cloth bag" in n || "மஞ்சப்பை" in n || "திருநீறு" in n || "குங்குமம்" in n -> R.drawable.ic_shop_072
            "sanitary" in n || "pad" in n || "liner" in n || "சானிட்டரி" in n -> R.drawable.ic_shop_058
            "adult diaper" in n || "பெரியவர் டயப்பர்" in n -> R.drawable.ic_shop_059
            "formula" in n || "stage" in n || "குழந்தை உணவு" in n -> R.drawable.ic_shop_057
            "diaper" in n || "டயப்பர்" in n -> R.drawable.ic_shop_056
            "front load" in n || "front-load" in n || "பிரண்ட் லோட்" in n -> R.drawable.ic_shop_063
            "top load" in n || "top-load" in n || "டாப் லோட்" in n -> R.drawable.ic_shop_062
            "phenyl" in n || "floor" in n || "பினாயில்" in n -> R.drawable.ic_shop_065
            "mosquito" in n || "coil" in n || "கொசு" in n -> R.drawable.ic_shop_067
            "dish" in n || "scrubber" in n || "பாத்திரம்" in n -> R.drawable.ic_shop_064
            "handwash" in n -> R.drawable.ic_shop_060
            "washing" in n || "detergent" in n || "துணி" in n -> R.drawable.ic_shop_061
            "shampoo" in n || "ஷாம்பூ" in n -> R.drawable.ic_shop_052
            "hair oil" in n || "தலை எண்ணெய்" in n -> R.drawable.ic_shop_053
            "paste" in n || "brush" in n || "பற்பசை" in n -> R.drawable.ic_shop_054
            "razor" in n || "shav" in n || "talc" in n -> R.drawable.ic_shop_055
            "soap" in n || "சோப்பு" in n -> R.drawable.ic_shop_051
            // Milk Fat Colors & Dairy
            ("milk" in n || "பால்" in n) && ("blue" in n || "toned" in n || "நீல" in n) -> R.drawable.ic_shop_027
            ("milk" in n || "பால்" in n) && ("green" in n || "standard" in n || "பச்சை" in n) -> R.drawable.ic_shop_028
            ("milk" in n || "பால்" in n) && ("orange" in n || "full cream" in n || "ஆரஞ்சு" in n) -> R.drawable.ic_shop_029
            ("milk" in n || "பால்" in n) && ("pink" in n || "diet" in n || "double toned" in n || "பிங்க்" in n) -> R.drawable.ic_shop_030
            "cow milk" in n || "loose milk" in n || "பசும்பால்" in n -> R.drawable.ic_shop_031
            "milk" in n || "பால்" in n -> R.drawable.ic_shop_027
            "curd" in n || "buttermilk" in n || "தயிர்" in n || "மோர்" in n -> R.drawable.ic_shop_032
            "paneer" in n || "பனீர்" in n -> R.drawable.ic_shop_033
            "butter" in n || "cheese" in n || "வெண்ணெய்" in n -> R.drawable.ic_shop_034
            "batter" in n || "மாவு" in n -> R.drawable.ic_shop_035
            "ghee" in n || "நெய்" in n -> R.drawable.ic_shop_026
            // Water Can, Beverages, Bakery, Sweets & Snacks
            "water can" in n || "20l" in n || "20 litre" in n || "தண்ணி கேன்" in n -> R.drawable.ic_shop_046
            "filter coffee" in n || "coffee" in n || "காபி" in n -> R.drawable.ic_shop_043
            "tea" in n || "டீ" in n || "தேயிலை" in n -> R.drawable.ic_shop_042
            "malt" in n || "health drink" in n -> R.drawable.ic_shop_044
            "juice" in n || "soda" in n || "drink" in n -> R.drawable.ic_shop_045
            "ice cream" in n || "kulfi" in n || "ஐஸ்" in n -> R.drawable.ic_shop_041
            "sweet" in n || "halwa" in n || "laddu" in n || "mysore pak" in n || "அல்வா" in n || "லட்டு" in n -> R.drawable.ic_shop_040
            "cake" in n || "கேக்" in n -> R.drawable.ic_shop_039
            "puff" in n || "samosa" in n || "பப்ஸ்" in n -> R.drawable.ic_shop_038
            "bun" in n || "rusk" in n || "பன்" in n -> R.drawable.ic_shop_037
            "bread" in n || "பிரெட்" in n -> R.drawable.ic_shop_036
            "biscuit" in n || "cookie" in n || "பிஸ்கட்" in n -> R.drawable.ic_shop_047
            "noodle" in n || "vermicelli" in n || "நூடுல்ஸ்" in n -> R.drawable.ic_shop_048
            "sauce" in n || "ketchup" in n || "jam" in n || "சாஸ்" in n -> R.drawable.ic_shop_049
            "chips" in n || "mixture" in n || "murukku" in n || "சிப்ஸ்" in n -> R.drawable.ic_shop_050
            // Staples, Spices, Oils & Dry Fruits
            "chekku" in n || "gingelly" in n || "sesame" in n || "groundnut oil" in n || "coconut oil" in n || "நல்லெண்ணெய்" in n || "செக்கு" in n -> R.drawable.ic_shop_024
            "oil" in n || "எண்ணெய்" in n -> R.drawable.ic_shop_025
            "turmeric" in n || "மஞ்சள்" in n -> R.drawable.ic_shop_013
            "chilli powder" in n || "chili powder" in n || "மிளகாய் தூள்" in n || "மிளகாய்த் தூள்" in n -> R.drawable.ic_shop_014
            "dry chilli" in n || "vathal" in n || "வத்தல்" in n -> R.drawable.ic_shop_016
            "sambar" in n || "masala" in n || "coriander powder" in n || "மல்லித் தூள்" in n || "சாம்பார்" in n -> R.drawable.ic_shop_015
            "podi" in n || "pickle" in n || "ஊறுகாய்" in n || "பொடி" in n -> R.drawable.ic_shop_021
            "hing" in n || "asafoetida" in n || "பெருங்காயம்" in n -> R.drawable.ic_shop_019
            "tamarind" in n || "புளி" in n -> R.drawable.ic_shop_020
            "cardamom" in n || "clove" in n || "cinnamon" in n || "ஏலக்காய்" in n || "கிராம்பு" in n -> R.drawable.ic_shop_018
            "cumin" in n || "jeera" in n || "pepper" in n || "mustard" in n || "methi" in n || "fennel" in n || "சீரகம்" in n || "மிளகு" in n || "கடுகு" in n || "வெந்தயம்" in n -> R.drawable.ic_shop_017
            "cashew" in n || "almond" in n || "badam" in n || "முந்திரி" in n -> R.drawable.ic_shop_022
            "raisin" in n || "date" in n || "திராட்சை" in n || "பேரீச்சம்" in n -> R.drawable.ic_shop_023
            "palm jaggery" in n || "karupatti" in n || "country sugar" in n || "கருப்பட்டி" in n || "நாட்டுச் சர்க்கரை" in n -> R.drawable.ic_shop_012
            "jaggery" in n || "வெல்லம்" in n -> R.drawable.ic_shop_011
            "sugar" in n || "salt" in n || "சர்க்கரை" in n || "சீனி" in n || "உப்பு" in n -> R.drawable.ic_shop_010
            "ragi" in n || "kambu" in n || "thinai" in n || "millet" in n || "கேழ்வரகு" in n || "கம்பு" in n || "தினை" in n -> R.drawable.ic_shop_004
            "basmati" in n || "பாஸ்மதி" in n -> R.drawable.ic_shop_003
            "raw rice" in n || "பச்சரிசி" in n -> R.drawable.ic_shop_002
            "biryani" in n || "பிரியாணி" in n -> R.drawable.ic_shop_083
            "rice" in n || "ponni" in n || "அரிசி" in n || "பொன்னி" in n -> R.drawable.ic_shop_001
            "urad" in n || "உளுந்து" in n || "உளுத்தம்" in n -> R.drawable.ic_shop_006
            "roasted gram" in n || "pottukadalai" in n || "peanut" in n || "பொட்டுக்கடலை" in n -> R.drawable.ic_shop_007
            "dal" in n || "gram" in n || "பருப்பு" in n -> R.drawable.ic_shop_005
            "rava" in n || "sooji" in n || "ரவை" in n -> R.drawable.ic_shop_009
            "atta" in n || "flour" in n || "maida" in n || "besan" in n || "கோதுமை" in n -> R.drawable.ic_shop_008
            // Meat, Fish, Karuvadu, Eggs & Hotel
            "karuvadu" in n || "dry fish" in n || "கருவாடு" in n -> R.drawable.ic_shop_078
            "rohu" in n || "catla" in n || "dam fish" in n || "ரோகு" in n || "கட்லா" in n -> R.drawable.ic_shop_077
            "prawn" in n || "crab" in n || "இறால்" in n || "நண்டு" in n -> R.drawable.ic_shop_079
            "fish" in n || "vanjaram" in n || "mathi" in n || "nethili" in n || "மீன்" in n -> R.drawable.ic_shop_076
            "country chicken" in n || "naatu" in n || "நாட்டுக் கோழி" in n -> R.drawable.ic_shop_074
            "chicken" in n || "broiler" in n || "கோழி" in n -> R.drawable.ic_shop_073
            "mutton" in n || "lamb" in n || "goat" in n || "ஆட்டுக்கறி" in n || "மட்டன்" in n -> R.drawable.ic_shop_075
            "egg" in n || "kalakki" in n || "முட்டை" in n -> R.drawable.ic_shop_080
            "idli" in n || "vada" in n || "pongal" in n || "இட்லி" in n || "வடை" in n -> R.drawable.ic_shop_081
            "dosa" in n || "parotta" in n || "chapati" in n || "தோசை" in n || "பரோட்டா" in n -> R.drawable.ic_shop_082
            "meal" in n || "sambar rice" in n || "சாப்பாடு" in n -> R.drawable.ic_shop_084
            // Category defaults
            categoryCode == "GROC_RICE" -> R.drawable.ic_shop_001
            categoryCode == "GROC_SPICE" -> R.drawable.ic_shop_015
            categoryCode == "GROC_OIL" -> R.drawable.ic_shop_024
            categoryCode == "GROC_SNACK" -> R.drawable.ic_shop_050
            categoryCode == "GROC_HOME" -> R.drawable.ic_shop_061
            categoryCode == "HOTEL_TIFFIN" -> R.drawable.ic_shop_082
            categoryCode == "HOTEL_MEAL" -> R.drawable.ic_shop_084
            categoryCode == "HOTEL_DRINK" -> R.drawable.ic_shop_042
            categoryCode == "MEAT" -> R.drawable.ic_shop_073
            categoryCode == "FISH" -> R.drawable.ic_shop_076
            categoryCode == "EGG" -> R.drawable.ic_shop_080
            categoryCode == "DAIRY" -> R.drawable.ic_shop_027
            categoryCode == "BAKERY" -> R.drawable.ic_shop_036
            categoryCode == "POOJA" -> R.drawable.ic_shop_071
            categoryCode == "CLEANING" || categoryCode == "PEST" -> R.drawable.ic_shop_065
            categoryCode == "PERSONAL_CARE" || categoryCode == "HYGIENE" -> R.drawable.ic_shop_051
            categoryCode == "BABY" -> R.drawable.ic_shop_056
            else -> null
        }
    }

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
