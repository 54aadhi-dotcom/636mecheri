package com.mecheri636.offline.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mecheri636.offline.MecheriOfflineApp
import com.mecheri636.offline.data.db.*
import com.mecheri636.offline.domain.*
import com.mecheri636.offline.qr.*
import com.mecheri636.offline.security.*
import com.mecheri636.offline.ui.catalog.*
import com.mecheri636.offline.ui.screens.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToLong
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class MecheriViewModel(application: Application) : AndroidViewModel(application) {
    private val db = (application as MecheriOfflineApp).database
    private val dao = db.catalogDao()
    private val prefs = application.getSharedPreferences("mecheri636_prefs", Context.MODE_PRIVATE)
    val appLockManager by lazy { AppLockManager(getApplication()) }
    private val _role = MutableStateFlow(runCatching { UserRole.valueOf(prefs.getString("role", "BUYER")!!) }.getOrDefault(UserRole.BUYER))
    val role = _role.asStateFlow()
    private val _customization = MutableStateFlow(loadCustomization())
    val customization = _customization.asStateFlow()
    private val _textScalePct = MutableStateFlow(ShopFloorPowerMath.clampTextScalePct(prefs.getInt("ui_text_scale_pct", 100)))
    val textScalePct = _textScalePct.asStateFlow()
    fun updateTextScalePct(pct: Int) { val c = ShopFloorPowerMath.clampTextScalePct(pct); _textScalePct.value = c; prefs.edit().putInt("ui_text_scale_pct", c).apply() }
    private val _uiMode = MutableStateFlow(com.mecheri636.offline.ui.catalog.UiExperienceMode.fromCode(prefs.getString("ui_experience_mode", "BASIC")))
    val uiMode = _uiMode.asStateFlow()
    fun updateUiMode(mode: com.mecheri636.offline.ui.catalog.UiExperienceMode) { _uiMode.value = mode; prefs.edit().putString("ui_experience_mode", mode.code).apply() }
    private val _indiaLangCode = MutableStateFlow(prefs.getString("india_lang_code", "ta") ?: "ta")
    val indiaLangCode = _indiaLangCode.asStateFlow()
    private val _bilingualEn = MutableStateFlow(prefs.getBoolean("india_bilingual_en", true))
    val bilingualEn = _bilingualEn.asStateFlow()
    fun updateIndiaLang(code: String) { val c = com.mecheri636.offline.ui.catalog.PanIndiaLanguageEngine.byCode(code).code; _indiaLangCode.value = c; prefs.edit().putString("india_lang_code", c).apply(); syncLegacyLanguageFlag() }
    fun toggleBilingualEn() { val nxt = !_bilingualEn.value; _bilingualEn.value = nxt; prefs.edit().putBoolean("india_bilingual_en", nxt).apply(); syncLegacyLanguageFlag() }
    private val _filter = MutableStateFlow(CatalogFilterState())
    val filter = _filter.asStateFlow()
    private val _selectedBuyerShopId = MutableStateFlow<String?>(prefs.getString("last_shop_id", null))
    val selectedBuyerShopId = _selectedBuyerShopId.asStateFlow()
    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage = _statusMessage.asStateFlow()
    private val _packingSummary = MutableStateFlow<CounterPackingSummary?>(null)
    val packingSummary = _packingSummary.asStateFlow()
    private var activeCartNonce = ""
    private val _lastReceiptQr = MutableStateFlow<String?>(null)
    val lastReceiptQr = _lastReceiptQr.asStateFlow()
    private val _lastReceiptQrFrames = MutableStateFlow<List<String>>(emptyList())
    val lastReceiptQrFrames = _lastReceiptQrFrames.asStateFlow()
    private val _auditReport = MutableStateFlow<OfflineAuditReport?>(null)
    val auditReport = _auditReport.asStateFlow()
    private val _isLocked = MutableStateFlow(false)
    val isLocked = _isLocked.asStateFlow()
    private val _activePosSlot = MutableStateFlow("1")
    val activePosSlot = _activePosSlot.asStateFlow()
    private val _eveningModeOn = MutableStateFlow(loadEveningMode())
    val eveningModeOn = _eveningModeOn.asStateFlow()
    private val _clockDriftDetected = MutableStateFlow(false)
    val clockDriftDetected = _clockDriftDetected.asStateFlow()
    private val _bundleUndoLabel = MutableStateFlow<String?>(null)
    val bundleUndoLabel = _bundleUndoLabel.asStateFlow()
    private var bundleUndoSnapshot: Triple<String, List<BuyerCartItemEntity>, Map<Int, String>>? = null
    private var bundleUndoJob: Job? = null
    private val _cartUndoLabel = MutableStateFlow<String?>(null)
    val cartUndoLabel = _cartUndoLabel.asStateFlow()
    private var cartUndoSnapshot: Triple<String, List<BuyerCartItemEntity>, Map<Int, String>>? = null
    private var cartUndoVariantSnapshot: List<BuyerCartVariantEntity> = emptyList()
    private var cartUndoJob: Job? = null
    private val _heldByShopTick = MutableStateFlow(0)
    val heldCartIds = combine(_selectedBuyerShopId, _heldByShopTick) { sid, _ ->
        val key = "buyer_held_ids_${BuyerMultiTierCartStore.normShop(sid.orEmpty())}"
        prefs.getStringSet(key, emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }.toSet()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    private val _savedTemplates = MutableStateFlow<List<SavedShoppingTemplate>>(emptyList())
    val savedTemplates = _savedTemplates.asStateFlow()
    private val _sellerSuggestionScores = MutableStateFlow(mapOf(0 to 0).minus(0))
    val sellerSuggestionScores = _sellerSuggestionScores.asStateFlow()
    private val st = SharingStarted.WhileSubscribed(5000)
    val sellerProfile = dao.observeSellerProfile().stateIn(viewModelScope, st, null)
    val buyerProfile = dao.observeBuyerProfile().stateIn(viewModelScope, st, null)
    private val _sellerMobile: MutableStateFlow<String> = MutableStateFlow(prefs.getString("seller_mobile", "") ?: "")
    fun updateSellerMobile(mobile: String) { val m = mobile.filter { it.isDigit() }.takeLast(10); _sellerMobile.value = m; prefs.edit().putString("seller_mobile", m).apply() }
    private val _buyerMobile = MutableStateFlow(prefs.getString("buyer_mobile", "") ?: "")
    val buyerMobile = _buyerMobile.asStateFlow()
    private val _buyerArea = MutableStateFlow(prefs.getString("buyer_area", "Mecheri") ?: "Mecheri")
    val buyerArea = _buyerArea.asStateFlow()
    private val _includeIdentityInCartQr = MutableStateFlow(prefs.getBoolean("buyer_qr_identity", true))
    val includeIdentityInCartQr = _includeIdentityInCartQr.asStateFlow()
    private fun activeLangCode(): String = _indiaLangCode.value.ifBlank { "ta" }
    private fun syncLegacyLanguageFlag() {
        val code = _indiaLangCode.value.lowercase()
        val mapped = when {
            code == "en" -> AppLanguage.ENGLISH
            _bilingualEn.value -> AppLanguage.BILINGUAL
            else -> AppLanguage.TAMIL
        }
        if (_customization.value.language != mapped) {
            _customization.value = _customization.value.copy(language = mapped)
            prefs.edit().putString("lang", mapped.name).apply()
        }
    }

    fun setIncludeIdentityInCartQr(include: Boolean) { _includeIdentityInCartQr.value = include; prefs.edit().putBoolean("buyer_qr_identity", include).apply() }
    fun updateBuyerContact(mobile: String, area: String) { val m = mobile.filter { it.isDigit() }.takeLast(10); val a = area.trim().take(24); _buyerMobile.value = m; _buyerArea.value = a; prefs.edit().putString("buyer_mobile", m).putString("buyer_area", a).apply() }
    val rawSellerCatalog = dao.observeSellerCatalog().stateIn(viewModelScope, st, emptyList())
    val allPosDrafts = dao.observeAllPosDrafts().stateIn(viewModelScope, st, emptyList())
    val posReservedStockByProduct = allPosDrafts.map { list -> AccountingMath.aggregateReservedByProduct(list.map { it.productId to it.qtyMilli }) }.stateIn(viewModelScope, st, emptyMap())
    val posReservedByProductTier = allPosDrafts.map { list ->
        AccountingMath.aggregateReservedByProductTier(
            list.map { r ->
                val tk = if (r.productId > 0 && r.customLabel.startsWith("@T:")) r.customLabel.removePrefix("@T:").take(1) else "A"
                Triple(r.productId, tk, r.qtyMilli)
            }
        )
    }.stateIn(viewModelScope, st, emptyMap())
    val activePosDrafts = _activePosSlot.flatMapLatest { slot -> dao.observePosDraftsForSlot(slot) }.stateIn(viewModelScope, st, emptyList())
    val savedShops = dao.observeBuyerSavedShops().stateIn(viewModelScope, st, emptyList())
    val buyerHiddenIds = dao.observeBuyerHiddenIds().map { it.toSet() }.stateIn(viewModelScope, st, emptySet())
    val rawBuyerCatalog = combine(_selectedBuyerShopId, _filter.map { it.buyerHidePersonalHidden }.distinctUntilChanged()) { s, h -> s to h }
        .flatMapLatest { (s, h) -> if (s.isNullOrBlank() || s == HOME_MARKET_SHOP_ID) dao.observePreShopHomeCatalog(h) else dao.observeBuyerShopCatalogV2(s, h) }
        .stateIn(viewModelScope, st, emptyList())
    val activeBuyerCart = _selectedBuyerShopId.flatMapLatest { s -> dao.observeCartForShop(s?.ifBlank { HOME_MARKET_SHOP_ID } ?: HOME_MARKET_SHOP_ID) }.stateIn(viewModelScope, st, emptyList())
    val recentOrders = dao.observeRecentOrders().stateIn(viewModelScope, st, emptyList())
    val recentExpenses = dao.observeRecentExpenses().stateIn(viewModelScope, st, emptyList())
    val recentWaste = dao.observeRecentWaste().stateIn(viewModelScope, st, emptyList())
    val buyerReceipts = dao.observeBuyerReceipts().stateIn(viewModelScope, st, emptyList())
    val customerUdhaar = dao.observeCustomerUdhaar().stateIn(viewModelScope, st, emptyList())
    val recentStockLedger = dao.observeRecentStockLedger().stateIn(viewModelScope, st, emptyList())
    val allCustomProducts = dao.observeAllCustomProducts().stateIn(viewModelScope, st, emptyList())
    val buyerSuggestionScores = combine(_selectedBuyerShopId, rawBuyerCatalog, buyerReceipts, _savedTemplates) { sid, cat, rec, tpl ->
        SmartSuggestionEngine.buildBuyerScores(sid?.ifBlank { HOME_MARKET_SHOP_ID } ?: HOME_MARKET_SHOP_ID, cat, rec, tpl)
    }.stateIn(viewModelScope, st, emptyMap())
    private var scoreJob: Job? = null
    fun refreshSuggestionScores(immediate: Boolean = false) {
        scoreJob?.cancel()
        scoreJob = viewModelScope.launch {
            if (!immediate) delay(250L)
            _sellerSuggestionScores.value = withContext(Dispatchers.IO) { dao.getRecencyWeightedSalesScores().associate { it.productId to it.score } }
            _coOccurrenceSnapshot.value = withContext(Dispatchers.IO) {
                Triple(
                    dao.getCoOccurrencePairs(),
                    dao.getProductOrderCountsRecent().associate { it.productId to it.orderCount },
                    dao.getRecentCompletedOrderCount()
                )
            }
        }
    }
    val cashZReports = dao.observeCashZReports().stateIn(viewModelScope, st, emptyList())
    val auditLogs = dao.observeAuditLogs().stateIn(viewModelScope, st, emptyList())
    private val _istDayTick = MutableStateFlow(AccountingMath.istDayKey(System.currentTimeMillis(), true))
    val istDayTick = _istDayTick.asStateFlow()
    private val _profitRange = MutableStateFlow(ProfitRange.TODAY)
    val profitRange = _profitRange.asStateFlow()
    private val _selectedReportDayMs = MutableStateFlow<Long?>(null)
    val selectedReportDayMs = _selectedReportDayMs.asStateFlow()
    fun selectProfitRange(range: ProfitRange) { _profitRange.value = range; _selectedReportDayMs.value = null }
    fun selectReportDayMs(epochMs: Long?) { _selectedReportDayMs.value = epochMs }

    private val _activeCashier = MutableStateFlow(prefs.getString("active_cashier_name", "Owner") ?: "Owner")
    val activeCashier = _activeCashier.asStateFlow()
    private val _cashierRoster = MutableStateFlow(
        com.mecheri636.offline.domain.StaffBataAndRadarEngine.migrateRosterPinsToHashes(
            (prefs.getString("cashier_roster_csv", "Owner|") ?: "Owner|")
                .split(";").filter { it.contains("|") }.map { val p = it.split("|"); p[0] to p.getOrElse(1) { "" } }
                .ifEmpty { listOf("Owner" to "") }
        )
    )
    val cashierRoster = _cashierRoster.asStateFlow()
    private val _pinFailCount = MutableStateFlow(0)
    private val _pinLockoutUntilMs = MutableStateFlow(0L)

    private val _bataConfig = MutableStateFlow(
        com.mecheri636.offline.domain.StaffBataAndRadarEngine.deserializeBataConfig(prefs.getString("bata_config_v1", null))
    )
    val bataConfig = _bataConfig.asStateFlow()
    fun updateBataConfig(transform: (com.mecheri636.offline.domain.BataConfig) -> com.mecheri636.offline.domain.BataConfig) {
        val next = transform(_bataConfig.value)
        _bataConfig.value = next
        prefs.edit().putString("bata_config_v1", com.mecheri636.offline.domain.StaffBataAndRadarEngine.serializeBataConfig(next)).apply()
    }

    private fun logStaffAudit(action: String, refId: String, summary: String) {
        viewModelScope.launch {
            dao.insertAuditLog(
                com.mecheri636.offline.data.db.AuditLogEntity(
                    actionType = action,
                    refId = refId.take(24),
                    summary = summary.take(120),
                    deltaPaise = 0L,
                    createdAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun pinLockoutRemainingSec(): Long {
        val rem = com.mecheri636.offline.domain.StaffBataAndRadarEngine.checkLockoutRemainingMs(
            _pinFailCount.value, _pinLockoutUntilMs.value, System.currentTimeMillis()
        )
        return (rem + 999L) / 1000L
    }

    private fun recordPinResult(targetName: String, ok: Boolean) {
        if (ok) {
            _pinFailCount.value = 0
            _pinLockoutUntilMs.value = 0L
        } else {
            val next = _pinFailCount.value + 1
            _pinFailCount.value = next
            if (next >= com.mecheri636.offline.domain.StaffBataAndRadarEngine.MAX_PIN_ATTEMPTS) {
                _pinLockoutUntilMs.value = System.currentTimeMillis() + com.mecheri636.offline.domain.StaffBataAndRadarEngine.LOCKOUT_DURATION_MS
            }
            logStaffAudit("STAFF_PIN_FAIL", targetName, "Wrong PIN attempt #$next for $targetName")
        }
    }

    fun isOwnerPinConfigured(): Boolean =
        com.mecheri636.offline.domain.StaffBataAndRadarEngine.isOwnerPinConfigured(_cashierRoster.value)

    fun verifyOwnerPinForOverride(enteredPin: String, actionLabel: String = "OVERRIDE"): Pair<Boolean, String> {
        if (!isOwnerPinConfigured()) return true to "OK"
        val lockSec = pinLockoutRemainingSec()
        if (lockSec > 0L) return false to "Too many wrong PINs. Wait ${lockSec}s"
        val ownerEntry = _cashierRoster.value.firstOrNull() ?: return true to "OK"
        val ok = com.mecheri636.offline.domain.StaffBataAndRadarEngine.verifyPin(enteredPin, ownerEntry.second)
        recordPinResult(ownerEntry.first, ok)
        if (!ok) {
            val rem = pinLockoutRemainingSec()
            return false to if (rem > 0L) "Locked ${rem}s (5 failed tries)" else "Wrong Owner PIN"
        }
        logStaffAudit("OWNER_OVERRIDE", _activeCashier.value, "${_activeCashier.value} approved by ${ownerEntry.first}: $actionLabel")
        return true to "Approved"
    }

    fun verifyCashierPin(name: String, enteredPin: String): Boolean {
        if (pinLockoutRemainingSec() > 0L) return false
        val entry = _cashierRoster.value.firstOrNull {
            com.mecheri636.offline.domain.StaffBataAndRadarEngine.normalizeCompareKey(it.first) ==
                com.mecheri636.offline.domain.StaffBataAndRadarEngine.normalizeCompareKey(name)
        } ?: return false
        val ok = com.mecheri636.offline.domain.StaffBataAndRadarEngine.verifyPin(enteredPin, entry.second)
        recordPinResult(entry.first, ok)
        return ok
    }

    fun saveCashierRoster(list: List<Pair<String, String>>) {
        val clean = list.map { com.mecheri636.offline.domain.StaffBataAndRadarEngine.sanitizeName(it.first) to it.second.trim() }
            .filter { it.first.isNotBlank() }
            .ifEmpty { listOf("Owner" to "") }
        _cashierRoster.value = clean
        prefs.edit().putString("cashier_roster_csv", clean.joinToString(";") { "${it.first}|${it.second}" }).apply()
    }

    fun setupOrUpdateOwnerAccount(currentOwnerPin: String, newName: String, newPin: String): Pair<Boolean, String> {
        if (pinLockoutRemainingSec() > 0L) return false to "Locked ${pinLockoutRemainingSec()}s after wrong PINs"
        val oldOwner = _cashierRoster.value.firstOrNull()?.first ?: "Owner"
        val res = com.mecheri636.offline.domain.StaffBataAndRadarEngine.setupOrUpdateOwner(_cashierRoster.value, currentOwnerPin, newName, newPin)
        if (!res.ok) {
            if (res.message.contains("Wrong")) recordPinResult(oldOwner, false)
            return false to res.message
        }
        recordPinResult(oldOwner, true)
        res.updatedRoster?.let { r ->
            saveCashierRoster(r)
            if (com.mecheri636.offline.domain.StaffBataAndRadarEngine.normalizeCompareKey(_activeCashier.value) ==
                com.mecheri636.offline.domain.StaffBataAndRadarEngine.normalizeCompareKey(oldOwner)
            ) {
                val updatedOwner = r.first().first
                _activeCashier.value = updatedOwner
                prefs.edit().putString("active_cashier_name", updatedOwner).apply()
            }
        }
        if (res.auditAction != null && res.auditSummary != null) logStaffAudit(res.auditAction, newName, res.auditSummary)
        _statusMessage.value = res.message
        return true to res.message
    }

    fun addStaffWithOwnerPin(ownerPin: String, staffName: String, staffPin: String): Pair<Boolean, String> {
        if (pinLockoutRemainingSec() > 0L) return false to "Locked ${pinLockoutRemainingSec()}s after wrong PINs"
        val ownerNm = _cashierRoster.value.firstOrNull()?.first ?: "Owner"
        val res = com.mecheri636.offline.domain.StaffBataAndRadarEngine.addStaffByOwner(_cashierRoster.value, ownerPin, staffName, staffPin)
        if (!res.ok) {
            if (res.message.contains("Wrong")) recordPinResult(ownerNm, false)
            return false to res.message
        }
        recordPinResult(ownerNm, true)
        res.updatedRoster?.let { saveCashierRoster(it) }
        if (res.auditAction != null && res.auditSummary != null) logStaffAudit(res.auditAction, staffName, res.auditSummary)
        _statusMessage.value = res.message
        return true to res.message
    }

    fun editStaffWithOwnerPin(ownerPin: String, oldName: String, newName: String, newPinOrBlank: String): Pair<Boolean, String> {
        if (pinLockoutRemainingSec() > 0L) return false to "Locked ${pinLockoutRemainingSec()}s after wrong PINs"
        val ownerNm = _cashierRoster.value.firstOrNull()?.first ?: "Owner"
        val res = com.mecheri636.offline.domain.StaffBataAndRadarEngine.editStaffByOwner(_cashierRoster.value, ownerPin, oldName, newName, newPinOrBlank)
        if (!res.ok) {
            if (res.message.contains("Wrong")) recordPinResult(ownerNm, false)
            return false to res.message
        }
        recordPinResult(ownerNm, true)
        res.updatedRoster?.let { r ->
            saveCashierRoster(r)
            if (com.mecheri636.offline.domain.StaffBataAndRadarEngine.normalizeCompareKey(_activeCashier.value) ==
                com.mecheri636.offline.domain.StaffBataAndRadarEngine.normalizeCompareKey(oldName)
            ) {
                val cleanNew = com.mecheri636.offline.domain.StaffBataAndRadarEngine.sanitizeName(newName)
                _activeCashier.value = cleanNew
                prefs.edit().putString("active_cashier_name", cleanNew).apply()
            }
        }
        if (res.auditAction != null && res.auditSummary != null) logStaffAudit(res.auditAction, newName, res.auditSummary)
        _statusMessage.value = res.message
        return true to res.message
    }

    fun removeStaffWithOwnerPin(ownerPin: String, targetName: String): Pair<Boolean, String> {
        if (pinLockoutRemainingSec() > 0L) return false to "Locked ${pinLockoutRemainingSec()}s after wrong PINs"
        val ownerNm = _cashierRoster.value.firstOrNull()?.first ?: "Owner"
        val res = com.mecheri636.offline.domain.StaffBataAndRadarEngine.removeStaffByOwner(_cashierRoster.value, ownerPin, targetName)
        if (!res.ok) {
            if (res.message.contains("Wrong")) recordPinResult(ownerNm, false)
            return false to res.message
        }
        recordPinResult(ownerNm, true)
        res.updatedRoster?.let { saveCashierRoster(it) }
        if (com.mecheri636.offline.domain.StaffBataAndRadarEngine.normalizeCompareKey(_activeCashier.value) ==
            com.mecheri636.offline.domain.StaffBataAndRadarEngine.normalizeCompareKey(targetName)
        ) {
            _activeCashier.value = ownerNm
            prefs.edit().putString("active_cashier_name", ownerNm).apply()
        }
        if (res.auditAction != null && res.auditSummary != null) logStaffAudit(res.auditAction, targetName, res.auditSummary)
        _statusMessage.value = res.message
        return true to res.message
    }

    fun changeOwnStaffPin(staffName: String, oldPin: String, newPin: String): Pair<Boolean, String> {
        if (pinLockoutRemainingSec() > 0L) return false to "Locked ${pinLockoutRemainingSec()}s after wrong PINs"
        val res = com.mecheri636.offline.domain.StaffBataAndRadarEngine.changeOwnStaffPin(_cashierRoster.value, staffName, oldPin, newPin)
        if (!res.ok) {
            if (res.message.contains("Wrong")) recordPinResult(staffName, false)
            return false to res.message
        }
        recordPinResult(staffName, true)
        res.updatedRoster?.let { saveCashierRoster(it) }
        if (res.auditAction != null && res.auditSummary != null) logStaffAudit(res.auditAction, staffName, res.auditSummary)
        _statusMessage.value = res.message
        return true to res.message
    }

    fun switchCashierWithPin(targetName: String, enteredPin: String): Pair<Boolean, String> {
        val lockSec = pinLockoutRemainingSec()
        if (lockSec > 0L) return false to "Too many wrong PINs. Wait ${lockSec}s"
        val entry = _cashierRoster.value.firstOrNull {
            com.mecheri636.offline.domain.StaffBataAndRadarEngine.normalizeCompareKey(it.first) ==
                com.mecheri636.offline.domain.StaffBataAndRadarEngine.normalizeCompareKey(targetName)
        } ?: return false to "Staff not found"
        val ok = com.mecheri636.offline.domain.StaffBataAndRadarEngine.verifyPin(enteredPin, entry.second)
        recordPinResult(entry.first, ok)
        if (!ok) {
            val rem = pinLockoutRemainingSec()
            return false to if (rem > 0L) "Locked ${rem}s (5 failed tries)" else "Wrong PIN"
        }
        val prev = _activeCashier.value
        if (!prev.equals(entry.first, ignoreCase = true)) {
            _activeCashier.value = entry.first
            prefs.edit().putString("active_cashier_name", entry.first).apply()
            logStaffAudit("SHIFT_SWITCH", entry.first, "Shift: $prev -> ${entry.first}")
        }
        _statusMessage.value = "Active Cashier: ${entry.first}"
        return true to "Switched to ${entry.first}"
    }

    fun addOrUpdateCashier(name: String, pin: String) {
        val n = com.mecheri636.offline.domain.StaffBataAndRadarEngine.sanitizeName(name); if (n.isBlank()) return
        if (com.mecheri636.offline.domain.StaffBataAndRadarEngine.hasDuplicateName(_cashierRoster.value, n)) {
            _statusMessage.value = "Name '$n' already exists"
            return
        }
        val storedPin = if (com.mecheri636.offline.domain.StaffBataAndRadarEngine.isValidPinFormat(pin)) {
            com.mecheri636.offline.domain.StaffBataAndRadarEngine.hashPin(pin)
        } else ""
        saveCashierRoster(_cashierRoster.value + (n to storedPin))
    }
    fun removeCashier(name: String) {
        val ownerName = _cashierRoster.value.firstOrNull()?.first ?: "Owner"
        if (name.equals(ownerName, ignoreCase = true)) return
        saveCashierRoster(_cashierRoster.value.filterNot { it.first.equals(name, ignoreCase = true) })
        if (_activeCashier.value.equals(name, ignoreCase = true)) switchCashier(ownerName)
    }
    fun switchCashier(name: String) {
        val ownerName = _cashierRoster.value.firstOrNull()?.first ?: "Owner"
        val prev = _activeCashier.value
        val clean = com.mecheri636.offline.domain.StaffBataAndRadarEngine.sanitizeName(name).ifBlank { ownerName }
        _activeCashier.value = clean
        prefs.edit().putString("active_cashier_name", clean).apply()
        if (!prev.equals(clean, ignoreCase = true)) logStaffAudit("SHIFT_SWITCH", clean, "Shift: $prev -> $clean")
        _statusMessage.value = "Active Cashier: $clean"
    }

    val itemwiseSalesReport = combine(_istDayTick, _profitRange, _selectedReportDayMs) { _, range, dayMs -> range to dayMs }.flatMapLatest { (range, dayMs) ->
        val (sMs, eMs) = if (dayMs != null) AccountingMath.istDayBoundsMs(dayMs) else AccountingMath.istRangeBoundsMs(System.currentTimeMillis(), range)
        dao.observeItemwiseSalesBetween(sMs, eMs)
    }.stateIn(viewModelScope, st, emptyList())

    val daywiseStockLedger = combine(_istDayTick, _profitRange, _selectedReportDayMs) { _, range, dayMs -> range to dayMs }.flatMapLatest { (range, dayMs) ->
        val (sMs, eMs) = if (dayMs != null) AccountingMath.istDayBoundsMs(dayMs) else AccountingMath.istRangeBoundsMs(System.currentTimeMillis(), range)
        dao.observeStockLedgerBetween(sMs, eMs)
    }.stateIn(viewModelScope, st, emptyList())

    val reportOrders = combine(_istDayTick, _profitRange, _selectedReportDayMs) { _, range, dayMs -> range to dayMs }.flatMapLatest { (range, dayMs) ->
        val (sMs, eMs) = if (dayMs != null) AccountingMath.istDayBoundsMs(dayMs) else AccountingMath.istRangeBoundsMs(System.currentTimeMillis(), range)
        dao.observeOrdersBetween(sMs, eMs)
    }.stateIn(viewModelScope, st, emptyList())

    val reportStaffLines = combine(_istDayTick, _profitRange, _selectedReportDayMs) { _, range, dayMs -> range to dayMs }.flatMapLatest { (range, dayMs) ->
        val (sMs, eMs) = if (dayMs != null) AccountingMath.istDayBoundsMs(dayMs) else AccountingMath.istRangeBoundsMs(System.currentTimeMillis(), range)
        dao.observeStaffOrderLinesBetween(sMs, eMs)
    }.stateIn(viewModelScope, st, emptyList())

    val reportAuditLogs = combine(_istDayTick, _profitRange, _selectedReportDayMs) { _, range, dayMs -> range to dayMs }.flatMapLatest { (range, dayMs) ->
        val (sMs, eMs) = if (dayMs != null) AccountingMath.istDayBoundsMs(dayMs) else AccountingMath.istRangeBoundsMs(System.currentTimeMillis(), range)
        dao.observeAuditLogsBetween(sMs, eMs)
    }.stateIn(viewModelScope, st, emptyList())

    val reportExpenses = combine(_istDayTick, _profitRange, _selectedReportDayMs) { _, range, dayMs -> range to dayMs }.flatMapLatest { (range, dayMs) ->
        val (sMs, eMs) = if (dayMs != null) AccountingMath.istDayBoundsMs(dayMs) else AccountingMath.istRangeBoundsMs(System.currentTimeMillis(), range)
        dao.observeExpensesBetween(sMs, eMs)
    }.stateIn(viewModelScope, st, emptyList())

    val reportWaste = combine(_istDayTick, _profitRange, _selectedReportDayMs) { _, range, dayMs -> range to dayMs }.flatMapLatest { (range, dayMs) ->
        val (sMs, eMs) = if (dayMs != null) AccountingMath.istDayBoundsMs(dayMs) else AccountingMath.istRangeBoundsMs(System.currentTimeMillis(), range)
        dao.observeWasteBetween(sMs, eMs)
    }.stateIn(viewModelScope, st, emptyList())

    val bi30dOrders = _istDayTick.flatMapLatest {
        val now = System.currentTimeMillis()
        dao.observeOrdersBetween(now - 30L * 86_400_000L, now + 86_400_000L)
    }.stateIn(viewModelScope, st, emptyList())

    val bi30dLines = _istDayTick.flatMapLatest {
        val now = System.currentTimeMillis()
        dao.observeStaffOrderLinesBetween(now - 30L * 86_400_000L, now + 86_400_000L)
    }.stateIn(viewModelScope, st, emptyList())

    val bi30dExpenses = _istDayTick.flatMapLatest {
        val now = System.currentTimeMillis()
        dao.observeExpensesBetween(now - 30L * 86_400_000L, now + 86_400_000L)
    }.stateIn(viewModelScope, st, emptyList())

    val bi30dWaste = _istDayTick.flatMapLatest {
        val now = System.currentTimeMillis()
        dao.observeWasteBetween(now - 30L * 86_400_000L, now + 86_400_000L)
    }.stateIn(viewModelScope, st, emptyList())

    val bi30dInwards = _istDayTick.flatMapLatest {
        dao.observeInwardLedgerSince(System.currentTimeMillis() - 30L * 86_400_000L)
    }.stateIn(viewModelScope, st, emptyList())

    private val _coOccurrenceSnapshot = MutableStateFlow(Triple(emptyList<CoOccurrencePairRow>(), emptyMap<Int, Int>(), 0))
    val coOccurrenceSnapshot = _coOccurrenceSnapshot.asStateFlow()

    fun buildCurrentZReportInput(): ZReportInput {
        val prof = sellerProfile.value
        val dayMs = _selectedReportDayMs.value
        val periodLbl = if (dayMs != null) AccountingMath.istDayKey(dayMs) else _profitRange.value.name
        val orders = reportOrders.value.ifEmpty { recentOrders.value }
        val lines = reportStaffLines.value
        val totExp = reportExpenses.value.sumOf { it.amountPaise }.takeIf { it > 0L } ?: profitReport.value.totalExpensesPaise
        val totWst = reportWaste.value.sumOf { it.lossPaise }.takeIf { it > 0L } ?: profitReport.value.totalWasteLossPaise
        val latestZ = cashZReports.value.firstOrNull { it.dayKey == AccountingMath.istDayKey(dayMs ?: System.currentTimeMillis()) }
        return ZReportInput(
            shopName = prof?.shopName?.ifBlank { "636mecheri Shop" } ?: "636mecheri Shop",
            shopId = prof?.shopId ?: "MCH636",
            shopArea = prof?.shopArea ?: "Mecheri",
            shopMobile = _sellerMobile.value,
            periodLabel = periodLbl,
            generatedBy = _activeCashier.value,
            openingFloatPaise = latestZ?.openingFloatPaise ?: prof?.openingCashFloatPaise ?: xReport.value.openingFloatPaise,
            countedCashPaise = latestZ?.countedCashPaise,
            cashExpensesPaise = xReport.value.cashExpensesPaise,
            totalExpensesPaise = totExp,
            wasteLossPaise = totWst,
            orders = orders,
            joinedLines = lines,
            auditLogs = reportAuditLogs.value.ifEmpty { auditLogs.value },
            customers = customerUdhaar.value,
            roster = _cashierRoster.value,
            bataConfig = _bataConfig.value,
            catalogPriceByProduct = rawSellerCatalog.value.associate { it.productId to it.pricePaise }
        )
    }

    fun buildFull9BlockZReportText(paper: ExportPaperSize = ExportPaperSize.THERMAL_80MM): String {
        val cols = when (paper) {
            ExportPaperSize.THERMAL_58MM -> 32
            ExportPaperSize.THERMAL_80MM -> 48
            else -> 64
        }
        return OfflineBiInsightsEngine.build9BlockZReportText(buildCurrentZReportInput(), cols)
    }

    fun buildFull9BlockZReportHtmlRows(): List<Pair<String, String>> =
        OfflineBiInsightsEngine.build9BlockZReportHtmlRows(buildCurrentZReportInput())

    fun buildStaffBataCsvBytes(staffFilter: String? = null, dateLabel: String = _profitRange.value.name): ByteArray {
        val ownerName = _cashierRoster.value.firstOrNull()?.first ?: "Owner"
        val cfg = _bataConfig.value
        val allRows = com.mecheri636.offline.domain.StaffBataAndRadarEngine.computeStaffItemBataRows(reportStaffLines.value, cfg, ownerName)
        val filtered = if (staffFilter.isNullOrBlank() || staffFilter == "ALL") allRows
            else allRows.filter { com.mecheri636.offline.domain.StaffBataAndRadarEngine.normalizeCompareKey(it.staffName) == com.mecheri636.offline.domain.StaffBataAndRadarEngine.normalizeCompareKey(staffFilter) }
        val (headers, data) = com.mecheri636.offline.domain.StaffBataAndRadarEngine.buildStaffBataCsvTable(dateLabel, filtered, cfg.taxGstPct)
        return com.mecheri636.offline.ui.screens.OfflineExportEngine.buildUtf8BomCsvBytes(headers, data)
    }

    fun buildStaffBataPdfBytes(staffFilter: String? = null, dateLabel: String = _profitRange.value.name): ByteArray {
        val ownerName = _cashierRoster.value.firstOrNull()?.first ?: "Owner"
        val cfg = _bataConfig.value
        val shop = sellerProfile.value?.shopName?.ifBlank { "636mecheri" } ?: "636mecheri"
        val allRows = com.mecheri636.offline.domain.StaffBataAndRadarEngine.computeStaffItemBataRows(reportStaffLines.value, cfg, ownerName)
        val filtered = if (staffFilter.isNullOrBlank() || staffFilter == "ALL") allRows
            else allRows.filter { com.mecheri636.offline.domain.StaffBataAndRadarEngine.normalizeCompareKey(it.staffName) == com.mecheri636.offline.domain.StaffBataAndRadarEngine.normalizeCompareKey(staffFilter) }
        val summaries = com.mecheri636.offline.domain.StaffBataAndRadarEngine.computeStaffSummaries(reportOrders.value, allRows, _cashierRoster.value, cfg)
        val body = buildString {
            appendLine("$shop — Staff Sales & Collection Bata")
            appendLine("Period: $dateLabel | Base: ${cfg.basePct}% | GST Excl: ${cfg.taxGstPct}% | Udhaar: ${if (cfg.excludeUnpaidUdhaar) "Excluded" else "Included"}")
            appendLine("----------------------------------------")
            appendLine("STAFF PAYOUT SUMMARY:")
            summaries.forEach { s ->
                appendLine("• ${s.staffName}: ${s.completedBills} bills | Net ${CatalogFilterEngine.formatRs(s.netExclTaxPaise)} | Bata ${CatalogFilterEngine.formatRs(s.bataPayablePaise)}")
            }
            appendLine("TOTAL PAYABLE BATA: ${CatalogFilterEngine.formatRs(summaries.sumOf { it.bataPayablePaise })}")
            appendLine("----------------------------------------")
            appendLine("STAFF x ITEM BREAKDOWN (${filtered.size}):")
            filtered.take(120).forEach { r ->
                appendLine("${r.staffName} | ${r.itemName} (${CatalogFilterEngine.formatQty(r.netQtyMilli, r.unit)}) | Net ${CatalogFilterEngine.formatRs(r.netExclTaxPaise)} | ${"%.1f".format(r.appliedBataPct)}% = ${CatalogFilterEngine.formatRs(r.bataPayablePaise)}")
            }
            appendLine("")
            appendLine("Owner Sign: ____________   Staff Sign: ____________")
        }
        return com.mecheri636.offline.ui.screens.OfflineExportEngine.buildTextPdfBytes("$shop Bata Sheet", body, com.mecheri636.offline.ui.screens.ExportPaperSize.A4)
    }

    suspend fun getOrderItemsOnce(orderId: Long): List<SellerOrderItemEntity> = withContext(Dispatchers.IO) { dao.getOrderItems(orderId) }


    private suspend fun syncTierStockAfterSaleOrRestore(productId: Int, tierKey: String, signedDeltaMilli: Long, now: Long) {
        if (productId <= 0 || signedDeltaMilli == 0L) return
        val si = dao.getSellerItemById(productId) ?: return
        val pt = EmojiVisualCodec.decode(si.varietyTag, si.stockQtyMilli)
        if (!pt.hasTrackedTierStock) return
        val next = if (signedDeltaMilli < 0L) EmojiVisualCodec.deductTierStock(pt, tierKey, -signedDeltaMilli) else EmojiVisualCodec.addTierStock(pt, tierKey, signedDeltaMilli)
        val tot = EmojiVisualCodec.totalTierStockMilli(next)
        val st = when { tot <= 0L || !EmojiVisualCodec.anyTierAvail(next) -> 0; tot <= si.lowStockMilli -> 2; else -> 1 }
        dao.updateSellerTierStock(productId, EmojiVisualCodec.encodeParsed(next).take(640), tot, st, EmojiVisualCodec.firstAvailKey(next), now)
    }
    fun adjustSellerTierStock(productId: Int, tierKey: String, signedDeltaMilli: Long, unitCostRs: Double = 0.0, asWaste: Boolean = false, note: String = "") = viewModelScope.launch {
        if (productId <= 0 || signedDeltaMilli == 0L) return@launch
        val si = dao.getSellerItemById(productId) ?: return@launch; val now = System.currentTimeMillis()
        val pt = EmojiVisualCodec.decode(si.varietyTag, si.stockQtyMilli)
        val next = if (signedDeltaMilli < 0L) EmojiVisualCodec.deductTierStock(pt, tierKey, -signedDeltaMilli) else EmojiVisualCodec.addTierStock(pt, tierKey, signedDeltaMilli)
        val tot = EmojiVisualCodec.totalTierStockMilli(next)
        val st = when { tot <= 0L || !EmojiVisualCodec.anyTierAvail(next) -> 0; tot <= si.lowStockMilli -> 2; else -> 1 }
        dao.updateSellerTierStock(productId, EmojiVisualCodec.encodeParsed(next).take(640), tot, st, EmojiVisualCodec.firstAvailKey(next), now)
        val prodUnit = rawSellerCatalog.value.firstOrNull { it.productId == productId }?.unit ?: "kg"
        val slotUnit = EmojiVisualCodec.slotUnitFor(pt, tierKey, prodUnit)
        val effCostP = SellerOperationsEngine.effectiveSlotCostPaise(si.costPricePaise, slotUnit, prodUnit)
        val costP = if (unitCostRs > 0.0) (unitCostRs * 100.0).roundToLong() else effCostP
        if (asWaste && signedDeltaMilli < 0L) {
            val wM = -signedDeltaMilli; val lossP = SellerOperationsEngine.computeLinePaise(wM, effCostP)
            dao.insertWaste(SellerWasteEntity(productId = productId, wastedQtyMilli = wM, lossPaise = lossP, reason = note.ifBlank { "Tier $tierKey waste" }, createdAt = now))
            dao.insertStockLedger(SellerStockLedgerEntity(productId = productId, entryType = "WASTE", deltaMilli = -wM, unitCostPaise = effCostP, note = "Tier $tierKey ${note}".trim(), createdAt = now))
        } else {
            dao.insertStockLedger(SellerStockLedgerEntity(productId = productId, entryType = if (signedDeltaMilli > 0L) "INWARD" else "ADJUST", deltaMilli = signedDeltaMilli, unitCostPaise = costP, note = "Tier $tierKey ${note}".trim(), createdAt = now))
            if (signedDeltaMilli > 0L && unitCostRs > 0.0) dao.recomputeSafeWeightedCost(productId, now)
        }
        _statusMessage.value = "Tier $tierKey stock updated (${com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.formatQty(EmojiVisualCodec.tierStockMilli(next, tierKey), slotUnit)})"
    }
    fun moveSellerTierStock(productId: Int, fromKey: String, toKey: String, moveMilli: Long, reason: String = "Re-grade") = viewModelScope.launch {
        if (productId <= 0 || moveMilli <= 0L || fromKey == toKey) return@launch
        val si = dao.getSellerItemById(productId) ?: return@launch; val now = System.currentTimeMillis()
        val pt = EmojiVisualCodec.decode(si.varietyTag, si.stockQtyMilli)
        val (next, moved) = EmojiVisualCodec.moveTierStock(pt, fromKey, toKey, moveMilli)
        if (moved <= 0L) return@launch
        val tot = EmojiVisualCodec.totalTierStockMilli(next)
        val st = when { tot <= 0L || !EmojiVisualCodec.anyTierAvail(next) -> 0; tot <= si.lowStockMilli -> 2; else -> 1 }
        dao.updateSellerTierStock(productId, EmojiVisualCodec.encodeParsed(next).take(640), tot, st, EmojiVisualCodec.firstAvailKey(next), now)
        val prodUnit = rawSellerCatalog.value.firstOrNull { it.productId == productId }?.unit ?: "kg"
        val fromUnit = EmojiVisualCodec.slotUnitFor(pt, fromKey, prodUnit)
        val effCostP = SellerOperationsEngine.effectiveSlotCostPaise(si.costPricePaise, fromUnit, prodUnit)
        if (toKey == "WASTE") {
            val lossP = SellerOperationsEngine.computeLinePaise(moved, effCostP)
            dao.insertWaste(SellerWasteEntity(productId = productId, wastedQtyMilli = moved, lossPaise = lossP, reason = "$fromKey->$reason", createdAt = now))
            dao.insertStockLedger(SellerStockLedgerEntity(productId = productId, entryType = "WASTE", deltaMilli = -moved, unitCostPaise = effCostP, note = "$fromKey->Waste", createdAt = now))
        }
        dao.insertAuditLog(AuditLogEntity(actionType = "TIER_MOVE", refId = "#$productId", summary = "$fromKey->$toKey (${moved / 1000.0})", createdAt = now))
        _statusMessage.value = "Moved ${com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.formatQty(moved, fromUnit)} ($fromKey → $toKey)"
    }
    fun returnSingleOrderItem(orderId: Long, itemRowId: Long, productId: Int, returnDeltaMilli: Long, refundPaise: Long) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        dao.returnSingleOrderItemAtomically(orderId, itemRowId, productId, returnDeltaMilli, refundPaise, now)
        refreshSuggestionScores()
        _statusMessage.value = "Returned item & restored stock (-${CatalogFilterEngine.formatRs(refundPaise)})"
    }
    fun refreshIstDayClock() {
        val nowKey = todayDayKey()
        if (_istDayTick.value != nowKey) {
            _istDayTick.value = nowKey
            if (_eveningModeOn.value) { _eveningModeOn.value = false; prefs.edit().putString("evening_day", nowKey).putBoolean("evening_on", false).apply() }
            checkClockDrift()
        }
    }
    val profitReport = combine(_istDayTick, _profitRange) { _, range -> range }.flatMapLatest { range ->
        val (sMs, eMs) = AccountingMath.istRangeBoundsMs(System.currentTimeMillis(), range)
        combine(dao.observeOrderAggregateBetween(sMs, eMs), dao.observeExpenseSumBetween(sMs, eMs), dao.observeWasteLossSumBetween(sMs, eMs)) { o, exp, wst ->
            DailyProfitReport(o.totalSalesPaise, o.totalCogsPaise, exp, wst, o.totalSalesPaise - o.totalCogsPaise - exp - wst, o.completedOrders, o.originalBilledPaise, o.cashPaise, o.upiPaise, o.roundOffPaise, o.shortFalsePayPaise, o.shortFalsePayCount, o.udhaarPendingPaise, o.pendingPaymentCount)
        }
    }.stateIn(viewModelScope, st, DailyProfitReport(0, 0, 0, 0, 0, 0))
    val xReport = combine(_istDayTick, sellerProfile) { _, prof -> prof?.openingCashFloatPaise ?: 0L }.flatMapLatest { openP ->
        val now = System.currentTimeMillis(); val (sMs, eMs) = AccountingMath.istDayBoundsMs(now); val dk = AccountingMath.istDayKey(now)
        combine(dao.observeOrderAggregateBetween(sMs, eMs), dao.observeCashExpenseSumBetween(sMs, eMs), dao.observeVoidedCountBetween(sMs, eMs)) { o, cExp, vCnt ->
            MidShiftXReport(dk, openP, o.cashPaise, o.upiPaise, cExp, (openP + o.cashPaise - cExp).coerceAtLeast(0L), o.completedOrders, vCnt)
        }
    }.stateIn(viewModelScope, st, MidShiftXReport())

    init {
        viewModelScope.launch {
            val fixedProducts = MasterCatalogSeeder.allFixedProducts()
            dao.insertMasterProducts(fixedProducts)
            if (prefs.getInt("metadata_version", 0) < 3) {
                withContext(Dispatchers.IO) { dao.hydrateMasterMetadataV3(fixedProducts) }
                prefs.edit().putInt("metadata_version", 3).apply()
            }
            dao.insertDefaultBuyerProfileIfMissing(System.currentTimeMillis())
            dao.initializeAllHiddenForSeller()
            withContext(Dispatchers.IO) {
                val res = com.mecheri636.offline.data.db.OfflineCatalogPackLoader.loadFromAssetsWithStatus(getApplication())
                val pack = res.pack
                if (pack != null) {
                    com.mecheri636.offline.ui.catalog.PanIndiaProduceNames.mergeTranslations(pack.translations)
                    com.mecheri636.offline.ui.catalog.PanIndiaProduceNames.registerMpakRoots(pack.metadataById.mapValues { it.value.baseRootId })
                    com.mecheri636.offline.ui.catalog.CatalogFilterEngine.registerMpakMetadata(pack.metadataById)
                    com.mecheri636.offline.ui.catalog.PanIndiaProduceNames.loadActiveMpakLanguage(getApplication(), indiaLangCode.value)
                    val firstId = pack.products.firstOrNull()?.productId
                    val lastId = pack.products.lastOrNull()?.productId
                    val existingMaster = if (prefs.getInt("catalog_pack_version", 0) < pack.packVersion) emptyList() else dao.getAllMasterProducts()
                    val needSeed = pack.products.isNotEmpty() && (
                        prefs.getInt("catalog_pack_version", 0) < pack.packVersion ||
                        (firstId != null && existingMaster.none { it.productId == firstId }) ||
                        (lastId != null && existingMaster.none { it.productId == lastId })
                    )
                    if (needSeed) {
                        dao.upsertPackProductsSafely(pack.products, pack.archivedIds)
                        val maxPackId = pack.products.maxOfOrNull { it.productId } ?: 1000
                        runCatching { dao.deleteUnreferencedStalePackRows(maxPackId) }
                        dao.initializeAllHiddenForSeller()
                        prefs.edit().putInt("catalog_pack_version", pack.packVersion).apply()
                    }
                } else if (!res.error.isNullOrBlank()) {
                    _statusMessage.value = "Pack load error: ${res.error}"
                }
            }
            _savedTemplates.value = BuyerRecipeAndTemplates.decodeTemplates(dao.getDraft("buyer_templates_v2")?.payloadJson)
            checkClockDrift()
            refreshOfflineAudit()
            refreshSuggestionScores()
            if (!_featureConfig.value.eveningModeEnabled && _eveningModeOn.value) { _eveningModeOn.value = false; prefs.edit().putBoolean("evening_on", false).apply() }
            launch { while (true) { delay(AccountingMath.msUntilNextIstMidnight(System.currentTimeMillis()) + 500L); refreshIstDayClock() } }
        }
    }
    private fun todayDayKey(): String = AccountingMath.istDayKey(System.currentTimeMillis(), compact = true)
    private fun loadEveningMode(): Boolean = prefs.getString("evening_day", "") == todayDayKey() && prefs.getBoolean("evening_on", false)
    fun toggleEveningMode() { if (!_featureConfig.value.eveningModeEnabled) { _eveningModeOn.value = false; prefs.edit().putBoolean("evening_on", false).apply(); return }; val next = !_eveningModeOn.value; _eveningModeOn.value = next; prefs.edit().putString("evening_day", todayDayKey()).putBoolean("evening_on", next).apply() }
    fun selectPosSlot(slotId: String) { if (slotId in setOf("1", "2", "3")) _activePosSlot.value = slotId }
    private fun checkClockDrift() { val lastMs = prefs.getLong("last_order_epoch_ms", 0L); _clockDriftDetected.value = lastMs > 0L && System.currentTimeMillis() < lastMs }
    fun switchRole(newRole: UserRole) { _role.value = newRole; _filter.value = _filter.value.copy(searchQuery = ""); prefs.edit().putString("role", newRole.name).apply() }
    fun showStatus(msg: String) { _statusMessage.value = msg }
    fun toggleRole() = switchRole(if (_role.value == UserRole.SELLER) UserRole.BUYER else UserRole.SELLER)
    fun updateFilter(t: (CatalogFilterState) -> CatalogFilterState) { _filter.value = t(_filter.value) }
    fun clearStatusMessage() { _statusMessage.value = null }
    fun updateCustomization(t: (VisualCustomization) -> VisualCustomization) {
        val u = t(_customization.value); _customization.value = u
        prefs.edit().putString("lang", u.language.name).putString("theme", u.themeMode.name).putString("density", u.iconDensity.name).putString("expand", u.expandStyle.name).apply()
    }
    private fun loadCustomization() = VisualCustomization(
        runCatching { AppLanguage.valueOf(prefs.getString("lang", "BILINGUAL")!!) }.getOrDefault(AppLanguage.BILINGUAL),
        runCatching { AppThemeMode.valueOf(prefs.getString("theme", "SUNLIGHT_LIGHT")!!) }.getOrDefault(AppThemeMode.SUNLIGHT_LIGHT),
        runCatching { IconDensity.valueOf(prefs.getString("density", "SMALL")!!) }.getOrDefault(IconDensity.SMALL),
        runCatching { ExpandStyle.valueOf(prefs.getString("expand", "INLINE_EXPAND")!!) }.getOrDefault(ExpandStyle.INLINE_EXPAND)
    )
    fun createOrUpdateShop(shopName: String, area: String, upiVpa: String = "", upiPayeeName: String = "", shopType: String = "") {
        val name = shopName.trim(); if (name.isBlank()) return
        viewModelScope.launch {
            val ex = sellerProfile.value; val sid = ex?.shopId ?: "MCH${Random.nextInt(1000, 9999)}"
            val vpa = upiVpa.trim().ifBlank { ex?.upiVpa.orEmpty() }; val pay = upiPayeeName.trim().ifBlank { ex?.upiPayeeName.orEmpty().ifBlank { name } }
            dao.saveSellerProfile(SellerProfileEntity(1, sid, name, area.ifBlank { "Mecheri" }, ex?.pinHash, ex?.createdAt ?: System.currentTimeMillis(), vpa, pay, ex?.upiStaticRaw.orEmpty(), ex?.strictStockMode ?: false, shopType.trim().ifBlank { ex?.shopType ?: "PRODUCE" }, ex?.openingCashFloatPaise ?: 0L, ex?.lastOrderSeq ?: 0, ex?.lastBackupEpochMs ?: 0L))
            dao.initializeAllHiddenForSeller(); _statusMessage.value = "Shop '$name' saved."
        }
    }
    fun setPosItemAllTiers(slotId: String, productId: Int, lines: List<com.mecheri636.offline.ui.screens.PosTierBatchLine>) = viewModelScope.launch {
        val prod = rawSellerCatalog.value.firstOrNull { it.productId == productId } ?: return@launch
        val pt = EmojiVisualCodec.decode(prod.varietyTag, prod.stockQtyMilli)
        val isTracked = pt.hasTrackedTierStock || prod.stockQtyMilli > 0L || prod.stockStatus == 0
        val now = System.currentTimeMillis()
        var anyCapped = false
        lines.forEach { ln ->
            val cleanTier = if (ln.tierKey in EmojiVisualCodec.SLOT_KEYS) ln.tierKey else "A"
            val tag = if (cleanTier != "A") "@T:$cleanTier" else ""
            val existing = dao.findPosDraftRow(slotId, productId, tag)
            val desiredQty = ln.qtyMilli.coerceAtLeast(0L)
            if (desiredQty <= 0L) {
                if (existing != null) dao.deletePosDraftById(existing.id)
            } else {
                val tierAvail = prod.stockStatus > 0 && EmojiVisualCodec.isTierAvail(pt, cleanTier)
                val tierStock = if (!tierAvail) 0L else EmojiVisualCodec.tierStockMilli(pt, cleanTier, prod.stockQtyMilli)
                val otherSlotReserved = allPosDrafts.value.filter { r ->
                    r.productId == productId && r.slotId != slotId &&
                        (if (r.customLabel.startsWith("@T:")) r.customLabel.removePrefix("@T:").take(1) else "A") == cleanTier
                }.sumOf { it.qtyMilli }
                val maxAllowed = (tierStock - otherSlotReserved).coerceAtLeast(0L)
                val finalQty = if (isTracked) {
                    if (maxAllowed <= 0L) { anyCapped = true; 0L }
                    else if (desiredQty > maxAllowed) { anyCapped = true; maxAllowed }
                    else desiredQty
                } else desiredQty
                if (finalQty <= 0L) {
                    if (existing != null) dao.deletePosDraftById(existing.id)
                } else {
                    val finalOv = if (finalQty == desiredQty && ln.overrideLineTotalPaise != null) {
                        ln.overrideLineTotalPaise
                    } else {
                        val effU = EmojiVisualCodec.unitPriceWithBulkPaise(prod.pricePaise, pt, cleanTier, finalQty, prod.bulkMinQtyMilli, prod.bulkPricePaise).first
                        val autoP = SellerOperationsEngine.computeLinePaise(finalQty, effU)
                        val baseP = SellerOperationsEngine.computeLinePaise(finalQty, prod.pricePaise)
                        if (autoP != baseP) autoP else null
                    }
                    if (existing != null) dao.updatePosDraftRow(existing.id, finalQty, prod.pricePaise, finalOv, now)
                    else dao.upsertPosDraft(PosDraftEntity(slotId = slotId, productId = productId, customLabel = tag, qtyMilli = finalQty, unitPricePaise = prod.pricePaise, overrideLineTotalPaise = finalOv, updatedAt = now))
                }
            }
        }
        if (anyCapped) {
            PosSoundFeedback.beepError()
            _statusMessage.value = "Adjusted to max available tier stock across POS slots"
        }
    }

    fun addOrUpdatePosItem(slotId: String, productId: Int, qtyMilli: Long, overrideLineTotalPaise: Long?, tierKey: String = "A", mergeAdd: Boolean = false) = viewModelScope.launch {
        if (qtyMilli <= 0L && overrideLineTotalPaise == null && !mergeAdd) return@launch
        val prod = rawSellerCatalog.value.firstOrNull { it.productId == productId } ?: return@launch
        val cleanTier = if (tierKey in EmojiVisualCodec.SLOT_KEYS) tierKey else "A"
        val tag = if (cleanTier != "A") "@T:$cleanTier" else ""
        val existing = dao.findPosDraftRow(slotId, productId, tag)
        val desiredQty = if (mergeAdd && existing != null) existing.qtyMilli + qtyMilli else qtyMilli
        if (desiredQty <= 0L) {
            if (existing != null) dao.deletePosDraftById(existing.id)
            return@launch
        }
        val pt = EmojiVisualCodec.decode(prod.varietyTag, prod.stockQtyMilli)
        val isTracked = pt.hasTrackedTierStock || prod.stockQtyMilli > 0L || prod.stockStatus == 0
        val tierAvail = prod.stockStatus > 0 && EmojiVisualCodec.isTierAvail(pt, cleanTier)
        val tierStock = if (!tierAvail) 0L else EmojiVisualCodec.tierStockMilli(pt, cleanTier, prod.stockQtyMilli)
        val otherReserved = allPosDrafts.value.filter { r ->
            r.productId == productId && r.id != (existing?.id ?: -1L) &&
                (if (r.customLabel.startsWith("@T:")) r.customLabel.removePrefix("@T:").take(1) else "A") == cleanTier
        }.sumOf { it.qtyMilli }
        val maxAllowed = (tierStock - otherReserved).coerceAtLeast(0L)
        val finalQty = if (isTracked) {
            if (maxAllowed <= 0L) {
                PosSoundFeedback.beepError()
                _statusMessage.value = "Out of stock — Tier $cleanTier has 0 left across POS slots"
                return@launch
            }
            if (desiredQty > maxAllowed) {
                PosSoundFeedback.beepError()
                _statusMessage.value = "Max Tier $cleanTier stock reached (${CatalogFilterEngine.formatQty(maxAllowed, prod.unit)})"
                maxAllowed
            } else desiredQty
        } else desiredQty
        val finalOverride = if (finalQty == desiredQty && overrideLineTotalPaise != null && !mergeAdd) {
            overrideLineTotalPaise
        } else {
            val effU = EmojiVisualCodec.unitPriceWithBulkPaise(prod.pricePaise, pt, cleanTier, finalQty, prod.bulkMinQtyMilli, prod.bulkPricePaise).first
            val autoP = SellerOperationsEngine.computeLinePaise(finalQty, effU)
            val baseP = SellerOperationsEngine.computeLinePaise(finalQty, prod.pricePaise)
            if (autoP != baseP) autoP else null
        }
        val now = System.currentTimeMillis()
        if (existing != null) {
            dao.updatePosDraftRow(existing.id, finalQty, prod.pricePaise, finalOverride, now)
        } else {
            dao.upsertPosDraft(PosDraftEntity(slotId = slotId, productId = productId, customLabel = tag, qtyMilli = finalQty, unitPricePaise = prod.pricePaise, overrideLineTotalPaise = finalOverride, updatedAt = now))
        }
    }
    fun addPosMiscItem(slotId: String, label: String, amountPaise: Long) = viewModelScope.launch {
        if (amountPaise <= 0L) return@launch
        dao.upsertPosDraft(PosDraftEntity(slotId = slotId, productId = 0, customLabel = label.take(24), qtyMilli = 1000L, unitPricePaise = amountPaise, overrideLineTotalPaise = amountPaise, updatedAt = System.currentTimeMillis()))
    }
    fun removePosDraftRow(id: Long) = viewModelScope.launch { dao.deletePosDraftById(id) }
    fun clearPosDraftSlot(slotId: String) = viewModelScope.launch { dao.clearPosDraftSlot(slotId) }
    fun handleScannedPosBarcode(rawCode: String, slotId: String = _activePosSlot.value) {
        val parsed = ScaleBarcodeParser.parse(rawCode, rawSellerCatalog.value)
        if (parsed == null) {
            PosSoundFeedback.beepError()
            _statusMessage.value = "Unrecognized or invalid barcode: ${rawCode.take(18)}"
            return
        }
        val prod = rawSellerCatalog.value.firstOrNull { it.productId == parsed.productId }
        addOrUpdatePosItem(slotId, parsed.productId, parsed.qtyMilli, parsed.targetPaise, "A", parsed.targetPaise == null)
        PosSoundFeedback.beepAdd()
        val nm = prod?.nameEn ?: "#${parsed.productId}"
        _statusMessage.value = "Scanned $nm (${CatalogFilterEngine.formatQty(parsed.qtyMilli, prod?.unit ?: "kg")})"
    }
    fun repeatLastBillForCustomer(slotId: String, customerId: Long, buyerAlias: String) = viewModelScope.launch {
        val items = withContext(Dispatchers.IO) {
            if (customerId > 0L) dao.getLastOrderItemsForCustomer(customerId)
            else dao.getLastOrderItemsForBuyerAlias(buyerAlias)
        }
        val valid = items.filter { it.productId > 0 && it.qtyMilli > 0L }
        if (valid.isEmpty()) {
            _statusMessage.value = "No previous bill found for $buyerAlias"
            return@launch
        }
        valid.forEach { li ->
            val tk = TierStockSyncHelper.extractTierKey(li.productNameSnapshot)
            addOrUpdatePosItem(slotId, li.productId, li.qtyMilli, null, tk, true)
        }
        PosSoundFeedback.beepAdd()
        _statusMessage.value = "Loaded ${valid.size} items from ${buyerAlias}'s last bill"
    }
    fun buildFilteredExplorerCsvBytes(filteredOrders: List<SellerOrderEntity>): ByteArray {
        val ownerName = _cashierRoster.value.firstOrNull()?.first ?: "Owner"
        val (headers, rows) = OfflineBiInsightsEngine.buildMasterTransactionCsvTable(filteredOrders, reportStaffLines.value, customerUdhaar.value, ownerName)
        return OfflineExportEngine.buildUtf8BomCsvBytes(headers, rows)
    }
    fun addUdhaarCustomerImmediate(alias: String, area: String, onCreated: (Long) -> Unit) = viewModelScope.launch {
        val clean = alias.trim(); if (clean.isBlank()) return@launch
        val id = dao.upsertCustomerUdhaar(CustomerUdhaarEntity(alias = clean, areaNote = area.trim(), balancePaise = 0L, riskTag = "NORMAL", updatedAt = System.currentTimeMillis()))
        onCreated(id)
    }
    fun completePosCheckout(slotId: String, payMode: String, cashPaise: Long, upiPaise: Long, customerId: Long, utrLast4: String, eveningActive: Boolean) = viewModelScope.launch {
        val prof = sellerProfile.value ?: return@launch; val rows = dao.getPosDraftsForSlotOnce(slotId); if (rows.isEmpty()) return@launch
        val now = System.currentTimeMillis(); if (now > prefs.getLong("last_order_epoch_ms", 0L)) prefs.edit().putLong("last_order_epoch_ms", now).apply()
        val cfg = _featureConfig.value; val eveOn = eveningActive && cfg.eveningModeEnabled; val evePct = cfg.eveningDiscountPercent.coerceIn(1, 90); var eveApplied = false
        val catMap = rawSellerCatalog.value.associateBy { it.productId }
        val lineItems = rows.mapNotNull { r ->
            val rawLine = r.overrideLineTotalPaise ?: SellerOperationsEngine.computeLinePaise(r.qtyMilli, r.unitPricePaise)
            val isPerish = r.productId > 0 && eveOn && (catMap[r.productId]?.isPerishable == true) && r.overrideLineTotalPaise == null
            if (isPerish) eveApplied = true
            val lineTotal = if (isPerish) AccountingMath.applyEveningDiscountPaise(rawLine, evePct) else rawLine
            val tKey = if (r.productId > 0 && r.customLabel.startsWith("@T:")) r.customLabel.removePrefix("@T:").take(1) else "A"
            val snapNm = if (r.productId > 0) "${catMap[r.productId]?.nameEn ?: "Item"} [T:$tKey]" else r.customLabel.ifBlank { "Misc" }
            if (lineTotal <= 0L && r.qtyMilli <= 0L) null else SellerOrderItemEntity(0L, 0L, r.productId, r.qtyMilli, r.unitPricePaise, lineTotal, snapNm, if (r.productId > 0) (catMap[r.productId]?.costPricePaise ?: 0L) else 0L, false, 0L)
        }
        if (lineItems.isEmpty()) return@launch
        val totalP = lineItems.sumOf { it.lineTotalPaise }
        val cogsP = lineItems.sumOf { if (it.productId > 0) SellerOperationsEngine.computeLinePaise(it.qtyMilli, it.unitCogsPaise) else 0L }
        val nextSeq = maxOf(prof.lastOrderSeq, dao.getTotalOrderCount()) + 1; val code = "ORD%04d".format(nextSeq)
        val effCashP = if (payMode == "CASH") cashPaise.coerceAtLeast(totalP) else cashPaise
        val collP = when (payMode) { "UDHAAR" -> 0L; "SPLIT" -> cashPaise + upiPaise; "CASH" -> effCashP; else -> totalP }
        val order = SellerOrderEntity(receiptCode = code, buyerAlias = if (customerId > 0L) "UDH#$customerId" else "WALKIN", totalPaise = totalP, cogsPaise = cogsP, itemCount = lineItems.size, createdAt = now, originalTotalPaise = totalP, collectedPaise = collP, cashPaise = effCashP, upiPaise = if (payMode == "UPI") totalP else upiPaise, variancePaise = (totalP - collP).coerceAtLeast(0L), varianceReason = if (payMode == "UDHAAR") "UDHAAR_DUE" else "EXACT", paymentStatus = if (payMode == "UDHAAR") "PENDING_PAYMENT" else "PAID", paymentMode = payMode, utrNote = buildString { if (utrLast4.isNotBlank()) append(utrLast4.trim()); if (eveApplied) append(" [Eve -${evePct}%]"); append(" [Staff: ${_activeCashier.value}]") }.trim(), cartNonce = "POS_${slotId}_${now}", orderStatus = "COMPLETED", utrLast4 = utrLast4, customerId = customerId)
        dao.commitSaleAtomically(order, lineItems, now)
        dao.updateLastOrderSeq(nextSeq); dao.insertAuditLog(AuditLogEntity(actionType = "SALE", refId = code, summary = if (eveApplied) "POS/$payMode Eve-${evePct}%" else "POS/$payMode", deltaPaise = collP, createdAt = now)); refreshSuggestionScores()
        if (payMode == "UDHAAR" && customerId > 0L) customerUdhaar.value.firstOrNull { it.customerId == customerId }?.let { ex -> dao.upsertCustomerUdhaar(ex.copy(balancePaise = ex.balancePaise + totalP, updatedAt = now)) }
        dao.clearPosDraftSlot(slotId); PosSoundFeedback.beepPaid(); _statusMessage.value = "Bill $code saved (${CatalogFilterEngine.formatRs(totalP)})"
    }
    fun updateShopUpi(upiVpa: String, payeeName: String) {
        val ex = sellerProfile.value ?: return; val vpa = upiVpa.trim()
        if (vpa.isNotBlank() && runCatching { QrFirewall.buildDynamicUpiQr(vpa, payeeName.ifBlank { ex.shopName }, 100L, "T") }.isFailure) { _statusMessage.value = "Invalid UPI ID (e.g. name@bank)"; return }
        viewModelScope.launch { val now = System.currentTimeMillis(); dao.saveSellerProfile(ex.copy(upiVpa = vpa, upiPayeeName = payeeName.trim().ifBlank { ex.shopName })); dao.insertAuditLog(AuditLogEntity(actionType = "UPI_UPDATE", refId = ex.shopId, summary = vpa.ifBlank { "CLEARED" }, createdAt = now)); _statusMessage.value = if (vpa.isBlank()) "Shop UPI cleared." else "UPI saved: $vpa" }
    }
    fun setSellerItemEnabled(id: Int, en: Boolean) = viewModelScope.launch { dao.setSellerItemEnabled(id, en, System.currentTimeMillis()) }
    fun setCategoryEnabledForSeller(cat: String, en: Boolean) = viewModelScope.launch { dao.setCategoryEnabledForSeller(cat, en, System.currentTimeMillis()) }
    fun updateSellerItemFull(id: Int, pr: Double, co: Double, gr: String, st: Int, qty: Double, bMin: Double = 0.0, bPr: Double = 0.0, vTag: String = "", wasteMoves: List<Pair<String, Long>> = emptyList()) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        val lossP = dao.saveSellerItemWithLedgerAndWasteAtomically(
            productId = id,
            pricePaise = AccountingMath.safeRsToPaise(pr),
            costPricePaise = AccountingMath.safeRsToPaise(co),
            grade = gr,
            stockStatus = st,
            stockQtyMilli = AccountingMath.safeQtyToMilli(qty),
            bulkMinQtyMilli = AccountingMath.safeQtyToMilli(bMin),
            bulkPricePaise = AccountingMath.safeRsToPaise(bPr),
            varietyTag = vTag.trim().take(640),
            wasteMoves = wasteMoves,
            now = now
        )
        if (wasteMoves.isNotEmpty()) {
            val totWM = wasteMoves.sumOf { it.second }
            _statusMessage.value = if (lossP > 0L) "Saved • Waste logged (−${CatalogFilterEngine.formatRs(lossP)})"
            else "Saved • Waste ${CatalogFilterEngine.formatQty(totWM, "kg")} logged (set Cost ₹ for ₹ loss)"
        }
    }
    private fun legacyCatalogItemToVariantSpecs(item: CatalogDisplayItem): List<ProductVariantSpec> {
        val pt = EmojiVisualCodec.decode(item.varietyTag, item.stockQtyMilli)
        val sub = com.mecheri636.offline.domain.VariantSubType.STANDARD
        if (pt.isV2) {
            val activeKeys = EmojiVisualCodec.activeSlotKeys(pt)
            return activeKeys.mapIndexedNotNull { idx, k ->
                val price = EmojiVisualCodec.slotBasePricePaise(item.pricePaise, pt, k)
                if (price <= 0L) return@mapIndexedNotNull null
                val u = EmojiVisualCodec.slotUnitFor(pt, k, item.unit)
                val (mode, measure, netMilli) = VariantMigrationAndStockHelper.inferPackModeAndMeasure(u)
                val lbl = EmojiVisualCodec.slotLabelFor(pt, k).trim()
                val stk = if (pt.hasTrackedTierStock) EmojiVisualCodec.tierStockMilli(pt, k, 0L) else 0L
                val tracked = pt.hasTrackedTierStock || stk > 0L
                val avail = EmojiVisualCodec.isTierAvail(pt, k) && item.stockStatus > 0
                ProductVariantSpec(
                    variantCode = idx + 1,
                    productId = item.productId,
                    subType = sub,
                    brandName = lbl.ifBlank { pt.variety.trim() },
                    variantStyle = if (lbl.isNotBlank() && pt.variety.isNotBlank() && !lbl.equals(pt.variety, true)) pt.variety.trim() else "",
                    packMode = mode,
                    measure = measure,
                    unitNetMilli = netMilli,
                    packCount = 1,
                    sellingPricePaise = price,
                    costPricePaise = item.costPricePaise.coerceAtLeast(0L),
                    stockTracked = tracked,
                    stockQtyMilli = if (tracked) stk.coerceAtLeast(0L) else 0L,
                    isAvailable = avail,
                    sortOrder = idx + 1
                )
            }
        }
        if (item.pricePaise <= 0L) return emptyList()
        val (mode, measure, netMilli) = VariantMigrationAndStockHelper.inferPackModeAndMeasure(item.unit)
        val tracked = pt.hasTrackedTierStock || item.stockQtyMilli > 0L
        val avail = item.stockStatus > 0 && (!tracked || item.stockQtyMilli > 0L)
        return listOf(
            ProductVariantSpec(
                variantCode = 1,
                productId = item.productId,
                subType = sub,
                brandName = pt.variety.trim(),
                variantStyle = "",
                packMode = mode,
                measure = measure,
                unitNetMilli = netMilli,
                packCount = 1,
                sellingPricePaise = item.pricePaise.coerceAtLeast(0L),
                costPricePaise = item.costPricePaise.coerceAtLeast(0L),
                stockTracked = tracked,
                stockQtyMilli = if (tracked) item.stockQtyMilli.coerceAtLeast(0L) else 0L,
                isAvailable = avail,
                sortOrder = 1
            )
        )
    }

    private fun buildUnifiedActiveSellerSpecs(
        overrideVariants: List<SellerProductVariantEntity>? = null,
        overrideCatalog: List<CatalogDisplayItem>? = null
    ): Pair<Boolean, List<ProductVariantSpec>> {
        val cat = overrideCatalog ?: rawSellerCatalog.value
        val enabledCat = cat.filter { it.isEnabledInShop }
        val enabledIds = enabledCat.map { it.productId }.toSet()
        val rawVars = overrideVariants ?: allSellerVariants.value
        val activeVars = if (cat.isNotEmpty()) rawVars.filter { it.productId in enabledIds } else rawVars
        val explicitSpecs = activeVars.map { VariantMigrationAndStockHelper.toSpec(it) }
        val explicitByPid = explicitSpecs.groupBy { it.productId }
        val mergedExtras = mutableListOf<ProductVariantSpec>()

        enabledCat.forEach { item ->
            val existing = explicitByPid[item.productId].orEmpty()
            if (existing.isEmpty()) {
                if (item.pricePaise > 0L) {
                    mergedExtras.addAll(legacyCatalogItemToVariantSpecs(item))
                }
            } else {
                // Keep any seller-entered Option 1..10 V2 slots alongside Brands & Sizes without duplicating
                val pt = EmojiVisualCodec.decode(item.varietyTag, item.stockQtyMilli)
                if (pt.isV2) {
                    val v2Specs = legacyCatalogItemToVariantSpecs(item)
                    var nextCode = (existing.maxOfOrNull { it.variantCode } ?: 0) + 1
                    v2Specs.forEach { ls ->
                        val isDup = existing.any { ex ->
                            ex.packMode == ls.packMode &&
                                ex.measure == ls.measure &&
                                ex.unitNetMilli == ls.unitNetMilli &&
                                ex.packCount == ls.packCount &&
                                ex.brandName.trim().equals(ls.brandName.trim(), ignoreCase = true)
                        }
                        if (!isDup) {
                            mergedExtras.add(ls.copy(variantCode = nextCode, sortOrder = nextCode))
                            nextCode++
                        }
                    }
                }
            }
        }

        val combined = (explicitSpecs + mergedExtras).sortedWith { a, b ->
            val c = a.productId.compareTo(b.productId)
            if (c != 0) c else a.variantCode.compareTo(b.variantCode)
        }
        return (explicitSpecs.isNotEmpty()) to combined
    }

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    val sellerShopBoardQrFrames = combine(sellerProfile, rawSellerCatalog, dao.observeAllSellerVariants(), _sellerMobile, _indiaLangCode) { p, cat, vars, _, _ -> Triple(p, cat, vars) }.debounce(150L).map { (_, cat, vars) -> buildSellerShopBoardQrFrames(vars, cat) }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(2_000), emptyList())
    fun buildSellerShopBoardQrFrames(
        overrideVariants: List<SellerProductVariantEntity>? = null,
        overrideCatalog: List<CatalogDisplayItem>? = null
    ): List<String> {
        val p = sellerProfile.value ?: return emptyList()
        val (hasExplicitVariants, unifiedSpecs) = buildUnifiedActiveSellerSpecs(overrideVariants, overrideCatalog)
        if (hasExplicitVariants && unifiedSpecs.isNotEmpty()) {
            val board = VariantMatrixQrCodec.ShopBoardS2Payload(
                catalogVersion = MasterCatalogSeeder.CURRENT_CATALOG_VERSION,
                shopId = p.shopId,
                shopName = p.shopName,
                epochMinutes = System.currentTimeMillis() / 60000L,
                variants = unifiedSpecs,
                boardValidUntil = 0L,
                upiVpa = p.upiVpa,
                shopMobile = _sellerMobile.value,
                shopArea = p.shopArea,
                langCode = activeLangCode()
            )
            val s2Frames = VariantMatrixQrCodec.encodeShopS2(board)
            return if (s2Frames.size > 3) VariantMatrixQrCodec.encodeShopS2Fountain(board) else s2Frames
        }
        val cat = overrideCatalog ?: rawSellerCatalog.value
        val quotes = cat.filter { it.isEnabledInShop && it.pricePaise > 0L }.map { QrCodec.SellerItemQuote(it.productId, it.pricePaise, it.qualityGrade, it.stockStatus.coerceIn(0, 2), it.stockQtyMilli, it.bulkMinQtyMilli, it.bulkPricePaise, it.minOrderMilli, it.stepQtyMilli, it.varietyTag) }
        return QrCodec.encodeSellerBoardBinary(QrCodec.SellerBoardPayload(MasterCatalogSeeder.CURRENT_CATALOG_VERSION, p.shopId, p.shopName, System.currentTimeMillis() / 60000L, quotes, 0L, p.upiVpa, _sellerMobile.value, p.shopArea, activeLangCode()))
    }
    fun buildDynamicUpiQrForOrder(amtP: Long, note: String): String? = null
    fun handleScannedBuyerCartQr(qrText: String) = viewModelScope.launch {
        if (qrText.startsWith(VariantMatrixQrCodec.PREFIX_B2)) {
            handleScannedBuyerCartB2Qr(qrText)
            return@launch
        }
        try { val p = sellerProfile.value ?: run { _statusMessage.value = "Create Shop Name first."; return@launch }; val cart = QrCodec.decodeBuyerCart(qrText); activeCartNonce = cart.cartNonce; val base = SellerOperationsEngine.buildPackingChecklist(p.shopId, cart, dao.getAllMasterProducts().associateBy { it.productId }, dao.getAllSellerItems().associateBy { it.productId }, posReservedByProductTier.value); val matched = SellerOperationsEngine.matchUdhaarByMobile(cart.buyerMobile, customerUdhaar.value); _packingSummary.value = if (matched != null) base.copy(matchedCustomerId = matched.customerId, matchedUdhaarPaise = matched.balancePaise, matchedCustomerAlias = matched.alias) else base; _lastReceiptQr.value = null; if (matched != null && matched.balancePaise > 0L) _statusMessage.value = "Matched ${matched.alias} • Udhaar Due: ${CatalogFilterEngine.formatRs(matched.balancePaise)}" } catch (e: Exception) { _statusMessage.value = "Invalid Cart QR: ${e.message}" }
    }
    fun clearPackingSession() { _packingSummary.value = null; _lastReceiptQr.value = null; _lastReceiptQrFrames.value = emptyList(); activeCartNonce = "" }
    fun parkPackingSessionToPos() = viewModelScope.launch {
        val sum = _packingSummary.value ?: return@launch
        val activeLines = sum.lines.filter { it.status != LineStatus.SOLD_OUT_OR_HIDDEN && it.qtyMilli > 0L }
        if (activeLines.isEmpty()) { clearPackingSession(); return@launch }
        val used = allPosDrafts.value.map { it.slotId }.toSet()
        val slot = listOf("1", "2", "3").firstOrNull { it !in used }
        if (slot == null) {
            PosSoundFeedback.beepError()
            _statusMessage.value = "All 3 POS slots are busy — clear or bill a slot first."
            return@launch
        }
        val now = System.currentTimeMillis()
        activeLines.forEach { ln ->
            val tag = if (ln.tierKey in EmojiVisualCodec.SLOT_KEYS && ln.tierKey != "A") "@T:${ln.tierKey}" else ""
            dao.upsertPosDraft(PosDraftEntity(slotId = slot, productId = ln.productId, customLabel = tag, qtyMilli = ln.qtyMilli, unitPricePaise = ln.liveUnitPricePaise, overrideLineTotalPaise = ln.lineTotalPaise, updatedAt = now))
        }
        prefs.edit().putString("park_alias_$slot", sum.buyerAlias.ifBlank { "Order" }).apply()
        _activePosSlot.value = slot; clearPackingSession()
        _statusMessage.value = "Parked ${sum.buyerAlias.ifBlank { "Order" }} (${activeLines.size}) → Slot $slot"
    }
    fun parkedSlotAlias(slotId: String): String =
        prefs.getString("park_alias_$slotId", "").orEmpty()

    fun discardParkedSlot(slotId: String) = viewModelScope.launch {
        allPosDrafts.value.filter { it.slotId == slotId }.forEach { dao.deletePosDraftById(it.id) }
        prefs.edit().remove("park_alias_$slotId").apply()
        _statusMessage.value = "Cleared parked Slot $slotId"
    }

    fun resumeParkedSlotToPacking(slotId: String) = viewModelScope.launch {
        val drafts = allPosDrafts.value.filter { it.slotId == slotId && it.productId > 0 && it.qtyMilli > 0L }
        if (drafts.isEmpty()) { prefs.edit().remove("park_alias_$slotId").apply(); return@launch }
        val masterMap = dao.getAllMasterProducts().associateBy { it.productId }
        val sellerMap = dao.getAllSellerItems().associateBy { it.productId }
        val otherRes = AccountingMath.aggregateReservedByProductTier(
            allPosDrafts.value.filter { it.slotId != slotId }.map { r ->
                val tk = if (r.productId > 0 && r.customLabel.startsWith("@T:")) r.customLabel.removePrefix("@T:").take(1) else "A"
                Triple(r.productId, tk, r.qtyMilli)
            }
        )
        val lines = drafts.mapNotNull { d ->
            val master = masterMap[d.productId] ?: return@mapNotNull null
            val si = sellerMap[d.productId]
            val g = if (d.customLabel.startsWith("@T:")) d.customLabel.removePrefix("@T:").take(1) else "A"
            val pt = EmojiVisualCodec.decode(si?.varietyTag.orEmpty(), si?.stockQtyMilli ?: 0L)
            val slotUnit = EmojiVisualCodec.slotUnitFor(pt, g, master.defaultUnit)
            val isFixed = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.isFixedPackUnit(slotUnit)
            val reqQ = if (isFixed) com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.sanitizeQtyMilliForUnit(d.qtyMilli, slotUnit) else d.qtyMilli
            val enabled = si != null && si.isEnabled && si.stockStatus > 0 && EmojiVisualCodec.isTierAvail(pt, g)
            val isTracked = pt.hasTrackedTierStock || (si?.stockQtyMilli ?: 0L) > 0L
            val rawCap = if (si == null) 0L else EmojiVisualCodec.tierStockMilli(pt, g, si.stockQtyMilli)
            val stockCap = if (!isTracked) reqQ else (rawCap - (otherRes[d.productId to g] ?: 0L)).coerceAtLeast(0L)
            val clampedRaw = when { !enabled -> 0L; !isTracked -> reqQ; stockCap <= 0L -> 0L; reqQ > stockCap -> stockCap; else -> reqQ }
            val clampedQty = if (isFixed && clampedRaw > 0L) (clampedRaw / 1000L) * 1000L else clampedRaw
            val status = when { !enabled || clampedQty <= 0L -> LineStatus.SOLD_OUT_OR_HIDDEN; clampedQty < reqQ -> LineStatus.PARTIAL_CLAMPED; else -> LineStatus.OK }
            val uPrice = if (d.unitPricePaise > 0L) d.unitPricePaise else (si?.pricePaise ?: 0L)
            val lineTotal = if (status == LineStatus.SOLD_OUT_OR_HIDDEN) 0L else SellerOperationsEngine.computeLinePaise(clampedQty, uPrice)
            val effCost = if (si != null) SellerOperationsEngine.effectiveSlotCostPaise(si.costPricePaise, slotUnit, master.defaultUnit) else 0L
            val lineCogs = if (status == LineStatus.SOLD_OUT_OR_HIDDEN) 0L else SellerOperationsEngine.computeLinePaise(clampedQty, effCost)
            val gTag = if (g != "A") " [T:$g]" else ""
            CounterPackingLine(master.productId, master.nameEn + gTag, master.nameTa + gTag, slotUnit, clampedQty, uPrice, lineTotal, lineCogs, status, reqQ, stockCap, false, tierKey = g)
        }
        val alias = parkedSlotAlias(slotId).ifBlank { "Slot $slotId" }
        drafts.forEach { dao.deletePosDraftById(it.id) }
        prefs.edit().remove("park_alias_$slotId").apply()
        _lastReceiptQr.value = null; _lastReceiptQrFrames.value = emptyList()
        _packingSummary.value = CounterPackingSummary(
            isWrongShop = false, buyerAlias = alias, lines = lines,
            activeBillPaise = lines.sumOf { it.lineTotalPaise }, totalCogsPaise = lines.sumOf { it.lineCogsPaise },
            unavailableCount = lines.count { it.status == LineStatus.SOLD_OUT_OR_HIDDEN },
            clampedCount = lines.count { it.status == LineStatus.PARTIAL_CLAMPED },
            buyerMobile = "", buyerArea = "", buyerLangCode = activeLangCode()
        )
        _statusMessage.value = "Resumed $alias (${lines.size})"
    }
    fun confirmCounterOrderPacked(collectedRs: Double? = null, payMode: String = "CASH", cashRs: Double? = null, upiRs: Double? = null, varReason: String = "EXACT", utr: String = "") {
        val sum = _packingSummary.value ?: return; val p = sellerProfile.value ?: return; if (sum.isWrongShop || sum.activeBillPaise <= 0L) return
        viewModelScope.launch {
            val now = System.currentTimeMillis(); val nextSeq = maxOf(p.lastOrderSeq, dao.getTotalOrderCount()) + 1; val code = "ORD%04d".format(nextSeq)
            val lines = sum.lines.filter { it.status != LineStatus.SOLD_OUT_OR_HIDDEN && it.qtyMilli > 0L }; val orig = sum.activeBillPaise; var cashP = 0L; var upiP = 0L
            var collP = collectedRs?.let { (it * 100.0).roundToLong().coerceAtLeast(0L) } ?: orig
            when (payMode) { "UPI" -> upiP = collP; "SPLIT" -> { cashP = ((cashRs ?: 0.0) * 100).roundToLong().coerceAtLeast(0L); upiP = ((upiRs ?: 0.0) * 100).roundToLong().coerceAtLeast(0L); if (cashP + upiP > 0L) collP = cashP + upiP else cashP = collP }; "UDHAAR" -> collP = 0L; else -> cashP = collP }
            val varP = orig - collP; val rsn = when { payMode == "UDHAAR" -> "UDHAAR_DUE"; varP == 0L -> "EXACT"; varP < 0L -> "OVERPAID"; varReason == "EXACT" -> "ROUND_OFF"; else -> varReason }
            val pStat = when (rsn) { "UDHAAR_DUE" -> "PENDING_PAYMENT"; "FAKE_UPI" -> "UPI_PENDING"; else -> "PAID" }; val sMap = dao.getAllSellerItems().associateBy { it.productId }
            val cid = if (rsn == "UDHAAR_DUE") sum.matchedCustomerId else 0L
            val ord = SellerOrderEntity(receiptCode = code, buyerAlias = sum.buyerAlias, totalPaise = orig, cogsPaise = sum.totalCogsPaise, itemCount = lines.size, createdAt = now, originalTotalPaise = orig, collectedPaise = collP, cashPaise = cashP, upiPaise = upiP, variancePaise = varP, varianceReason = rsn, paymentStatus = pStat, paymentMode = payMode, utrNote = utr.trim().take(40), cartNonce = activeCartNonce, customerId = cid)
            val items = lines.map { SellerOrderItemEntity(0L, 0L, it.productId, it.qtyMilli, it.liveUnitPricePaise, it.lineTotalPaise, it.nameEn, sMap[it.productId]?.costPricePaise ?: 0L, it.isFreebie, 0L) }
            if (dao.commitSaleAtomically(ord, items, now) == -1L) { _statusMessage.value = "Duplicate Cart QR!"; return@launch }
            val dueAdded = if (rsn == "UDHAAR_DUE") varP.coerceAtLeast(0L) else 0L
            if (cid > 0L && dueAdded > 0L) dao.applySignedUdhaarDelta(cid, dueAdded, now)
            val postUdhaar = (sum.matchedUdhaarPaise + dueAdded).coerceAtLeast(0L)
            dao.updateLastOrderSeq(nextSeq); dao.insertAuditLog(AuditLogEntity(actionType = "SALE", refId = code, summary = "$payMode/$rsn", deltaPaise = collP, createdAt = now))
            refreshSuggestionScores()
            val rHash = "%08X".format(java.util.zip.CRC32().apply { update("$code|$orig|$collP|$payMode".toByteArray()) }.value)
            val rFrames = QrCodec.encodeReceiptBinary(QrCodec.ReceiptPayload(p.shopId, code, now / 60000L, orig, lines.map { QrCodec.ReceiptLine(it.productId, it.qtyMilli, it.liveUnitPricePaise) }, orig, collP, rsn, payMode, p.shopName, postUdhaar, rHash)); _lastReceiptQrFrames.value = rFrames; _lastReceiptQr.value = rFrames.firstOrNull()
            _statusMessage.value = "Order $code saved (${CatalogFilterEngine.formatRs(collP)})"
        }
    }
    fun recordStockInward(id: Int, qty: Double, costRs: Double, note: String) = viewModelScope.launch { val now = System.currentTimeMillis(); val m = AccountingMath.safeQtyToMilli(qty); val c = AccountingMath.safeRsToPaise(costRs); if (m <= 0L) return@launch; dao.batchStockInwardAtomically(listOf(StockInwardInput(id, m, c, note)), now); dao.insertAuditLog(AuditLogEntity(actionType = "INWARD", refId = "#$id", summary = "+$qty @ ₹$costRs", deltaPaise = -SellerOperationsEngine.computeLinePaise(m, c), createdAt = now)); _statusMessage.value = "Stock inward saved (4-tier synced)." }
    fun recordExpense(type: String, amtRs: Double, note: String, isCash: Boolean = true) = viewModelScope.launch { val p = AccountingMath.safeRsToPaise(amtRs); if (p <= 0L) return@launch; val now = System.currentTimeMillis(); dao.insertExpense(SellerExpenseEntity(expenseType = type, amountPaise = p, note = note, createdAt = now)); dao.insertShopExpense(ShopExpenseEntity(epochMs = now, category = type, note = note, amountPaise = p, isCash = isCash)); dao.insertAuditLog(AuditLogEntity(actionType = "EXPENSE", refId = type, summary = note.ifBlank { type }, deltaPaise = -p, createdAt = now)); _statusMessage.value = "Expense saved: ${CatalogFilterEngine.formatRs(p)}" }
    fun recordWaste(id: Int, qty: Double, lossRs: Double, reason: String) = viewModelScope.launch { val now = System.currentTimeMillis(); val m = AccountingMath.safeQtyToMilli(qty); val p = AccountingMath.safeRsToPaise(lossRs); if (m <= 0L && p <= 0L) return@launch; val actualLoss = dao.batchWasteLogAtomically(listOf(WasteLogInput(id, m, p, reason.ifBlank { "Spoiled" })), now); dao.insertAuditLog(AuditLogEntity(actionType = "WASTE", refId = "#$id", summary = reason.ifBlank { "Spoiled" }, deltaPaise = -actualLoss, createdAt = now)); _statusMessage.value = if (actualLoss > 0L) "Waste logged (−${CatalogFilterEngine.formatRs(actualLoss)})" else "Waste qty logged (set Cost ₹ for ₹ loss)" }
    fun upsertUdhaarCustomer(alias: String, area: String, deltaRs: Double, risk: String = "NORMAL", ex: CustomerUdhaarEntity? = null) { val clean = alias.trim(); if (clean.isBlank()) return; viewModelScope.launch { val now = System.currentTimeMillis(); val dP = (deltaRs * 100).roundToLong(); val bal = ((ex?.balancePaise ?: 0L) + dP).coerceAtLeast(0L); dao.upsertCustomerUdhaar(CustomerUdhaarEntity(ex?.customerId ?: 0L, clean, area.trim(), bal, risk, now, ex?.isArchived ?: false)); dao.insertAuditLog(AuditLogEntity(actionType = "UDHAAR", refId = clean, summary = "Bal ${CatalogFilterEngine.formatRs(bal)}", deltaPaise = dP, createdAt = now)); _statusMessage.value = "Udhaar: $clean (${CatalogFilterEngine.formatRs(bal)})" } }
    fun voidSellerOrder(orderId: Long) = viewModelScope.launch { val now = System.currentTimeMillis(); val voided = dao.voidOrderAtomically(orderId, now); if (voided != null) { PosSoundFeedback.beepError(); refreshSuggestionScores(); _statusMessage.value = "Order ${voided.receiptCode} VOIDED (stock & Udhaar reversed)." } else _statusMessage.value = "Order already voided or not found." }
    fun updateMorningRate(productId: Int, sellRs: Double, costRs: Double, outToday: Boolean) = viewModelScope.launch { val now = System.currentTimeMillis(); dao.updateMorningRate(productId, (sellRs * 100.0).roundToLong().coerceAtLeast(0L), (costRs * 100.0).roundToLong().coerceAtLeast(0L), if (outToday) 0 else 1, now); dao.insertAuditLog(AuditLogEntity(actionType = "MORNING_RATE", refId = "#$productId", summary = "Rate ₹$sellRs/₹$costRs", createdAt = now)); _statusMessage.value = "Rate updated (#$productId)" }
    fun recordCashZReportIst(openRs: Double, countedRs: Double, note: String = "") = viewModelScope.launch {
        val now = System.currentTimeMillis(); val (startMs, endMs) = AccountingMath.istDayBoundsMs(now)
        val openP = (openRs * 100.0).roundToLong().coerceAtLeast(0L); val cntP = (countedRs * 100.0).roundToLong().coerceAtLeast(0L)
        val cashIn = dao.sumCashSalesBetween(startMs, endMs); val expOut = dao.sumCashShopExpensesBetween(startMs, endMs); val voidCash = dao.sumVoidedCashBetween(startMs, endMs)
        val expP = (openP + cashIn - expOut).coerceAtLeast(0L); val diff = cntP - expP; val day = AccountingMath.istDayKey(now); dao.updateOpeningCashFloat(openP)
        val fullNote = if (voidCash > 0L) "${note.trim()} [VoidRef ${CatalogFilterEngine.formatRs(voidCash)}]".trim() else note.trim()
        dao.insertCashZReport(CashZReportEntity(dayKey = day, openingFloatPaise = openP, expectedCashPaise = expP, countedCashPaise = cntP, variancePaise = diff, note = fullNote, createdAt = now))
        dao.insertAuditLog(AuditLogEntity(actionType = "Z_REPORT", refId = day, summary = "Diff ${CatalogFilterEngine.formatRs(diff)}", deltaPaise = diff, createdAt = now)); _statusMessage.value = "IST Cash Z-Report saved ($day)"
    }
    fun saveDraft(k: String, json: String) = viewModelScope.launch { dao.saveDraft(DraftStateEntity(k, json, System.currentTimeMillis())) }
    fun loadDraft(k: String, onDone: (String?) -> Unit) = viewModelScope.launch { onDone(dao.getDraft(k)?.payloadJson) }
    fun clearDraft(k: String) = viewModelScope.launch { dao.clearDraft(k) }
    private fun activeBuyerShopKey(): String = _selectedBuyerShopId.value?.ifBlank { HOME_MARKET_SHOP_ID } ?: HOME_MARKET_SHOP_ID
    private fun clearBundleUndoSnapshot() { bundleUndoJob?.cancel(); bundleUndoJob = null; bundleUndoSnapshot = null; _bundleUndoLabel.value = null }
    fun selectBuyerShop(shopId: String?) { clearBundleUndoSnapshot(); _selectedBuyerShopId.value = shopId; if (shopId.isNullOrBlank()) prefs.edit().remove("last_shop_id").apply() else prefs.edit().putString("last_shop_id", shopId).apply() }
    fun handleScannedShopBoardQr(qrText: String) = viewModelScope.launch {
        if (qrText.startsWith(VariantMatrixQrCodec.PREFIX_S2D)) {
            handleScannedShopDailyDeltaS2D(qrText)
            return@launch
        }
        if (qrText.startsWith(VariantMatrixQrCodec.PREFIX_S2)) {
            handleScannedShopBoardS2(qrText)
            return@launch
        }
        try {
            val b = QrCodec.decodeSellerBoard(qrText); val now = System.currentTimeMillis()
            val prevShop = savedShops.value.firstOrNull { it.shopId == b.shopId }
            val lm = listOf(b.shopArea, b.shopMobile).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { prevShop?.shopLandmark.orEmpty() }
            dao.replaceShopCatalogSnapshot(BuyerSavedShopEntity(b.shopId, b.shopName, b.catalogVersion, now, lm, prevShop?.isFavorite ?: false, b.boardValidUntil, b.upiVpa), b.items.map { BuyerShopPriceEntity(b.shopId, it.productId, it.pricePaise, it.qualityGrade, it.stockStatus, it.stockQtyMilli, it.bulkMinQtyMilli, it.bulkPricePaise, it.minOrderMilli, it.stepQtyMilli, it.varietyTag) })
            val homeCart = dao.getCartForShopOnce(HOME_MARKET_SHOP_ID)
            if (homeCart.isNotEmpty()) {
                val pMap = b.items.associate { it.productId to it.pricePaise }
                val unitMap = b.items.mapNotNull { si ->
                    val pt = EmojiVisualCodec.decode(si.varietyTag, si.stockQtyMilli)
                    val slotAUnit = EmojiVisualCodec.slotUnitFor(pt, "A", "")
                    if (com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.isFixedPackUnit(slotAUnit)) {
                        val homeBase = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.canonicalBaseUnit(slotAUnit)
                        si.productId to (homeBase to slotAUnit)
                    } else null
                }.toMap()
                BuyerMultiTierCartStore.migrateShopTiers(getApplication(), HOME_MARKET_SHOP_ID, b.shopId, homeCart.map { it.productId }, unitMap)
                homeCart.forEach { hc ->
                    val uPair = unitMap[hc.productId]
                    val migratedQty = if (uPair != null) {
                        com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.convertQtyAcrossUnits(hc.qtyMilli, uPair.first, uPair.second)
                    } else hc.qtyMilli
                    dao.upsertCartItem(BuyerCartItemEntity(b.shopId, hc.productId, migratedQty, pMap[hc.productId] ?: 0L, now))
                }
                dao.clearShopCart(HOME_MARKET_SHOP_ID)
            }
            selectBuyerShop(b.shopId)
            _statusMessage.value = "Synced '${b.shopName}' (${b.items.size} items)"
        } catch (e: Exception) { _statusMessage.value = "Invalid Shop QR: ${e.message}" }
    }
    fun setBuyerCartMultiTier(productId: Int, tierMap: Map<String, Long>, basePricePaise: Long) {
        clearBundleUndoSnapshot()
        val sid = activeBuyerShopKey()
        val isHome = BuyerMultiTierCartStore.isHomeShop(sid)
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val prod = rawBuyerCatalog.value.firstOrNull { it.productId == productId }
            val cappedMap = LinkedHashMap<String, Long>()
            var wasCapped = false
            if (isHome) {
                val tot = tierMap.values.filter { it > 0L }.sum()
                if (tot > 0L) cappedMap["A"] = tot
            } else {
                EmojiVisualCodec.SLOT_KEYS.forEach { k ->
                    val req = (tierMap[k] ?: 0L).coerceAtLeast(0L)
                    if (req > 0L) {
                        val cap = BuyerMultiTierCartStore.capTierQty(prod, k, req, false)
                        if (cap < req) wasCapped = true
                        if (cap > 0L) cappedMap[k] = cap
                    }
                }
            }
            if (wasCapped) _statusMessage.value = "Adjusted to max available tier stock"
            val tot = BuyerMultiTierCartStore.saveTierMap(ctx, sid, productId, cappedMap)
            if (tot <= 0L) {
                BuyerMultiTierCartStore.clearProduct(ctx, sid, productId)
                dao.removeCartItem(sid, productId)
            } else {
                val firstK = cappedMap.keys.firstOrNull() ?: "A"
                val pt = prod?.let { EmojiVisualCodec.decode(it.varietyTag, it.stockQtyMilli) }
                val effP = if (!isHome && prod != null && pt != null) {
                    EmojiVisualCodec.unitPriceWithBulkPaise(
                        prod.pricePaise.takeIf { it > 0L } ?: basePricePaise,
                        pt, firstK, cappedMap[firstK] ?: tot, prod.bulkMinQtyMilli, prod.bulkPricePaise
                    ).first
                } else basePricePaise
                dao.upsertCartItem(BuyerCartItemEntity(sid, productId, tot, effP, System.currentTimeMillis()))
            }
        }
    }

    fun setBuyerCartQuantity(id: Int, qtyM: Long, priceP: Long) {
        clearBundleUndoSnapshot()
        val sid = activeBuyerShopKey()
        val isHome = BuyerMultiTierCartStore.isHomeShop(sid)
        viewModelScope.launch {
            if (qtyM <= 0L) {
                BuyerMultiTierCartStore.clearProduct(getApplication(), sid, id)
                dao.clearBuyerCartVariantsForProduct(sid, id)
                dao.removeCartItem(sid, id)
                return@launch
            }
            val ctx = getApplication<Application>()
            val existingSum = BuyerMultiTierCartStore.getExistingTotal(ctx, sid, id)
            val prod = rawBuyerCatalog.value.firstOrNull { it.productId == id }
            val finalQty = if (existingSum == qtyM) {
                qtyM
            } else {
                val curMap = BuyerMultiTierCartStore.getTierMap(ctx, sid, id, qtyM)
                val targetTier = if (curMap.size == 1) curMap.keys.first()
                else {
                    val pt = prod?.let { EmojiVisualCodec.decode(it.varietyTag, it.stockQtyMilli) }
                    if (pt != null) EmojiVisualCodec.firstAvailKey(pt) else "A"
                }
                val capped = BuyerMultiTierCartStore.capTierQty(prod, targetTier, qtyM, isHome)
                if (capped <= 0L) {
                    _statusMessage.value = "Out of stock — cannot add more"
                    return@launch
                }
                if (capped < qtyM) {
                    _statusMessage.value = "Capped at max available stock (${CatalogFilterEngine.formatQty(capped, prod?.unit ?: "kg")})"
                }
                BuyerMultiTierCartStore.saveTierMap(ctx, sid, id, mapOf(targetTier to capped))
            }
            if (finalQty <= 0L) {
                dao.clearBuyerCartVariantsForProduct(sid, id)
                dao.removeCartItem(sid, id)
            } else {
                val now = System.currentTimeMillis()
                dao.upsertCartItem(BuyerCartItemEntity(sid, id, finalQty, priceP, now))
                val shopVars = activeBuyerVariantsByProduct.value[id].orEmpty()
                if (shopVars.size == 1) {
                    val sv = shopVars.first()
                    val safeVQty = ProductVariantEngine.sanitizeQtyMilli(finalQty, VariantPackMode.fromCode(sv.packModeCode))
                    if (safeVQty > 0L) {
                        dao.upsertBuyerCartVariant(
                            BuyerCartVariantEntity(
                                shopId = sid,
                                productId = id,
                                variantCode = sv.variantCode,
                                qtyMilli = safeVQty,
                                snapshotPricePaise = sv.sellingPricePaise.takeIf { it > 0L } ?: priceP,
                                billingLockMode = VariantBillingLock.LOCK_QTY.name,
                                targetRupeesPaise = 0L,
                                addedAt = now
                            )
                        )
                    }
                }
            }
        }
    }
    private fun clearCartUndoSnapshot() { cartUndoJob?.cancel(); cartUndoJob = null; cartUndoSnapshot = null; cartUndoVariantSnapshot = emptyList(); _cartUndoLabel.value = null }
    fun clearActiveBuyerCart() {
        clearBundleUndoSnapshot()
        val sid = activeBuyerShopKey()
        val visible = activeBuyerCart.value
        viewModelScope.launch {
            val priorVars = dao.getBuyerCartVariantsOnce(sid)
            val prior = dao.getCartForShopOnce(sid).ifEmpty { visible }
            val tierSnap = BuyerMultiTierCartStore.snapshotShopTiers(getApplication(), sid)
            dao.clearBuyerCartVariantsForShop(sid)
            val keys = (prior.map { it.shopId } + sid + if (sid == HOME_MARKET_SHOP_ID) "" else sid).distinct()
            keys.forEach { dao.clearShopCart(it) }
            BuyerMultiTierCartStore.clearShop(getApplication(), sid)
            if (prior.isNotEmpty() || priorVars.isNotEmpty()) {
                cartUndoJob?.cancel(); cartUndoSnapshot = Triple(sid, prior, tierSnap); cartUndoVariantSnapshot = priorVars
                val cnt = maxOf(prior.size, priorVars.map { it.productId }.distinct().size)
                _cartUndoLabel.value = "Cleared $cnt items"
                _statusMessage.value = "Cart cleared ($cnt items)"
                cartUndoJob = viewModelScope.launch { delay(5000L); clearCartUndoSnapshot() }
            }
        }
    }
    fun undoLastCartAction() = viewModelScope.launch {
        val snap = cartUndoSnapshot ?: return@launch
        val varSnap = cartUndoVariantSnapshot
        clearCartUndoSnapshot()
        BuyerMultiTierCartStore.restoreShopTiers(getApplication(), snap.first, snap.third)
        dao.replaceShopCartSnapshot(snap.first, snap.second)
        dao.replaceBuyerCartVariantsSnapshot(snap.first, varSnap)
        val cnt = maxOf(snap.second.size, varSnap.map { it.productId }.distinct().size)
        _statusMessage.value = "Restored $cnt items"
    }
    fun applyRecipeBundle(bundle: RecipeBundleDef) = viewModelScope.launch {
        val sid = activeBuyerShopKey(); val now = System.currentTimeMillis(); val isHome = BuyerMultiTierCartStore.isHomeShop(sid)
        val prior = dao.getCartForShopOnce(sid); val catMap = rawBuyerCatalog.value.associateBy { it.productId }
        val tierSnap = BuyerMultiTierCartStore.snapshotShopTiers(getApplication(), sid)
        bundleUndoJob?.cancel(); bundleUndoSnapshot = Triple(sid, prior, tierSnap); _bundleUndoLabel.value = bundle.nameEn
        bundle.productIds.forEach { pid ->
            val prod = catMap[pid]
            val rawQ = prod?.defBundleMilli?.takeIf { it > 0L } ?: 250L
            val pt = prod?.let { EmojiVisualCodec.decode(it.varietyTag, it.stockQtyMilli) }
            val tKey = if (pt != null) EmojiVisualCodec.firstAvailKey(pt) else "A"
            val qty = BuyerMultiTierCartStore.capTierQty(prod, tKey, rawQ, isHome)
            if (qty > 0L) {
                BuyerMultiTierCartStore.saveTierMap(getApplication(), sid, pid, mapOf(tKey to qty))
                dao.upsertCartItem(BuyerCartItemEntity(sid, pid, qty, prod?.pricePaise ?: 0L, now))
            }
        }
        _statusMessage.value = "Added ${bundle.nameEn} (${bundle.productIds.size} items)"
        bundleUndoJob = viewModelScope.launch { delay(5000L); clearBundleUndoSnapshot() }
    }
    fun undoLastRecipeBundle() = viewModelScope.launch {
        val snap = bundleUndoSnapshot ?: return@launch
        clearBundleUndoSnapshot()
        BuyerMultiTierCartStore.restoreShopTiers(getApplication(), snap.first, snap.third)
        dao.replaceShopCartSnapshot(snap.first, snap.second)
        _statusMessage.value = "Bundle undone — previous cart restored."
    }
    fun updateBuyerProfile(alias: String, monthlyBudgetRs: Double) = viewModelScope.launch {
        val safe = BuyerRecipeAndTemplates.sanitizeBuyerAlias(alias)
        val budP = (monthlyBudgetRs * 100.0).roundToLong().coerceAtLeast(0L)
        dao.upsertBuyerProfile(BuyerProfileEntity(1, safe, budP, System.currentTimeMillis()))
        _statusMessage.value = "Buyer profile saved ($safe)"
    }
    fun saveCurrentCartAsTemplate(name: String) = viewModelScope.launch {
        val clean = name.trim().take(24); val cart = activeBuyerCart.value; if (clean.isBlank() || cart.isEmpty()) return@launch
        val updated = (_savedTemplates.value.filterNot { it.name.equals(clean, true) } + SavedShoppingTemplate(clean, cart.map { it.productId to it.qtyMilli })).takeLast(12)
        _savedTemplates.value = updated
        dao.saveDraft(DraftStateEntity("buyer_templates_v2", BuyerRecipeAndTemplates.encodeTemplates(updated), System.currentTimeMillis()))
        _statusMessage.value = "Saved template '$clean'"
    }
    fun applySavedTemplate(tpl: SavedShoppingTemplate) = viewModelScope.launch {
        clearBundleUndoSnapshot(); val sid = activeBuyerShopKey(); val now = System.currentTimeMillis()
        val catMap = rawBuyerCatalog.value.associateBy { it.productId }
        tpl.items.forEach { (pid, q) -> dao.upsertCartItem(BuyerCartItemEntity(sid, pid, q, catMap[pid]?.pricePaise ?: 0L, now)) }
        _statusMessage.value = "Loaded template '${tpl.name}' (${tpl.items.size} items)"
    }
    fun deleteSavedTemplate(name: String) = viewModelScope.launch {
        val updated = _savedTemplates.value.filterNot { it.name == name }; _savedTemplates.value = updated
        dao.saveDraft(DraftStateEntity("buyer_templates_v2", BuyerRecipeAndTemplates.encodeTemplates(updated), System.currentTimeMillis()))
    }
    fun toggleBuyerHiddenProduct(id: Int, hide: Boolean) = viewModelScope.launch { if (hide) { dao.hideProductForBuyer(BuyerHiddenProductEntity(id, System.currentTimeMillis())); _statusMessage.value = "Hidden • Tap 👁️ Hidden to restore anytime" } else { dao.unhideProductForBuyer(id); _statusMessage.value = "Product restored to view" } }
    fun buildBuyerCartQr(): String? {
        val sid = _selectedBuyerShopId.value?.takeIf { it.isNotBlank() && it != HOME_MARKET_SHOP_ID } ?: return null
        val c = activeBuyerCart.value; if (c.isEmpty()) return null
        val catMap = rawBuyerCatalog.value.associateBy { it.productId }
        val held = heldCartIds.value
        val avail = c.filter { it.productId !in held && catMap[it.productId]?.isEnabledInShop != false }
        if (avail.isEmpty()) return null
        val alias = buyerProfile.value?.buyerAlias?.ifBlank { "B636" } ?: "B636"
        val m = System.currentTimeMillis() / 60000L; val h = avail.sumOf { it.productId * 31 + it.qtyMilli.toInt() } and 0xFFFF
        return QrCodec.encodeBuyerCart(QrCodec.BuyerCartPayload(sid, alias, m, avail.flatMap { com.mecheri636.offline.ui.catalog.BuyerMultiTierCartStore.toQrCartLines(getApplication(), sid, it) }, "${m}_$h"))
    }
    fun buildBuyerCartQrFrames(): List<String> {
        val sid = _selectedBuyerShopId.value?.takeIf { it.isNotBlank() && it != HOME_MARKET_SHOP_ID } ?: return emptyList()
        val held = heldCartIds.value
        val catMap = rawBuyerCatalog.value.associateBy { it.productId }
        val explicitVarCart = activeBuyerCartVariants.value.filter { it.qtyMilli > 0L && it.productId !in held && catMap[it.productId]?.isEnabledInShop != false }
        val hasShopVariants = activeBuyerShopVariants.value.isNotEmpty()
        if (explicitVarCart.isNotEmpty() || hasShopVariants) {
            val explicitPids = explicitVarCart.map { it.productId }.toSet()
            val shopVarsByPid = activeBuyerVariantsByProduct.value
            val nowMs = System.currentTimeMillis()
            val extraLines = activeBuyerCart.value
                .filter { ci ->
                    if (ci.qtyMilli <= 0L || ci.productId in held || ci.productId in explicitPids || catMap[ci.productId]?.isEnabledInShop == false) {
                        false
                    } else {
                        val sVars = shopVarsByPid[ci.productId].orEmpty()
                        // Never send an unpicked multi-option Home reminder into B2 QR until buyer chooses an option
                        sVars.isEmpty() || (sVars.size == 1 && ci.snapshotPricePaise > 0L)
                    }
                }
                .map { ci ->
                    val sv = shopVarsByPid[ci.productId]?.firstOrNull { it.isAvailable }
                        ?: shopVarsByPid[ci.productId]?.firstOrNull()
                    val vCode = sv?.variantCode ?: 1
                    val safeQty = if (sv != null) {
                        ProductVariantEngine.sanitizeQtyMilli(ci.qtyMilli, VariantPackMode.fromCode(sv.packModeCode))
                    } else ci.qtyMilli
                    BuyerCartVariantEntity(
                        shopId = sid,
                        productId = ci.productId,
                        variantCode = vCode,
                        qtyMilli = safeQty.coerceAtLeast(1L),
                        snapshotPricePaise = sv?.sellingPricePaise?.takeIf { it > 0L } ?: ci.snapshotPricePaise,
                        billingLockMode = VariantBillingLock.LOCK_QTY.name,
                        targetRupeesPaise = 0L,
                        addedAt = nowMs
                    )
                }
            val mergedB2 = (explicitVarCart + extraLines).sortedWith { a, b ->
                val cmp = a.productId.compareTo(b.productId)
                if (cmp != 0) cmp else a.variantCode.compareTo(b.variantCode)
            }
            if (mergedB2.isNotEmpty()) {
                return buildBuyerCartB2FramesFor(sid, mergedB2)
            }
            return emptyList()
        }
        val c = activeBuyerCart.value; if (c.isEmpty()) return emptyList()
        val avail = c.filter { it.productId !in held && catMap[it.productId]?.isEnabledInShop != false }
        if (avail.isEmpty()) return emptyList()
        val alias = buyerProfile.value?.buyerAlias?.ifBlank { "B636" } ?: "B636"
        val m = System.currentTimeMillis() / 60000L; val h = avail.sumOf { it.productId * 31 + it.qtyMilli.toInt() } and 0xFFFF
        val payload = QrCodec.BuyerCartPayload(sid, alias, m, avail.flatMap { com.mecheri636.offline.ui.catalog.BuyerMultiTierCartStore.toQrCartLines(getApplication(), sid, it) }, "${m}_$h", _buyerMobile.value, _buyerArea.value, activeLangCode())
        return QrCodec.encodeBuyerCartBinary(payload, _includeIdentityInCartQr.value)
    }
    fun handleScannedReceiptQr(qrText: String) = viewModelScope.launch {
        try { val r = QrCodec.decodeReceipt(qrText); if (dao.countReceiptsByCode(r.receiptCode) > 0) { _statusMessage.value = "Receipt ${r.receiptCode} already saved."; return@launch }; val sName = r.shopName.ifBlank { savedShops.value.firstOrNull { it.shopId == r.shopId }?.shopName ?: r.shopId }; dao.insertBuyerReceipt(BuyerReceiptEntity(shopId = r.shopId, shopName = sName, receiptCode = r.receiptCode, totalPaise = r.totalPaise, itemsSummary = com.mecheri636.offline.domain.SmartSuggestionEngine.formatReceiptSummary(r.lines.map { it.productId to it.qtyMilli }, rawBuyerCatalog.value.associateBy { it.productId }), createdAt = System.currentTimeMillis(), originalTotalPaise = r.originalTotalPaise, paidPaise = r.paidPaise, varianceReason = r.varianceReason, paymentMode = r.paymentMode)); _statusMessage.value = if (r.udhaarBalancePaise > 0L) "Receipt ${r.receiptCode} saved • Udhaar: ${CatalogFilterEngine.formatRs(r.udhaarBalancePaise)}" else "Receipt ${r.receiptCode} saved"; refreshSuggestionScores() } catch (e: Exception) { _statusMessage.value = "Invalid Receipt QR: ${e.message}" }
    }
    fun observeProductComparison(id: Int): Flow<List<ShopPriceComparisonRow>> = dao.observeComparisonForProduct(id)
    fun computeQtyForRupees(rs: Double, unitPriceP: Long): Long = SellerOperationsEngine.rupeesToMilliQty((rs * 100).roundToLong(), unitPriceP)
    fun refreshOfflineAudit() = viewModelScope.launch { _auditReport.value = OfflineTrustVerifier.runLiveAudit(getApplication()) }
    fun checkAppLock() { _isLocked.value = appLockManager.isLockEnabled() && appLockManager.getConfig().scope == LockScope.FULL_APP }
    fun lockAfterBackground(lastActiveMs: Long) { if (appLockManager.getConfig().scope == LockScope.FULL_APP && appLockManager.shouldLockAfterBackground(lastActiveMs)) _isLocked.value = true }
    fun unlockApp() { _isLocked.value = false }
    private val _lastSosChunk = MutableStateFlow<QrCodec.SosRelayChunk?>(null); val lastSosChunk = _lastSosChunk.asStateFlow(); fun clearLastSos() { _lastSosChunk.value = null }
    fun buildSosQrFrames(kind: String): List<String> { val m = System.currentTimeMillis() / 60000L; val sid = "SOS${m % 10000}"; return when (kind) { "X1", "X1_FULL" -> { val p = sellerProfile.value ?: return emptyList(); val all = rawSellerCatalog.value.filter { it.isEnabledInShop && it.pricePaise > 0L }; val picked = if (kind == "X1_FULL") all else all.take(25); val body = picked.joinToString(",") { "${it.productId}:${it.pricePaise}" }; QrCodec.encodeSosChunk(QrCodec.SosRelayChunk("X1", sid, p.shopId, p.shopName, p.upiVpa, m, body)) }; "B1" -> { val shopId = activeBuyerShopKey(); val shop = savedShops.value.firstOrNull { it.shopId == shopId }; val cart = activeBuyerCart.value; if (cart.isEmpty()) return emptyList(); val body = cart.joinToString(",") { "${it.productId}:${it.qtyMilli}" }; QrCodec.encodeSosChunk(QrCodec.SosRelayChunk("B1", sid, shopId, shop?.shopName ?: shopId, shop?.upiVpa ?: "", m, body)) }; else -> { val p = sellerProfile.value ?: return emptyList(); val r = profitReport.value; val body = "ORD=${r.completedOrders},CASH=${r.cashPaise},UPI=${r.upiPaise},NET=${r.trueNetProfitPaise}"; QrCodec.encodeSosChunk(QrCodec.SosRelayChunk("X3", sid, p.shopId, p.shopName, p.upiVpa, m, body)) } } }
    fun handleScannedSosQr(qrText: String) = viewModelScope.launch { try { val c = QrCodec.decodeSosChunk(qrText); _lastSosChunk.value = c; val now = System.currentTimeMillis(); when (c.kind) { "B1" -> { val pairs = c.body.split(",").mapNotNull { t -> val s = t.split(":"); if (s.size == 2) s[0].toIntOrNull()?.let { id -> s[1].toLongOrNull()?.let { q -> id to q } } else null }; if (pairs.isNotEmpty()) { selectBuyerShop(c.shopId); pairs.forEach { (id, q) -> val pr = rawBuyerCatalog.value.firstOrNull { it.productId == id }?.pricePaise ?: 0L; dao.upsertCartItem(BuyerCartItemEntity(c.shopId, id, q, pr, now)) }; _statusMessage.value = "SOS Cart (${pairs.size} items) imported!" } }; "X1" -> { val prices = c.body.split(",").mapNotNull { t -> val s = t.split(":"); if (s.size == 2) s[0].toIntOrNull()?.let { id -> s[1].toLongOrNull()?.let { pr -> BuyerShopPriceEntity(c.shopId, id, pr, "A", 1) } } else null }; if (prices.isNotEmpty()) { dao.replaceShopCatalogSnapshot(BuyerSavedShopEntity(c.shopId, c.shopName, 1, now, "SOS", false, 0L, c.upiVpa), prices); selectBuyerShop(c.shopId); _statusMessage.value = "SOS Shop '${c.shopName}' (${prices.size} items) loaded!" } }; "X3" -> { dao.insertAuditLog(AuditLogEntity(actionType = "SOS_X3", refId = c.relaySessionId, summary = "${c.shopName}: ${c.body}", createdAt = now)); _statusMessage.value = "SOS Return Sync logged (${c.relaySessionId})" } } } catch (e: Exception) { _statusMessage.value = "Invalid SOS QR: ${e.message}" } }

    private val featureStore = ShopFeatureConfigStore(application)
    private val _featureConfig = MutableStateFlow(featureStore.load().also { PosSoundFeedback.soundEnabled = it.soundFeedbackEnabled })
    val featureConfig = _featureConfig.asStateFlow()
    val customProducts = dao.observeCustomProducts().stateIn(viewModelScope, st, emptyList())

    fun updateFeatureConfig(transform: (ShopFeatureConfig) -> ShopFeatureConfig) {
        val next = transform(_featureConfig.value)
        featureStore.save(next); _featureConfig.value = next; PosSoundFeedback.soundEnabled = next.soundFeedbackEnabled
        if (!next.eveningModeEnabled && _eveningModeOn.value) { _eveningModeOn.value = false; prefs.edit().putBoolean("evening_on", false).apply() }
    }

    fun applyShopPreset(preset: ShopPreset) {
        val next = ShopFeatureConfig.forPreset(preset)
        featureStore.save(next); _featureConfig.value = next; PosSoundFeedback.soundEnabled = next.soundFeedbackEnabled
        if (!next.eveningModeEnabled && _eveningModeOn.value) { _eveningModeOn.value = false; prefs.edit().putBoolean("evening_on", false).apply() }
        _statusMessage.value = "Preset applied: ${preset.labelEn}"
    }

    fun resetFeatureDefaults() {
        val def = featureStore.resetDefaults(); _featureConfig.value = def; PosSoundFeedback.soundEnabled = def.soundFeedbackEnabled
        _statusMessage.value = "Feature settings reset to defaults."
    }

    fun upsertCustomPosItem(existingId: Int?, nameEn: String, nameTa: String, unit: String, priceRs: Double, costRs: Double) = viewModelScope.launch {
        val cleanEn = nameEn.trim().take(36); val cleanTa = nameTa.trim().ifBlank { cleanEn }.take(36)
        if (cleanEn.isBlank()) return@launch
        val now = System.currentTimeMillis()
        val pid = existingId?.takeIf { it >= 10001 } ?: dao.getNextCustomProductId()
        val u = unit.ifBlank { "pc" }
        dao.upsertMasterProduct(MasterProductEntity(pid, "CUSTOM", "Custom Shop Items", "கடை பொருட்கள்", cleanEn, cleanTa, u, "ic_prod_001", 1, "ROUND", "GREEN", 2, 2, "$cleanEn $cleanTa", false, if (u == "kg") 250L else 1000L, CatalogMetadataV3.resolveStepMode(pid, u), false))
        dao.initializeAllHiddenForSeller()
        val ex = if (existingId != null) dao.getSellerItemById(pid) else null
        val sellP = AccountingMath.safeRsToPaise(priceRs).let { if (it > 0L || ex == null) it else ex.pricePaise }
        val costP = AccountingMath.safeRsToPaise(costRs).let { if (it > 0L || ex == null) it else ex.costPricePaise }
        dao.updateSellerItemDetails(pid, sellP, costP, ex?.qualityGrade ?: "A", ex?.stockStatus ?: 1, ex?.stockQtyMilli ?: 10_000L, now)
        dao.setSellerItemEnabled(pid, true, now)
        dao.insertAuditLog(AuditLogEntity(actionType = "CUSTOM_ITEM", refId = "#$pid", summary = cleanEn, createdAt = now))
        _statusMessage.value = "Custom item saved (#$pid $cleanEn)"
    }

    fun archiveCustomPosItem(productId: Int) = viewModelScope.launch {
        if (productId < 10001) return@launch
        val now = System.currentTimeMillis()
        dao.setMasterProductArchived(productId, true)
        dao.setSellerItemEnabled(productId, false, now)
        dao.insertAuditLog(AuditLogEntity(actionType = "ARCHIVE_ITEM", refId = "#$productId", summary = "Soft-archived", createdAt = now))
        refreshSuggestionScores()
        _statusMessage.value = "Custom item #$productId archived (Soft Delete)."
    }

    fun swapBuyerCartItem(oldId: Int, newId: Int, newPriceP: Long) = viewModelScope.launch {
        if (oldId == newId) return@launch
        val sid = activeBuyerShopKey(); val now = System.currentTimeMillis()
        val oldItem = activeBuyerCart.value.firstOrNull { it.productId == oldId } ?: return@launch
        val curNew = activeBuyerCart.value.firstOrNull { it.productId == newId }
        dao.clearBuyerCartVariantsForProduct(sid, oldId)
        dao.removeCartItem(sid, oldId)
        dao.upsertCartItem(BuyerCartItemEntity(sid, newId, oldItem.qtyMilli + (curNew?.qtyMilli ?: 0L), newPriceP, now))
        _statusMessage.value = "Item swapped in cart."
    }
    fun renameSavedTemplate(oldName: String, newName: String) = viewModelScope.launch {
        val clean = newName.trim().take(24); if (clean.isBlank() || oldName == clean) return@launch
        val updated = _savedTemplates.value.map { if (it.name == oldName) it.copy(name = clean) else it }
        _savedTemplates.value = updated
        dao.saveDraft(DraftStateEntity("buyer_templates_v2", BuyerRecipeAndTemplates.encodeTemplates(updated), System.currentTimeMillis()))
        _statusMessage.value = "Template renamed to '$clean'"
    }
    fun renameSavedShop(shopId: String, newName: String) = viewModelScope.launch {
        val clean = newName.trim().take(32); if (clean.isBlank()) return@launch
        dao.updateBuyerSavedShopName(shopId, clean)
        _statusMessage.value = "Shop renamed to '$clean'"
    }
    fun deleteSavedShop(shopId: String) = viewModelScope.launch {
        dao.deleteSavedShopAndData(shopId)
        BuyerMultiTierCartStore.clearShop(getApplication(), shopId)
        prefs.edit().remove("buyer_held_ids_${BuyerMultiTierCartStore.normShop(shopId)}").apply()
        if (_selectedBuyerShopId.value == shopId) selectBuyerShop(null)
        _statusMessage.value = "Saved shop removed."
    }
    fun restoreCustomPosItem(productId: Int) = viewModelScope.launch {
        if (productId !in 10001..Int.MAX_VALUE) return@launch
        val now = System.currentTimeMillis()
        dao.setMasterProductArchived(productId, false)
        dao.setSellerItemEnabled(productId, true, now)
        dao.insertAuditLog(AuditLogEntity(actionType = "RESTORE_ITEM", refId = "#$productId", summary = "Restored", createdAt = now))
        refreshSuggestionScores()
        _statusMessage.value = "Custom item #$productId restored."
    }
    fun movePosDraftItemToSlot(draftId: Long, targetSlot: String) = viewModelScope.launch {
        if (targetSlot !in setOf("1", "2", "3")) return@launch
        dao.movePosDraftToSlot(draftId, targetSlot, System.currentTimeMillis())
        _statusMessage.value = "Item moved to Slot $targetSlot."
    }

    fun editStockInwardEntry(id: Long, newQty: Double, newCostRs: Double, note: String) = viewModelScope.launch {
        val newM = AccountingMath.safeQtyToMilli(newQty).coerceAtLeast(1L); val newC = AccountingMath.safeRsToPaise(newCostRs)
        if (dao.editStockInwardAtomically(id, newM, newC, note, System.currentTimeMillis()) != null) _statusMessage.value = "Stock inward #$id updated (4-tier & cost synced)."
    }
    fun deleteStockInwardEntry(id: Long) = viewModelScope.launch {
        if (dao.deleteStockInwardAtomically(id, System.currentTimeMillis()) != null) _statusMessage.value = "Stock inward #$id deleted (4-tier & cost synced)."
    }
    fun editWasteEntry(id: Long, newQty: Double, newLossRs: Double, reason: String) = viewModelScope.launch {
        val newM = AccountingMath.safeQtyToMilli(newQty); val newP = AccountingMath.safeRsToPaise(newLossRs)
        if (newM <= 0L && newP <= 0L) return@launch
        if (dao.editWasteAtomically(id, newM, newP, reason, System.currentTimeMillis()) != null) _statusMessage.value = "Waste #$id updated (4-tier & profit synced)."
    }
    fun deleteWasteEntry(id: Long) = viewModelScope.launch {
        if (dao.deleteWasteAtomically(id, System.currentTimeMillis()) != null) _statusMessage.value = "Waste #$id deleted (4-tier stock restored)."
    }
    private suspend fun logAudit(t: String, r: String, s: String, d: Long = 0L) =
        dao.insertAuditLog(AuditLogEntity(actionType = t, refId = r, summary = s, deltaPaise = d, createdAt = System.currentTimeMillis()))
    fun editExpenseEntry(id: Long, type: String, rs: Double, note: String) = viewModelScope.launch {
        val p = (rs * 100).roundToLong().coerceAtLeast(0L)
        if (dao.editExpenseAtomically(id, type, p, note, System.currentTimeMillis()) != null) _statusMessage.value = "Expense #$id updated."
    }

    fun deleteExpenseEntry(id: Long) = viewModelScope.launch {
        if (dao.deleteExpenseAtomically(id, System.currentTimeMillis()) != null) _statusMessage.value = "Expense deleted."
    }
    fun editShopExpense(id: Long, cat: String, rs: Double, note: String, isCash: Boolean) = viewModelScope.launch {
        val o = dao.getShopExpenseById(id) ?: return@launch; val p = (rs * 100).roundToLong().coerceAtLeast(0L)
        dao.updateShopExpense(id, cat.trim().ifBlank { "General" }, p, note.trim(), isCash); logAudit("EDIT_SHOP_EXP", "#$id", "${o.category}->$cat", o.amountPaise - p); _statusMessage.value = "Shop expense updated."
    }
    fun deleteShopExpense(id: Long) = viewModelScope.launch { val o = dao.getShopExpenseById(id) ?: return@launch; dao.deleteShopExpense(id); logAudit("DEL_SHOP_EXP", "#$id", "Del ${o.category}", o.amountPaise); _statusMessage.value = "Deleted." }
    fun editUdhaarCustomer(id: Long, alias: String, area: String, balRs: Double, risk: String) = viewModelScope.launch {
        val o = dao.getUdhaarById(id) ?: return@launch; val b = (balRs * 100).roundToLong().coerceAtLeast(0L)
        dao.updateUdhaarCustomer(id, alias.trim().ifBlank { o.alias }, area.trim(), b, risk.ifBlank { "NORMAL" }, System.currentTimeMillis())
        logAudit("EDIT_UDHAAR", "#$id", "${o.alias}->$alias", b - o.balancePaise); _statusMessage.value = "Udhaar updated."
    }
    fun deleteUdhaarCustomer(id: Long) = viewModelScope.launch { val o = dao.getUdhaarById(id) ?: return@launch; dao.deleteUdhaarCustomer(id); logAudit("DEL_UDHAAR", "#$id", "Del ${o.alias}", -o.balancePaise); _statusMessage.value = "Udhaar deleted." }
    fun checkOrderDayZReported(epochMs: Long, onResult: (Boolean) -> Unit) = viewModelScope.launch {
        onResult(dao.countZReportsForDay(AccountingMath.istDayKey(epochMs)) > 0)
    }
    fun editOrderPaymentFull(orderId: Long, mode: String, cashRs: Double, upiRs: Double, varReason: String, customerId: Long, customerAlias: String, utr4: String, note: String) = viewModelScope.launch {
        val cP = (cashRs * 100).roundToLong().coerceAtLeast(0L); val uP = (upiRs * 100).roundToLong().coerceAtLeast(0L)
        val m = mode.trim().ifBlank { "CASH" }
        runCatching { dao.reconcileOrderPaymentAtomically(orderId, m, cP, uP, varReason, customerId, customerAlias, utr4, note, System.currentTimeMillis()) }
            .onSuccess { res -> if (res != null) _statusMessage.value = if (res.second) "Bill ${res.first.receiptCode} updated. ⚠ Day already Z-Reported!" else "Bill ${res.first.receiptCode} reconciled." }
            .onFailure { err -> _statusMessage.value = err.message ?: "Unable to update bill." }
    }
    fun editOrderPaymentAndNote(orderId: Long, mode: String, cashRs: Double, upiRs: Double, utr4: String, note: String) = viewModelScope.launch {
        val ex = dao.getOrderById(orderId) ?: return@launch
        editOrderPaymentFull(orderId, mode, cashRs, upiRs, ex.varianceReason, ex.customerId, ex.buyerAlias, utr4, note)
    }
    fun updateStrictStockMode(enabled: Boolean) = viewModelScope.launch {
        dao.updateStrictStockMode(enabled)
        logAudit("STRICT_STOCK", "SETTINGS", if (enabled) "ON" else "OFF")
        _statusMessage.value = if (enabled) "Strict Stock Warning ON (Force Sell allowed)" else "Strict Stock Warning OFF"
    }
    fun evaluatePosStockWarnings(): List<Pair<CatalogDisplayItem, StockCheckResult>> {
        val reserved = posReservedStockByProduct.value
        return rawSellerCatalog.value.mapNotNull { item ->
            val req = reserved[item.productId] ?: return@mapNotNull null
            val res = AccountingMath.evaluateSlotStock(item.stockQtyMilli, 2000L, req, false)
            if (res.level != StockWarningLevel.OK) item to res else null
        }
    }
    fun editCashZReport(id: Long, countedRs: Double, note: String) = viewModelScope.launch {
        val o = dao.getCashZReportById(id) ?: return@launch; val cP = (countedRs * 100).roundToLong().coerceAtLeast(0L)
        dao.updateCashZReport(id, cP, cP - o.expectedCashPaise, note.trim())
        logAudit("EDIT_ZREP", "#$id", "${o.dayKey} ${note.trim()}", cP - o.countedCashPaise); _statusMessage.value = "Z-Report updated."
    }
    fun deleteCashZReport(id: Long) = viewModelScope.launch { val o = dao.getCashZReportById(id) ?: return@launch; dao.deleteCashZReport(id); logAudit("DEL_ZREP", "#$id", "Del ${o.dayKey}"); _statusMessage.value = "Z-Report deleted." }
    fun markBackupExportedNow() = viewModelScope.launch {
        dao.updateLastBackupEpochMs(System.currentTimeMillis())
    }

    fun buildDailySummaryPdfBytes(paper: ExportPaperSize): ByteArray {
        val shop = sellerProfile.value?.shopName?.ifBlank { "636mecheri Shop" } ?: "636mecheri Shop"
        val body = buildFull9BlockZReportText(paper)
        return OfflineExportEngine.buildTextPdfBytes("$shop — 9-Block Z-Report", body, paper)
    }

    private fun formatPosterCategoryLabel(catCode: String): String = when (catCode.trim().uppercase()) {
        "VEG" -> "Vegetables"
        "FRUIT" -> "Fruits"
        "GREENS" -> "Greens"
        "GROC_RICE" -> "Rice & Grains"
        "GROC_DAL" -> "Dal & Pulses"
        "GROC_OIL" -> "Oils & Ghee"
        "GROC_SPICE" -> "Spices & Masala"
        "GROC_SNACK" -> "Snacks & Tea"
        "DAIRY" -> "Milk & Dairy"
        "MEAT" -> "Meat & Eggs"
        "FISH" -> "Fish & Seafood"
        "KARUVADU" -> "Dried Fish"
        "BAKERY" -> "Bakery"
        "FLOWER" -> "Flowers & Pooja"
        "HOME" -> "Home & Cleaning"
        "STATIONERY" -> "Stationery"
        "HARDWARE" -> "Hardware"
        "OTHER" -> "General Items"
        else -> catCode.trim().replace('_', ' ').ifBlank { "General Items" }
    }

    fun buildShopQrPosterPdfBytes(paper: ExportPaperSize): ByteArray? {
        val prof = sellerProfile.value ?: return null
        val (_, unifiedSpecs) = buildUnifiedActiveSellerSpecs()
        val frames = buildSellerShopBoardQrFrames()
        if (frames.isEmpty() && unifiedSpecs.isEmpty()) return null

        val needsCategorySplit = unifiedSpecs.isNotEmpty() && (
            frames.any { it.startsWith("LTF:") } ||
                frames.size > 1 ||
                unifiedSpecs.size > 24
            )
        if (needsCategorySplit) {
            val catBoards = buildCategorySplitVariantBoardsS2()
            if (catBoards.isNotEmpty()) {
                val pages = ArrayList<Triple<String, String, android.graphics.Bitmap>>()
                val areaLabel = prof.shopArea.ifBlank { "Offline Shop" }
                catBoards.forEach { (catCode, catFrames) ->
                    val catName = formatPosterCategoryLabel(catCode)
                    catFrames.forEachIndexed { idx, frameStr ->
                        val pageTitle = if (catFrames.size > 1) {
                            "${prof.shopName}\n$catName (${idx + 1}/${catFrames.size})"
                        } else {
                            "${prof.shopName}\n$catName"
                        }
                        val pageSub = "$areaLabel  •  Shop ID: ${prof.shopId}\nCategory Wall Poster ($catName) — Scan with 636mecheri (0% Internet)"
                        pages.add(Triple(pageTitle, pageSub, QrBitmapGenerator.generate(frameStr, 640)))
                    }
                }
                if (pages.isNotEmpty()) {
                    return OfflineExportEngine.buildLabeledQrPosterPdfBytes(pages, paper)
                }
            }
        }

        val printableFrames = frames.filterNot { it.startsWith("LTF:") }
        if (printableFrames.isEmpty()) return null
        val bmps = printableFrames.map { QrBitmapGenerator.generate(it, 640) }
        val sub = "Shop ID: ${prof.shopId}  •  100% Offline QR Price Board\nScan with 636mecheri App (0% Internet)"
        return OfflineExportEngine.buildMultiFrameQrPosterPdfBytes("${prof.shopName}\n${prof.shopArea}", sub, bmps, paper)
    }

    fun buildSalesCsvBytes(): ByteArray {
        val ownerName = _cashierRoster.value.firstOrNull()?.first ?: "Owner"
        val orders = reportOrders.value.ifEmpty { recentOrders.value }
        val (headers, rows) = OfflineBiInsightsEngine.buildMasterTransactionCsvTable(orders, reportStaffLines.value, customerUdhaar.value, ownerName)
        return OfflineExportEngine.buildUtf8BomCsvBytes(headers, rows)
    }
    fun toggleHoldCartItem(productId: Int) {
        val key = "buyer_held_ids_${BuyerMultiTierCartStore.normShop(activeBuyerShopKey())}"
        val cur = prefs.getStringSet(key, emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }.toSet()
        val next = if (productId in cur) cur - productId else cur + productId
        prefs.edit().putStringSet(key, next.map { it.toString() }.toSet()).apply()
        _heldByShopTick.value = _heldByShopTick.value + 1
        _statusMessage.value = if (productId in next) "Held for next visit (paused from QR)" else "Restored to Counter QR"
    }
    fun removeBuyerCartItemWithUndo(productId: Int) {
        clearBundleUndoSnapshot(); val sid = activeBuyerShopKey()
        val label = rawBuyerCatalog.value.firstOrNull { it.productId == productId }?.let { PanIndiaProduceNames.nameForCode(_indiaLangCode.value, it.productId, it.nameEn, it.nameTa) } ?: "#$productId"
        viewModelScope.launch {
            val priorVars = dao.getBuyerCartVariantsOnce(sid)
            val prior = dao.getCartForShopOnce(sid).ifEmpty { activeBuyerCart.value }
            val tierSnap = BuyerMultiTierCartStore.snapshotShopTiers(getApplication(), sid)
            BuyerMultiTierCartStore.clearProduct(getApplication(), sid, productId)
            dao.clearBuyerCartVariantsForProduct(sid, productId)
            dao.removeCartItem(sid, productId)
            if (prior.isNotEmpty() || priorVars.isNotEmpty()) { cartUndoJob?.cancel(); cartUndoSnapshot = Triple(sid, prior, tierSnap); cartUndoVariantSnapshot = priorVars; _cartUndoLabel.value = "Removed $label"; cartUndoJob = viewModelScope.launch { delay(5000L); clearCartUndoSnapshot() } }
        }
    }
    fun swapBuyerCartItem(oldId: Int, newId: Int, qtyMilli: Long, newPricePaise: Long) {
        if (oldId == newId) return; clearBundleUndoSnapshot(); val sid = activeBuyerShopKey()
        viewModelScope.launch {
            val priorVars = dao.getBuyerCartVariantsOnce(sid)
            val prior = dao.getCartForShopOnce(sid).ifEmpty { activeBuyerCart.value }
            val tierSnap = BuyerMultiTierCartStore.snapshotShopTiers(getApplication(), sid)
            dao.clearBuyerCartVariantsForProduct(sid, oldId)
            dao.removeCartItem(sid, oldId)
            if (newId in heldCartIds.value) toggleHoldCartItem(newId)
            dao.upsertCartItem(BuyerCartItemEntity(sid, newId, qtyMilli.coerceAtLeast(1L), newPricePaise, System.currentTimeMillis()))
            cartUndoJob?.cancel(); cartUndoSnapshot = Triple(sid, prior, tierSnap); cartUndoVariantSnapshot = priorVars; _cartUndoLabel.value = "Swapped item"
            cartUndoJob = viewModelScope.launch { delay(5000L); clearCartUndoSnapshot() }
            _statusMessage.value = "Item swapped in cart."
        }
    }
    private fun recalcPacking(sum: CounterPackingSummary, lines: List<CounterPackingLine>): CounterPackingSummary {
        val ok = lines.filter { it.status != LineStatus.SOLD_OUT_OR_HIDDEN && it.qtyMilli > 0L }
        return sum.copy(lines = lines, activeBillPaise = ok.sumOf { it.lineTotalPaise }, totalCogsPaise = ok.sumOf { it.lineCogsPaise }, unavailableCount = lines.count { it.status == LineStatus.SOLD_OUT_OR_HIDDEN }, clampedCount = lines.count { it.status == LineStatus.PARTIAL_CLAMPED })
    }
    fun addPackingLine(item: CatalogDisplayItem, qtyMilli: Long = if (item.unit == "kg") 500L else 1000L) {
        val sum = _packingSummary.value ?: return; val q = qtyMilli.coerceAtLeast(1L)
        val pt = EmojiVisualCodec.decode(item.varietyTag, item.stockQtyMilli)
        val tKey = EmojiVisualCodec.firstAvailKey(pt)
        val slotUnit = EmojiVisualCodec.slotUnitFor(pt, tKey, item.unit)
        val isFixedPack = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.isFixedPackUnit(slotUnit)
        val cleanAdd = if (isFixedPack) com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.sanitizeQtyMilliForUnit(q, slotUnit) else q
        val isTracked = pt.hasTrackedTierStock || item.stockQtyMilli > 0L || item.stockStatus == 0
        val posRes = posReservedByProductTier.value[item.productId to tKey] ?: 0L
        val avail = (EmojiVisualCodec.tierStockMilli(pt, tKey, item.stockQtyMilli) - posRes).coerceAtLeast(0L)
        val ex = sum.lines.firstOrNull { it.productId == item.productId && it.tierKey == tKey }
        val desired = (ex?.qtyMilli ?: 0L) + cleanAdd
        if (isTracked && avail <= 0L) { _statusMessage.value = "Out of stock (Tier $tKey)"; PosSoundFeedback.beepError(); return }
        val cappedRaw = if (isTracked) desired.coerceAtMost(avail) else desired
        val capped = if (isFixedPack && cappedRaw > 0L) (cappedRaw / 1000L) * 1000L else cappedRaw
        if (isTracked && capped < desired) _statusMessage.value = "Capped at max available stock (${com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.formatQty(avail, slotUnit)})"
        val (uP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(item.pricePaise, pt, tKey, capped, item.bulkMinQtyMilli, item.bulkPricePaise)
        val effCostP = SellerOperationsEngine.effectiveSlotCostPaise(item.costPricePaise, slotUnit, item.unit)
        val gTag = if (tKey != "A") " [T:$tKey]" else ""
        val lines = if (ex != null) sum.lines.map { if (it.productId == item.productId && it.tierKey == tKey) it.copy(unit = slotUnit, qtyMilli = capped, liveUnitPricePaise = uP, lineTotalPaise = SellerOperationsEngine.computeLinePaise(capped, uP), lineCogsPaise = SellerOperationsEngine.computeLinePaise(capped, effCostP), status = LineStatus.OK, availableStockMilli = avail) else it }
        else sum.lines + CounterPackingLine(item.productId, item.nameEn + gTag, item.nameTa + gTag, slotUnit, capped, uP, SellerOperationsEngine.computeLinePaise(capped, uP), SellerOperationsEngine.computeLinePaise(capped, effCostP), LineStatus.OK, capped, avail, tierKey = tKey)
        _packingSummary.value = recalcPacking(sum, lines)
    }
    fun editPackingLine(productId: Int, newQtyMilli: Long, newUnitPricePaise: Long, tierKey: String = "A") {
        val sum = _packingSummary.value ?: return
        val prod = rawSellerCatalog.value.firstOrNull { it.productId == productId }
        val costP = prod?.costPricePaise ?: 0L
        val pt = prod?.let { EmojiVisualCodec.decode(it.varietyTag, it.stockQtyMilli) }
        val slotUnit = if (prod != null && pt != null) EmojiVisualCodec.slotUnitFor(pt, tierKey, prod.unit) else (prod?.unit ?: "kg")
        val isFixedPack = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.isFixedPackUnit(slotUnit)
        val effCostP = if (prod != null) SellerOperationsEngine.effectiveSlotCostPaise(costP, slotUnit, prod.unit) else costP
        val isTracked = prod != null && (pt?.hasTrackedTierStock == true || prod.stockQtyMilli > 0L || prod.stockStatus == 0)
        val posRes = posReservedByProductTier.value[productId to tierKey] ?: 0L
        val avail = if (prod != null && pt != null) (EmojiVisualCodec.tierStockMilli(pt, tierKey, prod.stockQtyMilli) - posRes).coerceAtLeast(0L) else Long.MAX_VALUE
        val rawQ = newQtyMilli.coerceAtLeast(0L)
        val reqQ = if (isFixedPack && rawQ > 0L) com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.sanitizeQtyMilliForUnit(rawQ, slotUnit) else rawQ
        val qRaw = if (isTracked && reqQ > avail) { _statusMessage.value = "Capped at max Tier $tierKey stock (${com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.formatQty(avail, slotUnit)})"; avail } else reqQ
        val q = if (isFixedPack && qRaw > 0L) (qRaw / 1000L) * 1000L else qRaw
        val p = newUnitPricePaise.coerceAtLeast(0L)
        val lines = sum.lines.map { if (it.productId != productId || it.tierKey != tierKey) it else if (q == 0L) it.copy(unit = slotUnit, qtyMilli = 0L, liveUnitPricePaise = p, lineTotalPaise = 0L, lineCogsPaise = 0L, status = LineStatus.SOLD_OUT_OR_HIDDEN) else it.copy(unit = slotUnit, qtyMilli = q, liveUnitPricePaise = p, lineTotalPaise = SellerOperationsEngine.computeLinePaise(q, p), lineCogsPaise = SellerOperationsEngine.computeLinePaise(q, effCostP), status = LineStatus.OK, availableStockMilli = avail) }
        _packingSummary.value = recalcPacking(sum, lines)
    }
    fun deletePackingLine(productId: Int, tierKey: String = "A") {
        val sum = _packingSummary.value ?: return
        _packingSummary.value = recalcPacking(sum, sum.lines.filterNot { it.productId == productId && it.tierKey == tierKey })
    }

    // ========== VARIANT MATRIX V3 (SELLER VIEWMODEL WIRING - V5.2) ==========

    val allSellerVariants = dao.observeAllSellerVariants()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sellerVariantsByProduct = allSellerVariants
        .map { list -> list.groupBy { it.productId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    fun observeSellerVariantsForProduct(productId: Int) =
        dao.observeSellerVariantsForProduct(productId)

    fun nextAvailableVariantCode(productId: Int): Int {
        val existing = allSellerVariants.value
            .filter { it.productId == productId }
            .map { it.variantCode }
            .toSet()
        var candidate = (existing.maxOrNull() ?: 0) + 1
        while (ProductVariantEngine.isValidVariantCode(candidate) && candidate in existing) {
            candidate++
        }
        return if (ProductVariantEngine.isValidVariantCode(candidate)) candidate else 1
    }

    fun saveSellerVariant(
        productId: Int,
        variantCode: Int,
        subTypeCode: Int,
        brandName: String,
        variantStyle: String,
        packModeCode: Int,
        measureCode: Int,
        unitNetMilli: Long,
        packCount: Int,
        sellingPricePaise: Long,
        costPricePaise: Long = 0L,
        stockTracked: Boolean = false,
        stockQtyMilli: Long = 0L,
        isAvailable: Boolean = true,
        sortOrder: Int = 0
    ) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        val vCode = if (ProductVariantEngine.isValidVariantCode(variantCode)) {
            variantCode
        } else {
            nextAvailableVariantCode(productId)
        }
        val existing = dao.getSellerVariant(productId, vCode)
        val draft = SellerProductVariantEntity(
            variantId = existing?.variantId ?: 0L,
            productId = productId,
            variantCode = vCode,
            subTypeCode = subTypeCode,
            brandName = brandName.trim().take(28),
            variantStyle = variantStyle.trim().take(28),
            packModeCode = packModeCode,
            measureCode = measureCode,
            unitNetMilli = unitNetMilli.coerceAtLeast(1L),
            packCount = packCount.coerceAtLeast(1),
            displayLabel = "",
            sellingPricePaise = sellingPricePaise.coerceAtLeast(0L),
            costPricePaise = costPricePaise.coerceAtLeast(0L),
            stockTracked = stockTracked,
            stockQtyMilli = stockQtyMilli.coerceAtLeast(0L),
            isAvailable = isAvailable,
            sortOrder = if (sortOrder > 0) sortOrder else vCode,
            updatedAt = now
        )
        val label = ProductVariantEngine.formatPackSpecLabel(VariantMigrationAndStockHelper.toSpec(draft))
        dao.upsertSellerVariant(draft.copy(displayLabel = label))
        dao.syncParentSummaryFromVariants(productId, now)
        dao.setSellerItemEnabled(productId, true, now)
        _statusMessage.value = "Saved variant #V$vCode ($label)"
    }

    fun replaceSellerVariantsForProduct(
        productId: Int,
        variants: List<SellerProductVariantEntity>
    ) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        val normalized = variants.mapIndexed { idx, v ->
            val vCode = if (ProductVariantEngine.isValidVariantCode(v.variantCode)) v.variantCode else (idx + 1)
            val clean = v.copy(
                productId = productId,
                variantCode = vCode,
                brandName = v.brandName.trim().take(28),
                variantStyle = v.variantStyle.trim().take(28),
                unitNetMilli = v.unitNetMilli.coerceAtLeast(1L),
                packCount = v.packCount.coerceAtLeast(1),
                sellingPricePaise = v.sellingPricePaise.coerceAtLeast(0L),
                costPricePaise = v.costPricePaise.coerceAtLeast(0L),
                stockQtyMilli = v.stockQtyMilli.coerceAtLeast(0L),
                sortOrder = if (v.sortOrder > 0) v.sortOrder else (idx + 1),
                updatedAt = now
            )
            val label = clean.displayLabel.ifBlank {
                ProductVariantEngine.formatPackSpecLabel(VariantMigrationAndStockHelper.toSpec(clean))
            }
            clean.copy(displayLabel = label)
        }
        dao.replaceSellerVariantsForProductAtomically(productId, normalized, now)
        if (normalized.isNotEmpty()) {
            dao.setSellerItemEnabled(productId, true, now)
        }
        _statusMessage.value = "Saved ${normalized.size} variation(s)"
    }

    fun deleteSellerVariant(productId: Int, variantCode: Int) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        dao.deleteSellerVariant(productId, variantCode)
        dao.syncParentSummaryFromVariants(productId, now)
        _statusMessage.value = "Removed variant #V$variantCode"
    }

    fun breakSellerBaleToPacks(
        productId: Int,
        baleVariantCode: Int,
        targetSingleVariantCode: Int,
        balesToBreak: Int = 1
    ) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        val ok = dao.breakSellerBaleToPacksAtomically(
            productId,
            baleVariantCode,
            targetSingleVariantCode,
            balesToBreak.coerceAtLeast(1),
            now
        )
        _statusMessage.value = if (ok) {
            "Bale broken cleanly -> single packs stock updated"
        } else {
            "Cannot break bale: check bale stock and matching single-pack variant"
        }
    }

    fun buildSellerVariantBoardS2Frames(useFountainForLarge: Boolean = true): List<String> {
        val p = sellerProfile.value ?: return emptyList()
        val entities = allSellerVariants.value
        if (entities.isEmpty()) return emptyList()
        val specs = entities.map { VariantMigrationAndStockHelper.toSpec(it) }
        val board = VariantMatrixQrCodec.ShopBoardS2Payload(
            catalogVersion = MasterCatalogSeeder.CURRENT_CATALOG_VERSION,
            shopId = p.shopId,
            shopName = p.shopName,
            epochMinutes = System.currentTimeMillis() / 60000L,
            variants = specs,
            boardValidUntil = 0L,
            upiVpa = p.upiVpa,
            shopMobile = _sellerMobile.value,
            shopArea = p.shopArea,
            langCode = activeLangCode()
        )
        val s2Frames = VariantMatrixQrCodec.encodeShopS2(board)
        return if (useFountainForLarge && s2Frames.size > 3) {
            VariantMatrixQrCodec.encodeShopS2Fountain(board)
        } else {
            s2Frames
        }
    }

    fun buildCategorySplitVariantBoardsS2(): Map<String, List<String>> {
        val p = sellerProfile.value ?: return emptyMap()
        val (_, specs) = buildUnifiedActiveSellerSpecs()
        if (specs.isEmpty()) return emptyMap()
        val board = VariantMatrixQrCodec.ShopBoardS2Payload(
            catalogVersion = MasterCatalogSeeder.CURRENT_CATALOG_VERSION,
            shopId = p.shopId,
            shopName = p.shopName,
            epochMinutes = System.currentTimeMillis() / 60000L,
            variants = specs,
            boardValidUntil = 0L,
            upiVpa = p.upiVpa,
            shopMobile = _sellerMobile.value,
            shopArea = p.shopArea,
            langCode = activeLangCode()
        )
        val catMap = rawSellerCatalog.value.associate { it.productId to it.categoryCode }
        return VariantMatrixQrCodec.encodeCategorySplitBoardsS2(board, catMap)
    }

    fun buildDailyDeltaS2DFrames(
        baseCatalogVersion: Int,
        overrides: List<VariantMatrixQrCodec.DailyDeltaOverride>
    ): List<String> {
        val p = sellerProfile.value ?: return emptyList()
        val sorted = buildUnifiedActiveSellerSpecs().second
        val bits = BooleanArray(sorted.size) { i -> sorted[i].isAvailable }
        val delta = VariantMatrixQrCodec.ShopDailyDeltaS2DPayload(
            shopId = p.shopId,
            baseCatalogVersion = baseCatalogVersion,
            newCatalogVersion = MasterCatalogSeeder.CURRENT_CATALOG_VERSION,
            epochMinutes = System.currentTimeMillis() / 60000L,
            availabilityBits = bits,
            overrides = overrides
        )
        return VariantMatrixQrCodec.encodeDailyDeltaS2D(delta)
    }

    // ========== VARIANT MATRIX V3 (BUYER & HANDSHAKE WIRING - V6.2C) ==========

    val activeBuyerShopVariants = _selectedBuyerShopId
        .flatMapLatest { s -> dao.observeBuyerVariantsForShop(s?.ifBlank { HOME_MARKET_SHOP_ID } ?: HOME_MARKET_SHOP_ID) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeBuyerVariantsByProduct = activeBuyerShopVariants
        .map { list -> list.groupBy { it.productId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val activeBuyerCartVariants = _selectedBuyerShopId
        .flatMapLatest { s -> dao.observeBuyerCartVariants(s?.ifBlank { HOME_MARKET_SHOP_ID } ?: HOME_MARKET_SHOP_ID) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeBuyerCartVariantsByProduct = activeBuyerCartVariants
        .map { list -> list.groupBy { it.productId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    fun setBuyerVariantCartQty(
        productId: Int,
        variantCode: Int,
        rawQtyMilli: Long,
        sellingPricePaise: Long,
        packModeCode: Int,
        lockMode: VariantBillingLock = VariantBillingLock.LOCK_QTY,
        targetRupeesPaise: Long = 0L
    ) {
        clearBundleUndoSnapshot()
        val sid = activeBuyerShopKey()
        val mode = VariantPackMode.fromCode(packModeCode)
        val safeQty = if (rawQtyMilli <= 0L) 0L else ProductVariantEngine.sanitizeQtyMilli(rawQtyMilli, mode)
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            if (safeQty <= 0L) {
                dao.deleteBuyerCartVariant(sid, productId, variantCode)
            } else {
                dao.upsertBuyerCartVariant(
                    BuyerCartVariantEntity(
                        shopId = sid,
                        productId = productId,
                        variantCode = variantCode,
                        qtyMilli = safeQty,
                        snapshotPricePaise = sellingPricePaise.coerceAtLeast(0L),
                        billingLockMode = lockMode.name,
                        targetRupeesPaise = if (lockMode == VariantBillingLock.LOCK_RUPEE) targetRupeesPaise.coerceAtLeast(0L) else 0L,
                        addedAt = now
                    )
                )
            }
            val prodLines = dao.getBuyerCartVariantsOnce(sid).filter { it.productId == productId && it.qtyMilli > 0L }
            val parentTotalQty = prodLines.sumOf { it.qtyMilli }
            val parentPrice = prodLines.firstOrNull { it.snapshotPricePaise > 0L }?.snapshotPricePaise ?: sellingPricePaise
            if (parentTotalQty <= 0L) {
                BuyerMultiTierCartStore.clearProduct(getApplication(), sid, productId)
                dao.removeCartItem(sid, productId)
            } else {
                dao.upsertCartItem(BuyerCartItemEntity(sid, productId, parentTotalQty, parentPrice, now))
            }
        }
    }

    private fun buildBuyerCartB2FramesFor(shopId: String, items: List<BuyerCartVariantEntity>): List<String> {
        val alias = buyerProfile.value?.buyerAlias?.ifBlank { "B636" } ?: "B636"
        val m = System.currentTimeMillis() / 60000L
        val h = items.sumOf { it.productId * 31 + it.variantCode * 17 + it.qtyMilli.toInt() } and 0xFFFF
        val lines = items.map { e ->
            val lock = runCatching { VariantBillingLock.valueOf(e.billingLockMode) }
                .getOrDefault(VariantBillingLock.LOCK_QTY)
            VariantMatrixQrCodec.CartLineB2(
                productId = e.productId,
                variantCode = e.variantCode,
                qtyMilli = e.qtyMilli,
                lockMode = lock,
                targetRupeesPaise = e.targetRupeesPaise
            )
        }
        val payload = VariantMatrixQrCodec.BuyerCartB2Payload(
            shopId = shopId,
            buyerAlias = alias,
            epochMinutes = m,
            items = lines,
            cartNonce = "${m}_$h",
            buyerMobile = _buyerMobile.value,
            buyerArea = _buyerArea.value,
            langCode = activeLangCode()
        )
        return VariantMatrixQrCodec.encodeCartB2(payload, _includeIdentityInCartQr.value)
    }

    private fun buildRollupShopPrices(shopId: String, specs: List<ProductVariantSpec>): List<BuyerShopPriceEntity> {
        return specs.groupBy { it.productId }.map { (pid, list) ->
            val minPrice = list.filter { it.isAvailable && it.sellingPricePaise > 0L }
                .minOfOrNull { it.sellingPricePaise }
                ?: list.filter { it.sellingPricePaise > 0L }.minOfOrNull { it.sellingPricePaise }
                ?: 0L
            val anyAvail = list.any { it.isAvailable }
            val tracked = list.filter { it.stockTracked }
            val totalTrackedStock = tracked.sumOf { it.stockQtyMilli.coerceAtLeast(0L) }
            val stockStatus = when {
                !anyAvail -> 0
                tracked.isNotEmpty() && list.all { it.stockTracked } && totalTrackedStock <= 0L -> 0
                else -> 1
            }
            BuyerShopPriceEntity(shopId, pid, minPrice, "A", stockStatus, totalTrackedStock, 0L, 0L, 100L, 100L, "")
        }
    }

    private suspend fun handleScannedShopBoardS2(qrText: String) {
        try {
            val b = VariantMatrixQrCodec.decodeShopS2(qrText)
            val now = System.currentTimeMillis()
            val prevShop = savedShops.value.firstOrNull { it.shopId == b.shopId }
            val lm = listOf(b.shopArea, b.shopMobile)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
                .ifBlank { prevShop?.shopLandmark.orEmpty() }
            val shopEntity = BuyerSavedShopEntity(
                b.shopId,
                b.shopName,
                b.catalogVersion,
                now,
                lm,
                prevShop?.isFavorite ?: false,
                b.boardValidUntil,
                b.upiVpa
            )
            val buyerVariants = b.variants.map { spec ->
                VariantMigrationAndStockHelper.toBuyerEntity(b.shopId, spec, now)
            }
            val rollupPrices = buildRollupShopPrices(b.shopId, b.variants)
            if (b.categoryScope.isNotBlank()) {
                dao.mergeShopVariantsSnapshot(shopEntity, b.categoryScope, rollupPrices, buyerVariants)
            } else {
                dao.replaceShopVariantsSnapshot(shopEntity, rollupPrices, buyerVariants)
            }
            val homeCart = dao.getCartForShopOnce(HOME_MARKET_SHOP_ID)
            if (homeCart.isNotEmpty()) {
                val specsByPid = b.variants.groupBy { it.productId }
                homeCart.forEach { hc ->
                    val prodSpecs = specsByPid[hc.productId].orEmpty()
                        .filter { it.isAvailable && it.sellingPricePaise > 0L }
                    val exactPack = prodSpecs
                        .filter { it.packMode.isPackagedFixed && ProductVariantEngine.totalNetMilli(it) == hc.qtyMilli }
                        .minByOrNull { it.sellingPricePaise }
                    val looseSpec = if (exactPack == null) {
                        prodSpecs
                            .filter { !it.packMode.isPackagedFixed && it.packMode.isFractionalAllowed }
                            .minByOrNull { it.sellingPricePaise }
                    } else null
                    when {
                        exactPack != null -> {
                            dao.upsertBuyerCartVariant(
                                BuyerCartVariantEntity(
                                    shopId = b.shopId,
                                    productId = hc.productId,
                                    variantCode = exactPack.variantCode,
                                    qtyMilli = 1000L,
                                    snapshotPricePaise = exactPack.sellingPricePaise,
                                    billingLockMode = VariantBillingLock.LOCK_QTY.name,
                                    targetRupeesPaise = 0L,
                                    addedAt = now
                                )
                            )
                            dao.upsertCartItem(BuyerCartItemEntity(b.shopId, hc.productId, 1000L, exactPack.sellingPricePaise, now))
                        }
                        looseSpec != null -> {
                            val safeQty = ProductVariantEngine.sanitizeQtyMilli(hc.qtyMilli, looseSpec.packMode).coerceAtLeast(1L)
                            dao.upsertBuyerCartVariant(
                                BuyerCartVariantEntity(
                                    shopId = b.shopId,
                                    productId = hc.productId,
                                    variantCode = looseSpec.variantCode,
                                    qtyMilli = safeQty,
                                    snapshotPricePaise = looseSpec.sellingPricePaise,
                                    billingLockMode = VariantBillingLock.LOCK_QTY.name,
                                    targetRupeesPaise = 0L,
                                    addedAt = now
                                )
                            )
                            dao.upsertCartItem(BuyerCartItemEntity(b.shopId, hc.productId, safeQty, looseSpec.sellingPricePaise, now))
                        }
                        else -> {
                            // Never force /kg math onto packaged items — save as honest 0-price reminder to pick shop option
                            dao.clearBuyerCartVariantsForProduct(b.shopId, hc.productId)
                            dao.upsertCartItem(BuyerCartItemEntity(b.shopId, hc.productId, hc.qtyMilli, 0L, now))
                        }
                    }
                }
                BuyerMultiTierCartStore.clearShop(getApplication(), HOME_MARKET_SHOP_ID)
                dao.clearShopCart(HOME_MARKET_SHOP_ID)
            }
            selectBuyerShop(b.shopId)
            _statusMessage.value = "Synced '${b.shopName}' (${b.variants.size} variants across ${rollupPrices.size} items)"
        } catch (e: Exception) {
            _statusMessage.value = "Invalid S2 Shop QR: ${e.message}"
        }
    }

    private suspend fun handleScannedShopDailyDeltaS2D(qrText: String) {
        try {
            val delta = VariantMatrixQrCodec.decodeDailyDeltaS2D(qrText)
            val existingEntities = dao.getBuyerVariantsForShop(delta.shopId)
            if (existingEntities.isEmpty()) {
                _statusMessage.value = "Scan this shop's full S2 QR first before applying Daily Update QR."
                return
            }
            if (delta.availabilityBits.isNotEmpty() && delta.availabilityBits.size != existingEntities.size) {
                _statusMessage.value = "Shop list changed (${existingEntities.size} vs ${delta.availabilityBits.size}) — scan full Shop QR."
                return
            }
            val now = System.currentTimeMillis()
            val prevShop = savedShops.value.firstOrNull { it.shopId == delta.shopId }
            val baseSpecs = existingEntities.map { VariantMigrationAndStockHelper.toSpec(it) }
            val updatedSpecs = VariantMatrixQrCodec.applyDailyDelta(baseSpecs, delta)
            val updatedEntities = updatedSpecs.map { spec ->
                VariantMigrationAndStockHelper.toBuyerEntity(delta.shopId, spec, now)
            }
            val rollupPrices = buildRollupShopPrices(delta.shopId, updatedSpecs)
            val shopEntity = BuyerSavedShopEntity(
                delta.shopId,
                prevShop?.shopName ?: delta.shopId,
                delta.newCatalogVersion,
                now,
                prevShop?.shopLandmark.orEmpty(),
                prevShop?.isFavorite ?: false,
                prevShop?.boardValidUntil ?: 0L,
                prevShop?.upiVpa.orEmpty()
            )
            dao.replaceShopVariantsSnapshot(shopEntity, rollupPrices, updatedEntities)
            selectBuyerShop(delta.shopId)
            _statusMessage.value = "1-Sec Daily Sync: '${shopEntity.shopName}' (${updatedSpecs.size} variants updated)"
        } catch (e: Exception) {
            _statusMessage.value = "Invalid Daily Delta QR: ${e.message}"
        }
    }

    private suspend fun handleScannedBuyerCartB2Qr(qrText: String) {
        try {
            val p = sellerProfile.value ?: run {
                _statusMessage.value = "Create Shop Name first."
                return
            }
            val cart = VariantMatrixQrCodec.decodeCartB2(qrText)
            activeCartNonce = cart.cartNonce
            if (cart.shopId != p.shopId) {
                _packingSummary.value = CounterPackingSummary(
                    isWrongShop = true,
                    buyerAlias = cart.buyerAlias,
                    lines = emptyList(),
                    activeBillPaise = 0L,
                    totalCogsPaise = 0L,
                    unavailableCount = 0,
                    buyerMobile = cart.buyerMobile,
                    buyerArea = cart.buyerArea,
                    buyerLangCode = cart.langCode
                )
                _lastReceiptQr.value = null
                return
            }
            val masterMap = dao.getAllMasterProducts().associateBy { it.productId }
            val nowMs = System.currentTimeMillis()
            val catAll = rawSellerCatalog.value
            val dbVars = dao.getAllSellerVariants()
            val dbByKey = dbVars.associateBy { it.productId to it.variantCode }
            val unifiedSpecs = buildUnifiedActiveSellerSpecs(dbVars, catAll).second
            val variantMap = mutableMapOf<Pair<Int, Int>, SellerProductVariantEntity>()
            unifiedSpecs.forEach { sp ->
                val key = sp.productId to sp.variantCode
                variantMap[key] = dbByKey[key] ?: VariantMigrationAndStockHelper.toSellerEntity(sp, nowMs)
            }
            val lines = ArrayList<CounterPackingLine>(cart.items.size)
            var activeTotal = 0L
            var totalCogs = 0L
            var unavail = 0
            var clamped = 0

            for (ln in cart.items) {
                val mp = masterMap[ln.productId]
                val baseEn = mp?.nameEn ?: "Item #${ln.productId}"
                val baseTa = mp?.nameTa ?: baseEn
                val baseUnit = "pc"
                val sv = variantMap[ln.productId to ln.variantCode]
                val tKey = "V${ln.variantCode}"
                if (sv == null || !sv.isAvailable || sv.sellingPricePaise <= 0L) {
                    unavail++
                    val tag = VariantMigrationAndStockHelper.formatSnapshotVariantTag(ln.variantCode)
                    lines.add(
                        CounterPackingLine(
                            productId = ln.productId,
                            nameEn = baseEn + tag,
                            nameTa = baseTa + tag,
                            unit = baseUnit,
                            qtyMilli = 0L,
                            liveUnitPricePaise = sv?.sellingPricePaise ?: 0L,
                            lineTotalPaise = 0L,
                            lineCogsPaise = 0L,
                            status = LineStatus.SOLD_OUT_OR_HIDDEN,
                            requestedQtyMilli = ln.qtyMilli,
                            availableStockMilli = 0L,
                            tierKey = tKey
                        )
                    )
                    continue
                }
                val spec = VariantMigrationAndStockHelper.toSpec(sv)
                val safeQty = ProductVariantEngine.sanitizeQtyMilli(ln.qtyMilli, spec.packMode)
                val avail = if (sv.stockTracked) sv.stockQtyMilli.coerceAtLeast(0L) else Long.MAX_VALUE
                val finalQty = if (sv.stockTracked) safeQty.coerceAtMost(avail) else safeQty
                val lbl = sv.displayLabel.ifBlank { ProductVariantEngine.formatPackSpecLabel(spec) }
                val descBase = listOf(sv.brandName, lbl).filter { it.isNotBlank() }.joinToString(" ")
                val descEn = listOf(if (!spec.subType.isEdible) "⚠ ${spec.subType.labelEn}" else "", descBase).filter { it.isNotBlank() }.joinToString(" • ")
                val descTa = listOf(if (!spec.subType.isEdible) "⚠ ${spec.subType.labelTa}" else "", descBase).filter { it.isNotBlank() }.joinToString(" • ")
                val tag = VariantMigrationAndStockHelper.formatSnapshotVariantTag(sv.variantCode)
                val fullEn = if (descEn.isNotBlank()) "$baseEn • $descEn$tag" else "$baseEn$tag"
                val fullTa = if (descTa.isNotBlank()) "$baseTa • $descTa$tag" else "$baseTa$tag"
                val lineUnit = if (spec.packMode.isPackagedFixed) "pc" else spec.measure.baseUnit

                if (sv.stockTracked && finalQty <= 0L) {
                    unavail++
                    lines.add(
                        CounterPackingLine(
                            productId = ln.productId,
                            nameEn = fullEn,
                            nameTa = fullTa,
                            unit = lineUnit,
                            qtyMilli = 0L,
                            liveUnitPricePaise = sv.sellingPricePaise,
                            lineTotalPaise = 0L,
                            lineCogsPaise = 0L,
                            status = LineStatus.SOLD_OUT_OR_HIDDEN,
                            requestedQtyMilli = safeQty,
                            availableStockMilli = 0L,
                            tierKey = tKey
                        )
                    )
                    continue
                }
                val isClamped = sv.stockTracked && finalQty < safeQty
                if (isClamped) clamped++
                val isRupeeLock = ln.lockMode == VariantBillingLock.LOCK_RUPEE &&
                    ln.targetRupeesPaise > 0L &&
                    !spec.packMode.isPackagedFixed &&
                    !isClamped
                val lineTotal = if (isRupeeLock) {
                    ln.targetRupeesPaise
                } else {
                    SellerOperationsEngine.computeLinePaise(finalQty, sv.sellingPricePaise)
                }
                val lineCogs = SellerOperationsEngine.computeLinePaise(finalQty, sv.costPricePaise)
                activeTotal += lineTotal
                totalCogs += lineCogs
                val lockTagEn = if (isRupeeLock) " • ${CatalogFilterEngine.formatRs(ln.targetRupeesPaise)} lock" else ""
                val lockTagTa = if (isRupeeLock) " • ${CatalogFilterEngine.formatRs(ln.targetRupeesPaise)} பூட்டு" else ""
                lines.add(
                    CounterPackingLine(
                        productId = ln.productId,
                        nameEn = fullEn + lockTagEn,
                        nameTa = fullTa + lockTagTa,
                        unit = lineUnit,
                        qtyMilli = finalQty,
                        liveUnitPricePaise = sv.sellingPricePaise,
                        lineTotalPaise = lineTotal,
                        lineCogsPaise = lineCogs,
                        status = if (isClamped) LineStatus.PARTIAL_CLAMPED else LineStatus.OK,
                        requestedQtyMilli = safeQty,
                        availableStockMilli = if (sv.stockTracked) avail else finalQty,
                        tierKey = tKey
                    )
                )
            }

            val base = CounterPackingSummary(
                isWrongShop = false,
                buyerAlias = cart.buyerAlias,
                lines = lines,
                activeBillPaise = activeTotal,
                totalCogsPaise = totalCogs,
                unavailableCount = unavail,
                clampedCount = clamped,
                buyerMobile = cart.buyerMobile,
                buyerArea = cart.buyerArea,
                buyerLangCode = cart.langCode
            )
            val matched = SellerOperationsEngine.matchUdhaarByMobile(cart.buyerMobile, customerUdhaar.value)
            _packingSummary.value = if (matched != null) {
                base.copy(
                    matchedCustomerId = matched.customerId,
                    matchedUdhaarPaise = matched.balancePaise,
                    matchedCustomerAlias = matched.alias
                )
            } else {
                base
            }
            _lastReceiptQr.value = null
            if (matched != null && matched.balancePaise > 0L) {
                _statusMessage.value = "Matched ${matched.alias} • Udhaar Due: ${CatalogFilterEngine.formatRs(matched.balancePaise)}"
            }
        } catch (e: Exception) {
            _statusMessage.value = "Invalid B2 Cart QR: ${e.message}"
        }
    }
}
