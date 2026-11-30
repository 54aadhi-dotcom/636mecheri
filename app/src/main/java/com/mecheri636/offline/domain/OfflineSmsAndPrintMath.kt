package com.mecheri636.offline.domain

import java.util.Locale

enum class SmsFormatMode(val label: String) {
    GSM7_1SMS("1-SMS Saver"),
    TANGLISH_1SMS("Tanglish 1-SMS"),
    NATIVE_SCRIPT("Native Script")
}

data class SmsSegmentInfo(
    val charCount: Int,
    val isUcs2: Boolean,
    val segments: Int,
    val perSegmentLimit: Int
)

object OfflineSmsAndPrintMath {
    fun isPureGsm7(text: String): Boolean =
        text.all { ch -> ch == '\n' || (ch.code in 32..126) }

    fun measureSmsSegments(text: String): SmsSegmentInfo {
        val len = text.length
        val ucs2 = !isPureGsm7(text)
        val singleLimit = if (ucs2) 70 else 160
        val multiLimit = if (ucs2) 67 else 153
        val segs = when {
            len == 0 -> 0
            len <= singleLimit -> 1
            else -> (len + multiLimit - 1) / multiLimit
        }
        return SmsSegmentInfo(len, ucs2, segs, if (segs <= 1) singleLimit else multiLimit)
    }

    fun computeTamperHash4(payload: String): String {
        var h = 0x811C9DC5.toInt()
        for (ch in payload) { h = (h xor ch.code) * 0x01000193 }
        return "#" + (h and 0xFFFF).toString(16).uppercase(Locale.US).padStart(4, '0')
    }

    fun formatRsGsm(paise: Long): String {
        val rs = paise / 100L; val p = kotlin.math.abs(paise % 100L)
        return if (p == 0L) "Rs.$rs" else String.format(Locale.US, "Rs.%d.%02d", rs, p)
    }

    fun toGsm7Safe(text: String): String = text
        .replace("₹", "Rs.")
        .map { if (it == '\n' || it.code in 32..126) it else ' ' }
        .joinToString("")
        .replace(Regex("[ \\t]+"), " ")
        .trim()

    fun formatSmartSms(shopName: String, body: String, totalPaise: Long, mode: SmsFormatMode, upiVpa: String = ""): String {
        val hash = computeTamperHash4("$shopName|$body|$totalPaise")
        val upiPart = if (upiVpa.isNotBlank()) " UPI:$upiVpa" else ""
        if (mode == SmsFormatMode.NATIVE_SCRIPT) {
            return "$shopName: $body (${formatRsGsm(totalPaise)})$upiPart $hash".trim()
        }
        val prefix = toGsm7Safe(shopName).take(24)
        val suffix = toGsm7Safe(" ${formatRsGsm(totalPaise)}$upiPart $hash")
        val maxBody = (160 - prefix.length - 2 - suffix.length).coerceAtLeast(12)
        val cleanBody = toGsm7Safe(body).take(maxBody)
        return "$prefix: $cleanBody$suffix".take(160)
    }

    fun buildSmsWorkflow(workflow: String, shopName: String, targetName: String, amountPaise: Long, extra: String, mode: SmsFormatMode, upiVpa: String = ""): String {
        val isTang = mode == SmsFormatMode.TANGLISH_1SMS
        val body = when (workflow) {
            "UDHAAR_DUE" -> if (isTang) "$targetName kadan +${formatRsGsm(amountPaise)} $extra" else "Udhaar +Due for $targetName $extra"
            "UDHAAR_REPAY" -> if (isTang) "$targetName varavu -${formatRsGsm(amountPaise)} $extra" else "Udhaar Paid by $targetName $extra"
            "Z_REPORT" -> if (isTang) "Inraiya kanakku Z-Report $extra" else "Daily Z-Report $extra"
            "TOP_RATES" -> if (isTang) "Kaalai vilai: $extra" else "Morning Rates: $extra"
            "ORDER_READY" -> if (isTang) "$targetName order ready. Vanga $extra" else "Order Ready for $targetName $extra"
            "LOW_STOCK" -> if (isTang) "Mandi vangavum: $extra" else "Low Stock Mandi Buy: $extra"
            "BUYER_LIST" -> if (isTang) "Veettu pattiyal: $extra" else "Family List: $extra"
            else -> if (isTang) "Raseethu $targetName $extra" else "Bill Receipt $targetName $extra"
        }
        return formatSmartSms(shopName, body, amountPaise, mode, upiVpa)
    }

    private fun escHtml(s: String): String = s
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    // Self-contained 1-file offline .html (0 external links, optional Ink-Saver B&W).
    fun buildOfflineHtmlDossier(title: String, subtitle: String, rows: List<Pair<String, String>>, inkSaverBw: Boolean = true): String {
        val bg = "#ffffff"; val fg = "#000000"
        val hdrBg = if (inkSaverBw) "#ffffff" else "#f1f5f9"
        val trs = rows.joinToString("\n") { (k, v) -> "<tr><td>${escHtml(k)}</td><td class='r'>${escHtml(v)}</td></tr>" }
        return """<!DOCTYPE html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>${escHtml(title)}</title><style>body{font-family:sans-serif;background:$bg;color:$fg;margin:12px}table{width:100%;border-collapse:collapse;margin-top:8px}th,td{border:1px solid #000;padding:6px;text-align:left}th{background:$hdrBg}.r{text-align:right;font-weight:700}</style></head><body><h2>${escHtml(title)}</h2><p>${escHtml(subtitle)}</p><table><tr><th>Item / Details</th><th class='r'>Value</th></tr>$trs</table><p><small>Generated 100% Offline • 636mecheri</small></p></body></html>"""
    }

    fun buildPlainPrintTemplate(templateType: String, shopName: String, lines: List<String>, footer: String = ""): String {
        val hdr = when (templateType) {
            "Z_REPORT" -> "DAILY Z-REPORT / STAFF HANDOVER"
            "UDHAAR_PASSBOOK" -> "CUSTOMER UDHAAR MINI-PASSBOOK"
            "RATE_POSTER" -> "TODAY SHOP RATE POSTER"
            "SHELF_TAGS" -> "CUT-OUT SHELF PRICE TAGS"
            "RECOVERY_SHEET" -> "PAPER DISASTER-RECOVERY SHEET"
            else -> "OFFLINE BILL RECEIPT"
        }
        val body = lines.joinToString("\n")
        val hash = computeTamperHash4("$shopName|$hdr|$body")
        return buildString {
            appendLine(shopName.uppercase(Locale.US))
            appendLine(hdr)
            appendLine("------------------------------")
            appendLine(body.ifBlank { "(No items)" })
            appendLine("------------------------------")
            if (footer.isNotBlank()) appendLine(footer)
            appendLine("Verify: $hash • 100% Offline")
        }
    }
}
