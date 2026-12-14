package ua.kpi.pw06.task23.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.kpi.pw06.task23.data.MediaRepository
import ua.kpi.pw06.task23.data.ThumbnailCache
import ua.kpi.pw06.task23.model.EnergyObjects
import ua.kpi.pw06.task23.model.MediaItem
import ua.kpi.pw06.task23.model.MediaType

enum class TypeFilter(val title: String) { ALL("Усі"), PHOTO("Фото"), DOCUMENT("Документи") }

enum class SortBy(val title: String) { DATE("Дата додавання"), NAME("Назва"), TYPE("Тип") }

data class MediaUiState(
    val selectedObject: String = EnergyObjects.all.first(),
    val items: List<MediaItem> = emptyList(),
    val filter: TypeFilter = TypeFilter.ALL,
    val sortBy: SortBy = SortBy.DATE,
    val descending: Boolean = true,
    val grid: Boolean = true,
    val visible: List<MediaItem> = emptyList(),
    val message: String? = null,
    val preview: MediaItem? = null,
    val renaming: MediaItem? = null,
    val renameError: String? = null
)

class MediaViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = MediaRepository(app)
    val cache = ThumbnailCache()

    private val _state = MutableStateFlow(MediaUiState())
    val state: StateFlow<MediaUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    private fun mutate(change: (MediaUiState) -> MediaUiState) {
        _state.update { recompute(change(it)) }
    }

    private fun recompute(s: MediaUiState): MediaUiState {
        val filtered = s.items.filter {
            when (s.filter) {
                TypeFilter.ALL -> true
                TypeFilter.PHOTO -> it.type == MediaType.PHOTO
                TypeFilter.DOCUMENT -> it.type == MediaType.DOCUMENT
            }
        }
        val cmp: Comparator<MediaItem> = when (s.sortBy) {
            SortBy.DATE -> compareBy<MediaItem> { it.addedAt }
            SortBy.NAME -> compareBy<MediaItem> { it.name.lowercase() }
            SortBy.TYPE -> compareBy<MediaItem>({ it.type.ordinal }, { it.addedAt })
        }
        val ordered = if (s.descending) cmp.reversed() else cmp
        return s.copy(visible = filtered.sortedWith(ordered))
    }

    fun refresh(message: String? = null) {
        val obj = _state.value.selectedObject
        viewModelScope.launch {
            val items = withContext(Dispatchers.IO) { repo.list(obj) }
            // ignore a result that arrives after the user has switched to another object
            if (_state.value.selectedObject == obj) {
                mutate { it.copy(items = items, message = message ?: it.message) }
            }
        }
    }

    /** Runs a blocking repository call off the main thread and reloads the list afterwards. */
    private fun <T> io(failure: String, work: () -> T, success: (T) -> String) {
        viewModelScope.launch {
            val msg = try {
                success(withContext(Dispatchers.IO) { work() })
            } catch (e: Exception) {
                "$failure: ${e.message ?: e.javaClass.simpleName}"
            }
            refresh(msg)
        }
    }

    fun selectObject(obj: String) {
        mutate { it.copy(selectedObject = obj, items = emptyList(), preview = null, renaming = null, message = null) }
        refresh()
    }

    fun importImage(uri: Uri) {
        val obj = _state.value.selectedObject
        io("Не вдалося додати фото", { repo.importImage(obj, uri) }) { "Фото додано: ${it.name}" }
    }

    fun importDocument(uri: Uri) {
        val obj = _state.value.selectedObject
        io("Не вдалося додати документ", { repo.importDocument(obj, uri) }) { "Документ додано: ${it.name}" }
    }

    fun seedDemo() {
        val obj = _state.value.selectedObject
        io("Не вдалося створити демо-файли", { repo.seedDemo(obj) }) {
            if (it == 0) "Демо-файли вже додано" else "Додано демо-файлів: $it"
        }
    }

    fun startRename(item: MediaItem) = mutate { it.copy(renaming = item, renameError = null) }
    fun cancelRename() = mutate { it.copy(renaming = null, renameError = null) }

    fun rename(item: MediaItem, newBase: String) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { repo.rename(item, newBase) }
            val renamed = result.item
            if (renamed == null) {
                mutate { it.copy(renameError = result.error) }
                return@launch
            }
            mutate {
                it.copy(
                    renaming = null, renameError = null,
                    preview = if (it.preview?.file == item.file) renamed else it.preview
                )
            }
            refresh("Перейменовано: ${renamed.name}")
        }
    }

    fun delete(item: MediaItem) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { repo.delete(item) }
            mutate { it.copy(preview = null) }
            refresh(if (ok) "Видалено: ${item.name}" else "Не вдалося видалити файл")
        }
    }

    fun setPreview(item: MediaItem?) = mutate { it.copy(preview = item) }
    fun setFilter(f: TypeFilter) = mutate { it.copy(filter = f) }
    fun setSort(s: SortBy) = mutate { it.copy(sortBy = s) }
    fun toggleDirection() = mutate { it.copy(descending = !it.descending) }
    fun setGrid(grid: Boolean) = mutate { it.copy(grid = grid) }
}
