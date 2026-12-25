package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val AlMizanLightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldPrimaryContainer,
    onPrimaryContainer = EmeraldOnPrimaryContainer,
    secondary = GoldSecondary,
    onSecondary = GoldOnSecondary,
    secondaryContainer = GoldSecondaryContainer,
    onSecondaryContainer = GoldOnSecondaryContainer,
    tertiary = ForestTertiary,
    onTertiary = ForestOnTertiary,
    tertiaryContainer = ForestTertiaryContainer,
    onTertiaryContainer = ForestOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LossRedLight,
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val AlMizanDarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = DarkEmeraldOnPrimary,
    primaryContainer = DarkEmeraldPrimaryContainer,
    onPrimaryContainer = DarkEmeraldOnPrimaryContainer,
    secondary = DarkGoldSecondary,
    onSecondary = DarkGoldOnSecondary,
    secondaryContainer = DarkGoldSecondaryContainer,
    onSecondaryContainer = DarkGoldOnSecondaryContainer,
    tertiary = DarkForestTertiary,
    onTertiary = DarkForestOnTertiary,
    tertiaryContainer = DarkForestTertiaryContainer,
    onTertiaryContainer = DarkForestOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = LossRedDark,
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

@Immutable
data class FinancialColors(
    val profit: Color,
    val loss: Color,
    val warning: Color,
    val info: Color,
    val gold: Color,
    val goldSoft: Color,
    val heroStart: Color,
    val heroEnd: Color,
)

val LocalFinancialColors = staticCompositionLocalOf {
    FinancialColors(
        profit = ProfitGreenLight,
        loss = LossRedLight,
        warning = WarningAmberLight,
        info = InfoTealLight,
        gold = GoldSecondary,
        goldSoft = GoldSecondaryContainer,
        heroStart = DeepHeroStart,
        heroEnd = DeepHeroEnd,
    )
}

val AlMizanShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AlMizanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) AlMizanDarkColorScheme else AlMizanLightColorScheme
    val financialColors = if (darkTheme) {
        FinancialColors(
            profit = ProfitGreenDark,
            loss = LossRedDark,
            warning = WarningAmberDark,
            info = InfoTealDark,
            gold = DarkGoldSecondary,
            goldSoft = DarkGoldSecondaryContainer,
            heroStart = Color(0xFF0A2E22),
            heroEnd = Color(0xFF134836),
        )
    } else {
        FinancialColors(
            profit = ProfitGreenLight,
            loss = LossRedLight,
            warning = WarningAmberLight,
            info = InfoTealLight,
            gold = GoldSecondary,
            goldSoft = GoldSecondaryContainer,
            heroStart = DeepHeroStart,
            heroEnd = DeepHeroEnd,
        )
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalFinancialColors provides financialColors,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AlMizanTypography,
            shapes = AlMizanShapes,
            content = content,
        )
    }
}
