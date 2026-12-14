package ua.kpi.pw06.task22.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.kpi.pw06.task22.data.EnergyRepository
import ua.kpi.pw06.task22.model.EnergyRecord
import ua.kpi.pw06.task22.model.StorageFormat
import ua.kpi.pw06.task22.model.SystemType
import ua.kpi.pw06.task22.model.isValidDate
import ua.kpi.pw06.task22.model.isoDaysAgo
import ua.kpi.pw06.task22.model.validateRecord

enum class SortBy(val title: String) {
    DATE("Дата"), BUILDING("Будівля"), KWH("кВт·год"), PEAK("Пік, кВт")
}

data class Filters(
    val from: String = "",
    val to: String = "",
    val building: String? = null,
    val systems: Set<SystemType> = SystemType.entries.toSet()
)

data class UiState(
    val format: StorageFormat = StorageFormat.CSV,
    val all: List<EnergyRecord> = emptyList(),
    val skipped: Int = 0,
    val filters: Filters = Filters(),
    val sortBy: SortBy = SortBy.DATE,
    val descending: Boolean = true,
    val visible: List<EnergyRecord> = emptyList(),
    val message: String? = null,
    val formError: String? = null,
    val loading: Boolean = false
)

class DataViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = EnergyRepository(app.filesDir)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        load(StorageFormat.CSV)
    }

    /** Applies a change and recomputes the filtered, sorted list in one step. */
    private fun mutate(change: (UiState) -> UiState) {
        _state.update { recompute(change(it)) }
    }

    private fun recompute(s: UiState): UiState {
        val f = s.filters
        // an incomplete or invalid date in a text field simply does not limit the period
        val from = f.from.takeIf { isValidDate(it) }
        val to = f.to.takeIf { isValidDate(it) }
        val filtered = s.all.filter {
            (from == null || it.date >= from) &&
                (to == null || it.date <= to) &&
                (f.building == null || it.building == f.building) &&
                it.system in f.systems
        }
        val cmp: Comparator<EnergyRecord> = when (s.sortBy) {
            SortBy.DATE -> compareBy<EnergyRecord> { it.date }
            SortBy.BUILDING -> compareBy<EnergyRecord> { it.building }
            SortBy.KWH -> compareBy<EnergyRecord> { it.kwh }
            SortBy.PEAK -> compareBy<EnergyRecord> { it.peakKw }
        }
        return s.copy(visible = filtered.sortedWith(if (s.descending) cmp.reversed() else cmp))
    }

    fun load(format: StorageFormat) {
        viewModelScope.launch {
            mutate { it.copy(loading = true) }
            val r = repo.load(format)
            mutate {
                it.copy(
                    format = format, all = r.records, skipped = r.skipped, loading = false,
                    message = r.error ?: if (r.skipped > 0) "Пропущено некоректних рядків: ${r.skipped}" else null
                )
            }
        }
    }

    fun addRecord(date: String, building: String, system: SystemType?, kwh: String, peak: String) {
        val v = validateRecord(date, building, system, kwh, peak)
        val rec = v.record
        if (rec == null) {
            mutate { it.copy(formError = v.error) }
            return
        }
        replaceAll(_state.value.all + rec, "Запис додано")
    }

    fun seedDemo() = replaceAll(repo.demoData(), "Завантажено демо-дані")

    fun clearAll() = replaceAll(emptyList(), "Файл очищено")

    private fun replaceAll(list: List<EnergyRecord>, okMessage: String) {
        viewModelScope.launch {
            val err = repo.save(_state.value.format, list)
            mutate { it.copy(all = list, skipped = 0, formError = null, message = err ?: okMessage) }
        }
    }

    /** Saves the current data in the other format and switches to it. */
    fun convert() {
        val other = if (_state.value.format == StorageFormat.CSV) StorageFormat.JSON else StorageFormat.CSV
        viewModelScope.launch {
            val err = repo.save(other, _state.value.all)
            mutate {
                it.copy(
                    format = other,
                    message = err ?: "Дані збережено у ${other.title} (${repo.fileFor(other).name})"
                )
            }
        }
    }

    fun setFrom(v: String) = mutate { it.copy(filters = it.filters.copy(from = v)) }
    fun setTo(v: String) = mutate { it.copy(filters = it.filters.copy(to = v)) }
    fun setBuilding(b: String?) = mutate { it.copy(filters = it.filters.copy(building = b)) }

    fun toggleSystem(s: SystemType) = mutate {
        val cur = it.filters.systems
        it.copy(filters = it.filters.copy(systems = if (s in cur) cur - s else cur + s))
    }

    /** Period presets: the last [days] days up to today, or no limits when null. */
    fun setPreset(days: Int?) = mutate {
        it.copy(
            filters = it.filters.copy(
                from = if (days == null) "" else isoDaysAgo(days - 1),
                to = if (days == null) "" else isoDaysAgo(0)
            )
        )
    }

    fun setSort(by: SortBy) = mutate { it.copy(sortBy = by) }
    fun toggleDirection() = mutate { it.copy(descending = !it.descending) }
    fun dismissMessage() = mutate { it.copy(message = null) }
}
