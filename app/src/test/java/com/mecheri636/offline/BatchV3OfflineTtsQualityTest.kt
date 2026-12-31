package com.mecheri636.offline

import com.mecheri636.offline.qr.ZeroTrustCartValidator
import com.mecheri636.offline.voice.BrahmiScriptBridge
import com.mecheri636.offline.voice.IndianSpokenNormalizer
import com.mecheri636.offline.voice.OfflineTtsManager
import com.mecheri636.offline.voice.OfflineVoiceCandidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BatchV3OfflineTtsQualityTest {

    private val all23 = listOf(
        "en", "ta", "te", "kn", "ml", "hi", "pa", "ur", "mai", "doi", "ks", "sa",
        "mr", "gu", "kok", "sd", "bn", "or", "as", "ne", "brx", "mni", "sat"
    )

    @Test
    fun all23Languages_speakNativeRupeesPaiseGramsAndPacks_withZeroEnglishUnitLeak() {
        for (code in all23) {
            val rsPaise = IndianSpokenNormalizer.formatRupeesPaise(1250L, code)
            assertTrue("Missing rupee word for $code: $rsPaise", rsPaise.contains("12") && rsPaise.contains("50"))
            val spoken = IndianSpokenNormalizer.normalizeFreeText("₹10/20g • 2 bn • 3 pkt • 5 pc", code)
            assertFalse("Raw bullet leaked for $code: $spoken", spoken.contains("•"))
            assertFalse("Raw slash leaked for $code: $spoken", spoken.contains("/"))
            if (code != "en") {
                assertFalse("English 'rupees' leaked for $code: $rsPaise", rsPaise.lowercase().contains("rupees"))
                assertFalse("English 'grams' leaked for $code: $spoken", spoken.lowercase().contains("grams"))
                assertFalse("English 'bunch' leaked for $code: $spoken", spoken.lowercase().contains("bunch"))
                assertFalse("English 'piece' leaked for $code: $spoken", spoken.lowercase().contains("piece"))
            }
        }
        assertEquals("12 ரூபாய் 50 பைசா", IndianSpokenNormalizer.formatRupeesPaise(1250L, "ta"))
        assertEquals("முக்கால் லிட்டர்", IndianSpokenNormalizer.formatWeightOrVolumeMilli(750L, "L", "ta"))
        assertEquals("ஒன்றரை லிட்டர்", IndianSpokenNormalizer.formatWeightOrVolumeMilli(1500L, "L", "ta"))
    }

    @Test
    fun brahmiBridge_preservesArabicScripts_andUsesNativeScriptAcronyms() {
        val ur = "دیسی ٹماٹر، آدھا کلو، 25 روپے"
        assertEquals(ur, BrahmiScriptBridge.bridgeForTts(ur, "ur"))
        assertEquals(BrahmiScriptBridge.ScriptBlock.ARABIC, BrahmiScriptBridge.detectScript("ٹماٹر"))

        val teAcronym = BrahmiScriptBridge.bridgeForTts("MTR,", "te")
        assertTrue("Telugu acronym leaked Devanagari: $teAcronym", teAcronym.none { it.code in 0x0900..0x097F })
        assertTrue("Telugu acronym missing comma: $teAcronym", teAcronym.endsWith(","))
        val knAcronym = BrahmiScriptBridge.bridgeForTts("XL", "kn")
        assertTrue("Kannada acronym leaked Devanagari: $knAcronym", knAcronym.none { it.code in 0x0900..0x097F })
        val mlAcronym = BrahmiScriptBridge.bridgeForTts("RO", "ml")
        assertTrue("Malayalam acronym leaked Devanagari: $mlAcronym", mlAcronym.none { it.code in 0x0900..0x097F })
    }

    @Test
    fun voiceRanker_filtersNotInstalledAndNetwork_prefersVeryHighQuality_andBlocksUnwantedCrossLangFallback() {
        val pool = listOf(
            OfflineVoiceCandidate("ta-in-x-net", "ta", "IN", 500, 100, isNetworkRequired = true, isNotInstalled = false),
            OfflineVoiceCandidate("ta-in-x-stub", "ta", "IN", 500, 100, isNetworkRequired = false, isNotInstalled = true),
            OfflineVoiceCandidate("ta-in-x-low", "ta", "IN", 300, 200, isNetworkRequired = false, isNotInstalled = false),
            OfflineVoiceCandidate("ta-in-x-hiq", "ta", "IN", 500, 250, isNetworkRequired = false, isNotInstalled = false),
            OfflineVoiceCandidate("ta-in-x-fast", "ta", "IN", 500, 150, isNetworkRequired = false, isNotInstalled = false),
            OfflineVoiceCandidate("hi-in-x-hq", "hi", "IN", 500, 150, isNetworkRequired = false, isNotInstalled = false),
            OfflineVoiceCandidate("en-in-x-hq", "en", "IN", 500, 150, isNetworkRequired = false, isNotInstalled = false)
        )

        val bestTa = OfflineTtsManager.rankBestCandidate(pool, "ta")
        assertNotNull(bestTa)
        assertEquals("ta-in-x-fast", bestTa!!.name)

        val userTa = OfflineTtsManager.rankBestCandidate(pool, "ta", preferredVoiceName = "ta-in-x-low")
        assertEquals("ta-in-x-low", userTa!!.name)

        assertNull(OfflineTtsManager.rankBestCandidate(pool, "te", allowCrossLangFallback = false))
        assertEquals("hi-in-x-hq", OfflineTtsManager.rankBestCandidate(pool, "te", allowCrossLangFallback = true)!!.name)

        assertEquals("hi-in-x-hq", OfflineTtsManager.rankBestCandidate(pool, "mai", allowCrossLangFallback = false)!!.name)
    }

    @Test
    fun privacyMask_protectsOpenSpeakerAcrossAll23Languages() {
        for (code in all23) {
            val masked = OfflineTtsManager.applyPrivacyMask(
                rawText = "Sanitary Pads XL 15s",
                safetyClass = ZeroTrustCartValidator.SAFE_PRIVACY,
                langCode = code,
                isPrivateAudioConnected = false
            )
            assertFalse("Sensitive keyword leaked for $code: $masked", masked.lowercase().contains("sanitary"))
            assertTrue("Empty mask for $code", masked.isNotBlank())
        }
    }
}
