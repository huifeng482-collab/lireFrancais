package com.lecrit.frenchreader.ui.theme

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.lecrit.frenchreader.BuildConfig

val LocalIsEInkMode = staticCompositionLocalOf { false }
val LocalReaderPalette = staticCompositionLocalOf { EditorialPaperPalette }

private val EditorialPaperColorScheme = lightColorScheme(
    primary = BordeauxPrimary,
    onPrimary = Color.White,
    primaryContainer = BordeauxTint,
    onPrimaryContainer = BordeauxPrimary,
    background = PaperBackground,
    onBackground = InkPrimary,
    surface = PaperBackground,
    onSurface = InkPrimary,
    surfaceVariant = ParchmentSurface,
    onSurfaceVariant = InkSecondary,
    outline = InkSecondary,
    outlineVariant = HairlineOutline
)

private val EInkMonochromeColorScheme = lightColorScheme(
    primary = Color.Black,
    onPrimary = Color.White,
    primaryContainer = Color.Black,
    onPrimaryContainer = Color.White,
    background = Color.White,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color.White,
    onSurfaceVariant = Color(0xFF222222),
    outline = Color.Black,
    outlineVariant = Color.Black
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorialPaperTheme(
    isEInk: Boolean = BuildConfig.IS_EINK_EDITION,
    content: @Composable () -> Unit
) {
    val colorScheme = if (isEInk) EInkMonochromeColorScheme else EditorialPaperColorScheme
    val palette = if (isEInk) EInkMonochromePalette else EditorialPaperPalette

    val themedContent: @Composable () -> Unit = {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = EditorialTypography,
            content = content
        )
    }

    if (isEInk) {
        // 墨水屏禁用触摸水波纹扩散动画，避免屏幕残影
        CompositionLocalProvider(
            LocalIsEInkMode provides true,
            LocalReaderPalette provides palette,
            LocalRippleConfiguration provides null,
            content = themedContent
        )
    } else {
        CompositionLocalProvider(
            LocalIsEInkMode provides false,
            LocalReaderPalette provides palette,
            content = themedContent
        )
    }
}
