package com.example.mumbailocalwo.presentation.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme

// Amber on black, after the platform indicator boards. Amber marks the next train and main actions.
private val Amber = Color(0xFFFFC14D)
private val AmberContainer = Color(0xFF33270C)

val OnTime = Color(0xFF7FD99A)
val Late = Color(0xFFFF9A62)
val Cancelled = Color(0xFFFF7A78)
val AirCon = Color(0xFF7CCBFF)
val Ladies = Color(0xFFFFA3C7)

private val Colors = ColorScheme(
    primary = Amber,
    primaryDim = Color(0xFFE0A63A),
    primaryContainer = AmberContainer,
    onPrimary = Color(0xFF241900),
    onPrimaryContainer = Color(0xFFFFE3AE),
    secondary = Color(0xFFDAD7D0),
    secondaryDim = Color(0xFFBDBAB3),
    secondaryContainer = Color(0xFF2B2C30),
    onSecondary = Color(0xFF1B1C1F),
    onSecondaryContainer = Color(0xFFF3F1EC),
    tertiary = AirCon,
    onTertiary = Color(0xFF00263B),
    surfaceContainerLow = Color(0xFF141517),
    surfaceContainer = Color(0xFF1D1E21),
    surfaceContainerHigh = Color(0xFF2B2C30),
    onSurface = Color(0xFFF3F1EC),
    onSurfaceVariant = Color(0xFFB9B6AF),
    outline = Color(0xFF8A8780),
    outlineVariant = Color(0xFF46453F),
    background = Color.Black,
    onBackground = Color(0xFFF3F1EC),
    error = Cancelled,
    onError = Color(0xFF330505),
)

/** Digits of equal width, so times line up and countdowns do not jitter. */
val TextStyle.tabular: TextStyle get() = copy(fontFeatureSettings = "tnum")

/** Railway line colours, lightened to stay legible on black. */
fun lineColor(lineCode: String): Color = when (lineCode.uppercase()) {
    "C" -> Color(0xFF5AA9FF)
    "W" -> Color(0xFFFF6B61)
    "H" -> Color(0xFF5CCB75)
    "T" -> Color(0xFFC58AF0)
    "U" -> Color(0xFFFFA040)
    "DVP" -> Color(0xFF45CFE0)
    else -> Color(0xFFB9B6AF)
}

fun lineName(lineCode: String): String = when (lineCode.uppercase()) {
    "C" -> "Central"
    "W" -> "Western"
    "H" -> "Harbour"
    "T" -> "Trans-Harbour"
    "U" -> "Uran"
    "DVP" -> "Diva–Vasai"
    else -> lineCode
}

@Composable
fun MumbaiLocalTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
