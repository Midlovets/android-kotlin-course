package ua.kpi.pw06.task23.composables

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.kpi.pw06.task23.components.PreviewDialog
import ua.kpi.pw06.task23.components.Thumbnail
import ua.kpi.pw06.task23.model.EnergyObjects
import ua.kpi.pw06.task23.model.MediaItem
import ua.kpi.pw06.task23.model.formatDate
import ua.kpi.pw06.task23.model.formatSize
import ua.kpi.pw06.task23.viewmodel.MediaViewModel
import ua.kpi.pw06.task23.viewmodel.SortBy
import ua.kpi.pw06.task23.viewmodel.TypeFilter

private val DOC_TYPES = arrayOf(
    "application/pdf",
    "application/msword",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "text/plain"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdvancedApp(vm: MediaViewModel) {
    val state by vm.state.collectAsState()
    val stats by vm.cache.stats.collectAsState()

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.importImage(uri)
    }
    val pickDocument = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importDocument(uri)
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(if (state.grid) 3 else 1),
        modifier = Modifier.statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Енергоаудит: фото та документи об’єкта", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                Text("Об’єкт", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EnergyObjects.all.forEach { Chip(it, state.selectedObject == it) { vm.selectObject(it) } }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = { pickImage.launch("image/*") }) { Text("+ Фото", fontSize = 13.sp) }
                    Button(onClick = { pickDocument.launch(DOC_TYPES) }) { Text("+ Документ", fontSize = 13.sp) }
                    OutlinedButton(onClick = { vm.seedDemo() }) { Text("Демо-файли", fontSize = 13.sp) }
                }
                state.message?.let { Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary) }

                Text("Фільтр і сортування", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TypeFilter.entries.forEach { Chip(it.title, state.filter == it) { vm.setFilter(it) } }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SortBy.entries.forEach { Chip(it.title, state.sortBy == it) { vm.setSort(it) } }
                    Chip(if (state.descending) "▼ спадання" else "▲ зростання", false) { vm.toggleDirection() }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("Галерея", state.grid) { vm.setGrid(true) }
                    Chip("Список", !state.grid) { vm.setGrid(false) }
                }
                Text(
                    "Файлів: ${state.visible.size} із ${state.items.size} · кеш мініатюр: " +
                        "влучань ${stats.hits}, промахів ${stats.misses}, у пам’яті ${stats.entries}",
                    fontSize = 12.sp
                )
                if (state.visible.isEmpty()) {
                    Text("Немає файлів. Додайте фото чи документ або натисніть «Демо-файли».", fontSize = 13.sp)
                }
            }
        }

        items(state.visible, key = { it.file.absolutePath }) { item ->
            if (state.grid) GalleryCell(item, vm) else ListRow(item, vm)
        }
    }

    state.preview?.let { item ->
        PreviewDialog(
            item = item,
            cache = vm.cache,
            onClose = { vm.setPreview(null) },
            onRename = { vm.startRename(item) },
            onDelete = { vm.delete(item) },
            onMessage = { vm.refresh(it) }
        )
    }

    state.renaming?.let { item ->
        RenameDialog(
            item = item,
            error = state.renameError,
            onConfirm = { vm.rename(item, it) },
            onCancel = { vm.cancelRename() }
        )
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val accent = MaterialTheme.colorScheme.primary
    Text(
        text = text,
        fontSize = 13.sp,
        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .background(if (selected) accent else Color.Transparent, shape)
            .border(1.dp, if (selected) accent else MaterialTheme.colorScheme.outline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

@Composable
private fun GalleryCell(item: MediaItem, vm: MediaViewModel) {
    Column(Modifier.clickable { vm.setPreview(item) }, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Thumbnail(item, vm.cache, 300, Modifier.fillMaxWidth().aspectRatio(1f))
        Text(item.name, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(formatDate(item.addedAt).substringBefore(' '), fontSize = 10.sp, color = MaterialTheme.colorScheme.outline)
    }
}

@Composable
private fun ListRow(item: MediaItem, vm: MediaViewModel) {
    Row(
        Modifier.fillMaxWidth().clickable { vm.setPreview(item) },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Thumbnail(item, vm.cache, 200, Modifier.size(64.dp))
        Column {
            Text(item.name, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${item.type.title} · ${formatSize(item.sizeBytes)}", fontSize = 12.sp)
            Text(formatDate(item.addedAt), fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
private fun RenameDialog(item: MediaItem, error: String?, onConfirm: (String) -> Unit, onCancel: () -> Unit) {
    var text by remember(item.file) { mutableStateOf(item.baseName) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Нова назва файлу") },
        text = {
            Column {
                OutlinedTextField(
                    value = text, onValueChange = { text = it }, singleLine = true,
                    isError = error != null, suffix = { Text(if (item.ext.isEmpty()) "" else ".${item.ext}") }
                )
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(text) }) { Text("Зберегти") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Скасувати") } }
    )
}
