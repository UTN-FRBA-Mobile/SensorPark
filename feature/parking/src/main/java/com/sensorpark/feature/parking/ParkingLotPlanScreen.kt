package com.sensorpark.feature.parking

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sensorpark.core.ui.components.OfflineBanner
import com.sensorpark.core.ui.components.ParkingLevelPlanBox
import com.sensorpark.core.ui.components.PrimaryButton
import com.sensorpark.core.ui.components.ScreenHeader
import com.sensorpark.core.ui.components.SpotStatusChip
import com.sensorpark.core.ui.components.label
import com.sensorpark.core.ui.components.legendIcon
import com.sensorpark.core.ui.components.spotVisualColor
import com.sensorpark.core.ui.theme.SensorParkTheme
import com.sensorpark.domain.model.Category
import com.sensorpark.domain.model.DataResult
import com.sensorpark.domain.model.ParkingLevel
import com.sensorpark.domain.model.Spot
import com.sensorpark.domain.model.SpotStatus
import com.sensorpark.domain.model.SpotType
import com.sensorpark.core.ui.R as CoreR

/**
 * Pantalla dedicada a pantalla completa para que el conductor explore el plano del estacionamiento
 * con zoom y desplazamiento sin conflictos de scroll vertical, seleccione un lugar libre y confirme
 * su reserva.
 */
@Composable
fun ParkingLotPlanScreen(
    parkingLotId: String,
    onBack: () -> Unit,
    onReserveSpot: (parkingLotId: String, spot: Spot) -> Unit,
    vm: ParkingLotDetailViewModel = hiltViewModel(),
    spotsVm: SpotAvailabilityViewModel = hiltViewModel(),
) {
    LaunchedEffect(parkingLotId) {
        vm.load(parkingLotId)
        spotsVm.load(parkingLotId)
    }

    val lotResult by vm.result.collectAsStateWithLifecycle()
    val userCategory by vm.userCategory.collectAsStateWithLifecycle()
    val spotsState by spotsVm.state.collectAsStateWithLifecycle()
    val levels by spotsVm.levels.collectAsStateWithLifecycle()

    val lotName = (lotResult as? DataResult.Success)?.value?.name
    val currentPlan = remember(levels) { levels.firstOrNull() }

    ParkingLotPlanContent(
        lotName = lotName,
        plan = currentPlan,
        spotsState = spotsState,
        userCategory = userCategory,
        onBack = onBack,
        onRetrySpots = spotsVm::retry,
        onReserveSpot = { spot -> onReserveSpot(parkingLotId, spot) },
    )
}

@Composable
internal fun ParkingLotPlanContent(
    lotName: String?,
    plan: ParkingLevel?,
    spotsState: SpotAvailabilityState,
    userCategory: Category,
    onBack: () -> Unit,
    onRetrySpots: () -> Unit,
    onReserveSpot: (Spot) -> Unit,
) {
    val rawSpots = remember(spotsState) {
        when (spotsState) {
            is SpotAvailabilityState.Live -> spotsState.spots
            is SpotAvailabilityState.Offline -> spotsState.spots
            else -> emptyList()
        }
    }
    val spotsOnPlan = remember(rawSpots, plan?.id) {
        if (plan == null) {
            emptyList()
        } else {
            rawSpots.filter { spot ->
                val pos = spot.planPosition
                pos != null && pos.isValid
            }
        }
    }

    var selectedSpotId by rememberSaveable(plan?.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(spotsOnPlan) {
        if (selectedSpotId != null && spotsOnPlan.none { it.id == selectedSpotId }) {
            selectedSpotId = null
        }
    }

    val selectedSpot = remember(spotsOnPlan, selectedSpotId) {
        spotsOnPlan.firstOrNull { it.id == selectedSpotId }
    }
    val hasEligibleFreeSpots = remember(spotsOnPlan, userCategory) {
        spotsOnPlan.any { it.status == SpotStatus.FREE && it.canBeReservedBy(userCategory) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures { selectedSpotId = null }
            },
    ) {
        ScreenHeader(
            title = stringResource(R.string.plan_picker_title),
            subtitle = lotName,
            onBack = onBack,
            actions = { ConnectionStatus(state = spotsState, modifier = Modifier) },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        // Referencias siempre a la vista: antes estaban escondidas detrás de un ícono.
        SpotLegend(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))

        if (spotsState is SpotAvailabilityState.Offline) {
            OfflineBanner(
                lastUpdatedText = spotsState.lastUpdate?.let(::formatTime),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }

        // Lienzo interactivo a pantalla completa
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            when {
                spotsState is SpotAvailabilityState.Loading && plan == null -> {
                    CircularProgressIndicator(Modifier.size(32.dp))
                }
                spotsState is SpotAvailabilityState.Failure -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.plan_error),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = onRetrySpots) {
                            Text(stringResource(CoreR.string.action_retry))
                        }
                    }
                }
                plan == null -> {
                    Text(
                        text = stringResource(R.string.plan_no_map_notice),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                spotsOnPlan.isEmpty() && spotsState !is SpotAvailabilityState.Loading -> {
                    Text(
                        text = stringResource(R.string.plan_level_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                else -> {
                    ParkingLevelPlanBox(
                        level = plan,
                        spots = spotsOnPlan,
                        selectedSpotId = selectedSpot?.id,
                        editable = false,
                        interactive = true,
                        fillContainer = true,
                        showZoomControls = true,
                        isSpotEligible = { it.canBeReservedBy(userCategory) },
                        // Cualquier lugar se puede tocar: la bandeja dice si se puede reservar y, si no, por qué.
                        onSpotClick = { clicked ->
                            selectedSpotId = if (selectedSpotId == clicked.id) null else clicked.id
                        },
                        onTapOutsideImage = {
                            selectedSpotId = null
                        },
                    )
                }
            }
        }

        // Bandeja inferior fija respetando los botones del sistema de Android
        SelectedSpotBottomBar(
            selectedSpot = selectedSpot,
            userCategory = userCategory,
            hasEligibleFreeSpots = hasEligibleFreeSpots,
            onReserve = { spot -> onReserveSpot(spot) },
        )
    }

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedSpotBottomBar(
    selectedSpot: Spot?,
    userCategory: Category,
    hasEligibleFreeSpots: Boolean,
    onReserve: (Spot) -> Unit,
) {
    val canReserve = selectedSpot != null &&
        selectedSpot.status == SpotStatus.FREE &&
        selectedSpot.canBeReservedBy(userCategory)

    Surface(
        tonalElevation = 3.dp,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                // Consume toques en la bandeja inferior para no disparar la deselección del fondo.
                detectTapGestures { }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // El alto se reserva para el texto más largo posible: así la bandeja no salta al tocar otro lugar.
            Box {
                TrayPlaceholder()
                if (selectedSpot == null) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.plan_unselected_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(
                                if (hasEligibleFreeSpots) R.string.plan_unselected_hint else R.string.plan_no_eligible_free_hint,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.plan_selected_spot_title, selectedSpot.code),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.align(Alignment.CenterVertically),
                            )
                            DriverSpotCategoryBadge(spot = selectedSpot)
                            SpotStatusChip(status = selectedSpot.status)
                        }
                        Text(
                            text = selectedSpotHint(selectedSpot, userCategory),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (canReserve) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            PrimaryButton(
                text = if (selectedSpot != null && canReserve) {
                    stringResource(R.string.plan_reserve_selected_spot, selectedSpot.code)
                } else {
                    stringResource(R.string.plan_select_spot_cta)
                },
                onClick = { if (selectedSpot != null && canReserve) onReserve(selectedSpot) },
                enabled = canReserve,
            )
        }
    }
}

/** Invisible: ocupa lo que ocuparía el lugar elegido con el aviso más largo, para fijar el alto. */
@Composable
private fun TrayPlaceholder() {
    val hints = listOf(
        stringResource(R.string.plan_selected_free_hint),
        stringResource(R.string.plan_selected_not_free_hint, SpotStatus.OUT_OF_SERVICE.label().lowercase()),
        stringResource(R.string.plan_selected_ineligible_pregnant_hint),
        stringResource(R.string.plan_selected_ineligible_mobility_hint),
        stringResource(R.string.plan_selected_ineligible_hint),
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.alpha(0f).clearAndSetSemantics { },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.plan_selected_spot_title, "00"), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            SpotStatusChip(status = SpotStatus.OUT_OF_SERVICE)
        }
        Text(hints.maxBy { it.length }, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Qué pasa con el lugar elegido: libre para reservar o, si no, el motivo con lo que se puede hacer. */
@Composable
private fun selectedSpotHint(spot: Spot, userCategory: Category): String = when {
    spot.status != SpotStatus.FREE -> stringResource(R.string.plan_selected_not_free_hint, spot.status.label().lowercase())
    !spot.canBeReservedBy(userCategory) -> stringResource(
        when (spot.priorityCategory) {
            Category.PREGNANT -> R.string.plan_selected_ineligible_pregnant_hint
            Category.REDUCED_MOBILITY -> R.string.plan_selected_ineligible_mobility_hint
            else -> R.string.plan_selected_ineligible_hint
        },
    )
    else -> stringResource(R.string.plan_selected_free_hint)
}

@Composable
private fun DriverSpotCategoryBadge(spot: Spot) {
    val badgeColor = if (spot.type == SpotType.STANDARD) {
        SensorParkTheme.colors.neutral
    } else {
        spotVisualColor(
            status = SpotStatus.FREE,
            type = spot.type,
            colors = SensorParkTheme.colors,
        )
    }
    val icon = spot.type.legendIcon()
    val prioritySuffix = when (spot.priorityCategory?.takeIf { spot.type == SpotType.PRIORITY }) {
        Category.PREGNANT -> stringResource(R.string.plan_category_pregnant)
        Category.REDUCED_MOBILITY -> stringResource(R.string.plan_category_mobility)
        else -> null
    }
    val text = if (prioritySuffix != null) {
        "${spot.type.label()} · $prioritySuffix"
    } else {
        spot.type.label()
    }

    Surface(
        shape = CircleShape,
        color = badgeColor.container,
        contentColor = badgeColor.content,
        border = BorderStroke(1.dp, badgeColor.content.copy(alpha = 0.4f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = badgeColor.content,
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = badgeColor.content,
            )
        }
    }
}
