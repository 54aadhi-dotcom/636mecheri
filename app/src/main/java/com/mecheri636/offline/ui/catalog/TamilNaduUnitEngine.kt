package com.mecheri636.offline.ui.catalog

import com.mecheri636.offline.data.db.CatalogMetadataV3
import com.mecheri636.offline.domain.UniversalConverterEngine
import java.util.Locale

enum class TnUnitKind {
    WEIGHT_STD,
    WEIGHT_FINE,
    LIQUID_ML,
    PACK_FIXED,
    COUNT_HALF,
    COUNT_WHOLE
}

object TamilNaduUnitEngine {
    val FINE_GRAM_PRESETS: List<Pair<String, Long>> = listOf(
        "10g" to 10L,
        "20g" to 20L,
        "30g" to 30L,
        "40g" to 40L,
        "50g" to 50L,
        "100g" to 100L,
        "250g" to 250L,
        "500g" to 500L,
        "1kg" to 1000L
    )

    val EXTENDED_WEIGHT_PRESETS: List<Pair<String, Long>> = listOf(
        "5g" to 5L,
        "10g" to 10L,
        "25g" to 25L,
        "50g" to 50L,
        "100g" to 100L,
        "200g" to 200L,
        "250g" to 250L,
        "500g" to 500L,
        "1kg" to 1000L,
        "2kg" to 2000L,
        "5kg" to 5000L,
        "25kg" to 25000L,
        "26kg" to 26000L,
        "50kg" to 50000L
    )

    val STD_KG_PRESETS: List<Pair<String, Long>> = listOf(
        "100g" to 100L,
        "250g" to 250L,
        "500g" to 500L,
        "1kg" to 1000L,
        "2kg" to 2000L,
        "5kg" to 5000L
    )

    val LIQUID_ML_PRESETS: List<Pair<String, Long>> = listOf(
        "50ml" to 50L,
        "100ml" to 100L,
        "200ml" to 200L,
        "250ml" to 250L,
        "500ml" to 500L,
        "1L" to 1000L,
        "2L" to 2000L
    )

    val COUNT_PRESETS: List<Pair<String, Long>> = listOf(
        "1" to 1000L,
        "2" to 2000L,
        "3" to 3000L,
        "5" to 5000L,
        "10" to 10000L
    )

    val HALF_PC_PRESETS: List<Pair<String, Long>> = listOf(
        "½" to 500L,
        "1" to 1000L,
        "1½" to 1500L,
        "2" to 2000L,
        "3" to 3000L
    )

    val COIN_PRESETS_FINE_RS: List<Int> = listOf(2, 5, 10, 20, 30, 50, 100)
    val COIN_PRESETS_STD_RS: List<Int> = listOf(10, 20, 30, 50, 100, 200, 500)
    val COIN_PRESETS_LIQUID_RS: List<Int> = listOf(5, 10, 20, 50, 100, 200)

    val CUSTOM_UNIT_OPTIONS: List<Pair<String, String>> = listOf(
        "kg" to "kg (எடை)",
        "L" to "L (லிட்டர்)",
        "pc" to "pc (எண்)",
        "bn" to "bn (கட்டு)",
        "set" to "set (செட்)",
        "tray" to "tray (தட்டு)",
        "5g" to "5g Pack",
        "25g" to "25g Pack",
        "50g" to "50g Pack",
        "100g" to "100g Pack",
        "200g" to "200g Pack",
        "250g" to "250g Pack",
        "500g" to "500g Pack",
        "1kg" to "1kg Pack",
        "200ml" to "200ml Pack",
        "500ml" to "500ml Pack",
        "1L" to "1L Pack"
    )

    private val FIXED_PACK_REGEX = Regex("^\\d+(g|kg|ml|L)$")
    private val WEIGHT_PACK_REGEX = Regex("^\\d+(g|kg)$")
    private val VOLUME_PACK_REGEX = Regex("^\\d+(ml|L)$")

    fun isFixedPackUnit(unit: String): Boolean = FIXED_PACK_REGEX.matches(unit.trim())

    fun isWeightPackUnit(unit: String): Boolean = WEIGHT_PACK_REGEX.matches(unit.trim())

    fun isVolumePackUnit(unit: String): Boolean = VOLUME_PACK_REGEX.matches(unit.trim())

    fun isFractionalUnit(unit: String): Boolean {
        val u = unit.trim()
        return u == "kg" || u == "L"
    }

    fun canonicalBaseUnit(unit: String): String {
        val u = unit.trim()
        return when {
            u == "kg" || isWeightPackUnit(u) -> "kg"
            u == "L" || isVolumePackUnit(u) -> "L"
            else -> u.ifBlank { "pc" }
        }
    }

    fun packUnitToMilli(unit: String): Long = UniversalConverterEngine.packUnitToMilli(unit)

    fun subUnitLabel(unit: String): String = when (unit.trim()) {
        "kg" -> "g"
        "L" -> "ml"
        else -> unit.trim()
    }

    fun isFineGramCategory(categoryCode: String): Boolean = when (categoryCode.uppercase()) {
        "GROC_SPICE", "GROC_SNACK", "BAKERY", "KARUVADU" -> true
        else -> false
    }

    fun kindFor(unit: String, categoryCode: String = "", unitStepMode: String = ""): TnUnitKind {
        val u = unit.trim()
        return when {
            isFixedPackUnit(u) -> TnUnitKind.PACK_FIXED
            unitStepMode == CatalogMetadataV3.STEP_FINE_GRAMS -> TnUnitKind.WEIGHT_FINE
            unitStepMode == CatalogMetadataV3.STEP_LIQUID_ML -> TnUnitKind.LIQUID_ML
            unitStepMode == CatalogMetadataV3.STEP_HALF_ALLOWED_PC -> TnUnitKind.COUNT_HALF
            u == "L" -> TnUnitKind.LIQUID_ML
            u == "kg" && isFineGramCategory(categoryCode) -> TnUnitKind.WEIGHT_FINE
            u == "kg" -> TnUnitKind.WEIGHT_STD
            else -> TnUnitKind.COUNT_WHOLE
        }
    }

    fun sanitizeQtyMilliForUnit(
        rawQtyMilli: Long,
        unit: String,
        categoryCode: String = "",
        unitStepMode: String = ""
    ): Long {
        if (rawQtyMilli <= 0L) return 0L
        return when (kindFor(unit, categoryCode, unitStepMode)) {
            TnUnitKind.WEIGHT_STD,
            TnUnitKind.WEIGHT_FINE,
            TnUnitKind.LIQUID_ML -> rawQtyMilli
            TnUnitKind.COUNT_HALF -> ((rawQtyMilli + 250L) / 500L).coerceAtLeast(1L) * 500L
            TnUnitKind.PACK_FIXED,
            TnUnitKind.COUNT_WHOLE -> {
                if (rawQtyMilli < 1000L) 1000L
                else ((rawQtyMilli + 500L) / 1000L).coerceAtLeast(1L) * 1000L
            }
        }
    }

    fun convertQtyAcrossUnits(
        qtyMilli: Long,
        fromUnit: String,
        toUnit: String,
        toCategoryCode: String = "",
        toUnitStepMode: String = ""
    ): Long {
        if (qtyMilli <= 0L) return 0L
        val f = fromUnit.trim().ifBlank { "pc" }
        val t = toUnit.trim().ifBlank { "pc" }
        if (f.equals(t, ignoreCase = true)) {
            return sanitizeQtyMilliForUnit(qtyMilli, t, toCategoryCode, toUnitStepMode)
        }
        val fCanon = canonicalBaseUnit(f)
        val tCanon = canonicalBaseUnit(t)
        if (!fCanon.equals(tCanon, ignoreCase = true)) {
            return stepMilliFor(t, toCategoryCode, toUnitStepMode)
        }
        val netMilli = when {
            isFixedPackUnit(f) -> UniversalConverterEngine.mulDivRoundHalfUp(qtyMilli, packUnitToMilli(f), 1000L).coerceAtLeast(1L)
            else -> qtyMilli
        }
        return when {
            isFractionalUnit(t) -> netMilli.coerceAtLeast(1L)
            isFixedPackUnit(t) -> {
                val targetPackMilli = packUnitToMilli(t).coerceAtLeast(1L)
                val packs = ((netMilli + targetPackMilli - 1L) / targetPackMilli).coerceAtLeast(1L)
                packs * 1000L
            }
            else -> sanitizeQtyMilliForUnit(netMilli, t, toCategoryCode, toUnitStepMode)
        }
    }

    fun coinPresetsFor(unit: String, categoryCode: String = "", unitStepMode: String = ""): List<Int> =
        when (kindFor(unit, categoryCode, unitStepMode)) {
            TnUnitKind.WEIGHT_FINE -> COIN_PRESETS_FINE_RS
            TnUnitKind.LIQUID_ML -> COIN_PRESETS_LIQUID_RS
            else -> COIN_PRESETS_STD_RS
        }

    fun stepMilliFor(unit: String, categoryCode: String = "", unitStepMode: String = ""): Long =
        when (kindFor(unit, categoryCode, unitStepMode)) {
            TnUnitKind.WEIGHT_FINE -> 50L
            TnUnitKind.WEIGHT_STD -> 250L
            TnUnitKind.LIQUID_ML -> 100L
            TnUnitKind.COUNT_HALF -> 500L
            TnUnitKind.PACK_FIXED, TnUnitKind.COUNT_WHOLE -> 1000L
        }

    fun defaultStartIndexFor(unit: String, categoryCode: String = "", unitStepMode: String = ""): Int =
        when (kindFor(unit, categoryCode, unitStepMode)) {
            TnUnitKind.WEIGHT_FINE -> 4
            TnUnitKind.WEIGHT_STD -> 1
            TnUnitKind.LIQUID_ML -> 4
            TnUnitKind.COUNT_HALF -> 1
            TnUnitKind.PACK_FIXED, TnUnitKind.COUNT_WHOLE -> 0
        }

    fun presetsFor(unit: String, categoryCode: String = "", unitStepMode: String = ""): List<Pair<String, Long>> =
        when (kindFor(unit, categoryCode, unitStepMode)) {
            TnUnitKind.WEIGHT_FINE -> FINE_GRAM_PRESETS
            TnUnitKind.WEIGHT_STD -> STD_KG_PRESETS
            TnUnitKind.LIQUID_ML -> LIQUID_ML_PRESETS
            TnUnitKind.COUNT_HALF -> HALF_PC_PRESETS
            TnUnitKind.PACK_FIXED, TnUnitKind.COUNT_WHOLE -> COUNT_PRESETS
        }

    fun formatQty(milli: Long, unit: String, langCode: String?): String {
        if (langCode.isNullOrBlank() || langCode.equals("en", ignoreCase = true)) {
            return formatQty(milli, unit)
        }
        val safe = milli.coerceAtLeast(0L)
        val u = unit.trim().ifBlank { "pc" }
        val raw = when {
            u == "kg" -> {
                if (safe < 1000L) "$safe ${PanIndiaUnitStrings.localizeUnit("g", langCode)}"
                else "${String.format(Locale.US, "%.3f", safe / 1000.0).trimEnd('0').trimEnd('.')} ${PanIndiaUnitStrings.localizeUnit("kg", langCode)}"
            }
            u == "L" -> {
                if (safe < 1000L) "$safe ${PanIndiaUnitStrings.localizeUnit("ml", langCode)}"
                else "${String.format(Locale.US, "%.3f", safe / 1000.0).trimEnd('0').trimEnd('.')} ${PanIndiaUnitStrings.localizeUnit("L", langCode)}"
            }
            isFixedPackUnit(u) -> {
                val cnt = String.format(Locale.US, "%.3f", safe / 1000.0).trimEnd('0').trimEnd('.')
                "${cnt}×${PanIndiaUnitStrings.localizeUnit(u, langCode)}"
            }
            else -> {
                val cnt = String.format(Locale.US, "%.3f", safe / 1000.0).trimEnd('0').trimEnd('.')
                "$cnt ${PanIndiaUnitStrings.localizeUnit(u, langCode)}"
            }
        }
        return if (PanIndiaLanguageEngine.byCode(langCode).isRtl) PanIndiaLanguageEngine.ltrAmount(raw) else raw
    }

    fun formatQty(milli: Long, unit: String): String {
        val safe = milli.coerceAtLeast(0L)
        val u = unit.trim().ifBlank { "pc" }
        return when {
            u == "kg" -> {
                if (safe < 1000L) "${safe}g"
                else "${String.format(Locale.US, "%.3f", safe / 1000.0).trimEnd('0').trimEnd('.')} kg"
            }
            u == "L" -> {
                if (safe < 1000L) "${safe}ml"
                else "${String.format(Locale.US, "%.3f", safe / 1000.0).trimEnd('0').trimEnd('.')} L"
            }
            isFixedPackUnit(u) -> {
                val cnt = String.format(Locale.US, "%.3f", safe / 1000.0).trimEnd('0').trimEnd('.')
                "${cnt}×$u"
            }
            else -> {
                val cnt = String.format(Locale.US, "%.3f", safe / 1000.0).trimEnd('0').trimEnd('.')
                "$cnt $u"
            }
        }
    }
}
