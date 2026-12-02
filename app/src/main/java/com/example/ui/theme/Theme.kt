package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkroomColorScheme = darkColorScheme(
    primary = EditorialGold,
    onPrimary = EditorialGoldDeep,
    primaryContainer = EditorialGoldContainer,
    onPrimaryContainer = EditorialGoldOnContainer,
    secondary = StudioTeal,
    onSecondary = StudioTealDark,
    secondaryContainer = StudioTealContainer,
    onSecondaryContainer = StudioTealOnContainer,
    tertiary = StatusAmber,
    onTertiary = EditorialGoldDeep,
    background = ObsidianCanvas,
    onBackground = GalleryIvory,
    surface = DarkroomSurface,
    onSurface = GalleryIvory,
    surfaceVariant = DarkroomSurfaceElevated,
    onSurfaceVariant = GalleryMuted,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = DarkroomSurface,
    surfaceContainer = DarkroomSurfaceElevated,
    surfaceContainerHigh = DarkroomSurfaceHighest,
    outline = DarkroomOutline,
    outlineVariant = DarkroomOutlineSubtle,
    error = StatusCrimson,
    onError = StatusCrimsonContainer,
    errorContainer = StatusCrimsonContainer,
    onErrorContainer = StatusCrimsonOnContainer
)

val LensaBoothShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LensaBoothTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkroomColorScheme,
        typography = LensaBoothTypography,
        shapes = LensaBoothShapes,
        content = content
    )
}
