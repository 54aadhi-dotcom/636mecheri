package com.mecheri636.offline.ui.screens

import android.content.*
import android.net.Uri
import android.os.*
import android.print.*
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import com.mecheri636.offline.domain.*
import com.mecheri636.offline.legal.LegalShareDisclaimerHelper
import java.io.FileOutputStream

object ZeroPermShareLauncher {
    fun copy(ctx: Context, label: String, text: String) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(ctx, "Copied to Clipboard", Toast.LENGTH_SHORT).show()
    }
    fun openSms(ctx: Context, phone: String, body: String) {
        val uri = Uri.parse("smsto:${phone.filter { it.isDigit() || it == '+' }}")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply { putExtra("sms_body", LegalShareDisclaimerHelper.appendBilingualDisclaimer(body)) }
        runCatching { ctx.startActivity(intent) }.onFailure { copy(ctx, "SMS", LegalShareDisclaimerHelper.appendBilingualDisclaimer(body)) }
    }
    fun shareText(ctx: Context, subject: String, body: String) {
        val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_SUBJECT, subject); putExtra(Intent.EXTRA_TEXT, LegalShareDisclaimerHelper.appendBilingualDisclaimer(body)) }
        runCatching { ctx.startActivity(Intent.createChooser(i, subject)) }.onFailure { copy(ctx, subject, LegalShareDisclaimerHelper.appendBilingualDisclaimer(body)) }
    }
    fun dial(ctx: Context, phone: String) {
        val d = phone.filter { it.isDigit() || it == '+' }
        if (d.isNotEmpty()) runCatching { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$d"))) }
    }
    fun printPdf(ctx: Context, jobName: String, body: String, paper: ExportPaperSize) {
        val pm = ctx.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val bytes = OfflineExportEngine.buildTextPdfBytes(jobName, LegalShareDisclaimerHelper.appendBilingualDisclaimer(body), paper)
        pm.print(jobName, object : PrintDocumentAdapter() {
            override fun onLayout(o: PrintAttributes?, n: PrintAttributes?, c: CancellationSignal?, cb: LayoutResultCallback, e: Bundle?) {
                cb.onLayoutFinished(PrintDocumentInfo.Builder("$jobName.pdf").setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build(), true)
            }
            override fun onWrite(p: Array<out PageRange>?, dest: ParcelFileDescriptor, c: CancellationSignal?, cb: WriteResultCallback) {
                runCatching { FileOutputStream(dest.fileDescriptor).use { it.write(bytes) }; cb.onWriteFinished(arrayOf(PageRange.ALL_PAGES)) }
                    .onFailure { cb.onWriteFailed(it.message) }
            }
        }, null)
    }
}

@Composable
fun UnifiedPrintSmsHubDialog(
    shopName: String,
    todayOrders: Int,
    todayNetPaise: Long,
    zReportBodyProvider: ((ExportPaperSize) -> String)? = null,
    zReportHtmlRows: List<Pair<String, String>> = emptyList(),
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    var phone by remember { mutableStateOf("") }
    var workflow by remember { mutableStateOf("RECEIPT") }
    var smsMode by remember { mutableStateOf(SmsFormatMode.GSM7_1SMS) }
    var tpl by remember { mutableStateOf("Z_REPORT") }
    var paper by remember { mutableStateOf(ExportPaperSize.THERMAL_80MM) }
    var inkBw by remember { mutableStateOf(true) }

    val smsText = remember(workflow, smsMode, shopName, todayOrders, todayNetPaise) {
        OfflineSmsAndPrintMath.buildSmsWorkflow(workflow, shopName, "Customer", todayNetPaise, "Orders:$todayOrders", smsMode)
    }
    val seg = remember(smsText) { OfflineSmsAndPrintMath.measureSmsSegments(smsText) }
    val printBody = remember(tpl, paper, shopName, todayOrders, todayNetPaise, zReportBodyProvider) {
        if (tpl == "Z_REPORT" && zReportBodyProvider != null) zReportBodyProvider(paper)
        else OfflineSmsAndPrintMath.buildPlainPrintTemplate(tpl, shopName, listOf("Orders: $todayOrders", "Net: ${OfflineSmsAndPrintMath.formatRsGsm(todayNetPaise)}"), "0% Net • 636mecheri")
    }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 8.dp, modifier = Modifier.fillMaxWidth(0.95f).heightIn(max = 640.dp)) {
            Column(Modifier.padding(14.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Print, PDF & Zero-Perm SMS Hub", "Print, PDF & Zero-Perm SMS Hub"), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    TextButton(onDismiss) { Text("Close") }
                }
                OutlinedTextField(phone, { phone = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Phone (Optional for SMS / Dial)", "Phone (Optional for SMS / Dial)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("RECEIPT" to "Receipt", "UDHAAR_DUE" to "Udhaar+", "UDHAAR_REPAY" to "Repay-", "Z_REPORT" to "Z-Report", "TOP_RATES" to "Rates", "ORDER_READY" to "Ready", "LOW_STOCK" to "Mandi").forEach { (k, l) ->
                        FilterChip(workflow == k, { workflow = k }, { Text(l, fontSize = 11.sp) })
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmsFormatMode.values().forEach { m -> FilterChip(smsMode == m, { smsMode = m }, { Text(m.label, fontSize = 11.sp) }) }
                }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(smsText, fontSize = 12.sp)
                        Text("${seg.charCount} chars • ${seg.segments} SMS (${if (seg.isUcs2) "UCS-2" else "GSM-7"})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button({ ZeroPermShareLauncher.openSms(ctx, phone, smsText) }, Modifier.weight(1f), contentPadding = PaddingValues(6.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("SMS", "SMS"), fontSize = 11.sp) }
                    FilledTonalButton({ ZeroPermShareLauncher.shareText(ctx, shopName, smsText) }, Modifier.weight(1f), contentPadding = PaddingValues(6.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Share", "Share"), fontSize = 11.sp) }
                    OutlinedButton({ ZeroPermShareLauncher.copy(ctx, shopName, smsText) }, Modifier.weight(1f), contentPadding = PaddingValues(6.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Copy", "Copy"), fontSize = 11.sp) }
                    OutlinedButton({ ZeroPermShareLauncher.dial(ctx, phone) }, Modifier.weight(1f), contentPadding = PaddingValues(6.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Dial", "Dial"), fontSize = 11.sp) }
                }
                HorizontalDivider()
                Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Offline Print / PDF / HTML (0 Permissions)", "Offline Print / PDF / HTML (0 Permissions)"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("RECEIPT" to "Receipt", "Z_REPORT" to "Z-Report", "UDHAAR_PASSBOOK" to "Passbook", "RATE_POSTER" to "Poster", "SHELF_TAGS" to "Tags", "RECOVERY_SHEET" to "Recovery").forEach { (k, l) ->
                        FilterChip(tpl == k, { tpl = k }, { Text(l, fontSize = 11.sp) })
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExportPaperSize.values().forEach { p -> FilterChip(paper == p, { paper = p }, { Text(p.label, fontSize = 11.sp) }) }
                    FilterChip(inkBw, { inkBw = !inkBw }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Ink-Saver B&W", "Ink-Saver B&W"), fontSize = 11.sp) })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ ZeroPermShareLauncher.printPdf(ctx, "${shopName}_$tpl", printBody, paper) }, Modifier.weight(1f)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🖨 Print / PDF", "🖨 Print / PDF"), fontSize = 12.sp) }
                    OutlinedButton({
                        val htmlRows = if (tpl == "Z_REPORT" && zReportHtmlRows.isNotEmpty()) zReportHtmlRows else listOf("Orders" to "$todayOrders", "Net" to OfflineSmsAndPrintMath.formatRsGsm(todayNetPaise)); val html = OfflineSmsAndPrintMath.buildOfflineHtmlDossier(shopName, tpl, htmlRows, inkBw)
                        ZeroPermShareLauncher.copy(ctx, "HTML", html)
                    }, Modifier.weight(1f)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Copy .HTML", "Copy .HTML"), fontSize = 12.sp) }
                }
            }
        }
    }
}
