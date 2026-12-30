package com.mecheri636.offline.ui.catalog
import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
enum class WheelFocusArea { LEFT_WHEEL, RIGHT_WHEEL, GRID }
enum class PickerVisualMode { WHEEL, SHAPE }
@Composable fun <T> MozhiMuthalWheelPanel(items: List<T>, isTamilMode: Boolean, showShapeToggle: Boolean = true, volumeKeyStepEnabled: Boolean = false, onToggleVolumeKeyStep: ((Boolean) -> Unit)? = null, volumeStepEvent: Pair<Int, Int> = 0 to 0, tamilLabel: (T) -> String, englishLabel: (T) -> String, categoryCode: (T) -> String, shapeCode: (T) -> String = { "ROUND" }, onFilteredChange: (List<T>) -> Unit, onGridStep: (Int) -> Unit = {}, prefKey: String? = null, defaultExpanded: Boolean = true, onStatusToast: ((String) -> Unit)? = null, displayLabel: ((T) -> String)? = null) {
    val curLang = LocalIndiaLang.current.code; val i18nRev = PanIndiaI18nStore.currentRevision(); val wheelLabel: (T) -> String = displayLabel ?: englishLabel
    val ctx = LocalContext.current; val sp = remember(ctx) { ctx.getSharedPreferences("mecheri_ui_prefs", Context.MODE_PRIVATE) }
    var isExpanded by remember(prefKey) { mutableStateOf(if (prefKey != null) sp.getBoolean(prefKey, defaultExpanded) else defaultExpanded) }
    var wasVolOn by remember { mutableStateOf(false) }; val lVol by rememberUpdatedState(volumeKeyStepEnabled); val lTog by rememberUpdatedState(onToggleVolumeKeyStep)
    DisposableEffect(Unit) { onDispose { if (lVol) lTog?.invoke(false) } }
    fun setExp(o: Boolean) { if (isExpanded == o) return; isExpanded = o; if (prefKey != null) sp.edit().putBoolean(prefKey, o).apply(); if (!o && volumeKeyStepEnabled) { wasVolOn = true; onToggleVolumeKeyStep?.invoke(false); onStatusToast?.invoke(PanIndiaStrings.bi("Vol paused while wheel hidden", "சக்கரம் மறைந்ததால் ஒலி நிறுத்தப்பட்டது", curLang)) } else if (o && wasVolOn) { wasVolOn = false; onToggleVolumeKeyStep?.invoke(true) } }
    var pickerMode by remember { mutableStateOf(PickerVisualMode.WHEEL) }; var selectedLeft by remember(isTamilMode, curLang) { mutableStateOf(MozhiMuthalEngine.ALL_KEY) }; var selectedRight by remember(isTamilMode, curLang) { mutableStateOf(MozhiMuthalEngine.ALL_KEY) }; var selectedShape by remember { mutableStateOf(ProduceShape.ALL.code) }; var focusArea by remember { mutableStateOf(WheelFocusArea.LEFT_WHEEL) }
    val leftEntries = remember(items, isTamilMode, curLang, i18nRev) { if (isTamilMode) MozhiMuthalEngine.buildTamilLeftGroups(items, tamilLabel) else MozhiMuthalEngine.buildLocalizedLeftCategories(items, curLang, categoryCode) }
    LaunchedEffect(leftEntries) { if (leftEntries.none { it.key == selectedLeft }) { selectedLeft = MozhiMuthalEngine.ALL_KEY; selectedRight = MozhiMuthalEngine.ALL_KEY } }
    val rightEntries = remember(items, isTamilMode, curLang, i18nRev, selectedLeft) { if (isTamilMode) MozhiMuthalEngine.buildTamilRightLetters(items, selectedLeft, tamilLabel) else MozhiMuthalEngine.buildLocalizedRightLetters(items, selectedLeft, curLang, categoryCode, wheelLabel) }
    LaunchedEffect(rightEntries) { if (rightEntries.none { it.key == selectedRight }) selectedRight = MozhiMuthalEngine.ALL_KEY }
    val shapeCounts = remember(items) { items.groupingBy(shapeCode).eachCount() }
    val filteredItems = remember(items, pickerMode, isTamilMode, curLang, i18nRev, selectedLeft, selectedRight, selectedShape) { if (pickerMode == PickerVisualMode.SHAPE && showShapeToggle) { if (selectedShape == ProduceShape.ALL.code) items else items.filter { shapeCode(it) == selectedShape } } else MozhiMuthalEngine.filterByLocalizedWheel(items, curLang, isTamilMode, selectedLeft, selectedRight, tamilLabel, wheelLabel, categoryCode) }
    LaunchedEffect(filteredItems) { onFilteredChange(filteredItems) }
    fun stepFocused(d: Int) { when (focusArea) { WheelFocusArea.LEFT_WHEEL -> { val i = leftEntries.indexOfFirst { it.key == selectedLeft }.coerceAtLeast(0); val nk = leftEntries.getOrNull((i + d).coerceIn(0, (leftEntries.size - 1).coerceAtLeast(0)))?.key ?: MozhiMuthalEngine.ALL_KEY; if (nk != selectedLeft) { selectedLeft = nk; selectedRight = MozhiMuthalEngine.ALL_KEY } }; WheelFocusArea.RIGHT_WHEEL -> { val i = rightEntries.indexOfFirst { it.key == selectedRight }.coerceAtLeast(0); selectedRight = rightEntries.getOrNull((i + d).coerceIn(0, (rightEntries.size - 1).coerceAtLeast(0)))?.key ?: MozhiMuthalEngine.ALL_KEY }; WheelFocusArea.GRID -> onGridStep(d) } }
    LaunchedEffect(volumeStepEvent) { if (isExpanded && volumeKeyStepEnabled && volumeStepEvent.first > 0 && volumeStepEvent.second != 0) stepFocused(volumeStepEvent.second) }
    val hasF = selectedLeft != MozhiMuthalEngine.ALL_KEY || selectedRight != MozhiMuthalEngine.ALL_KEY || selectedShape != ProduceShape.ALL.code
    val leftTagLbl = if (isTamilMode) selectedLeft else PanIndiaStrings.categoryLabel(selectedLeft, selectedLeft, selectedLeft, curLang)
    val tag = when { pickerMode == PickerVisualMode.SHAPE && selectedShape != ProduceShape.ALL.code -> ProduceShape.values().firstOrNull { it.code == selectedShape }?.let { PanIndiaStrings.bi(it.labelEn, it.labelTa, curLang) } ?: selectedShape; selectedLeft != MozhiMuthalEngine.ALL_KEY && selectedRight != MozhiMuthalEngine.ALL_KEY -> "$leftTagLbl/$selectedRight"; selectedLeft != MozhiMuthalEngine.ALL_KEY -> leftTagLbl; selectedRight != MozhiMuthalEngine.ALL_KEY -> selectedRight; else -> "" }
    val hideLbl = PanIndiaStrings.biText("▲ Hide", "▲ மறை"); val wheelLbl = PanIndiaStrings.biText("▼ Wheel", "▼ சக்கரம்"); val togLbl = if (isExpanded) hideLbl else { if (tag.isNotEmpty()) "$wheelLbl • $tag (${filteredItems.size})" else "$wheelLbl (${filteredItems.size})" }
    Surface(tonalElevation = 1.dp, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 3.dp)) {
        Column(Modifier.fillMaxWidth().padding(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(isExpanded, { setExp(!isExpanded) }, { Text(togLbl, fontSize = 11.sp, maxLines = 1, softWrap = false) })
                if (showShapeToggle) FilterChip(pickerMode == PickerVisualMode.SHAPE, { pickerMode = if (pickerMode == PickerVisualMode.SHAPE) PickerVisualMode.WHEEL else PickerVisualMode.SHAPE; if (!isExpanded) setExp(true) }, { Text(PanIndiaStrings.biText("Shape", "வடிவம்"), fontSize = 11.sp, maxLines = 1, softWrap = false) }, leadingIcon = { ShapeCanvasIcon("ROUND", MaterialTheme.colorScheme.primary, 13.dp) })
                if (onToggleVolumeKeyStep != null) FilterChip(volumeKeyStepEnabled, { if (!isExpanded && !volumeKeyStepEnabled) setExp(true); wasVolOn = false; onToggleVolumeKeyStep(!volumeKeyStepEnabled) }, { Text(if (volumeKeyStepEnabled) PanIndiaStrings.biText("Vol ON", "ஒலி ஆன்") else PanIndiaStrings.biText("Vol", "ஒலி"), fontSize = 11.sp, maxLines = 1, softWrap = false) })
                if (hasF) { Spacer(Modifier.width(4.dp)); AssistChip({ selectedLeft = MozhiMuthalEngine.ALL_KEY; selectedRight = MozhiMuthalEngine.ALL_KEY; selectedShape = ProduceShape.ALL.code }, { Text(PanIndiaStrings.biText("✕ All", "✕ அனை"), fontSize = 11.sp, maxLines = 1, softWrap = false) }) }
            }
            if (isExpanded) {
                if (pickerMode == PickerVisualMode.SHAPE && showShapeToggle) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ProduceShape.values().forEach { sh -> val c = if (sh == ProduceShape.ALL) items.size else (shapeCounts[sh.code] ?: 0); if (sh == ProduceShape.ALL || c > 0) { val a = selectedShape == sh.code; Surface(shape = RoundedCornerShape(10.dp), color = if (a) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface, border = BorderStroke(if (a) 1.5.dp else 1.dp, if (a) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.clickable { selectedShape = sh.code }) { Column(Modifier.padding(horizontal = 9.dp, vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) { ShapeCanvasIcon(sh.code, MaterialTheme.colorScheme.primary, 20.dp); Text(if (isTamilMode) sh.labelTa else sh.labelEn, fontSize = 11.sp, fontWeight = if (a) FontWeight.Bold else FontWeight.Normal); Text("$c", fontSize = 10.sp) } } } }
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        CompactRotaryWheel(PanIndiaStrings.biText("Group", "வரிசை"), leftEntries, selectedLeft, focusArea == WheelFocusArea.LEFT_WHEEL, { focusArea = WheelFocusArea.LEFT_WHEEL }, { selectedLeft = it; selectedRight = MozhiMuthalEngine.ALL_KEY; focusArea = WheelFocusArea.LEFT_WHEEL }, Modifier.weight(1f))
                        CompactRotaryWheel(PanIndiaStrings.biText("Letter", "எழுத்து"), rightEntries, selectedRight, focusArea == WheelFocusArea.RIGHT_WHEEL, { focusArea = WheelFocusArea.RIGHT_WHEEL }, { selectedRight = it; focusArea = WheelFocusArea.RIGHT_WHEEL }, Modifier.weight(1f))
                        CompactDPad(focusArea, { focusArea = when (focusArea) { WheelFocusArea.GRID -> WheelFocusArea.RIGHT_WHEEL; WheelFocusArea.RIGHT_WHEEL -> WheelFocusArea.LEFT_WHEEL; WheelFocusArea.LEFT_WHEEL -> WheelFocusArea.GRID } }, { focusArea = when (focusArea) { WheelFocusArea.LEFT_WHEEL -> WheelFocusArea.RIGHT_WHEEL; WheelFocusArea.RIGHT_WHEEL -> WheelFocusArea.GRID; WheelFocusArea.GRID -> WheelFocusArea.LEFT_WHEEL } }, { stepFocused(-1) }, { stepFocused(1) })
                        if (isTamilMode && leftEntries.size > 3) TamilScrubberRail(leftEntries.filter { it.key != MozhiMuthalEngine.ALL_KEY }.map { it.key }, selectedLeft, { selectedLeft = it; selectedRight = MozhiMuthalEngine.ALL_KEY }, Modifier.height(108.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactRotaryWheel(
    title: String,
    entries: List<WheelEntry>,
    selectedKey: String,
    isFocused: Boolean,
    onFocus: () -> Unit,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val itemHeight = 34.dp
    val listState = rememberLazyListState()
    val snapBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val scope = rememberCoroutineScope()
    val selectedIndex = remember(entries, selectedKey) {
        entries.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
    }

    LaunchedEffect(selectedIndex, entries.size) {
        if (entries.isNotEmpty() && !listState.isScrollInProgress && listState.firstVisibleItemIndex != selectedIndex) {
            listState.scrollToItem(selectedIndex)
        }
    }

    // 100% in-memory selection update strictly on settled scroll.
    LaunchedEffect(listState, entries) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { inProgress -> !inProgress }
            .collect {
                val idx = listState.firstVisibleItemIndex.coerceIn(0, (entries.size - 1).coerceAtLeast(0))
                val key = entries.getOrNull(idx)?.key
                if (key != null && key != selectedKey) {
                    onSelect(key)
                }
            }
    }

    Column(
        modifier = modifier
            .border(
                width = if (isFocused) 1.5.dp else 1.dp,
                color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable { onFocus() }
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box(
            modifier = Modifier.fillMaxWidth().height(itemHeight * 3),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        RoundedCornerShape(6.dp)
                    )
            )
            LazyColumn(
                state = listState,
                flingBehavior = snapBehavior,
                contentPadding = PaddingValues(vertical = itemHeight),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(entries, key = { _, e -> e.key }) { idx, entry ->
                    val isSelected = idx == selectedIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(itemHeight)
                            .alpha(if (isSelected) 1f else 0.45f)
                            .clickable {
                                onFocus()
                                onSelect(entry.key)
                                scope.launch { listState.animateScrollToItem(idx) }
                            }
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = entry.label,
                            fontSize = if (isSelected) 13.sp else 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${entry.count}",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactDPad(
    focusArea: WheelFocusArea,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit
) {
    val dpadLang = LocalIndiaLang.current.code
    val focusTag = when (focusArea) {
        WheelFocusArea.LEFT_WHEEL -> PanIndiaUnitStrings.dpadTag("LEFT", dpadLang)
        WheelFocusArea.RIGHT_WHEEL -> PanIndiaUnitStrings.dpadTag("RIGHT", dpadLang)
        WheelFocusArea.GRID -> PanIndiaUnitStrings.dpadTag("GRID", dpadLang)
    }
    Column(
        modifier = Modifier.width(86.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        FilledTonalButton(
            onClick = onUp,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.size(width = 44.dp, height = 30.dp)
        ) { Text("↑", fontWeight = FontWeight.Bold) }
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(
                onClick = onLeft,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(width = 30.dp, height = 30.dp)
            ) { Text("←", fontWeight = FontWeight.Bold) }
            Text(focusTag, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            FilledTonalButton(
                onClick = onRight,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(width = 30.dp, height = 30.dp)
            ) { Text("→", fontWeight = FontWeight.Bold) }
        }
        FilledTonalButton(
            onClick = onDown,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.size(width = 44.dp, height = 30.dp)
        ) { Text("↓", fontWeight = FontWeight.Bold) }
    }
}
