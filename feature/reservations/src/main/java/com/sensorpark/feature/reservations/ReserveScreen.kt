package com.sensorpark.feature.reservations

import androidx.compose.ui.res.pluralStringResource
import com.sensorpark.core.ui.components.scheduleText
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.sensorpark.core.ui.components.ScreenHeader
import com.sensorpark.core.ui.components.SpotBadgeSize
import com.sensorpark.core.ui.components.SpotCodeBadge
import com.sensorpark.core.ui.components.SpotTypeTag
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import com.sensorpark.core.ui.components.PrimaryButton
import com.sensorpark.core.ui.components.ReservationStatusBadge
import com.sensorpark.domain.model.ReservationStatus
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sensorpark.core.ui.components.AvailabilityBadge
import com.sensorpark.core.ui.components.ErrorContent
import com.sensorpark.core.ui.components.LoadingContent
import com.sensorpark.core.ui.components.formatAmount
import com.sensorpark.core.ui.components.formatDistance
import com.sensorpark.core.ui.components.formatDurationMinutes
import com.sensorpark.core.ui.components.formatTime
import com.sensorpark.core.ui.components.label
import com.sensorpark.core.ui.components.message
import com.sensorpark.domain.model.ReservationConfirmation
import com.sensorpark.domain.model.WaitlistPosition
import com.sensorpark.domain.reservation.ReservationRules
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/**
 * Pantalla "Reservar" (CU-04). Se llega desde el detalle de un estacionamiento. Al confirmar, la
 * reserva aparece en "Mis reservas" y el teléfono dispara el aviso, el recordatorio y la geocerca.
 */
@Composable
fun ReserveScreen(
    parkingLotId: String,
    onOpenMyReservations: () -> Unit,
    vm: ReserveViewModel = hiltViewModel(),
    /** El lugar que se tocó en el plano del estacionamiento, si se llegó desde ahí. */
    spot: PickedSpot? = null,
    onBack: (() -> Unit)? = null,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(parkingLotId, spot) { vm.load(parkingLotId, spot) }

    val confirmation = state.confirmation
    val failure = state.failure
    when {
        state.loading -> LoadingContent()
        state.parkingLot == null && failure != null -> ErrorContent(failure, onRetry = { vm.load(parkingLotId, spot) })
        confirmation != null -> Confirmation(state, confirmation, onOpenMyReservations)
        else -> Form(state, vm, onOpenMyReservations, onBack)
    }
}

@Composable
private fun Form(state: ReserveState, vm: ReserveViewModel, onOpenMyReservations: () -> Unit, onBack: (() -> Unit)?) {
    var pickingDate by remember { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = stringResource(R.string.reserve_title),
            subtitle = state.parkingLot?.name,
            onBack = onBack,
        )
        // Lo que se elige scrollea; el resumen y el botón (o el motivo del rechazo) quedan fijos abajo.
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val picked = state.picked
            if (picked != null) PickedSpotType(picked, onChange = vm::clearPickedSpot)

            SectionTitle(stringResource(R.string.reserve_when))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FieldButton(
                    label = stringResource(R.string.reserve_day_label),
                    value = stringResource(R.string.reserve_day_value, state.form.date.dayOfMonth, state.form.date.monthValue),
                    icon = Icons.Rounded.CalendarToday,
                    onClick = { pickingDate = true },
                    modifier = Modifier.weight(1f),
                )
                FieldButton(
                    label = stringResource(R.string.reserve_time_label),
                    value = formatTime(state.arrivesAt),
                    icon = Icons.Rounded.Schedule,
                    onClick = { pickingTime = true },
                    modifier = Modifier.weight(1f),
                )
            }
            // El horario a la vista antes de elegir la hora, no recién cuando el servidor rechaza.
            state.parkingLot?.let { lot ->
                Text(
                    text = scheduleText(lot.schedule),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SectionTitle(stringResource(R.string.reserve_duration))
            Chips(
                options = state.durations,
                selected = state.form.durationMinutes,
                label = { formatDurationMinutes(it) },
                onSelect = vm::setDuration,
            )

            if (picked == null) {
                SectionTitle(stringResource(R.string.reserve_spot_type))
                Chips(
                    options = state.spotTypes,
                    selected = state.form.spotType,
                    label = { it.label() },
                    onSelect = vm::setSpotType,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AvailabilityBadge(free = state.freeNow, capacity = state.capacity)
                    Text(
                        text = stringResource(R.string.reserve_free_now_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            state.parkingLot?.toleranceMinutes?.takeIf { it > 0 }?.let { minutes ->
                Text(
                    text = stringResource(R.string.reserve_tolerance_hint, minutes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                )
            }
        }

        BottomPanel {
            val rejection = state.rejection
            val waitlist = state.waitlist
            val failure = if (state.parkingLot != null) failureMessage(state) else null
            when {
                waitlist != null -> Joined(waitlist, onOpenMyReservations)
                rejection != null -> Problem(
                    message = rejection.message(),
                    alternatives = state.alternatives,
                    spotType = state.spotType,
                    onSelectAlternative = { alternative ->
                        when (alternative) {
                            is ReserveAlternative.ShorterDuration -> {
                                vm.setDuration(alternative.minutes)
                                vm.dismissError()
                            }
                            ReserveAlternative.AnotherTime -> {
                                vm.dismissError()
                                pickingTime = true
                            }
                            is ReserveAlternative.NearestParkingLot -> vm.selectParkingLot(alternative.parkingLot.id)
                            ReserveAlternative.AnotherParkingLot -> vm.dismissError()
                        }
                    },
                    onDismiss = vm::dismissError,
                    waitlistAction = if (!state.canJoinWaitlist) null else {
                        {
                            PrimaryButton(
                                text = stringResource(R.string.reserve_join_waitlist),
                                onClick = vm::joinWaitlist,
                                enabled = !state.working,
                            )
                        }
                    },
                )
                failure != null -> Problem(
                    message = failure,
                    alternatives = emptyList(),
                    spotType = state.spotType,
                    onSelectAlternative = {},
                    onDismiss = vm::dismissError,
                )
                else -> {
                    Summary(state)
                    PrimaryButton(
                        text = stringResource(if (state.working) R.string.reserve_working else R.string.reserve_confirm),
                        onClick = vm::confirm,
                        enabled = state.parkingLot != null,
                        loading = state.working,
                    )
                }
            }
        }
    }

    if (pickingDate) {
        DatePickerSheet(
            selected = state.form.date,
            onDismiss = { pickingDate = false },
            onSelect = {
                vm.setDate(it)
                pickingDate = false
            },
        )
    }
    if (pickingTime) {
        TimePickerSheet(
            selected = state.form.time,
            onDismiss = { pickingTime = false },
            onSelect = {
                vm.setTime(it)
                pickingTime = false
            },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
}

/** Día u hora: la etiqueta chica arriba y el valor grande, como un campo. */
@Composable
private fun FieldButton(label: String, value: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 60.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    }
}

/**
 * Con un lugar elegido en el plano, el tipo ya no se elige: se muestra fijo y bien visible, con el
 * lugar, para confirmar sin dudas de qué tipo es la reserva.
 */
@Composable
private fun PickedSpotType(picked: PickedSpot, onChange: () -> Unit) {
    SectionTitle(stringResource(R.string.reserve_spot_type))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SpotCodeBadge(code = picked.code, size = SpotBadgeSize.Small)
        Column(Modifier.weight(1f)) {
            Text(picked.type.label(), style = MaterialTheme.typography.headlineSmall)
            Text(
                text = stringResource(R.string.reserve_type_from_spot),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onChange) { Text(stringResource(R.string.reserve_change_spot)) }
    }
}

/** Resumen fijo: lugar (o "se asigna al confirmar"), tipo bien visible, franja e importe. */
@Composable
private fun Summary(state: ReserveState) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val picked = state.picked
        if (picked != null) {
            SpotCodeBadge(code = picked.code, size = SpotBadgeSize.Small)
        } else {
            Text(
                text = stringResource(R.string.reserve_spot_assigned_on_confirm),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .width(76.dp)
                    .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                    .padding(6.dp),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SpotTypeTag(state.spotType.label(), large = true)
            Text(
                text = stringResource(R.string.reserve_slot, formatTime(state.arrivesAt), formatTime(state.endsAt)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Etiqueta chica arriba y el monto grande abajo: antes "Tarifa estimada: $2.500" se partía
        // en tres renglones por el ancho fijo.
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.semantics(mergeDescendants = true) {},
        ) {
            Text(
                text = stringResource(R.string.reserve_estimated_label),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                text = formatAmount(state.estimatedAmount),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun BottomPanel(content: @Composable ColumnScope.() -> Unit) {
    Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
private fun failureMessage(state: ReserveState): String? = state.failure?.message()

/** Anotado en la lista de espera: en qué lugar de la fila quedó y qué va a pasar. */
@Composable
private fun Joined(waitlist: WaitlistPosition, onOpenMyReservations: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.reserve_waitlist_joined_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                text = stringResource(R.string.reserve_waitlist_joined_position, waitlist.position),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.reserve_waitlist_joined_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = onOpenMyReservations,
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.reserve_go_to_my_reservations),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

/** Un error con, si hay, qué probar en vez de quedarse sin nada. */
@Composable
private fun Problem(
    message: String,
    alternatives: List<ReserveAlternative>,
    spotType: com.sensorpark.domain.model.SpotType,
    onSelectAlternative: (ReserveAlternative) -> Unit,
    onDismiss: () -> Unit,
    waitlistAction: (@Composable () -> Unit)? = null,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            alternatives.forEach { alternative ->
                when (alternative) {
                    is ReserveAlternative.ShorterDuration -> {
                        AlternativeButton(
                            text = stringResource(
                                R.string.reserve_alternative_shorter,
                                formatDurationMinutes(alternative.minutes),
                            ),
                            onClick = { onSelectAlternative(alternative) },
                        )
                    }
                    ReserveAlternative.AnotherTime -> {
                        AlternativeButton(
                            text = stringResource(R.string.reserve_alternative_another_time),
                            onClick = { onSelectAlternative(alternative) },
                        )
                    }
                    is ReserveAlternative.NearestParkingLot -> {
                        val free = alternative.parkingLot.freeSpotsOf(spotType)
                            .takeIf { it > 0 } ?: alternative.parkingLot.freeSpots
                        AlternativeButton(
                            text = pluralStringResource(
                                R.plurals.reserve_alternative_nearest_lot,
                                free,
                                alternative.parkingLot.name,
                                formatDistance(alternative.distanceMeters),
                                free,
                            ),
                            onClick = { onSelectAlternative(alternative) },
                        )
                    }
                    ReserveAlternative.AnotherParkingLot -> {
                        Text(
                            text = "· " + stringResource(R.string.reserve_alternative_another_lot),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            waitlistAction?.invoke()
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.reserve_dismiss)) }
        }
    }
}

@Composable
private fun AlternativeButton(text: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = CircleShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun Confirmation(
    state: ReserveState,
    confirmation: ReservationConfirmation,
    onOpenMyReservations: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ReservationConfirmedContent(
            parkingLotName = state.parkingLot?.name,
            parkingLotAddress = state.parkingLot?.address,
            confirmation = confirmation,
            onOpenMyReservations = onOpenMyReservations,
            spotTypeLabel = state.spotType.label(),
        )
    }
}

@Composable
internal fun ReservationConfirmedContent(
    parkingLotName: String?,
    parkingLotAddress: String?,
    confirmation: ReservationConfirmation,
    onOpenMyReservations: () -> Unit,
    spotTypeLabel: String? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.reserve_done_title),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.weight(1f).padding(end = 12.dp).semantics { heading() },
        )
        ReservationStatusBadge(ReservationStatus.CONFIRMED)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        // El lugar grande, con la palabra arriba, y el tipo bien escrito al lado.
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SpotCodeBadge(code = confirmation.spotCode, size = SpotBadgeSize.Large)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (spotTypeLabel != null) SpotTypeTag(spotTypeLabel, large = true)
                Text(
                    text = stringResource(R.string.reserve_done_slot, formatTime(confirmation.arrivesAt), formatTime(confirmation.endsAt)),
                    style = MaterialTheme.typography.titleMedium,
                )
                if (!parkingLotName.isNullOrBlank()) {
                    Text(
                        text = listOfNotNull(parkingLotName, parkingLotAddress?.takeIf { it.isNotBlank() }).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    Text(
        text = stringResource(R.string.reserve_done_tolerance, formatTime(confirmation.toleranceUntil)),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(14.dp))
            .padding(14.dp),
    )

    PrimaryButton(
        text = stringResource(R.string.reserve_go_to_my_reservations),
        onClick = onOpenMyReservations,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Chips(options: List<T>, selected: T, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    // Opciones grandes y la elegida bien marcada: fondo azul y tilde, no sólo un gris apenas distinto.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            val isSelected = option == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(option) },
                label = { Text(label(option), style = MaterialTheme.typography.titleSmall) },
                // Sin tilde: el color alcanza y el chip no cambia de ancho al elegirlo.
                shape = RoundedCornerShape(12.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = MaterialTheme.colorScheme.outline,
                    borderWidth = 1.5.dp,
                ),
                modifier = Modifier.heightIn(min = 44.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerSheet(selected: LocalDate, onDismiss: () -> Unit, onSelect: (LocalDate) -> Unit) {
    val today = LocalDate.now(ReservationRules.ZONE)
    val lastDay = today.plusDays(ReservationRules.MAX_ADVANCE.toDays())
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = selected.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        // Sólo los días en los que se puede reservar: de hoy hasta una semana.
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val day = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
                return !day.isBefore(today) && !day.isAfter(lastDay)
            }
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    pickerState.selectedDateMillis?.let {
                        onSelect(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                },
            ) { Text(stringResource(R.string.reserve_accept)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.reserve_cancel)) } },
    ) {
        DatePicker(state = pickerState)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerSheet(selected: LocalTime, onDismiss: () -> Unit, onSelect: (LocalTime) -> Unit) {
    val pickerState = rememberTimePickerState(
        initialHour = selected.hour,
        initialMinute = selected.minute,
        // Hora de 24 h, como corresponde al formato argentino.
        is24Hour = true,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { onSelect(LocalTime.of(pickerState.hour, pickerState.minute)) },
            ) { Text(stringResource(R.string.reserve_accept)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.reserve_cancel)) } },
    ) {
        Column(Modifier.padding(16.dp), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
            TimePicker(state = pickerState)
        }
    }
}
