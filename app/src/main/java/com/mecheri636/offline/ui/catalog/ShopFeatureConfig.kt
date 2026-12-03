package com.mecheri636.offline.ui.catalog

import android.content.Context

enum class ShopPreset(val labelEn: String, val labelTa: String) {
    SIMPLE_CART("Beginner", "ஆரம்ப நிலை"),
    STANDARD_VEG("Intermediate", "நடுத்தரம்"),
    FULL_PRO("Pro", "முழு வசதி")
}

data class ShopFeatureConfig(
    val preset: ShopPreset = ShopPreset.SIMPLE_CART,
    val walkInPosEnabled: Boolean = true,
    val morningRateSweepEnabled: Boolean = false,
    val eveningModeEnabled: Boolean = false,
    val kooruButtonsEnabled: Boolean = false,
    val tareWeightEnabled: Boolean = true,
    val udhaarLedgerEnabled: Boolean = false,
    val soundFeedbackEnabled: Boolean = true,
    val buyerFlipViewEnabled: Boolean = false,
    val kooruPreset1Rs: Int = 0,
    val kooruPreset2Rs: Int = 0,
    val kooruPreset3Rs: Int = 0,
    val eveningDiscountPercent: Int = 0,
    val tarePreset1Grams: Int = 150,
    val tarePreset2Grams: Int = 200
) {
    companion object {
        fun forPreset(preset: ShopPreset): ShopFeatureConfig = when (preset) {
            ShopPreset.SIMPLE_CART -> ShopFeatureConfig(preset = preset)
            ShopPreset.STANDARD_VEG -> ShopFeatureConfig(
                preset = preset, walkInPosEnabled = true, morningRateSweepEnabled = true,
                eveningModeEnabled = false, kooruButtonsEnabled = false, tareWeightEnabled = true,
                udhaarLedgerEnabled = true, soundFeedbackEnabled = true, buyerFlipViewEnabled = true
            )
            ShopPreset.FULL_PRO -> ShopFeatureConfig(
                preset = preset, walkInPosEnabled = true, morningRateSweepEnabled = true,
                eveningModeEnabled = true, kooruButtonsEnabled = false, tareWeightEnabled = true,
                udhaarLedgerEnabled = true, soundFeedbackEnabled = true, buyerFlipViewEnabled = true
            )
        }
    }
}

class ShopFeatureConfigStore(context: Context) {
    private val prefs = context.getSharedPreferences("mecheri636_features", Context.MODE_PRIVATE)

    fun load(): ShopFeatureConfig = ShopFeatureConfig(
        preset = runCatching { ShopPreset.valueOf(prefs.getString("preset", "SIMPLE_CART") ?: "SIMPLE_CART") }.getOrDefault(ShopPreset.SIMPLE_CART),
        walkInPosEnabled = prefs.getBoolean("f_pos", true),
        morningRateSweepEnabled = prefs.getBoolean("f_morning", false),
        eveningModeEnabled = prefs.getBoolean("f_evening", false),
        kooruButtonsEnabled = prefs.getBoolean("f_kooru", false),
        tareWeightEnabled = prefs.getBoolean("f_tare", true),
        udhaarLedgerEnabled = prefs.getBoolean("f_udhaar", false),
        soundFeedbackEnabled = prefs.getBoolean("f_sound", true),
        buyerFlipViewEnabled = prefs.getBoolean("f_flip", false),
        kooruPreset1Rs = prefs.getInt("kooru_1", 10).coerceIn(1, 500),
        kooruPreset2Rs = prefs.getInt("kooru_2", 20).coerceIn(1, 500),
        kooruPreset3Rs = prefs.getInt("kooru_3", 50).coerceIn(1, 500),
        eveningDiscountPercent = prefs.getInt("eve_pct", 0).coerceIn(0, 90),
        tarePreset1Grams = prefs.getInt("tare_1", 150).coerceIn(10, 2000),
        tarePreset2Grams = prefs.getInt("tare_2", 200).coerceIn(10, 2000)
    )

    fun save(cfg: ShopFeatureConfig) {
        prefs.edit()
            .putString("preset", cfg.preset.name)
            .putBoolean("f_pos", cfg.walkInPosEnabled)
            .putBoolean("f_morning", cfg.morningRateSweepEnabled)
            .putBoolean("f_evening", cfg.eveningModeEnabled)
            .putBoolean("f_kooru", cfg.kooruButtonsEnabled)
            .putBoolean("f_tare", cfg.tareWeightEnabled)
            .putBoolean("f_udhaar", cfg.udhaarLedgerEnabled)
            .putBoolean("f_sound", cfg.soundFeedbackEnabled)
            .putBoolean("f_flip", cfg.buyerFlipViewEnabled)
            .putInt("kooru_1", cfg.kooruPreset1Rs.coerceIn(1, 500))
            .putInt("kooru_2", cfg.kooruPreset2Rs.coerceIn(1, 500))
            .putInt("kooru_3", cfg.kooruPreset3Rs.coerceIn(1, 500))
            .putInt("eve_pct", cfg.eveningDiscountPercent.coerceIn(0, 90))
            .putInt("tare_1", cfg.tarePreset1Grams.coerceIn(10, 2000))
            .putInt("tare_2", cfg.tarePreset2Grams.coerceIn(10, 2000))
            .apply()
    }

    fun resetDefaults(): ShopFeatureConfig {
        val def = ShopFeatureConfig.forPreset(ShopPreset.SIMPLE_CART)
        save(def)
        return def
    }
}
