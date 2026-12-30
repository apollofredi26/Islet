package app.islet.ui.theme

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Calm, neutral "grouped" palette with a blue tint and green switches. */
internal val Light = lightColorScheme(
    primary = Color(0xFF007AFF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E9FF),
    onPrimaryContainer = Color(0xFF002A5C),
    secondary = Color(0xFF5856D6),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE5E5EA),
    onSecondaryContainer = Color(0xFF1C1C1E),
    tertiary = Color(0xFF34C759),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD8F5DF),
    onTertiaryContainer = Color(0xFF0B3D1A),
    background = Color(0xFFF2F2F7),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFF2F2F7),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFE5E5EA),
    onSurfaceVariant = Color(0xFF6C6C70),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF7F7FA),
    surfaceContainerHighest = Color(0xFFEDEDF2),
    outline = Color(0xFFC6C6C8),
    outlineVariant = Color(0xFFDCDCE0),
    error = Color(0xFFFF3B30),
)

internal val Dark = darkColorScheme(
    primary = Color(0xFF0A84FF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0B3A70),
    onPrimaryContainer = Color(0xFFD9E9FF),
    // Also the name of the open tab, so it has to be light enough to read.
    secondary = Color(0xFF9B99FF),
    onSecondary = Color(0xFF1C1C1E),
    secondaryContainer = Color(0xFF2C2C2E),
    onSecondaryContainer = Color.White,
    tertiary = Color(0xFF30D158),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF0F3D1C),
    onTertiaryContainer = Color(0xFFD8F5DF),
    background = Color.Black,
    onBackground = Color.White,
    surface = Color.Black,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFF98989F),
    surfaceContainerLowest = Color(0xFF1C1C1E),
    surfaceContainerLow = Color(0xFF1C1C1E),
    surfaceContainer = Color(0xFF1C1C1E),
    surfaceContainerHigh = Color(0xFF242426),
    surfaceContainerHighest = Color(0xFF2C2C2E),
    outline = Color(0xFF545458),
    outlineVariant = Color(0xFF38383A),
    error = Color(0xFFFF453A),
)

private val base = Typography()

private val IsletTypography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = Fonts.Display, fontWeight = FontWeight.Bold),
    displayMedium = base.displayMedium.copy(fontFamily = Fonts.Display, fontWeight = FontWeight.Bold),
    displaySmall = base.displaySmall.copy(fontFamily = Fonts.Display, fontSize = 34.sp, lineHeight = 41.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    headlineLarge = base.headlineLarge.copy(fontFamily = Fonts.Display, fontWeight = FontWeight.Bold),
    headlineMedium = base.headlineMedium.copy(fontFamily = Fonts.Display, fontWeight = FontWeight.Bold),
    headlineSmall = base.headlineSmall.copy(fontFamily = Fonts.Display, fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontFamily = Fonts.Rounded, fontSize = 21.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleMedium = base.titleMedium.copy(fontFamily = Fonts.Rounded, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp),
    titleSmall = base.titleSmall.copy(fontFamily = Fonts.Rounded, fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.copy(fontFamily = Fonts.Text, fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = (-0.1).sp),
    bodyMedium = base.bodyMedium.copy(fontFamily = Fonts.Text, fontSize = 14.sp, lineHeight = 19.sp, letterSpacing = 0.sp),
    bodySmall = base.bodySmall.copy(fontFamily = Fonts.Text),
    labelLarge = base.labelLarge.copy(fontFamily = Fonts.Rounded, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    labelMedium = base.labelMedium.copy(fontFamily = Fonts.Rounded, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    labelSmall = base.labelSmall.copy(fontFamily = Fonts.Rounded, fontWeight = FontWeight.SemiBold),
)

val SwitchGreenLight = Color(0xFF34C759)
val SwitchGreenDark = Color(0xFF30D158)

@Composable
fun IsletTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    MaterialExpressiveTheme(
        colorScheme = if (dark) Dark else Light,
        motionScheme = MotionScheme.expressive(),
        typography = IsletTypography,
        // None of the languages Islet speaks is written from right to left.
        content = { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, content = content) },
    )
}

/** Large page titles: stretched, rounded Google Sans Flex. */
val TitleStyle = TextStyle(fontFamily = Fonts.Display, fontSize = 36.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp)
