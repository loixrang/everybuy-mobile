package com.everybuy.mobile.ui.theme

import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.everybuy.mobile.R
import com.everybuy.mobile.ui.auth.AppFont
import com.everybuy.mobile.ui.auth.AppTheme

private val Poppins = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_semibold, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
    Font(R.font.poppins_bold, FontWeight.Bold),
)

private fun fontFamilyFor(font: AppFont): FontFamily = when (font) {
    AppFont.SYSTEM -> FontFamily.Default
    AppFont.POPPINS -> Poppins
}

/**
 * Material 3 Expressive shape scale. Everything is deliberately rounder than the
 * baseline Material scale so containers read as soft, tactile "expressive" surfaces.
 */
val EverybuyShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
    largeIncreased = RoundedCornerShape(32.dp),
    extraLargeIncreased = RoundedCornerShape(42.dp),
    extraExtraLarge = RoundedCornerShape(48.dp),
)

private val BaseTypography = Typography()

val LocalWarningColor = staticCompositionLocalOf { Color(0xFF7A4B00) }

private fun TextStyle.scale(family: FontFamily, size: TextUnit, weight: FontWeight): TextStyle = copy(
    fontFamily = family,
    fontSize = size,
    fontWeight = weight,
    lineHeight = size * 1.25f,
)

/** Compact type scale with clear size and weight contrast; system font scaling remains untouched. */
fun everybuyTypography(font: AppFont): Typography {
    val family = fontFamilyFor(font)
    fun TextStyle.s(size: TextUnit, weight: FontWeight) = scale(family, size, weight)
    return BaseTypography.copy(
        displayLarge = BaseTypography.displayLarge.s(32.sp, FontWeight.Bold),
        displayMedium = BaseTypography.displayMedium.s(28.sp, FontWeight.Bold),
        displaySmall = BaseTypography.displaySmall.s(24.sp, FontWeight.Bold),
        headlineLarge = BaseTypography.headlineLarge.s(28.sp, FontWeight.Bold),
        headlineMedium = BaseTypography.headlineMedium.s(24.sp, FontWeight.Bold),
        headlineSmall = BaseTypography.headlineSmall.s(20.sp, FontWeight.SemiBold),
        titleLarge = BaseTypography.titleLarge.s(18.sp, FontWeight.SemiBold),
        titleMedium = BaseTypography.titleMedium.s(16.sp, FontWeight.SemiBold),
        titleSmall = BaseTypography.titleSmall.s(14.sp, FontWeight.SemiBold),
        bodyLarge = BaseTypography.bodyLarge.s(15.sp, FontWeight.Normal),
        bodyMedium = BaseTypography.bodyMedium.s(14.sp, FontWeight.Normal),
        bodySmall = BaseTypography.bodySmall.s(12.sp, FontWeight.Normal),
        labelLarge = BaseTypography.labelLarge.s(13.sp, FontWeight.SemiBold),
        labelMedium = BaseTypography.labelMedium.s(12.sp, FontWeight.SemiBold),
        labelSmall = BaseTypography.labelSmall.s(12.sp, FontWeight.Normal),
        displayLargeEmphasized = BaseTypography.displayLargeEmphasized.s(32.sp, FontWeight.Bold),
        displayMediumEmphasized = BaseTypography.displayMediumEmphasized.s(28.sp, FontWeight.Bold),
        displaySmallEmphasized = BaseTypography.displaySmallEmphasized.s(24.sp, FontWeight.Bold),
        headlineLargeEmphasized = BaseTypography.headlineLargeEmphasized.s(28.sp, FontWeight.Bold),
        headlineMediumEmphasized = BaseTypography.headlineMediumEmphasized.s(24.sp, FontWeight.Bold),
        headlineSmallEmphasized = BaseTypography.headlineSmallEmphasized.s(20.sp, FontWeight.Bold),
        titleLargeEmphasized = BaseTypography.titleLargeEmphasized.s(18.sp, FontWeight.Bold),
        titleMediumEmphasized = BaseTypography.titleMediumEmphasized.s(16.sp, FontWeight.Bold),
        titleSmallEmphasized = BaseTypography.titleSmallEmphasized.s(14.sp, FontWeight.Bold),
        bodyLargeEmphasized = BaseTypography.bodyLargeEmphasized.s(15.sp, FontWeight.SemiBold),
        bodyMediumEmphasized = BaseTypography.bodyMediumEmphasized.s(14.sp, FontWeight.SemiBold),
        bodySmallEmphasized = BaseTypography.bodySmallEmphasized.s(12.sp, FontWeight.SemiBold),
        labelLargeEmphasized = BaseTypography.labelLargeEmphasized.s(13.sp, FontWeight.Bold),
        labelMediumEmphasized = BaseTypography.labelMediumEmphasized.s(12.sp, FontWeight.Bold),
        labelSmallEmphasized = BaseTypography.labelSmallEmphasized.s(12.sp, FontWeight.SemiBold),
    )
}

val EverybuyTypography: Typography = everybuyTypography(AppFont.SYSTEM)

/** Green seed-derived fallback used below API 31 and for the AMOLED variant. */
internal val GreenLightScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF2F6B4F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB4F1CE),
    onPrimaryContainer = Color(0xFF002114),
    inversePrimary = Color(0xFF98D5B2),
    secondary = Color(0xFF4E6355),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD0E8D7),
    onSecondaryContainer = Color(0xFF0B1F14),
    tertiary = Color(0xFF3A6470),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFBEEAF8),
    onTertiaryContainer = Color(0xFF001F26),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF6FBF4),
    onBackground = Color(0xFF181D19),
    surface = Color(0xFFF6FBF4),
    onSurface = Color(0xFF181D19),
    surfaceVariant = Color(0xFFDCE5DB),
    onSurfaceVariant = Color(0xFF404942),
    outline = Color(0xFF707972),
    outlineVariant = Color(0xFFBFC9C0),
    inverseSurface = Color(0xFF2C322D),
    inverseOnSurface = Color(0xFFEDF2EB),
    surfaceDim = Color(0xFFD6DBD5),
    surfaceBright = Color(0xFFF6FBF4),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F5EF),
    surfaceContainer = Color(0xFFEAEFE8),
    surfaceContainerHigh = Color(0xFFE4EAE3),
    surfaceContainerHighest = Color(0xFFDEE4DD),
    scrim = Color(0xFF000000),
)

internal val GreenDarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF98D5B2),
    onPrimary = Color(0xFF003825),
    primaryContainer = Color(0xFF155239),
    onPrimaryContainer = Color(0xFFB4F1CE),
    inversePrimary = Color(0xFF2F6B4F),
    secondary = Color(0xFFB4CCBB),
    onSecondary = Color(0xFF203528),
    secondaryContainer = Color(0xFF364B3E),
    onSecondaryContainer = Color(0xFFD0E8D7),
    tertiary = Color(0xFFA2CDDB),
    onTertiary = Color(0xFF023640),
    tertiaryContainer = Color(0xFF214B56),
    onTertiaryContainer = Color(0xFFBEEAF8),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF101410),
    onBackground = Color(0xFFE0E4DE),
    surface = Color(0xFF101410),
    onSurface = Color(0xFFE0E4DE),
    surfaceVariant = Color(0xFF404942),
    onSurfaceVariant = Color(0xFFBFC9C0),
    outline = Color(0xFF8A938B),
    outlineVariant = Color(0xFF404942),
    inverseSurface = Color(0xFFE0E4DE),
    inverseOnSurface = Color(0xFF2C322D),
    surfaceDim = Color(0xFF101410),
    surfaceBright = Color(0xFF363B36),
    surfaceContainerLowest = Color(0xFF0B0F0B),
    surfaceContainerLow = Color(0xFF181D19),
    surfaceContainer = Color(0xFF1C211C),
    surfaceContainerHigh = Color(0xFF262B26),
    surfaceContainerHighest = Color(0xFF313631),
    scrim = Color(0xFF000000),
)

/** True-black variant: background and surface are pure #000000. */
private val AmoledScheme: ColorScheme = GreenDarkScheme.copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF090C09),
    surfaceContainer = Color(0xFF101410),
    surfaceContainerHigh = Color(0xFF181D18),
    surfaceContainerHighest = Color(0xFF202620),
)

@Composable
fun EverybuyTheme(
    theme: AppTheme,
    font: AppFont = AppFont.SYSTEM,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val dark = when (theme) {
        AppTheme.SYSTEM -> systemDark
        AppTheme.LIGHT -> false
        AppTheme.DARK, AppTheme.AMOLED -> true
    }
    val colors = when {
        theme == AppTheme.AMOLED -> AmoledScheme
        theme == AppTheme.LIGHT -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) dynamicLightColorScheme(context) else GreenLightScheme
        theme == AppTheme.DARK -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) dynamicDarkColorScheme(context) else GreenDarkScheme
        else -> if (dark) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) dynamicDarkColorScheme(context) else GreenDarkScheme
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) dynamicLightColorScheme(context) else GreenLightScheme
        }
    }
    EverybuyTheme(colors = colors, font = font, content = content)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EverybuyTheme(
    colors: ColorScheme,
    font: AppFont = AppFont.SYSTEM,
    content: @Composable () -> Unit,
) {
    val warningColor = if (colors.surface.luminance() < 0.5f) Color(0xFFFFD08A) else Color(0xFF7A4B00)
    val typography = remember(font) { everybuyTypography(font) }
    CompositionLocalProvider(LocalWarningColor provides warningColor) {
        MaterialExpressiveTheme(
            colorScheme = colors,
            motionScheme = MotionScheme.expressive(),
            shapes = EverybuyShapes,
            typography = typography,
            content = content,
        )
    }
}

/** True when the system asks apps to remove animations (Settings > Remove animations). */
fun systemAnimationsEnabled(): Boolean = android.animation.ValueAnimator.areAnimatorsEnabled()

/** Observes the system animator scale so composed effects react to reduced-motion changes. */
@Composable
fun rememberSystemAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    var enabled by remember(context) { mutableStateOf(systemAnimationsEnabled()) }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                enabled = systemAnimationsEnabled()
            }
        }
        context.contentResolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer,
        )
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }
    return enabled
}
