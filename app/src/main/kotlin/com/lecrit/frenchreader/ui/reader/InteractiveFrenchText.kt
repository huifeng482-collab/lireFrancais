package com.lecrit.frenchreader.ui.reader

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.lecrit.frenchreader.model.WordExtractionResult
import com.lecrit.frenchreader.ui.theme.ArticleBodyStyle
import com.lecrit.frenchreader.ui.theme.LocalReaderPalette
import com.lecrit.frenchreader.util.FrenchTokenizer

@Composable
fun InteractiveFrenchText(
    paragraphIndex: Int,
    text: String,
    highlightedRange: IntRange?,
    onWordSelected: (Int, WordExtractionResult) -> Unit,
    onOutsideTap: (tapFractionX: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    val haptic = LocalHapticFeedback.current
    val palette = LocalReaderPalette.current
    val currentOnWordSelected by rememberUpdatedState(onWordSelected)
    val currentOnOutsideTap by rememberUpdatedState(onOutsideTap)

    val annotatedText = remember(text, highlightedRange, palette) {
        buildAnnotatedString {
            append(text)
            if (highlightedRange != null) {
                val start = highlightedRange.first.coerceIn(0, text.length)
                val end = (highlightedRange.last + 1).coerceIn(start, text.length)
                if (start < end) {
                    addStyle(
                        style = SpanStyle(
                            background = palette.wordHighlightBg,
                            color = palette.wordHighlightText,
                            fontWeight = FontWeight.Bold
                        ),
                        start = start,
                        end = end
                    )
                }
            }
        }
    }

    Text(
        text = annotatedText,
        style = ArticleBodyStyle.copy(color = palette.inkPrimary),
        onTextLayout = { layoutResult = it },
        modifier = modifier.pointerInput(paragraphIndex, text) {
            detectTapGestures(
                onTap = { offset ->
                    val fractionX = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    currentOnOutsideTap(fractionX)
                },
                onLongPress = { offset ->
                    val layout = layoutResult ?: return@detectTapGestures
                    if (layout.lineCount <= 0) return@detectTapGestures
                    if (offset.y < 0f || offset.y > layout.size.height) return@detectTapGestures

                    val line = layout.getLineForVerticalPosition(offset.y)
                    if (line !in 0 until layout.lineCount) return@detectTapGestures

                    val lineLeft = layout.getLineLeft(line)
                    val lineRight = layout.getLineRight(line)
                    if (offset.x < lineLeft - 24f || offset.x > lineRight + 24f) {
                        return@detectTapGestures
                    }

                    val extraction = runCatching {
                        val charOffset = layout.getOffsetForPosition(offset)
                        FrenchTokenizer.extractWordAt(text, charOffset)
                            ?: FrenchTokenizer.extractWordAt(text, (charOffset - 1).coerceAtLeast(0))
                    }.getOrNull()

                    if (extraction != null) {
                        runCatching { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
                        currentOnWordSelected(paragraphIndex, extraction)
                    }
                }
            )
        }
    )
}
