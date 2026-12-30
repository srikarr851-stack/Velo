package com.velo.vault.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velo.vault.R
import com.velo.vault.data.VaultSettings

val VeloBackground = Color(0xFF09090B)
val VeloSurface = Color(0xFF141418)
val VeloHairline = Color(0xFF26262E)
val VeloText = Color(0xFFF2F2F5)
val VeloCyan = Color(0xFF5CF2FF)
val VeloViolet = Color(0xFFA78BFA)
val VeloRose = Color(0xFFFF4D7D)
val VeloMuted = Color(0xFF9A9AA8)

private val grotesk = FontFamily(
    Font(R.font.spacegrotesk_variable, FontWeight.Normal),
    Font(R.font.spacegrotesk_variable, FontWeight.Medium),
    Font(R.font.spacegrotesk_variable, FontWeight.SemiBold),
    Font(R.font.spacegrotesk_variable, FontWeight.Bold)
)
private val plexMono = FontFamily(
    Font(R.font.ibmplexmono_regular, FontWeight.Normal),
    Font(R.font.ibmplexmono_medium, FontWeight.Medium)
)

val VeloTypography = Typography(
    displayLarge = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Medium, fontSize = 56.sp, lineHeight = 58.sp),
    displayMedium = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Medium, fontSize = 42.sp, lineHeight = 46.sp),
    headlineLarge = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 36.sp),
    headlineMedium = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 31.sp),
    titleLarge = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 23.sp),
    titleSmall = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 15.sp)
)

private val veloColorScheme = darkColorScheme(
    primary = VeloCyan,
    onPrimary = VeloBackground,
    primaryContainer = VeloSurface,
    onPrimaryContainer = VeloCyan,
    secondary = VeloViolet,
    onSecondary = VeloBackground,
    secondaryContainer = VeloSurface,
    onSecondaryContainer = VeloViolet,
    tertiary = VeloRose,
    onTertiary = VeloBackground,
    background = VeloBackground,
    onBackground = VeloText,
    surface = VeloSurface,
    onSurface = VeloText,
    surfaceVariant = VeloSurface,
    onSurfaceVariant = VeloMuted,
    outline = VeloHairline,
    outlineVariant = VeloHairline,
    error = VeloRose,
    onError = VeloBackground,
    surfaceTint = Color.Transparent
)

val LocalVeloSettings = staticCompositionLocalOf<VaultSettings> { VaultSettings() }
val LocalMonoFont = staticCompositionLocalOf<FontFamily> { plexMono }

@Composable
fun VeloTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = veloColorScheme,
        typography = VeloTypography,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(6.dp),
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(22.dp),
            extraLarge = RoundedCornerShape(28.dp)
        ),
        content = content
    )
}

@Composable
fun VeloCompositionLocals(settings: VaultSettings, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalVeloSettings provides settings,
        LocalMonoFont provides plexMono
    ) { content() }
}
