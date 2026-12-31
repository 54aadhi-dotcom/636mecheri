package com.mecheri636.offline.ui.screens

import androidx.compose.ui.platform.LocalContext
import com.mecheri636.offline.voice.TtsSpeedPreset
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.ui.catalog.*

/**
 * Amazon-style 1-Tap Thumb-Zone Sort Bottom Sheet.
 * Tapping any option applies immediately and auto-dismisses.
 * Reads Activity navigationBars inset outside ModalBottomSheet to prevent MIUI/Android 3-button overlap.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SortDialog(
    current: SortOption,
    onSelect: (SortOption) -> Unit,
    onDismiss: () -> Unit,
    role: UserRole = UserRole.BUYER
) {
    val isCompactLandscape = LocalConfiguration.current.screenHeightDp < 500
    val parentNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val safeBottomPadding = maxOf(parentNavBottom, if (isCompactLandscape) 12.dp else 48.dp)
    val options = remember(role) {
        SortOption.values().filter { role == UserRole.SELLER || !it.sellerOnly }
    }
    RotationSafeModalBottomSheet(
        onDismissRequest = onDismiss,
        windowInsets = WindowInsets(0, 0, 0, 0),
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = safeBottomPadding + 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = PanIndiaStrings.biText("Sort By", "வரிசைப்படுத்து"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", modifier = Modifier.size(20.dp))
                }
            }
            HorizontalDivider(thickness = 0.5.dp)
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(options, key = { it.name }) { opt ->
                    val selected = opt == current
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else Color.Transparent
                            )
                            .clickable {
                                onSelect(opt)
                                onDismiss()
                            }
                            .defaultMinSize(minHeight = 48.dp)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = PanIndiaStrings.biText(opt.labelEn, opt.labelTa),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (selected) {
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class FilterFacetTab(val labelEn: String, val labelTa: String) {
    CATEGORY("Category", "பிரிவு"),
    PRICE("Price ₹", "விலை ₹"),
    DIET("Diet", "உணவு"),
    UNIT("Unit", "அளவு"),
    STATUS("Status", "நிலை"),
    TYPE("Type", "வகை")
}

private data class CategoryOptionRow(
    val code: String,
    val labelEn: String,
    val labelTa: String
)

private val FALLBACK_CATEGORIES = listOf(
    CategoryOptionRow("VEG", "Vegetables & Gourds", "காய்கறிகள் & கொடிக்காய்கள்"),
    CategoryOptionRow("BEAN", "Beans, Pods & Mushrooms", "அவரை, பயறு & காளான்"),
    CategoryOptionRow("TUBER", "Roots & Tubers", "கிழங்கு வகைகள்"),
    CategoryOptionRow("GREEN", "Fresh Greens (Keerai)", "கீரை வகைகள்"),
    CategoryOptionRow("FRUIT", "Fruits & Flowers", "பழங்கள் & பூக்கள்"),
    CategoryOptionRow("GROC_RICE", "Rice, Dal & Flour", "அரிசி, பருப்பு & மாவு"),
    CategoryOptionRow("GROC_SPICE", "Spices, Masala & Dry Fruits", "மசாலா, பொடி & உலர் பழம்"),
    CategoryOptionRow("GROC_OIL", "Cooking Oils & Ghee", "சமையல் எண்ணெய் & நெய்"),
    CategoryOptionRow("GROC_SNACK", "Tea, Drinks & Snacks", "டீ, பானம் & தின்பண்டம்"),
    CategoryOptionRow("GROC_HOME", "Home, Bath & Pooja", "சுத்தம், பராமரிப்பு & பூஜை"),
    CategoryOptionRow("DAIRY", "Milk, Curd & Dairy", "பால், தயிர் & பனீர்"),
    CategoryOptionRow("BAKERY", "Bakery, Sweets & Ice Cream", "பேக்கரி & இனிப்பு"),
    CategoryOptionRow("HOTEL_TIFFIN", "Tiffin, Dosa & Parotta", "டிபன், தோசை & பரோட்டா"),
    CategoryOptionRow("HOTEL_MEAL", "Meals & Biryani", "சாப்பாடு & பிரியாணி"),
    CategoryOptionRow("HOTEL_DRINK", "Tea, Coffee & Juices", "டீ, காபி & ஜூஸ்"),
    CategoryOptionRow("MEAT", "Chicken & Mutton", "கோழி & ஆட்டுக்கறி"),
    CategoryOptionRow("FISH", "Fish, Seafood & Dry Fish", "மீன் & கருவாடு"),
    CategoryOptionRow("EGG", "Eggs", "முட்டை வகைகள்")
)

private val CATEGORY_SEARCH_ALIASES = mapOf(
    "VEG" to "veg vegetables gourds tomato brinjal onion chilli kaai kai காய்கறி கொடிக்காய்",
    "BEAN" to "beans pods mushrooms avarai payaru kalan அவரை பயறு காளான்",
    "TUBER" to "roots tubers root tuber potato yam ginger garlic onion kilangu kizhangu கிழங்கு வேர்",
    "GREEN" to "greens fresh keerai spinach leaves coriander mint curry leaf ilai கீரை இலை",
    "FRUIT" to "fruits flowers banana mango apple pazham poo பழம் பூ",
    "GROC_RICE" to "rice dal flour millet rava atta arisi paruppu maavu அரிசி பருப்பு மாவு",
    "GROC_SPICE" to "spices masala powder dry fruits nuts salt sugar jaggery மசாலா பொடி உலர் பழம்",
    "GROC_OIL" to "cooking oils oil ghee chekku ennai nei எண்ணெய் நெய்",
    "GROC_SNACK" to "tea drinks snacks biscuits chips mixture murukku டீ பானம் தின்பண்டம்",
    "GROC_HOME" to "home bath pooja soap detergent cleaner wash பூஜை சுத்தம் வீட்டு",
    "DAIRY" to "milk curd dairy paneer butter cheese ghee batter paal thayir பால் தயிர் பனீர்",
    "BAKERY" to "bakery sweets ice cream bread bun cake biscuit puff பேக்கரி இனிப்பு ரொட்டி",
    "HOTEL_TIFFIN" to "tiffin dosa parotta idli pongal vada poori டிபன் தோசை பரோட்டா இட்லி",
    "HOTEL_MEAL" to "meals biryani rice curry sambar gravy சாப்பாடு பிரியாணி குழம்பு",
    "HOTEL_DRINK" to "tea coffee juices sarbath milkshake cool drink டீ காபி ஜூஸ்",
    "MEAT" to "chicken mutton meat goat lamb kari kozhi aadu கோழி ஆட்டுக்கறி இறைச்சி",
    "FISH" to "fish seafood dry fish karuvadu prawn crab meen மீன் கருவாடு இறால் நண்டு",
    "EGG" to "egg eggs country duck muttai முட்டை"
)

/**
 * Flipkart-style 2-Pane Split Filter Bottom Sheet + Stepped Price RangeSlider + Live Cross-Facet Updates.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterDialog(
    filter: CatalogFilterState,
    onApply: (CatalogFilterState) -> Unit,
    onDismiss: () -> Unit,
    role: UserRole = UserRole.BUYER,
    allItems: List<CatalogDisplayItem> = emptyList(),
    activeShopType: String = DualAxisNavigationEngine.ALL_SHOP_TYPE,
    onActiveShopTypeChange: ((String) -> Unit)? = null
) {
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val isCompactLandscape = screenHeightDp < 500
    val parentNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val safeBottomPadding = maxOf(parentNavBottom, if (isCompactLandscape) 8.dp else 48.dp)
    val sheetHeightDp = if (isCompactLandscape) {
        (screenHeightDp * 0.88f).dp.coerceIn(240.dp, 440.dp)
    } else {
        (screenHeightDp * 0.80f).dp.coerceIn(380.dp, 680.dp)
    }
    val langCode = LocalIndiaLang.current.code

    var draft by remember(filter) { mutableStateOf(filter) }
    var draftShopType by remember(activeShopType) {
        mutableStateOf(activeShopType.trim().uppercase().ifEmpty { DualAxisNavigationEngine.ALL_SHOP_TYPE })
    }
    var activeTab by remember { mutableStateOf(FilterFacetTab.CATEGORY) }
    var catQuery by remember { mutableStateOf("") }

    val scopedItems = remember(allItems, draftShopType) {
        if (draftShopType == DualAxisNavigationEngine.ALL_SHOP_TYPE) allItems
        else allItems.filter { ShopTypeRegistry.matchesProduct(draftShopType, it.categoryCode, it.productId) }
    }

    // Dynamic max price ceiling for RangeSlider (minimum ₹500, rounded cleanly to ₹50)
    val maxPriceRs = remember(scopedItems) {
        val rawMaxRs = (scopedItems.maxOfOrNull { it.pricePaise } ?: 0L) / 100L
        val target = maxOf(500L, rawMaxRs)
        ((target + 49L) / 50L) * 50L
    }
    val maxPriceF = maxPriceRs.toFloat()

    val categoryOptions = remember(scopedItems) {
        if (scopedItems.isEmpty()) {
            FALLBACK_CATEGORIES
        } else {
            val grouped = scopedItems.groupBy { it.categoryCode }
            val orderedCodes = DualAxisNavigationEngine.orderSubCategoryCodes(grouped.keys)
            orderedCodes.map { code ->
                val sample = grouped[code]!!.first()
                CategoryOptionRow(code, sample.categoryEn.ifBlank { code }, sample.categoryTa.ifBlank { sample.categoryEn })
            }
        }
    }

    // Precompute lowercase searchable text per category (includes localized display labels, aliases, and item names)
    val categorySearchIndex = remember(categoryOptions, scopedItems, langCode) {
        val itemsByCat = scopedItems.groupBy { it.categoryCode }
        categoryOptions.associate { cat ->
            val dispCurrent = PanIndiaStrings.categoryLabel(cat.code, cat.labelEn, cat.labelTa, langCode)
            val dispEn = PanIndiaStrings.categoryLabel(cat.code, cat.labelEn, cat.labelTa, "en")
            val dispTa = PanIndiaStrings.categoryLabel(cat.code, cat.labelEn, cat.labelTa, "ta")
            val aliasStr = CATEGORY_SEARCH_ALIASES[cat.code.uppercase()].orEmpty()
            val itemText = itemsByCat[cat.code].orEmpty().joinToString(" ") {
                "${it.nameEn} ${it.nameTa} ${it.searchKeywords}"
            }
            cat.code to "$dispCurrent $dispEn $dispTa ${cat.labelEn} ${cat.labelTa} ${cat.code} $aliasStr $itemText".lowercase()
        }
    }

    val unitOptions = remember(scopedItems) {
        val preferred = listOf("kg", "L", "pc", "bn", "set", "tray")
        if (scopedItems.isEmpty()) {
            preferred
        } else {
            val present = scopedItems.map { it.unit.trim() }.filter { it.isNotEmpty() }.toSet()
            (preferred.filter { it in present } + present.filter { it !in preferred }.sorted())
        }
    }

    val statusOptions = remember(role) {
        if (role == UserRole.SELLER) {
            listOf(
                AvailabilityFilter.ALL,
                AvailabilityFilter.ON_ONLY,
                AvailabilityFilter.OFF_ONLY,
                AvailabilityFilter.PRICED_ONLY,
                AvailabilityFilter.NO_PRICE_ONLY
            )
        } else {
            listOf(
                AvailabilityFilter.ALL,
                AvailabilityFilter.ON_ONLY,
                AvailabilityFilter.IN_CART_ONLY
            )
        }
    }

    // Live match count computed via the real CatalogFilterEngine
    val liveMatchCount = remember(scopedItems, role, draft) {
        if (allItems.isEmpty()) -1 else CatalogFilterEngine.apply(scopedItems, role, draft).size
    }

    // Live cross-facet counts across ALL 5 discrete facets so every tab updates immediately
    val categoryCounts = remember(scopedItems, role, draft) {
        if (scopedItems.isEmpty()) emptyMap()
        else CatalogFilterEngine.apply(scopedItems, role, draft.copy(selectedCategories = emptySet()))
            .groupingBy { it.categoryCode }.eachCount()
    }
    val dietCounts = remember(scopedItems, role, draft) {
        if (scopedItems.isEmpty()) emptyMap()
        else CatalogFilterEngine.apply(scopedItems, role, draft.copy(selectedDiets = emptySet()))
            .groupingBy { CatalogFilterEngine.inferDiet(it) }.eachCount()
    }
    val unitCounts = remember(scopedItems, role, draft) {
        if (scopedItems.isEmpty()) emptyMap()
        else CatalogFilterEngine.apply(scopedItems, role, draft.copy(selectedUnits = emptySet()))
            .groupingBy { it.unit }.eachCount()
    }
    val statusCounts = remember(scopedItems, role, draft, statusOptions) {
        if (scopedItems.isEmpty()) emptyMap()
        else statusOptions.associateWith { st ->
            CatalogFilterEngine.apply(scopedItems, role, draft.copy(availabilityFilter = st)).size
        }
    }
    val typeCounts = remember(scopedItems, role, draft) {
        if (scopedItems.isEmpty()) emptyMap()
        else FreshnessFilter.values().associateWith { fr ->
            CatalogFilterEngine.apply(scopedItems, role, draft.copy(freshnessFilter = fr)).size
        }
    }

    // Dynamically keep only categories/diets/units that match active filters (or are currently selected)
    val visibleCategories = remember(categoryOptions, categoryCounts, draft.selectedCategories, scopedItems) {
        if (scopedItems.isEmpty()) categoryOptions
        else categoryOptions.filter { (categoryCounts[it.code] ?: 0) > 0 || it.code in draft.selectedCategories }.distinctBy { it.code }
    }
    val visibleDiets = remember(dietCounts, draft.selectedDiets, scopedItems) {
        val allD = DietFilter.values().toList()
        if (scopedItems.isEmpty()) allD
        else allD.filter { (dietCounts[it] ?: 0) > 0 || it in draft.selectedDiets }
    }
    val visibleUnits = remember(unitOptions, unitCounts, draft.selectedUnits, scopedItems) {
        if (scopedItems.isEmpty()) unitOptions
        else unitOptions.filter { (unitCounts[it] ?: 0) > 0 || it in draft.selectedUnits }.distinct()
    }

    fun badgeForTab(tab: FilterFacetTab): Int = when (tab) {
        FilterFacetTab.CATEGORY -> draft.selectedCategories.size
        FilterFacetTab.PRICE -> if (draft.hasPriceFilter()) 1 else 0
        FilterFacetTab.DIET -> draft.selectedDiets.size
        FilterFacetTab.UNIT -> draft.selectedUnits.size
        FilterFacetTab.STATUS -> if (draft.availabilityFilter != AvailabilityFilter.ALL) 1 else 0
        FilterFacetTab.TYPE -> if (draft.freshnessFilter != FreshnessFilter.ALL) 1 else 0
    }

    RotationSafeModalBottomSheet(
        onDismissRequest = onDismiss,
        windowInsets = WindowInsets(0, 0, 0, 0),
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(sheetHeightDp)
        ) {
            // Clean Top Header (no duplicate Clear All button — Reset lives in footer)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = PanIndiaStrings.biText("Filters", "வடிகட்டிகள்"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val totalActive = draft.activeFacetCount()
                    if (totalActive > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "$totalActive",
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", modifier = Modifier.size(20.dp))
                }
            }

            HorizontalDivider(thickness = 1.dp)

            // Flipkart 2-Pane Split Body
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                // Left Facet Rail (34% width)
                Column(
                    modifier = Modifier
                        .weight(0.34f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .verticalScroll(rememberScrollState())
                ) {
                    FilterFacetTab.values().forEach { tab ->
                        val isSel = tab == activeTab
                        val badge = badgeForTab(tab)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isSel) MaterialTheme.colorScheme.surface else Color.Transparent
                                )
                                .clickable { activeTab = tab }
                                .defaultMinSize(minHeight = 50.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(34.dp)
                                    .background(
                                        if (isSel) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp)
                                    )
                            )
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = PanIndiaStrings.biText(tab.labelEn, tab.labelTa),
                                    fontSize = 12.sp,
                                    fontWeight = if (isSel || badge > 0) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (badge > 0) {
                                    Spacer(Modifier.width(4.dp))
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = "$badge",
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            fontSize = 10.sp,
                                            lineHeight = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }
                }

                VerticalDivider(thickness = 1.dp)

                // Right Selection Pane (66% width)
                Box(
                    modifier = Modifier
                        .weight(0.66f)
                        .fillMaxHeight()
                ) {
                    key(activeTab) {
                    when (activeTab) {
                        FilterFacetTab.CATEGORY -> {
                            val filteredCats = remember(visibleCategories, catQuery, categorySearchIndex) {
                                val q = catQuery.trim().lowercase()
                                if (q.isEmpty()) visibleCategories
                                else {
                                    val tokens = q.split(' ').filter { it.isNotEmpty() }
                                    visibleCategories.filter { cat ->
                                        val hay = categorySearchIndex[cat.code].orEmpty()
                                        tokens.all { tok -> hay.contains(tok) }
                                    }
                                }
                            }
                            Column(Modifier.fillMaxSize()) {
                                if (onActiveShopTypeChange != null) {
                                    val filterShopOpts = remember { ShopTypeOption.values().toList() }
                                    val scopeStripState = androidx.compose.foundation.lazy.rememberLazyListState()
                                    LaunchedEffect(draftShopType) {
                                        val idx = DualAxisNavigationEngine.horizontalStripIndex(draftShopType, filterShopOpts)
                                        scopeStripState.animateScrollToItem((idx - 1).coerceAtLeast(0))
                                    }
                                    androidx.compose.foundation.lazy.LazyRow(
                                        state = scopeStripState,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        item(key = "FLT_ST_ALL") {
                                            val isAll = draftShopType == DualAxisNavigationEngine.ALL_SHOP_TYPE
                                            FilterChip(
                                                selected = isAll,
                                                onClick = {
                                                    draftShopType = DualAxisNavigationEngine.ALL_SHOP_TYPE
                                                    draft = draft.copy(selectedCategories = emptySet())
                                                },
                                                modifier = Modifier.heightIn(min = 32.dp),
                                                border = FilterChipDefaults.filterChipBorder(
                                                    enabled = true,
                                                    selected = isAll,
                                                    borderColor = MaterialTheme.colorScheme.outline,
                                                    selectedBorderColor = MaterialTheme.colorScheme.onSurface,
                                                    borderWidth = 1.dp,
                                                    selectedBorderWidth = 2.dp
                                                ),
                                                label = {
                                                    Text(
                                                        "${if (isAll) "✓ " else ""}🏪 ${PanIndiaStrings.biText("All", "அனைத்து")}",
                                                        fontSize = 10.sp,
                                                        fontWeight = if (isAll) FontWeight.Bold else FontWeight.Normal,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            )
                                        }
                                        items(count = filterShopOpts.size, key = { idx -> "FLT_ST_${filterShopOpts[idx].code}" }) { idx ->
                                            val opt = filterShopOpts[idx]
                                            val isSel = draftShopType == opt.code
                                            FilterChip(
                                                selected = isSel,
                                                onClick = {
                                                    val nextSt = if (isSel) DualAxisNavigationEngine.ALL_SHOP_TYPE else opt.code
                                                    draftShopType = nextSt
                                                    draft = draft.copy(
                                                        selectedCategories = DualAxisNavigationEngine.reconcileSelectedSubCategories(
                                                            draft.selectedCategories,
                                                            nextSt
                                                        )
                                                    )
                                                },
                                                modifier = Modifier.heightIn(min = 32.dp),
                                                border = FilterChipDefaults.filterChipBorder(
                                                    enabled = true,
                                                    selected = isSel,
                                                    borderColor = MaterialTheme.colorScheme.outline,
                                                    selectedBorderColor = MaterialTheme.colorScheme.onSurface,
                                                    borderWidth = 1.dp,
                                                    selectedBorderWidth = 2.dp
                                                ),
                                                label = {
                                                    Text(
                                                        "${if (isSel) "✓ " else ""}${opt.icon} ${PanIndiaStrings.shopTypeText(opt.code)}",
                                                        fontSize = 10.sp,
                                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            )
                                        }
                                    }
                                    HorizontalDivider(thickness = 0.5.dp)
                                }
                                if (visibleCategories.size >= 4 || catQuery.isNotEmpty()) {
                                    OutlinedTextField(
                                        value = catQuery,
                                        onValueChange = { catQuery = it },
                                        placeholder = {
                                            Text(
                                                PanIndiaStrings.biText("Search category...", "பிரிவு தேடு..."),
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Default.Search, null, Modifier.size(16.dp)) },
                                        trailingIcon = if (catQuery.isNotEmpty()) {
                                            {
                                                IconButton(onClick = { catQuery = "" }, modifier = Modifier.size(28.dp)) {
                                                    Icon(Icons.Default.Close, null, Modifier.size(14.dp))
                                                }
                                            }
                                        } else null,
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                    HorizontalDivider(thickness = 0.5.dp)
                                }
                                if (filteredCats.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (catQuery.isNotBlank()) {
                                                PanIndiaStrings.biText("No category matches", "பிரிவு இல்லை") + " '$catQuery'"
                                            } else {
                                                PanIndiaStrings.biText("No categories match active filters", "தற்போதைய வடிகட்டிக்கு பிரிவுகள் இல்லை")
                                            },
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(vertical = 4.dp)
                                    ) {
                                        items(filteredCats, key = { it.code }) { cat ->
                                            val sel = cat.code in draft.selectedCategories
                                            val cnt = categoryCounts[cat.code] ?: 0
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        draft = draft.copy(
                                                            selectedCategories = if (sel) draft.selectedCategories - cat.code else draft.selectedCategories + cat.code
                                                        )
                                                    }
                                                    .defaultMinSize(minHeight = 46.dp)
                                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Checkbox(
                                                    checked = sel,
                                                    onCheckedChange = {
                                                        draft = draft.copy(
                                                            selectedCategories = if (sel) draft.selectedCategories - cat.code else draft.selectedCategories + cat.code
                                                        )
                                                    }
                                                )
                                                Text(
                                                    text = PanIndiaStrings.categoryText(cat.code, cat.labelEn, cat.labelTa),
                                                    fontSize = 13.sp,
                                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (allItems.isNotEmpty()) {
                                                    Text(
                                                        text = "$cnt",
                                                        fontSize = 11.sp,
                                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(start = 6.dp, end = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        FilterFacetTab.PRICE -> {
                            val sliderStartF = (
                                if (draft.hasCustomPrice()) ((draft.customMinPricePaise ?: 0L) / 100L).toFloat()
                                else if (draft.priceBracket != PriceBracket.ALL) (draft.priceBracket.minPaise / 100L).toFloat()
                                else 0f
                            ).coerceIn(0f, maxPriceF)
                            val sliderEndF = (
                                if (draft.hasCustomPrice()) ((draft.customMaxPricePaise ?: (maxPriceRs * 100L)) / 100L).toFloat()
                                else if (draft.priceBracket != PriceBracket.ALL && draft.priceBracket.maxPaise < Long.MAX_VALUE) (draft.priceBracket.maxPaise / 100L).toFloat()
                                else maxPriceF
                            ).coerceIn(sliderStartF, maxPriceF)

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = PanIndiaStrings.biText("Price Range Slider", "விலை வரம்பு ஸ்லைடர்"),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    val rangeTxt = if (!draft.hasPriceFilter()) {
                                        PanIndiaStrings.biText("All Prices", "எல்லா விலையும்") + " (₹0 – ₹$maxPriceRs+)"
                                    } else {
                                        "₹${sliderStartF.toLong()}  —  ₹${sliderEndF.toLong()}"
                                    }
                                    Text(
                                        text = rangeTxt,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                                RangeSlider(
                                    value = sliderStartF..sliderEndF,
                                    onValueChange = { r ->
                                        val sRs = CatalogFilterEngine.snapPriceRupees(r.start)
                                        val eRs = CatalogFilterEngine.snapPriceRupees(r.endInclusive).coerceAtLeast(sRs)
                                        if (sRs <= 0L && eRs >= maxPriceRs) {
                                            draft = draft.copy(
                                                priceBracket = PriceBracket.ALL,
                                                customMinPricePaise = null,
                                                customMaxPricePaise = null
                                            )
                                        } else {
                                            draft = draft.copy(
                                                priceBracket = PriceBracket.ALL,
                                                customMinPricePaise = (sRs * 100L).coerceAtLeast(1L),
                                                customMaxPricePaise = if (eRs >= maxPriceRs) Long.MAX_VALUE else eRs * 100L
                                            )
                                        }
                                    },
                                    valueRange = 0f..maxPriceF,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                HorizontalDivider(thickness = 0.5.dp)
                                Text(
                                    text = PanIndiaStrings.biText("Quick Price Picks", "விரைவு விலை தேர்வு"),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                PriceBracket.values().toList().chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        pair.forEach { br ->
                                            val sel = !draft.hasCustomPrice() && draft.priceBracket == br
                                            FilterChip(
                                                selected = sel,
                                                onClick = {
                                                    draft = draft.copy(
                                                        priceBracket = br,
                                                        customMinPricePaise = null,
                                                        customMaxPricePaise = null
                                                    )
                                                },
                                                label = {
                                                    Text(if (br == PriceBracket.ALL) PanIndiaStrings.biText("All", "அனைத்தும்") + " ₹" else br.label, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        FilterFacetTab.DIET -> {
                            if (visibleDiets.isEmpty()) {
                                Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        PanIndiaStrings.biText("No diet options match active filters", "பொருந்தும் உணவு வகை இல்லை"),
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(vertical = 6.dp)
                                ) {
                                    items(visibleDiets, key = { it.name }) { d ->
                                        val sel = d in draft.selectedDiets
                                        val cnt = dietCounts[d] ?: 0
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    draft = draft.copy(
                                                        selectedDiets = if (sel) draft.selectedDiets - d else draft.selectedDiets + d
                                                    )
                                                }
                                                .defaultMinSize(minHeight = 48.dp)
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = sel,
                                                onCheckedChange = {
                                                    draft = draft.copy(
                                                        selectedDiets = if (sel) draft.selectedDiets - d else draft.selectedDiets + d
                                                    )
                                                }
                                            )
                                            Text(
                                                text = "${d.icon} ${PanIndiaStrings.biText(d.labelEn, d.labelTa)}",
                                                fontSize = 13.sp,
                                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (allItems.isNotEmpty()) {
                                                Text(
                                                    text = "$cnt",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(start = 6.dp, end = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        FilterFacetTab.UNIT -> {
                            if (visibleUnits.isEmpty()) {
                                Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        PanIndiaStrings.biText("No units match active filters", "பொருந்தும் அளவு இல்லை"),
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(vertical = 6.dp)
                                ) {
                                    items(visibleUnits, key = { it }) { u ->
                                        val sel = u in draft.selectedUnits
                                        val cnt = unitCounts[u] ?: 0
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    draft = draft.copy(
                                                        selectedUnits = if (sel) draft.selectedUnits - u else draft.selectedUnits + u
                                                    )
                                                }
                                                .defaultMinSize(minHeight = 46.dp)
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = sel,
                                                onCheckedChange = {
                                                    draft = draft.copy(
                                                        selectedUnits = if (sel) draft.selectedUnits - u else draft.selectedUnits + u
                                                    )
                                                }
                                            )
                                            Text(
                                                text = com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.localizeUnit(u, langCode),
                                                fontSize = 13.sp,
                                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                                maxLines = 1,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (allItems.isNotEmpty()) {
                                                Text(
                                                    text = "$cnt",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(start = 6.dp, end = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        FilterFacetTab.STATUS -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(vertical = 6.dp)
                            ) {
                                items(statusOptions, key = { it.name }) { st ->
                                    val sel = draft.availabilityFilter == st
                                    val cnt = statusCounts[st]
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { draft = draft.copy(availabilityFilter = st) }
                                            .defaultMinSize(minHeight = 48.dp)
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(
                                            selected = sel,
                                            onClick = { draft = draft.copy(availabilityFilter = st) }
                                        )
                                        Text(
                                            text = PanIndiaStrings.biText(st.labelEn, st.labelTa),
                                            fontSize = 13.sp,
                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (cnt != null) {
                                            Text(
                                                text = "$cnt",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(start = 6.dp, end = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        FilterFacetTab.TYPE -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(vertical = 6.dp)
                            ) {
                                items(FreshnessFilter.values().toList(), key = { it.name }) { fr ->
                                    val sel = draft.freshnessFilter == fr
                                    val cnt = typeCounts[fr]
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { draft = draft.copy(freshnessFilter = fr) }
                                            .defaultMinSize(minHeight = 48.dp)
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(
                                            selected = sel,
                                            onClick = { draft = draft.copy(freshnessFilter = fr) }
                                        )
                                        Text(
                                            text = PanIndiaStrings.biText(fr.labelEn, fr.labelTa),
                                            fontSize = 13.sp,
                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (cnt != null) {
                                            Text(
                                                text = "$cnt",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(start = 6.dp, end = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp)

            // Sticky Bottom Action Bar lifted cleanly above system navigation bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 14.dp,
                        end = 14.dp,
                        top = 10.dp,
                        bottom = safeBottomPadding + 8.dp
                    ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        val cleared = filter.resetFacets()
                        draft = cleared
                        draftShopType = DualAxisNavigationEngine.ALL_SHOP_TYPE
                        catQuery = ""
                        onActiveShopTypeChange?.invoke(DualAxisNavigationEngine.ALL_SHOP_TYPE)
                        onApply(cleared)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(0.38f)
                        .defaultMinSize(minHeight = 46.dp)
                ) {
                    Text(
                        PanIndiaStrings.current().reset,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = {
                        val syncedHorizontal = DualAxisNavigationEngine.resolveHorizontalAfterFilterApply(
                            draftShopType,
                            draft.selectedCategories
                        )
                        onActiveShopTypeChange?.invoke(syncedHorizontal)
                        onApply(draft)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(0.62f)
                        .defaultMinSize(minHeight = 46.dp)
                ) {
                    val ctaText = if (liveMatchCount >= 0) {
                        "${PanIndiaUnitStrings.quickText("Show")} ($liveMatchCount)"
                    } else {
                        PanIndiaStrings.biText("Apply", "பயன்படுத்து")
                    }
                    Text(
                        text = ctaText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun VisualCustomizationDialog(
    current: VisualCustomization,
    onUpdate: ((VisualCustomization) -> VisualCustomization) -> Unit,
    onDismiss: () -> Unit
) {
    val vcCtx = LocalContext.current
    val curSpeed = OfflineVoiceHelper.speedPreset
    val isSpeedSpeaking = OfflineVoiceHelper.isSpeakingNow()
    var showVoicePicker by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { OfflineVoiceHelper.ensureSpeedLoaded(vcCtx) }
    DisposableEffect(Unit) {
        onDispose { OfflineVoiceHelper.stop(vcCtx) }
    }
    AlertDialog(
        onDismissRequest = { OfflineVoiceHelper.stop(vcCtx); onDismiss() },
        title = { Text(PanIndiaStrings.biText("UI Customization", "காட்சி அமைப்பு")) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(PanIndiaStrings.biText("Theme:", "தீம்:"), fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(selected = current.themeMode == AppThemeMode.SUNLIGHT_LIGHT, onClick = { onUpdate { it.copy(themeMode = AppThemeMode.SUNLIGHT_LIGHT) } }, label = { Text(PanIndiaStrings.biText("Light", "வெளிச்சம்")) })
                    FilterChip(selected = current.themeMode == AppThemeMode.OLED_DARK, onClick = { onUpdate { it.copy(themeMode = AppThemeMode.OLED_DARK) } }, label = { Text(PanIndiaStrings.biText("Dark", "இருள்")) })
                }
                Text(PanIndiaStrings.biText("Icon Size:", "ஐகான் அளவு:"), fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(selected = current.iconDensity == IconDensity.SMALL, onClick = { onUpdate { it.copy(iconDensity = IconDensity.SMALL) } }, label = { Text(PanIndiaStrings.biText("Small", "சிறியது")) })
                    FilterChip(selected = current.iconDensity == IconDensity.MEDIUM, onClick = { onUpdate { it.copy(iconDensity = IconDensity.MEDIUM) } }, label = { Text(PanIndiaStrings.biText("Medium", "பெரியது")) })
                }
                Text(PanIndiaStrings.biText("Card Style:", "அட்டை அமைப்பு:"), fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(selected = current.expandStyle == ExpandStyle.INLINE_EXPAND, onClick = { onUpdate { it.copy(expandStyle = ExpandStyle.INLINE_EXPAND) } }, label = { Text(PanIndiaStrings.biText("Inline", "உள்ளேயே")) })
                    FilterChip(selected = current.expandStyle == ExpandStyle.ZOOM_PREVIEW_CARD, onClick = { onUpdate { it.copy(expandStyle = ExpandStyle.ZOOM_PREVIEW_CARD) } }, label = { Text(PanIndiaStrings.biText("Zoom Card", "பெரிய அட்டை")) })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        PanIndiaStrings.biText("Voice Speed:", "குரல் வேகம்:"),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (isSpeedSpeaking) {
                                OfflineVoiceHelper.stop(vcCtx)
                            } else {
                                val code = OfflineVoiceHelper.activeLangCode
                                val sample = PanIndiaStrings.bi("Voice speed test", "குரல் வேக சோதனை", code)
                                OfflineVoiceHelper.speakNow(vcCtx, sample, code)
                            }
                        },
                        modifier = Modifier.size(32.dp)
                    ) { Text(if (isSpeedSpeaking) "⏹️" else "🔊", fontSize = 15.sp) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = curSpeed == TtsSpeedPreset.SLOW,
                        onClick = { OfflineVoiceHelper.setSpeed(TtsSpeedPreset.SLOW, vcCtx) },
                        label = { Text("0.85× " + PanIndiaStrings.biText("Slow", "மெதுவாக"), maxLines = 1, softWrap = false) }
                    )
                    FilterChip(
                        selected = curSpeed == TtsSpeedPreset.NORMAL,
                        onClick = { OfflineVoiceHelper.setSpeed(TtsSpeedPreset.NORMAL, vcCtx) },
                        label = { Text("1.0× " + PanIndiaStrings.biText("Normal", "சாதாரணம்"), maxLines = 1, softWrap = false) }
                    )
                    FilterChip(
                        selected = curSpeed == TtsSpeedPreset.FAST,
                        onClick = { OfflineVoiceHelper.setSpeed(TtsSpeedPreset.FAST, vcCtx) },
                        label = { Text("1.15× " + PanIndiaStrings.biText("Fast", "வேகம்"), maxLines = 1, softWrap = false) }
                    )
                }
                OutlinedButton(
                    onClick = { OfflineVoiceHelper.stop(vcCtx); showVoicePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "🎙️ " + PanIndiaStrings.biText("Offline Voice & Quality", "ஆஃப்லைன் குரல் & தரம்"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        confirmButton = { Button(onClick = { OfflineVoiceHelper.stop(vcCtx); onDismiss() }) { Text(PanIndiaStrings.biText("Done", "முடிந்தது")) } }
    )
    if (showVoicePicker) {
        OfflineVoicePickerDialog(
            langCode = OfflineVoiceHelper.activeLangCode,
            onDismiss = { showVoicePicker = false }
        )
    }
}
