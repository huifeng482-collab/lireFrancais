package com.lecrit.frenchreader.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// 法式纸质书刊风（Editorial Paper）核心色彩规范
val PaperBackground = Color(0xFFFAF8F5)       // 主背景色：暖米纸色
val ParchmentSurface = Color(0xFFF3EFE6)      // 次级浮层/底板：浅羊皮纸色
val InkPrimary = Color(0xFF242424)            // 正文主文字：深炭灰
val InkSecondary = Color(0xFF6B655E)          // 次要/辅助文字：暖灰褐
val BordeauxPrimary = Color(0xFF8C2D2D)       // 主题强调色：法式酒红
val BordeauxTint = Color(0x1A8C2D2D)          // 选中态填充：法式酒红 10% 透明度
val HairlineOutline = Color(0xFFE5DFD3)       // 1dp 细分割线与边框：极浅暖灰
val WordHighlightYellow = Color(0xFFF4E4A6)   // 长按划词高亮：暖鹅黄荧光笔

@Immutable
data class ReaderPalette(
    val background: Color,
    val surfaceSecondary: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val accent: Color,
    val selectedChipBg: Color,
    val selectedChipText: Color,
    val outline: Color,
    val wordHighlightBg: Color,
    val wordHighlightText: Color,
    val dividerThickness: Dp,
    val surfaceBorderWidth: Dp,
    val shadowElevation: Dp
)

val EditorialPaperPalette = ReaderPalette(
    background = PaperBackground,
    surfaceSecondary = ParchmentSurface,
    inkPrimary = InkPrimary,
    inkSecondary = InkSecondary,
    accent = BordeauxPrimary,
    selectedChipBg = BordeauxTint,
    selectedChipText = BordeauxPrimary,
    outline = HairlineOutline,
    wordHighlightBg = WordHighlightYellow,
    wordHighlightText = InkPrimary,
    dividerThickness = 1.dp,
    surfaceBorderWidth = 1.dp,
    shadowElevation = 10.dp
)

val EInkMonochromePalette = ReaderPalette(
    background = Color.White,
    surfaceSecondary = Color.White,
    inkPrimary = Color.Black,
    inkSecondary = Color(0xFF222222),
    accent = Color.Black,
    selectedChipBg = Color.Black,
    selectedChipText = Color.White,
    outline = Color.Black,
    wordHighlightBg = Color.Black,
    wordHighlightText = Color.White,
    dividerThickness = 1.dp,
    surfaceBorderWidth = 2.dp,
    shadowElevation = 0.dp
)
