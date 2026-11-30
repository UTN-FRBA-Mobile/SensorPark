package com.sensorpark.feature.checkin

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import com.sensorpark.core.ui.components.CountdownPanel
import com.sensorpark.core.ui.components.ScreenHeader
import com.sensorpark.core.ui.components.SpotBadgeSize
import com.sensorpark.core.ui.components.SpotCodeBadge
import com.sensorpark.core.ui.theme.Ink
import com.sensorpark.core.ui.theme.PrimaryBlue
import com.sensorpark.core.ui.theme.SignalYellow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sensorpark.core.ui.components.LoadingContent
import com.sensorpark.core.ui.components.PrimaryButton
import com.sensorpark.core.ui.components.ReservationStatusBadge
import com.sensorpark.core.ui.components.formatAmount
import com.sensorpark.core.ui.theme.SensorParkTheme
import com.sensorpark.domain.model.CheckOutSummary
import com.sensorpark.domain.model.ParkingLot
import com.sensorpark.domain.model.Reservation
import com.sensorpark.domain.reservation.ReservationRules
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.format.DateTimeFormatter

private val TIME = DateTimeFormatter.ofPattern("HH:mm").withZone(ReservationRules.ZONE)
private val DAY = DateTimeFormatter.ofPattern("dd/MM").withZone(ReservationRules.ZONE)

/**
 * Check-in y check-out de una reserva (CU-06 y CU-08). Se abre desde la reserva activa en "Mis
 * reservas" o desde el aviso de llegada. Según el estado de la reserva muestra el check-in, la
 * estadía en curso o el resumen final.
 */
@Composable
fun CheckInScreen(reservationId: String, vm: CheckInViewModel = hiltViewModel(), onBack: (() -> Unit)? = null) {
    val state by vm.state.collectAsStateWithLifecycle()

    LaunchedEffect(reservationId) { vm.load(reservationId) }

    // La tolerancia se muestra como cuenta regresiva: hace falta una hora que avance.
    var now by remember { mutableStateOf(vm.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            now = vm.now()
        }
    }

    if (state.loading) {
        LoadingContent()
        return
    }

    Column(Modifier.fillMaxSize()) {
    // Estacionado o ya afuera, la pantalla es la estadía, no el check-in.
    val stay = state.isInUse || state.summary != null
    ScreenHeader(title = stringResource(if (stay) R.string.stay_title else R.string.check_in_title), onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        when {
            state.notFound -> NoticeCard(stringResource(R.string.check_in_not_found))
            state.failure != null -> NoticeCard(stringResource(R.string.check_in_failure))
            else -> {
                val reservation = state.reservation
                val lot = state.parkingLot
                if (reservation == null) {
                    NoticeCard(stringResource(R.string.check_in_not_found))
                } else {
                    Details(reservation, lot)
                    val summary = state.summary
                    // El mensaje (por ejemplo "estás lejos") va pegado al botón que lo causó.
                    val message: @Composable () -> Unit = { state.message?.let { Message(it, onDismiss = vm::dismissMessage) } }
                    when {
                        summary != null -> {
                            Summary(summary, reservation)
                            message()
                        }
                        state.isInUse -> Stay(state, reservation, now, onCheckOut = vm::checkOut, message = message)
                        else -> CheckIn(
                            state = state,
                            now = now,
                            onCheckIn = vm::checkIn,
                            onRequestAnotherSpot = vm::requestAnotherSpot,
                            message = message,
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun NoticeCard(text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
private fun Details(reservation: Reservation, lot: ParkingLot?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SpotCodeBadge(code = reservation.spotCode)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = lot?.name ?: stringResource(R.string.check_in_unknown_lot),
                    style = MaterialTheme.typography.titleLarge,
                )
                lot?.address?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    text = stringResource(R.string.check_in_slot, TIME.format(reservation.arrivesAt), TIME.format(reservation.endsAt)),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                ReservationStatusBadge(reservation.status)
            }
        }
    }
}

@Composable
private fun CheckIn(
    state: CheckInState,
    now: Instant,
    onCheckIn: () -> Unit,
    onRequestAnotherSpot: () -> Unit,
    message: @Composable () -> Unit,
) {
    val left = state.toleranceLeft(now)
    val opensAt = state.checkInOpensAt
    val tooEarly = opensAt != null && state.isTooEarly(now)

    if (tooEarly) {
        // Sin esto, el botón aparece gris y "te quedan 11 h" se lee como si ya se pudiera.
        Text(
            text = if (DAY.format(opensAt) == DAY.format(now)) {
                stringResource(R.string.check_in_too_early_today, TIME.format(opensAt))
            } else {
                stringResource(R.string.check_in_too_early_other_day, DAY.format(opensAt), TIME.format(opensAt))
            },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(16.dp))
                .padding(16.dp),
        )
    } else if (left.isZero) {
        Text(
            text = stringResource(R.string.check_in_tolerance_over),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.error,
        )
    } else {
        CountdownPanel(label = stringResource(R.string.check_in_tolerance_label), value = format(left))
    }
    Text(
        text = stringResource(R.string.check_in_location_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    // Antes de poder hacer el check-in, "ocupado" es sólo el auto que está ahora: no es un problema todavía.
    if (state.spotTaken && !tooEarly) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.check_in_spot_taken_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Text(
                text = stringResource(R.string.check_in_spot_taken_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            PrimaryButton(
                text = stringResource(R.string.check_in_request_another_spot),
                onClick = onRequestAnotherSpot,
                enabled = !state.working,
            )
        }
    }

    message()
    PrimaryButton(
        text = stringResource(if (state.working) R.string.check_in_working else R.string.check_in_action),
        onClick = onCheckIn,
        enabled = state.canCheckIn(now),
        loading = state.working,
    )
}

/** Estacionado: el lugar grande, como para verlo desde el auto, y cuánto queda de la franja. */
@Composable
private fun Stay(state: CheckInState, reservation: Reservation, now: Instant, onCheckOut: () -> Unit, message: @Composable () -> Unit) {
    val left = Duration.between(now, reservation.endsAt)
    val over = left.isNegative
    BigPanel {
        Text(stringResource(R.string.check_in_done_title), style = MaterialTheme.typography.headlineMedium, color = Color.White)
        SpotCodeBadge(code = reservation.spotCode, size = SpotBadgeSize.Huge, onDark = true)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PanelStat(
                label = stringResource(if (over) R.string.check_out_over_label else R.string.check_out_left_label),
                value = format(if (over) left.negated() else left),
                modifier = Modifier.weight(1f),
            )
            PanelStat(
                label = stringResource(R.string.check_out_until_label),
                value = TIME.format(reservation.endsAt),
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            text = if (state.spotConfirmed) {
                stringResource(R.string.check_in_spot_confirmed)
            } else {
                stringResource(R.string.check_in_spot_waiting)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
        )
    }
    message()
    // Liberar el lugar no se deshace: va en rojo, con contorno, y pide confirmación.
    var confirming by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(
        onClick = { confirming = true },
        enabled = !state.working,
        shape = CircleShape,
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.error),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) {
        Text(
            text = stringResource(if (state.working) R.string.check_in_working else R.string.check_out_action),
            style = MaterialTheme.typography.titleMedium,
        )
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.check_out_confirm_title, reservation.spotCode)) },
            text = { Text(stringResource(R.string.check_out_confirm_text)) },
            confirmButton = {
                TextButton(
                    onClick = { confirming = false; onCheckOut() },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.check_out_confirm_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.check_out_confirm_no)) }
            },
        )
    }
}

@Composable
private fun Summary(summary: CheckOutSummary, reservation: Reservation) {
    BigPanel {
        Text(stringResource(R.string.check_out_summary_title), style = MaterialTheme.typography.headlineMedium, color = Color.White)
        SpotCodeBadge(code = reservation.spotCode, size = SpotBadgeSize.Large, onDark = true)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PanelStat(
                label = stringResource(R.string.check_out_stay_label),
                value = stringResource(R.string.check_out_stay_value, summary.stayMinutes),
                detail = stringResource(R.string.check_out_stay_detail, reservation.durationMinutes),
                modifier = Modifier.weight(1f),
            )
            // Formato argentino: "$2.500".
            PanelStat(
                label = stringResource(R.string.check_out_amount_label),
                value = formatAmount(summary.amount),
                modifier = Modifier.weight(1f),
            )
        }
        if (summary.stayMinutes > reservation.durationMinutes) {
            Text(
                text = stringResource(R.string.check_out_summary_overstay),
                style = MaterialTheme.typography.titleSmall,
                color = Ink,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SignalYellow, RoundedCornerShape(12.dp))
                    .padding(12.dp),
            )
        }
    }
}

@Composable
private fun BigPanel(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PrimaryBlue, RoundedCornerShape(20.dp))
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

@Composable
private fun PanelStat(label: String, value: String, modifier: Modifier = Modifier, detail: String? = null) {
    Column(
        modifier = modifier
            .background(Color(0xFF0E3B91), RoundedCornerShape(14.dp))
            .padding(10.dp)
            .semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color.White)
        Text(value, style = MaterialTheme.typography.headlineSmall, color = Color.White)
        if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = Color.White)
    }
}

@Composable
private fun Message(message: CheckInMessage, onDismiss: () -> Unit) {
    val isInfo = message == CheckInMessage.SPOT_REASSIGNED
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isInfo) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
            },
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isInfo) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
            },
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(message.text()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.check_in_dismiss)) }
        }
    }
}

private fun CheckInMessage.text(): Int = when (this) {
    CheckInMessage.TOO_FAR -> R.string.check_in_error_too_far
    CheckInMessage.TOO_FAR_LOW_ACCURACY -> R.string.check_in_error_too_far_low_accuracy
    CheckInMessage.TOO_EARLY -> R.string.check_in_error_too_early
    CheckInMessage.EXPIRED -> R.string.check_in_error_expired
    CheckInMessage.NO_LOCATION_PERMISSION -> R.string.check_in_error_no_permission
    CheckInMessage.NO_LOCATION -> R.string.check_in_error_no_location
    CheckInMessage.NO_CONNECTION -> R.string.check_in_error_no_connection
    CheckInMessage.UNKNOWN_ERROR -> R.string.check_in_error_unknown
    CheckInMessage.SPOT_TAKEN -> R.string.check_in_spot_taken_body
    CheckInMessage.NO_OTHER_SPOT -> R.string.check_in_no_other_spot
    CheckInMessage.SPOT_REASSIGNED -> R.string.check_in_spot_reassigned
}

/** "12 min" o "1 h 05 min". */
private fun format(left: Duration): String {
    val hours = left.toHours()
    val minutes = left.toMinutes() % 60
    return if (hours > 0) "$hours h ${minutes.toString().padStart(2, '0')} min" else "$minutes min"
}
