package com.samirmariotti.cassaforte.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

val BrandIndigo = Color(0xFF5B4BFF)
val BrandViolet = Color(0xFF8A5CFF)
val BrandCyan = Color(0xFF2AC7E8)

/** Gradiente di marca, stile "card" delle app bancarie moderne. */
val BrandGradient = Brush.linearGradient(
    colors = listOf(BrandIndigo, BrandViolet, BrandCyan)
)

val SoftGradient = Brush.linearGradient(
    colors = listOf(
        Color(0xFF5B4BFF).copy(alpha = 0.16f),
        Color(0xFF8A5CFF).copy(alpha = 0.10f),
        Color(0xFF2AC7E8).copy(alpha = 0.14f)
    )
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF4B45E0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE5E2FF),
    onPrimaryContainer = Color(0xFF140F5C),
    secondary = Color(0xFF009E7A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC9F5E9),
    onSecondaryContainer = Color(0xFF00382A),
    tertiary = Color(0xFF7A5CFF),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE9E2FF),
    onTertiaryContainer = Color(0xFF251056),
    background = Color(0xFFF5F6FB),
    onBackground = Color(0xFF10121A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF10121A),
    surfaceVariant = Color(0xFFEDEFF7),
    onSurfaceVariant = Color(0xFF5B6070),
    outline = Color(0xFFC6CAD8),
    outlineVariant = Color(0xFFE4E7F0),
    error = Color(0xFFD92D20),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE4E2),
    onErrorContainer = Color(0xFF5C0F0A)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFAFA9FF),
    onPrimary = Color(0xFF19145E),
    primaryContainer = Color(0xFF322B86),
    onPrimaryContainer = Color(0xFFE6E3FF),
    secondary = Color(0xFF4FDDB4),
    onSecondary = Color(0xFF00382A),
    secondaryContainer = Color(0xFF00513E),
    onSecondaryContainer = Color(0xFFC9F5E9),
    tertiary = Color(0xFFC4B5FF),
    onTertiary = Color(0xFF2A1266),
    tertiaryContainer = Color(0xFF432B8C),
    onTertiaryContainer = Color(0xFFE9E2FF),
    background = Color(0xFF08090E),
    onBackground = Color(0xFFEEF0F7),
    surface = Color(0xFF12141C),
    onSurface = Color(0xFFEEF0F7),
    surfaceVariant = Color(0xFF1C1F2A),
    onSurfaceVariant = Color(0xFFA6ACBD),
    outline = Color(0xFF3A3F4E),
    outlineVariant = Color(0xFF242833),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF3B0905),
    errorContainer = Color(0xFF5C0F0A),
    onErrorContainer = Color(0xFFFEE4E2)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

private fun appTypography(): Typography {
    val base = Typography()
    return Typography(
        displayLarge = base.displayLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-1.5).sp),
        displayMedium = base.displayMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-1).sp),
        displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp),
        headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        labelMedium = base.labelMedium.copy(fontWeight = FontWeight.Medium)
    )
}

@Composable
fun CassaforteTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context)
            else dynamicLightColorScheme(context)

        darkTheme -> DarkColors
        else -> LightColors
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = appTypography(),
        shapes = AppShapes,
        content = content
    )
}
