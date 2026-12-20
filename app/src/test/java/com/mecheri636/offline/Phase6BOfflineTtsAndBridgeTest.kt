package com.mecheri636.offline

import com.mecheri636.offline.qr.ZeroTrustCartValidator
import com.mecheri636.offline.voice.BrahmiScriptBridge
import com.mecheri636.offline.voice.IndianSpokenNormalizer
import com.mecheri636.offline.voice.MpakTtsDictionaryLoader
import com.mecheri636.offline.voice.OfflineTtsManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class Phase6BOfflineTtsAndBridgeTest {

    @Test
    fun normalizer_speaksMarketFractions_packSplits_oilEquiv_andRupeeCardamom() {
        assertEquals("கால் கிலோ", IndianSpokenNormalizer.formatWeightOrVolumeMilli(250L, "kg", "ta"))
        assertEquals("அரை கிலோ", IndianSpokenNormalizer.formatWeightOrVolumeMilli(500L, "kg", "ta"))
        assertEquals("முக்கால் கிலோ", IndianSpokenNormalizer.formatWeightOrVolumeMilli(750L, "kg", "ta"))
        assertEquals("ஒன்றரை கிலோ", IndianSpokenNormalizer.formatWeightOrVolumeMilli(1500L, "kg", "ta"))
        assertEquals("1 கிலோ, 80 கிராம்", IndianSpokenNormalizer.formatWeightOrVolumeMilli(1080L, "kg", "ta"))
        assertEquals("आधा किलो", IndianSpokenNormalizer.formatWeightOrVolumeMilli(500L, "kg", "hi"))

        assertEquals("1 லிட்டர், எடை 910 கிராம்", IndianSpokenNormalizer.formatOilLiterWeightEquiv(1000L, "ta"))
        assertEquals("50 கிராம், 2 பாக்கெட்", IndianSpokenNormalizer.formatPackSplit(2, 50, "g", "ta"))
        assertEquals(
            "20 ரூபாய் ஏலக்காய், 6 கிராம் எடை போடவும்",
            IndianSpokenNormalizer.formatRupeeTargetWeigh(2000L, 6L, "ஏலக்காய்", "ta")
        )
        assertEquals("145 ரூபாய்", IndianSpokenNormalizer.formatRupeesPaise(14500L, "ta"))

        val coffee = IndianSpokenNormalizer.normalizeFreeText("Filter Coffee 80:20 2x50g ₹120.00", "en")
        assertTrue(coffee.contains("80 20"))
        assertTrue(coffee.contains("2 packets of 50 grams"))
        assertTrue(coffee.contains("120 rupees"))

        val stage = IndianSpokenNormalizer.normalizeFreeText("Stage 1 0-6M", "ta")
        assertEquals("ஸ்டேஜ் 1, 0 முதல் 6 மாதம்", stage)
    }

    @Test
    fun brahmiBridge_transliteratesMixedScripts_latinBrands_andAcronyms() {
        // Tamil -> Devanagari (Hindi worker reading Tamil Seller brand)
        val taToHi = BrahmiScriptBridge.bridgeForTts("ஆச்சி", "hi")
        assertEquals("आच्चि", taToHi)

        // Tamil custom 10001+ item -> Devanagari
        val halwaHi = BrahmiScriptBridge.bridgeForTts("மேச்சேரி கருப்பட்டி அல்வா", "hi")
        assertTrue(halwaHi.all { it == ' ' || it.code in 0x0900..0x097F })

        // Latin brand -> Tamil
        val latinToTa = BrahmiScriptBridge.bridgeForTts("Sakthi", "ta")
        assertEquals("சக்தி", latinToTa)

        // Short all-caps acronym -> spaced phonetic letters
        assertEquals("M T R", BrahmiScriptBridge.bridgeForTts("MTR", "en"))
        assertEquals("எம் டி ஆர்", BrahmiScriptBridge.bridgeForTts("MTR", "ta"))
        assertEquals("एम टी आर", BrahmiScriptBridge.bridgeForTts("MTR", "hi"))
    }

    @Test
    fun discreetPrivacyMask_blocksOpenSpeaker_andAllowsEarphones() {
        val openSpkTa = OfflineTtsManager.applyPrivacyMask(
            rawText = "Sanitary Pads XL 15s",
            safetyClass = ZeroTrustCartValidator.SAFE_PRIVACY,
            langCode = "ta",
            isPrivateAudioConnected = false
        )
        assertFalse(openSpkTa.lowercase().contains("sanitary"))
        assertTrue(openSpkTa.contains("திரையில் பார்க்கவும்"))

        val earphoneOk = OfflineTtsManager.applyPrivacyMask(
            rawText = "Sanitary Pads XL 15s",
            safetyClass = ZeroTrustCartValidator.SAFE_PRIVACY,
            langCode = "ta",
            isPrivateAudioConnected = true
        )
        assertEquals("Sanitary Pads XL 15s", earphoneOk)
    }

    @Test
    fun mpakTtsLoader_parsesBinaryChunkCorrectly() {
        val out = ByteArrayOutputStream()
        // 1 shared token: "கிலோ"
        val tok = "கிலோ".toByteArray(Charsets.UTF_8)
        out.write(1)
        out.write(tok.size)
        out.write(tok)
        // 1 root with display + spoken override
        out.write(0)
        out.write(1)
        val disp = "மரச்செக்கு நல்லெண்ணெய்".toByteArray(Charsets.UTF_8)
        val ovr = "மரச்செக்கு, நல் எண்ணெய்".toByteArray(Charsets.UTF_8)
        out.write(1) // flags: has override
        out.write(disp.size)
        out.write(disp)
        out.write(ovr.size)
        out.write(ovr)

        val dict = MpakTtsDictionaryLoader.parseChunk(out.toByteArray(), "ta")
        assertEquals("கிலோ", dict.token(0))
        assertEquals("மரச்செக்கு, நல் எண்ணெய்", dict.spokenForRoot(1, "fallback"))
        assertEquals("taIN", MpakTtsDictionaryLoader.iso4For("ta"))
        assertEquals("satI", MpakTtsDictionaryLoader.iso4For("sat"))
    }
}
