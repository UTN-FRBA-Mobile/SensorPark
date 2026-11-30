package com.sensorpark.app.ui.sensors

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sensorpark.app.R
import com.sensorpark.core.ui.components.SpotStatusChip
import com.sensorpark.core.ui.components.label
import com.sensorpark.domain.model.DataErrorReason
import com.sensorpark.domain.model.DataResult
import com.sensorpark.domain.model.SensorEventOutcome
import com.sensorpark.domain.model.SensorEventRejection
import com.sensorpark.domain.model.Spot
import com.sensorpark.domain.model.SpotStatus

/**
 * Sensores (sólo ADMIN): elegir un estacionamiento y un lugar, y decir qué detectó su sensor. Sirve
 * para mostrar CU-13 sin esperar al simulador: un auto en un lugar con una reserva por llegar le
 * manda al conductor el aviso para confirmar su llegada.
 */
@Composable
fun SensorConsoleScreen(vm: SensorConsoleViewModel = hiltViewModel()) {
    val lots by vm.lots.collectAsStateWithLifecycle()
    val selectedLotId by vm.selectedLotId.collectAsStateWithLifecycle()
    val lotSpots by vm.lotSpots.collectAsStateWithLifecycle()
    val workingSpotId by vm.workingSpotId.collectAsStateWithLifecycle()
    val lastReport by vm.lastReport.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.sensors_title),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = stringResource(R.string.sensors_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        when (val result = lots) {
            null -> item { Loading() }
            is DataResult.Failure -> item { Notice(stringResource(R.string.sensors_lots_failure)) }
            is DataResult.Success -> {
                if (result.value.isEmpty()) {
                    item { Notice(stringResource(R.string.sensors_no_lots)) }
                } else {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(result.value, key = { it.id }) { lot ->
                                FilterChip(
                                    selected = lot.id == selectedLotId,
                                    onClick = { vm.selectLot(lot.id) },
                                    label = { Text(lot.name) },
                                )
                            }
                        }
                    }
                }
            }
        }

        lastReport?.let { report -> item { ReportCard(report) } }

        when (val result = lotSpots) {
            null -> if (selectedLotId != null) item { Loading() }
            is DataResult.Failure -> item { Notice(stringResource(R.string.sensors_spots_failure)) }
            is DataResult.Success -> {
                val spots = result.value.spots
                if (spots.isEmpty()) {
                    item { Notice(stringResource(R.string.sensors_no_spots)) }
                } else {
                    items(spots, key = { it.id }) { spot ->
                        SpotRow(
                            spot = spot,
                            working = workingSpotId == spot.id,
                            enabled = workingSpotId == null,
                            onCarArrives = { vm.report(spot, carDetected = true) },
                            onCarLeaves = { vm.report(spot, carDetected = false) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotRow(
    spot: Spot,
    working: Boolean,
    enabled: Boolean,
    onCarArrives: () -> Unit,
    onCarLeaves: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.sensors_spot, spot.code),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = spot.type.label(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (working) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                SpotStatusChip(status = spot.status)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val arrives = stringResource(R.string.sensors_car_arrives_for, spot.code)
                val leaves = stringResource(R.string.sensors_car_leaves_for, spot.code)
                OutlinedButton(
                    onClick = onCarArrives,
                    enabled = enabled && spot.status in ARRIVAL_STATUSES,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f).semantics { contentDescription = arrives },
                ) { Text(stringResource(R.string.sensors_car_arrives)) }
                OutlinedButton(
                    onClick = onCarLeaves,
                    enabled = enabled && spot.status == SpotStatus.OCCUPIED,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f).semantics { contentDescription = leaves },
                ) { Text(stringResource(R.string.sensors_car_leaves)) }
            }
        }
    }
}

@Composable
private fun ReportCard(report: SensorEventReport) {
    val outcome = report.outcome
    val text = when (outcome) {
        is SensorEventOutcome.Applied -> {
            val status = outcome.status.label().lowercase()
            when {
                !outcome.changed -> stringResource(R.string.sensors_report_unchanged, report.spotCode, status)
                report.carDetected -> stringResource(R.string.sensors_report_arrived, report.spotCode, status)
                else -> stringResource(R.string.sensors_report_left, report.spotCode, status)
            }
        }
        is SensorEventOutcome.Rejected -> when (outcome.reason) {
            SensorEventRejection.OUT_OF_SERVICE -> stringResource(R.string.sensors_report_out_of_service, report.spotCode)
            SensorEventRejection.IN_USE -> stringResource(R.string.sensors_report_in_use, report.spotCode)
        }
        is SensorEventOutcome.Failed -> when (outcome.reason) {
            DataErrorReason.PERMISSION_DENIED -> stringResource(R.string.sensors_error_permission)
            DataErrorReason.NO_CONNECTION -> stringResource(R.string.sensors_error_no_connection)
            else -> stringResource(R.string.sensors_error_unknown)
        }
    }
    val isError = outcome !is SensorEventOutcome.Applied
    Card(
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
            contentColor = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
        Text(text = text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
    }
}

@Composable
private fun Notice(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Loading() {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        CircularProgressIndicator()
    }
}

/** Un auto puede llegar a un lugar libre o reservado; ocupado ya está, y fuera de servicio no informa. */
private val ARRIVAL_STATUSES = setOf(SpotStatus.FREE, SpotStatus.RESERVED)
