package com.sensorpark.core.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/** Azul de la señalética: encabezados, botones principales y la pestaña activa. */
val PrimaryBlue = Color(0xFF1550C4)
val PrimaryLightBlue = Color(0xFF9DBBFF)

/** Amarillo de demarcación: la línea bajo los encabezados y los acentos. Nunca como fondo de texto chico sobre blanco. */
val SignalYellow = Color(0xFFFFC933)

/** Tinta casi negra: textos y el fondo de las cuentas regresivas. */
val Ink = Color(0xFF141B26)

val LightColorScheme = lightColorScheme(
    primary = PrimaryBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE7FF),
    onPrimaryContainer = Color(0xFF0E3B91),
    inversePrimary = PrimaryLightBlue,
    secondary = Color(0xFF475266),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE7EAF0),
    onSecondaryContainer = Ink,
    tertiary = Color(0xFF5C3A00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFF4D6),
    onTertiaryContainer = Color(0xFF4A3000),
    background = Color.White,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEDF0F5),
    onSurfaceVariant = Color(0xFF475266),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F8FB),
    surfaceContainer = Color(0xFFF2F4F8),
    surfaceContainerHigh = Color(0xFFEDF0F5),
    surfaceContainerHighest = Color(0xFFE4E8EF),
    outline = Color(0xFF6B778C),
    outlineVariant = Color(0xFFDDE2EA),
    error = Color(0xFF8C1616),
    onError = Color.White,
    errorContainer = Color(0xFFFBE3E1),
    onErrorContainer = Color(0xFF8C1616),
    scrim = Color.Black,
)

val DarkColorScheme = darkColorScheme(
    primary = PrimaryLightBlue,
    onPrimary = Color(0xFF0A1A40),
    primaryContainer = Color(0xFF24365C),
    onPrimaryContainer = Color(0xFFDCE7FF),
    inversePrimary = PrimaryBlue,
    secondary = Color(0xFFB5BECD),
    onSecondary = Color(0xFF1B222E),
    secondaryContainer = Color(0xFF2A303B),
    onSecondaryContainer = Color(0xFFEEF1F6),
    tertiary = Color(0xFFFFD98A),
    onTertiary = Color(0xFF3A2700),
    tertiaryContainer = Color(0xFF46340F),
    onTertiaryContainer = Color(0xFFFFE3A3),
    background = Color(0xFF10141C),
    onBackground = Color(0xFFEEF1F6),
    surface = Color(0xFF10141C),
    onSurface = Color(0xFFEEF1F6),
    surfaceVariant = Color(0xFF1B222E),
    onSurfaceVariant = Color(0xFFB5BECD),
    surfaceContainerLowest = Color(0xFF0B0F16),
    surfaceContainerLow = Color(0xFF151A24),
    surfaceContainer = Color(0xFF1B222E),
    surfaceContainerHigh = Color(0xFF232B38),
    surfaceContainerHighest = Color(0xFF2B3342),
    outline = Color(0xFF8390A6),
    outlineVariant = Color(0xFF2B3342),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF3D1B1B),
    onErrorContainer = Color(0xFFFFC4BF),
    scrim = Color.Black,
)
