package com.fintrack.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class FintrackColors(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val elevated: Color,
    val border: Color,
    val fg: Color,
    val muted: Color,
    val subtle: Color,
    val brand: Color,
    val income: Color,
    val expense: Color,
    val cash: Color,
    val digital: Color,
    val categoryPalette: List<Color>
)

val DarkFintrackColors = FintrackColors(
    isDark = true,
    bg = Color(0xFF090A0F),
    surface = Color(0xFF11131C),
    elevated = Color(0xFF171A26),
    border = Color(0xFF222533),
    fg = Color(0xFFF3F4F6),
    muted = Color(0xFF9CA3AF),
    subtle = Color(0xFF6B7280),
    brand = Color(0xFF6366F1),
    income = Color(0xFF10B981),
    expense = Color(0xFFF43F5E),
    cash = Color(0xFFF59E0B),
    digital = Color(0xFF06B6D4),
    categoryPalette = listOf(
        Color(0xFF6366F1),
        Color(0xFF10B981),
        Color(0xFFF59E0B),
        Color(0xFFF43F5E),
        Color(0xFF06B6D4),
        Color(0xFF8B5CF6),
        Color(0xFFEC4899),
        Color(0xFF14B8A6)
    )
)

val LightFintrackColors = FintrackColors(
    isDark = false,
    bg = Color(0xFFF5F6F8),
    surface = Color(0xFFFFFFFF),
    elevated = Color(0xFFF1F3F6),
    border = Color(0xFFE2E5EC),
    fg = Color(0xFF111827),
    muted = Color(0xFF586072),
    subtle = Color(0xFF868E9E),
    brand = Color(0xFF4F46E5),
    income = Color(0xFF047857),
    expense = Color(0xFFBE123C),
    cash = Color(0xFFB45309),
    digital = Color(0xFF0E7490),
    categoryPalette = listOf(
        Color(0xFF4F46E5),
        Color(0xFF047857),
        Color(0xFFB45309),
        Color(0xFFBE123C),
        Color(0xFF0E7490),
        Color(0xFF6D28D9),
        Color(0xFFBE185D),
        Color(0xFF0F766E)
    )
)

val LocalFintrackColors = staticCompositionLocalOf { DarkFintrackColors }
