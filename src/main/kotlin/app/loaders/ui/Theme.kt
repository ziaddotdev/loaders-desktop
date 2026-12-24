package app.loaders.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font as PlatformFont
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Palette lifted one to one from the Android app (ui/theme/Color.kt, 1.3.2).
object Palette {
    val PrimaryLight = Color(0xFF171717)
    val OnPrimaryLight = Color(0xFFFFFFFF)
    val PrimaryContainerLight = Color(0xFFECEBE5)
    val OnPrimaryContainerLight = Color(0xFF171717)
    val SecondaryLight = Color(0xFFE5B900)
    val OnSecondaryLight = Color(0xFF171717)
    val SecondaryContainerLight = Color(0xFFFFEA8A)
    val OnSecondaryContainerLight = Color(0xFF171717)
    val TertiaryLight = Color(0xFF1B7A43)
    val OnTertiaryLight = Color(0xFFFFFFFF)
    val TertiaryContainerLight = Color(0xFFD4F4DF)
    val OnTertiaryContainerLight = Color(0xFF07331A)
    val BackgroundLight = Color(0xFFF7F7F4)
    val OnBackgroundLight = Color(0xFF171717)
    val SurfaceLight = Color(0xFFFFFFFF)
    val OnSurfaceLight = Color(0xFF171717)
    val SurfaceVariantLight = Color(0xFFECEBE5)
    val OnSurfaceVariantLight = Color(0xFF4E4B43)
    val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
    val SurfaceContainerLowLight = Color(0xFFFBFBF8)
    val SurfaceContainerLight = Color(0xFFF2F1EB)
    val SurfaceContainerHighLight = Color(0xFFECEBE5)
    val SurfaceContainerHighestLight = Color(0xFFE2E0D8)
    val OutlineLight = Color(0xFF77736A)
    val OutlineVariantLight = Color(0xFFD5D2C8)
    val ErrorLight = Color(0xFFBA1A1A)
    val OnErrorLight = Color(0xFFFFFFFF)
    val ErrorContainerLight = Color(0xFFFFDAD6)
    val OnErrorContainerLight = Color(0xFF410002)

    val PrimaryDark = Color(0xFFFFD400)
    val OnPrimaryDark = Color(0xFF171717)
    val PrimaryContainerDark = Color(0xFF332C08)
    val OnPrimaryContainerDark = Color(0xFFFFE566)
    val SecondaryDark = Color(0xFFFFD400)
    val OnSecondaryDark = Color(0xFF171717)
    val SecondaryContainerDark = Color(0xFF2B250C)
    val OnSecondaryContainerDark = Color(0xFFFFDF4D)
    val TertiaryDark = Color(0xFF5EE096)
    val OnTertiaryDark = Color(0xFF06381C)
    val TertiaryContainerDark = Color(0xFF124D2A)
    val OnTertiaryContainerDark = Color(0xFFC8FAD9)
    val BackgroundDark = Color(0xFF101010)
    val OnBackgroundDark = Color(0xFFF5F5F5)
    val SurfaceDark = Color(0xFF191919)
    val OnSurfaceDark = Color(0xFFF5F5F5)
    val SurfaceVariantDark = Color(0xFF242424)
    val OnSurfaceVariantDark = Color(0xFFBEBAB0)
    val SurfaceContainerLowestDark = Color(0xFF0C0C0C)
    val SurfaceContainerLowDark = Color(0xFF161616)
    val SurfaceContainerDark = Color(0xFF1D1D1D)
    val SurfaceContainerHighDark = Color(0xFF242424)
    val SurfaceContainerHighestDark = Color(0xFF2E2E2E)
    val OutlineDark = Color(0xFF77736A)
    val OutlineVariantDark = Color(0xFF34322E)
    val ErrorDark = Color(0xFFFFB4AB)
    val OnErrorDark = Color(0xFF690005)
    val ErrorContainerDark = Color(0xFF93000A)
    val OnErrorContainerDark = Color(0xFFFFDAD6)
}

val LoadersDarkColorScheme = darkColorScheme(
    primary = Palette.PrimaryDark,
    onPrimary = Palette.OnPrimaryDark,
    primaryContainer = Palette.PrimaryContainerDark,
    onPrimaryContainer = Palette.OnPrimaryContainerDark,
    secondary = Palette.SecondaryDark,
    onSecondary = Palette.OnSecondaryDark,
    secondaryContainer = Palette.SecondaryContainerDark,
    onSecondaryContainer = Palette.OnSecondaryContainerDark,
    tertiary = Palette.TertiaryDark,
    onTertiary = Palette.OnTertiaryDark,
    tertiaryContainer = Palette.TertiaryContainerDark,
    onTertiaryContainer = Palette.OnTertiaryContainerDark,
    background = Palette.BackgroundDark,
    onBackground = Palette.OnBackgroundDark,
    surface = Palette.SurfaceDark,
    onSurface = Palette.OnSurfaceDark,
    surfaceVariant = Palette.SurfaceVariantDark,
    onSurfaceVariant = Palette.OnSurfaceVariantDark,
    surfaceContainerLowest = Palette.SurfaceContainerLowestDark,
    surfaceContainerLow = Palette.SurfaceContainerLowDark,
    surfaceContainer = Palette.SurfaceContainerDark,
    surfaceContainerHigh = Palette.SurfaceContainerHighDark,
    surfaceContainerHighest = Palette.SurfaceContainerHighestDark,
    outline = Palette.OutlineDark,
    outlineVariant = Palette.OutlineVariantDark,
    error = Palette.ErrorDark,
    onError = Palette.OnErrorDark,
    errorContainer = Palette.ErrorContainerDark,
    onErrorContainer = Palette.OnErrorContainerDark,
)

val LoadersLightColorScheme = lightColorScheme(
    primary = Palette.PrimaryLight,
    onPrimary = Palette.OnPrimaryLight,
    primaryContainer = Palette.PrimaryContainerLight,
    onPrimaryContainer = Palette.OnPrimaryContainerLight,
    secondary = Palette.SecondaryLight,
    onSecondary = Palette.OnSecondaryLight,
    secondaryContainer = Palette.SecondaryContainerLight,
    onSecondaryContainer = Palette.OnSecondaryContainerLight,
    tertiary = Palette.TertiaryLight,
    onTertiary = Palette.OnTertiaryLight,
    tertiaryContainer = Palette.TertiaryContainerLight,
    onTertiaryContainer = Palette.OnTertiaryContainerLight,
    background = Palette.BackgroundLight,
    onBackground = Palette.OnBackgroundLight,
    surface = Palette.SurfaceLight,
    onSurface = Palette.OnSurfaceLight,
    surfaceVariant = Palette.SurfaceVariantLight,
    onSurfaceVariant = Palette.OnSurfaceVariantLight,
    surfaceContainerLowest = Palette.SurfaceContainerLowestLight,
    surfaceContainerLow = Palette.SurfaceContainerLowLight,
    surfaceContainer = Palette.SurfaceContainerLight,
    surfaceContainerHigh = Palette.SurfaceContainerHighLight,
    surfaceContainerHighest = Palette.SurfaceContainerHighestLight,
    outline = Palette.OutlineLight,
    outlineVariant = Palette.OutlineVariantLight,
    error = Palette.ErrorLight,
    onError = Palette.OnErrorLight,
    errorContainer = Palette.ErrorContainerLight,
    onErrorContainer = Palette.OnErrorContainerLight,
)

val LoadersShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

val PillShape = RoundedCornerShape(50)

private fun loadersFont(name: String, path: String, weight: FontWeight): Font =
    PlatformFont(path, weight, FontStyle.Normal)

/** IBM Plex Sans Arabic: the app's UI face, covers Arabic and Latin. */
val BodyUiFont = FontFamily(
    loadersFont("plex", "fonts/IBMPlexSansArabic-Regular.ttf", FontWeight.Normal),
    loadersFont("plex-medium", "fonts/IBMPlexSansArabic-Medium.ttf", FontWeight.Medium),
    loadersFont("plex-semibold", "fonts/IBMPlexSansArabic-SemiBold.ttf", FontWeight.SemiBold),
    loadersFont("plex-bold", "fonts/IBMPlexSansArabic-Bold.ttf", FontWeight.Bold),
)

/** Space Grotesk: Latin wordmark and display headings only. */
val BrandDisplayFont = FontFamily(
    loadersFont("grotesk-bold", "fonts/SpaceGrotesk-Bold.ttf", FontWeight.Bold),
)

val TechnicalMonoFont = FontFamily(
    loadersFont("mono", "fonts/JetBrainsMono-Regular.ttf", FontWeight.Normal),
)

private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = BodyUiFont,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
)

val LoadersTypography = Typography(
    displayLarge = style(57, 64, FontWeight.Bold),
    displayMedium = style(45, 52, FontWeight.Bold),
    displaySmall = style(32, 40, FontWeight.Bold),
    headlineLarge = style(32, 40, FontWeight.Bold),
    headlineMedium = style(26, 36, FontWeight.Bold),
    headlineSmall = style(22, 32, FontWeight.SemiBold),
    titleLarge = style(20, 29, FontWeight.Bold),
    titleMedium = style(16, 24, FontWeight.SemiBold),
    titleSmall = style(14, 22, FontWeight.SemiBold),
    bodyLarge = style(16, 26),
    bodyMedium = style(14, 23),
    bodySmall = style(12, 20),
    labelLarge = style(14, 20, FontWeight.SemiBold),
    labelMedium = style(12, 18, FontWeight.Medium),
    labelSmall = style(11, 16, FontWeight.Medium),
)

val LocalIsDarkTheme = staticCompositionLocalOf { true }

@Composable
fun LoadersTheme(dark: Boolean = true, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalIsDarkTheme provides dark) {
        MaterialTheme(
            colorScheme = if (dark) LoadersDarkColorScheme else LoadersLightColorScheme,
            shapes = LoadersShapes,
            typography = LoadersTypography,
            content = content,
        )
    }
}
