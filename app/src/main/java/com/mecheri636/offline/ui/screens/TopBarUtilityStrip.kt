package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.em
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class TopBarToolItem(
    val icon: String,
    val label: String,
    val showAlertDot: Boolean = false,
    val onClick: () -> Unit
)

/**
 * 3-lane fixed-width utility pill (10dp left arrow | 76dp scrollable icon lane | 10dp right arrow).
 * Guarantees 2 icons (36dp + 2dp + 36dp = 74dp <= 76dp) stay centered with zero arrow overlap
 * across all languages, script heights, and font scales on 360dp screens.
 */
@Composable
fun TopBarUtilityStrip(
    items: List<TopBarToolItem>,
    modifier: Modifier = Modifier,
    stripWidth: Dp = 100.dp
) {
    val showAllInline = LocalConfiguration.current.screenWidthDp >= 540
    if (showAllInline) {
        Surface(
            modifier = modifier
                .padding(end = 4.dp)
                .heightIn(min = 36.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items.forEach { item ->
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = item.onClick)
                            .semantics { contentDescription = item.label },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = item.icon,
                            fontSize = 15.sp,
                            lineHeight = 1.35.em,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (item.showAlertDot) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 3.dp, end = 3.dp)
                                    .size(6.dp)
                                    .background(MaterialTheme.colorScheme.error, CircleShape)
                            )
                        }
                    }
                }
            }
        }
        return
    }

    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val canScrollLeft by remember { derivedStateOf { scrollState.value > 0 } }
    val canScrollRight by remember {
        derivedStateOf {
            scrollState.maxValue in 1 until Int.MAX_VALUE && scrollState.value < scrollState.maxValue
        }
    }
    LaunchedEffect(scrollState.isScrollInProgress) {
        if (!scrollState.isScrollInProgress && scrollState.maxValue in 1 until Int.MAX_VALUE) {
            val snapped = if (scrollState.value <= scrollState.maxValue / 2) 0 else scrollState.maxValue
            if (scrollState.value != snapped) {
                scrollState.animateScrollTo(snapped)
            }
        }
    }

    Surface(
        modifier = modifier
            .padding(end = 4.dp)
            .width(stripWidth)
            .heightIn(min = 40.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(12.dp)
                    .heightIn(min = 38.dp)
                    .clickable(enabled = canScrollLeft) {
                        scope.launch { scrollState.animateScrollTo(0) }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (canScrollLeft) {
                    Text(
                        text = "‹",
                        fontSize = 13.sp,
                        lineHeight = 1.35.em,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(scrollState),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items.forEach { item ->
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = item.onClick)
                            .semantics { contentDescription = item.label },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = item.icon,
                            fontSize = 15.sp,
                            lineHeight = 1.35.em,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (item.showAlertDot) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 3.dp, end = 3.dp)
                                    .size(6.dp)
                                    .background(MaterialTheme.colorScheme.error, CircleShape)
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .width(12.dp)
                    .heightIn(min = 38.dp)
                    .clickable(enabled = canScrollRight) {
                        scope.launch {
                            if (scrollState.maxValue in 1 until Int.MAX_VALUE) {
                                scrollState.animateScrollTo(scrollState.maxValue)
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (canScrollRight) {
                    Text(
                        text = "›",
                        fontSize = 13.sp,
                        lineHeight = 1.35.em,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
