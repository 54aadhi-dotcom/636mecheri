package com.mecheri636.offline.qr
import android.graphics.Bitmap
import androidx.compose.runtime.*
import kotlinx.coroutines.*
@Composable
fun rememberAsyncQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
 var bmp by remember { mutableStateOf<Bitmap?>(null) }
 LaunchedEffect(content, sizePx) {
  if (content.isBlank()) { bmp = null; return@LaunchedEffect }
  val next = withContext(Dispatchers.Default) { runCatching { QrBitmapGenerator.generate(content, sizePx) }.getOrNull() }
  if (next != null) bmp = next
 }
 return bmp
}
