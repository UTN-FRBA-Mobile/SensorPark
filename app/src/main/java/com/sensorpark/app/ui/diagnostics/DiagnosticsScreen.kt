package com.sensorpark.app.ui.diagnostics

import com.sensorpark.domain.model.SpotType
import com.sensorpark.core.ui.components.label
import com.sensorpark.core.ui.components.formatDistance
import com.sensorpark.core.ui.components.message
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.rememberCameraPositionState
import com.sensorpark.core.ui.theme.SensorParkTheme
import com.sensorpark.domain.model.DataResult
import com.sensorpark.domain.model.NearbyParkingLot

private val BuenosAires = LatLng(-34.6037, -58.3816)
private val SimulatorIntervals = listOf(3, 5, 10, 15, 30)

/** Lista de chequeos de la configuración de Firebase y Maps. */
@Composable
fun DiagnosticsScreen(vm: DiagnosticsViewModel = hiltViewModel()) {
    val checks by vm.checks.collectAsStateWithLifecycle()
    val simulator by vm.simulator.collectAsStateWithLifecycle()
    val parkingLots by vm.parkingLots.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Diagnóstico de configuración",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
        )

        SimulatorControlCard(
            config = simulator,
            onToggleActive = { active -> vm.setSimulatorPaused(!active) },
            onSelectScenario = vm::setSimulatorScenario,
            onSelectInterval = vm::setSimulatorInterval,
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                checks.forEach { CheckRow(it) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = vm::sendTestPush, shape = CircleShape) { Text("Enviar push de prueba") }
                    OutlinedButton(onClick = vm::runChecks, shape = CircleShape) { Text("Reintentar") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = vm::loadSeed, shape = CircleShape) { Text("Cargar datos semilla") }
                }
            }
        }

        ParkingLots(parkingLots)

        Text("Maps", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
        Text(
            "Si el mapa se ve gris, falta MAPS_API_KEY en local.properties o está mal restringida.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        GoogleMap(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp),
            cameraPositionState = rememberCameraPositionState {
                position = CameraPosition.fromLatLngZoom(BuenosAires, 12f)
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SimulatorControlCard(
    config: SimulatorConfig,
    onToggleActive: (Boolean) -> Unit,
    onSelectScenario: (SimulatorScenario) -> Unit,
    onSelectInterval: (Int) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (!config.paused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Simulador de sensores",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    config.statusMessage?.let { status ->
                        Text(
                            text = status,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (!config.paused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = !config.paused,
                    onCheckedChange = onToggleActive,
                    enabled = config.canControl,
                )
            }

            if (config.canControl) {
                Text(
                    text = "Escenario",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SimulatorScenario.entries.forEach { scenario ->
                        FilterChip(
                            selected = config.scenario == scenario,
                            onClick = { onSelectScenario(scenario) },
                            label = { Text(scenario.label) },
                        )
                    }
                }

                Text(
                    text = "Intervalo entre ticks",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SimulatorIntervals.forEach { seconds ->
                        FilterChip(
                            selected = config.intervalSeconds == seconds,
                            onClick = { onSelectInterval(seconds) },
                            label = { Text("${seconds} s") },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ParkingLots(result: DataResult<List<NearbyParkingLot>>?) {
    Text("Estacionamientos en vivo", style = MaterialTheme.typography.titleSmall)
    when (result) {
        null -> Text("Cargando…", style = MaterialTheme.typography.bodySmall)
        is DataResult.Failure -> Text(result.reason.message(), color = MaterialTheme.colorScheme.error)
        is DataResult.Success -> {
            if (result.value.isEmpty()) {
                Text("No hay estacionamientos: ¿se cargó la semilla?", style = MaterialTheme.typography.bodySmall)
            }
            // Los tipos con su nombre en español ("Moto", no MOTORCYCLE).
            val typeLabels = SpotType.entries.associateWith { it.label() }
            result.value.forEach { (lot, distance) ->
                Column {
                    Text(
                        "${lot.name}: ${lot.freeSpots}/${lot.capacity} libres · a ${formatDistance(distance)}",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        lot.freeSpotsByType.entries.joinToString(" · ") { (type, free) -> "${typeLabels[type]} $free/${lot.capacityOf(type)}" },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun CheckRow(check: Check) {
    val (mark, color) = when (check.status) {
//        CheckStatus.OK -> "✓" to Green
        CheckStatus.OK -> "✓" to SensorParkTheme.colors.positive.content
        CheckStatus.ERROR -> "✗" to MaterialTheme.colorScheme.error
        CheckStatus.RUNNING -> "…" to MaterialTheme.colorScheme.onSurfaceVariant
        CheckStatus.NOT_RUN -> "–" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column {
        Text("$mark ${check.name}", color = color, style = MaterialTheme.typography.bodyLarge)
        if (check.detail.isNotEmpty()) {
            Text(check.detail, style = MaterialTheme.typography.bodySmall)
        }
    }
}
