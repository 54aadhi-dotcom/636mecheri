package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.ui.catalog.*

/**
 * Amazon-style 1-Tap Thumb-Zone Sort Bottom Sheet.
 * Tapping any option applies immediately and auto-dismisses (no extra Close button needed).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SortDialog(
    current: SortOption,
    onSelect: (SortOption) -> Unit,
    onDismiss: () -> Unit,
    role: UserRole = UserRole.BUYER
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val options = remember(role) {
        SortOption.values().filter { role == UserRole.SELLER || !it.sellerOnly }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp)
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
    CategoryOptionRow("TUBER", "Tubers, Chillies & Aromatics", "கிழங்கு, மிளகாய் & வாசனை"),
    CategoryOptionRow("GREEN", "Greens (Keerai) & Leaves", "கீரை வகைகள் & இலைகள்"),
    CategoryOptionRow("FRUIT", "Fruits", "பழ வகைகள்"),
    CategoryOptionRow("GROC_RICE", "Rice, Dal & Flour", "அரிசி, பருப்பு & மாவு"),
    CategoryOptionRow("GROC_SPICE", "Spices & Masala", "மசாலா & உப்பு"),
    CategoryOptionRow("GROC_OIL", "Cooking Oils", "சமையல் எண்ணெய்"),
    CategoryOptionRow("GROC_SNACK", "Tea & Snacks", "டீ & தின்பண்டம்"),
    CategoryOptionRow("GROC_HOME", "Home & Bath", "வீட்டுப் பொருட்கள்"),
    CategoryOptionRow("DAIRY", "Milk & Dairy", "பால் & பால் பொருட்கள்"),
    CategoryOptionRow("BAKERY", "Bakery & Bread", "பேக்கரி & ரொட்டி"),
    CategoryOptionRow("HOTEL_TIFFIN", "Tiffin & Dosa", "டிபன் & தோசை"),
    CategoryOptionRow("HOTEL_MEAL", "Meals & Rice", "சாப்பாடு & சாதம்"),
    CategoryOptionRow("HOTEL_DRINK", "Tea & Drinks", "டீ & பானங்கள்"),
    CategoryOptionRow("MEAT", "Chicken & Mutton", "கோழி & ஆட்டு இறைச்சி"),
    CategoryOptionRow("FISH", "Fish & Seafood", "மீன் & கடல் உணவு"),
    CategoryOptionRow("EGG", "Eggs", "முட்டை வகைகள்")
)

/**
 * Flipkart-style 2-Pane Split Filter Bottom Sheet + Stepped Price RangeSlider + Live Match Counter.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterDialog(
    filter: CatalogFilterState,
    onApply: (CatalogFilterState) -> Unit,
    onDismiss: () -> Unit,
    role: UserRole = UserRole.BUYER,
    allItems: List<CatalogDisplayItem> = emptyList()
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by remember(filter) { mutableStateOf(filter) }
    var activeTab by remember { mutableStateOf(FilterFacetTab.CATEGORY) }
    var catQuery by remember { mutableStateOf("") }

    // Dynamic max price ceiling for RangeSlider (minimum ₹500, rounded cleanly to ₹50)
    val maxPriceRs = remember(allItems) {
        val rawMaxRs = (allItems.maxOfOrNull { it.pricePaise } ?: 0L) / 100L
        val target = maxOf(500L, rawMaxRs)
        ((target + 49L) / 50L) * 50L
    }
    val maxPriceF = maxPriceRs.toFloat()

    val categoryOptions = remember(allItems) {
        if (allItems.isEmpty()) {
            FALLBACK_CATEGORIES
        } else {
            val grouped = allItems.groupBy { it.categoryCode }
            val orderedCodes = (
                FALLBACK_CATEGORIES.map { it.code } + grouped.keys.sorted()
            ).distinct().filter { it in grouped }
            orderedCodes.map { code ->
                val sample = grouped[code]!!.first()
                CategoryOptionRow(code, sample.categoryEn.ifBlank { code }, sample.categoryTa.ifBlank { sample.categoryEn })
            }
        }
    }

    val unitOptions = remember(allItems) {
        val preferred = listOf("kg", "L", "pc", "bn", "set", "tray")
        if (allItems.isEmpty()) {
            preferred
        } else {
            val present = allItems.map { it.unit.trim() }.filter { it.isNotEmpty() }.toSet()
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
    val liveMatchCount = remember(allItems, role, draft) {
        if (allItems.isEmpty()) -1 else CatalogFilterEngine.apply(allItems, role, draft).size
    }

    // Cross-facet counts so unselected options show accurate live item counts
    val categoryCounts = remember(allItems, role, draft) {
        if (allItems.isEmpty()) emptyMap()
        else CatalogFilterEngine.apply(allItems, role, draft.copy(selectedCategories = emptySet()))
            .groupingBy { it.categoryCode }.eachCount()
    }
    val dietCounts = remember(allItems, role, draft) {
        if (allItems.isEmpty()) emptyMap()
        else CatalogFilterEngine.apply(allItems, role, draft.copy(selectedDiets = emptySet()))
            .groupingBy { CatalogFilterEngine.inferDiet(it) }.eachCount()
    }
    val unitCounts = remember(allItems, role, draft) {
        if (allItems.isEmpty()) emptyMap()
        else CatalogFilterEngine.apply(allItems, role, draft.copy(selectedUnits = emptySet()))
            .groupingBy { it.unit }.eachCount()
    }

    fun badgeForTab(tab: FilterFacetTab): Int = when (tab) {
        FilterFacetTab.CATEGORY -> draft.selectedCategories.size
        FilterFacetTab.PRICE -> if (draft.hasPriceFilter()) 1 else 0
        FilterFacetTab.DIET -> draft.selectedDiets.size
        FilterFacetTab.UNIT -> draft.selectedUnits.size
        FilterFacetTab.STATUS -> if (draft.availabilityFilter != AvailabilityFilter.ALL) 1 else 0
        FilterFacetTab.TYPE -> if (draft.freshnessFilter != FreshnessFilter.ALL) 1 else 0
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.84f)
        ) {
            // Top Header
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
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (draft.activeFacetCount() > 0) {
                        TextButton(onClick = { draft = draft.resetFacets(); catQuery = "" }) {
                            Text(
                                PanIndiaStrings.biText("Clear All", "அனைத்தும் அழி"),
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", modifier = Modifier.size(20.dp))
                    }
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
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$badge",
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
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
                    when (activeTab) {
                        FilterFacetTab.CATEGORY -> {
                            val filteredCats = remember(categoryOptions, catQuery) {
                                val q = catQuery.trim().lowercase()
                                if (q.isEmpty()) categoryOptions
                                else categoryOptions.filter {
                                    it.labelEn.lowercase().contains(q) ||
                                        it.labelTa.lowercase().contains(q) ||
                                        it.code.lowercase().contains(q)
                                }
                            }
                            Column(Modifier.fillMaxSize()) {
                                if (categoryOptions.size >= 8) {
                                    OutlinedTextField(
                                        value = catQuery,
                                        onValueChange = { catQuery = it },
                                        placeholder = {
                                            Text(
                                                PanIndiaStrings.biText("Search category...", "பிரிவு தேடு..."),
                                                fontSize = 12.sp,
                                                maxLines = 1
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
                                }
                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(vertical = 4.dp)
                                ) {
                                    items(filteredCats, key = { it.code }) { cat ->
                                        val sel = cat.code in draft.selectedCategories
                                        val cnt = categoryCounts[cat.code]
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
                                        PanIndiaStrings.biText("All Prices (₹0 – ₹$maxPriceRs+)", "எல்லா விலையும் (₹0 – ₹$maxPriceRs+)")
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
                                                    Text(br.label, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(vertical = 6.dp)
                            ) {
                                items(DietFilter.values().toList(), key = { it.name }) { d ->
                                    val sel = d in draft.selectedDiets
                                    val cnt = dietCounts[d]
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

                        FilterFacetTab.UNIT -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(vertical = 6.dp)
                            ) {
                                items(unitOptions, key = { it }) { u ->
                                    val sel = u in draft.selectedUnits
                                    val cnt = unitCounts[u]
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
                                            text = u,
                                            fontSize = 13.sp,
                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1,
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

                        FilterFacetTab.STATUS -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(vertical = 6.dp)
                            ) {
                                items(statusOptions, key = { it.name }) { st ->
                                    val sel = draft.availabilityFilter == st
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
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp)

            // Sticky Bottom Action Bar (Flipkart Live Count CTA)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        val cleared = filter.resetFacets()
                        draft = cleared
                        catQuery = ""
                        onApply(cleared)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(0.36f)
                        .defaultMinSize(minHeight = 46.dp)
                ) {
                    Text(
                        PanIndiaStrings.current().reset,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = {
                        onApply(draft)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(0.64f)
                        .defaultMinSize(minHeight = 46.dp)
                ) {
                    val ctaText = if (liveMatchCount >= 0) {
                        PanIndiaStrings.biText("Show $liveMatchCount items", "$liveMatchCount பொருட்கள் காட்டு")
                    } else {
                        PanIndiaStrings.biText("Apply", "பயன்படுத்து")
                    }
                    Text(
                        text = ctaText,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(PanIndiaStrings.biText("UI Customization", "காட்சி அமைப்பு")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(PanIndiaStrings.biText("Theme:", "தீம்:"), fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = current.themeMode == AppThemeMode.SUNLIGHT_LIGHT, onClick = { onUpdate { it.copy(themeMode = AppThemeMode.SUNLIGHT_LIGHT) } }, label = { Text(PanIndiaStrings.biText("Light", "வெளிச்சம்")) })
                    FilterChip(selected = current.themeMode == AppThemeMode.OLED_DARK, onClick = { onUpdate { it.copy(themeMode = AppThemeMode.OLED_DARK) } }, label = { Text(PanIndiaStrings.biText("Dark", "இருள்")) })
                }
                Text(PanIndiaStrings.biText("Icon Size:", "ஐகான் அளவு:"), fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = current.iconDensity == IconDensity.SMALL, onClick = { onUpdate { it.copy(iconDensity = IconDensity.SMALL) } }, label = { Text(PanIndiaStrings.biText("Small", "சிறியது")) })
                    FilterChip(selected = current.iconDensity == IconDensity.MEDIUM, onClick = { onUpdate { it.copy(iconDensity = IconDensity.MEDIUM) } }, label = { Text(PanIndiaStrings.biText("Medium", "பெரியது")) })
                }
                Text(PanIndiaStrings.biText("Card Style:", "அட்டை அமைப்பு:"), fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = current.expandStyle == ExpandStyle.INLINE_EXPAND, onClick = { onUpdate { it.copy(expandStyle = ExpandStyle.INLINE_EXPAND) } }, label = { Text(PanIndiaStrings.biText("Inline", "உள்ளேயே")) })
                    FilterChip(selected = current.expandStyle == ExpandStyle.ZOOM_PREVIEW_CARD, onClick = { onUpdate { it.copy(expandStyle = ExpandStyle.ZOOM_PREVIEW_CARD) } }, label = { Text(PanIndiaStrings.biText("Zoom Card", "பெரிய அட்டை")) })
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text(PanIndiaStrings.biText("Done", "முடிந்தது")) } }
    )
}
