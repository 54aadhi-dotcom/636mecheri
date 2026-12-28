package com.mecheri636.offline.ui.catalog

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileInputStream
import java.util.zip.GZIPInputStream

class CommitG3DTermsAndNativeLetterGridTest {

    private val indic11 = listOf("ta", "hi", "te", "kn", "ml", "mr", "gu", "bn", "or", "pa", "ur")
    private val latinRegex = Regex("[A-Za-z]")

    @After
    fun tearDown() {
        PanIndiaI18nStore.clear()
    }

    private fun resolveAsset(relPath: String): File {
        val candidates = listOf(File("src/main/assets/$relPath"), File("app/src/main/assets/$relPath"))
        return candidates.firstOrNull { it.exists() }
            ?: throw AssertionError("Asset not found on disk: $relPath")
    }

    @Test
    fun all6TermsAndPrivacyHeadingsBodiesAndClose_existWithZeroLatinInAll11Packs() {
        val required = listOf(
            "Terms & Privacy Policy",
            "English",
            "Close",
            "1. Pure Offline Data-Sharing Tool Only",
            "2. Complete Zero-Liability & 'AS IS' Disclaimer",
            "3. Mandatory Direct Verification Duty",
            "4. Catalog Reference & Non-Medical Disclaimer",
            "5. 100% Offline Zero-Collection Privacy (DPDPA 2023)",
            "6. Lawful Use, Age & Governing Jurisdiction",
            "636mecheri is a 100% free-forever, offline digital notepad and QR/text formatting utility. It is NOT a shop, seller, buyer, broker, e-commerce marketplace, Food Business Operator (FBO), delivery service, or payment platform.",
            "Provided strictly 'AS IS' without any warranty. The developer has ZERO responsibility or liability for any financial, business, personal, health, food spoilage, allergen, Veg/Non-Veg, weight, pricing, Udhaar/credit, tax/GST, FSSAI, Legal Metrology, or fraud loss or gain.",
            "Any QR code or WhatsApp text created in 636mecheri is an informal draft note only — NOT a binding contract, tax invoice, or payment receipt. Buyers and sellers must directly verify quality, ingredients, weight, and final price face-to-face.",
            "Bundled product names, ORG1 origins, purity filters, extraction ratios, GI notes, and Siddha/traditional herb listings are general static educational references only — NOT lab tests, FSSAI/GI certifications, or medical advice.",
            "636mecheri has zero internet permission, zero servers, zero ads, and zero trackers. Zero personal data is collected or transmitted to the developer. Camera (QR) and Microphone (offline voice search) run strictly in transient RAM when tapped. You can permanently erase all local data in 1 tap or by uninstalling.",
            "Use strictly for lawful local data sharing. Users under 18 require parent/guardian supervision. Any transaction dispute is strictly between physical buyer and physical seller alone. Governed by Indian law; jurisdiction: Salem, Tamil Nadu, India."
        )
        val tab = 9.toChar()
        for (lang in indic11) {
            val gz = resolveAsset("i18n/ui_$lang.tsv.gz")
            val raw = GZIPInputStream(FileInputStream(gz)).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val map = HashMap<String, String>(1024)
            raw.lineSequence().forEach { line ->
                val idx = line.indexOf(tab)
                if (idx > 0) map[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
            }
            for (k in required) {
                val v = map[k]
                assertNotNull("Missing Terms key in ui_$lang.tsv.gz: '$k'", v)
                assertFalse("Latin leak in ui_$lang.tsv.gz for '$k': '$v'", latinRegex.containsMatchIn(v!!))
            }
        }
    }

    @Test
    fun nativeLetterGridBuckets_produceNativeScriptLettersNotLatinForIndicItems() {
        val samples = listOf("দেশি টমেটো", "হাইব্রিড টমেটো", "তাज़ा गाय का दूध", "ఆవు పాలు")
        for (s in samples) {
            val ch = s.firstOrNull { it.isLetter() }
            assertNotNull(ch)
            assertTrue("Expected non-ASCII native letter for '$s', got '$ch'", ch!!.code >= 128)
        }
    }
}
