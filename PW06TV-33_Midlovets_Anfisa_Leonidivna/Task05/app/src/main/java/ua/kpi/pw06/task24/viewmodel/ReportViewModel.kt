package ua.kpi.pw06.task24.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.kpi.pw06.task24.data.ReportRepository
import ua.kpi.pw06.task24.model.EnergyObjects
import ua.kpi.pw06.task24.model.ReportRequest
import ua.kpi.pw06.task24.model.ReportRow
import ua.kpi.pw06.task24.model.ReportSection
import ua.kpi.pw06.task24.model.SystemType
import ua.kpi.pw06.task24.model.validateRow
import java.io.File

data class ReportUiState(
    val objectName: String = EnergyObjects.all.first(),
    val author: String = "",
    val notes: String = "",
    val rows: List<ReportRow> = emptyList(),
    val sections: Set<ReportSection> = ReportSection.entries.toSet(),
    val reports: List<File> = emptyList(),
    val generating: Boolean = false,
    val message: String? = null,
    val rowError: String? = null,
    val preview: File? = null
)

class ReportViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = ReportRepository(app)

    private val _state = MutableStateFlow(ReportUiState())
    val state: StateFlow<ReportUiState> = _state.asStateFlow()

    init {
        refreshReports()
    }

    private fun refreshReports() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { repo.list() }
            _state.update { it.copy(reports = list) }
        }
    }

    fun setObject(v: String) = _state.update { it.copy(objectName = v) }
    fun setAuthor(v: String) = _state.update { it.copy(author = v) }
    fun setNotes(v: String) = _state.update { it.copy(notes = v) }

    fun toggleSection(s: ReportSection) = _state.update {
        it.copy(sections = if (s in it.sections) it.sections - s else it.sections + s)
    }

    fun addRow(date: String, system: SystemType?, kwh: String, peak: String) {
        val v = validateRow(date, system, kwh, peak)
        val row = v.row
        if (row == null) {
            _state.update { it.copy(rowError = v.error) }
        } else {
            _state.update { it.copy(rows = it.rows + row, rowError = null, message = null) }
        }
    }

    fun seedDemo() = _state.update { it.copy(rows = repo.demoRows(it.objectName), rowError = null, message = "Завантажено демо-дані") }
    fun clearRows() = _state.update { it.copy(rows = emptyList(), message = null) }

    fun generate() {
        val s = _state.value
        val needsData = s.sections.any { it != ReportSection.TITLE }
        val error = when {
            s.sections.isEmpty() -> "Оберіть хоча б один розділ звіту"
            needsData && s.rows.isEmpty() -> "Додайте записи або завантажте демо-дані"
            else -> null
        }
        if (error != null) {
            _state.update { it.copy(message = error) }
            return
        }
        _state.update { it.copy(generating = true, message = null) }
        viewModelScope.launch {
            try {
                val req = ReportRequest(s.objectName, s.author, s.notes, s.rows, s.sections)
                val (file, pages) = withContext(Dispatchers.IO) { repo.generate(req) }
                val list = withContext(Dispatchers.IO) { repo.list() }
                _state.update {
                    it.copy(generating = false, reports = list, preview = file, message = "Звіт сформовано: ${file.name} ($pages стор.)")
                }
            } catch (e: Exception) {
                _state.update { it.copy(generating = false, message = "Не вдалося сформувати звіт: ${e.message ?: e.javaClass.simpleName}") }
            }
        }
    }

    fun openPreview(f: File?) = _state.update { it.copy(preview = f) }

    fun delete(f: File) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo.delete(f) }
            _state.update { it.copy(preview = null) }
            refreshReports()
        }
    }

    fun showMessage(m: String) = _state.update { it.copy(message = m) }
}
