package com.lecrit.frenchreader.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lecrit.frenchreader.model.LookupUiState
import com.lecrit.frenchreader.model.SentenceAnalysisUiState
import com.lecrit.frenchreader.ui.theme.LocalIsEInkMode
import com.lecrit.frenchreader.ui.theme.LocalReaderPalette

@Composable
fun TranslationBottomSheet(
    visible: Boolean,
    word: String,
    sentence: String,
    lookupState: LookupUiState?,
    sentenceAnalysisState: SentenceAnalysisUiState,
    onRetryClick: () -> Unit,
    onAnalyzeSentenceClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isEInk = LocalIsEInkMode.current

    if (isEInk) {
        if (visible) {
            Box(modifier = modifier) {
                TranslationSheetContent(
                    word = word,
                    sentence = sentence,
                    lookupState = lookupState,
                    sentenceAnalysisState = sentenceAnalysisState,
                    isEInk = true,
                    onRetryClick = onRetryClick,
                    onAnalyzeSentenceClick = onAnalyzeSentenceClick,
                    onDismiss = onDismiss
                )
            }
        }
    } else {
        AnimatedVisibility(
            visible = visible,
            modifier = modifier,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            TranslationSheetContent(
                word = word,
                sentence = sentence,
                lookupState = lookupState,
                sentenceAnalysisState = sentenceAnalysisState,
                isEInk = false,
                onRetryClick = onRetryClick,
                onAnalyzeSentenceClick = onAnalyzeSentenceClick,
                onDismiss = onDismiss
            )
        }
    }
}

@Composable
private fun TranslationSheetContent(
    word: String,
    sentence: String,
    lookupState: LookupUiState?,
    sentenceAnalysisState: SentenceAnalysisUiState,
    isEInk: Boolean,
    onRetryClick: () -> Unit,
    onAnalyzeSentenceClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalReaderPalette.current
    var accumulatedDrag by remember { mutableFloatStateOf(0f) }

    val sheetShape = if (isEInk) {
        RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
    } else {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .pointerInput(onDismiss) {
                detectVerticalDragGestures(
                    onDragStart = { accumulatedDrag = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        if (dragAmount > 0f) {
                            accumulatedDrag += dragAmount
                            if (accumulatedDrag > 72f) {
                                accumulatedDrag = 0f
                                onDismiss()
                            }
                        }
                    }
                )
            },
        shape = sheetShape,
        color = palette.surfaceSecondary,
        border = BorderStroke(palette.surfaceBorderWidth, palette.outline),
        shadowElevation = palette.shadowElevation
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 10.dp, bottom = 22.dp)
        ) {
            // 顶部拖拽指示条
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(if (isEInk) 3.dp else 4.dp)
                    .clip(CircleShape)
                    .background(palette.outline)
            )

            Spacer(modifier = Modifier.height(14.dp))

            // 单词标题栏 + 音标 + 词典来源 + 关闭按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = word,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 23.sp,
                            color = palette.inkPrimary
                        )
                        val pron = (lookupState as? LookupUiState.Found)?.result?.pron.orEmpty()
                        if (pron.isNotBlank()) {
                            Text(
                                text = "/$pron/",
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 13.sp,
                                color = palette.inkSecondary
                            )
                        }
                    }
                }

                val source = (lookupState as? LookupUiState.Found)?.result?.source.orEmpty()
                if (source.isNotBlank()) {
                    Text(
                        text = source,
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 11.sp,
                        color = palette.inkSecondary,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "关闭查词浮层",
                        tint = palette.inkSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = palette.dividerThickness, color = palette.outline)
            Spacer(modifier = Modifier.height(14.dp))

            when (lookupState) {
                null, LookupUiState.Loading -> {
                    if (isEInk) {
                        Text(
                            text = "[ 正在查词… ]",
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = palette.inkPrimary
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 6.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = palette.accent,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "正在查词…",
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 14.sp,
                                color = palette.inkSecondary
                            )
                        }
                    }
                }

                is LookupUiState.Found -> {
                    val result = lookupState.result
                    val showLemma = result.lemma.isNotBlank() &&
                        !result.lemma.equals(word, ignoreCase = true)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (result.pos.isNotBlank()) {
                            Text(
                                text = result.pos,
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = palette.accent
                            )
                        }
                        if (showLemma) {
                            Text(
                                text = "(原形: ${result.lemma})",
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 13.sp,
                                color = palette.inkSecondary
                            )
                        }
                    }

                    if (result.pos.isNotBlank() || showLemma) {
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    Text(
                        text = result.meaning,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp,
                        lineHeight = 24.sp,
                        color = palette.inkPrimary
                    )

                    if (result.note.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .height(14.dp)
                                    .background(palette.accent)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = result.note,
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 13.sp,
                                color = palette.inkSecondary
                            )
                        }
                    }
                }

                is LookupUiState.NotFound -> {
                    Text(
                        text = "词典暂未收录「${lookupState.word}」",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 14.sp,
                        color = palette.inkSecondary
                    )
                }

                is LookupUiState.Error -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = lookupState.message,
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = palette.accent
                        )
                        OutlinedButton(
                            onClick = onRetryClick,
                            border = BorderStroke(1.dp, palette.accent),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "重新查询",
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                                color = palette.accent
                            )
                        }
                    }
                }
            }

            if (sentence.isNotBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(thickness = palette.dividerThickness, color = palette.outline)
                Spacer(modifier = Modifier.height(12.dp))

                DeepSeekSentenceSection(
                    sentence = sentence,
                    state = sentenceAnalysisState,
                    isEInk = isEInk,
                    onAnalyzeClick = onAnalyzeSentenceClick
                )
            }
        }
    }
}

@Composable
private fun DeepSeekSentenceSection(
    sentence: String,
    state: SentenceAnalysisUiState,
    isEInk: Boolean,
    onAnalyzeClick: () -> Unit
) {
    val palette = LocalReaderPalette.current

    when (state) {
        SentenceAnalysisUiState.Idle -> {
            OutlinedButton(
                onClick = onAnalyzeClick,
                border = BorderStroke(1.dp, palette.accent),
                shape = RoundedCornerShape(if (isEInk) 3.dp else 6.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "DeepSeek 译原句与语法拆解",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = palette.accent
                )
            }
        }

        SentenceAnalysisUiState.Loading -> {
            if (isEInk) {
                Text(
                    text = "[ 正在用 DeepSeek 译析原句… ]",
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 13.sp,
                    color = palette.inkPrimary
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        color = palette.accent,
                        strokeWidth = 1.8.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "正在用 DeepSeek 译析原句…",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 13.sp,
                        color = palette.inkSecondary
                    )
                }
            }
        }

        SentenceAnalysisUiState.NeedApiKey -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "尚未配置 DeepSeek API Key，请返回首页点击右上角「设置」填写后使用原句译析。",
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = palette.inkSecondary
                )
                OutlinedButton(
                    onClick = onAnalyzeClick,
                    border = BorderStroke(1.dp, palette.accent),
                    shape = RoundedCornerShape(if (isEInk) 3.dp else 6.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "已配置，立即译析",
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = palette.accent
                    )
                }
            }
        }

        is SentenceAnalysisUiState.Success -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "DEEPSEEK 原句译析",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.sp,
                    color = palette.accent
                )
                Text(
                    text = sentence,
                    fontFamily = FontFamily.Serif,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = palette.inkSecondary
                )
                Text(
                    text = state.result.translation,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    color = palette.inkPrimary
                )
                if (state.result.contextMeaning.isNotBlank()) {
                    Text(
                        text = "语境义：${state.result.contextMeaning}",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = palette.accent
                    )
                }
                if (state.result.grammarNote.isNotBlank()) {
                    Text(
                        text = "语法点拨：${state.result.grammarNote}",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = palette.inkSecondary
                    )
                }
            }
        }

        is SentenceAnalysisUiState.Error -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = state.message,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = palette.accent
                )
                OutlinedButton(
                    onClick = onAnalyzeClick,
                    border = BorderStroke(1.dp, palette.accent),
                    shape = RoundedCornerShape(if (isEInk) 3.dp else 6.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "重新译析",
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = palette.accent
                    )
                }
            }
        }
    }
}
