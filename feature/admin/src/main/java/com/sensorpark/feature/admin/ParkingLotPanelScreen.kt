package com.sensorpark.feature.admin

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sensorpark.core.ui.components.AvailabilityBadge
import com.sensorpark.core.ui.components.SpotBadgeSize
import com.sensorpark.core.ui.components.SpotCodeBadge
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.sensorpark.core.ui.components.ScreenHeader
import com.sensorpark.core.ui.components.ErrorContent
import com.sensorpark.core.ui.components.LoadingContent
import com.sensorpark.core.ui.components.ReservationStatusBadge
import com.sensorpark.core.ui.components.SpotStatusChip
import com.sensorpark.core.ui.components.formatTime
import com.sensorpark.core.ui.components.label
import com.sensorpark.core.ui.components.message
import com.sensorpark.domain.model.Category
import com.sensorpark.domain.model.DataResult
import com.sensorpark.domain.model.DaySummary
import com.sensorpark.domain.model.ParkingLot
import com.sensorpark.domain.model.Reservation
import com.sensorpark.domain.model.Spot
import com.sensorpark.domain.model.SpotDraft
import com.sensorpark.domain.model.SpotProblem
import com.sensorpark.domain.model.SpotStatus
import com.sensorpark.domain.model.SpotType

private enum class PanelTab(val title: Int) {
    SPOTS(R.string.admin_panel_tab_spots),
    PLAN(R.string.admin_panel_tab_plan),
    TODAY(R.string.admin_panel_tab_today),
    DETAILS(R.string.admin_panel_tab_details),
}

/** Panel de un estacionamiento para su administrador (T22): lugares, el día de hoy y sus datos. */
@Composable
fun ParkingLotPanelScreen(
    parkingLotId: String,
    onEditPlan: (spotId: String?) -> Unit = {},
    onBack: (() -> Unit)? = null,
    vm: ParkingLotPanelViewModel = hiltViewModel(),
    formVm: ParkingLotFormViewModel = hiltViewModel(),
) {
    LaunchedEffect(parkingLotId) { vm.load(parkingLotId) }
    val result by vm.result.collectAsStateWithLifecycle()

    when (val current = result) {
        null -> LoadingContent()
        is DataResult.Failure -> ErrorContent(current.reason, onRetry = vm::retry)
        is DataResult.Success -> Panel(current.value, onEditPlan, onBack, vm, formVm)
    }
}

@Composable
private fun Panel(
    lot: ParkingLot,
    onEditPlan: (spotId: String?) -> Unit,
    onBack: (() -> Unit)?,
    vm: ParkingLotPanelViewModel,
    formVm: ParkingLotFormViewModel,
) {
    var selected by rememberSaveable { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = lot.name,
            subtitle = lot.address,
            onBack = onBack,
            actions = { AvailabilityBadge(lot.freeSpots, lot.capacity) },
        )
        TabRow(
            selectedTabIndex = selected,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            PanelTab.entries.forEachIndexed { index, tab ->
                val isSelected = selected == index
                Tab(
                    selected = isSelected,
                    onClick = {
                        if (!isSelected) vm.dismissError()
                        selected = index
                    },
                    text = {
                        Text(
                            text = stringResource(tab.title),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                )
            }
        }
        when (PanelTab.entries[selected]) {
            PanelTab.SPOTS -> SpotsTab(vm)
            PanelTab.PLAN -> PlanTab(vm, onEditPlan = onEditPlan)
            PanelTab.TODAY -> TodayTab(vm)
            PanelTab.DETAILS -> ParkingLotDetailsTab(lot.id, formVm)
        }
    }
}

/** Los lugares: agregar uno, cambiarle el tipo, sacarlo de servicio o borrarlo. */
@Composable
private fun SpotsTab(vm: ParkingLotPanelViewModel) {
    val spots by vm.spots.collectAsStateWithLifecycle()
    val action by vm.action.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<SpotEdit?>(null) }
    var deleting by remember { mutableStateOf<Spot?>(null) }

    val current = spots
    if (current == null) {
        LoadingContent()
        return
    }
    // El rechazo (por ejemplo, borrar un lugar con reserva) va en un diálogo: como primer ítem de la
    // lista quedaba arriba, fuera de la vista, si el lugar estaba más abajo.
    (action.rejection?.message() ?: action.failure?.message())?.let { ProblemDialog(it, vm::dismissError) }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            OutlinedButton(
                onClick = { editing = SpotEdit(SpotDraft(code = SpotDraft.nextCode(current.map { it.code })), isNew = true) },
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text(
                    text = stringResource(R.string.admin_spots_add),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        if (current.isEmpty()) {
            item {
                Text(stringResource(R.string.admin_spots_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(current, key = { it.id }) { spot ->
            SpotRow(
                spot = spot,
                working = action.working,
                onEdit = { editing = SpotEdit(SpotDraft.from(spot), isNew = false) },
                onToggleService = { vm.toggleService(spot) },
                onDelete = { deleting = spot },
            )
        }
    }

    editing?.let { edit ->
        SpotDialog(
            edit = edit,
            takenCodes = current.map { it.code }.toSet() - if (edit.isNew) emptySet() else setOf(edit.draft.code),
            saving = action.working,
            onDismiss = { editing = null },
            onSave = { vm.saveSpot(it) { editing = null } },
        )
    }
    deleting?.let { spot ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.admin_spots_delete_title, spot.code)) },
            text = { Text(stringResource(R.string.admin_spots_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.delete(spot)
                    deleting = null
                }) { Text(stringResource(R.string.admin_spots_delete_confirm)) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.admin_cancel)) } },
        )
    }
}

private data class SpotEdit(val draft: SpotDraft, val isNew: Boolean)

@Composable
private fun SpotRow(
    spot: Spot,
    working: Boolean,
    onEdit: () -> Unit,
    onToggleService: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SpotCodeBadge(code = spot.code, size = SpotBadgeSize.Small)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SpotStatusChip(spot.status)
                    Text(
                        text = spot.priorityCategory?.let { stringResource(R.string.admin_spot_type_for, spot.type.label(), it.adminLabel()) }
                            ?: spot.type.label(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            // Cada acción dice de qué lugar es: con el lector, "Borrar" solo no alcanza.
            val toggleLabel = stringResource(
                if (spot.status == SpotStatus.OUT_OF_SERVICE) R.string.admin_spots_back_in_service
                else R.string.admin_spots_out_of_service,
            )
            val editLabel = stringResource(R.string.admin_spots_edit)
            val deleteLabel = stringResource(R.string.admin_spots_delete)
            val describe = @Composable { action: String -> stringResource(R.string.admin_spot_action_description, action, spot.code) }
            val editDesc = describe(editLabel)
            val toggleDesc = describe(toggleLabel)
            val deleteDesc = describe(deleteLabel)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onEdit, enabled = !working, modifier = Modifier.semantics { contentDescription = editDesc }) {
                    Text(editLabel)
                }
                TextButton(onClick = onToggleService, enabled = !working, modifier = Modifier.semantics { contentDescription = toggleDesc }) {
                    Text(toggleLabel)
                }
                TextButton(
                    onClick = onDelete,
                    enabled = !working,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.semantics { contentDescription = deleteDesc },
                ) {
                    Text(deleteLabel)
                }
            }
        }
    }
}

/** Alta o edición de un lugar: código, tipo y, si es preferencial, para qué categoría. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpotDialog(
    edit: SpotEdit,
    takenCodes: Set<String>,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (SpotDraft) -> Unit,
) {
    var draft by remember(edit) { mutableStateOf(edit.draft) }
    // El código sugerido viene seleccionado: lo que se escribe lo reemplaza en vez de sumarse ("1501").
    var codeField by remember(edit) {
        mutableStateOf(TextFieldValue(edit.draft.code, selection = TextRange(0, if (edit.isNew) edit.draft.code.length else 0)))
    }
    var tried by remember(edit) { mutableStateOf(false) }
    val problems = if (tried) draft.problems(takenCodes) else emptySet()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (edit.isNew) R.string.admin_spots_add else R.string.admin_spots_edit_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = codeField,
                    onValueChange = {
                        codeField = it
                        draft = draft.copy(code = it.text)
                    },
                    label = { Text(stringResource(R.string.admin_spot_code_label)) },
                    // El código es el id del lugar: no se cambia una vez creado.
                    enabled = edit.isNew,
                    shape = RoundedCornerShape(14.dp),
                    isError = SpotProblem.CODE_REQUIRED in problems || SpotProblem.CODE_TAKEN in problems,
                    supportingText = when {
                        SpotProblem.CODE_REQUIRED in problems -> { { Text(stringResource(R.string.admin_spot_code_required)) } }
                        SpotProblem.CODE_TAKEN in problems -> { { Text(stringResource(R.string.admin_spot_code_taken)) } }
                        edit.isNew -> { { Text(stringResource(R.string.admin_spot_code_suggested)) } }
                        else -> null
                    },
                    singleLine = true,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SpotType.entries.forEach { type ->
                        FilterChip(
                            selected = draft.type == type,
                            onClick = {
                                draft = draft.copy(type = type, priorityCategory = draft.priorityCategory.takeIf { type == SpotType.PRIORITY })
                            },
                            label = { Text(type.label()) },
                        )
                    }
                }
                if (draft.type == SpotType.PRIORITY) {
                    Text(stringResource(R.string.admin_spot_category), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(Category.PREGNANT, Category.REDUCED_MOBILITY).forEach { category ->
                            FilterChip(
                                selected = draft.priorityCategory == category,
                                onClick = { draft = draft.copy(priorityCategory = category) },
                                label = { Text(category.adminLabel()) },
                            )
                        }
                    }
                    if (SpotProblem.CATEGORY_REQUIRED in problems) {
                        Text(stringResource(R.string.admin_spot_category_required), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    tried = true
                    if (draft.problems(takenCodes).isEmpty()) onSave(draft)
                },
            ) { Text(stringResource(R.string.admin_form_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.admin_cancel)) } },
    )
}

/** El día: cómo están los lugares ahora y qué pasó con las reservas de hoy. */
@Composable
private fun TodayTab(vm: ParkingLotPanelViewModel) {
    val summary by vm.summary.collectAsStateWithLifecycle()
    val reservations by vm.todayReservations.collectAsStateWithLifecycle()
    val hourly by vm.hourly.collectAsStateWithLifecycle()
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SummarySectionCard(
                title = stringResource(R.string.admin_today_spots),
                firstRow = Pair(R.string.admin_today_free, summary.free) to
                    Pair(R.string.admin_today_occupied, summary.occupied),
                secondRow = Pair(R.string.admin_today_reserved, summary.reserved) to
                    Pair(R.string.admin_today_out_of_service, summary.outOfService),
            )
        }
        item {
            SummarySectionCard(
                title = stringResource(R.string.admin_today_reservations, summary.reservations),
                firstRow = Pair(R.string.admin_today_active, summary.active) to
                    Pair(R.string.admin_today_finished, summary.finished),
                secondRow = Pair(R.string.admin_today_cancelled, summary.cancelled) to
                    Pair(R.string.admin_today_expired, summary.expired),
            )
        }
        item { HourlyChart(hourly) }
        if (reservations.isEmpty()) {
            item { Text(stringResource(R.string.admin_today_none), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(reservations.sortedBy { it.arrivesAt }, key = { it.id }) { TodayReservationRow(it) }
    }
}

@Composable
private fun SummarySectionCard(
    title: String,
    firstRow: Pair<Pair<Int, Int>, Pair<Int, Int>>,
    secondRow: Pair<Pair<Int, Int>, Pair<Int, Int>>,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Count(firstRow.first.first, firstRow.first.second, Modifier.weight(1f))
                Count(firstRow.second.first, firstRow.second.second, Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Count(secondRow.first.first, secondRow.first.second, Modifier.weight(1f))
                Count(secondRow.second.first, secondRow.second.second, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Count(label: Int, value: Int, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TodayReservationRow(reservation: Reservation) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(
                    R.string.admin_today_reservation,
                    reservation.spotCode,
                    formatTime(reservation.arrivesAt),
                    formatTime(reservation.endsAt),
                ),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            ReservationStatusBadge(reservation.status)
        }
    }
}

@Composable
internal fun ProblemDialog(message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.admin_problem_title)) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.admin_dismiss)) } },
    )
}

@Composable
internal fun Problem(message: String, onDismiss: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(message, style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.admin_dismiss)) }
        }
    }
}

@Composable
private fun Category.adminLabel(): String = stringResource(
    when (this) {
        Category.PREGNANT -> R.string.admin_category_pregnant
        Category.REDUCED_MOBILITY -> R.string.admin_category_reduced_mobility
        Category.STANDARD -> R.string.admin_category_standard
    },
)

/**
 * Ocupación por hora de hoy: una barra por hora con cuántas reservas la cubren. TalkBack no ve el
 * dibujo, así que la descripción dice la hora pico.
 */
@Composable
private fun HourlyChart(hours: List<Int>) {
    val max = hours.maxOrNull() ?: 0
    val peak = hours.indexOf(max)
    val description = if (max == 0) {
        stringResource(R.string.admin_today_chart_empty)
    } else {
        pluralStringResource(R.plurals.admin_today_chart_peak, max, peak, max)
    }
    val bar = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.admin_today_chart),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            )
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .semantics { contentDescription = description },
            ) {
                val slot = size.width / hours.size
                val gap = slot * 0.22f
                val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                hours.forEachIndexed { hour, count ->
                    val left = hour * slot + gap / 2
                    drawRoundRect(
                        color = track,
                        topLeft = Offset(left, 0f),
                        size = Size(slot - gap, size.height),
                        cornerRadius = corner,
                    )
                    if (count > 0) {
                        val height = size.height * count / max
                        drawRoundRect(
                            color = bar,
                            topLeft = Offset(left, size.height - height),
                            size = Size(slot - gap, height),
                            cornerRadius = corner,
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(0, 6, 12, 18, 23).forEach {
                    Text(
                        text = stringResource(R.string.admin_today_chart_hour, it),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
