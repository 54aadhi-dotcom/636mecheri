package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.ui.catalog.*

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SmartFloatingOverlay(
    uiMode: UiExperienceMode,
    visible: Boolean,
    liveBillPaise: Long,
    privacyVeilOn: Boolean,
    onTogglePos: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenSurvival: () -> Unit,
    onTogglePrivacyVeil: () -> Unit
) {
    if (!visible || uiMode == UiExperienceMode.BASIC) return
    val ctx = LocalContext.current
    var showExplainer by remember { mutableStateOf(false) }
    var dockExpanded by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
        if (uiMode == UiExperienceMode.PRO) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                tonalElevation = 6.dp,
                shadowElevation = 4.dp,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 26.dp)
            ) {
                if (!dockExpanded) {
                    IconButton({ dockExpanded = true }, Modifier.size(width = 34.dp, height = 46.dp)) {
                        Text("⚡▸", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Column(Modifier.padding(vertical = 6.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton({ dockExpanded = false; onTogglePos() }, Modifier.size(36.dp)) { Text("⚡", fontSize = 16.sp) }
                        IconButton({ dockExpanded = false; onOpenControlCenter() }, Modifier.size(36.dp)) { Text("🎛️", fontSize = 15.sp) }
                        IconButton({ onTogglePrivacyVeil() }, Modifier.size(36.dp)) { Text(if (privacyVeilOn) "🔒" else "👁️", fontSize = 15.sp) }
                        IconButton({ dockExpanded = false; onOpenAdmin() }, Modifier.size(36.dp)) { Text("⚙️", fontSize = 15.sp) }
                        IconButton({ dockExpanded = false; onOpenSurvival() }, Modifier.size(36.dp)) { Text("🛠", fontSize = 15.sp) }
                        IconButton({ dockExpanded = false }, Modifier.size(32.dp)) { Text("◂", fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }

        Column(
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 78.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                tonalElevation = 6.dp,
                shadowElevation = 4.dp,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(44.dp).combinedClickable(
                    onClick = {
                        showExplainer = true
                        OfflineVoiceHelper.speak(ctx, "சின்னங்கள் உதவி", "Symbol Guide")
                    }
                )
            ) {
                Box(contentAlignment = Alignment.Center) { Text("🔊👁️", fontSize = 13.sp) }
            }

            if (uiMode == UiExperienceMode.PRO) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    tonalElevation = 8.dp,
                    shadowElevation = 6.dp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.heightIn(min = 48.dp).combinedClickable(
                        onClick = onTogglePos,
                        onLongClick = onOpenControlCenter
                    )
                ) {
                    Box(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                        val txt = if (liveBillPaise > 0L) CatalogFilterEngine.formatRs(liveBillPaise) else "⚡ POS"
                        Text(txt, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                    }
                }
            }
        }
    }

    if (showExplainer) TapToExplainDialog { showExplainer = false }
}
