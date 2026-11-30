package com.sensorpark.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sensorpark.core.ui.R

/** Texto corrido: Barlow, de lectura cómoda en pantallas chicas. */
val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold),
)

/**
 * Títulos y números grandes (lugares, tiempos, contadores): Barlow Semi Condensed, que recuerda a la
 * señalética de los estacionamientos y deja entrar números grandes sin ocupar tanto ancho.
 */
val BarlowSemiCondensed = FontFamily(
    Font(R.font.barlowsemicondensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlowsemicondensed_bold, FontWeight.Bold),
)

private fun title(size: Int, line: Int) = TextStyle(
    fontFamily = BarlowSemiCondensed,
    fontWeight = FontWeight.Bold,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = 0.sp,
)

private fun body(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = Barlow,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = 0.sp,
)

val SensorParkTypography = Typography(
    displayLarge = title(57, 62),
    displayMedium = title(45, 50),
    displaySmall = title(36, 40),
    headlineLarge = title(32, 36),
    headlineMedium = title(28, 32),
    headlineSmall = title(24, 28),
    titleLarge = title(22, 26),
    titleMedium = body(17, 22, FontWeight.SemiBold),
    titleSmall = body(15, 20, FontWeight.SemiBold),
    bodyLarge = body(17, 24),
    bodyMedium = body(15, 21),
    bodySmall = body(14, 19),
    labelLarge = body(16, 20, FontWeight.SemiBold),
    labelMedium = body(14, 18, FontWeight.SemiBold),
    labelSmall = body(13, 16, FontWeight.SemiBold),
)
