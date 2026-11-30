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
    /** Relleno fuerte de un lugar libre en el plano y la grilla: se distingue de lejos. */
    val freeSpot: StatusColor,
)

internal val LightStatusColors = SensorParkColors(
    positive = StatusColor(Color(0xFFE2F3E7), Color(0xFF0D5B2E)),
    warning = StatusColor(Color(0xFFFFE3A3), Color(0xFF5C3A00)),
    negative = StatusColor(Color(0xFFFBE3E1), Color(0xFF8C1616)),
    neutral = StatusColor(Color(0xFFD9DDE4), Color(0xFF333B49)),
    priority = StatusColor(Color(0xFFE8EEFC), Color(0xFF0E3B91)),
    electric = StatusColor(Color(0xFFFFF4D6), Color(0xFF6B4500)),
    motorcycle = StatusColor(Color(0xFFF3E5F5), Color(0xFF4A148C)),
    ineligible = StatusColor(Color(0xFFFFFFFF), Color(0xFF394458)),
    freeSpot = StatusColor(Color(0xFF12703A), Color(0xFFFFFFFF)),
)

internal val DarkStatusColors = SensorParkColors(
    positive = StatusColor(Color(0xFF173626), Color(0xFF7FD9A0)),
    warning = StatusColor(Color(0xFF46340F), Color(0xFFFFD98A)),
    negative = StatusColor(Color(0xFF3D1B1B), Color(0xFFFFC4BF)),
    neutral = StatusColor(Color(0xFF2A303B), Color(0xFFC3CAD6)),
    priority = StatusColor(Color(0xFF1C2B4A), Color(0xFFB9CEFF)),
    electric = StatusColor(Color(0xFF3A2B0D), Color(0xFFFFD98A)),
    motorcycle = StatusColor(Color(0xFF2D1936), Color(0xFFE1B8EA)),
    ineligible = StatusColor(Color(0xFF10141C), Color(0xFFD5DBE5)),
    freeSpot = StatusColor(Color(0xFF1B7F45), Color(0xFFFFFFFF)),
)

/** Lo provee SensorParkTheme. Fuera del tema (por ejemplo en un preview suelto) vale la versión clara. */
val LocalSensorParkColors = staticCompositionLocalOf { LightStatusColors }
