package com.allnow.payments.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColors = lightColorScheme(
    primary = Brand,
    onPrimary = androidx.compose.ui.graphics.Color.White,
    secondary = BrandDark,
    background = Surface,
    onBackground = OnSurface,
)

private val DarkColors = darkColorScheme(
    primary = Brand,
    onPrimary = androidx.compose.ui.graphics.Color.White,
    secondary = BrandDark,
)

@Composable
fun AllNowPaymentsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}
