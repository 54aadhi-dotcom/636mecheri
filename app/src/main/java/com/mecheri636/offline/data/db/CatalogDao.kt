package com.mecheri636.offline.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class StockInwardInput(
    val productId: Int,
    val addedMilli: Long,
    val unitCostPaise: Long,
    val note: String = ""
)

data class WasteLogInput(
    val productId: Int,
    val wastedMilli: Long,
    val lossPaise: Long,
    val reason: String = "Spoiled"
)

data class ShopPriceComparisonRow(
    val shopId: String,
    val shopName: String,
    val shopLandmark: String,
    val lastSyncedAt: Long,
    val boardValidUntil: Long,
    val productId: Int,
    val pricePaise: Long,
    val qualityGrade: String,
    val stockStatus: Int,
    val stockQtyMilli: Long,
    val bulkMinQtyMilli: Long,
    val bulkPricePaise: Long,
    val minOrderMilli: Long,
    val stepQtyMilli: Long,
    val varietyTag: String
)

@Dao
interface CatalogDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMasterProducts(items: List<MasterProductEntity>)

    @Query(
        """
        UPDATE master_products
        SET shape_code = :shapeCode, color_code = :colorCode,
            size_rank = :sizeRank, weight_rank = :weightRank,
            search_keywords = :searchKeywords, is_perishable = :isPerishable,
            def_bundle_milli = :defBundleMilli, unit_step_mode = :unitStepMode
        WHERE product_id = :productId
        """
    )
    suspend fun updateMasterProductMeta(
        productId: Int,
        shapeCode: String,
        colorCode: String,
        sizeRank: Int,
        weightRank: Int,
        searchKeywords: String,
        isPerishable: Boolean,
        defBundleMilli: Long,
        unitStepMode: String
    )

    @Transaction
    suspend fun hydrateMasterMetadataV3(items: List<MasterProductEntity>) {
        items.forEach { m ->
            updateMasterProductMeta(
                productId = m.productId,
                shapeCode = m.shapeCode,
                colorCode = m.colorCode,
                sizeRank = m.sizeRank,
                weightRank = m.weightRank,
                searchKeywords = m.searchKeywords,
                isPerishable = m.isPerishable,
                defBundleMilli = m.defBundleMilli,
                unitStepMode = m.unitStepMode
            )
        }
    }

    @Query("UPDATE master_products SET is_archived = :archived WHERE product_id = :productId")
    suspend fun setMasterProductArchived(productId: Int, archived: Boolean)

    @Query(
        """
        UPDATE master_products
        SET category_code = :categoryCode, category_en = :categoryEn, category_ta = :categoryTa,
            name_en = :nameEn, name_ta = :nameTa, default_unit = :defaultUnit,
            icon_res_name = :iconResName, search_keywords = :searchKeywords,
            is_perishable = :isPerishable, def_bundle_milli = :defBundleMilli,
            unit_step_mode = :unitStepMode, is_archived = 0,
            group_id = :groupId, safety_class = :safetyClass, cold_chain_class = :coldChainClass,
            diet_dot = :dietDot, base_root_id = :baseRootId, gst_bits = :gstBits
        WHERE product_id = :productId AND product_id BETWEEN 1 AND 9999
        """
    )
    suspend fun updatePackProductRow(
        productId: Int, categoryCode: String, categoryEn: String, categoryTa: String,
        nameEn: String, nameTa: String, defaultUnit: String, iconResName: String,
        searchKeywords: String, isPerishable: Boolean, defBundleMilli: Long,
        unitStepMode: String, groupId: Int, safetyClass: Int, coldChainClass: Int,
        dietDot: Int, baseRootId: Int, gstBits: Int
    )

    @Query("UPDATE master_products SET is_archived = 1 WHERE product_id > :maxValidPackId AND product_id <= 9999")
    suspend fun archiveStalePackRows(maxValidPackId: Int)

    @Query("DELETE FROM seller_shop_items WHERE product_id > :maxValidPackId AND product_id <= 9999 AND is_enabled = 0 AND price_paise = 0")
    suspend fun deleteUnusedStaleSellerRows(maxValidPackId: Int)

    @Query(
        """
        DELETE FROM master_products
        WHERE product_id > :maxValidPackId AND product_id <= 9999
          AND product_id NOT IN (SELECT product_id FROM seller_shop_items)
          AND product_id NOT IN (SELECT product_id FROM seller_order_items)
          AND product_id NOT IN (SELECT product_id FROM buyer_cart_items)
          AND product_id NOT IN (SELECT product_id FROM buyer_shop_prices)
          AND product_id NOT IN (SELECT product_id FROM buyer_hidden_products)
          AND product_id NOT IN (SELECT product_id FROM seller_stock_ledger)
          AND product_id NOT IN (SELECT product_id FROM seller_waste_log)
          AND product_id NOT IN (SELECT product_id FROM pos_drafts)
        """
    )
    suspend fun deleteUnreferencedStalePackRows(maxValidPackId: Int)

    @Query("UPDATE master_products SET is_archived = 1 WHERE product_id IN (:archivedIds) AND product_id BETWEEN 1 AND 9999")
    suspend fun archiveSpecificPackRows(archivedIds: List<Int>)

    @Transaction
    suspend fun upsertPackProductsSafely(
        items: List<MasterProductEntity>,
        archivedIds: List<Int> = emptyList()
    ) {
        if (items.isEmpty()) return
        items.chunked(300).forEach { chunk -> insertMasterProducts(chunk) }
        items.forEach { m ->
            updatePackProductRow(
                m.productId, m.categoryCode, m.categoryEn, m.categoryTa,
                m.nameEn, m.nameTa, m.defaultUnit, m.iconResName,
                m.searchKeywords, m.isPerishable, m.defBundleMilli,
                m.unitStepMode, m.groupId, m.safetyClass, m.coldChainClass,
                m.dietDot, m.baseRootId, m.gstBits
            )
        }
        val maxId = items.maxOf { it.productId }
        archiveStalePackRows(maxId)
        deleteUnusedStaleSellerRows(maxId)
        if (archivedIds.isNotEmpty()) {
            archivedIds.distinct().chunked(400).forEach { chunk ->
                archiveSpecificPackRows(chunk)
            }
        }
    }

    @Query("SELECT * FROM master_products WHERE is_archived = 0 ORDER BY product_id ASC")
    suspend fun getAllMasterProducts(): List<MasterProductEntity>

    @Query("SELECT * FROM seller_profile WHERE id = 1")
    fun observeSellerProfile(): Flow<SellerProfileEntity?>

    @Query("SELECT * FROM seller_profile WHERE id = 1")
    suspend fun getSellerProfileOnce(): SellerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSellerProfile(profile: SellerProfileEntity)

    @Query("UPDATE seller_profile SET last_backup_epoch_ms = :epochMs WHERE id = 1")
    suspend fun updateLastBackupEpochMs(epochMs: Long)

    @Query("UPDATE seller_profile SET last_order_seq = :seq WHERE id = 1")
    suspend fun updateLastOrderSeq(seq: Int)

    @Query("UPDATE seller_profile SET strict_stock_mode = :strict WHERE id = 1")
    suspend fun updateStrictStockMode(strict: Boolean)

    @Query("UPDATE seller_profile SET opening_cash_float_paise = :floatPaise WHERE id = 1")
    suspend fun updateOpeningCashFloat(floatPaise: Long)

    @Query(
        """
        INSERT OR IGNORE INTO seller_shop_items (
            product_id, is_enabled, price_paise, quality_grade,
            stock_status, stock_qty_milli, low_stock_milli,
            cost_price_paise, order_count, updated_at,
            bulk_min_qty_milli, bulk_price_paise, min_order_milli, step_qty_milli, variety_tag
        )
        SELECT product_id, 0, 0, 'A', 1, 0, 2000, 0, 0, 0, 0, 0, 100, 100, ''
        FROM master_products
        """
    )
    suspend fun initializeAllHiddenForSeller()

    @Query("SELECT * FROM seller_shop_items")
    suspend fun getAllSellerItems(): List<SellerShopItemEntity>

    @Query("SELECT * FROM seller_shop_items WHERE product_id = :productId")
    suspend fun getSellerItemById(productId: Int): SellerShopItemEntity?

    @Query("UPDATE seller_shop_items SET is_enabled = :enabled, updated_at = :now WHERE product_id = :productId")
    suspend fun setSellerItemEnabled(productId: Int, enabled: Boolean, now: Long)

    @Query(
        """
        UPDATE seller_shop_items
        SET is_enabled = :enabled, updated_at = :now
        WHERE product_id IN (SELECT product_id FROM master_products WHERE category_code = :categoryCode)
        """
    )
    suspend fun setCategoryEnabledForSeller(categoryCode: String, enabled: Boolean, now: Long)

    @Query(
        """
        UPDATE seller_shop_items
        SET price_paise = :pricePaise, cost_price_paise = :costPricePaise,
            quality_grade = :grade, stock_status = :stockStatus,
            stock_qty_milli = :stockQtyMilli, updated_at = :now
        WHERE product_id = :productId
        """
    )
    suspend fun updateSellerItemDetails(
        productId: Int,
        pricePaise: Long,
        costPricePaise: Long,
        grade: String,
        stockStatus: Int,
        stockQtyMilli: Long,
        now: Long
    )

    @Query(
        """
        UPDATE seller_shop_items
        SET price_paise = :pricePaise, cost_price_paise = :costPricePaise,
            quality_grade = :grade, stock_status = :stockStatus,
            stock_qty_milli = :stockQtyMilli, bulk_min_qty_milli = :bulkMinQtyMilli,
            bulk_price_paise = :bulkPricePaise, min_order_milli = :minOrderMilli,
            step_qty_milli = :stepQtyMilli, variety_tag = :varietyTag, updated_at = :now
        WHERE product_id = :productId
        """
    )
    suspend fun updateSellerItemFull(
        productId: Int,
        pricePaise: Long,
        costPricePaise: Long,
        grade: String,
        stockStatus: Int,
        stockQtyMilli: Long,
        bulkMinQtyMilli: Long,
        bulkPricePaise: Long,
        minOrderMilli: Long,
        stepQtyMilli: Long,
        varietyTag: String,
        now: Long
    )

    @Query(
        """
        UPDATE seller_shop_items
        SET stock_qty_milli = MAX(0, stock_qty_milli - :soldMilli),
            stock_status = CASE
                WHEN MAX(0, stock_qty_milli - :soldMilli) <= 0 THEN 0
                WHEN MAX(0, stock_qty_milli - :soldMilli) <= low_stock_milli THEN 2
                ELSE 1
            END,
            order_count = order_count + 1,
            updated_at = :now
        WHERE product_id = :productId
        """
    )
    suspend fun deductStockOnSale(productId: Int, soldMilli: Long, now: Long)

    @Query("UPDATE seller_shop_items SET order_count = order_count + 1 WHERE product_id = :productId")
    suspend fun incrementOrderCount(productId: Int)

    @Query("UPDATE seller_shop_items SET order_count = MAX(0, order_count - 1) WHERE product_id = :productId")
    suspend fun decrementOrderCount(productId: Int)

    @Query(
        """
        UPDATE seller_shop_items
        SET stock_qty_milli = stock_qty_milli + :addedMilli,
            cost_price_paise = CASE WHEN :unitCostPaise > 0 THEN :unitCostPaise ELSE cost_price_paise END,
            stock_status = CASE
                WHEN (stock_qty_milli + :addedMilli) <= 0 THEN 0
                WHEN (stock_qty_milli + :addedMilli) <= low_stock_milli THEN 2
                ELSE 1
            END,
            updated_at = :now
        WHERE product_id = :productId
        """
    )
    suspend fun addStockInward(productId: Int, addedMilli: Long, unitCostPaise: Long, now: Long)

    @Query(
        """
        UPDATE seller_shop_items
        SET stock_qty_milli = MAX(0, stock_qty_milli - :wastedMilli),
            stock_status = CASE
                WHEN MAX(0, stock_qty_milli - :wastedMilli) <= 0 THEN 0
                WHEN MAX(0, stock_qty_milli - :wastedMilli) <= low_stock_milli THEN 2
                ELSE 1
            END,
            updated_at = :now
        WHERE product_id = :productId
        """
    )
    suspend fun deductStockOnWaste(productId: Int, wastedMilli: Long, now: Long)

    @Query(
        """
        SELECT m.product_id AS productId, m.category_code AS categoryCode,
               m.category_en AS categoryEn, m.category_ta AS categoryTa,
               m.name_en AS nameEn, m.name_ta AS nameTa,
               m.default_unit AS unit, m.icon_res_name AS iconResName,
               s.is_enabled AS isEnabledInShop, s.price_paise AS pricePaise,
               s.cost_price_paise AS costPricePaise,
               s.quality_grade AS qualityGrade, s.stock_status AS stockStatus,
               s.stock_qty_milli AS stockQtyMilli, s.order_count AS orderCount,
               s.updated_at AS updatedAt, 0 AS buyerCartQtyMilli,
               s.bulk_min_qty_milli AS bulkMinQtyMilli, s.bulk_price_paise AS bulkPricePaise,
               s.min_order_milli AS minOrderMilli, s.step_qty_milli AS stepQtyMilli,
               s.variety_tag AS varietyTag,
               m.shape_code AS shapeCode, m.color_code AS colorCode,
               m.size_rank AS sizeRank, m.weight_rank AS weightRank,
               m.search_keywords AS searchKeywords, m.is_perishable AS isPerishable,
               m.def_bundle_milli AS defBundleMilli, m.unit_step_mode AS unitStepMode,
               m.is_archived AS isArchived
        FROM master_products m
        INNER JOIN seller_shop_items s ON m.product_id = s.product_id
        WHERE m.is_archived = 0
        ORDER BY m.product_id ASC
        """
    )
    fun observeSellerCatalog(): Flow<List<CatalogDisplayItem>>

    @Insert suspend fun insertSellerOrder(order: SellerOrderEntity): Long
    @Insert suspend fun insertSellerOrderItems(items: List<SellerOrderItemEntity>)
    @Insert suspend fun insertStockLedger(entry: SellerStockLedgerEntity)
    @Insert suspend fun insertExpense(expense: SellerExpenseEntity)
    @Insert suspend fun insertWaste(waste: SellerWasteEntity)
    @Insert suspend fun insertAuditLog(log: AuditLogEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveDraft(draft: DraftStateEntity)
    @Query("SELECT * FROM draft_state WHERE draft_key = :key") suspend fun getDraft(key: String): DraftStateEntity?
    @Query("DELETE FROM draft_state WHERE draft_key = :key") suspend fun clearDraft(key: String)

    @Query("SELECT COUNT(*) FROM seller_orders WHERE cart_nonce = :nonce AND cart_nonce != ''")
    suspend fun countOrdersByNonce(nonce: String): Int

    @Query("SELECT * FROM seller_orders WHERE order_id = :orderId")
    suspend fun getOrderById(orderId: Long): SellerOrderEntity?

    @Query("SELECT * FROM seller_order_items WHERE order_id = :orderId")
    suspend fun getOrderItems(orderId: Long): List<SellerOrderItemEntity>

    @Query(
        """
        UPDATE seller_orders
        SET collected_paise = :collectedPaise, cash_paise = :cashPaise, upi_paise = :upiPaise,
            variance_paise = :variancePaise, variance_reason = :varianceReason,
            payment_status = :paymentStatus, payment_mode = :paymentMode, utr_note = :utrNote
        WHERE order_id = :orderId
        """
    )
    suspend fun updateOrderSettlement(
        orderId: Long, collectedPaise: Long, cashPaise: Long, upiPaise: Long,
        variancePaise: Long, varianceReason: String, paymentStatus: String,
        paymentMode: String, utrNote: String
    )

    @Transaction
    suspend fun commitSaleAtomically(
        order: SellerOrderEntity,
        items: List<SellerOrderItemEntity>,
        now: Long
    ): Long {
        if (order.cartNonce.isNotEmpty() && countOrdersByNonce(order.cartNonce) > 0) return -1L
        val orderId = insertSellerOrder(order)
        insertSellerOrderItems(items.map { it.copy(orderId = orderId) })
        items.filter { it.productId > 0 && it.qtyMilli > 0L }.forEach { item ->
            val vCode = com.mecheri636.offline.domain.VariantMigrationAndStockHelper.extractVariantCode(item.productNameSnapshot, item.variantCode)
            val variantRow = if (vCode > 0) getSellerVariant(item.productId, vCode) else null
            if (variantRow != null) {
                val updated = com.mecheri636.offline.domain.VariantMigrationAndStockHelper.applyVariantDelta(variantRow, -item.qtyMilli, now)
                updateSellerVariantStock(item.productId, vCode, updated.stockTracked, updated.stockQtyMilli, updated.isAvailable, now)
                syncParentSummaryFromVariants(item.productId, now)
                incrementOrderCount(item.productId)
            } else {
                val current = getSellerItemById(item.productId)
                if (current != null) {
                    val tKey = com.mecheri636.offline.domain.TierStockSyncHelper.extractTierKey(item.productNameSnapshot)
                    val synced = com.mecheri636.offline.domain.TierStockSyncHelper.applyDelta(current, tKey, -item.qtyMilli)
                    updateSellerTierStock(item.productId, synced.varietyTag, synced.stockQtyMilli, synced.stockStatus, synced.qualityGrade, now)
                    incrementOrderCount(item.productId)
                } else {
                    deductStockOnSale(item.productId, item.qtyMilli, now)
                }
            }
            insertStockLedger(
                SellerStockLedgerEntity(
                    productId = item.productId,
                    entryType = if (item.isFreebie) "FREEBIE" else "SALE",
                    deltaMilli = -item.qtyMilli,
                    unitCostPaise = item.unitCogsPaise,
                    note = order.receiptCode,
                    createdAt = now
                )
            )
        }
        return orderId
    }

    @Transaction
    suspend fun batchStockInwardAtomically(entries: List<StockInwardInput>, now: Long) {
        entries.filter { it.addedMilli > 0L }.forEach { e ->
            val current = getSellerItemById(e.productId)
            val oldQty = current?.stockQtyMilli?.coerceAtLeast(0L) ?: 0L
            val oldCost = current?.costPricePaise?.coerceAtLeast(0L) ?: 0L
            val newQty = oldQty + e.addedMilli
            val weightedCost = when {
                e.unitCostPaise <= 0L -> oldCost
                oldQty <= 0L || oldCost <= 0L -> e.unitCostPaise
                else -> ((oldQty * oldCost) + (e.addedMilli * e.unitCostPaise) + (newQty / 2L)) / newQty
            }
            if (current != null) {
                val synced = com.mecheri636.offline.domain.TierStockSyncHelper.applyDelta(current, "A", e.addedMilli)
                updateSellerTierStock(e.productId, synced.varietyTag, synced.stockQtyMilli, synced.stockStatus, synced.qualityGrade, now)
                if (weightedCost > 0L && weightedCost != current.costPricePaise) {
                    updateSellerItemCostOnly(e.productId, weightedCost, now)
                }
            } else {
                addStockInward(e.productId, e.addedMilli, weightedCost, now)
            }
            insertStockLedger(
                SellerStockLedgerEntity(
                    productId = e.productId, entryType = "INWARD",
                    deltaMilli = e.addedMilli, unitCostPaise = e.unitCostPaise,
                    note = e.note, createdAt = now
                )
            )
        }
    }

    @Transaction
    suspend fun batchWasteLogAtomically(entries: List<WasteLogInput>, now: Long): Long {
        var totalLoss = 0L
        entries.filter { it.wastedMilli > 0L || it.lossPaise > 0L }.forEach { e ->
            val current = getSellerItemById(e.productId)
            val costP = current?.costPricePaise ?: 0L
            val computedLoss = if (e.lossPaise > 0L) e.lossPaise
            else com.mecheri636.offline.domain.SellerOperationsEngine.computeLinePaise(e.wastedMilli, costP)
            totalLoss += computedLoss
            if (e.wastedMilli > 0L) {
                if (current != null) {
                    val synced = com.mecheri636.offline.domain.TierStockSyncHelper.applyDelta(current, null, -e.wastedMilli)
                    updateSellerTierStock(e.productId, synced.varietyTag, synced.stockQtyMilli, synced.stockStatus, synced.qualityGrade, now)
                } else {
                    deductStockOnWaste(e.productId, e.wastedMilli, now)
                }
                insertStockLedger(SellerStockLedgerEntity(productId = e.productId, entryType = "WASTE", deltaMilli = -e.wastedMilli, unitCostPaise = costP, note = e.reason, createdAt = now))
            }
            insertWaste(SellerWasteEntity(productId = e.productId, wastedQtyMilli = e.wastedMilli, lossPaise = computedLoss, reason = e.reason.ifBlank { "Spoiled" }, createdAt = now))
        }
        return totalLoss
    }

    @Query("SELECT * FROM seller_orders ORDER BY created_at DESC LIMIT 200")
    fun observeRecentOrders(): Flow<List<SellerOrderEntity>>

    @Query("SELECT * FROM seller_orders WHERE created_at BETWEEN :startMs AND :endMs ORDER BY created_at DESC")
    fun observeOrdersBetween(startMs: Long, endMs: Long): Flow<List<SellerOrderEntity>>

    @Query("SELECT * FROM seller_expenses ORDER BY created_at DESC LIMIT 200")
    fun observeRecentExpenses(): Flow<List<SellerExpenseEntity>>

    @Query("SELECT * FROM seller_waste_log ORDER BY created_at DESC LIMIT 200")
    fun observeRecentWaste(): Flow<List<SellerWasteEntity>>

    @Query("SELECT * FROM audit_log ORDER BY created_at DESC LIMIT 200")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Query("SELECT COUNT(*) FROM seller_orders")
    suspend fun getTotalOrderCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertCustomerUdhaar(customer: CustomerUdhaarEntity): Long
    @Query("SELECT * FROM customer_udhaar WHERE is_archived = 0 ORDER BY balance_paise DESC, updated_at DESC") fun observeCustomerUdhaar(): Flow<List<CustomerUdhaarEntity>>
    @Query("UPDATE customer_udhaar SET is_archived = :archived WHERE customer_id = :customerId") suspend fun setUdhaarCustomerArchived(customerId: Long, archived: Boolean)
    @Insert suspend fun insertCashZReport(report: CashZReportEntity)
    @Query("SELECT * FROM cash_z_reports ORDER BY created_at DESC LIMIT 60") fun observeCashZReports(): Flow<List<CashZReportEntity>>

    @Query("SELECT * FROM pos_drafts WHERE slot_id = :slotId ORDER BY id ASC")
    fun observePosDraftsForSlot(slotId: String): Flow<List<PosDraftEntity>>

    @Query("SELECT * FROM pos_drafts WHERE slot_id = :slotId ORDER BY id ASC")
    suspend fun getPosDraftsForSlotOnce(slotId: String): List<PosDraftEntity>

    @Query("SELECT * FROM pos_drafts ORDER BY slot_id ASC, id ASC")
    fun observeAllPosDrafts(): Flow<List<PosDraftEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPosDraft(row: PosDraftEntity): Long

    @Query("SELECT * FROM pos_drafts WHERE slot_id = :slotId AND product_id = :productId AND custom_label = :customLabel LIMIT 1")
    suspend fun findPosDraftRow(slotId: String, productId: Int, customLabel: String): PosDraftEntity?

    @Query("UPDATE pos_drafts SET qty_milli = :qtyMilli, unit_price_paise = :unitPricePaise, override_line_total_paise = :overrideLineTotalPaise, updated_at = :updatedAt WHERE id = :id")
    suspend fun updatePosDraftRow(id: Long, qtyMilli: Long, unitPricePaise: Long, overrideLineTotalPaise: Long?, updatedAt: Long)

    @Query("DELETE FROM pos_drafts WHERE id = :id")
    suspend fun deletePosDraftById(id: Long)

    @Query("DELETE FROM pos_drafts WHERE slot_id = :slotId")
    suspend fun clearPosDraftSlot(slotId: String)

    @Query("SELECT * FROM buyer_profile WHERE id = 1")
    fun observeBuyerProfile(): Flow<BuyerProfileEntity?>

    @Query("SELECT * FROM buyer_profile WHERE id = 1")
    suspend fun getBuyerProfileOnce(): BuyerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBuyerProfile(profile: BuyerProfileEntity)

    @Query("INSERT OR IGNORE INTO buyer_profile (id, buyer_alias, monthly_budget_paise, updated_at) VALUES (1, 'B636', 0, :now)")
    suspend fun insertDefaultBuyerProfileIfMissing(now: Long)

    @Insert
    suspend fun insertShopExpense(expense: ShopExpenseEntity): Long

    @Query("SELECT * FROM shop_expenses ORDER BY epoch_ms DESC LIMIT 200")
    fun observeRecentShopExpenses(): Flow<List<ShopExpenseEntity>>

    @Query("SELECT * FROM shop_expenses WHERE epoch_ms BETWEEN :startMs AND :endMs ORDER BY epoch_ms DESC")
    fun observeShopExpensesBetween(startMs: Long, endMs: Long): Flow<List<ShopExpenseEntity>>

    @Query("SELECT COALESCE(SUM(amount_paise), 0) FROM shop_expenses WHERE epoch_ms BETWEEN :startMs AND :endMs")
    suspend fun sumShopExpensesBetween(startMs: Long, endMs: Long): Long

    @Query("SELECT COALESCE(SUM(amount_paise), 0) FROM shop_expenses WHERE is_cash = 1 AND epoch_ms BETWEEN :startMs AND :endMs")
    suspend fun sumCashShopExpensesBetween(startMs: Long, endMs: Long): Long

    @Query("SELECT * FROM buyer_saved_shops ORDER BY is_favorite DESC, last_synced_at DESC")
    fun observeBuyerSavedShops(): Flow<List<BuyerSavedShopEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertBuyerSavedShop(shop: BuyerSavedShopEntity)
    @Query("DELETE FROM buyer_shop_prices WHERE shop_id = :shopId") suspend fun clearShopPrices(shopId: String)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertShopPrices(prices: List<BuyerShopPriceEntity>)

    @Transaction
    suspend fun replaceShopCatalogSnapshot(shop: BuyerSavedShopEntity, prices: List<BuyerShopPriceEntity>) {
        upsertBuyerSavedShop(shop); clearShopPrices(shop.shopId); insertShopPrices(prices)
    }

    @Query(
        """
        SELECT m.product_id AS productId, m.category_code AS categoryCode,
               m.category_en AS categoryEn, m.category_ta AS categoryTa,
               m.name_en AS nameEn, m.name_ta AS nameTa,
               m.default_unit AS unit, m.icon_res_name AS iconResName,
               1 AS isEnabledInShop, p.price_paise AS pricePaise, 0 AS costPricePaise,
               p.quality_grade AS qualityGrade, p.stock_status AS stockStatus,
               p.stock_qty_milli AS stockQtyMilli, 0 AS orderCount, 0 AS updatedAt,
               COALESCE(c.qty_milli, 0) AS buyerCartQtyMilli,
               p.bulk_min_qty_milli AS bulkMinQtyMilli, p.bulk_price_paise AS bulkPricePaise,
               p.min_order_milli AS minOrderMilli, p.step_qty_milli AS stepQtyMilli,
               p.variety_tag AS varietyTag,
               m.shape_code AS shapeCode, m.color_code AS colorCode,
               m.size_rank AS sizeRank, m.weight_rank AS weightRank,
               m.search_keywords AS searchKeywords, m.is_perishable AS isPerishable,
               m.def_bundle_milli AS defBundleMilli, m.unit_step_mode AS unitStepMode,
               m.is_archived AS isArchived
        FROM buyer_shop_prices p
        INNER JOIN master_products m ON m.product_id = p.product_id
        LEFT JOIN buyer_cart_items c ON c.shop_id = p.shop_id AND c.product_id = p.product_id
        WHERE p.shop_id = :shopId
          AND m.is_archived = 0
          AND (:hidePersonal = 0 OR m.product_id NOT IN (SELECT product_id FROM buyer_hidden_products))
        ORDER BY m.product_id ASC
        """
    )
    fun observeBuyerShopCatalog(shopId: String, hidePersonal: Boolean): Flow<List<CatalogDisplayItem>>

    @Query(
        """
        SELECT s.shop_id AS shopId, s.shop_name AS shopName, s.shop_landmark AS shopLandmark,
               s.last_synced_at AS lastSyncedAt, s.board_valid_until AS boardValidUntil,
               p.product_id AS productId, p.price_paise AS pricePaise, p.quality_grade AS qualityGrade,
               p.stock_status AS stockStatus, p.stock_qty_milli AS stockQtyMilli,
               p.bulk_min_qty_milli AS bulkMinQtyMilli, p.bulk_price_paise AS bulkPricePaise,
               p.min_order_milli AS minOrderMilli, p.step_qty_milli AS stepQtyMilli,
               p.variety_tag AS varietyTag
        FROM buyer_shop_prices p
        INNER JOIN buyer_saved_shops s ON s.shop_id = p.shop_id
        WHERE p.product_id = :productId
        ORDER BY p.price_paise ASC
        """
    )
    fun observeComparisonForProduct(productId: Int): Flow<List<ShopPriceComparisonRow>>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun hideProductForBuyer(entry: BuyerHiddenProductEntity)
    @Query("DELETE FROM buyer_hidden_products WHERE product_id = :productId") suspend fun unhideProductForBuyer(productId: Int)
    @Query("SELECT product_id FROM buyer_hidden_products") fun observeBuyerHiddenIds(): Flow<List<Int>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertCartItem(item: BuyerCartItemEntity)
    @Query("DELETE FROM buyer_cart_items WHERE shop_id = :shopId AND product_id = :productId") suspend fun removeCartItem(shopId: String, productId: Int)
    @Query("DELETE FROM buyer_cart_items WHERE shop_id = :shopId") suspend fun clearShopCart(shopId: String)
    @Query("SELECT * FROM buyer_cart_items WHERE shop_id = :shopId") fun observeCartForShop(shopId: String): Flow<List<BuyerCartItemEntity>>
    @Query("SELECT COUNT(*) FROM buyer_receipts WHERE receipt_code = :code") suspend fun countReceiptsByCode(code: String): Int
    @Insert suspend fun insertBuyerReceipt(receipt: BuyerReceiptEntity)
    @Query("SELECT * FROM buyer_receipts ORDER BY created_at DESC LIMIT 200") fun observeBuyerReceipts(): Flow<List<BuyerReceiptEntity>>

    @Query("UPDATE seller_orders SET order_status = 'VOIDED', payment_status = 'VOID' WHERE order_id = :orderId")
    suspend fun markOrderVoided(orderId: Long)

    @Query(
        """
        UPDATE seller_shop_items
        SET stock_qty_milli = stock_qty_milli + :restoreMilli,
            order_count = MAX(0, order_count - 1),
            stock_status = CASE
                WHEN (stock_qty_milli + :restoreMilli) <= 0 THEN 0
                WHEN (stock_qty_milli + :restoreMilli) <= low_stock_milli THEN 2
                ELSE 1
            END,
            updated_at = :now
        WHERE product_id = :productId
        """
    )
    suspend fun restoreStockOnVoid(productId: Int, restoreMilli: Long, now: Long)

    @Query("UPDATE customer_udhaar SET balance_paise = MAX(0, balance_paise - :deductPaise), updated_at = :now WHERE customer_id = :customerId")
    suspend fun reduceUdhaarBalance(customerId: Long, deductPaise: Long, now: Long)

    @Transaction
    suspend fun voidOrderAtomically(orderId: Long, now: Long): SellerOrderEntity? {
        val order = getOrderById(orderId) ?: return null
        if (order.orderStatus == "VOIDED" || order.paymentStatus == "VOID") return null
        markOrderVoided(orderId)
        getOrderItems(orderId).filter { it.productId > 0 && it.qtyMilli > 0L }.forEach { li ->
            val restoreQty = (li.qtyMilli - li.returnedQtyMilli).coerceAtLeast(0L)
            if (restoreQty > 0L) {
                val vCode = com.mecheri636.offline.domain.VariantMigrationAndStockHelper.extractVariantCode(li.productNameSnapshot, li.variantCode)
                val variantRow = if (vCode > 0) getSellerVariant(li.productId, vCode) else null
                if (variantRow != null) {
                    val updated = com.mecheri636.offline.domain.VariantMigrationAndStockHelper.applyVariantDelta(variantRow, restoreQty, now)
                    updateSellerVariantStock(li.productId, vCode, updated.stockTracked, updated.stockQtyMilli, updated.isAvailable, now)
                    syncParentSummaryFromVariants(li.productId, now)
                    decrementOrderCount(li.productId)
                } else {
                    val current = getSellerItemById(li.productId)
                    if (current != null) {
                        val tKey = com.mecheri636.offline.domain.TierStockSyncHelper.extractTierKey(li.productNameSnapshot)
                        val synced = com.mecheri636.offline.domain.TierStockSyncHelper.applyDelta(current, tKey, restoreQty)
                        updateSellerTierStock(li.productId, synced.varietyTag, synced.stockQtyMilli, synced.stockStatus, synced.qualityGrade, now)
                        decrementOrderCount(li.productId)
                    } else {
                        restoreStockOnVoid(li.productId, restoreQty, now)
                    }
                }
                insertStockLedger(SellerStockLedgerEntity(productId = li.productId, entryType = "VOID_RESTORE", deltaMilli = restoreQty, unitCostPaise = li.unitCogsPaise, note = order.receiptCode, createdAt = now))
            }
        }
        if (order.customerId > 0L && (order.paymentMode == "UDHAAR" || order.varianceReason == "UDHAAR_DUE")) {
            reduceUdhaarBalance(order.customerId, if (order.variancePaise > 0L) order.variancePaise else order.totalPaise, now)
        }
        insertAuditLog(AuditLogEntity(actionType = "VOID_ORDER", refId = order.receiptCode, summary = "Voided ${order.paymentMode}", deltaPaise = -order.collectedPaise, createdAt = now))
        return order
    }

    @Query("SELECT COALESCE(SUM(cash_paise), 0) FROM seller_orders WHERE created_at BETWEEN :startMs AND :endMs AND order_status != 'VOIDED' AND payment_status != 'VOID'")
    suspend fun sumCashSalesBetween(startMs: Long, endMs: Long): Long

    @Query("SELECT COALESCE(SUM(cash_paise), 0) FROM seller_orders WHERE created_at BETWEEN :startMs AND :endMs AND (order_status = 'VOIDED' OR payment_status = 'VOID')")
    suspend fun sumVoidedCashBetween(startMs: Long, endMs: Long): Long

    @Query("UPDATE seller_shop_items SET price_paise = :pricePaise, cost_price_paise = :costPricePaise, stock_status = :stockStatus, updated_at = :now WHERE product_id = :productId")
    suspend fun updateMorningRate(productId: Int, pricePaise: Long, costPricePaise: Long, stockStatus: Int, now: Long)

    @Query(
        """
        SELECT m.product_id AS productId, m.category_code AS categoryCode,
               m.category_en AS categoryEn, m.category_ta AS categoryTa,
               m.name_en AS nameEn, m.name_ta AS nameTa,
               m.default_unit AS unit, m.icon_res_name AS iconResName,
               1 AS isEnabledInShop, 0 AS pricePaise, 0 AS costPricePaise,
               'A' AS qualityGrade, 1 AS stockStatus, 0 AS stockQtyMilli,
               0 AS orderCount, 0 AS updatedAt, COALESCE(c.qty_milli, 0) AS buyerCartQtyMilli,
               0 AS bulkMinQtyMilli, 0 AS bulkPricePaise, 100 AS minOrderMilli,
               100 AS stepQtyMilli, '' AS varietyTag,
               m.shape_code AS shapeCode, m.color_code AS colorCode,
               m.size_rank AS sizeRank, m.weight_rank AS weightRank,
               m.search_keywords AS searchKeywords, m.is_perishable AS isPerishable,
               m.def_bundle_milli AS defBundleMilli, m.unit_step_mode AS unitStepMode,
               m.is_archived AS isArchived
        FROM master_products m
        LEFT JOIN buyer_cart_items c ON c.shop_id = '__HOME__' AND c.product_id = m.product_id
        WHERE m.is_archived = 0
          AND (:hidePersonal = 0 OR m.product_id NOT IN (SELECT product_id FROM buyer_hidden_products))
        ORDER BY m.product_id ASC
        """
    )
    fun observePreShopHomeCatalog(hidePersonal: Boolean): Flow<List<CatalogDisplayItem>>

    @Query(
        """
        SELECT m.product_id AS productId, m.category_code AS categoryCode,
               m.category_en AS categoryEn, m.category_ta AS categoryTa,
               m.name_en AS nameEn, m.name_ta AS nameTa,
               m.default_unit AS unit, m.icon_res_name AS iconResName,
               CASE WHEN p.product_id IS NOT NULL AND p.stock_status > 0 THEN 1 ELSE 0 END AS isEnabledInShop,
               COALESCE(p.price_paise, 0) AS pricePaise, 0 AS costPricePaise,
               COALESCE(p.quality_grade, 'A') AS qualityGrade,
               COALESCE(p.stock_status, 0) AS stockStatus,
               COALESCE(p.stock_qty_milli, 0) AS stockQtyMilli,
               0 AS orderCount, 0 AS updatedAt, COALESCE(c.qty_milli, 0) AS buyerCartQtyMilli,
               COALESCE(p.bulk_min_qty_milli, 0) AS bulkMinQtyMilli,
               COALESCE(p.bulk_price_paise, 0) AS bulkPricePaise,
               COALESCE(p.min_order_milli, 100) AS minOrderMilli,
               COALESCE(p.step_qty_milli, 100) AS stepQtyMilli,
               COALESCE(p.variety_tag, '') AS varietyTag,
               m.shape_code AS shapeCode, m.color_code AS colorCode,
               m.size_rank AS sizeRank, m.weight_rank AS weightRank,
               m.search_keywords AS searchKeywords, m.is_perishable AS isPerishable,
               m.def_bundle_milli AS defBundleMilli, m.unit_step_mode AS unitStepMode,
               m.is_archived AS isArchived
        FROM master_products m
        LEFT JOIN buyer_shop_prices p ON p.product_id = m.product_id AND p.shop_id = :shopId
        LEFT JOIN buyer_cart_items c ON c.shop_id = :shopId AND c.product_id = m.product_id
        WHERE m.is_archived = 0
          AND (p.product_id IS NOT NULL OR c.product_id IS NOT NULL)
          AND (:hidePersonal = 0 OR m.product_id NOT IN (SELECT product_id FROM buyer_hidden_products))
        ORDER BY CASE WHEN p.product_id IS NOT NULL THEN 0 ELSE 1 END, m.product_id ASC
        """
    )
    fun observeBuyerShopCatalogV2(shopId: String, hidePersonal: Boolean): Flow<List<CatalogDisplayItem>>

    @Query("SELECT * FROM buyer_cart_items WHERE shop_id = :shopId")
    suspend fun getCartForShopOnce(shopId: String): List<BuyerCartItemEntity>

    @Transaction
    suspend fun replaceShopCartSnapshot(shopId: String, items: List<BuyerCartItemEntity>) {
        clearShopCart(shopId)
        items.forEach { upsertCartItem(it.copy(shopId = shopId)) }
    }

    @Query("SELECT COALESCE(MAX(product_id), 10000) + 1 FROM master_products WHERE product_id >= 10001")
    suspend fun getNextCustomProductId(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMasterProduct(item: MasterProductEntity)

    @Query("SELECT * FROM master_products WHERE product_id >= 10001 AND is_archived = 0 ORDER BY product_id ASC")
    fun observeCustomProducts(): Flow<List<MasterProductEntity>>

    @Query("SELECT * FROM master_products WHERE product_id >= 10001 ORDER BY is_archived ASC, product_id ASC")
    fun observeAllCustomProducts(): Flow<List<MasterProductEntity>>

    @Query("UPDATE buyer_saved_shops SET shop_name = :shopName WHERE shop_id = :shopId")
    suspend fun updateBuyerSavedShopName(shopId: String, shopName: String)

    @Query("DELETE FROM buyer_saved_shops WHERE shop_id = :shopId")
    suspend fun deleteBuyerSavedShop(shopId: String)

    @Transaction
    suspend fun deleteSavedShopAndData(shopId: String) {
        clearShopCart(shopId)
        clearBuyerCartVariantsForShop(shopId)
        clearShopPrices(shopId)
        clearBuyerShopVariants(shopId)
        deleteBuyerSavedShop(shopId)
    }

    @Query("""
        SELECT t.product_id AS productId, SUM(t.w) AS score FROM (
            SELECT DISTINCT i.order_id, i.product_id, 1 AS w
            FROM seller_order_items i INNER JOIN master_products m ON m.product_id = i.product_id
            WHERE i.product_id > 0 AND m.is_archived = 0 AND i.order_id IN (
                SELECT order_id FROM seller_orders WHERE order_status != 'VOIDED' AND payment_status != 'VOID' ORDER BY order_id DESC LIMIT 500
            )
            UNION ALL
            SELECT DISTINCT i.order_id, i.product_id, 1 AS w
            FROM seller_order_items i INNER JOIN master_products m ON m.product_id = i.product_id
            WHERE i.product_id > 0 AND m.is_archived = 0 AND i.order_id IN (
                SELECT order_id FROM seller_orders WHERE order_status != 'VOIDED' AND payment_status != 'VOID' ORDER BY order_id DESC LIMIT 100
            )
        ) t GROUP BY t.product_id ORDER BY score DESC, t.product_id ASC
    """)
    suspend fun getRecencyWeightedSalesScores(): List<ProductSuggestionScore>

    @Query("""
        UPDATE seller_shop_items
        SET stock_qty_milli = MAX(0, stock_qty_milli + :deltaMilli),
            stock_status = CASE
                WHEN MAX(0, stock_qty_milli + :deltaMilli) <= 0 THEN 0
                WHEN MAX(0, stock_qty_milli + :deltaMilli) <= low_stock_milli THEN 2
                ELSE 1
            END,
            updated_at = :now
        WHERE product_id = :productId
    """)
    suspend fun adjustStockDelta(productId: Int, deltaMilli: Long, now: Long)

    @Query("SELECT * FROM seller_stock_ledger ORDER BY created_at DESC LIMIT 120")
    fun observeRecentStockLedger(): Flow<List<SellerStockLedgerEntity>>
    @Query("SELECT * FROM seller_stock_ledger WHERE id = :id LIMIT 1")
    suspend fun getStockLedgerById(id: Long): SellerStockLedgerEntity?
    @Query("UPDATE seller_stock_ledger SET delta_milli = :deltaMilli, unit_cost_paise = :unitCostPaise, note = :note WHERE id = :id")
    suspend fun updateStockLedgerEntry(id: Long, deltaMilli: Long, unitCostPaise: Long, note: String)
    @Query("DELETE FROM seller_stock_ledger WHERE id = :id")
    suspend fun deleteStockLedgerEntry(id: Long)

    @Query("SELECT * FROM seller_waste_log WHERE id = :id LIMIT 1")
    suspend fun getWasteById(id: Long): SellerWasteEntity?
    @Query("UPDATE seller_waste_log SET wasted_qty_milli = :wastedMilli, loss_paise = :lossPaise, reason = :reason WHERE id = :id")
    suspend fun updateWasteEntry(id: Long, wastedMilli: Long, lossPaise: Long, reason: String)
    @Query("DELETE FROM seller_waste_log WHERE id = :id")
    suspend fun deleteWasteEntry(id: Long)

    @Query("SELECT * FROM seller_expenses WHERE id = :id LIMIT 1")
    suspend fun getExpenseById(id: Long): SellerExpenseEntity?
    @Query("UPDATE seller_expenses SET expense_type = :expenseType, amount_paise = :amountPaise, note = :note WHERE id = :id")
    suspend fun updateExpenseEntry(id: Long, expenseType: String, amountPaise: Long, note: String)
    @Query("DELETE FROM seller_expenses WHERE id = :id")
    suspend fun deleteExpenseEntry(id: Long)

    @Query("SELECT * FROM shop_expenses WHERE expense_id = :expenseId LIMIT 1")
    suspend fun getShopExpenseById(expenseId: Long): ShopExpenseEntity?
    @Query("UPDATE shop_expenses SET category = :category, amount_paise = :amountPaise, note = :note, is_cash = :isCash WHERE expense_id = :expenseId")
    suspend fun updateShopExpense(expenseId: Long, category: String, amountPaise: Long, note: String, isCash: Boolean)
    @Query("DELETE FROM shop_expenses WHERE expense_id = :expenseId")
    suspend fun deleteShopExpense(expenseId: Long)

    @Query("SELECT * FROM shop_expenses WHERE epoch_ms = :epochMs AND amount_paise = :amountPaise")
    suspend fun findMatchingShopExpenses(epochMs: Long, amountPaise: Long): List<ShopExpenseEntity>

    @Transaction
    suspend fun editExpenseAtomically(id: Long, newType: String, newAmountPaise: Long, newNote: String, now: Long): SellerExpenseEntity? {
        val old = getExpenseById(id) ?: return null
        val t = newType.trim().ifBlank { "General" }; val n = newNote.trim(); val amt = newAmountPaise.coerceAtLeast(0L)
        updateExpenseEntry(id, t, amt, n)
        val matches = findMatchingShopExpenses(old.createdAt, old.amountPaise)
        if (matches.size == 1) updateShopExpense(matches[0].expenseId, t, amt, n, matches[0].isCash)
        insertAuditLog(AuditLogEntity(actionType = "EDIT_EXP", refId = "#$id", summary = "${old.expenseType}->$t", deltaPaise = old.amountPaise - amt, createdAt = now))
        return old
    }

    @Transaction
    suspend fun deleteExpenseAtomically(id: Long, now: Long): SellerExpenseEntity? {
        val old = getExpenseById(id) ?: return null
        deleteExpenseEntry(id)
        val matches = findMatchingShopExpenses(old.createdAt, old.amountPaise)
        if (matches.size == 1) deleteShopExpense(matches[0].expenseId)
        insertAuditLog(AuditLogEntity(actionType = "DEL_EXP", refId = "#$id", summary = "Del ${old.expenseType}", deltaPaise = old.amountPaise, createdAt = now))
        return old
    }

    @Query("SELECT * FROM customer_udhaar WHERE customer_id = :id LIMIT 1")
    suspend fun getUdhaarById(id: Long): CustomerUdhaarEntity?
    @Query("UPDATE customer_udhaar SET alias = :alias, area_note = :area, balance_paise = :bal, risk_tag = :risk, updated_at = :now WHERE customer_id = :id")
    suspend fun updateUdhaarCustomer(id: Long, alias: String, area: String, bal: Long, risk: String, now: Long)
    @Query("DELETE FROM customer_udhaar WHERE customer_id = :id")
    suspend fun deleteUdhaarCustomer(id: Long)

    @Query("UPDATE seller_orders SET payment_mode = :mode, cash_paise = :cashP, upi_paise = :upiP, utr_last4 = :utr4, utr_note = :note WHERE order_id = :orderId")
    suspend fun updateOrderPaymentAndNote(orderId: Long, mode: String, cashP: Long, upiP: Long, utr4: String, note: String)

    @Query("SELECT COUNT(*) FROM cash_z_reports WHERE day_key = :dayKey")
    suspend fun countZReportsForDay(dayKey: String): Int

    @Query("UPDATE customer_udhaar SET balance_paise = MAX(0, balance_paise + :signedDeltaPaise), updated_at = :now WHERE customer_id = :customerId")
    suspend fun applySignedUdhaarDelta(customerId: Long, signedDeltaPaise: Long, now: Long)

    @Query("UPDATE seller_orders SET customer_id = :cid, buyer_alias = :alias, payment_mode = :mode, cash_paise = :cashP, upi_paise = :upiP, collected_paise = :collP, variance_paise = :varP, variance_reason = :varReason, payment_status = :payStat, utr_last4 = :utr4, utr_note = :note WHERE order_id = :orderId")
    suspend fun updateOrderPaymentFull(orderId: Long, cid: Long, alias: String, mode: String, cashP: Long, upiP: Long, collP: Long, varP: Long, varReason: String, payStat: String, utr4: String, note: String)

    @Transaction
    suspend fun reconcileOrderPaymentAtomically(
        orderId: Long, newMode: String, cashP: Long, upiP: Long, reqReason: String,
        newCid: Long, newAlias: String, utr4: String, note: String, now: Long
    ): Pair<SellerOrderEntity, Boolean>? {
        val ord = getOrderById(orderId) ?: return null
        if (ord.orderStatus == "VOIDED" || ord.paymentStatus == "VOID") return null
        val calc = com.mecheri636.offline.domain.AccountingMath.computeSettlement(ord.totalPaise, newMode, cashP, upiP, reqReason)
        val oldDue = if (ord.paymentMode == "UDHAAR" || ord.varianceReason == "UDHAAR_DUE") {
            if (ord.variancePaise > 0L) ord.variancePaise else (ord.totalPaise - ord.collectedPaise).coerceAtLeast(0L)
        } else 0L
        val newDue = if (newMode == "UDHAAR" || calc.varianceReason == "UDHAAR_DUE") calc.variancePaise.coerceAtLeast(0L) else 0L
        require(newDue <= 0L || newCid > 0L) { "Select a customer before assigning Udhaar" }
        if (ord.customerId == newCid) {
            val delta = com.mecheri636.offline.domain.AccountingMath.computeSignedUdhaarDelta(oldDue, newDue)
            if (newCid > 0L && delta != 0L) applySignedUdhaarDelta(newCid, delta, now)
        } else {
            if (ord.customerId > 0L && oldDue > 0L) applySignedUdhaarDelta(ord.customerId, -oldDue, now)
            if (newCid > 0L && newDue > 0L) applySignedUdhaarDelta(newCid, newDue, now)
        }
        val alias = when { newCid > 0L -> newAlias.ifBlank { "UDH#$newCid" }; ord.customerId > 0L -> "WALKIN"; else -> ord.buyerAlias }
        val fCash = if (newMode == "CASH" || newMode == "SPLIT") cashP else 0L; val fUpi = if (newMode == "UPI" || newMode == "SPLIT") upiP else 0L; val lockedNote = com.mecheri636.offline.domain.StaffBataAndRadarEngine.preserveStaffTag(ord.utrNote, note); updateOrderPaymentFull(orderId, newCid, alias, newMode, fCash, fUpi, calc.collectedPaise, calc.variancePaise, calc.varianceReason, calc.paymentStatus, utr4.trim().take(4), lockedNote)
        insertAuditLog(AuditLogEntity(actionType = "EDIT_BILL", refId = ord.receiptCode, summary = "${ord.paymentMode}->$newMode/${calc.varianceReason}", deltaPaise = calc.collectedPaise - ord.collectedPaise, createdAt = now))
        val zDone = countZReportsForDay(com.mecheri636.offline.domain.AccountingMath.istDayKey(ord.createdAt)) > 0
        return ord to zDone
    }

    @Query("SELECT * FROM seller_stock_ledger WHERE product_id = :pid AND entry_type = 'INWARD' AND delta_milli > 0 AND unit_cost_paise > 0 ORDER BY created_at DESC, id DESC")
    suspend fun getActiveInwardEntriesForProduct(pid: Int): List<SellerStockLedgerEntity>

    @Query("SELECT COALESCE(MAX(created_at), 0) FROM audit_log WHERE action_type = 'MORNING_RATE' AND ref_id = :refId")
    suspend fun getLastManualRateEditEpochMs(refId: String): Long

    @Query("UPDATE seller_shop_items SET cost_price_paise = :costP, updated_at = :now WHERE product_id = :pid")
    suspend fun updateSellerItemCostOnly(pid: Int, costP: Long, now: Long)

    @Transaction
    suspend fun recomputeSafeWeightedCost(pid: Int, now: Long) {
        val item = getSellerItemById(pid) ?: return
        val inwards = getActiveInwardEntriesForProduct(pid)
        val lastManual = getLastManualRateEditEpochMs("#$pid")
        val nextCost = com.mecheri636.offline.domain.AccountingMath.computeWeightedAverageCostPaise(
            item.stockQtyMilli, inwards.map { it.deltaMilli to it.unitCostPaise },
            inwards.firstOrNull()?.createdAt ?: 0L, lastManual, item.costPricePaise
        )
        if (nextCost != item.costPricePaise) updateSellerItemCostOnly(pid, nextCost, now)
    }

    @Transaction
    suspend fun recomputeWeightedCostFromInwards(pid: Int, now: Long) {
        val item = getSellerItemById(pid) ?: return
        val inwards = getActiveInwardEntriesForProduct(pid)
        val nextCost = if (inwards.isEmpty()) {
            if (item.stockQtyMilli <= 0L) 0L else item.costPricePaise
        } else {
            com.mecheri636.offline.domain.AccountingMath.computeWeightedAverageCostPaise(
                item.stockQtyMilli, inwards.map { it.deltaMilli to it.unitCostPaise },
                Long.MAX_VALUE, 0L, item.costPricePaise
            )
        }
        if (nextCost != item.costPricePaise) updateSellerItemCostOnly(pid, nextCost, now)
    }

    @Transaction
    suspend fun editStockInwardAtomically(id: Long, newQtyM: Long, newCostP: Long, note: String, now: Long): SellerStockLedgerEntity? {
        val old = getStockLedgerById(id) ?: return null
        if (old.entryType != "INWARD") return null
        updateStockLedgerEntry(id, newQtyM, newCostP, note.trim())
        val delta = newQtyM - old.deltaMilli
        if (delta != 0L) {
            val current = getSellerItemById(old.productId)
            if (current != null) {
                val synced = com.mecheri636.offline.domain.TierStockSyncHelper.applyDelta(current, "A", delta)
                updateSellerTierStock(old.productId, synced.varietyTag, synced.stockQtyMilli, synced.stockStatus, synced.qualityGrade, now)
            } else {
                adjustStockDelta(old.productId, delta, now)
            }
        }
        recomputeWeightedCostFromInwards(old.productId, now)
        insertAuditLog(AuditLogEntity(actionType = "EDIT_INWARD", refId = "#$id", summary = "#${old.productId} ${newQtyM / 1000.0}", createdAt = now))
        return old
    }

    @Transaction
    suspend fun deleteStockInwardAtomically(id: Long, now: Long): SellerStockLedgerEntity? {
        val old = getStockLedgerById(id) ?: return null
        if (old.entryType != "INWARD") return null
        deleteStockLedgerEntry(id)
        val current = getSellerItemById(old.productId)
        if (current != null) {
            val synced = com.mecheri636.offline.domain.TierStockSyncHelper.applyDelta(current, "A", -old.deltaMilli)
            updateSellerTierStock(old.productId, synced.varietyTag, synced.stockQtyMilli, synced.stockStatus, synced.qualityGrade, now)
        } else {
            adjustStockDelta(old.productId, -old.deltaMilli, now)
        }
        recomputeWeightedCostFromInwards(old.productId, now)
        insertAuditLog(AuditLogEntity(actionType = "DEL_INWARD", refId = "#$id", summary = "Reversed #${old.productId}", createdAt = now))
        return old
    }

    @Transaction
    suspend fun editWasteAtomically(id: Long, newQtyM: Long, newLossP: Long, reason: String, now: Long): SellerWasteEntity? {
        val old = getWasteById(id) ?: return null
        val current = getSellerItemById(old.productId)
        val costP = current?.costPricePaise ?: 0L
        val finalLoss = if (newLossP > 0L) newLossP
        else com.mecheri636.offline.domain.SellerOperationsEngine.computeLinePaise(newQtyM, costP)
        val cleanReason = reason.trim().ifBlank { "Spoiled" }
        updateWasteEntry(id, newQtyM, finalLoss, cleanReason)
        val stockDelta = old.wastedQtyMilli - newQtyM
        if (stockDelta != 0L) {
            if (current != null) {
                val synced = com.mecheri636.offline.domain.TierStockSyncHelper.applyDelta(current, null, stockDelta)
                updateSellerTierStock(old.productId, synced.varietyTag, synced.stockQtyMilli, synced.stockStatus, synced.qualityGrade, now)
            } else {
                adjustStockDelta(old.productId, stockDelta, now)
            }
            insertStockLedger(SellerStockLedgerEntity(productId = old.productId, entryType = "WASTE_ADJ", deltaMilli = stockDelta, unitCostPaise = costP, note = "Edit Waste #$id: $cleanReason", createdAt = now))
        }
        insertAuditLog(AuditLogEntity(actionType = "EDIT_WASTE", refId = "#$id", summary = cleanReason, deltaPaise = old.lossPaise - finalLoss, createdAt = now))
        return old
    }

    @Transaction
    suspend fun deleteWasteAtomically(id: Long, now: Long): SellerWasteEntity? {
        val old = getWasteById(id) ?: return null
        deleteWasteEntry(id)
        val current = getSellerItemById(old.productId)
        val costP = current?.costPricePaise ?: 0L
        if (old.wastedQtyMilli > 0L) {
            if (current != null) {
                val synced = com.mecheri636.offline.domain.TierStockSyncHelper.applyDelta(current, null, old.wastedQtyMilli)
                updateSellerTierStock(old.productId, synced.varietyTag, synced.stockQtyMilli, synced.stockStatus, synced.qualityGrade, now)
            } else {
                adjustStockDelta(old.productId, old.wastedQtyMilli, now)
            }
            insertStockLedger(SellerStockLedgerEntity(productId = old.productId, entryType = "WASTE_REVERT", deltaMilli = old.wastedQtyMilli, unitCostPaise = costP, note = "Deleted Waste #$id", createdAt = now))
        }
        insertAuditLog(AuditLogEntity(actionType = "DEL_WASTE", refId = "#$id", summary = "Restored #${old.productId}", deltaPaise = old.lossPaise, createdAt = now))
        return old
    }

    @Transaction
    suspend fun saveSellerItemWithLedgerAndWasteAtomically(
        productId: Int,
        pricePaise: Long,
        costPricePaise: Long,
        grade: String,
        stockStatus: Int,
        stockQtyMilli: Long,
        bulkMinQtyMilli: Long,
        bulkPricePaise: Long,
        varietyTag: String,
        wasteMoves: List<Pair<String, Long>>,
        now: Long
    ): Long {
        val existing = getSellerItemById(productId)
        val minOrd = existing?.minOrderMilli ?: 100L
        val stepQ = existing?.stepQtyMilli ?: 100L
        val prevStock = existing?.stockQtyMilli ?: 0L
        updateSellerItemFull(
            productId, pricePaise, costPricePaise, grade, stockStatus,
            stockQtyMilli, bulkMinQtyMilli, bulkPricePaise, minOrd, stepQ,
            varietyTag.trim().take(640), now
        )
        if (pricePaise > 0L || stockQtyMilli > 0L || existing?.isEnabled == true) {
            setSellerItemEnabled(productId, true, now)
        }
        val effectiveCost = if (costPricePaise > 0L) costPricePaise else (existing?.costPricePaise ?: 0L)
        var totalWasteLoss = 0L
        var totalWasteMilli = 0L
        wasteMoves.filter { it.second > 0L }.forEach { (tKey, wMilli) ->
            val lossP = com.mecheri636.offline.domain.SellerOperationsEngine.computeLinePaise(wMilli, effectiveCost)
            totalWasteLoss += lossP
            totalWasteMilli += wMilli
            insertWaste(SellerWasteEntity(productId = productId, wastedQtyMilli = wMilli, lossPaise = lossP, reason = "Tier $tKey->Waste", createdAt = now))
            insertStockLedger(SellerStockLedgerEntity(productId = productId, entryType = "WASTE", deltaMilli = -wMilli, unitCostPaise = effectiveCost, note = "Tier $tKey->Waste", createdAt = now))
            insertAuditLog(AuditLogEntity(actionType = "WASTE", refId = "#$productId", summary = "Tier $tKey->Waste (${wMilli / 1000.0})", deltaPaise = -lossP, createdAt = now))
        }
        val nonWasteDelta = stockQtyMilli - prevStock + totalWasteMilli
        if (nonWasteDelta != 0L) {
            insertStockLedger(
                SellerStockLedgerEntity(
                    productId = productId,
                    entryType = if (nonWasteDelta > 0L) "INWARD" else "ADJUST",
                    deltaMilli = nonWasteDelta,
                    unitCostPaise = effectiveCost,
                    note = if (nonWasteDelta > 0L) "Item Edit Stock+" else "Item Edit Adjust",
                    createdAt = now
                )
            )
        }
        return totalWasteLoss
    }

    @Query("SELECT * FROM cash_z_reports WHERE id = :id LIMIT 1")
    suspend fun getCashZReportById(id: Long): CashZReportEntity?
    @Query("UPDATE cash_z_reports SET counted_cash_paise = :countedP, variance_paise = :varP, note = :note WHERE id = :id")
    suspend fun updateCashZReport(id: Long, countedP: Long, varP: Long, note: String)
    @Query("DELETE FROM cash_z_reports WHERE id = :id")
    suspend fun deleteCashZReport(id: Long)

    @Query("UPDATE pos_drafts SET slot_id = :targetSlot, updated_at = :now WHERE id = :id")
    suspend fun movePosDraftToSlot(id: Long, targetSlot: String, now: Long)

    @Query("""
        SELECT COUNT(*) AS completedOrders,
            COALESCE(SUM(collected_paise), 0) AS totalSalesPaise,
            COALESCE(SUM(CASE WHEN original_total_paise > 0 THEN original_total_paise ELSE total_paise END), 0) AS originalBilledPaise,
            COALESCE(SUM(cogs_paise), 0) AS totalCogsPaise,
            COALESCE(SUM(cash_paise), 0) AS cashPaise, COALESCE(SUM(upi_paise), 0) AS upiPaise,
            COALESCE(SUM(CASE WHEN variance_reason IN ('ROUND_OFF','BARGAIN_DISCOUNT','DISCOUNT_GIVEN') AND variance_paise > 0 THEN variance_paise ELSE 0 END), 0) AS roundOffPaise,
            COALESCE(SUM(CASE WHEN variance_reason IN ('SHORT_FALSE_PAYMENT','FAKE_UPI','SHORT_CASH') AND variance_paise > 0 THEN variance_paise ELSE 0 END), 0) AS shortFalsePayPaise,
            COALESCE(SUM(CASE WHEN variance_reason IN ('SHORT_FALSE_PAYMENT','FAKE_UPI','SHORT_CASH') THEN 1 ELSE 0 END), 0) AS shortFalsePayCount,
            COALESCE(SUM(CASE WHEN variance_reason = 'UDHAAR_DUE' AND variance_paise > 0 THEN variance_paise ELSE 0 END), 0) AS udhaarPendingPaise,
            COALESCE(SUM(CASE WHEN payment_status IN ('PENDING_PAYMENT','UPI_PENDING','PARTIAL') THEN 1 ELSE 0 END), 0) AS pendingPaymentCount
        FROM seller_orders WHERE created_at BETWEEN :startMs AND :endMs AND order_status != 'VOIDED' AND payment_status != 'VOID'
    """)
    fun observeOrderAggregateBetween(startMs: Long, endMs: Long): Flow<OrderAggregateRow>

    @Query("SELECT COALESCE(SUM(amount_paise), 0) FROM seller_expenses WHERE created_at BETWEEN :startMs AND :endMs")
    fun observeExpenseSumBetween(startMs: Long, endMs: Long): Flow<Long>
    @Query("SELECT COALESCE(SUM(amount_paise), 0) FROM shop_expenses WHERE is_cash = 1 AND epoch_ms BETWEEN :startMs AND :endMs")
    fun observeCashExpenseSumBetween(startMs: Long, endMs: Long): Flow<Long>
    @Query("SELECT COALESCE(SUM(loss_paise), 0) FROM seller_waste_log WHERE created_at BETWEEN :startMs AND :endMs")
    fun observeWasteLossSumBetween(startMs: Long, endMs: Long): Flow<Long>
    @Query("SELECT COUNT(*) FROM seller_orders WHERE created_at BETWEEN :startMs AND :endMs AND (order_status = 'VOIDED' OR payment_status = 'VOID')")
    fun observeVoidedCountBetween(startMs: Long, endMs: Long): Flow<Int>

    @Query("""
        SELECT i.product_id AS productId,
            COALESCE(MAX(NULLIF(i.product_name_snapshot, '')), MAX(m.name_ta), MAX(m.name_en), 'Item #' || i.product_id) AS itemName,
            COALESCE(MAX(m.name_en), '') AS nameEn,
            COALESCE(MAX(m.default_unit), CASE WHEN i.product_id = 0 THEN 'pc' ELSE 'kg' END) AS unit,
            COALESCE(SUM(i.qty_milli - i.returned_qty_milli), 0) AS netQtyMilli,
            COALESCE(SUM(CASE WHEN i.qty_milli > 0 THEN ((i.line_total_paise * (i.qty_milli - i.returned_qty_milli)) + (i.qty_milli / 2)) / i.qty_milli ELSE 0 END), 0) AS grossSalesPaise,
            COALESCE(SUM(((i.unit_cogs_paise * (i.qty_milli - i.returned_qty_milli)) + 500) / 1000), 0) AS totalCogsPaise,
            COUNT(DISTINCT i.order_id) AS billCount
        FROM seller_order_items i
        INNER JOIN seller_orders o ON o.order_id = i.order_id
        LEFT JOIN master_products m ON m.product_id = i.product_id
        WHERE o.created_at BETWEEN :startMs AND :endMs
          AND o.order_status != 'VOIDED' AND o.payment_status != 'VOID'
        GROUP BY i.product_id
        ORDER BY grossSalesPaise DESC
    """)
    fun observeItemwiseSalesBetween(startMs: Long, endMs: Long): Flow<List<ItemwiseSalesRow>>

    @Query("SELECT * FROM seller_stock_ledger WHERE created_at BETWEEN :startMs AND :endMs ORDER BY created_at DESC")
    fun observeStockLedgerBetween(startMs: Long, endMs: Long): Flow<List<SellerStockLedgerEntity>>

    @Query("""
        SELECT o.order_id AS orderId,
            o.receipt_code AS receiptCode,
            o.created_at AS createdAt,
            o.total_paise AS orderTotalPaise,
            o.collected_paise AS orderCollectedPaise,
            o.cash_paise AS orderCashPaise,
            o.upi_paise AS orderUpiPaise,
            o.variance_paise AS orderVariancePaise,
            o.variance_reason AS orderVarianceReason,
            o.payment_mode AS paymentMode,
            o.payment_status AS paymentStatus,
            o.order_status AS orderStatus,
            o.utr_note AS utrNote,
            i.product_id AS productId,
            COALESCE(NULLIF(i.product_name_snapshot, ''), m.name_ta, m.name_en, 'Item #' || i.product_id) AS itemName,
            COALESCE(m.name_en, '') AS nameEn,
            COALESCE(m.category_code, 'MISC') AS categoryCode,
            COALESCE(m.default_unit, CASE WHEN i.product_id = 0 THEN 'pc' ELSE 'kg' END) AS unit,
            i.qty_milli AS qtyMilli,
            i.returned_qty_milli AS returnedQtyMilli,
            i.unit_price_paise AS unitPricePaise,
            i.line_total_paise AS lineTotalPaise,
            i.unit_cogs_paise AS unitCogsPaise,
            i.is_freebie AS isFreebie
        FROM seller_order_items i
        INNER JOIN seller_orders o ON o.order_id = i.order_id
        LEFT JOIN master_products m ON m.product_id = i.product_id
        WHERE o.created_at BETWEEN :startMs AND :endMs
        ORDER BY o.created_at DESC
    """)
    fun observeStaffOrderLinesBetween(startMs: Long, endMs: Long): Flow<List<StaffOrderItemJoinedRow>>

    @Query("SELECT * FROM audit_log WHERE created_at BETWEEN :startMs AND :endMs ORDER BY created_at DESC LIMIT 300")
    fun observeAuditLogsBetween(startMs: Long, endMs: Long): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM seller_expenses WHERE created_at BETWEEN :startMs AND :endMs ORDER BY created_at DESC")
    fun observeExpensesBetween(startMs: Long, endMs: Long): Flow<List<SellerExpenseEntity>>

    @Query("SELECT * FROM seller_waste_log WHERE created_at BETWEEN :startMs AND :endMs ORDER BY created_at DESC")
    fun observeWasteBetween(startMs: Long, endMs: Long): Flow<List<SellerWasteEntity>>

    @Query("SELECT * FROM seller_stock_ledger WHERE entry_type = 'INWARD' AND created_at >= :sinceMs ORDER BY created_at DESC")
    fun observeInwardLedgerSince(sinceMs: Long): Flow<List<SellerStockLedgerEntity>>

    @Query("""
        SELECT a.product_id AS itemA, b.product_id AS itemB, COUNT(DISTINCT a.order_id) AS pairCount
        FROM seller_order_items a
        INNER JOIN seller_order_items b ON a.order_id = b.order_id AND a.product_id < b.product_id
        WHERE a.product_id > 0 AND b.product_id > 0
          AND a.order_id IN (
              SELECT order_id FROM seller_orders
              WHERE order_status != 'VOIDED' AND payment_status != 'VOID'
              ORDER BY order_id DESC LIMIT 300
          )
        GROUP BY a.product_id, b.product_id
        HAVING pairCount >= 2
        ORDER BY pairCount DESC LIMIT 120
    """)
    suspend fun getCoOccurrencePairs(): List<CoOccurrencePairRow>

    @Query("""
        SELECT i.product_id AS productId, COUNT(DISTINCT i.order_id) AS orderCount
        FROM seller_order_items i
        WHERE i.product_id > 0
          AND i.order_id IN (
              SELECT order_id FROM seller_orders
              WHERE order_status != 'VOIDED' AND payment_status != 'VOID'
              ORDER BY order_id DESC LIMIT 300
          )
        GROUP BY i.product_id
    """)
    suspend fun getProductOrderCountsRecent(): List<ProductOrderCountRow>

    @Query("""
        SELECT COUNT(*) FROM (
            SELECT order_id FROM seller_orders
            WHERE order_status != 'VOIDED' AND payment_status != 'VOID'
            ORDER BY order_id DESC LIMIT 300
        )
    """)
    suspend fun getRecentCompletedOrderCount(): Int

    @Query("""
        SELECT * FROM seller_order_items
        WHERE order_id = (
            SELECT order_id FROM seller_orders
            WHERE customer_id = :customerId AND order_status != 'VOIDED' AND payment_status != 'VOID'
            ORDER BY created_at DESC LIMIT 1
        )
    """)
    suspend fun getLastOrderItemsForCustomer(customerId: Long): List<SellerOrderItemEntity>

    @Query("""
        SELECT * FROM seller_order_items
        WHERE order_id = (
            SELECT order_id FROM seller_orders
            WHERE LOWER(buyer_alias) = LOWER(:alias) AND order_status != 'VOIDED' AND payment_status != 'VOID'
            ORDER BY created_at DESC LIMIT 1
        )
    """)
    suspend fun getLastOrderItemsForBuyerAlias(alias: String): List<SellerOrderItemEntity>

    @Query("UPDATE seller_shop_items SET variety_tag = :varietyTag, stock_qty_milli = :stockQtyMilli, stock_status = :stockStatus, quality_grade = :grade, updated_at = :now WHERE product_id = :productId")
    suspend fun updateSellerTierStock(productId: Int, varietyTag: String, stockQtyMilli: Long, stockStatus: Int, grade: String, now: Long)

    @Query("UPDATE seller_order_items SET returned_qty_milli = MIN(qty_milli, returned_qty_milli + :returnDeltaMilli) WHERE id = :itemRowId")
    suspend fun incrementOrderItemReturnedQty(itemRowId: Long, returnDeltaMilli: Long)

    @Query("""
        UPDATE seller_orders
        SET total_paise = :totalPaise,
            original_total_paise = :originalTotalPaise,
            cogs_paise = :cogsPaise,
            collected_paise = :collectedPaise,
            cash_paise = :cashPaise,
            upi_paise = :upiPaise,
            variance_paise = :variancePaise
        WHERE order_id = :orderId
    """)
    suspend fun applyOrderPartialReturn(
        orderId: Long,
        totalPaise: Long,
        originalTotalPaise: Long,
        cogsPaise: Long,
        collectedPaise: Long,
        cashPaise: Long,
        upiPaise: Long,
        variancePaise: Long
    )

    @Transaction
    suspend fun returnSingleOrderItemAtomically(
        orderId: Long, itemRowId: Long, productId: Int, returnDeltaMilli: Long, refundPaise: Long, now: Long
    ) {
        if (returnDeltaMilli <= 0L) return
        val ord = getOrderById(orderId) ?: return
        if (ord.orderStatus == "VOIDED" || ord.paymentStatus == "VOID") return
        val line = getOrderItems(orderId).firstOrNull { it.id == itemRowId } ?: return
        val remQty = (line.qtyMilli - line.returnedQtyMilli).coerceAtLeast(0L)
        val actualReturn = returnDeltaMilli.coerceIn(0L, remQty)
        if (actualReturn <= 0L) return
        incrementOrderItemReturnedQty(itemRowId, actualReturn)
        val returnedCogs = if (productId > 0) com.mecheri636.offline.domain.SellerOperationsEngine.computeLinePaise(actualReturn, line.unitCogsPaise) else 0L
        val adj = com.mecheri636.offline.domain.AccountingMath.computePartialReturnAdjustment(
            ord.totalPaise, ord.originalTotalPaise, ord.cogsPaise, ord.collectedPaise,
            ord.cashPaise, ord.upiPaise, ord.variancePaise, ord.paymentMode, ord.varianceReason,
            refundPaise, returnedCogs
        )
        applyOrderPartialReturn(
            orderId, adj.newTotalPaise, adj.newOriginalTotalPaise, adj.newCogsPaise,
            adj.newCollectedPaise, adj.newCashPaise, adj.newUpiPaise, adj.newVariancePaise
        )
        if (ord.customerId > 0L && adj.udhaarReductionPaise > 0L) {
            reduceUdhaarBalance(ord.customerId, adj.udhaarReductionPaise, now)
        }
        if (productId > 0) {
            val vCode = com.mecheri636.offline.domain.VariantMigrationAndStockHelper.extractVariantCode(line.productNameSnapshot, line.variantCode)
            val variantRow = if (vCode > 0) getSellerVariant(productId, vCode) else null
            if (variantRow != null) {
                val updated = com.mecheri636.offline.domain.VariantMigrationAndStockHelper.applyVariantDelta(variantRow, actualReturn, now)
                updateSellerVariantStock(productId, vCode, updated.stockTracked, updated.stockQtyMilli, updated.isAvailable, now)
                syncParentSummaryFromVariants(productId, now)
            } else {
                val current = getSellerItemById(productId)
                if (current != null) {
                    val tKey = com.mecheri636.offline.domain.TierStockSyncHelper.extractTierKey(line.productNameSnapshot)
                    val synced = com.mecheri636.offline.domain.TierStockSyncHelper.applyDelta(current, tKey, actualReturn)
                    updateSellerTierStock(productId, synced.varietyTag, synced.stockQtyMilli, synced.stockStatus, synced.qualityGrade, now)
                } else {
                    adjustStockDelta(productId, actualReturn, now)
                }
            }
            insertStockLedger(
                SellerStockLedgerEntity(
                    productId = productId, entryType = "RETURN_IN", deltaMilli = actualReturn,
                    unitCostPaise = line.unitCogsPaise, note = "Return ${ord.receiptCode}", createdAt = now
                )
            )
        }
        insertAuditLog(
            AuditLogEntity(
                actionType = "PARTIAL_RETURN", refId = ord.receiptCode,
                summary = "Returned #${productId} (${actualReturn / 1000.0}) -Rs.${refundPaise / 100.0}",
                deltaPaise = -refundPaise, createdAt = now
            )
        )
    }

    // ========== VARIANT MATRIX V3 (UNLIMITED PRODUCT VARIATIONS) ==========

    @Query("SELECT * FROM seller_product_variants WHERE product_id = :productId ORDER BY sort_order ASC, variant_code ASC")
    fun observeSellerVariantsForProduct(productId: Int): Flow<List<SellerProductVariantEntity>>

    @Query("SELECT * FROM seller_product_variants ORDER BY product_id ASC, sort_order ASC, variant_code ASC")
    fun observeAllSellerVariants(): Flow<List<SellerProductVariantEntity>>

    @Query("SELECT * FROM seller_product_variants WHERE product_id = :productId ORDER BY sort_order ASC, variant_code ASC")
    suspend fun getSellerVariantsForProduct(productId: Int): List<SellerProductVariantEntity>

    @Query("SELECT * FROM seller_product_variants WHERE product_id = :productId AND variant_code = :variantCode LIMIT 1")
    suspend fun getSellerVariant(productId: Int, variantCode: Int): SellerProductVariantEntity?

    @Query("SELECT * FROM seller_product_variants ORDER BY product_id ASC, sort_order ASC, variant_code ASC")
    suspend fun getAllSellerVariants(): List<SellerProductVariantEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSellerVariant(variant: SellerProductVariantEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSellerVariants(variants: List<SellerProductVariantEntity>)

    @Query(
        """
        UPDATE seller_product_variants
        SET stock_tracked = :stockTracked,
            stock_qty_milli = :stockQtyMilli,
            is_available = :isAvailable,
            updated_at = :now
        WHERE product_id = :productId AND variant_code = :variantCode
        """
    )
    suspend fun updateSellerVariantStock(
        productId: Int,
        variantCode: Int,
        stockTracked: Boolean,
        stockQtyMilli: Long,
        isAvailable: Boolean,
        now: Long
    )

    @Query("DELETE FROM seller_product_variants WHERE product_id = :productId AND variant_code = :variantCode")
    suspend fun deleteSellerVariant(productId: Int, variantCode: Int)

    @Query("DELETE FROM seller_product_variants WHERE product_id = :productId")
    suspend fun clearSellerVariantsForProduct(productId: Int)

    @Query("UPDATE seller_shop_items SET price_paise = :pricePaise, stock_qty_milli = :stockQtyMilli, stock_status = :stockStatus, updated_at = :now WHERE product_id = :productId")
    suspend fun updateSellerParentSummaryRollup(productId: Int, pricePaise: Long, stockQtyMilli: Long, stockStatus: Int, now: Long)

    @Transaction
    suspend fun syncParentSummaryFromVariants(productId: Int, now: Long) {
        val current = getSellerItemById(productId) ?: return
        val variants = getSellerVariantsForProduct(productId)
        if (variants.isEmpty()) return
        val rollup = com.mecheri636.offline.domain.VariantMigrationAndStockHelper.computeParentRollup(
            variants,
            current.lowStockMilli
        )
        val nextPrice = if (rollup.minLivePricePaise > 0L) rollup.minLivePricePaise else current.pricePaise
        updateSellerParentSummaryRollup(
            productId,
            nextPrice,
            rollup.totalTrackedStockMilli,
            rollup.stockStatus,
            now
        )
    }

    @Transaction
    suspend fun replaceSellerVariantsForProductAtomically(
        productId: Int,
        variants: List<SellerProductVariantEntity>,
        now: Long
    ) {
        clearSellerVariantsForProduct(productId)
        if (variants.isNotEmpty()) {
            upsertSellerVariants(variants.map { it.copy(productId = productId, updatedAt = now) })
            syncParentSummaryFromVariants(productId, now)
        }
    }

    @Transaction
    suspend fun breakSellerBaleToPacksAtomically(
        productId: Int,
        baleVariantCode: Int,
        targetSingleVariantCode: Int,
        balesToBreak: Int,
        now: Long
    ): Boolean {
        val bale = getSellerVariant(productId, baleVariantCode) ?: return false
        val single = getSellerVariant(productId, targetSingleVariantCode) ?: return false
        val res = com.mecheri636.offline.domain.VariantMigrationAndStockHelper.breakBaleEntities(
            bale, single, balesToBreak, now
        ).getOrNull() ?: return false
        updateSellerVariantStock(
            productId, baleVariantCode,
            res.updatedBale.stockTracked, res.updatedBale.stockQtyMilli, res.updatedBale.isAvailable, now
        )
        updateSellerVariantStock(
            productId, targetSingleVariantCode,
            res.updatedSinglePack.stockTracked, res.updatedSinglePack.stockQtyMilli, res.updatedSinglePack.isAvailable, now
        )
        syncParentSummaryFromVariants(productId, now)
        insertAuditLog(
            AuditLogEntity(
                actionType = "BALE_BREAK",
                refId = "#$productId:V$baleVariantCode->V$targetSingleVariantCode",
                summary = "Broke ${res.balesBroken} bale -> +${res.singlePacksAdded} packs",
                deltaPaise = 0L,
                createdAt = now
            )
        )
        return true
    }

    @Query("SELECT * FROM buyer_shop_variants WHERE shop_id = :shopId ORDER BY product_id ASC, sort_order ASC, variant_code ASC")
    fun observeBuyerVariantsForShop(shopId: String): Flow<List<BuyerShopVariantEntity>>

    @Query("SELECT * FROM buyer_shop_variants WHERE shop_id = :shopId AND product_id = :productId ORDER BY sort_order ASC, variant_code ASC")
    fun observeBuyerVariantsForProduct(shopId: String, productId: Int): Flow<List<BuyerShopVariantEntity>>

    @Query("SELECT * FROM buyer_shop_variants WHERE shop_id = :shopId ORDER BY product_id ASC, sort_order ASC, variant_code ASC")
    suspend fun getBuyerVariantsForShop(shopId: String): List<BuyerShopVariantEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBuyerShopVariants(variants: List<BuyerShopVariantEntity>)

    @Query("DELETE FROM buyer_shop_variants WHERE shop_id = :shopId")
    suspend fun clearBuyerShopVariants(shopId: String)

    @Transaction
    suspend fun replaceShopVariantsSnapshot(
        shop: BuyerSavedShopEntity,
        prices: List<BuyerShopPriceEntity>,
        variants: List<BuyerShopVariantEntity>
    ) {
        upsertBuyerSavedShop(shop)
        clearShopPrices(shop.shopId)
        insertShopPrices(prices)
        clearBuyerShopVariants(shop.shopId)
        if (variants.isNotEmpty()) {
            variants.chunked(300).forEach { chunk -> upsertBuyerShopVariants(chunk) }
        }
    }

    @Query("DELETE FROM buyer_shop_variants WHERE shop_id = :shopId AND product_id IN (SELECT product_id FROM master_products WHERE category_code = :categoryCode)")
    suspend fun deleteBuyerShopVariantsForCategory(shopId: String, categoryCode: String)

    @Query("DELETE FROM buyer_shop_variants WHERE shop_id = :shopId AND product_id IN (:productIds)")
    suspend fun deleteBuyerShopVariantsForProducts(shopId: String, productIds: List<Int>)

    @Transaction
    suspend fun mergeShopVariantsSnapshot(
        shop: BuyerSavedShopEntity,
        categoryScope: String,
        prices: List<BuyerShopPriceEntity>,
        variants: List<BuyerShopVariantEntity>
    ) {
        upsertBuyerSavedShop(shop)
        val cleanScope = categoryScope.trim()
        if (cleanScope.isNotEmpty()) {
            deleteBuyerShopVariantsForCategory(shop.shopId, cleanScope)
        }
        val pids = (prices.map { it.productId } + variants.map { it.productId }).distinct()
        if (pids.isNotEmpty()) {
            pids.chunked(300).forEach { chunk -> deleteBuyerShopVariantsForProducts(shop.shopId, chunk) }
        }
        if (prices.isNotEmpty()) {
            insertShopPrices(prices)
        }
        if (variants.isNotEmpty()) {
            variants.chunked(300).forEach { chunk -> upsertBuyerShopVariants(chunk) }
        }
    }

    @Query("SELECT * FROM buyer_cart_variants WHERE shop_id = :shopId ORDER BY product_id ASC, variant_code ASC")
    fun observeBuyerCartVariants(shopId: String): Flow<List<BuyerCartVariantEntity>>

    @Query("SELECT * FROM buyer_cart_variants WHERE shop_id = :shopId ORDER BY product_id ASC, variant_code ASC")
    suspend fun getBuyerCartVariantsOnce(shopId: String): List<BuyerCartVariantEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBuyerCartVariant(item: BuyerCartVariantEntity)

    @Query("DELETE FROM buyer_cart_variants WHERE shop_id = :shopId AND product_id = :productId AND variant_code = :variantCode")
    suspend fun deleteBuyerCartVariant(shopId: String, productId: Int, variantCode: Int)

    @Query("DELETE FROM buyer_cart_variants WHERE shop_id = :shopId AND product_id = :productId")
    suspend fun clearBuyerCartVariantsForProduct(shopId: String, productId: Int)

    @Query("DELETE FROM buyer_cart_variants WHERE shop_id = :shopId")
    suspend fun clearBuyerCartVariantsForShop(shopId: String)

    @Transaction
    suspend fun replaceBuyerCartVariantsSnapshot(shopId: String, items: List<BuyerCartVariantEntity>) {
        clearBuyerCartVariantsForShop(shopId)
        items.forEach { upsertBuyerCartVariant(it.copy(shopId = shopId)) }
    }
}

data class ItemwiseSalesRow(
    val productId: Int,
    val itemName: String,
    val nameEn: String,
    val unit: String,
    val netQtyMilli: Long,
    val grossSalesPaise: Long,
    val totalCogsPaise: Long,
    val billCount: Int
) {
    val netProfitPaise: Long get() = grossSalesPaise - totalCogsPaise
}

data class ProductSuggestionScore(val productId: Int, val score: Int)

data class OrderAggregateRow(
    val completedOrders: Int, val totalSalesPaise: Long, val originalBilledPaise: Long, val totalCogsPaise: Long,
    val cashPaise: Long, val upiPaise: Long, val roundOffPaise: Long, val shortFalsePayPaise: Long,
    val shortFalsePayCount: Int, val udhaarPendingPaise: Long, val pendingPaymentCount: Int
)

data class CoOccurrencePairRow(val itemA: Int, val itemB: Int, val pairCount: Int)
data class ProductOrderCountRow(val productId: Int, val orderCount: Int)
