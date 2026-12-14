package ua.kpi.pw06.task23.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.kpi.pw06.task23.data.ThumbnailCache
import ua.kpi.pw06.task23.model.MediaItem

/** Loads the bitmap through the cache off the main thread; the extension label is shown until it is ready. */
@Composable
fun Thumbnail(item: MediaItem, cache: ThumbnailCache, px: Int, modifier: Modifier = Modifier) {
    val bitmap by produceState<Bitmap?>(null, item.file.absolutePath, item.addedAt, item.sizeBytes) {
        value = cache.get(item, px)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val b = bitmap
        if (b != null) {
            Image(
                bitmap = b.asImageBitmap(),
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(item.ext.uppercase(), fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
    }
}
