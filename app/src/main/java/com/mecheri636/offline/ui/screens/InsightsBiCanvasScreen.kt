package com.mecheri636.offline.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.data.db.*
import com.mecheri636.offline.domain.*
import com.mecheri636.offline.security.AppLockManager
import com.mecheri636.offline.ui.catalog.CatalogFilterEngine
import com.mecheri636.offline.ui.catalog.PanIndiaProduceNames
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun InsightsBiCanvasPane(
    periodOrders: List<SellerOrderEntity>,
    periodLines: List<StaffOrderItemJoinedRow>,
    periodAuditLogs: List<AuditLogEntity>,
    periodExpensesPaise: Long,
    periodWastePaise: Long,
    orders30d: List<SellerOrderEntity>,
    lines30d: List<StaffOrderItemJoinedRow>,
    expenses30d: List<SellerExpenseEntity>,
    waste30d: List<SellerWasteEntity>,
    inwards30d: List<SellerStockLedgerEntity>,
    enabledItems: List<CatalogDisplayItem>,
    customers: List<CustomerUdhaarEntity>,
    roster: List<Pair<String, String>>,
    bataConfig: BataConfig,
    onUpdateBataConfig: ((BataConfig) -> BataConfig) -> Unit,
    onExportFilteredCsv: ((List<SellerOrderEntity>) -> ByteArray)?,
    fmtRs: (Long) -> String
) {
    val ctx = LocalContext.current
    val ownerName = roster.firstOrNull()?.first ?: "Owner"
    val catPriceMap = remember(enabledItems) { enabledItems.associate { it.productId to it.pricePaise } }

    // Single-accordion collapsed-by-default A-Z folders (fits 1 smartphone screen at rest)
    var openKey by remember { mutableStateOf<String?>(null) }
    var trendDays by remember { mutableIntStateOf(7) }
    var hourStaffFilter by remember { mutableStateOf("ALL") }

    // 8-filter Transaction Explorer state
    var expStaff by remember { mutableStateOf("ALL") }
    var expBuyerKey by remember { mutableStateOf("ALL") }
    var expMode by remember { mutableStateOf("ALL") }
    var expStatus by remember { mutableStateOf("ALL") }
    var expTier by remember { mutableStateOf("ALL") }
    var expVar by remember { mutableStateOf("ALL") }
    var expSearch by remember { mutableStateOf("") }
    var buyerQuery by remember { mutableStateOf("") }
    var buyerLetter by remember { mutableStateOf<String?>(null) }

    val itemBata = remember(periodLines, bataConfig, ownerName) {
        StaffBataAndRadarEngine.computeStaffItemBataRows(periodLines, bataConfig, ownerName)
    }
    val staffSums = remember(periodOrders, itemBata, roster, bataConfig) {
        StaffBataAndRadarEngine.computeStaffSummaries(periodOrders, itemBata, roster, bataConfig)
    }
    val totalBataP = remember(staffSums) { staffSums.sumOf { it.bataPayablePaise } }
    val waterfall = remember(periodOrders, periodLines, periodExpensesPaise, periodWastePaise, totalBataP) {
        OfflineBiInsightsEngine.computeProfitWaterfall(periodOrders, periodLines, periodExpensesPaise, periodWastePaise, totalBataP)
    }
    val payMix = remember(periodOrders) { OfflineBiInsightsEngine.computePaymentMix(periodOrders) }
    val tierMix = remember(periodLines) { OfflineBiInsightsEngine.computeTierMix(periodLines) }
    val trendPts = remember(orders30d, expenses30d, waste30d, trendDays) {
        OfflineBiInsightsEngine.computeDailyTrend(orders30d, expenses30d, waste30d, trendDays)
    }
    val hourlyAll = remember(periodOrders, ownerName) {
        StaffBataAndRadarEngine.computeHourlyHeatmap(periodOrders, null, ownerName)
    }
    val hourlyStaff = remember(periodOrders, hourStaffFilter, ownerName) {
        if (hourStaffFilter == "ALL") emptyList()
        else StaffBataAndRadarEngine.computeHourlyHeatmap(periodOrders, hourStaffFilter, ownerName)
    }
    val leakGauge = remember(periodOrders, periodLines, periodAuditLogs, catPriceMap, ownerName) {
        OfflineBiInsightsEngine.computeLeakageGauge(periodOrders, periodLines, periodAuditLogs, catPriceMap, ownerName)
    }
    val buyerLtv = remember(orders30d, lines30d, customers) {
        OfflineBiInsightsEngine.computeBuyerLtvDirectory(orders30d, lines30d, customers)
    }
    val abcRows = remember(lines30d, waste30d, enabledItems) {
        OfflineBiInsightsEngine.computeAbcMatrix(lines30d, waste30d, enabledItems)
    }
    val dowForecast = remember(lines30d, enabledItems, abcRows) {
        OfflineBiInsightsEngine.computeDowReorderForecast(lines30d, enabledItems, abcRows)
    }
    val mandiAlerts = remember(inwards30d, enabledItems) {
        OfflineBiInsightsEngine.computeMandiRateAlerts(inwards30d, enabledItems)
    }
    val explorer = remember(periodOrders, periodLines, customers, expStaff, expBuyerKey, expMode, expStatus, expTier, expVar, expSearch, ownerName) {
        OfflineBiInsightsEngine.runTransactionExplorer(
            orders = periodOrders,
            joinedLines = periodLines,
            customers = customers,
            filter = TxExplorerFilter(
                staffFilter = expStaff, buyerKey = expBuyerKey, paymentMode = expMode,
                statusMode = expStatus, tierKey = expTier, varianceMode = expVar, searchQuery = expSearch
            ),
            fallbackOwner = ownerName
        )
    }

    var pendingCsvBytes by remember { mutableStateOf<ByteArray?>(null) }
    val saveCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val bytes = pendingCsvBytes; pendingCsvBytes = null
        if (uri != null && bytes != null) {
            runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } }
                .onSuccess { Toast.makeText(ctx, "Filtered CSV saved", Toast.LENGTH_SHORT).show() }
        }
    }

    fun toggle(k: String) { openKey = if (openKey == k) null else k }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        // 1-line Executive Pulse
        item {
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(9.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column {
                        Text("Net Profit: ${fmtRs(waterfall.trueNetProfitPaise)} (${String.format(Locale.US, "%.1f", waterfall.netMarginPct)}%)", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = if (waterfall.trueNetProfitPaise >= 0L) Color(0xFF2E7D32) else Color(0xFFC62828))
                        Text("Liquid ${String.format(Locale.US, "%.0f", payMix.liquidPct)}% • Leak ${String.format(Locale.US, "%.1f", leakGauge.leakagePct)}% (${leakGauge.risk.name})", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("${buyerLtv.count { it.buyerKey != "WALKIN" }} Buyers", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // A. ABC Margin Matrix
        item {
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("A • ABC Margin Matrix", "A • ABC Margin Matrix"), "${abcRows.size}", "${abcRows.count { it.quadrant == AbcQuadrant.WASTE_BLEEDER }} 🩸", openKey == "A", { toggle("A") })
            if (openKey == "A") {
                Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (abcRows.isEmpty()) Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("No 30-day item data yet.", "No 30-day item data yet."), fontSize = 12.sp)
                        abcRows.take(25).forEach { r ->
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${r.quadrant.badge} ${r.name} • ${r.quadrant.titleEn}", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("Sales ${fmtRs(r.salesPaise)} • Margin ${String.format(Locale.US, "%.1f", r.marginPct)}% • Waste ${String.format(Locale.US, "%.0f", r.wasteRatePct)}%", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (r.quadrant == AbcQuadrant.PUSH_BATA) {
                                    OutlinedButton({
                                        onUpdateBataConfig { cfg ->
                                            val cur = cfg.productPctMap[r.productId] ?: cfg.basePct
                                            cfg.copy(enabled = true, productPctMap = cfg.productPctMap + (r.productId to (cur + 2.0).coerceAtMost(25.0)))
                                        }
                                        Toast.makeText(ctx, "+2% Bata added for ${r.nameEn}", Toast.LENGTH_SHORT).show()
                                    }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp), modifier = Modifier.height(26.dp)) {
                                        Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("+2% Bata", "+2% Bata"), fontSize = 10.sp)
                                    }
                                }
                            }
                            HorizontalDivider(thickness = 0.4.dp)
                        }
                    }
                }
            }
        }

        // B. Buyer LTV Directory (A-Z)
        item {
            val namedBuyers = remember(buyerLtv) { buyerLtv.filter { it.buyerKey != "WALKIN" } }
            val bLetters = remember(namedBuyers) { AZIndexHelper.letterCounts(namedBuyers, { it.displayName }) }
            val filteredBuyers = remember(namedBuyers, buyerLetter, buyerQuery) {
                AZIndexHelper.filterAndSortAZ(namedBuyers, buyerLetter, buyerQuery, { it.displayName }, { it.areaNote })
            }
            val dormantCnt = remember(namedBuyers) { namedBuyers.count { it.status == BuyerStatusTag.DORMANT_30D } }
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("B • Buyer LTV Directory (A-Z)", "B • Buyer LTV Directory (A-Z)"), "${namedBuyers.size}", if (dormantCnt > 0) "⏳ $dormantCnt" else "30d", openKey == "B", { toggle("B") })
            if (openKey == "B") {
                Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        CompactSearchAndAZBar(buyerQuery, { buyerQuery = it }, bLetters, buyerLetter, { buyerLetter = it }, "🔍 Search Buyer A-Z")
                        if (filteredBuyers.isEmpty()) Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("No named buyers recorded in last 30 days.", "No named buyers recorded in last 30 days."), fontSize = 12.sp)
                        filteredBuyers.take(40).forEach { b ->
                            val badge = when (b.status) {
                                BuyerStatusTag.VIP -> "👑 VIP"
                                BuyerStatusTag.REGULAR -> "🔄 Reg"
                                BuyerStatusTag.DORMANT_30D -> "⏳ ${b.daysSinceLastVisit}d"
                                BuyerStatusTag.HIGH_DUE -> "⚠ Due"
                                else -> ""
                            }
                            Row(Modifier.fillMaxWidth().clickable { expBuyerKey = b.buyerKey; openKey = "T" }.padding(vertical = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${b.displayName} (${b.visitCount}v) $badge", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("Avg ${fmtRs(b.avgBasketPaise)} • C:${fmtRs(b.cashPaise)} U:${fmtRs(b.upiPaise)}${if (b.udhaarBalancePaise > 0L) " • Due ${fmtRs(b.udhaarBalancePaise)}" else ""}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (b.favoriteItems.isNotEmpty()) Text("★ ${b.favoriteItems.joinToString(", ")}", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(fmtRs(b.totalSpendPaise), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                            }
                            HorizontalDivider(thickness = 0.4.dp)
                        }
                    }
                }
            }
        }

        // C. Cash / UPI / Udhaar Mix Donut (Canvas)
        item {
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("C • Cash / UPI / Udhaar Mix", "C • Cash / UPI / Udhaar Mix"), "${String.format(Locale.US, "%.0f", payMix.liquidPct)}% Liq", fmtRs(payMix.totalPaise), openKey == "C", { toggle("C") })
            if (openKey == "C") {
                Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    PaymentMixDonutCanvasCard(payMix, fmtRs)
                }
            }
        }

        // H. Hourly IST Rush & Staff Overlay (Canvas)
        item {
            val peakLbl = hourlyAll.firstOrNull { it.isPeak }?.label ?: "—"
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("H • Hourly IST Rush & Staff", "H • Hourly IST Rush & Staff"), "${hourlyAll.size} hrs", "🔥 $peakLbl", openKey == "H", { toggle("H") })
            if (openKey == "H") {
                Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            FilterChip(hourStaffFilter == "ALL", { hourStaffFilter = "ALL" }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("All Staff", "All Staff"), fontSize = 10.sp) })
                            roster.forEach { (nm, _) ->
                                FilterChip(hourStaffFilter == nm, { hourStaffFilter = nm }, { Text(nm, fontSize = 10.sp) })
                            }
                        }
                        HourlyRushHeatmapCanvasCard(hourlyAll, hourlyStaff, fmtRs)
                    }
                }
            }
        }

        // L. Leakage 180° Radar Gauge (Canvas)
        item {
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("L • Leakage Radar Gauge", "L • Leakage Radar Gauge"), leakGauge.risk.name, "${String.format(Locale.US, "%.1f", leakGauge.leakagePct)}%", openKey == "L", { toggle("L") })
            if (openKey == "L") {
                Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    LeakageGaugeCanvasCard(leakGauge, fmtRs) { barKey ->
                        when (barKey) {
                            "VOID" -> { expStatus = "VOIDED"; expVar = "ALL"; openKey = "T" }
                            "RETURN" -> { expStatus = "RETURNED"; expVar = "ALL"; openKey = "T" }
                            "SHORT" -> { expStatus = "ALL"; expVar = "SHORT"; openKey = "T" }
                            "DISC" -> { expStatus = "ALL"; expVar = "DISCOUNT"; openKey = "T" }
                        }
                    }
                }
            }
        }

        // M. Mandi Reorder Forecast & Rate-Hike Alerts
        item {
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("M • Mandi Forecast & Rate Alerts", "M • Mandi Forecast & Rate Alerts"), "${dowForecast.size} buy", if (mandiAlerts.isNotEmpty()) "🚨 ${mandiAlerts.size}" else "OK", openKey == "M", { toggle("M") })
            if (openKey == "M") {
                Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (mandiAlerts.isNotEmpty()) {
                            Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🚨 Mandi Rate-Hike / Margin Alerts", "🚨 Mandi Rate-Hike / Margin Alerts"), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFFC62828))
                            mandiAlerts.take(8).forEach { a ->
                                val tag = when (a.severity) {
                                    MandiAlertSeverity.LOSS_ALERT -> "🚨 LOSS"
                                    MandiAlertSeverity.SPIKE_ALERT -> "📈 +${String.format(Locale.US, "%.0f", a.costJumpPct)}%"
                                    MandiAlertSeverity.THIN_MARGIN -> "⚠ Thin ${String.format(Locale.US, "%.0f", a.marginPct)}%"
                                }
                                Text("$tag ${a.name}: Cost ${fmtRs(a.latestCostPaise)} vs Sell ${fmtRs(a.currentSellPaise)} (Try ${fmtRs(a.suggestedSellPaise)})", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            HorizontalDivider()
                        }
                        Text("🚚 Tomorrow (${dowForecast.firstOrNull()?.weekdayLabel ?: "Next"}) Weighted Buy List", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        if (dowForecast.isEmpty()) Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("All items stocked for tomorrow's forecast.", "All items stocked for tomorrow's forecast."), fontSize = 12.sp)
                        dowForecast.forEach { f ->
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                Text("${f.quadrant.badge} ${f.name} (Have ${CatalogFilterEngine.formatQty(f.currentStockMilli, f.unit)})", fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Buy ${CatalogFilterEngine.formatQty(f.suggestedBuyMilli, f.unit)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }

        // P. Profit Waterfall & 7D/30D Dual Trend (Canvas)
        item {
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("P • Profit Waterfall & Trend", "P • Profit Waterfall & Trend"), "${trendDays}D", fmtRs(waterfall.trueNetProfitPaise), openKey == "P", { toggle("P") })
            if (openKey == "P") {
                Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ProfitWaterfallCanvasCard(waterfall, fmtRs)
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Sales (Blue) vs Profit (Green)", "Sales (Blue) vs Profit (Green)"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                FilterChip(trendDays == 7, { trendDays = 7 }, { Text("7D", fontSize = 10.sp) })
                                FilterChip(trendDays == 30, { trendDays = 30 }, { Text("30D", fontSize = 10.sp) })
                            }
                        }
                        DualTrendSparklineCanvas(trendPts, fmtRs)
                    }
                }
            }
        }

        // Q. Quality Tier Mix (1/2/3/4) (Canvas)
        item {
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Q • Quality Tier Mix (1/2/3/4)", "Q • Quality Tier Mix (1/2/3/4)"), "4 Tiers", fmtRs(tierMix.totalRevenuePaise), openKey == "Q", { toggle("Q") })
            if (openKey == "Q") {
                Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    TierMixStackedCanvasCard(tierMix, fmtRs)
                }
            }
        }

        // T. Transaction Explorer (8-Filter Drill-Down + Export)
        item {
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("T • Transaction Explorer", "T • Transaction Explorer"), "${explorer.totalBills} bills", fmtRs(explorer.totalSalesPaise), openKey == "T", { toggle("T") })
            if (openKey == "T") {
                Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(expSearch, { expSearch = it }, placeholder = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🔍 Bill #, Buyer, Staff, Item, UTR", "🔍 Bill #, Buyer, Staff, Item, UTR"), fontSize = 11.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("ALL", "CASH", "UPI", "SPLIT", "UDHAAR").forEach { m -> FilterChip(expMode == m, { expMode = m }, { Text(m, fontSize = 10.sp) }) }
                        }
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("ALL", "COMPLETED", "VOIDED", "RETURNED").forEach { st -> FilterChip(expStatus == st, { expStatus = st }, { Text(st, fontSize = 10.sp) }) }
                            listOf("ALL", "A", "B", "C", "D").forEach { tk -> FilterChip(expTier == tk, { expTier = tk }, { Text(if (tk == "ALL") "All Tiers" else "T:$tk", fontSize = 10.sp) }) }
                        }
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("ALL", "SHORT", "DISCOUNT", "OVERPAID").forEach { v -> FilterChip(expVar == v, { expVar = v }, { Text(v, fontSize = 10.sp) }) }
                            if (expBuyerKey != "ALL") AssistChip({ expBuyerKey = "ALL" }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Buyer✕", "Buyer✕"), fontSize = 10.sp) })
                            if (expStaff != "ALL") AssistChip({ expStaff = "ALL" }, { Text("Staff:$expStaff✕", fontSize = 10.sp) })
                        }
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text("${explorer.totalBills} bills • Sales ${fmtRs(explorer.totalSalesPaise)} • Profit ${fmtRs(explorer.totalProfitPaise)} (${String.format(Locale.US, "%.1f", explorer.marginPct)}%)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                            if (onExportFilteredCsv != null && explorer.rows.isNotEmpty()) {
                                OutlinedButton({
                                    pendingCsvBytes = onExportFilteredCsv(explorer.rows.map { it.order })
                                    AppLockManager(ctx).markExternalAppSwitch()
                                    saveCsvLauncher.launch("636mecheri_explorer.csv")
                                }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) {
                                    Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("CSV", "CSV"), fontSize = 10.sp)
                                }
                            }
                        }
                        val dtFmt = remember { SimpleDateFormat("dd MMM hh:mm a", Locale.US) }
                        explorer.rows.take(40).forEach { r ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${r.order.receiptCode} • ${r.buyerDisplay} • 👤${r.staffName}", fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${dtFmt.format(Date(r.order.createdAt))} • ${r.order.paymentMode} • ${r.itemsSummary}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(fmtRs(r.order.collectedPaise), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Text("+${fmtRs(r.netProfitPaise)}", fontSize = 10.sp, color = if (r.netProfitPaise >= 0L) Color(0xFF2E7D32) else Color(0xFFC62828))
                                }
                            }
                            HorizontalDivider(thickness = 0.4.dp)
                        }
                    }
                }
            }
        }
    }
}

// ==================== PURE COMPOSE CANVAS CHART COMPONENTS ====================

@Composable
private fun ProfitWaterfallCanvasCard(wf: ProfitWaterfallModel, fmtRs: (Long) -> String) {
    var selectedIdx by remember { mutableIntStateOf(-1) }
    val steps = wf.steps
    val maxVal = remember(wf) { maxOf(wf.netSalesPaise, kotlin.math.abs(wf.trueNetProfitPaise), 1L).toFloat() }
    val barColors = mapOf(
        "NET_SALES" to Color(0xFF1565C0), "COGS" to Color(0xFF546E7A), "EXPENSES" to Color(0xFFEF6C00),
        "WASTE" to Color(0xFFC62828), "DISC" to Color(0xFF6A1B9A), "BATA" to Color(0xFF8E24AA),
        "NET_PROFIT" to if (wf.trueNetProfitPaise >= 0L) Color(0xFF2E7D32) else Color(0xFFC62828)
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val selStep = steps.getOrNull(selectedIdx)
        Text(
            if (selStep != null) "${selStep.labelEn}: ${fmtRs(selStep.amountPaise)} (${String.format(Locale.US, "%.1f", (selStep.amountPaise * 100.0) / wf.netSalesPaise.coerceAtLeast(1L))}%)"
            else "Profit Waterfall (Tap any bar to inspect)",
            fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary
        )
        steps.forEachIndexed { idx, step ->
            val prevCursor = remember(steps, idx) {
                var c = wf.netSalesPaise
                for (i in 1 until idx) if (steps[i].isDeduction) c -= steps[i].amountPaise
                c
            }
            val startFrac = when {
                !step.isDeduction -> 0f
                else -> ((prevCursor - step.amountPaise).coerceAtLeast(0L) / maxVal).coerceIn(0f, 1f)
            }
            val endFrac = when {
                step.isNetResult -> (kotlin.math.abs(step.amountPaise) / maxVal).coerceIn(0f, 1f)
                !step.isDeduction -> (step.amountPaise / maxVal).coerceIn(0f, 1f)
                else -> (prevCursor.coerceAtLeast(0L) / maxVal).coerceIn(0f, 1f)
            }
            val col = barColors[step.key] ?: Color(0xFF2E7D32)
            Row(
                Modifier.fillMaxWidth().clickable { selectedIdx = if (selectedIdx == idx) -1 else idx }.padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(step.labelEn, fontSize = 10.sp, fontWeight = if (step.isNetResult) FontWeight.ExtraBold else FontWeight.SemiBold, modifier = Modifier.width(86.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Canvas(Modifier.weight(1f).height(16.dp)) {
                    drawRoundRect(Color(0xFFE0E0E0).copy(alpha = 0.35f), cornerRadius = CornerRadius(4f, 4f))
                    val x0 = size.width * startFrac
                    val w = (size.width * (endFrac - startFrac)).coerceAtLeast(if (step.amountPaise != 0L) 4f else 0f)
                    if (w > 0f) drawRoundRect(col, topLeft = Offset(x0, 1f), size = Size(w, size.height - 2f), cornerRadius = CornerRadius(4f, 4f))
                }
                Text(fmtRs(step.amountPaise), fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(68.dp), maxLines = 1)
            }
        }
    }
}

@Composable
private fun PaymentMixDonutCanvasCard(pm: PaymentMixModel, fmtRs: (Long) -> String) {
    val sliceColors = mapOf("CASH" to Color(0xFF2E7D32), "UPI" to Color(0xFF1565C0), "UDHAAR" to Color(0xFFEF6C00), "SHORT" to Color(0xFFC62828))
    var selKey by remember { mutableStateOf<String?>(null) }
    val activeSlices = remember(pm) { pm.slices.filter { it.amountPaise > 0L } }
    val selSlice = activeSlices.firstOrNull { it.key == selKey }

    Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
            Canvas(
                Modifier.fillMaxSize().pointerInput(activeSlices) {
                    detectTapGestures { pos ->
                        val cx = size.width / 2f; val cy = size.height / 2f
                        val dx = pos.x - cx; val dy = pos.y - cy
                        val r = hypot(dx.toDouble(), dy.toDouble()).toFloat()
                        if (r in (size.width * 0.22f)..(size.width * 0.50f) && pm.totalPaise > 0L) {
                            val deg = ((atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI) + 450.0) % 360.0
                            var acc = 0.0
                            activeSlices.forEach { sl ->
                                val sweep = (sl.amountPaise.toDouble() / pm.totalPaise.toDouble()) * 360.0
                                if (deg >= acc && deg <= acc + sweep) selKey = if (selKey == sl.key) null else sl.key
                                acc += sweep
                            }
                        }
                    }
                }
            ) {
                val strokeBase = 20.dp.toPx()
                val pad = strokeBase / 2f + 4f
                val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                if (pm.totalPaise <= 0L) {
                    drawArc(Color(0xFFBDBDBD), 0f, 360f, false, Offset(pad, pad), arcSize, style = Stroke(strokeBase))
                } else {
                    var start = -90f
                    activeSlices.forEach { sl ->
                        val sweep = ((sl.amountPaise.toFloat() / pm.totalPaise.toFloat()) * 360f - 2f).coerceAtLeast(3f)
                        val sw = if (selKey == sl.key) strokeBase + 4.dp.toPx() else strokeBase
                        drawArc(sliceColors[sl.key] ?: Color.Gray, start, sweep, false, Offset(pad, pad), arcSize, style = Stroke(sw, cap = StrokeCap.Butt))
                        start += (sl.amountPaise.toFloat() / pm.totalPaise.toFloat()) * 360f
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(selSlice?.label ?: "Liquid", fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (selSlice != null) "${String.format(Locale.US, "%.0f", selSlice.sharePct)}%" else "${String.format(Locale.US, "%.0f", pm.liquidPct)}%",
                    fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            pm.slices.forEach { sl ->
                Row(Modifier.fillMaxWidth().clickable { selKey = if (selKey == sl.key) null else sl.key }, Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.size(10.dp).background(sliceColors[sl.key] ?: Color.Gray, RoundedCornerShape(3.dp)))
                        Text("${sl.label} (${sl.billCount})", fontSize = 11.sp, fontWeight = if (selKey == sl.key) FontWeight.ExtraBold else FontWeight.Medium)
                    }
                    Text("${fmtRs(sl.amountPaise)} • ${String.format(Locale.US, "%.0f", sl.sharePct)}%", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun TierMixStackedCanvasCard(tm: TierMixModel, fmtRs: (Long) -> String) {
    val cols = mapOf("A" to Color(0xFF2E7D32), "B" to Color(0xFFF9A825), "C" to Color(0xFFEF6C00), "D" to Color(0xFF6D4C41))
    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Top: Revenue Share %  •  Bottom: Weight Share %", "Top: Revenue Share %  •  Bottom: Weight Share %"), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Canvas(Modifier.fillMaxWidth().height(42.dp)) {
            var xRev = 0f
            var xQty = 0f
            tm.buckets.forEach { b ->
                val c = cols[b.tierKey] ?: Color.Gray
                val wRev = (size.width * (b.revenueSharePct / 100.0).toFloat()).coerceAtLeast(0f)
                val wQty = (size.width * (b.qtySharePct / 100.0).toFloat()).coerceAtLeast(0f)
                if (wRev > 0f) { drawRect(c, Offset(xRev, 0f), Size(wRev, 18.dp.toPx())); xRev += wRev }
                if (wQty > 0f) { drawRect(c.copy(alpha = 0.72f), Offset(xQty, 24.dp.toPx()), Size(wQty, 14.dp.toPx())); xQty += wQty }
            }
        }
        tm.buckets.forEach { b ->
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(b.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text("${fmtRs(b.revenuePaise)} (${String.format(Locale.US, "%.0f", b.revenueSharePct)}% ₹ / ${String.format(Locale.US, "%.0f", b.qtySharePct)}% Qty)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DualTrendSparklineCanvas(points: List<DailyTrendPoint>, fmtRs: (Long) -> String) {
    if (points.size < 2) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Need at least 2 days for trend.", "Need at least 2 days for trend."), fontSize = 11.sp); return }
    var selIdx by remember(points) { mutableIntStateOf(points.lastIndex) }
    val sel = points.getOrElse(selIdx) { points.last() }
    val maxY = remember(points) { maxOf(points.maxOf { it.salesPaise }, points.maxOf { it.profitPaise }, 100L).toFloat() }
    val minY = remember(points) { minOf(0L, points.minOf { it.profitPaise }).toFloat() }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("${sel.shortLabel} • Sales ${fmtRs(sel.salesPaise)} • Profit ${fmtRs(sel.profitPaise)} • ${sel.orderCount} bills", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Canvas(
            Modifier.fillMaxWidth().height(126.dp).pointerInput(points) {
                detectTapGestures { off ->
                    val step = size.width / (points.size - 1).coerceAtLeast(1).toFloat()
                    selIdx = (off.x / step).roundToInt().coerceIn(0, points.lastIndex)
                }
            }
        ) {
            val w = size.width; val h = size.height - 12f
            val spanY = (maxY - minY).coerceAtLeast(1f)
            fun yOf(v: Long) = 6f + h - ((v - minY) / spanY) * h
            val stepX = w / (points.size - 1).coerceAtLeast(1).toFloat()

            // Zero baseline
            val y0 = yOf(0L)
            drawLine(Color.Gray.copy(alpha = 0.4f), Offset(0f, y0), Offset(w, y0), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))

            val salesPath = Path()
            val areaPath = Path()
            val profPath = Path()
            points.forEachIndexed { i, pt ->
                val x = i * stepX
                val ys = yOf(pt.salesPaise)
                val yp = yOf(pt.profitPaise)
                if (i == 0) {
                    salesPath.moveTo(x, ys); profPath.moveTo(x, yp)
                    areaPath.moveTo(x, y0); areaPath.lineTo(x, ys)
                } else {
                    salesPath.lineTo(x, ys); profPath.lineTo(x, yp); areaPath.lineTo(x, ys)
                }
                if (i == points.lastIndex) { areaPath.lineTo(x, y0); areaPath.close() }
            }
            drawPath(areaPath, Brush.verticalGradient(listOf(Color(0xFF1565C0).copy(alpha = 0.22f), Color.Transparent)))
            drawPath(salesPath, Color(0xFF1565C0), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
            drawPath(profPath, Color(0xFF2E7D32), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))

            // Crosshair + peak/low pins
            val sx = selIdx * stepX
            drawLine(Color(0xFFEF6C00), Offset(sx, 0f), Offset(sx, size.height), 1.5f)
            drawCircle(Color(0xFF1565C0), 4.dp.toPx(), Offset(sx, yOf(sel.salesPaise)))
            drawCircle(Color(0xFF2E7D32), 4.dp.toPx(), Offset(sx, yOf(sel.profitPaise)))
        }
    }
}

@Composable
private fun HourlyRushHeatmapCanvasCard(allHours: List<HourlySalesBucket>, staffHours: List<HourlySalesBucket>, fmtRs: (Long) -> String) {
    if (allHours.isEmpty()) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("No hourly orders in this period.", "No hourly orders in this period."), fontSize = 11.sp); return }
    val maxRev = remember(allHours) { allHours.maxOf { it.revenuePaise }.coerceAtLeast(1L).toFloat() }
    val maxCnt = remember(allHours) { allHours.maxOf { it.orderCount }.coerceAtLeast(1).toFloat() }
    val staffMap = remember(staffHours) { staffHours.associateBy { it.hour24 } }
    var selHr by remember { mutableStateOf<HourlySalesBucket?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        selHr?.let { h ->
            val st = staffMap[h.hour24]
            Text("${h.label} • ${h.orderCount} bills • ${fmtRs(h.revenuePaise)} • Avg ${fmtRs(h.avgBillPaise)}${if (st != null) " • Staff ${st.orderCount}b" else ""}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        allHours.forEach { h ->
            val frac = (h.revenuePaise / maxRev).coerceIn(0.04f, 1f)
            val alpha = (0.35f + 0.65f * (h.orderCount / maxCnt)).coerceIn(0.35f, 1f)
            val stFrac = staffMap[h.hour24]?.let { (it.revenuePaise / maxRev).coerceIn(0f, frac) } ?: 0f
            Row(Modifier.fillMaxWidth().clickable { selHr = h }.padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(h.label, fontSize = 10.sp, modifier = Modifier.width(62.dp), maxLines = 1)
                Canvas(Modifier.weight(1f).height(14.dp)) {
                    drawRoundRect(Color(0xFFE0E0E0).copy(alpha = 0.35f), cornerRadius = CornerRadius(4f, 4f))
                    val barCol = if (h.isPeak) Color(0xFFEF6C00) else Color(0xFF1565C0).copy(alpha = alpha)
                    drawRoundRect(barCol, size = Size(size.width * frac, size.height), cornerRadius = CornerRadius(4f, 4f))
                    if (stFrac > 0f) drawRoundRect(Color(0xFF1B5E20), size = Size(size.width * stFrac, size.height), cornerRadius = CornerRadius(4f, 4f))
                }
                Text("${h.orderCount}b • ${fmtRs(h.revenuePaise)}", fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun LeakageGaugeCanvasCard(lg: LeakageGaugeModel, fmtRs: (Long) -> String, onDrillBar: (String) -> Unit) {
    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(98.dp), contentAlignment = Alignment.BottomCenter) {
            Canvas(Modifier.size(176.dp, 92.dp)) {
                val stroke = 18.dp.toPx()
                val arcSize = Size(size.width - stroke, (size.width - stroke))
                val tl = Offset(stroke / 2f, stroke / 2f)
                drawArc(Color(0xFF2E7D32), 180f, 60f, false, tl, arcSize, style = Stroke(stroke))
                drawArc(Color(0xFFEF6C00), 240f, 60f, false, tl, arcSize, style = Stroke(stroke))
                drawArc(Color(0xFFC62828), 300f, 60f, false, tl, arcSize, style = Stroke(stroke))

                val normAngle = when {
                    lg.leakagePct <= 2.0 -> (lg.leakagePct / 2.0) * 60.0
                    lg.leakagePct <= 5.0 -> 60.0 + ((lg.leakagePct - 2.0) / 3.0) * 60.0
                    else -> 120.0 + (((lg.leakagePct - 5.0).coerceAtMost(10.0)) / 10.0) * 60.0
                }
                val rad = Math.toRadians(180.0 + normAngle)
                val cx = size.width / 2f; val cy = size.height - 6f
                val len = (size.width / 2f) - stroke
                drawLine(Color(0xFF212121), Offset(cx, cy), Offset(cx + (len * cos(rad)).toFloat(), cy + (len * sin(rad)).toFloat()), 3.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(Color(0xFF212121), 5.dp.toPx(), Offset(cx, cy))
            }
            Text("${String.format(Locale.US, "%.1f", lg.leakagePct)}% • ${lg.risk.name}", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = when (lg.risk) {
                LeakageRiskLevel.HIGH -> Color(0xFFC62828); LeakageRiskLevel.MEDIUM -> Color(0xFFEF6C00); else -> Color(0xFF2E7D32)
            })
        }
        lg.bars.forEach { b ->
            Row(Modifier.fillMaxWidth().clickable { onDrillBar(b.key) }.padding(vertical = 2.dp), Arrangement.SpaceBetween) {
                Text("${b.label} (${b.count})", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text(if (b.key == "PIN") "${b.count} fails" else "${fmtRs(b.amountPaise)} ▸", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (b.count > 0) Color(0xFFC62828) else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
