package com.sensorpark.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Fondo y texto de una pastilla o celda de estado. */
@Immutable
data class StatusColor(val container: Color, val content: Color)

/**
 * Colores con significado, iguales en toda la app: verde para lo disponible, ámbar para lo que
 * está por agotarse o reservado, rojo para lo lleno u ocupado y gris para lo que no funciona.
 * Nunca deberían ser la única pista: siempre van con un texto o un ícono.
 */
@Immutable
data class SensorParkColors(
    val positive: StatusColor,
    val warning: StatusColor,
    val negative: StatusColor,
    val neutral: StatusColor,
    val priority: StatusColor,
    val electric: StatusColor,
    val motorcycle: StatusColor,
    val ineligible: StatusColor,
)

internal val LightStatusColors = SensorParkColors(
    positive = StatusColor(Color(0xFFC8E6C9), Color(0xFF1B5E20)),
    warning = StatusColor(Color(0xFFFFE0B2), Color(0xFF7A3E00)),
    negative = StatusColor(Color(0xFFFFCDD2), Color(0xFF8E0000)),
    neutral = StatusColor(Color(0xFFE0E0E0), Color(0xFF424242)),
    priority = StatusColor(Color(0xFFE3F2FD), Color(0xFF0D47A1)),
    electric = StatusColor(Color(0xFFFFF8E1), Color(0xFFFF6F00)),
    motorcycle = StatusColor(Color(0xFFF3E5F5), Color(0xFF4A148C)),
    ineligible = StatusColor(Color(0xFFECEFF1), Color(0xFF607D8B)),
)

internal val DarkStatusColors = SensorParkColors(
    positive = StatusColor(Color(0xFF193926), Color(0xFF81C995)),
    warning = StatusColor(Color(0xFF3D2E14), Color(0xFFFFB95F)),
    negative = StatusColor(Color(0xFF3E1818), Color(0xFFF2B8B5)),
    neutral = StatusColor(Color(0xFF26282E), Color(0xFF9AA0A6)),
    priority = StatusColor(Color(0xFF132B44), Color(0xFF90CAF9)),
    electric = StatusColor(Color(0xFF3A2B0D), Color(0xFFFFCA28)),
    motorcycle = StatusColor(Color(0xFF2D1936), Color(0xFFCE93D8)),
    ineligible = StatusColor(Color(0xFF1E2429), Color(0xFF90A4AE)),
)

/** Lo provee SensorParkTheme. Fuera del tema (por ejemplo en un preview suelto) vale la versión clara. */
val LocalSensorParkColors = staticCompositionLocalOf { LightStatusColors }
