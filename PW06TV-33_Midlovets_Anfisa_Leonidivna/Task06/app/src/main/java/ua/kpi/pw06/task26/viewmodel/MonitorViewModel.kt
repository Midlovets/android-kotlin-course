package ua.kpi.pw06.task26.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.kpi.pw06.task26.data.DeviceSampler
import ua.kpi.pw06.task26.data.LoadGenerator
import ua.kpi.pw06.task26.data.MemoryBallast
import ua.kpi.pw06.task26.data.MonitorPrefs
import ua.kpi.pw06.task26.data.NetworkProbe
import ua.kpi.pw06.task26.data.ThemeMode
import ua.kpi.pw06.task26.model.Kind
import ua.kpi.pw06.task26.model.MAX_POINTS
import ua.kpi.pw06.task26.model.Snapshot
import java.util.Locale

data class MonitorState(
    val latest: Snapshot? = null,
    val history: List<Snapshot> = emptyList(),
    val samples: Int = 0,
    val running: Boolean = true,
    val intervalMs: Long = 1000L,
    val selected: Kind = Kind.CPU,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val loadThreads: Int = 0,
    val maxLoadThreads: Int = 1,
    val ballastMb: Int = 0,
    val networkTesting: Boolean = false,
    val message: String? = null
)

class MonitorViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = MonitorPrefs(app)
    private val sampler = DeviceSampler(app)
    private val load = LoadGenerator()
    private val ballast = MemoryBallast()

    private val _state = MutableStateFlow(
        MonitorState(theme = prefs.theme, intervalMs = prefs.intervalMs, maxLoadThreads = load.maxThreads)
    )
    val state: StateFlow<MonitorState> = _state.asStateFlow()

    private var samplingJob: Job? = null
    private var foreground = false

    /** Sampling runs only while the screen is visible and the user has not paused it. */
    private fun restartSampling() {
        samplingJob?.cancel()
        samplingJob = null
        if (!foreground || !_state.value.running) return
        samplingJob = viewModelScope.launch {
            flow {
                sampler.rebase()
                delay(400)
                while (true) {
                    emit(sampler.sample())
                    delay(_state.value.intervalMs)
                }
            }
                .flowOn(Dispatchers.Default)
                .collect { snap ->
                    _state.update {
                        it.copy(
                            latest = snap,
                            history = (it.history + snap).takeLast(MAX_POINTS),
                            samples = it.samples + 1
                        )
                    }
                }
        }
    }

    fun setActive(active: Boolean) {
        foreground = active
        restartSampling()
    }

    fun togglePause() {
        _state.update { it.copy(running = !it.running) }
        restartSampling()
    }

    fun setInterval(ms: Long) {
        prefs.intervalMs = ms
        _state.update { it.copy(intervalMs = ms) }
        restartSampling()
    }

    fun setTheme(mode: ThemeMode) {
        prefs.theme = mode
        _state.update { it.copy(theme = mode) }
    }

    fun select(kind: Kind) = _state.update { it.copy(selected = kind) }

    fun clearHistory() = _state.update { it.copy(history = emptyList(), samples = 0) }

    fun setLoad(threads: Int) {
        load.setThreads(threads)
        _state.update { it.copy(loadThreads = threads.coerceIn(0, it.maxLoadThreads)) }
    }

    fun addMemory() {
        viewModelScope.launch(Dispatchers.Default) {
            val ok = ballast.add()
            _state.update {
                it.copy(
                    ballastMb = ballast.totalMb,
                    message = if (ok) null else "Купа застосунку заповнена: більше пам’яті виділити не вдалося"
                )
            }
        }
    }

    fun releaseMemory() {
        ballast.clear()
        _state.update { it.copy(ballastMb = 0) }
    }

    fun networkTest() {
        if (_state.value.networkTesting) return
        _state.update { it.copy(networkTesting = true, message = null) }
        viewModelScope.launch {
            val result = NetworkProbe.download()
            val text = result.fold(
                onSuccess = { String.format(Locale.getDefault(), "Завантажено %.1f МБ", it / 1048576f) },
                onFailure = { "Тест мережі не вдався: ${it.message ?: it.javaClass.simpleName} (потрібен дозвіл INTERNET)" }
            )
            _state.update { it.copy(networkTesting = false, message = text) }
        }
    }

    fun dismissMessage() = _state.update { it.copy(message = null) }

    override fun onCleared() {
        load.stop()
        ballast.clear()
        super.onCleared()
    }
}
