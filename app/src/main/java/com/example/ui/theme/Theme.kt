package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class MewMode(val key: String, val label: String) {
    FOCUS("focus", "Focus"),
    NIGHT("night", "Night"),
    SUNRISE("sunrise", "Sunrise");

    companion object {
        fun fromKey(raw: String): MewMode =
            entries.firstOrNull { it.key == raw } ?: FOCUS
    }
}

@Immutable
data class MewPalette(
    val bg: Color,
    val panel: Color,
    val card: Color,
    val card2: Color,
    val accent: Color,
    val accent2: Color,
    val text: Color,
    val muted: Color,
    val glow: Color,
)

val LocalMewPalette = staticCompositionLocalOf {
    MewPalette(
        bg = FocusBg,
        panel = FocusPanel,
        card = FocusCard,
        card2 = FocusCard2,
        accent = FocusAccent,
        accent2 = FocusAccent2,
        text = Color.White,
        muted = FocusMuted,
        glow = FocusAccent.copy(alpha = 0.35f),
    )
}

private val MewShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun MewTimeTheme(
    mewMode: MewMode = MewMode.FOCUS,
    content: @Composable () -> Unit,
) {
    val target = when (mewMode) {
        MewMode.FOCUS -> MewPalette(
            bg = FocusBg,
            panel = FocusPanel,
            card = FocusCard,
            card2 = FocusCard2,
            accent = FocusAccent,
            accent2 = FocusAccent2,
            text = Color.White,
            muted = FocusMuted,
            glow = FocusAccent.copy(alpha = 0.36f),
        )
        MewMode.NIGHT -> MewPalette(
            bg = NightBg,
            panel = NightPanel,
            card = NightCard,
            card2 = NightCard2,
            accent = NightAccent,
            accent2 = NightAccent2,
            text = Color.White,
            muted = NightMuted,
            glow = NightAccent.copy(alpha = 0.36f),
        )
        MewMode.SUNRISE -> MewPalette(
            bg = SunriseBg,
            panel = SunrisePanel,
            card = SunriseCard,
            card2 = SunriseCard2,
            accent = SunriseAccent,
            accent2 = SunriseAccent2,
            text = Color.White,
            muted = SunriseMuted,
            glow = SunriseAccent.copy(alpha = 0.36f),
        )
    }

    val animSpec = tween<Color>(durationMillis = 450)
    val bg by animateColorAsState(target.bg, animSpec, label = "bg")
    val panel by animateColorAsState(target.panel, animSpec, label = "panel")
    val card by animateColorAsState(target.card, animSpec, label = "card")
    val card2 by animateColorAsState(target.card2, animSpec, label = "card2")
    val accent by animateColorAsState(target.accent, animSpec, label = "accent")
    val accent2 by animateColorAsState(target.accent2, animSpec, label = "accent2")
    val muted by animateColorAsState(target.muted, animSpec, label = "muted")

    val animatedPalette = MewPalette(
        bg = bg,
        panel = panel,
        card = card,
        card2 = card2,
        accent = accent,
        accent2 = accent2,
        text = Color.White,
        muted = muted,
        glow = accent.copy(alpha = 0.35f),
    )

    val colorScheme = darkColorScheme(
        primary = accent,
        onPrimary = Color.White,
        primaryContainer = card2,
        onPrimaryContainer = Color.White,
        secondary = accent2,
        onSecondary = ChipDarkText,
        secondaryContainer = card,
        onSecondaryContainer = Color.White,
        tertiary = ExamBadgeAmber,
        onTertiary = ChipDarkText,
        background = bg,
        onBackground = Color.White,
        surface = panel,
        onSurface = Color.White,
        surfaceVariant = card,
        onSurfaceVariant = muted,
        outline = card2,
        error = DangerCoral,
        onError = ChipDarkText,
    )

    CompositionLocalProvider(LocalMewPalette provides animatedPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MewTypography,
            shapes = MewShapes,
            content = content,
        )
    }
}
