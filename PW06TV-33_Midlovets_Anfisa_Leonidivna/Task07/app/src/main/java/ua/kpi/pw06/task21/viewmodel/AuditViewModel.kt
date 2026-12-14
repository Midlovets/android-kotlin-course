package ua.kpi.pw06.task21.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.kpi.pw06.task21.model.IndicatorId
import ua.kpi.pw06.task21.model.computeEfficiency
import kotlin.random.Random

/** Single source of truth for the dashboard. Efficiency is derived, never stored. */
data class AuditState(
    val power: Float = 45f,
    val temperature: Float = 22f,
    val vibration: Float = 0f,
    val live: Boolean = false,
    val selected: IndicatorId? = null
) {
    val efficiency: Float get() = computeEfficiency(power, temperature, vibration)

    fun valueOf(id: IndicatorId): Float = when (id) {
        IndicatorId.POWER -> power
        IndicatorId.TEMPERATURE -> temperature
        IndicatorId.EFFICIENCY -> efficiency
        IndicatorId.VIBRATION -> vibration
    }
}

class AuditViewModel : ViewModel() {

    private val _state = MutableStateFlow(AuditState())
    val state: StateFlow<AuditState> = _state.asStateFlow()

    private var liveJob: Job? = null

    fun setValue(id: IndicatorId, value: Float) {
        when (id) {
            IndicatorId.POWER -> _state.update { it.copy(power = value.coerceIn(0f, 100f)) }
            IndicatorId.TEMPERATURE -> _state.update { it.copy(temperature = value.coerceIn(10f, 35f)) }
            else -> Unit // efficiency is derived, vibration comes from the sensor
        }
    }

    fun onVibration(value: Float) {
        _state.update { it.copy(vibration = value.coerceIn(0f, 100f)) }
    }

    fun select(id: IndicatorId) {
        _state.update { it.copy(selected = if (it.selected == id) null else id) }
    }

    fun setLive(enabled: Boolean) {
        _state.update { it.copy(live = enabled) }
        liveJob?.cancel()
        liveJob = if (enabled) {
            viewModelScope.launch {
                while (true) {
                    delay(1500)
                    _state.update { s ->
                        s.copy(
                            power = (s.power + Random.nextFloat() * 16f - 8f).coerceIn(5f, 100f),
                            temperature = (s.temperature + Random.nextFloat() * 1.6f - 0.8f).coerceIn(10f, 35f)
                        )
                    }
                }
            }
        } else null
    }

    fun reset() {
        liveJob?.cancel()
        liveJob = null
        _state.update { AuditState(vibration = it.vibration) }
    }
}
