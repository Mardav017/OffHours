package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.core.model.AppThemeMode

@Immutable
data class OffHoursColors(
    val isDark: Boolean,
    val heroSurface: Color,
    val onHeroSurface: Color,
    val heroMuted: Color,
    val inverseCard: Color,
    val onInverseCard: Color,
    val inverseCardMuted: Color,
    val sheetSurface: Color,
    val workBlock: Color,
    val workBlockBorder: Color,
    val inkTertiary: Color,
    val hairline: Color,
    val priorityHigh: Color,
    val priorityMedium: Color,
    val priorityLow: Color,
    val doneGreen: Color,
    val warningAmber: Color
)

val LocalOffHoursColors = staticCompositionLocalOf {
    OffHoursColors(
        isDark = false,
        heroSurface = LightHeroSurface,
        onHeroSurface = LightOnHeroSurface,
        heroMuted = Color(0xFF9EA4B0),
        inverseCard = LightHeroSurface,
        onInverseCard = LightOnHeroSurface,
        inverseCardMuted = Color(0xFFB1B6C0),
        sheetSurface = LightSurface,
        workBlock = LightWorkBlock,
        workBlockBorder = LightWorkBorder,
        inkTertiary = LightInkTertiary,
        hairline = LightOutlineSubtle,
        priorityHigh = PriorityHighLight,
        priorityMedium = PriorityMediumLight,
        priorityLow = PriorityLowLight,
        doneGreen = DoneSageLight,
        warningAmber = WarningAmberLight
    )
}

private val LightColorScheme = lightColorScheme(
    primary = LightInkPrimary,
    onPrimary = Color.White,
    primaryContainer = LightSurfaceVariant,
    onPrimaryContainer = LightInkPrimary,
    secondary = LightInkSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE7E9EE),
    onSecondaryContainer = LightInkPrimary,
    background = LightBackground,
    onBackground = LightInkPrimary,
    surface = LightSurface,
    onSurface = LightInkPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightInkSecondary,
    outline = LightOutline,
    outlineVariant = LightOutlineSubtle,
    error = PriorityHighLight,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkInkPrimary,
    onPrimary = DarkBackground,
    primaryContainer = DarkSurfaceVariant,
    onPrimaryContainer = DarkInkPrimary,
    secondary = DarkInkSecondary,
    onSecondary = DarkBackground,
    secondaryContainer = Color(0xFF232730),
    onSecondaryContainer = DarkInkPrimary,
    background = DarkBackground,
    onBackground = DarkInkPrimary,
    surface = DarkSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkSecondary,
    outline = DarkOutline,
    outlineVariant = DarkOutlineSubtle,
    error = PriorityHighDark,
    onError = DarkBackground
)

private val OffHoursShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

object OffHoursTheme {
    val colors: OffHoursColors
        @Composable get() = LocalOffHoursColors.current
}

@Composable
fun OffHoursAppTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extras = if (darkTheme) {
        OffHoursColors(
            isDark = true,
            heroSurface = DarkHeroSurface,
            onHeroSurface = DarkOnHeroSurface,
            heroMuted = Color(0xFF9EA5B3),
            inverseCard = Color(0xFFF3F3F1),
            onInverseCard = Color(0xFF121316),
            inverseCardMuted = Color(0xFF5A5F6B),
            sheetSurface = DarkSurface,
            workBlock = DarkWorkBlock,
            workBlockBorder = DarkWorkBorder,
            inkTertiary = DarkInkTertiary,
            hairline = DarkOutlineSubtle,
            priorityHigh = PriorityHighDark,
            priorityMedium = PriorityMediumDark,
            priorityLow = PriorityLowDark,
            doneGreen = DoneSageDark,
            warningAmber = WarningAmberDark
        )
    } else {
        OffHoursColors(
            isDark = false,
            heroSurface = LightHeroSurface,
            onHeroSurface = LightOnHeroSurface,
            heroMuted = Color(0xFFA6ACB8),
            inverseCard = LightHeroSurface,
            onInverseCard = LightOnHeroSurface,
            inverseCardMuted = Color(0xFFAAB0BC),
            sheetSurface = LightSurface,
            workBlock = LightWorkBlock,
            workBlockBorder = LightWorkBorder,
            inkTertiary = LightInkTertiary,
            hairline = LightOutlineSubtle,
            priorityHigh = PriorityHighLight,
            priorityMedium = PriorityMediumLight,
            priorityLow = PriorityLowLight,
            doneGreen = DoneSageLight,
            warningAmber = WarningAmberLight
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalOffHoursColors provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = OffHoursShapes,
            content = content
        )
    }
}
