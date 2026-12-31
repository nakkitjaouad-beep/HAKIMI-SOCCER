package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val HakimiLightColorScheme = lightColorScheme(
    primary = NavyDeep,
    onPrimary = Color.White,
    primaryContainer = NavyElevated,
    onPrimaryContainer = GoldBright,
    secondary = GoldDeep,
    onSecondary = Color.White,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = NavyDeep,
    tertiary = GoldPrimary,
    onTertiary = NavyDeep,
    background = LightBackground,
    onBackground = NavyDeep,
    surface = LightSurface,
    onSurface = NavyDeep,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF43536D),
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = StatusUnpaid,
    onError = Color.White,
    errorContainer = StatusUnpaidBg,
    onErrorContainer = StatusUnpaid
)

private val HakimiDarkColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = NavyDarker,
    primaryContainer = NavyElevated,
    onPrimaryContainer = GoldBright,
    secondary = GoldBright,
    onSecondary = NavyDarker,
    secondaryContainer = GoldContainerDark,
    onSecondaryContainer = GoldBright,
    tertiary = NavySoft,
    onTertiary = Color.White,
    background = DarkBackground,
    onBackground = Color(0xFFEBF0F7),
    surface = DarkSurface,
    onSurface = Color(0xFFEBF0F7),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFAAB8D0),
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = StatusUnpaidBgDark,
    onErrorContainer = Color(0xFFFECACA)
)

val HakimiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HakimiSoccerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) HakimiDarkColorScheme else HakimiLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = HakimiShapes,
        content = content
    )
}
