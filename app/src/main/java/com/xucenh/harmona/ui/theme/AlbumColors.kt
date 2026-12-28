package com.xucenh.harmona.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.core.graphics.ColorUtils
import kotlin.math.hypot

@Composable
internal fun rememberAlbumColorScheme(
    seedArgb: Int?,
    baseScheme: ColorScheme,
): ColorScheme {
    val target = remember(seedArgb, baseScheme) {
        albumColorScheme(seedArgb, baseScheme)
    }
    val motionScheme = MaterialTheme.motionScheme
    val animationSpec = remember(motionScheme) {
        motionScheme.defaultEffectsSpec<Color>()
    }
    val primary = animatedColor(target.primary, animationSpec, "albumPrimary")
    val onPrimary = animatedColor(target.onPrimary, animationSpec, "albumOnPrimary")
    val primaryContainer = animatedColor(
        target.primaryContainer,
        animationSpec,
        "albumPrimaryContainer",
    )
    val onPrimaryContainer = animatedColor(
        target.onPrimaryContainer,
        animationSpec,
        "albumOnPrimaryContainer",
    )
    val inversePrimary = animatedColor(
        target.inversePrimary,
        animationSpec,
        "albumInversePrimary",
    )
    val secondary = animatedColor(target.secondary, animationSpec, "albumSecondary")
    val onSecondary = animatedColor(target.onSecondary, animationSpec, "albumOnSecondary")
    val secondaryContainer = animatedColor(
        target.secondaryContainer,
        animationSpec,
        "albumSecondaryContainer",
    )
    val onSecondaryContainer = animatedColor(
        target.onSecondaryContainer,
        animationSpec,
        "albumOnSecondaryContainer",
    )
    val tertiary = animatedColor(target.tertiary, animationSpec, "albumTertiary")
    val onTertiary = animatedColor(target.onTertiary, animationSpec, "albumOnTertiary")
    val tertiaryContainer = animatedColor(
        target.tertiaryContainer,
        animationSpec,
        "albumTertiaryContainer",
    )
    val onTertiaryContainer = animatedColor(
        target.onTertiaryContainer,
        animationSpec,
        "albumOnTertiaryContainer",
    )
    val surface = animatedColor(target.surface, animationSpec, "albumSurface")
    val onSurface = animatedColor(target.onSurface, animationSpec, "albumOnSurface")
    val surfaceVariant = animatedColor(target.surfaceVariant, animationSpec, "albumSurfaceVariant")
    val onSurfaceVariant = animatedColor(
        target.onSurfaceVariant,
        animationSpec,
        "albumOnSurfaceVariant",
    )
    val inverseSurface = animatedColor(target.inverseSurface, animationSpec, "albumInverseSurface")
    val inverseOnSurface = animatedColor(
        target.inverseOnSurface,
        animationSpec,
        "albumInverseOnSurface",
    )
    val outline = animatedColor(target.outline, animationSpec, "albumOutline")
    val outlineVariant = animatedColor(target.outlineVariant, animationSpec, "albumOutlineVariant")
    val surfaceBright = animatedColor(target.surfaceBright, animationSpec, "albumSurfaceBright")
    val surfaceDim = animatedColor(target.surfaceDim, animationSpec, "albumSurfaceDim")
    val surfaceContainer = animatedColor(
        target.surfaceContainer,
        animationSpec,
        "albumSurfaceContainer",
    )
    val surfaceContainerHigh = animatedColor(
        target.surfaceContainerHigh,
        animationSpec,
        "albumSurfaceContainerHigh",
    )
    val surfaceContainerHighest = animatedColor(
        target.surfaceContainerHighest,
        animationSpec,
        "albumSurfaceContainerHighest",
    )
    val surfaceContainerLow = animatedColor(
        target.surfaceContainerLow,
        animationSpec,
        "albumSurfaceContainerLow",
    )
    val surfaceContainerLowest = animatedColor(
        target.surfaceContainerLowest,
        animationSpec,
        "albumSurfaceContainerLowest",
    )
    return target.copy(
        primary = primary.value,
        onPrimary = onPrimary.value,
        primaryContainer = primaryContainer.value,
        onPrimaryContainer = onPrimaryContainer.value,
        inversePrimary = inversePrimary.value,
        secondary = secondary.value,
        onSecondary = onSecondary.value,
        secondaryContainer = secondaryContainer.value,
        onSecondaryContainer = onSecondaryContainer.value,
        tertiary = tertiary.value,
        onTertiary = onTertiary.value,
        tertiaryContainer = tertiaryContainer.value,
        onTertiaryContainer = onTertiaryContainer.value,
        background = surface.value,
        onBackground = onSurface.value,
        surface = surface.value,
        onSurface = onSurface.value,
        surfaceVariant = surfaceVariant.value,
        onSurfaceVariant = onSurfaceVariant.value,
        surfaceTint = primary.value,
        inverseSurface = inverseSurface.value,
        inverseOnSurface = inverseOnSurface.value,
        outline = outline.value,
        outlineVariant = outlineVariant.value,
        surfaceBright = surfaceBright.value,
        surfaceDim = surfaceDim.value,
        surfaceContainer = surfaceContainer.value,
        surfaceContainerHigh = surfaceContainerHigh.value,
        surfaceContainerHighest = surfaceContainerHighest.value,
        surfaceContainerLow = surfaceContainerLow.value,
        surfaceContainerLowest = surfaceContainerLowest.value,
    )
}

@Composable
private fun animatedColor(
    target: Color,
    animationSpec: AnimationSpec<Color>,
    label: String,
): State<Color> = animateColorAsState(
    targetValue = target,
    animationSpec = animationSpec,
    label = label,
)

internal fun albumColorScheme(
    seedArgb: Int?,
    baseScheme: ColorScheme,
): ColorScheme {
    if (seedArgb == null) return baseScheme
    val tones = if (baseScheme.surface.luminance() < 0.5f) darkAlbumTones else lightAlbumTones
    fun roleColor(role: TonalRole): Color = tonalColor(seedArgb, role.tone, role.maxChroma)

    val primary = roleColor(tones.primary)
    val surface = roleColor(tones.surface)
    val onSurface = roleColor(tones.onSurface)
    return baseScheme.copy(
        primary = primary,
        onPrimary = roleColor(tones.onPrimary),
        primaryContainer = roleColor(tones.primaryContainer),
        onPrimaryContainer = roleColor(tones.onPrimaryContainer),
        inversePrimary = roleColor(tones.inversePrimary),
        secondary = roleColor(tones.secondary),
        onSecondary = roleColor(tones.onSecondary),
        secondaryContainer = roleColor(tones.secondaryContainer),
        onSecondaryContainer = roleColor(tones.onSecondaryContainer),
        tertiary = roleColor(tones.tertiary),
        onTertiary = roleColor(tones.onTertiary),
        tertiaryContainer = roleColor(tones.tertiaryContainer),
        onTertiaryContainer = roleColor(tones.onTertiaryContainer),
        background = surface,
        onBackground = onSurface,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = roleColor(tones.surfaceVariant),
        onSurfaceVariant = roleColor(tones.onSurfaceVariant),
        surfaceTint = primary,
        inverseSurface = roleColor(tones.inverseSurface),
        inverseOnSurface = roleColor(tones.inverseOnSurface),
        outline = roleColor(tones.outline),
        outlineVariant = roleColor(tones.outlineVariant),
        surfaceBright = roleColor(tones.surfaceBright),
        surfaceDim = roleColor(tones.surfaceDim),
        surfaceContainer = roleColor(tones.surfaceContainer),
        surfaceContainerHigh = roleColor(tones.surfaceContainerHigh),
        surfaceContainerHighest = roleColor(tones.surfaceContainerHighest),
        surfaceContainerLow = roleColor(tones.surfaceContainerLow),
        surfaceContainerLowest = roleColor(tones.surfaceContainerLowest),
    )
}

private fun tonalColor(seedArgb: Int, tone: Double, maxChroma: Double): Color {
    val lab = DoubleArray(3)
    ColorUtils.colorToLAB(seedArgb, lab)
    val chroma = hypot(lab[1], lab[2])
    val chromaScale = if (chroma > maxChroma) maxChroma / chroma else 1.0
    return Color(
        ColorUtils.LABToColor(
            tone,
            lab[1] * chromaScale,
            lab[2] * chromaScale,
        ),
    )
}

private data class TonalRole(val tone: Double, val maxChroma: Double)

private data class AlbumTones(
    val primary: TonalRole,
    val onPrimary: TonalRole,
    val primaryContainer: TonalRole,
    val onPrimaryContainer: TonalRole,
    val inversePrimary: TonalRole,
    val secondary: TonalRole,
    val onSecondary: TonalRole,
    val secondaryContainer: TonalRole,
    val onSecondaryContainer: TonalRole,
    val tertiary: TonalRole,
    val onTertiary: TonalRole,
    val tertiaryContainer: TonalRole,
    val onTertiaryContainer: TonalRole,
    val surface: TonalRole,
    val onSurface: TonalRole,
    val surfaceVariant: TonalRole,
    val onSurfaceVariant: TonalRole,
    val inverseSurface: TonalRole,
    val inverseOnSurface: TonalRole,
    val outline: TonalRole,
    val outlineVariant: TonalRole,
    val surfaceBright: TonalRole,
    val surfaceDim: TonalRole,
    val surfaceContainer: TonalRole,
    val surfaceContainerHigh: TonalRole,
    val surfaceContainerHighest: TonalRole,
    val surfaceContainerLow: TonalRole,
    val surfaceContainerLowest: TonalRole,
)

// Roles follow Material surface and accent tones, with chroma capped so every element takes the
// artwork's hue while foreground content keeps accessible contrast.
private val lightAlbumTones = AlbumTones(
    primary = TonalRole(42.0, 40.0),
    onPrimary = TonalRole(100.0, 0.0),
    primaryContainer = TonalRole(90.0, 32.0),
    onPrimaryContainer = TonalRole(14.0, 12.0),
    inversePrimary = TonalRole(78.0, 34.0),
    secondary = TonalRole(42.0, 24.0),
    onSecondary = TonalRole(100.0, 0.0),
    secondaryContainer = TonalRole(80.0, 34.0),
    onSecondaryContainer = TonalRole(14.0, 10.0),
    tertiary = TonalRole(30.0, 58.0),
    onTertiary = TonalRole(100.0, 0.0),
    tertiaryContainer = TonalRole(88.0, 34.0),
    onTertiaryContainer = TonalRole(14.0, 12.0),
    surface = TonalRole(92.0, 26.0),
    onSurface = TonalRole(14.0, 10.0),
    surfaceVariant = TonalRole(86.0, 20.0),
    onSurfaceVariant = TonalRole(32.0, 14.0),
    inverseSurface = TonalRole(22.0, 26.0),
    inverseOnSurface = TonalRole(92.0, 10.0),
    outline = TonalRole(52.0, 14.0),
    outlineVariant = TonalRole(76.0, 12.0),
    surfaceBright = TonalRole(96.0, 20.0),
    surfaceDim = TonalRole(86.0, 26.0),
    surfaceContainer = TonalRole(93.0, 22.0),
    surfaceContainerHigh = TonalRole(88.0, 24.0),
    surfaceContainerHighest = TonalRole(84.0, 28.0),
    surfaceContainerLow = TonalRole(95.0, 20.0),
    surfaceContainerLowest = TonalRole(98.0, 14.0),
)

private val darkAlbumTones = AlbumTones(
    primary = TonalRole(84.0, 28.0),
    onPrimary = TonalRole(18.0, 10.0),
    primaryContainer = TonalRole(30.0, 32.0),
    onPrimaryContainer = TonalRole(90.0, 12.0),
    inversePrimary = TonalRole(42.0, 40.0),
    secondary = TonalRole(80.0, 24.0),
    onSecondary = TonalRole(18.0, 10.0),
    secondaryContainer = TonalRole(36.0, 36.0),
    onSecondaryContainer = TonalRole(92.0, 12.0),
    tertiary = TonalRole(72.0, 54.0),
    onTertiary = TonalRole(14.0, 10.0),
    tertiaryContainer = TonalRole(34.0, 36.0),
    onTertiaryContainer = TonalRole(90.0, 12.0),
    surface = TonalRole(20.0, 26.0),
    onSurface = TonalRole(92.0, 10.0),
    surfaceVariant = TonalRole(32.0, 20.0),
    onSurfaceVariant = TonalRole(80.0, 14.0),
    inverseSurface = TonalRole(90.0, 24.0),
    inverseOnSurface = TonalRole(18.0, 10.0),
    outline = TonalRole(62.0, 14.0),
    outlineVariant = TonalRole(38.0, 16.0),
    surfaceBright = TonalRole(30.0, 26.0),
    surfaceDim = TonalRole(16.0, 22.0),
    surfaceContainer = TonalRole(17.0, 22.0),
    surfaceContainerHigh = TonalRole(26.0, 26.0),
    surfaceContainerHighest = TonalRole(32.0, 28.0),
    surfaceContainerLow = TonalRole(14.0, 20.0),
    surfaceContainerLowest = TonalRole(8.0, 12.0),
)
