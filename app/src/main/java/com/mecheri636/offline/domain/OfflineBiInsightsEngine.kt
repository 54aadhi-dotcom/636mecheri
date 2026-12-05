package com.mecheri636.offline.domain

import com.mecheri636.offline.data.db.*
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.abs
import kotlin.math.roundToLong

// ---------- 1. Profit Waterfall ----------

data class ProfitWaterfallStep(
    val key: String,
    val labelEn: String,
    val labelTa: String,
    val amountPaise: Long,
    val isDeduction: Boolean,
    val isNetResult: Boolean = false
)

data class ProfitWaterfallModel(
    val grossBilledPaise: Long,
    val voidedPaise: Long,
    val returnPaise: Long,
    val discountAndRoundOffPaise: Long,
    val netSalesPaise: Long,
    val cogsPaise: Long,
    val grossProfitPaise: Long,
    val expensesPaise: Long,
    val wasteLossPaise: Long,
    val staffBataPaise: Long,
    val trueNetProfitPaise: Long,
    val grossMarginPct: Double,
    val netMarginPct: Double,
    val steps: List<ProfitWaterfallStep>
)

// ---------- 2. Payment Mix Donut ----------

data class PaymentMixSlice(
    val key: String,
    val label: String,
    val amountPaise: Long,
    val billCount: Int,
    val sharePct: Double
)

data class PaymentMixModel(
    val totalPaise: Long,
    val liquidPct: Double,
    val slices: List<PaymentMixSlice>
)

// ---------- 3. 4-Tier Quality Mix ----------

data class TierMixBucket(
    val tierKey: String,
    val label: String,
    val revenuePaise: Long,
    val qtyMilli: Long,
    val revenueSharePct: Double,
    val qtySharePct: Double
)

data class TierMixModel(
    val totalRevenuePaise: Long,
    val totalQtyMilli: Long,
    val buckets: List<TierMixBucket>
)

// ---------- 4. 7D / 30D Dual Trend Sparkline ----------

data class DailyTrendPoint(
    val dayKey: String,
    val shortLabel: String,
    val orderCount: Int,
    val salesPaise: Long,
    val profitPaise: Long,
    val isPeakSales: Boolean = false,
    val isLowSales: Boolean = false
)

// ---------- 5. Leakage 180° Gauge ----------

data class LeakageBar(
    val key: String,
    val label: String,
    val count: Int,
    val amountPaise: Long
)

data class LeakageGaugeModel(
    val leakagePaise: Long,
    val grossBasePaise: Long,
    val leakagePct: Double,
    val risk: LeakageRiskLevel,
    val bars: List<LeakageBar>,
    val report: LeakageRadarReport
)

// ---------- 6. Seller <-> Buyer A-Z LTV Directory ----------

enum class BuyerStatusTag { VIP, REGULAR, DORMANT_30D, HIGH_DUE, NORMAL, WALKIN_POOL }

data class BuyerLtvRow(
    val buyerKey: String,
    val customerId: Long,
    val displayName: String,
    val areaNote: String,
    val visitCount: Int,
    val visitsLast30d: Int,
    val totalSpendPaise: Long,
    val cashPaise: Long,
    val upiPaise: Long,
    val udhaarBalancePaise: Long,
    val avgBasketPaise: Long,
    val lastVisitMs: Long,
    val daysSinceLastVisit: Int,
    val favoriteItems: List<String>,
    val status: BuyerStatusTag
)

// ---------- 7. 8-Filter Drill-Down Transaction Explorer ----------

data class TxExplorerFilter(
    val startMs: Long = 0L,
    val endMs: Long = Long.MAX_VALUE,
    val staffFilter: String? = null,
    val buyerKey: String? = null,
    val productId: Int? = null,
    val categoryCode: String? = null,
    val tierKey: String? = null,
    val paymentMode: String? = null,
    val statusMode: String? = null,   // COMPLETED, VOIDED, RETURNED
    val varianceMode: String? = null, // SHORT, DISCOUNT, OVERPAID, EXACT
    val searchQuery: String = ""
)

data class TxExplorerRow(
    val order: SellerOrderEntity,
    val staffName: String,
    val buyerDisplay: String,
    val buyerKey: String,
    val itemsSummary: String,
    val tierKeys: Set<String>,
    val hasReturn: Boolean,
    val netProfitPaise: Long
)

data class TxExplorerResult(
    val rows: List<TxExplorerRow>,
    val totalBills: Int,
    val totalSalesPaise: Long,
    val totalCogsPaise: Long,
    val totalProfitPaise: Long,
    val marginPct: Double
)

// ---------- 8. Pure-Math On-Device "AI" (ABC, DOW Forecast, Rate-Hike, Upsell) ----------

enum class AbcQuadrant(val badge: String, val titleEn: String, val actionHint: String) {
    STAR("⭐", "Star", "Protect stock & pin to POS"),
    TRAFFIC("🔥", "Traffic", "Watch mandi cost tightly"),
    PUSH_BATA("💎", "Push Item", "Add +1-2% Staff Bata"),
    WASTE_BLEEDER("🩸", "Bleeder", "Cut mandi buy 25-40%")
}

data class AbcItemRow(
    val productId: Int,
    val name: String,
    val nameEn: String,
    val unit: String,
    val soldQtyMilli: Long,
    val salesPaise: Long,
    val cogsPaise: Long,
    val wasteQtyMilli: Long,
    val wasteLossPaise: Long,
    val netProfitPaise: Long,
    val marginPct: Double,
    val wasteRatePct: Double,
    val quadrant: AbcQuadrant
)

data class DowForecastRow(
    val productId: Int,
    val name: String,
    val nameEn: String,
    val unit: String,
    val expectedDemandMilli: Long,
    val currentStockMilli: Long,
    val suggestedBuyMilli: Long,
    val weekdayLabel: String,
    val quadrant: AbcQuadrant
)

enum class MandiAlertSeverity { LOSS_ALERT, SPIKE_ALERT, THIN_MARGIN }

data class MandiRateAlertRow(
    val productId: Int,
    val name: String,
    val nameEn: String,
    val latestCostPaise: Long,
    val avg30dCostPaise: Long,
    val currentSellPaise: Long,
    val costJumpPct: Double,
    val marginPct: Double,
    val suggestedSellPaise: Long,
    val severity: MandiAlertSeverity
)

data class UpsellSuggestion(
    val productId: Int,
    val name: String,
    val unit: String,
    val pricePaise: Long,
    val confidencePct: Int,
    val lift: Double,
    val pairCount: Int
)

// ---------- 9. Gold-Standard 9-Block Z-Report Input ----------

data class ZReportInput(
    val shopName: String,
    val shopId: String,
    val shopArea: String,
    val shopMobile: String,
    val periodLabel: String,
    val generatedBy: String,
    val openingFloatPaise: Long,
    val countedCashPaise: Long?,
    val cashExpensesPaise: Long,
    val totalExpensesPaise: Long,
    val wasteLossPaise: Long,
    val orders: List<SellerOrderEntity>,
    val joinedLines: List<StaffOrderItemJoinedRow>,
    val auditLogs: List<AuditLogEntity>,
    val customers: List<CustomerUdhaarEntity>,
    val roster: List<Pair<String, String>>,
    val bataConfig: BataConfig,
    val catalogPriceByProduct: Map<Int, Long>,
    val nowMs: Long = System.currentTimeMillis()
)

object OfflineBiInsightsEngine {
    private val IST_TZ = TimeZone.getTimeZone("Asia/Kolkata")
    private val VALID_TIERS = setOf("A", "B", "C", "D")
    private val SHORT_REASONS = setOf("SHORT_FALSE_PAYMENT", "FAKE_UPI", "SHORT_CASH")
    private val DISC_REASONS = setOf("ROUND_OFF", "BARGAIN_DISCOUNT", "DISCOUNT_GIVEN")
    private val WEEKDAY_NAMES = arrayOf("", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

    fun extractTierKeySafe(snapshot: String): String {
        val idx = snapshot.indexOf("[T:")
        if (idx >= 0 && idx + 3 < snapshot.length) {
            val ch = snapshot[idx + 3].uppercaseChar().toString()
            if (ch in VALID_TIERS) return ch
        }
        return when {
            snapshot.contains("🟤") || snapshot.contains("Tier 4") -> "D"
            snapshot.contains("🟠") || snapshot.contains("Tier 3") -> "C"
            snapshot.contains("🟡") || snapshot.contains("Tier 2") -> "B"
            else -> "A"
        }
    }

    fun isVoided(o: SellerOrderEntity): Boolean =
        o.orderStatus == "VOIDED" || o.paymentStatus == "VOID"

    private fun fmtRsPlain(paise: Long): String {
        val neg = paise < 0L
        val absP = abs(paise)
        val rs = absP / 100L
        val p = absP % 100L
        return "${if (neg) "-" else ""}Rs.${String.format(Locale.US, "%d.%02d", rs, p)}"
    }

    // ---------- 1. Profit Waterfall ----------

    fun computeProfitWaterfall(
        orders: List<SellerOrderEntity>,
        joinedLines: List<StaffOrderItemJoinedRow>,
        expensesPaise: Long,
        wasteLossPaise: Long,
        staffBataPaise: Long = 0L
    ): ProfitWaterfallModel {
        val active = orders.filterNot(::isVoided)
        val voided = orders.filter(::isVoided)
        val voidedP = voided.sumOf { if (it.originalTotalPaise > 0L) it.originalTotalPaise else it.totalPaise }
        val returnP = joinedLines.filter { it.orderStatus != "VOIDED" && it.paymentStatus != "VOID" && it.returnedQtyMilli > 0L && it.qtyMilli > 0L }
            .sumOf { ((it.lineTotalPaise * it.returnedQtyMilli) + (it.qtyMilli / 2L)) / it.qtyMilli }
        val activeOriginal = active.sumOf { if (it.originalTotalPaise > 0L) it.originalTotalPaise else it.totalPaise }
        val grossBilled = activeOriginal + voidedP + returnP
        val netSales = active.sumOf { it.collectedPaise }
        val discAndRound = (activeOriginal - netSales).coerceAtLeast(0L)
        val cogs = active.sumOf { it.cogsPaise }
        val grossProfit = netSales - cogs
        val trueNet = grossProfit - expensesPaise - wasteLossPaise - staffBataPaise
        val gmPct = if (netSales > 0L) (grossProfit * 100.0) / netSales.toDouble() else 0.0
        val nmPct = if (netSales > 0L) (trueNet * 100.0) / netSales.toDouble() else 0.0

        val steps = buildList {
            add(ProfitWaterfallStep("NET_SALES", "Net Sales", "நிகர விற்பனை", netSales, isDeduction = false))
            add(ProfitWaterfallStep("COGS", "− Cost (COGS)", "− கொள்முதல்", cogs, isDeduction = true))
            add(ProfitWaterfallStep("EXPENSES", "− Expenses", "− செலவுகள்", expensesPaise, isDeduction = true))
            add(ProfitWaterfallStep("WASTE", "− Waste Loss", "− கழிவு நஷ்டம்", wasteLossPaise, isDeduction = true))
            if (discAndRound > 0L) add(ProfitWaterfallStep("DISC", "− Disc/Due", "− தள்ளுபடி/நிலுவை", discAndRound, isDeduction = true))
            if (staffBataPaise > 0L) add(ProfitWaterfallStep("BATA", "− Staff Bata", "− பணியாளர் Bata", staffBataPaise, isDeduction = true))
            add(ProfitWaterfallStep("NET_PROFIT", "True Net Profit", "உண்மை நிகர லாபம்", trueNet, isDeduction = false, isNetResult = true))
        }
        return ProfitWaterfallModel(
            grossBilledPaise = grossBilled,
            voidedPaise = voidedP,
            returnPaise = returnP,
            discountAndRoundOffPaise = discAndRound,
            netSalesPaise = netSales,
            cogsPaise = cogs,
            grossProfitPaise = grossProfit,
            expensesPaise = expensesPaise,
            wasteLossPaise = wasteLossPaise,
            staffBataPaise = staffBataPaise,
            trueNetProfitPaise = trueNet,
            grossMarginPct = gmPct,
            netMarginPct = nmPct,
            steps = steps
        )
    }

    // ---------- 2. Payment Mix Donut ----------

    fun computePaymentMix(orders: List<SellerOrderEntity>): PaymentMixModel {
        val active = orders.filterNot(::isVoided)
        val cashP = active.sumOf { it.cashPaise.coerceAtLeast(0L) }
        val upiP = active.sumOf { it.upiPaise.coerceAtLeast(0L) }
        val udhaarP = active.filter { it.paymentMode == "UDHAAR" || it.varianceReason == "UDHAAR_DUE" }
            .sumOf { (if (it.variancePaise > 0L) it.variancePaise else (it.totalPaise - it.collectedPaise)).coerceAtLeast(0L) }
        val shortP = active.filter { it.varianceReason in SHORT_REASONS }
            .sumOf { it.variancePaise.coerceAtLeast(0L) }
        val total = cashP + upiP + udhaarP + shortP
        fun pct(v: Long) = if (total > 0L) (v * 100.0) / total.toDouble() else 0.0
        val slices = listOf(
            PaymentMixSlice("CASH", "Cash", cashP, active.count { it.cashPaise > 0L }, pct(cashP)),
            PaymentMixSlice("UPI", "UPI", upiP, active.count { it.upiPaise > 0L }, pct(upiP)),
            PaymentMixSlice("UDHAAR", "Udhaar", udhaarP, active.count { it.paymentMode == "UDHAAR" || it.varianceReason == "UDHAAR_DUE" }, pct(udhaarP)),
            PaymentMixSlice("SHORT", "Short/Disputed", shortP, active.count { it.varianceReason in SHORT_REASONS && it.variancePaise > 0L }, pct(shortP))
        )
        return PaymentMixModel(total, pct(cashP + upiP), slices)
    }

    // ---------- 3. 4-Tier Quality Mix ----------

    fun computeTierMix(joinedLines: List<StaffOrderItemJoinedRow>): TierMixModel {
        val ok = joinedLines.filter { it.orderStatus != "VOIDED" && it.paymentStatus != "VOID" && it.qtyMilli > 0L }
        val revMap = LinkedHashMap<String, Long>().apply { listOf("A", "B", "C", "D").forEach { put(it, 0L) } }
        val qtyMap = LinkedHashMap<String, Long>().apply { listOf("A", "B", "C", "D").forEach { put(it, 0L) } }
        ok.forEach { ln ->
            val netQ = (ln.qtyMilli - ln.returnedQtyMilli).coerceAtLeast(0L)
            if (netQ <= 0L) return@forEach
            val tk = extractTierKeySafe(ln.itemName)
            val lineRev = ((ln.lineTotalPaise * netQ) + (ln.qtyMilli / 2L)) / ln.qtyMilli
            revMap[tk] = (revMap[tk] ?: 0L) + lineRev
            qtyMap[tk] = (qtyMap[tk] ?: 0L) + netQ
        }
        val totRev = revMap.values.sum()
        val totQty = qtyMap.values.sum()
        val labels = mapOf("A" to "🟢1 Fresh", "B" to "🟡2 Regular", "C" to "🟠3 Offer", "D" to "🟤4 Clear")
        val buckets = listOf("A", "B", "C", "D").map { k ->
            val r = revMap[k] ?: 0L
            val q = qtyMap[k] ?: 0L
            TierMixBucket(
                tierKey = k,
                label = labels[k] ?: k,
                revenuePaise = r,
                qtyMilli = q,
                revenueSharePct = if (totRev > 0L) (r * 100.0) / totRev.toDouble() else 0.0,
                qtySharePct = if (totQty > 0L) (q * 100.0) / totQty.toDouble() else 0.0
            )
        }
        return TierMixModel(totRev, totQty, buckets)
    }

    // ---------- 4. 7-Day / 30-Day IST Trend Sparkline ----------

    fun computeDailyTrend(
        orders: List<SellerOrderEntity>,
        expenses: List<SellerExpenseEntity>,
        waste: List<SellerWasteEntity>,
        days: Int = 7,
        nowMs: Long = System.currentTimeMillis()
    ): List<DailyTrendPoint> {
        val countDays = days.coerceIn(2, 60)
        val cal = Calendar.getInstance(IST_TZ).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val shortFmt = SimpleDateFormat("dd MMM", Locale.US).apply { timeZone = IST_TZ }
        val dayKeys = ArrayList<Pair<String, String>>(countDays)
        for (offset in (countDays - 1) downTo 0) {
            val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -offset) }
            dayKeys.add(AccountingMath.istDayKey(c.timeInMillis) to shortFmt.format(Date(c.timeInMillis)))
        }
        val activeOrders = orders.filterNot(::isVoided).groupBy { AccountingMath.istDayKey(it.createdAt) }
        val expByDay = expenses.groupBy { AccountingMath.istDayKey(it.createdAt) }
        val wstByDay = waste.groupBy { AccountingMath.istDayKey(it.createdAt) }

        val raw = dayKeys.map { (dk, lbl) ->
            val ords = activeOrders[dk].orEmpty()
            val sales = ords.sumOf { it.collectedPaise }
            val cogs = ords.sumOf { it.cogsPaise }
            val exp = expByDay[dk].orEmpty().sumOf { it.amountPaise }
            val wst = wstByDay[dk].orEmpty().sumOf { it.lossPaise }
            DailyTrendPoint(dk, lbl, ords.size, sales, sales - cogs - exp - wst)
        }
        val activePoints = raw.filter { it.orderCount > 0 }
        val maxSales = activePoints.maxOfOrNull { it.salesPaise } ?: 0L
        val minSales = activePoints.minOfOrNull { it.salesPaise } ?: 0L
        return raw.map { pt ->
            pt.copy(
                isPeakSales = maxSales > 0L && pt.orderCount > 0 && pt.salesPaise == maxSales,
                isLowSales = activePoints.size >= 2 && pt.orderCount > 0 && pt.salesPaise == minSales && minSales < maxSales
            )
        }
    }

    // ---------- 5. Leakage 180° Gauge ----------

    fun computeLeakageGauge(
        orders: List<SellerOrderEntity>,
        joinedLines: List<StaffOrderItemJoinedRow>,
        auditLogs: List<AuditLogEntity>,
        catalogPriceByProduct: Map<Int, Long>,
        fallbackOwner: String = "Owner"
    ): LeakageGaugeModel {
        val rep = StaffBataAndRadarEngine.computeLeakageRadar(orders, joinedLines, auditLogs, catalogPriceByProduct, fallbackOwner)
        val leakP = rep.totalVoidPaise + rep.totalReturnPaise + rep.totalShortPayPaise + rep.totalDiscountErosionPaise
        val completedP = orders.filterNot(::isVoided).sumOf { it.totalPaise.coerceAtLeast(0L) }
        val grossBase = (completedP + rep.totalVoidPaise).coerceAtLeast(1L)
        val pct = (leakP * 100.0) / grossBase.toDouble()
        val pinFails = rep.staffRows.sumOf { it.pinFailCount }
        val risk = when {
            pct >= 5.0 || rep.totalShortPayPaise > 0L || pinFails >= 3 -> LeakageRiskLevel.HIGH
            pct >= 2.0 || rep.totalVoidPaise > 0L -> LeakageRiskLevel.MEDIUM
            else -> LeakageRiskLevel.LOW
        }
        val bars = listOf(
            LeakageBar("VOID", "Voids", rep.staffRows.sumOf { it.voidCount }, rep.totalVoidPaise),
            LeakageBar("RETURN", "Returns", rep.staffRows.sumOf { it.returnCount }, rep.totalReturnPaise),
            LeakageBar("SHORT", "Short-Pay", rep.staffRows.sumOf { it.shortPayCount }, rep.totalShortPayPaise),
            LeakageBar("DISC", "Discounts", orders.count { !isVoided(it) && it.varianceReason in DISC_REASONS && it.variancePaise > 0L }, rep.totalDiscountErosionPaise),
            LeakageBar("PIN", "PIN Fails", pinFails, 0L)
        )
        return LeakageGaugeModel(leakP, grossBase, pct, risk, bars, rep)
    }

    // ---------- 6. Seller <-> Buyer A-Z LTV Directory ----------

    fun canonicalBuyerKey(order: SellerOrderEntity, custMap: Map<Long, CustomerUdhaarEntity>): Pair<String, String> {
        if (order.customerId > 0L) {
            val nm = custMap[order.customerId]?.alias?.ifBlank { order.buyerAlias } ?: order.buyerAlias.ifBlank { "Customer #${order.customerId}" }
            return "CUST:${order.customerId}" to nm
        }
        val raw = order.buyerAlias.trim()
        if (raw.isBlank() || raw.equals("WALKIN", true) || raw.equals("B636", true)) {
            return "WALKIN" to "Walk-In Pool"
        }
        return "ALIAS:${raw.lowercase(Locale.US)}" to raw
    }

    fun computeBuyerLtvDirectory(
        orders: List<SellerOrderEntity>,
        joinedLines: List<StaffOrderItemJoinedRow>,
        customers: List<CustomerUdhaarEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): List<BuyerLtvRow> {
        val custMap = customers.associateBy { it.customerId }
        val linesByOrder = joinedLines.filter { it.orderStatus != "VOIDED" && it.paymentStatus != "VOID" }.groupBy { it.orderId }
        val active = orders.filterNot(::isVoided)
        val cutoff30d = nowMs - 30L * 86_400_000L

        data class Acc(
            val key: String,
            val customerId: Long,
            val displayName: String,
            val area: String,
            val ords: MutableList<SellerOrderEntity> = ArrayList()
        )
        val buckets = LinkedHashMap<String, Acc>()
        active.forEach { o ->
            val (bk, nm) = canonicalBuyerKey(o, custMap)
            val area = if (o.customerId > 0L) custMap[o.customerId]?.areaNote.orEmpty() else ""
            buckets.getOrPut(bk) { Acc(bk, o.customerId, nm, area) }.ords.add(o)
        }
        // Include Udhaar customers with balance > 0 even if they had 0 orders in the current slice
        customers.filter { !it.isArchived && it.balancePaise > 0L }.forEach { c ->
            val bk = "CUST:${c.customerId}"
            if (bk !in buckets) buckets[bk] = Acc(bk, c.customerId, c.alias, c.areaNote)
        }

        val namedSpends = buckets.values.filter { it.key != "WALKIN" && it.ords.isNotEmpty() }
            .map { a -> a.ords.sumOf { it.totalPaise } }.sortedDescending()
        val vipCutoff = if (namedSpends.size >= 4) namedSpends[(namedSpends.size * 0.15).toInt().coerceAtMost(namedSpends.lastIndex)] else Long.MAX_VALUE

        return buckets.values.map { a ->
            val visits = a.ords.size
            val visits30 = a.ords.count { it.createdAt >= cutoff30d }
            val spend = a.ords.sumOf { it.totalPaise }
            val cash = a.ords.sumOf { it.cashPaise }
            val upi = a.ords.sumOf { it.upiPaise }
            val udhBal = if (a.customerId > 0L) custMap[a.customerId]?.balancePaise ?: 0L
            else a.ords.filter { it.paymentMode == "UDHAAR" || it.varianceReason == "UDHAAR_DUE" }.sumOf { it.variancePaise.coerceAtLeast(0L) }
            val avgBasket = if (visits > 0) spend / visits else 0L
            val lastVisit = a.ords.maxOfOrNull { it.createdAt } ?: custMap[a.customerId]?.updatedAt ?: 0L
            val daysAgo = if (lastVisit > 0L && nowMs >= lastVisit) ((nowMs - lastVisit) / 86_400_000L).toInt() else 0
            val favs = a.ords.flatMap { linesByOrder[it.orderId].orEmpty() }
                .groupBy { it.nameEn.ifBlank { it.itemName } }
                .entries.sortedByDescending { e -> e.value.sumOf { it.lineTotalPaise } }
                .take(3).map { it.key }
            val status = when {
                a.key == "WALKIN" -> BuyerStatusTag.WALKIN_POOL
                udhBal > 0L && avgBasket > 0L && udhBal > avgBasket * 2L -> BuyerStatusTag.HIGH_DUE
                visits >= 3 && visits30 == 0 && daysAgo >= 30 -> BuyerStatusTag.DORMANT_30D
                spend >= vipCutoff && visits >= 2 -> BuyerStatusTag.VIP
                visits30 >= 3 -> BuyerStatusTag.REGULAR
                else -> BuyerStatusTag.NORMAL
            }
            BuyerLtvRow(
                buyerKey = a.key,
                customerId = a.customerId,
                displayName = a.displayName,
                areaNote = a.area,
                visitCount = visits,
                visitsLast30d = visits30,
                totalSpendPaise = spend,
                cashPaise = cash,
                upiPaise = upi,
                udhaarBalancePaise = udhBal,
                avgBasketPaise = avgBasket,
                lastVisitMs = lastVisit,
                daysSinceLastVisit = daysAgo,
                favoriteItems = favs,
                status = status
            )
        }.sortedWith(compareBy<BuyerLtvRow> { it.buyerKey == "WALKIN" }.thenByDescending { it.totalSpendPaise })
    }

    // ---------- 7. 8-Filter Drill-Down Transaction Explorer ----------

    fun runTransactionExplorer(
        orders: List<SellerOrderEntity>,
        joinedLines: List<StaffOrderItemJoinedRow>,
        customers: List<CustomerUdhaarEntity>,
        filter: TxExplorerFilter,
        fallbackOwner: String = "Owner"
    ): TxExplorerResult {
        val custMap = customers.associateBy { it.customerId }
        val linesByOrder = joinedLines.groupBy { it.orderId }
        val q = filter.searchQuery.trim().lowercase(Locale.US)

        val rows = orders.mapNotNull { o ->
            if (o.createdAt < filter.startMs || o.createdAt > filter.endMs) return@mapNotNull null
            val staff = StaffBataAndRadarEngine.extractStaffName(o.utrNote, fallbackOwner)
            if (!filter.staffFilter.isNullOrBlank() && filter.staffFilter != "ALL" &&
                StaffBataAndRadarEngine.normalizeCompareKey(staff) != StaffBataAndRadarEngine.normalizeCompareKey(filter.staffFilter)
            ) return@mapNotNull null

            val (bKey, bDisp) = canonicalBuyerKey(o, custMap)
            if (!filter.buyerKey.isNullOrBlank() && filter.buyerKey != "ALL" && bKey != filter.buyerKey) return@mapNotNull null

            if (!filter.paymentMode.isNullOrBlank() && filter.paymentMode != "ALL" &&
                !o.paymentMode.equals(filter.paymentMode, true)
            ) return@mapNotNull null

            val oLines = linesByOrder[o.orderId].orEmpty()
            val hasRet = oLines.any { it.returnedQtyMilli > 0L }
            val voidFlag = isVoided(o)
            if (!filter.statusMode.isNullOrBlank() && filter.statusMode != "ALL") {
                val ok = when (filter.statusMode) {
                    "VOIDED" -> voidFlag
                    "RETURNED" -> !voidFlag && hasRet
                    else -> !voidFlag
                }
                if (!ok) return@mapNotNull null
            }

            if (!filter.varianceMode.isNullOrBlank() && filter.varianceMode != "ALL") {
                val ok = when (filter.varianceMode) {
                    "SHORT" -> o.varianceReason in SHORT_REASONS && o.variancePaise > 0L
                    "DISCOUNT" -> o.varianceReason in DISC_REASONS && o.variancePaise > 0L
                    "OVERPAID" -> o.varianceReason == "OVERPAID" || o.variancePaise < 0L
                    else -> o.variancePaise == 0L
                }
                if (!ok) return@mapNotNull null
            }

            if (filter.productId != null && filter.productId > 0 && oLines.none { it.productId == filter.productId }) return@mapNotNull null
            if (!filter.categoryCode.isNullOrBlank() && filter.categoryCode != "ALL" &&
                oLines.none { it.categoryCode.equals(filter.categoryCode, true) }
            ) return@mapNotNull null

            val tiers = oLines.map { extractTierKeySafe(it.itemName) }.toSet().ifEmpty { setOf("A") }
            if (!filter.tierKey.isNullOrBlank() && filter.tierKey != "ALL" && filter.tierKey !in tiers) return@mapNotNull null

            val summary = oLines.take(4).joinToString(", ") { ln ->
                val netQ = (ln.qtyMilli - ln.returnedQtyMilli).coerceAtLeast(0L)
                val qLbl = if (ln.unit == "kg") "${String.format(Locale.US, "%.2f", netQ / 1000.0)}kg" else "${netQ / 1000L}${ln.unit}"
                "${ln.nameEn.ifBlank { ln.itemName }} $qLbl"
            }.let { s -> if (oLines.size > 4) "$s +${oLines.size - 4}" else s }

            if (q.isNotEmpty()) {
                val hay = "${o.receiptCode} $staff $bDisp $summary ${o.paymentMode} ${o.utrLast4} ${o.utrNote}".lowercase(Locale.US)
                if (!hay.contains(q)) return@mapNotNull null
            }
            val profit = if (voidFlag) 0L else (o.collectedPaise - o.cogsPaise)
            TxExplorerRow(o, staff, bDisp, bKey, summary, tiers, hasRet, profit)
        }.sortedByDescending { it.order.createdAt }

        val nonVoid = rows.filterNot { isVoided(it.order) }
        val totSales = nonVoid.sumOf { it.order.collectedPaise }
        val totCogs = nonVoid.sumOf { it.order.cogsPaise }
        val totProfit = totSales - totCogs
        val mPct = if (totSales > 0L) (totProfit * 100.0) / totSales.toDouble() else 0.0
        return TxExplorerResult(rows, rows.size, totSales, totCogs, totProfit, mPct)
    }

    // ---------- 8A. ABC 4-Quadrant Item Margin Matrix ----------

    fun computeAbcMatrix(
        joinedLines30d: List<StaffOrderItemJoinedRow>,
        waste30d: List<SellerWasteEntity>,
        catalog: List<CatalogDisplayItem>
    ): List<AbcItemRow> {
        val catMap = catalog.associateBy { it.productId }
        val okLines = joinedLines30d.filter { it.orderStatus != "VOIDED" && it.paymentStatus != "VOID" && it.productId > 0 }
        val linesByProd = okLines.groupBy { it.productId }
        val wasteByProd = waste30d.filter { it.productId > 0 }.groupBy { it.productId }
        val allPids = (linesByProd.keys + wasteByProd.keys).distinct()
        if (allPids.isEmpty()) return emptyList()

        data class Raw(
            val pid: Int, val name: String, val nameEn: String, val unit: String,
            val soldQ: Long, val salesP: Long, val cogsP: Long,
            val wasteQ: Long, val wasteLossP: Long, val netProfitP: Long,
            val marginPct: Double, val wasteRatePct: Double
        )
        val raws = allPids.map { pid ->
            val ls = linesByProd[pid].orEmpty()
            val ws = wasteByProd[pid].orEmpty()
            val prod = catMap[pid]
            val name = prod?.nameTa?.ifBlank { prod.nameEn } ?: ls.firstOrNull()?.itemName ?: "#$pid"
            val nameEn = prod?.nameEn ?: ls.firstOrNull()?.nameEn ?: name
            val unit = prod?.unit ?: ls.firstOrNull()?.unit ?: "kg"
            val soldQ = ls.sumOf { (it.qtyMilli - it.returnedQtyMilli).coerceAtLeast(0L) }
            val salesP = ls.sumOf { r ->
                val nq = (r.qtyMilli - r.returnedQtyMilli).coerceAtLeast(0L)
                if (r.qtyMilli > 0L) ((r.lineTotalPaise * nq) + (r.qtyMilli / 2L)) / r.qtyMilli else 0L
            }
            val cogsP = ls.sumOf { r ->
                val nq = (r.qtyMilli - r.returnedQtyMilli).coerceAtLeast(0L)
                SellerOperationsEngine.computeLinePaise(nq, r.unitCogsPaise)
            }
            val wasteQ = ws.sumOf { it.wastedQtyMilli.coerceAtLeast(0L) }
            val wasteLossP = ws.sumOf { it.lossPaise.coerceAtLeast(0L) }
            val netProfitP = salesP - cogsP - wasteLossP
            val marginPct = if (salesP > 0L) (netProfitP * 100.0) / salesP.toDouble() else -100.0
            val denomQ = soldQ + wasteQ
            val wasteRatePct = if (denomQ > 0L) (wasteQ * 100.0) / denomQ.toDouble() else 0.0
            Raw(pid, name, nameEn, unit, soldQ, salesP, cogsP, wasteQ, wasteLossP, netProfitP, marginPct, wasteRatePct)
        }

        val soldSalesSorted = raws.filter { it.salesP > 0L }.map { it.salesP }.sorted()
        val soldMarginSorted = raws.filter { it.salesP > 0L }.map { it.marginPct }.sorted()
        val medSales = if (soldSalesSorted.isNotEmpty()) soldSalesSorted[soldSalesSorted.size / 2] else 0L
        val medMargin = if (soldMarginSorted.isNotEmpty()) soldMarginSorted[soldMarginSorted.size / 2] else 15.0

        return raws.map { r ->
            val q = when {
                r.wasteRatePct >= 10.0 || r.netProfitP <= 0L -> AbcQuadrant.WASTE_BLEEDER
                r.salesP >= medSales && r.marginPct >= medMargin -> AbcQuadrant.STAR
                r.salesP >= medSales -> AbcQuadrant.TRAFFIC
                else -> AbcQuadrant.PUSH_BATA
            }
            AbcItemRow(r.pid, r.name, r.nameEn, r.unit, r.soldQ, r.salesP, r.cogsP, r.wasteQ, r.wasteLossP, r.netProfitP, r.marginPct, r.wasteRatePct, q)
        }.sortedByDescending { it.salesPaise }
    }

    // ---------- 8B. Day-of-Week Weighted Mandi Reorder Forecast ----------

    fun computeDowReorderForecast(
        joinedLines30d: List<StaffOrderItemJoinedRow>,
        catalog: List<CatalogDisplayItem>,
        abcRows: List<AbcItemRow>,
        nowMs: Long = System.currentTimeMillis(),
        maxItems: Int = 20
    ): List<DowForecastRow> {
        val tomorrowCal = Calendar.getInstance(IST_TZ).apply { timeInMillis = nowMs; add(Calendar.DAY_OF_MONTH, 1) }
        val targetDow = tomorrowCal.get(Calendar.DAY_OF_WEEK)
        val dowLabel = WEEKDAY_NAMES.getOrElse(targetDow) { "Next" }
        val abcMap = abcRows.associateBy { it.productId }
        val okLines = joinedLines30d.filter { it.orderStatus != "VOIDED" && it.paymentStatus != "VOID" && it.productId > 0 }
        val cal = Calendar.getInstance(IST_TZ)
        val cutoff7d = nowMs - 7L * 86_400_000L
        val weights = doubleArrayOf(0.40, 0.30, 0.20, 0.10)

        return catalog.filter { it.isEnabledInShop }.mapNotNull { item ->
            val pLines = okLines.filter { it.productId == item.productId }
            if (pLines.isEmpty() && item.stockStatus != 0 && item.stockStatus != 2) return@mapNotNull null

            val sameDowByDate = LinkedHashMap<String, Long>()
            pLines.forEach { ln ->
                cal.timeInMillis = ln.createdAt
                if (cal.get(Calendar.DAY_OF_WEEK) == targetDow) {
                    val dk = AccountingMath.istDayKey(ln.createdAt)
                    val nq = (ln.qtyMilli - ln.returnedQtyMilli).coerceAtLeast(0L)
                    sameDowByDate[dk] = (sameDowByDate[dk] ?: 0L) + nq
                }
            }
            val recentSameDow = sameDowByDate.entries.sortedByDescending { it.key }.take(4).map { it.value }
            val expectedMilli = if (recentSameDow.size >= 2) {
                var wSum = 0.0; var qSum = 0.0
                recentSameDow.forEachIndexed { idx, q -> wSum += weights[idx]; qSum += weights[idx] * q.toDouble() }
                (qSum / wSum).roundToLong()
            } else {
                val sold7d = pLines.filter { it.createdAt >= cutoff7d }.sumOf { (it.qtyMilli - it.returnedQtyMilli).coerceAtLeast(0L) }
                if (sold7d > 0L) (sold7d / 7L).coerceAtLeast(if (item.unit == "kg") 1_000L else 2_000L)
                else if (item.stockStatus == 0 || item.stockStatus == 2) (if (item.unit == "kg") 5_000L else 10_000L)
                else 0L
            }
            if (expectedMilli <= 0L) return@mapNotNull null

            val quad = abcMap[item.productId]?.quadrant ?: AbcQuadrant.TRAFFIC
            val bufMult = when (quad) {
                AbcQuadrant.STAR -> 1.15
                AbcQuadrant.TRAFFIC -> 1.10
                AbcQuadrant.PUSH_BATA -> 1.00
                AbcQuadrant.WASTE_BLEEDER -> 0.85
            }
            val targetNeed = (expectedMilli.toDouble() * bufMult).roundToLong()
            val rawBuy = (targetNeed - item.stockQtyMilli.coerceAtLeast(0L)).coerceAtLeast(0L)
            if (rawBuy <= 0L) return@mapNotNull null
            val step = if (item.unit == "kg") 500L else 1_000L
            val roundedBuy = ((rawBuy + step - 1L) / step) * step
            DowForecastRow(item.productId, item.nameTa.ifBlank { item.nameEn }, item.nameEn, item.unit, expectedMilli, item.stockQtyMilli, roundedBuy, dowLabel, quad)
        }.sortedByDescending { it.suggestedBuyMilli }.take(maxItems)
    }

    // ---------- 8C. 30-Day Mandi Rate-Hike Alert ----------

    fun computeMandiRateAlerts(
        inwardLedger30d: List<SellerStockLedgerEntity>,
        catalog: List<CatalogDisplayItem>,
        minTargetMarginPct: Double = 10.0
    ): List<MandiRateAlertRow> {
        val catMap = catalog.associateBy { it.productId }
        val byProd = inwardLedger30d.filter { it.entryType == "INWARD" && it.unitCostPaise > 0L }.groupBy { it.productId }
        return byProd.mapNotNull { (pid, list) ->
            val prod = catMap[pid] ?: return@mapNotNull null
            if (!prod.isEnabledInShop || prod.pricePaise <= 0L) return@mapNotNull null
            val sorted = list.sortedByDescending { it.createdAt }
            val latestCost = sorted.first().unitCostPaise
            val avgCost = (sorted.sumOf { it.unitCostPaise } / sorted.size.toLong()).coerceAtLeast(1L)
            val jumpPct = ((latestCost - avgCost) * 100.0) / avgCost.toDouble()
            val marginPct = ((prod.pricePaise - latestCost) * 100.0) / prod.pricePaise.toDouble()
            val sev = when {
                latestCost >= prod.pricePaise -> MandiAlertSeverity.LOSS_ALERT
                jumpPct >= 15.0 -> MandiAlertSeverity.SPIKE_ALERT
                marginPct < minTargetMarginPct -> MandiAlertSeverity.THIN_MARGIN
                else -> return@mapNotNull null
            }
            val suggestedSell = (((latestCost * 120L) / 100L + 99L) / 100L) * 100L
            MandiRateAlertRow(pid, prod.nameTa.ifBlank { prod.nameEn }, prod.nameEn, latestCost, avgCost, prod.pricePaise, jumpPct, marginPct, suggestedSell, sev)
        }.sortedWith(compareBy<MandiRateAlertRow> { it.severity.ordinal }.thenByDescending { it.costJumpPct })
    }

    // ---------- 8D. Co-Occurrence Market-Basket Upsell Engine ----------

    fun computeUpsellSuggestions(
        cartProductIds: Set<Int>,
        pairs: List<CoOccurrencePairRow>,
        productOrderCounts: Map<Int, Int>,
        totalSampledOrders: Int,
        catalog: List<CatalogDisplayItem>,
        minPairCount: Int = 5,
        minConfidence: Double = 0.35,
        minLift: Double = 1.2,
        maxResults: Int = 3
    ): List<UpsellSuggestion> {
        if (cartProductIds.isEmpty() || totalSampledOrders <= 0) return emptyList()
        val catMap = catalog.associateBy { it.productId }
        val bestByCandidate = HashMap<Int, UpsellSuggestion>()
        pairs.filter { it.pairCount >= minPairCount }.forEach { pr ->
            val anchor: Int
            val cand: Int
            when {
                pr.itemA in cartProductIds && pr.itemB !in cartProductIds -> { anchor = pr.itemA; cand = pr.itemB }
                pr.itemB in cartProductIds && pr.itemA !in cartProductIds -> { anchor = pr.itemB; cand = pr.itemA }
                else -> return@forEach
            }
            val prod = catMap[cand] ?: return@forEach
            if (!prod.isEnabledInShop || prod.stockStatus == 0 || prod.pricePaise <= 0L) return@forEach
            val cA = productOrderCounts[anchor] ?: return@forEach
            val cB = productOrderCounts[cand] ?: return@forEach
            if (cA <= 0 || cB <= 0) return@forEach
            val conf = pr.pairCount.toDouble() / cA.toDouble()
            val lift = (pr.pairCount.toDouble() * totalSampledOrders.toDouble()) / (cA.toDouble() * cB.toDouble())
            if (conf >= minConfidence && lift >= minLift) {
                val sug = UpsellSuggestion(cand, prod.nameTa.ifBlank { prod.nameEn }, prod.unit, prod.pricePaise, (conf * 100.0).roundToLong().toInt(), lift, pr.pairCount)
                val prev = bestByCandidate[cand]
                if (prev == null || sug.confidencePct > prev.confidencePct) bestByCandidate[cand] = sug
            }
        }
        return bestByCandidate.values.sortedByDescending { it.confidencePct }.take(maxResults)
    }

    // ---------- 9. Gold-Standard 9-Block Z-Report & Master Transaction CSV ----------

    fun build9BlockZReportText(input: ZReportInput, widthCols: Int = 48): String {
        val cols = widthCols.coerceIn(32, 72)
        val sep = "-".repeat(cols)
        val dSep = "=".repeat(cols)
        fun kv(label: String, value: String): String {
            val v = value.take(cols - 2)
            val maxL = (cols - v.length - 1).coerceAtLeast(1)
            val l = label.take(maxL)
            val gap = (cols - l.length - v.length).coerceAtLeast(1)
            return "$l${" ".repeat(gap)}$v"
        }

        val ownerName = input.roster.firstOrNull()?.first ?: "Owner"
        val itemBata = StaffBataAndRadarEngine.computeStaffItemBataRows(input.joinedLines, input.bataConfig, ownerName)
        val staffSums = StaffBataAndRadarEngine.computeStaffSummaries(input.orders, itemBata, input.roster, input.bataConfig)
        val totalBataP = staffSums.sumOf { it.bataPayablePaise }
        val wf = computeProfitWaterfall(input.orders, input.joinedLines, input.totalExpensesPaise, input.wasteLossPaise, totalBataP)
        val pm = computePaymentMix(input.orders)
        val tm = computeTierMix(input.joinedLines)
        val lg = computeLeakageGauge(input.orders, input.joinedLines, input.auditLogs, input.catalogPriceByProduct, ownerName)
        val buyers = computeBuyerLtvDirectory(input.orders, input.joinedLines, input.customers, input.nowMs)

        val active = input.orders.filterNot(::isVoided)
        val voided = input.orders.filter(::isVoided)
        val billRange = if (input.orders.isNotEmpty()) "${input.orders.minByOrNull { it.createdAt }?.receiptCode}..${input.orders.maxByOrNull { it.createdAt }?.receiptCode}" else "NONE"
        val cashSales = active.sumOf { it.cashPaise }
        val expectedCash = (input.openingFloatPaise + cashSales - input.cashExpensesPaise).coerceAtLeast(0L)
        val cashVar = input.countedCashPaise?.let { it - expectedCash }
        val upiBills = active.count { it.upiPaise > 0L }
        val upiUtrCount = active.count { it.upiPaise > 0L && it.utrLast4.isNotBlank() }
        val udhaarSlice = pm.slices.first { it.key == "UDHAAR" }
        val shortSlice = pm.slices.first { it.key == "SHORT" }
        val roundOffNet = active.sumOf { it.roundOffPaise }
        val fmtDt = SimpleDateFormat("dd MMM yyyy hh:mm a", Locale.US).apply { timeZone = IST_TZ }
        val hash = OfflineSmsAndPrintMath.computeTamperHash4("${input.shopId}|${input.periodLabel}|${active.size}|${wf.netSalesPaise}|${wf.trueNetProfitPaise}")

        val topItems = input.joinedLines.filter { it.orderStatus != "VOIDED" && it.paymentStatus != "VOID" && it.qtyMilli > 0L }
            .groupBy { it.productId to it.nameEn.ifBlank { it.itemName } }
            .map { (k, list) ->
                val rev = list.sumOf { r -> val nq = (r.qtyMilli - r.returnedQtyMilli).coerceAtLeast(0L); ((r.lineTotalPaise * nq) + (r.qtyMilli / 2L)) / r.qtyMilli }
                val cogs = list.sumOf { r -> val nq = (r.qtyMilli - r.returnedQtyMilli).coerceAtLeast(0L); SellerOperationsEngine.computeLinePaise(nq, r.unitCogsPaise) }
                Triple(k.second, rev, rev - cogs)
            }.sortedByDescending { it.second }.take(5)

        return buildString {
            // BLOCK 1: Header & Integrity
            appendLine(dSep)
            appendLine(input.shopName.ifBlank { "636mecheri" }.uppercase(Locale.US).take(cols))
            appendLine("DAILY Z-REPORT / SHIFT HANDOVER".take(cols))
            appendLine(kv("Shop ID: ${input.shopId}", input.shopArea.take(14)))
            if (input.shopMobile.isNotBlank()) appendLine("Mobile: ${input.shopMobile}")
            appendLine(kv("Period: ${input.periodLabel}", fmtDt.format(Date(input.nowMs))))
            appendLine(kv("By: ${input.generatedBy}", "Bills: $billRange"))
            appendLine(kv("Integrity Hash", "$hash (0% Net)"))
            appendLine(sep)

            // BLOCK 2: Sales & Revenue Bridge
            appendLine("2. SALES & REVENUE BRIDGE")
            appendLine(kv("Completed Bills", "${active.size}"))
            appendLine(kv("Gross Billed", fmtRsPlain(wf.grossBilledPaise)))
            appendLine(kv("- Voids (${voided.size})", fmtRsPlain(-wf.voidedPaise)))
            appendLine(kv("- Returns", fmtRsPlain(-wf.returnPaise)))
            appendLine(kv("- Disc / Unpaid", fmtRsPlain(-wf.discountAndRoundOffPaise)))
            if (roundOffNet != 0L) appendLine(kv("+/- Round-Off", fmtRsPlain(roundOffNet)))
            appendLine(kv("NET COLLECTED SALES", fmtRsPlain(wf.netSalesPaise)))
            appendLine(sep)

            // BLOCK 3: Physical Cash Drawer Tally
            appendLine("3. CASH DRAWER TALLY")
            appendLine(kv("Opening Float", fmtRsPlain(input.openingFloatPaise)))
            appendLine(kv("+ Cash Sales", fmtRsPlain(cashSales)))
            appendLine(kv("- Cash Expenses", fmtRsPlain(-input.cashExpensesPaise)))
            appendLine(kv("EXPECTED CASH", fmtRsPlain(expectedCash)))
            if (input.countedCashPaise != null && cashVar != null) {
                appendLine(kv("COUNTED CASH", fmtRsPlain(input.countedCashPaise)))
                val vLbl = when { cashVar == 0L -> "EXACT"; cashVar > 0L -> "OVER"; else -> "SHORT" }
                appendLine(kv("CASH VARIANCE ($vLbl)", fmtRsPlain(cashVar)))
            }
            appendLine(sep)

            // BLOCK 4: Digital & Credit Settlement
            appendLine("4. DIGITAL & CREDIT SETTLEMENT")
            appendLine(kv("UPI ($upiBills bills, $upiUtrCount UTR)", fmtRsPlain(active.sumOf { it.upiPaise })))
            appendLine(kv("Udhaar Issued (${udhaarSlice.billCount})", fmtRsPlain(udhaarSlice.amountPaise)))
            appendLine(kv("Short/Disputed (${shortSlice.billCount})", fmtRsPlain(shortSlice.amountPaise)))
            appendLine(kv("Liquid Ratio (Cash+UPI)", "${String.format(Locale.US, "%.1f", pm.liquidPct)}%"))
            appendLine(sep)

            // BLOCK 5: True Profit & Margin P&L
            appendLine("5. TRUE PROFIT & MARGIN P&L")
            appendLine(kv("Net Sales", fmtRsPlain(wf.netSalesPaise)))
            appendLine(kv("- Net COGS", fmtRsPlain(-wf.cogsPaise)))
            appendLine(kv("GROSS PROFIT (${String.format(Locale.US, "%.1f", wf.grossMarginPct)}%)", fmtRsPlain(wf.grossProfitPaise)))
            appendLine(kv("- Total Expenses", fmtRsPlain(-wf.expensesPaise)))
            appendLine(kv("- Waste Loss", fmtRsPlain(-wf.wasteLossPaise)))
            if (totalBataP > 0L) appendLine(kv("- Staff Bata", fmtRsPlain(-totalBataP)))
            appendLine(kv("TRUE NET PROFIT (${String.format(Locale.US, "%.1f", wf.netMarginPct)}%)", fmtRsPlain(wf.trueNetProfitPaise)))
            appendLine(sep)

            // BLOCK 6: Staff Handover & Collection Bata
            appendLine("6. STAFF HANDOVER & BATA")
            if (staffSums.isEmpty()) appendLine("(No staff bills)")
            else staffSums.forEach { s ->
                appendLine(kv("${s.staffName.take(12)} (${s.completedBills}b/${s.voidCount}v)", "Net ${fmtRsPlain(s.netExclTaxPaise)}"))
                appendLine(kv("  C:${fmtRsPlain(s.cashPaise)} U:${fmtRsPlain(s.upiPaise)}", "Bata ${fmtRsPlain(s.bataPayablePaise)}"))
            }
            appendLine(kv("TOTAL PAYABLE BATA", fmtRsPlain(totalBataP)))
            appendLine(sep)

            // BLOCK 7: Leakage & Exception Watch
            appendLine("7. LEAKAGE & SECURITY WATCH")
            appendLine(kv("Leakage Rate (${lg.risk.name})", "${String.format(Locale.US, "%.1f", lg.leakagePct)}%"))
            lg.bars.forEach { b ->
                val v = if (b.key == "PIN") "${b.count} tries" else "${b.count} | ${fmtRsPlain(b.amountPaise)}"
                appendLine(kv("  ${b.label}", v))
            }
            appendLine(sep)

            // BLOCK 8: Top Items, Tiers & Buyer Pulse
            appendLine("8. TOP ITEMS, TIERS & BUYERS")
            topItems.forEachIndexed { i, (nm, rev, prof) ->
                appendLine(kv("${i + 1}. ${nm.take(16)}", "${fmtRsPlain(rev)} (+${fmtRsPlain(prof)})"))
            }
            val tierStr = tm.buckets.joinToString(" ") { "${it.tierKey}:${String.format(Locale.US, "%.0f", it.revenueSharePct)}%" }
            appendLine(kv("4-Tier Share", tierStr))
            val namedBuyers = buyers.filter { it.buyerKey != "WALKIN" }
            appendLine(kv("Named Buyers / Dormant", "${namedBuyers.size} / ${namedBuyers.count { it.status == BuyerStatusTag.DORMANT_30D }}"))
            namedBuyers.take(3).forEach { b ->
                appendLine(kv("  ${b.displayName.take(16)} (${b.visitCount}v)", fmtRsPlain(b.totalSpendPaise)))
            }
            appendLine(sep)

            // BLOCK 9: Dual Sign-Off Footer
            appendLine("9. HANDOVER SIGN-OFF")
            appendLine("Outgoing Staff: ________________")
            appendLine("Owner / In-Chg: ________________")
            appendLine("100% Offline • 0% Net • 636mecheri $hash")
            appendLine(dSep)
        }
    }

    fun build9BlockZReportHtmlRows(input: ZReportInput): List<Pair<String, String>> {
        val ownerName = input.roster.firstOrNull()?.first ?: "Owner"
        val itemBata = StaffBataAndRadarEngine.computeStaffItemBataRows(input.joinedLines, input.bataConfig, ownerName)
        val staffSums = StaffBataAndRadarEngine.computeStaffSummaries(input.orders, itemBata, input.roster, input.bataConfig)
        val totalBataP = staffSums.sumOf { it.bataPayablePaise }
        val wf = computeProfitWaterfall(input.orders, input.joinedLines, input.totalExpensesPaise, input.wasteLossPaise, totalBataP)
        val pm = computePaymentMix(input.orders)
        val lg = computeLeakageGauge(input.orders, input.joinedLines, input.auditLogs, input.catalogPriceByProduct, ownerName)
        val active = input.orders.filterNot(::isVoided)
        val cashSales = active.sumOf { it.cashPaise }
        val expectedCash = (input.openingFloatPaise + cashSales - input.cashExpensesPaise).coerceAtLeast(0L)
        return buildList {
            add("Period / Generated By" to "${input.periodLabel} • ${input.generatedBy}")
            add("Completed / Voided Bills" to "${active.size} / ${input.orders.size - active.size}")
            add("Gross Billed Sales" to fmtRsPlain(wf.grossBilledPaise))
            add("Net Collected Sales" to fmtRsPlain(wf.netSalesPaise))
            add("Cash Sales / Expected Drawer" to "${fmtRsPlain(cashSales)} / ${fmtRsPlain(expectedCash)}")
            add("UPI Collected" to fmtRsPlain(active.sumOf { it.upiPaise }))
            add("Udhaar Issued / Liquid %" to "${fmtRsPlain(pm.slices.first { it.key == "UDHAAR" }.amountPaise)} / ${String.format(Locale.US, "%.1f", pm.liquidPct)}%")
            add("COGS / Gross Profit" to "${fmtRsPlain(wf.cogsPaise)} / ${fmtRsPlain(wf.grossProfitPaise)} (${String.format(Locale.US, "%.1f", wf.grossMarginPct)}%)")
            add("Expenses / Waste / Bata" to "${fmtRsPlain(wf.expensesPaise)} / ${fmtRsPlain(wf.wasteLossPaise)} / ${fmtRsPlain(totalBataP)}")
            add("TRUE NET PROFIT" to "${fmtRsPlain(wf.trueNetProfitPaise)} (${String.format(Locale.US, "%.1f", wf.netMarginPct)}%)")
            add("Leakage Risk (${lg.risk.name})" to "${String.format(Locale.US, "%.1f", lg.leakagePct)}% (${fmtRsPlain(lg.leakagePaise)})")
            staffSums.forEach { s ->
                add("Staff: ${s.staffName} (${s.completedBills}b)" to "Net ${fmtRsPlain(s.netExclTaxPaise)} • Bata ${fmtRsPlain(s.bataPayablePaise)}")
            }
        }
    }

    fun buildMasterTransactionCsvTable(
        orders: List<SellerOrderEntity>,
        joinedLines: List<StaffOrderItemJoinedRow>,
        customers: List<CustomerUdhaarEntity>,
        fallbackOwner: String = "Owner"
    ): Pair<List<String>, List<List<String>>> {
        val custMap = customers.associateBy { it.customerId }
        val linesByOrder = joinedLines.groupBy { it.orderId }
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply { timeZone = IST_TZ }
        val headers = listOf(
            "ReceiptCode", "IstDateTime", "Staff", "Buyer", "PaymentMode", "OrderStatus",
            "PaymentStatus", "VarianceReason", "ItemsSummary", "GrossRs", "RoundOffRs",
            "CollectedRs", "CashRs", "UpiRs", "VarianceOrUdhaarRs", "CogsRs", "NetProfitRs", "UtrLast4"
        )
        fun rs(p: Long) = String.format(Locale.US, "%.2f", p / 100.0)
        val rows = orders.sortedByDescending { it.createdAt }.map { o ->
            val staff = StaffBataAndRadarEngine.extractStaffName(o.utrNote, fallbackOwner)
            val (_, buyerName) = canonicalBuyerKey(o, custMap)
            val oLines = linesByOrder[o.orderId].orEmpty()
            val itemsStr = oLines.joinToString("; ") { ln ->
                val netQ = (ln.qtyMilli - ln.returnedQtyMilli).coerceAtLeast(0L)
                "${ln.nameEn.ifBlank { ln.itemName }} ${String.format(Locale.US, "%.3f", netQ / 1000.0)}${ln.unit}"
            }
            val profit = if (isVoided(o)) 0L else (o.collectedPaise - o.cogsPaise)
            listOf(
                o.receiptCode, fmt.format(Date(o.createdAt)), staff, buyerName, o.paymentMode, o.orderStatus,
                o.paymentStatus, o.varianceReason, itemsStr, rs(o.totalPaise), rs(o.roundOffPaise),
                rs(o.collectedPaise), rs(o.cashPaise), rs(o.upiPaise), rs(o.variancePaise),
                rs(o.cogsPaise), rs(profit), o.utrLast4
            )
        }
        return headers to rows
    }
}
