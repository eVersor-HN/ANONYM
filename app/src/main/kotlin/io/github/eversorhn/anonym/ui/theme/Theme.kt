package io.github.eversorhn.anonym.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

// Every role is mapped on purpose. Anything left to darkColorScheme()'s defaults falls back to
// Material's baseline palette, which is violet — and the components that reach for the roles nobody
// thinks about (TimePicker's selected hour and AM/PM, SegmentedButton's selected segment, menu and
// dialog containers) then render purple and wine-red in the middle of a monochrome app. Adding a
// component is safe only while this list stays exhaustive.
private val CorpoColorScheme = darkColorScheme(
    primary = CorpoAccent,
    onPrimary = CorpoVoid,
    primaryContainer = CorpoSteel,
    onPrimaryContainer = CorpoAccent,
    inversePrimary = CorpoVoid,
    secondary = CorpoAccentMuted,
    onSecondary = CorpoVoid,
    // Selected-but-not-primary surfaces: a lifted grey block with bright text, so "chosen" reads as
    // brighter than its neighbours rather than dimmer.
    secondaryContainer = CorpoSteel,
    onSecondaryContainer = CorpoAccent,
    tertiary = CorpoWarn,
    onTertiary = CorpoVoid,
    tertiaryContainer = CorpoSteel,
    onTertiaryContainer = CorpoAccent,
    error = CorpoDanger,
    onError = CorpoVoid,
    // Must not repeat a value used by another container role: Material resolves a Card's content
    // colour by looking the container colour up in this scheme, so giving errorContainer the same
    // grey as surfaceVariant turned every TerminalCard's text red.
    errorContainer = CorpoDanger,
    onErrorContainer = CorpoVoid,
    background = CorpoVoid,
    onBackground = CorpoTextPrimary,
    surface = CorpoSurface,
    onSurface = CorpoTextPrimary,
    surfaceVariant = CorpoSurfaceRaised,
    onSurfaceVariant = CorpoTextSecondary,
    surfaceTint = CorpoAccent,
    inverseSurface = CorpoAccent,
    inverseOnSurface = CorpoVoid,
    // The container ramp climbs from true black so menus and dialogs separate from the background
    // by lightness alone, the same way the rest of the hierarchy does.
    surfaceBright = CorpoSteel,
    surfaceDim = CorpoVoid,
    surfaceContainerLowest = CorpoVoid,
    surfaceContainerLow = CorpoSurface,
    surfaceContainer = CorpoSurfaceRaised,
    surfaceContainerHigh = CorpoSurfaceRaised,
    surfaceContainerHighest = CorpoSteel,
    outline = CorpoSteel,
    outlineVariant = CorpoSteel,
    scrim = CorpoVoid,
)

// Corpo-cyberpunk geometry: hard rectangular edges, with a single chamfered corner on
// larger surfaces (the clipped-corner motif of corporate HUD panels).
private val CorpoShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(0.dp),
    medium = CutCornerShape(topEnd = 10.dp),
    large = CutCornerShape(topEnd = 14.dp),
    extraLarge = CutCornerShape(topEnd = 18.dp),
)

@Composable
fun AnonymTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CorpoColorScheme,
        typography = CorpoTypography,
        shapes = CorpoShapes,
        content = content,
    )
}
