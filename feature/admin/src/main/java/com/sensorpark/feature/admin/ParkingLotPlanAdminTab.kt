package com.sensorpark.feature.admin

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sensorpark.core.ui.R as CoreR
import com.sensorpark.core.ui.components.LoadingContent
import com.sensorpark.core.ui.components.ParkingLevelPlanBox
import com.sensorpark.core.ui.components.encodePlanImage
import com.sensorpark.core.ui.components.label
import com.sensorpark.core.ui.components.legendIcon
import com.sensorpark.core.ui.components.message
import com.sensorpark.core.ui.components.spotVisualColor
import com.sensorpark.core.ui.theme.SensorParkTheme
import com.sensorpark.domain.model.Category
import com.sensorpark.domain.model.ParkingLevel
import com.sensorpark.domain.model.ParkingLevelDraft
import com.sensorpark.domain.model.Spot
import com.sensorpark.domain.model.SpotPlanPosition
import com.sensorpark.domain.model.SpotStatus
import com.sensorpark.domain.model.SpotType
import com.sensorpark.domain.model.partitionSpotsForLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Pestaña "Plano" del administrador: muestra la vista resumen del plano único del estacionamiento y
 * un botón "Editar plano" que navega a [EditParkingLotPlanScreen] para ubicar lugares a pantalla completa.
 */
@Composable
internal fun PlanTab(
    vm: ParkingLotPanelViewModel,
    onEditPlan: (spotId: String?) -> Unit,
) {
    val spots by vm.spots.collectAsStateWithLifecycle()
    val levels by vm.levels.collectAsStateWithLifecycle()
    val action by vm.action.collectAsStateWithLifecycle()

    val currentSpots = spots
    if (currentSpots == null) {
        LoadingContent()
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentPlan = remember(levels) { levels.firstOrNull() }

    var imageError by remember { mutableStateOf(false) }
    var deletingPlan by remember { mutableStateOf<ParkingLevel?>(null) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val encoded = withContext(Dispatchers.IO) { encodePlanImage(context, uri) }
                if (encoded != null) {
                    imageError = false
                    vm.saveLevel(
                        ParkingLevelDraft(
                            id = currentPlan?.id ?: "main",
                            name = "Plano",
                            order = 1,
                            imageBase64 = encoded.base64,
                            imageWidth = encoded.width,
                            imageHeight = encoded.height,
                        ),
                    ) {}
                } else {
                    imageError = true
                }
            }
        }
    }

    if (currentPlan == null) {
        EmptyPlanScreen(
            action = action,
            imageError = imageError,
            onDismissError = vm::dismissError,
            onPickImage = { imagePicker.launch("image/*") },
        )
    } else {
        PlanSummaryScreen(
            plan = currentPlan,
            spots = currentSpots,
            action = action,
            imageError = imageError,
            onOpenEditor = { preselectedSpotId ->
                vm.dismissError()
                onEditPlan(preselectedSpotId)
            },
            onChangeImage = { imagePicker.launch("image/*") },
            onDeletePlan = { deletingPlan = currentPlan },
            onDismissError = vm::dismissError,
        )
    }

    deletingPlan?.let { plan ->
        AlertDialog(
            onDismissRequest = { deletingPlan = null },
            title = { Text(stringResource(R.string.admin_plan_delete_title)) },
            text = { Text(stringResource(R.string.admin_plan_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val deletedId = plan.id
                        deletingPlan = null
                        vm.deleteLevel(deletedId)
                    },
                ) { Text(stringResource(R.string.admin_spots_delete_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { deletingPlan = null }) { Text(stringResource(R.string.admin_cancel)) }
            },
        )
    }
}

/**
 * Pantalla dedicada para editar el plano de un estacionamiento a pantalla completa (dentro del
 * `Scaffold` principal de la app, respetando las barras de sistema de Android).
 */
@Composable
fun EditParkingLotPlanScreen(
    parkingLotId: String,
    initialSelectedSpotId: String? = null,
    onBack: () -> Unit,
    vm: ParkingLotPanelViewModel = hiltViewModel(),
) {
    LaunchedEffect(parkingLotId) { vm.load(parkingLotId) }
    val spots by vm.spots.collectAsStateWithLifecycle()
    val levels by vm.levels.collectAsStateWithLifecycle()
    val action by vm.action.collectAsStateWithLifecycle()

    val currentSpots = spots
    val currentPlan = remember(levels) { levels.firstOrNull() }

    if (currentSpots == null || currentPlan == null) {
        LoadingContent()
        return
    }

    var editedPositions by remember { mutableStateOf<Map<String, SpotPlanPosition?>>(emptyMap()) }

    PlanEditorContent(
        plan = currentPlan,
        spots = currentSpots,
        action = action,
        initialSelectedSpotId = initialSelectedSpotId,
        editedPositions = editedPositions,
        onUpdatePositions = { editedPositions = it },
        onSavePositions = {
            vm.saveSpotPositions(editedPositions) {
                editedPositions = emptyMap()
                onBack()
            }
        },
        onClose = {
            editedPositions = emptyMap()
            vm.dismissError()
            onBack()
        },
        onDismissError = vm::dismissError,
    )
}

@Composable
private fun EmptyPlanScreen(
    action: SpotAction,
    imageError: Boolean,
    onDismissError: () -> Unit,
    onPickImage: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        action.planFailure?.let { item { Problem(it.message(), onDismissError) } }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.admin_plan_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = onPickImage,
                        enabled = !action.working,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.Image, contentDescription = null)
                        Text(
                            text = stringResource(R.string.admin_plan_pick_image),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                    if (imageError) {
                        Text(
                            text = stringResource(R.string.admin_plan_image_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

private fun normalizeSpotsForSinglePlan(spots: List<Spot>, planId: String): List<Spot> =
    spots.map { spot ->
        val pos = spot.planPosition
        if (pos != null && pos.isValid && pos.levelId != planId) {
            spot.copy(planPosition = pos.copy(levelId = planId))
        } else {
            spot
        }
    }

@Composable
private fun PlanSummaryScreen(
    plan: ParkingLevel,
    spots: List<Spot>,
    action: SpotAction,
    imageError: Boolean,
    onOpenEditor: (preselectedSpotId: String?) -> Unit,
    onChangeImage: () -> Unit,
    onDeletePlan: () -> Unit,
    onDismissError: () -> Unit,
) {
    val normalizedSpots = remember(spots, plan.id) { normalizeSpotsForSinglePlan(spots, plan.id) }
    val partition = remember(normalizedSpots, plan) {
        partitionSpotsForLevel(
            spots = normalizedSpots,
            levels = listOf(plan),
            currentLevelId = plan.id,
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.admin_plan_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = onChangeImage,
                        enabled = !action.working,
                    ) {
                        Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            text = stringResource(R.string.admin_plan_change_image),
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                    TextButton(
                        onClick = onDeletePlan,
                        enabled = !action.working,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            text = stringResource(R.string.admin_plan_delete),
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                }
            }
        }

        if (imageError) {
            item {
                Text(
                    text = stringResource(R.string.admin_plan_image_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        action.planFailure?.let { item { Problem(it.message(), onDismissError) } }

        if (action.savedPositions) {
            item {
                Text(
                    text = stringResource(R.string.admin_plan_positions_saved),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        item {
            ParkingLevelPlanBox(
                level = plan,
                spots = partition.onCurrentLevel,
                editable = false,
                interactive = false,
            )
        }

        if (normalizedSpots.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.admin_plan_no_spots),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            item {
                Button(
                    onClick = { onOpenEditor(null) },
                    enabled = !action.working,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        text = stringResource(R.string.admin_plan_edit),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }

            item {
                SpotPartitionCard(
                    title = stringResource(R.string.admin_plan_unplaced_title, partition.unplaced.size),
                    emptyText = stringResource(R.string.admin_plan_unplaced_all_done),
                    spots = partition.unplaced,
                    selectedSpotId = null,
                    onSelect = { onOpenEditor(it.id) },
                )
            }

            item {
                SpotPartitionCard(
                    title = stringResource(R.string.admin_plan_placed_title, partition.onCurrentLevel.size),
                    emptyText = stringResource(R.string.admin_plan_placed_empty),
                    spots = partition.onCurrentLevel,
                    selectedSpotId = null,
                    onSelect = { onOpenEditor(it.id) },
                )
            }
        }
    }
}

private enum class SpotTrayTab { UNPLACED, PLACED }

@Composable
private fun PlanEditorContent(
    plan: ParkingLevel,
    spots: List<Spot>,
    action: SpotAction,
    initialSelectedSpotId: String?,
    editedPositions: Map<String, SpotPlanPosition?>,
    onUpdatePositions: (Map<String, SpotPlanPosition?>) -> Unit,
    onSavePositions: () -> Unit,
    onClose: () -> Unit,
    onDismissError: () -> Unit,
) {
    val normalizedSpots = remember(spots, plan.id) { normalizeSpotsForSinglePlan(spots, plan.id) }
    val partition = remember(normalizedSpots, plan, editedPositions) {
        partitionSpotsForLevel(
            spots = normalizedSpots,
            levels = listOf(plan),
            currentLevelId = plan.id,
            overrides = editedPositions,
        )
    }

    var selectedSpotId by rememberSaveable(plan.id) {
        mutableStateOf(initialSelectedSpotId ?: partition.unplaced.firstOrNull()?.id)
    }
    var trayTab by rememberSaveable(plan.id) {
        mutableStateOf(
            if (initialSelectedSpotId != null && partition.onCurrentLevel.any { it.id == initialSelectedSpotId }) {
                SpotTrayTab.PLACED
            } else if (partition.unplaced.isNotEmpty()) {
                SpotTrayTab.UNPLACED
            } else {
                SpotTrayTab.PLACED
            },
        )
    }
    var confirmDiscard by remember { mutableStateOf(false) }
    var confirmSaveWithUnplaced by remember { mutableStateOf(false) }

    LaunchedEffect(normalizedSpots) {
        val allIds = normalizedSpots.map { it.id }.toSet()
        if (selectedSpotId != null && selectedSpotId !in allIds) {
            selectedSpotId = null
        }
    }

    val selectedSpot = remember(partition, selectedSpotId) {
        (partition.onCurrentLevel + partition.unplaced).firstOrNull { it.id == selectedSpotId }
    }

    val requestClose = {
        if (editedPositions.isNotEmpty() && !action.working) {
            confirmDiscard = true
        } else if (!action.working) {
            onClose()
        }
    }

    BackHandler(enabled = !action.working, onBack = requestClose)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures { selectedSpotId = null }
            },
    ) {
        // Barra superior fija con volver y guardar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                IconButton(
                    onClick = requestClose,
                    enabled = !action.working,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(CoreR.string.action_back),
                    )
                }
                Text(
                    text = stringResource(R.string.admin_plan_edit),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
            }
            Button(
                onClick = {
                    if (partition.unplaced.isNotEmpty()) {
                        confirmSaveWithUnplaced = true
                    } else {
                        onSavePositions()
                    }
                },
                enabled = editedPositions.isNotEmpty() && !action.working,
                shape = CircleShape,
            ) {
                if (action.working) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.admin_form_save),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            action.planFailure?.let {
                Problem(it.message(), onDismissError)
            }

            SelectionHintCard(
                selectedSpot = selectedSpot,
                onRemoveFromPlan = { spot ->
                    onUpdatePositions(editedPositions + (spot.id to null))
                },
            )

            ParkingLevelPlanBox(
                level = plan,
                spots = partition.onCurrentLevel,
                selectedSpotId = selectedSpot?.id,
                editable = true,
                fillContainer = true,
                showZoomControls = true,
                modifier = Modifier.weight(1f),
                onSpotClick = { clicked ->
                    selectedSpotId = if (selectedSpotId == clicked.id) null else clicked.id
                },
                onTapOutsideImage = {
                    selectedSpotId = null
                },
                onTapImage = { x, y ->
                    val target = selectedSpot
                    val isUnplaced = target != null && partition.unplaced.any { it.id == target.id }
                    if (target != null && isUnplaced) {
                        onUpdatePositions(
                            editedPositions + (target.id to SpotPlanPosition(levelId = plan.id, x = x, y = y)),
                        )
                        val nextUnplaced = partition.unplaced.firstOrNull { it.id != target.id }
                        selectedSpotId = nextUnplaced?.id
                        if (nextUnplaced == null) {
                            trayTab = SpotTrayTab.PLACED
                        }
                    } else {
                        // Un lugar ya ubicado sólo se reubica arrastrándolo; tocar otra zona lo deselecciona.
                        selectedSpotId = null
                    }
                },
                onMoveSpot = { movedSpot, x, y ->
                    selectedSpotId = movedSpot.id
                    val originalPos = normalizedSpots.firstOrNull { it.id == movedSpot.id }?.planPosition
                    val newPos = SpotPlanPosition(levelId = plan.id, x = x, y = y)
                    onUpdatePositions(
                        if (originalPos == newPos) {
                            editedPositions - movedSpot.id
                        } else {
                            editedPositions + (movedSpot.id to newPos)
                        },
                    )
                },
            )
        }

        // Bandeja inferior fija para elegir spots pendientes o ubicados
        SpotSelectorBottomTray(
            activeTab = trayTab,
            unplaced = partition.unplaced,
            placed = partition.onCurrentLevel,
            selectedSpotId = selectedSpot?.id,
            onSelectTab = { trayTab = it },
            onSelectSpot = { clicked ->
                selectedSpotId = if (selectedSpotId == clicked.id) null else clicked.id
            },
        )
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(stringResource(R.string.admin_plan_discard_title)) },
            text = { Text(stringResource(R.string.admin_plan_discard_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDiscard = false
                        onClose()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(stringResource(R.string.admin_plan_discard_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) {
                    Text(stringResource(R.string.admin_plan_discard_keep))
                }
            },
        )
    }

    if (confirmSaveWithUnplaced) {
        AlertDialog(
            onDismissRequest = { confirmSaveWithUnplaced = false },
            title = { Text(stringResource(R.string.admin_plan_save_unplaced_title)) },
            text = {
                Text(stringResource(R.string.admin_plan_save_unplaced_body))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmSaveWithUnplaced = false
                        onSavePositions()
                    },
                ) {
                    Text(stringResource(R.string.admin_plan_save_unplaced_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmSaveWithUnplaced = false }) {
                    Text(stringResource(R.string.admin_plan_discard_keep))
                }
            },
        )
    }
}

@Composable
private fun SpotSelectorBottomTray(
    activeTab: SpotTrayTab,
    unplaced: List<Spot>,
    placed: List<Spot>,
    selectedSpotId: String?,
    onSelectTab: (SpotTrayTab) -> Unit,
    onSelectSpot: (Spot) -> Unit,
) {
    val activeList = if (activeTab == SpotTrayTab.UNPLACED) unplaced else placed

    Surface(
        tonalElevation = 3.dp,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(top = 8.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = activeTab == SpotTrayTab.UNPLACED,
                    onClick = { onSelectTab(SpotTrayTab.UNPLACED) },
                    label = {
                        Text(
                            text = stringResource(R.string.admin_plan_unplaced_short, unplaced.size),
                            fontWeight = if (activeTab == SpotTrayTab.UNPLACED) FontWeight.Bold else FontWeight.Medium,
                        )
                    },
                )
                FilterChip(
                    selected = activeTab == SpotTrayTab.PLACED,
                    onClick = { onSelectTab(SpotTrayTab.PLACED) },
                    label = {
                        Text(
                            text = stringResource(R.string.admin_plan_placed_short, placed.size),
                            fontWeight = if (activeTab == SpotTrayTab.PLACED) FontWeight.Bold else FontWeight.Medium,
                        )
                    },
                )
            }

            if (activeList.isEmpty()) {
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .padding(horizontal = 16.dp),
                ) {
                    Text(
                        text = stringResource(
                            if (activeTab == SpotTrayTab.UNPLACED) {
                                R.string.admin_plan_unplaced_all_done
                            } else {
                                R.string.admin_plan_placed_empty
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp),
                ) {
                    items(activeList, key = { it.id }) { spot ->
                        val icon = spot.type.legendIcon()
                        FilterChip(
                            selected = spot.id == selectedSpotId,
                            onClick = { onSelectSpot(spot) },
                            leadingIcon = if (icon != null) {
                                {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else {
                                null
                            },
                            label = { Text(spot.code, fontWeight = FontWeight.SemiBold) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectionHintCard(
    selectedSpot: Spot?,
    onRemoveFromPlan: (Spot) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val canRemove = selectedSpot?.planPosition != null
            Column(
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (selectedSpot != null) {
                            stringResource(R.string.admin_spot_code, selectedSpot.code)
                        } else {
                            stringResource(R.string.admin_plan_unselected_title)
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (selectedSpot != null) {
                        SpotCategoryBadge(spot = selectedSpot)
                    }
                }
                Text(
                    text = stringResource(
                        when {
                            selectedSpot == null -> R.string.admin_plan_unselected_hint
                            selectedSpot.planPosition != null -> R.string.admin_plan_selected_placed_hint
                            else -> R.string.admin_plan_selected_unplaced_hint
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(
                onClick = { selectedSpot?.let(onRemoveFromPlan) },
                enabled = canRemove,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                ),
            ) {
                Text(text = stringResource(R.string.admin_plan_remove_spot))
            }
        }
    }
}

@Composable
private fun SpotCategoryBadge(spot: Spot) {
    val badgeColor = if (spot.type == SpotType.STANDARD) {
        SensorParkTheme.colors.neutral
    } else {
        spotVisualColor(
            status = SpotStatus.FREE,
            type = spot.type,
            colors = SensorParkTheme.colors,
            eligible = true,
        )
    }
    val icon = spot.type.legendIcon()
    val label = when {
        spot.type == SpotType.PRIORITY && spot.priorityCategory == Category.PREGNANT ->
            stringResource(R.string.admin_category_pregnant)
        spot.type == SpotType.PRIORITY && spot.priorityCategory == Category.REDUCED_MOBILITY ->
            stringResource(R.string.admin_category_reduced_mobility)
        else -> spot.type.label()
    }

    Surface(
        color = badgeColor.container,
        contentColor = badgeColor.content,
        shape = CircleShape,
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
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpotPartitionCard(
    title: String,
    emptyText: String,
    spots: List<Spot>,
    selectedSpotId: String?,
    onSelect: (Spot) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            )
            if (spots.isEmpty()) {
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    spots.forEach { spot ->
                        FilterChip(
                            selected = spot.id == selectedSpotId,
                            onClick = { onSelect(spot) },
                            label = { Text(spot.code, fontWeight = FontWeight.SemiBold) },
                        )
                    }
                }
            }
        }
    }
}
