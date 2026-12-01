/**
 * Theme chung của Đàm Thoại theo hướng "Chuẩn iPhone": màu hệ thống iOS, font hệ thống,
 * tự đổi sáng / tối theo cài đặt của máy.
 */
package com.example.damthoai.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle

private fun DamPalette.toColorScheme() = if (isDark) {
    darkColorScheme(
        primary = tint, onPrimary = Color.White,
        secondary = tint, onSecondary = Color.White,
        background = groupedBg, onBackground = label,
        surface = cell, onSurface = label,
        surfaceVariant = fill, onSurfaceVariant = secondaryLabel,
        outline = separator, outlineVariant = separator,
        error = red, onError = Color.White,
    )
} else {
    lightColorScheme(
        primary = tint, onPrimary = Color.White,
        secondary = tint, onSecondary = Color.White,
        background = groupedBg, onBackground = label,
        surface = cell, onSurface = label,
        surfaceVariant = fill, onSurfaceVariant = secondaryLabel,
        outline = separator, outlineVariant = separator,
        error = red, onError = Color.White,
    )
}

@Composable
fun DamThoaiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkPalette else LightPalette
    CompositionLocalProvider(LocalDamPalette provides palette) {
        MaterialTheme(
            colorScheme = palette.toColorScheme(),
            typography = DamThoaiTypography,
            shapes = DamThoaiShapes,
            content = {
                ProvideTextStyle(TextStyle(fontFamily = BeVietnamPro, color = palette.label), content = content)
            }
        )
    }
}
