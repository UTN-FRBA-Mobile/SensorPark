package com.sensorpark.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sensorpark.core.ui.R
import com.sensorpark.core.ui.theme.Ink
import com.sensorpark.core.ui.theme.SignalYellow

/**
 * Encabezado de pantalla con la identidad de la app: fondo azul, título en blanco y la línea amarilla
 * de demarcación abajo. Sin [onBack] no muestra la flecha (pantallas de inicio de cada pestaña).
 */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (dark) HeaderDark else MaterialTheme.colorScheme.primary)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = if (onBack != null) 4.dp else 16.dp, end = 8.dp, top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = Color.White,
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            actions()
        }
        Spacer(
            Modifier
                .fillMaxWidth()
                .height(5.dp)
                .background(SignalYellow),
        )
    }
}

private val HeaderDark = Color(0xFF10285E)

private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

/**
 * El lugar como se pinta en el piso: la palabra LUGAR arriba y el número grande abajo. El lector lo
 * dice junto ("Lugar 03"). [onDark] lo dibuja para fondos oscuros, con borde amarillo.
 */
@Composable
fun SpotCodeBadge(
    code: String,
    modifier: Modifier = Modifier,
    size: SpotBadgeSize = SpotBadgeSize.Medium,
    onDark: Boolean = false,
) {
    val label = stringResource(R.string.spot_badge_label)
    val content = if (onDark) Color.White else MaterialTheme.colorScheme.onSurface
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy((-2).dp),
        modifier = modifier
            .border(
                BorderStroke(if (size == SpotBadgeSize.Large) 4.dp else 3.dp, if (onDark) SignalYellow else content),
                RoundedCornerShape(size.corner),
            )
            .padding(horizontal = size.paddingH, vertical = 4.dp)
            .clearAndSetSemantics { contentDescription = "$label $code" },
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = size.labelSp.sp, letterSpacing = 0.6.sp),
            color = content,
        )
        Text(
            text = code,
            style = MaterialTheme.typography.displaySmall.copy(fontSize = size.codeSp.sp, lineHeight = size.codeSp.sp),
            color = content,
        )
    }
}

enum class SpotBadgeSize(val codeSp: Int, val labelSp: Int, val corner: Dp, val paddingH: Dp) {
    Small(24, 10, 10.dp, 8.dp),
    Medium(34, 11, 12.dp, 10.dp),
    Large(56, 13, 16.dp, 14.dp),
    Huge(96, 15, 22.dp, 28.dp),
}

/** Pastilla neutra con el tipo de lugar ("Común", "Moto"…), para que siempre quede escrito. */
@Composable
fun SpotTypeTag(text: String, modifier: Modifier = Modifier, large: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = if (large) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = if (large) 12.dp else 8.dp, vertical = if (large) 4.dp else 2.dp),
        )
    }
}

/** Bloque oscuro de cuenta regresiva: el dato más importante de la pantalla, en amarillo grande. */
@Composable
fun CountdownPanel(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Ink, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White)
            Text(value, style = MaterialTheme.typography.displaySmall, color = SignalYellow)
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}
