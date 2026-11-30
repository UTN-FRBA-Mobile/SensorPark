package com.sensorpark.feature.parking

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Accessible
import androidx.compose.material.icons.filled.EvStation
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import java.util.Locale
import com.sensorpark.core.ui.components.icon
import com.sensorpark.core.ui.components.label
import com.sensorpark.core.ui.components.spotVisualColor
import com.sensorpark.core.ui.theme.SensorParkTheme
import com.sensorpark.domain.model.Category
import com.sensorpark.domain.model.Spot
import com.sensorpark.domain.model.SpotPlanPosition
import com.sensorpark.domain.model.SpotStatus
import com.sensorpark.domain.model.SpotType

private val SpotCellShape = RoundedCornerShape(12.dp)
private val LabelLineHeight = 11.sp
private val ArLocale = Locale.forLanguageTag("es-AR")

/** Un lugar como lo dibuja el plano. Es inmutable para que Compose se saltee las celdas sin cambios. */
@Immutable
internal data class SpotCell(
    val id: String,
    val code: String,
    val status: SpotStatus,
    val type: SpotType,
    val category: Category?,
    val planPosition: SpotPlanPosition? = null,
    val eligible: Boolean = true,
) {
    val isFree: Boolean get() = status == SpotStatus.FREE

    fun toSpot() = Spot(
        id = id,
        code = code,
        type = type,
        status = status,
        priorityCategory = category,
        planPosition = planPosition,
    )
}

internal fun Spot.toCell(userCategory: Category? = null) = SpotCell(
    id = id,
    code = code,
    status = status,
    type = type,
    category = priorityCategory,
    planPosition = planPosition,
    eligible = userCategory?.let(::canBeReservedBy) ?: true,
)

private fun SpotType.icon(): ImageVector? = when (this) {
    SpotType.STANDARD -> null
    SpotType.PRIORITY -> Icons.AutoMirrored.Filled.Accessible
    SpotType.MOTORCYCLE -> Icons.Filled.TwoWheeler
    SpotType.EV_CHARGING -> Icons.Filled.EvStation
}

/** Subcategoría de un lugar preferencial. */
@Composable
private fun Category.shortLabel(): String? = when (this) {
    Category.STANDARD -> null
    Category.PREGNANT -> stringResource(R.string.plan_category_pregnant)
    Category.REDUCED_MOBILITY -> stringResource(R.string.plan_category_mobility)
}

/** Una celda del plano. El estado va también en ícono y descripción, no sólo en color. */
@Composable
internal fun SpotCellView(cell: SpotCell, onReserve: (SpotCell) -> Unit, modifier: Modifier = Modifier) {
    val color = spotVisualColor(
        status = cell.status,
        type = cell.type,
        colors = SensorParkTheme.colors,
        eligible = cell.eligible,
    )
    val isBlockedPriority = !cell.eligible && cell.isFree && cell.type == SpotType.PRIORITY
    val categoryLabel = cell.category?.takeIf { cell.type == SpotType.PRIORITY }?.shortLabel()
    val statusLabel = cell.status.label()
    val typeLabel = if (cell.type != SpotType.STANDARD) cell.type.label() else null
    val baseDescription = stringResource(R.string.plan_spot_description, cell.code, statusLabel.lowercase(ArLocale))
    val description = remember(baseDescription, typeLabel, categoryLabel) {
        buildString {
            append(baseDescription)
            if (typeLabel != null) append(", ").append(typeLabel)
            if (categoryLabel != null) append(", ").append(categoryLabel)
        }
    }
    val borderColor = remember(color.content, cell.isFree, cell.type) {
        if (cell.isFree && cell.type != SpotType.STANDARD) color.content else color.content.copy(alpha = 0.35f)
    }
    val borderWidth = if (cell.isFree && cell.type != SpotType.STANDARD) 1.5.dp else 1.dp

    CompositionLocalProvider(LocalContentColor provides color.content) {
        Column(
            modifier = modifier
                .aspectRatio(1f)
                .clip(SpotCellShape)
                .background(color.container, SpotCellShape)
                .then(
                    if (isBlockedPriority) {
                        Modifier.drawWithContent {
                            drawContent()
                            val inset = size.width * 0.12f
                            drawLine(
                                color = color.content.copy(alpha = 0.7f),
                                start = Offset(inset, size.height - inset),
                                end = Offset(size.width - inset, inset),
                                strokeWidth = 2.dp.toPx(),
                            )
                        }
                    } else {
                        Modifier
                    },
                )
                .border(borderWidth, borderColor, SpotCellShape)
                .clickable(
                    enabled = true,
                    role = Role.Button,
                    onClick = { onReserve(cell) },
                )
                .semantics(mergeDescendants = true) { contentDescription = description }
                .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            // Arriba y no centrado: el tic, el número y la primera línea de la etiqueta quedan a la
            // misma altura en todas las celdas, y si la etiqueta no entra sigue hacia abajo.
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Top),
        ) {
            Icon(cell.status.icon(), contentDescription = null, modifier = Modifier.size(16.dp))
            Text(
                text = cell.code,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = color.content,
                maxLines = 1,
            )
            val typeIcon = cell.type.icon()
            // El ícono del tipo en su propia línea y, debajo, la aclaración de la categoría.
            if (typeIcon != null) Icon(typeIcon, contentDescription = null, modifier = Modifier.size(14.dp))
            if (categoryLabel != null) {
                Text(
                    text = categoryLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = LabelLineHeight),
                    color = color.content,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * La leyenda del plano y la grilla, dibujada igual que los lugares: el color y el ícono dicen el
 * estado, y los íconos chicos, el tipo.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SpotLegend(modifier: Modifier = Modifier) {
    val colors = SensorParkTheme.colors
    FlowRow(
        modifier = modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SpotStatus.entries.forEach { status ->
            LegendItem(status.label()) {
                LegendDot(spotVisualColor(status, SpotType.STANDARD, colors), status.icon())
            }
        }
        LegendItem(stringResource(R.string.plan_legend_priority_only)) {
            LegendDot(colors.ineligible, Icons.AutoMirrored.Filled.Accessible)
        }
        listOf(SpotType.PRIORITY, SpotType.MOTORCYCLE, SpotType.EV_CHARGING).forEach { type ->
            LegendItem(type.label()) {
                Icon(type.icon()!!, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun LegendItem(label: String, marker: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        marker()
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun LegendDot(color: com.sensorpark.core.ui.theme.StatusColor, icon: ImageVector) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(20.dp)
            .background(color.container, CircleShape)
            .border(1.5.dp, color.content.copy(alpha = 0.6f), CircleShape),
    ) {
        Icon(icon, contentDescription = null, tint = color.content, modifier = Modifier.size(12.dp))
    }
}
