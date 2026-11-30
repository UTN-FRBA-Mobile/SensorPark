package com.sensorpark.app.ui.sensors

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sensorpark.domain.model.DataResult
import com.sensorpark.domain.model.ParkingLot
import com.sensorpark.domain.model.SensorEventOutcome
import com.sensorpark.domain.model.Spot
import com.sensorpark.domain.model.SpotAvailability
import com.sensorpark.domain.repository.ParkingLotRepository
import com.sensorpark.domain.repository.SensorRepository
import com.sensorpark.domain.repository.SpotAvailabilityRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** El último evento informado, para contarle al ADMIN qué pasó. */
data class SensorEventReport(val spotCode: String, val carDetected: Boolean, val outcome: SensorEventOutcome)

/**
 * Herramienta del ADMIN para "sensar" un lugar puntual (CU-13): elige un estacionamiento, un lugar,
 * y dice si el sensor detectó un auto o que se fue. El backend reacciona igual que con el simulador.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SensorConsoleViewModel @Inject constructor(
    parkingLots: ParkingLotRepository,
    private val spots: SpotAvailabilityRepository,
    private val sensors: SensorRepository,
) : ViewModel() {

    val lots: StateFlow<DataResult<List<ParkingLot>>?> = parkingLots.parkingLots()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val chosenLotId = MutableStateFlow<String?>(null)

    /** El estacionamiento elegido; hasta que el ADMIN elija, el primero de la lista. */
    val selectedLotId: StateFlow<String?> = combine(lots, chosenLotId) { result, chosen ->
        val all = (result as? DataResult.Success)?.value.orEmpty()
        chosen?.takeIf { id -> all.any { it.id == id } } ?: all.firstOrNull()?.id
    }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val lotSpots: StateFlow<DataResult<SpotAvailability>?> = selectedLotId
        .flatMapLatest { id -> if (id == null) flowOf(null) else spots.observeSpots(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _workingSpotId = MutableStateFlow<String?>(null)

    /** El lugar con un evento en curso, para deshabilitar sus botones. */
    val workingSpotId: StateFlow<String?> = _workingSpotId.asStateFlow()

    private val _lastReport = MutableStateFlow<SensorEventReport?>(null)
    val lastReport: StateFlow<SensorEventReport?> = _lastReport.asStateFlow()

    fun selectLot(lotId: String) {
        chosenLotId.value = lotId
        _lastReport.value = null
    }

    fun report(spot: Spot, carDetected: Boolean) {
        val lotId = selectedLotId.value ?: return
        if (_workingSpotId.value != null) return
        viewModelScope.launch {
            _workingSpotId.value = spot.id
            val outcome = sensors.reportEvent(lotId, spot.id, carDetected)
            _lastReport.value = SensorEventReport(spot.code, carDetected, outcome)
            _workingSpotId.value = null
        }
    }
}
