package ua.kpi.pw06.task23.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.webkit.MimeTypeMap
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ua.kpi.pw06.task23.data.PdfPreview
import ua.kpi.pw06.task23.data.ThumbnailCache
import ua.kpi.pw06.task23.model.MediaItem
import ua.kpi.pw06.task23.model.MediaType
import ua.kpi.pw06.task23.model.formatDate
import ua.kpi.pw06.task23.model.formatSize

@Composable
fun PreviewDialog(
    item: MediaItem,
    cache: ThumbnailCache,
    onClose: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            shape = MaterialTheme.shapes.large
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(item.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClose) { Text("Закрити") }
                }
                Text(
                    "${item.type.title} · ${formatSize(item.sizeBytes)} · додано ${formatDate(item.addedAt)}",
                    fontSize = 12.sp
                )
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    when {
                        item.type == MediaType.PHOTO -> ZoomableImage(item, cache)
                        item.ext == "pdf" -> PdfViewer(item)
                        else -> Text(
                            "Попередній перегляд для файлів .${item.ext} недоступний у застосунку. Скористайтеся кнопкою «Відкрити».",
                            fontSize = 14.sp
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onRename) { Text("Назва", fontSize = 13.sp) }
                    OutlinedButton(onClick = { openExternally(context, item, onMessage) }) { Text("Відкрити", fontSize = 13.sp) }
                    Button(
                        onClick = { confirmDelete = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) { Text("Видалити", fontSize = 13.sp) }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Видалити файл?") },
            text = { Text(item.name) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Видалити") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Скасувати") } }
        )
    }
}

/** Pinch to zoom (1x-5x), drag to pan, double tap to reset. */
@Composable
private fun ZoomableImage(item: MediaItem, cache: ThumbnailCache) {
    val bitmap by produceState<Bitmap?>(null, item.file.absolutePath, item.addedAt) { value = cache.get(item, 1200) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val b = bitmap
    if (b == null) {
        Text("Завантаження…")
        return
    }
    Image(
        bitmap = b.asImageBitmap(),
        contentDescription = item.name,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 5f)
                    offset = if (scale == 1f) Offset.Zero else offset + pan
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { scale = 1f; offset = Offset.Zero })
            }
            .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y)
    )
}

@Composable
private fun PdfViewer(item: MediaItem) {
    var page by remember { mutableIntStateOf(0) }
    val rendered by produceState<Pair<Bitmap, Int>?>(null, item.file.absolutePath, page) {
        value = withContext(Dispatchers.IO) {
            try { PdfPreview.renderPage(item.file, page, 900) } catch (e: Exception) { null }
        }
    }
    val r = rendered
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (r == null) {
            Text("Завантаження…")
        } else {
            Image(
                bitmap = r.first.asImageBitmap(),
                contentDescription = item.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { page = (page - 1).coerceAtLeast(0) }, enabled = page > 0) { Text("◀") }
                Text("Сторінка ${page + 1} з ${r.second}", fontSize = 13.sp)
                TextButton(onClick = { page = (page + 1).coerceAtMost(r.second - 1) }, enabled = page < r.second - 1) { Text("▶") }
            }
        }
    }
}

private fun openExternally(context: Context, item: MediaItem, onMessage: (String) -> Unit) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.pw06fileprovider", item.file)
    val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(item.ext) ?: "*/*"
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, mime)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        onMessage("Немає застосунку для відкриття файлів .${item.ext}")
    }
}
