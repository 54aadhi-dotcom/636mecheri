package com.mecheri636.offline.domain

import com.mecheri636.offline.data.db.AuditLogEntity
import com.mecheri636.offline.data.db.SellerOrderEntity
import com.mecheri636.offline.data.db.StaffOrderItemJoinedRow
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToLong

enum class LeakageRiskLevel { LOW, MEDIUM, HIGH }

data class BataConfig(
    val enabled: Boolean = false,
    val basePct: Double = 2.0,
    val excludeUnpaidUdhaar: Boolean = true,
    val excludeShortPaid: Boolean = true,
    val excludeOwnerFromPayroll: Boolean = true,
    val taxGstPct: Double = 0.0,
    val slab1ThresholdRs: Long = 5000L,
    val slab1BonusPct: Double = 0.0,
    val slab2ThresholdRs: Long = 10000L,
    val slab2BonusPct: Double = 0.0,
    val categoryPctMap: Map<String, Double> = emptyMap(),
    val productPctMap: Map<Int, Double> = emptyMap()
)

data class StaffItemBataRow(
    val staffName: String,
    val productId: Int,
    val itemName: String,
    val nameEn: String,
    val categoryCode: String,
    val unit: String,
    val netQtyMilli: Long,
    val billCount: Int,
    val grossSalesPaise: Long,
    val eligibleSalesPaise: Long,
    val netExclTaxPaise: Long,
    val appliedBataPct: Double,
    val rateSource: String, // "Prod", "Cat", "Base"
    val bataPayablePaise: Long
)

data class StaffBataSummary(
    val staffName: String,
    val isOwner: Boolean,
    val completedBills: Int,
    val voidCount: Int,
    val grossSalesPaise: Long,
    val paidSalesPaise: Long,
    val cashPaise: Long,
    val upiPaise: Long,
    val unpaidUdhaarPaise: Long,
    val eligibleSalesPaise: Long,
    val netExclTaxPaise: Long,
    val slabBonusPct: Double,
    val effectiveBataPct: Double,
    val bataPayablePaise: Long,
    val payableInPayroll: Boolean
)

data class StaffLeakageRow(
    val staffName: String,
    val completedBills: Int,
    val voidCount: Int,
    val voidPaise: Long,
    val voidRatePct: Double,
    val returnCount: Int,
    val returnPaise: Long,
    val shortPayCount: Int,
    val shortPayPaise: Long,
    val discountErosionPaise: Long,
    val pinFailCount: Int,
    val risk: LeakageRiskLevel
)

data class LeakageAlertEvent(
    val createdAt: Long,
    val staffName: String,
    val type: String,
    val refId: String,
    val summary: String,
    val impactPaise: Long
)

data class LeakageRadarReport(
    val staffRows: List<StaffLeakageRow>,
    val flaggedEvents: List<LeakageAlertEvent>,
    val totalVoidPaise: Long,
    val totalReturnPaise: Long,
    val totalShortPayPaise: Long,
    val totalDiscountErosionPaise: Long
)

data class HourlySalesBucket(
    val hour24: Int,
    val label: String,
    val orderCount: Int,
    val revenuePaise: Long,
    val avgBillPaise: Long,
    val isPeak: Boolean
)

data class StaffOpResult(
    val ok: Boolean,
    val message: String,
    val updatedRoster: List<Pair<String, String>>? = null,
    val auditAction: String? = null,
    val auditSummary: String? = null
)

object AZIndexHelper {
    private val ORDER = (('A'..'Z').map { it.toString() } + "#")

    fun bucketLetterOf(primary: String, fallbackEn: String = ""): String {
        fun firstAscii(s: String): String? {
            val ch = s.trim().firstOrNull { it.isLetterOrDigit() } ?: return null
            return if (ch in 'A'..'Z' || ch in 'a'..'z') ch.uppercaseChar().toString() else null
        }
        return firstAscii(primary) ?: firstAscii(fallbackEn) ?: "#"
    }

    fun <T> letterCounts(
        items: List<T>,
        primaryOf: (T) -> String,
        fallbackEnOf: (T) -> String = { "" }
    ): LinkedHashMap<String, Int> {
        val raw = HashMap<String, Int>()
        items.forEach { item ->
            val key = bucketLetterOf(primaryOf(item), fallbackEnOf(item))
            raw[key] = (raw[key] ?: 0) + 1
        }
        val out = LinkedHashMap<String, Int>()
        ORDER.forEach { k -> raw[k]?.let { out[k] = it } }
        return out
    }

    fun <T> filterAndSortAZ(
        items: List<T>,
        selectedLetter: String?,
        query: String,
        primaryOf: (T) -> String,
        fallbackEnOf: (T) -> String = { "" },
        extraSearchOf: (T) -> String = { "" }
    ): List<T> {
        val q = query.trim().lowercase(Locale.US)
        return items.filter { item ->
            val p = primaryOf(item)
            val f = fallbackEnOf(item)
            val letterOk = selectedLetter.isNullOrBlank() || bucketLetterOf(p, f) == selectedLetter
            val queryOk = q.isEmpty() ||
                p.lowercase(Locale.US).contains(q) ||
                f.lowercase(Locale.US).contains(q) ||
                extraSearchOf(item).lowercase(Locale.US).contains(q)
            letterOk && queryOk
        }.sortedBy { item ->
            val p = primaryOf(item).trim()
            val f = fallbackEnOf(item).trim()
            (if (f.isNotEmpty()) f else p).lowercase(Locale.US)
        }
    }
}

object StaffBataAndRadarEngine {
    const val MAX_PIN_ATTEMPTS = 5
    const val LOCKOUT_DURATION_MS = 30_000L
    private const val HASH_PREFIX = "v1:"
    private val STAFF_RX = Regex("\\[Staff:\\s*([^\\]]+)\\]")
    private val IST_TZ = TimeZone.getTimeZone("Asia/Kolkata")

    // ---------- 1. Anti-Cheat Staff & PIN Security ----------

    fun sanitizeName(raw: String): String =
        raw.replace("|", "")
            .replace(";", "")
            .replace("[", "")
            .replace("]", "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(16)

    fun normalizeCompareKey(raw: String): String =
        sanitizeName(raw).replace(" ", "").lowercase(Locale.US)

    fun isValidPinFormat(pin: String): Boolean =
        pin.length in 4..6 && pin.all { it in '0'..'9' }

    fun isHashedPin(stored: String): Boolean = stored.startsWith(HASH_PREFIX) && stored.count { it == ':' } == 2

    fun hashPin(pin: String, fixedSaltHex: String? = null): String {
        require(isValidPinFormat(pin)) { "PIN must be 4-6 digits" }
        val saltHex = fixedSaltHex ?: ByteArray(8).also { SecureRandom().nextBytes(it) }
            .joinToString("") { "%02x".format(it) }
        val digest = sha256Hex("$saltHex:$pin")
        return "$HASH_PREFIX$saltHex:$digest"
    }

    fun verifyPin(enteredPin: String, storedPinOrHash: String): Boolean {
        if (storedPinOrHash.isBlank()) return true
        if (enteredPin.isBlank()) return false
        return if (isHashedPin(storedPinOrHash)) {
            val parts = storedPinOrHash.split(':')
            if (parts.size != 3) return false
            val expected = sha256Hex("${parts[1]}:$enteredPin").toByteArray(Charsets.UTF_8)
            val actual = parts[2].toByteArray(Charsets.UTF_8)
            MessageDigest.isEqual(expected, actual)
        } else {
            MessageDigest.isEqual(
                enteredPin.toByteArray(Charsets.UTF_8),
                storedPinOrHash.toByteArray(Charsets.UTF_8)
            )
        }
    }

    fun migrateRosterPinsToHashes(roster: List<Pair<String, String>>): List<Pair<String, String>> {
        val base = roster.ifEmpty { listOf("Owner" to "") }
        return base.map { (nm, p) ->
            val clean = sanitizeName(nm).ifBlank { "Owner" }
            val hashed = when {
                p.isBlank() -> ""
                isHashedPin(p) -> p
                isValidPinFormat(p) -> hashPin(p)
                else -> ""
            }
            clean to hashed
        }
    }

    fun isOwnerPinConfigured(roster: List<Pair<String, String>>): Boolean =
        roster.firstOrNull()?.second?.isNotBlank() == true

    fun hasDuplicateName(roster: List<Pair<String, String>>, candidate: String, excludeIndex: Int = -1): Boolean {
        val key = normalizeCompareKey(candidate)
        if (key.isEmpty()) return true
        return roster.indices.any { idx -> idx != excludeIndex && normalizeCompareKey(roster[idx].first) == key }
    }

    fun setupOrUpdateOwner(
        roster: List<Pair<String, String>>,
        currentOwnerPin: String,
        newOwnerName: String,
        newOwnerPin: String
    ): StaffOpResult {
        val base = roster.ifEmpty { listOf("Owner" to "") }.toMutableList()
        val oldOwner = base[0]
        if (oldOwner.second.isNotBlank() && !verifyPin(currentOwnerPin, oldOwner.second)) {
            return StaffOpResult(false, "Wrong Owner PIN")
        }
        val cleanName = sanitizeName(newOwnerName)
        if (cleanName.isBlank()) return StaffOpResult(false, "Owner name required")
        if (hasDuplicateName(base, cleanName, excludeIndex = 0)) {
            return StaffOpResult(false, "Name '$cleanName' already used by staff")
        }
        val finalStoredPin = when {
            newOwnerPin.isBlank() && oldOwner.second.isNotBlank() -> oldOwner.second
            isValidPinFormat(newOwnerPin) -> hashPin(newOwnerPin)
            else -> return StaffOpResult(false, "Owner PIN must be 4-6 digits")
        }
        base[0] = cleanName to finalStoredPin
        return StaffOpResult(
            ok = true,
            message = "Owner updated: $cleanName",
            updatedRoster = base,
            auditAction = "OWNER_UPDATED",
            auditSummary = "${oldOwner.first} -> $cleanName (PIN ${if (newOwnerPin.isNotBlank()) "set" else "kept"})"
        )
    }

    fun addStaffByOwner(
        roster: List<Pair<String, String>>,
        ownerPin: String,
        staffName: String,
        staffPin: String
    ): StaffOpResult {
        val base = roster.ifEmpty { listOf("Owner" to "") }
        if (!isOwnerPinConfigured(base)) {
            return StaffOpResult(false, "Set Owner PIN first before adding staff")
        }
        if (!verifyPin(ownerPin, base[0].second)) {
            return StaffOpResult(false, "Wrong Owner PIN")
        }
        val cleanName = sanitizeName(staffName)
        if (cleanName.isBlank()) return StaffOpResult(false, "Staff name required")
        if (hasDuplicateName(base, cleanName)) {
            return StaffOpResult(false, "Staff '$cleanName' already exists (no overwrite allowed)")
        }
        if (!isValidPinFormat(staffPin)) {
            return StaffOpResult(false, "Staff PIN must be 4-6 digits")
        }
        val updated = base + (cleanName to hashPin(staffPin))
        return StaffOpResult(
            ok = true,
            message = "Added staff: $cleanName",
            updatedRoster = updated,
            auditAction = "STAFF_ADDED",
            auditSummary = "Owner added staff '$cleanName'"
        )
    }

    fun editStaffByOwner(
        roster: List<Pair<String, String>>,
        ownerPin: String,
        oldName: String,
        newName: String,
        newPinOrBlankKeep: String
    ): StaffOpResult {
        val base = roster.ifEmpty { listOf("Owner" to "") }.toMutableList()
        if (!isOwnerPinConfigured(base) || !verifyPin(ownerPin, base[0].second)) {
            return StaffOpResult(false, "Wrong Owner PIN")
        }
        val idx = base.indexOfFirst { normalizeCompareKey(it.first) == normalizeCompareKey(oldName) }
        if (idx <= 0) return StaffOpResult(false, "Staff not found")
        val cleanName = sanitizeName(newName)
        if (cleanName.isBlank()) return StaffOpResult(false, "Staff name required")
        if (hasDuplicateName(base, cleanName, excludeIndex = idx)) {
            return StaffOpResult(false, "Name '$cleanName' already exists")
        }
        val pinHash = if (newPinOrBlankKeep.isBlank()) {
            base[idx].second
        } else {
            if (!isValidPinFormat(newPinOrBlankKeep)) return StaffOpResult(false, "PIN must be 4-6 digits")
            hashPin(newPinOrBlankKeep)
        }
        base[idx] = cleanName to pinHash
        return StaffOpResult(
            ok = true,
            message = "Updated staff: $cleanName",
            updatedRoster = base,
            auditAction = if (newPinOrBlankKeep.isNotBlank()) "PIN_RESET" else "STAFF_RENAMED",
            auditSummary = "Owner updated '$oldName' -> '$cleanName'${if (newPinOrBlankKeep.isNotBlank()) " (PIN reset)" else ""}"
        )
    }

    fun removeStaffByOwner(
        roster: List<Pair<String, String>>,
        ownerPin: String,
        targetName: String
    ): StaffOpResult {
        val base = roster.ifEmpty { listOf("Owner" to "") }
        if (!isOwnerPinConfigured(base) || !verifyPin(ownerPin, base[0].second)) {
            return StaffOpResult(false, "Wrong Owner PIN")
        }
        val idx = base.indexOfFirst { normalizeCompareKey(it.first) == normalizeCompareKey(targetName) }
        if (idx <= 0) return StaffOpResult(false, "Cannot remove Owner")
        val removed = base[idx].first
        val updated = base.filterIndexed { i, _ -> i != idx }
        return StaffOpResult(
            ok = true,
            message = "Removed staff: $removed",
            updatedRoster = updated,
            auditAction = "STAFF_REMOVED",
            auditSummary = "Owner removed staff '$removed'"
        )
    }

    fun changeOwnStaffPin(
        roster: List<Pair<String, String>>,
        staffName: String,
        oldPin: String,
        newPin: String
    ): StaffOpResult {
        val base = roster.ifEmpty { listOf("Owner" to "") }.toMutableList()
        val idx = base.indexOfFirst { normalizeCompareKey(it.first) == normalizeCompareKey(staffName) }
        if (idx < 0) return StaffOpResult(false, "Account not found")
        if (base[idx].second.isNotBlank() && !verifyPin(oldPin, base[idx].second)) {
            return StaffOpResult(false, "Wrong current PIN")
        }
        if (!isValidPinFormat(newPin)) return StaffOpResult(false, "New PIN must be 4-6 digits")
        base[idx] = base[idx].first to hashPin(newPin)
        return StaffOpResult(
            ok = true,
            message = "PIN updated for ${base[idx].first}",
            updatedRoster = base,
            auditAction = "PIN_CHANGED",
            auditSummary = "${base[idx].first} changed own PIN"
        )
    }

    fun checkLockoutRemainingMs(failCount: Int, lockoutUntilMs: Long, nowMs: Long): Long =
        if (failCount >= MAX_PIN_ATTEMPTS && lockoutUntilMs > nowMs) lockoutUntilMs - nowMs else 0L

    fun extractStaffName(utrNote: String, fallbackOwner: String = "Owner"): String =
        STAFF_RX.find(utrNote)?.groupValues?.getOrNull(1)?.trim()?.ifBlank { fallbackOwner } ?: fallbackOwner

    fun stripStaffTag(rawNote: String): String =
        STAFF_RX.replace(rawNote, "").replace(Regex("\\s+"), " ").trim()

    fun preserveStaffTag(originalUtrNote: String, editedFreeNote: String, fallbackOwner: String = "Owner"): String {
        val lockedStaff = extractStaffName(originalUtrNote, fallbackOwner)
        val cleanNote = stripStaffTag(editedFreeNote)
        return if (cleanNote.isBlank()) "[Staff: $lockedStaff]" else "[Staff: $lockedStaff] $cleanNote"
    }

    // ---------- 2. Bata Config Serialization (BackupVault-Safe) ----------

    fun serializeBataConfig(cfg: BataConfig): String {
        val cats = cfg.categoryPctMap.entries.joinToString(",") { "${it.key.uppercase(Locale.US)}:${"%.2f".format(Locale.US, it.value)}" }
        val prods = cfg.productPctMap.entries.joinToString(",") { "${it.key}:${"%.2f".format(Locale.US, it.value)}" }
        return listOf(
            if (cfg.enabled) "1" else "0",
            "%.2f".format(Locale.US, cfg.basePct.coerceIn(0.0, 50.0)),
            if (cfg.excludeUnpaidUdhaar) "1" else "0",
            if (cfg.excludeShortPaid) "1" else "0",
            if (cfg.excludeOwnerFromPayroll) "1" else "0",
            "%.2f".format(Locale.US, cfg.taxGstPct.coerceIn(0.0, 50.0)),
            cfg.slab1ThresholdRs.coerceAtLeast(0L).toString(),
            "%.2f".format(Locale.US, cfg.slab1BonusPct.coerceIn(0.0, 25.0)),
            cfg.slab2ThresholdRs.coerceAtLeast(0L).toString(),
            "%.2f".format(Locale.US, cfg.slab2BonusPct.coerceIn(0.0, 25.0)),
            cats,
            prods
        ).joinToString("|")
    }

    fun deserializeBataConfig(raw: String?): BataConfig {
        if (raw.isNullOrBlank()) return BataConfig()
        val p = raw.split("|")
        if (p.size < 10) return BataConfig()
        val cats = LinkedHashMap<String, Double>()
        p.getOrNull(10)?.split(",")?.forEach { kv ->
            val sp = kv.split(":")
            if (sp.size == 2) sp[1].toDoubleOrNull()?.let { v -> if (sp[0].isNotBlank()) cats[sp[0].uppercase(Locale.US)] = v.coerceIn(0.0, 50.0) }
        }
        val prods = LinkedHashMap<Int, Double>()
        p.getOrNull(11)?.split(",")?.forEach { kv ->
            val sp = kv.split(":")
            if (sp.size == 2) {
                val id = sp[0].toIntOrNull(); val v = sp[1].toDoubleOrNull()
                if (id != null && v != null) prods[id] = v.coerceIn(0.0, 50.0)
            }
        }
        return BataConfig(
            enabled = p[0] == "1",
            basePct = (p[1].toDoubleOrNull() ?: 2.0).coerceIn(0.0, 50.0),
            excludeUnpaidUdhaar = p[2] == "1",
            excludeShortPaid = p[3] == "1",
            excludeOwnerFromPayroll = p[4] == "1",
            taxGstPct = (p[5].toDoubleOrNull() ?: 0.0).coerceIn(0.0, 50.0),
            slab1ThresholdRs = (p[6].toLongOrNull() ?: 5000L).coerceAtLeast(0L),
            slab1BonusPct = (p[7].toDoubleOrNull() ?: 0.0).coerceIn(0.0, 25.0),
            slab2ThresholdRs = (p[8].toLongOrNull() ?: 10000L).coerceAtLeast(0L),
            slab2BonusPct = (p[9].toDoubleOrNull() ?: 0.0).coerceIn(0.0, 25.0),
            categoryPctMap = cats,
            productPctMap = prods
        )
    }

    // ---------- 3. Cheat-Proof Collection Bata & Staff x Item Engine ----------

    fun stripTaxPaise(grossPaise: Long, taxGstPct: Double): Long {
        if (grossPaise <= 0L) return 0L
        val tax = taxGstPct.coerceIn(0.0, 50.0)
        if (tax <= 0.0) return grossPaise
        return ((grossPaise.toDouble() * 100.0) / (100.0 + tax)).roundToLong()
    }

    fun eligibleOrderPaise(order: SellerOrderEntity, config: BataConfig): Long {
        if (order.orderStatus == "VOIDED" || order.paymentStatus == "VOID") return 0L
        val total = order.totalPaise.coerceAtLeast(0L)
        if (total <= 0L) return 0L
        val paid = order.collectedPaise.coerceIn(0L, total)
        val isUdhaar = order.paymentMode == "UDHAAR" || order.varianceReason == "UDHAAR_DUE"
        val isShort = order.varianceReason in setOf("SHORT_FALSE_PAYMENT", "FAKE_UPI", "SHORT_CASH") || paid < total
        return when {
            isUdhaar && config.excludeUnpaidUdhaar -> paid
            !isUdhaar && isShort && config.excludeShortPaid -> paid
            else -> total
        }
    }

    fun resolveItemBataPct(productId: Int, categoryCode: String, config: BataConfig): Pair<Double, String> {
        config.productPctMap[productId]?.let { return it to "Prod" }
        config.categoryPctMap[categoryCode.uppercase(Locale.US)]?.let { return it to "Cat" }
        return config.basePct to "Base"
    }

    fun slabBonusFor(netExclTaxPaise: Long, config: BataConfig): Double {
        val rs = netExclTaxPaise / 100L
        return when {
            config.slab2ThresholdRs > 0L && config.slab2BonusPct > 0.0 && rs >= config.slab2ThresholdRs -> config.slab2BonusPct
            config.slab1ThresholdRs > 0L && config.slab1BonusPct > 0.0 && rs >= config.slab1ThresholdRs -> config.slab1BonusPct
            else -> 0.0
        }
    }

    fun computeStaffItemBataRows(
        joinedLines: List<StaffOrderItemJoinedRow>,
        config: BataConfig,
        fallbackOwner: String = "Owner"
    ): List<StaffItemBataRow> {
        val nonVoid = joinedLines.filter { it.orderStatus != "VOIDED" && it.paymentStatus != "VOID" }
        val orderSlabNetByStaff = HashMap<String, Long>()
        // First pass: calculate per-line eligible net excl tax so target slabs apply accurately
        data class LineCalc(
            val staff: String,
            val row: StaffOrderItemJoinedRow,
            val netQty: Long,
            val lineGross: Long,
            val lineElig: Long,
            val lineNetExclTax: Long
        )
        val calcs = nonVoid.mapNotNull { r ->
            val netQty = (r.qtyMilli - r.returnedQtyMilli).coerceAtLeast(0L)
            if (netQty <= 0L || r.qtyMilli <= 0L) return@mapNotNull null
            val staff = extractStaffName(r.utrNote, fallbackOwner)
            val lineGross = ((r.lineTotalPaise * netQty) + (r.qtyMilli / 2L)) / r.qtyMilli
            val ordTotal = r.orderTotalPaise.coerceAtLeast(0L)
            val ordPaid = r.orderCollectedPaise.coerceIn(0L, ordTotal)
            val isUdhaar = r.paymentMode == "UDHAAR" || r.orderVarianceReason == "UDHAAR_DUE"
            val isShort = r.orderVarianceReason in setOf("SHORT_FALSE_PAYMENT", "FAKE_UPI", "SHORT_CASH") || ordPaid < ordTotal
            val ordElig = when {
                ordTotal <= 0L -> 0L
                isUdhaar && config.excludeUnpaidUdhaar -> ordPaid
                !isUdhaar && isShort && config.excludeShortPaid -> ordPaid
                else -> ordTotal
            }
            val lineElig = if (ordTotal > 0L) ((lineGross.toDouble() * ordElig.toDouble()) / ordTotal.toDouble()).roundToLong() else 0L
            val lineNet = stripTaxPaise(lineElig, config.taxGstPct)
            orderSlabNetByStaff[staff] = (orderSlabNetByStaff[staff] ?: 0L) + lineNet
            LineCalc(staff, r, netQty, lineGross, lineElig, lineNet)
        }

        return calcs.groupBy { it.staff to it.row.productId }.map { (key, list) ->
            val (staff, pid) = key
            val first = list.first().row
            val netQty = list.sumOf { it.netQty }
            val bills = list.map { it.row.orderId }.distinct().size
            val gross = list.sumOf { it.lineGross }
            val elig = list.sumOf { it.lineElig }
            val netExcl = list.sumOf { it.lineNetExclTax }
            val (baseItemPct, src) = resolveItemBataPct(pid, first.categoryCode, config)
            val bonus = slabBonusFor(orderSlabNetByStaff[staff] ?: 0L, config)
            val effPct = (baseItemPct + bonus).coerceIn(0.0, 50.0)
            val bataP = ((netExcl.toDouble() * effPct) / 100.0).roundToLong()
            StaffItemBataRow(
                staffName = staff,
                productId = pid,
                itemName = first.itemName,
                nameEn = first.nameEn,
                categoryCode = first.categoryCode,
                unit = first.unit,
                netQtyMilli = netQty,
                billCount = bills,
                grossSalesPaise = gross,
                eligibleSalesPaise = elig,
                netExclTaxPaise = netExcl,
                appliedBataPct = effPct,
                rateSource = if (bonus > 0.0) "$src+Slab" else src,
                bataPayablePaise = bataP
            )
        }.sortedByDescending { it.netExclTaxPaise }
    }

    fun computeStaffSummaries(
        orders: List<SellerOrderEntity>,
        itemBataRows: List<StaffItemBataRow>,
        roster: List<Pair<String, String>>,
        config: BataConfig
    ): List<StaffBataSummary> {
        val ownerName = roster.firstOrNull()?.first ?: "Owner"
        val ordByStaff = orders.groupBy { extractStaffName(it.utrNote, ownerName) }
        val itemByStaff = itemBataRows.groupBy { it.staffName }
        val allNames = (roster.map { it.first } + ordByStaff.keys + itemByStaff.keys).distinct()
        return allNames.map { nm ->
            val isOwner = normalizeCompareKey(nm) == normalizeCompareKey(ownerName)
            val list = ordByStaff[nm].orEmpty()
            val ok = list.filter { it.orderStatus != "VOIDED" && it.paymentStatus != "VOID" }
            val voids = list.size - ok.size
            val gross = ok.sumOf { it.totalPaise }
            val paid = ok.sumOf { it.collectedPaise }
            val cash = ok.sumOf { it.cashPaise }
            val upi = ok.sumOf { it.upiPaise }
            val unpaidUdhaar = ok.filter { it.paymentMode == "UDHAAR" || it.varianceReason == "UDHAAR_DUE" }
                .sumOf { (it.totalPaise - it.collectedPaise).coerceAtLeast(0L) }
            val elig = ok.sumOf { eligibleOrderPaise(it, config) }
            val netExcl = stripTaxPaise(elig, config.taxGstPct)
            val slabBonus = slabBonusFor(netExcl, config)
            val itemsForStaff = itemByStaff[nm].orEmpty()
            val bataP = if (itemsForStaff.isNotEmpty()) {
                itemsForStaff.sumOf { it.bataPayablePaise }
            } else {
                ((netExcl.toDouble() * (config.basePct + slabBonus)) / 100.0).roundToLong()
            }
            val effPct = if (netExcl > 0L) (bataP * 100.0) / netExcl.toDouble() else (config.basePct + slabBonus)
            val payable = config.enabled && (!isOwner || !config.excludeOwnerFromPayroll)
            StaffBataSummary(
                staffName = nm,
                isOwner = isOwner,
                completedBills = ok.size,
                voidCount = voids,
                grossSalesPaise = gross,
                paidSalesPaise = paid,
                cashPaise = cash,
                upiPaise = upi,
                unpaidUdhaarPaise = unpaidUdhaar,
                eligibleSalesPaise = elig,
                netExclTaxPaise = netExcl,
                slabBonusPct = slabBonus,
                effectiveBataPct = effPct,
                bataPayablePaise = if (payable) bataP else 0L,
                payableInPayroll = payable
            )
        }
    }

    // ---------- 4. Leakage Radar Engine ----------

    fun computeLeakageRadar(
        orders: List<SellerOrderEntity>,
        joinedLines: List<StaffOrderItemJoinedRow>,
        auditLogs: List<AuditLogEntity>,
        catalogPriceByProduct: Map<Int, Long>,
        fallbackOwner: String = "Owner"
    ): LeakageRadarReport {
        val ordByStaff = orders.groupBy { extractStaffName(it.utrNote, fallbackOwner) }
        val linesByStaff = joinedLines.groupBy { extractStaffName(it.utrNote, fallbackOwner) }
        val pinFailsByStaff = HashMap<String, Int>()
        val flagged = ArrayList<LeakageAlertEvent>()

        orders.forEach { o ->
            val st = extractStaffName(o.utrNote, fallbackOwner)
            val isVoid = o.orderStatus == "VOIDED" || o.paymentStatus == "VOID"
            if (isVoid) {
                flagged.add(LeakageAlertEvent(o.createdAt, st, "VOID", o.receiptCode, "Voided ${o.paymentMode} bill", o.totalPaise))
            } else if (o.varianceReason in setOf("SHORT_FALSE_PAYMENT", "FAKE_UPI", "SHORT_CASH") && o.variancePaise > 0L) {
                flagged.add(LeakageAlertEvent(o.createdAt, st, "SHORT_PAY", o.receiptCode, o.varianceReason, o.variancePaise))
            } else if (o.varianceReason in setOf("BARGAIN_DISCOUNT", "DISCOUNT_GIVEN") && o.variancePaise > 0L) {
                flagged.add(LeakageAlertEvent(o.createdAt, st, "DISCOUNT", o.receiptCode, o.varianceReason, o.variancePaise))
            }
        }

        joinedLines.filter { it.orderStatus != "VOIDED" && it.paymentStatus != "VOID" && it.returnedQtyMilli > 0L }.forEach { r ->
            val st = extractStaffName(r.utrNote, fallbackOwner)
            val retP = if (r.qtyMilli > 0L) ((r.lineTotalPaise * r.returnedQtyMilli) + (r.qtyMilli / 2L)) / r.qtyMilli else 0L
            flagged.add(LeakageAlertEvent(r.createdAt, st, "RETURN", r.receiptCode, "Returned ${r.itemName}", retP))
        }

        auditLogs.filter { it.actionType in setOf("STAFF_PIN_FAIL", "STAFF_ADDED", "STAFF_REMOVED", "PIN_RESET", "PIN_CHANGED", "SHIFT_SWITCH", "OWNER_UPDATED") }
            .forEach { a ->
                val refStaff = a.refId.ifBlank { fallbackOwner }
                if (a.actionType == "STAFF_PIN_FAIL") {
                    pinFailsByStaff[refStaff] = (pinFailsByStaff[refStaff] ?: 0) + 1
                }
                flagged.add(LeakageAlertEvent(a.createdAt, refStaff, a.actionType, a.refId, a.summary, a.deltaPaise))
            }

        val allStaff = (ordByStaff.keys + linesByStaff.keys + pinFailsByStaff.keys).distinct().sorted()
        val rows = allStaff.map { st ->
            val list = ordByStaff[st].orEmpty()
            val voids = list.filter { it.orderStatus == "VOIDED" || it.paymentStatus == "VOID" }
            val ok = list.filter { it.orderStatus != "VOIDED" && it.paymentStatus != "VOID" }
            val voidP = voids.sumOf { it.totalPaise }
            val voidRate = if (list.isNotEmpty()) (voids.size * 100.0) / list.size.toDouble() else 0.0
            val shorts = ok.filter { it.varianceReason in setOf("SHORT_FALSE_PAYMENT", "FAKE_UPI", "SHORT_CASH") && it.variancePaise > 0L }
            val shortP = shorts.sumOf { it.variancePaise }
            val stLines = linesByStaff[st].orEmpty().filter { it.orderStatus != "VOIDED" && it.paymentStatus != "VOID" }
            val retLines = stLines.filter { it.returnedQtyMilli > 0L }
            val retP = retLines.sumOf { r -> if (r.qtyMilli > 0L) ((r.lineTotalPaise * r.returnedQtyMilli) + (r.qtyMilli / 2L)) / r.qtyMilli else 0L }
            val lineDisc = stLines.sumOf { r ->
                val netQ = (r.qtyMilli - r.returnedQtyMilli).coerceAtLeast(0L)
                val catP = catalogPriceByProduct[r.productId] ?: 0L
                if (r.productId > 0 && catP > 0L && netQ > 0L && r.qtyMilli > 0L) {
                    val expectedP = SellerOperationsEngine.computeLinePaise(netQ, catP)
                    val actualP = ((r.lineTotalPaise * netQ) + (r.qtyMilli / 2L)) / r.qtyMilli
                    (expectedP - actualP).coerceAtLeast(0L)
                } else 0L
            }
            val ordDisc = ok.filter { it.varianceReason in setOf("BARGAIN_DISCOUNT", "DISCOUNT_GIVEN") && it.variancePaise > 0L }.sumOf { it.variancePaise }
            val discErosion = lineDisc + ordDisc
            val fails = pinFailsByStaff[st] ?: 0
            val risk = when {
                shorts.isNotEmpty() || voidRate > 10.0 || fails >= 3 -> LeakageRiskLevel.HIGH
                voidRate > 5.0 || retLines.size >= 3 || discErosion >= 5000L -> LeakageRiskLevel.MEDIUM
                else -> LeakageRiskLevel.LOW
            }
            StaffLeakageRow(st, ok.size, voids.size, voidP, voidRate, retLines.size, retP, shorts.size, shortP, discErosion, fails, risk)
        }.sortedWith(compareByDescending<StaffLeakageRow> { it.risk.ordinal }.thenByDescending { it.shortPayPaise + it.voidPaise })

        return LeakageRadarReport(
            staffRows = rows,
            flaggedEvents = flagged.sortedByDescending { it.createdAt }.take(120),
            totalVoidPaise = rows.sumOf { it.voidPaise },
            totalReturnPaise = rows.sumOf { it.returnPaise },
            totalShortPayPaise = rows.sumOf { it.shortPayPaise },
            totalDiscountErosionPaise = rows.sumOf { it.discountErosionPaise }
        )
    }

    // ---------- 5. Hourly Sales Heatmap (IST) ----------

    fun computeHourlyHeatmap(
        orders: List<SellerOrderEntity>,
        staffFilter: String? = null,
        fallbackOwner: String = "Owner"
    ): List<HourlySalesBucket> {
        val ok = orders.filter { o ->
            o.orderStatus != "VOIDED" && o.paymentStatus != "VOID" &&
                (staffFilter.isNullOrBlank() || staffFilter == "ALL" ||
                    normalizeCompareKey(extractStaffName(o.utrNote, fallbackOwner)) == normalizeCompareKey(staffFilter))
        }
        if (ok.isEmpty()) return emptyList()
        val cal = Calendar.getInstance(IST_TZ)
        val byHour = ok.groupBy { o ->
            cal.timeInMillis = o.createdAt
            cal.get(Calendar.HOUR_OF_DAY)
        }
        val maxRev = byHour.values.maxOfOrNull { list -> list.sumOf { it.totalPaise } } ?: 0L
        return byHour.keys.sorted().map { hr ->
            val list = byHour[hr].orEmpty()
            val rev = list.sumOf { it.totalPaise }
            val avg = if (list.isNotEmpty()) rev / list.size else 0L
            HourlySalesBucket(
                hour24 = hr,
                label = formatHourRangeIst(hr),
                orderCount = list.size,
                revenuePaise = rev,
                avgBillPaise = avg,
                isPeak = maxRev > 0L && rev == maxRev
            )
        }
    }

    fun formatHourRangeIst(hour24: Int): String {
        fun fmt(h: Int): String {
            val h24 = ((h % 24) + 24) % 24
            val suffix = if (h24 < 12) "AM" else "PM"
            val h12 = when { h24 == 0 -> 12; h24 > 12 -> h24 - 12; else -> h24 }
            return "$h12$suffix"
        }
        return "${fmt(hour24)}–${fmt(hour24 + 1)}"
    }

    fun buildStaffBataCsvTable(
        dateRangeLabel: String,
        rows: List<StaffItemBataRow>,
        taxGstPct: Double
    ): Pair<List<String>, List<List<String>>> {
        val headers = listOf(
            "DateRange", "Staff", "ProductId", "ItemName", "Category", "Unit",
            "NetQty", "Bills", "GrossRs", "EligibleRs", "TaxGstPct", "NetExclTaxRs",
            "BataPct", "RateRule", "BataPayableRs"
        )
        val data = rows.map { r ->
            listOf(
                dateRangeLabel,
                r.staffName,
                r.productId.toString(),
                r.itemName,
                r.categoryCode,
                r.unit,
                "%.3f".format(Locale.US, r.netQtyMilli / 1000.0),
                r.billCount.toString(),
                "%.2f".format(Locale.US, r.grossSalesPaise / 100.0),
                "%.2f".format(Locale.US, r.eligibleSalesPaise / 100.0),
                "%.2f".format(Locale.US, taxGstPct),
                "%.2f".format(Locale.US, r.netExclTaxPaise / 100.0),
                "%.2f".format(Locale.US, r.appliedBataPct),
                r.rateSource,
                "%.2f".format(Locale.US, r.bataPayablePaise / 100.0)
            )
        }
        return headers to data
    }

    private fun sha256Hex(input: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
