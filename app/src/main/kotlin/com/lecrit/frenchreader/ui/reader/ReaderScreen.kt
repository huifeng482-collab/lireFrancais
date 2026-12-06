package com.lecrit.frenchreader.ui.reader

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lecrit.frenchreader.ui.theme.ArticleTitleStyle
import com.lecrit.frenchreader.ui.theme.LocalIsEInkMode
import com.lecrit.frenchreader.ui.theme.LocalReaderPalette
import com.lecrit.frenchreader.util.EInkPagination
import com.lecrit.frenchreader.util.PageTurnDirection
import com.lecrit.frenchreader.util.PageTurnKeyDispatcher
import com.lecrit.frenchreader.util.ReadingArchiveCodec
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    onBackClick: () -> Unit,
    pageTurnDispatcher: PageTurnKeyDispatcher? = null
) {
    val article by viewModel.article.collectAsStateWithLifecycle()
    val isLoadingFullText by viewModel.isLoadingFullText.collectAsStateWithLifecycle()
    val selectedWord by viewModel.selectedWord.collectAsStateWithLifecycle()
    val lookupState by viewModel.lookupState.collectAsStateWithLifecycle()
    val sentenceAnalysisState by viewModel.sentenceAnalysisState.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()
    val isFavorite by viewModel.isFavorite.collectAsStateWithLifecycle()

    val isEInk = LocalIsEInkMode.current
    val palette = LocalReaderPalette.current
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()

    var viewportHeightPx by remember { mutableIntStateOf(0) }
    var isRefreshingScreen by remember { mutableStateOf(false) }

    // 阅读时默认隐藏上边栏；轻触正文（非墨水屏任意位置 / 墨水屏中间 50% 热区）可呼出或收起
    var isTopBarVisible by remember { mutableStateOf(false) }

    val pageInfo by remember(viewportHeightPx) {
        derivedStateOf {
            EInkPagination.computePageInfo(
                currentOffset = scrollState.value,
                maxOffset = scrollState.maxValue,
                viewportHeightPx = viewportHeightPx
            )
        }
    }

    val jumpPreviousPage: () -> Unit = {
        coroutineScope.launch {
            val target = EInkPagination.computePrevOffset(scrollState.value, viewportHeightPx)
            scrollState.scrollTo(target)
        }
    }

    val jumpNextPage: () -> Unit = {
        coroutineScope.launch {
            val target = EInkPagination.computeNextOffset(
                currentOffset = scrollState.value,
                maxOffset = scrollState.maxValue,
                viewportHeightPx = viewportHeightPx
            )
            scrollState.scrollTo(target)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.toastEvent.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(selectedWord) {
        if (selectedWord != null) {
            isTopBarVisible = false
        }
    }

    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { it }
            .collect {
                isTopBarVisible = false
                if (viewModel.selectedWord.value != null) {
                    viewModel.dismissLookup()
                }
            }
    }

    // 墨水屏模式监听音量键 / 硬件翻页键
    if (isEInk && pageTurnDispatcher != null) {
        LaunchedEffect(pageTurnDispatcher) {
            pageTurnDispatcher.events.collect { direction ->
                isTopBarVisible = false
                if (viewModel.selectedWord.value != null) {
                    viewModel.dismissLookup()
                }
                when (direction) {
                    PageTurnDirection.PREVIOUS -> jumpPreviousPage()
                    PageTurnDirection.NEXT -> jumpNextPage()
                }
            }
        }
    }

    val currentArticle = article
    if (currentArticle == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .statusBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "未找到对应文章",
                fontFamily = FontFamily.SansSerif,
                fontSize = 15.sp,
                color = palette.inkSecondary
            )
        }
        return
    }

    val savedPosition = remember(currentArticle.id) { viewModel.initialScrollPosition }
    var hasRestoredScroll by remember(currentArticle.id) {
        mutableStateOf(savedPosition.scrollOffsetPx <= 0 && savedPosition.scrollProgress <= 0f)
    }

    // 首次进入或重启定位到上次停止阅读的位置（若在拉取原网页全文，先等待全文排版就绪再滚动）
    LaunchedEffect(currentArticle.id, isLoadingFullText, hasRestoredScroll) {
        if (!isLoadingFullText && !hasRestoredScroll) {
            val maxVal = withTimeoutOrNull(600L) {
                snapshotFlow { scrollState.maxValue }.first { it > 0 }
            } ?: scrollState.maxValue
            val target = ReadingArchiveCodec.resolveRestoreScrollOffset(savedPosition, maxVal)
            if (target > 0) {
                scrollState.scrollTo(target)
            }
            hasRestoredScroll = true
        }
    }

    // 滚动停顿后自动防抖持久化当前阅读位置
    LaunchedEffect(currentArticle.id, hasRestoredScroll) {
        if (hasRestoredScroll) {
            snapshotFlow { scrollState.value to scrollState.maxValue }
                .distinctUntilChanged()
                .collectLatest { (offset, maxVal) ->
                    delay(250)
                    val progress = if (maxVal > 0) offset.toFloat() / maxVal else 0f
                    viewModel.saveReadingPosition(offset, progress, flushImmediately = false)
                }
        }
    }

    // 切后台、退栈或强杀前同步刷新保存当前位置
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, currentArticle.id, hasRestoredScroll) {
        val flushProgress = {
            if (hasRestoredScroll) {
                val maxVal = scrollState.maxValue
                val offset = scrollState.value
                val progress = if (maxVal > 0) offset.toFloat() / maxVal else 0f
                viewModel.saveReadingPosition(offset, progress, flushImmediately = true)
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                flushProgress()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            flushProgress()
        }
    }

    val handleBodyTap: (Float) -> Unit = { tapFractionX ->
        if (selectedWord != null) {
            viewModel.dismissLookup()
        } else if (isEInk) {
            when {
                tapFractionX < 0.25f -> {
                    isTopBarVisible = false
                    jumpPreviousPage()
                }
                tapFractionX > 0.75f -> {
                    isTopBarVisible = false
                    jumpNextPage()
                }
                else -> isTopBarVisible = !isTopBarVisible
            }
        } else {
            isTopBarVisible = !isTopBarVisible
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .onSizeChanged { viewportHeightPx = it.height }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { handleBodyTap(0.5f) }
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp)
        ) {
            // 文章来源、题材与预计阅读时长
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val metaLeft = if (currentArticle.isFromRss) {
                    "${currentArticle.sourceName.uppercase()} · ${currentArticle.category} · ${currentArticle.difficulty.label}"
                } else {
                    "${currentArticle.category} · ${currentArticle.difficulty.label}"
                }
                Text(
                    text = metaLeft,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    letterSpacing = 1.2.sp,
                    color = palette.accent
                )
                val metaRight = buildString {
                    currentArticle.publishedAt?.let {
                        append(it)
                        append(" · ")
                    }
                    append("${currentArticle.readingMinutes} min")
                }
                Text(
                    text = metaRight,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 12.sp,
                    color = palette.inkSecondary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = currentArticle.title,
                style = ArticleTitleStyle.copy(color = palette.inkPrimary)
            )

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(2.dp)
                    .background(palette.accent)
            )

            Spacer(modifier = Modifier.height(24.dp))

            currentArticle.paragraphs.forEachIndexed { index, paragraph ->
                val activeRange = selectedWord
                    ?.takeIf { it.paragraphIndex == index }
                    ?.let { it.extraction.highlightStart until it.extraction.highlightEnd }

                InteractiveFrenchText(
                    paragraphIndex = index,
                    text = paragraph,
                    highlightedRange = activeRange,
                    onWordSelected = viewModel::onWordLongPressed,
                    onOutsideTap = handleBodyTap
                )

                // 每段之间保留一整行空行（与正文 30sp 行高一致）
                if (index < currentArticle.paragraphs.lastIndex) {
                    Spacer(modifier = Modifier.height(30.dp))
                }
            }

            if (isLoadingFullText) {
                Spacer(modifier = Modifier.height(20.dp))
                if (isEInk) {
                    Text(
                        text = "[ 正在提取原网页正文… ]",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 12.sp,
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
                            text = "正在提取原网页正文…",
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 12.sp,
                            color = palette.inkSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(36.dp))

            ArticleFeedbackSection(
                feedback = feedback,
                onDifficultySelected = viewModel::onDifficultySelected,
                onInterestToggled = viewModel::onInterestToggled,
                isFavorite = isFavorite,
                onToggleFavorite = viewModel::toggleFavorite
            )

            // 为底部查词浮层/翻页栏预留滚动缓冲
            Spacer(modifier = Modifier.height(132.dp))
        }

        // 悬浮顶部栏：默认隐藏；墨水屏无动画直接显示，标准版滑入滑出
        if (isEInk) {
            if (isTopBarVisible) {
                ReaderTopBarOverlay(
                    sourceName = currentArticle.sourceName,
                    badgeLabel = currentArticle.difficulty.label,
                    isFavorite = isFavorite,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onBackClick = onBackClick,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        } else {
            AnimatedVisibility(
                visible = isTopBarVisible,
                modifier = Modifier.align(Alignment.TopCenter),
                enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
            ) {
                ReaderTopBarOverlay(
                    sourceName = currentArticle.sourceName,
                    badgeLabel = currentArticle.difficulty.label,
                    isFavorite = isFavorite,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onBackClick = onBackClick
                )
            }
        }

        // 墨水屏底部极简翻页与一键全刷栏（查词浮层打开时自动让位）
        if (isEInk && selectedWord == null) {
            EInkBottomPageBar(
                currentPage = pageInfo.first,
                totalPages = pageInfo.second,
                canGoPrev = scrollState.value > 0,
                canGoNext = scrollState.value < scrollState.maxValue,
                onPrevClick = jumpPreviousPage,
                onNextClick = jumpNextPage,
                onFullRefreshClick = {
                    coroutineScope.launch {
                        isRefreshingScreen = true
                        delay(160)
                        isRefreshingScreen = false
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        TranslationBottomSheet(
            visible = selectedWord != null,
            word = selectedWord?.extraction?.word.orEmpty(),
            sentence = selectedWord?.extraction?.sentence.orEmpty(),
            lookupState = lookupState,
            sentenceAnalysisState = sentenceAnalysisState,
            onRetryClick = viewModel::retryLookup,
            onAnalyzeSentenceClick = viewModel::analyzeCurrentSentence,
            onDismiss = viewModel::dismissLookup,
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        // 墨水屏全刷遮罩（纯黑闪刷以消除残影）
        if (isEInk && isRefreshingScreen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderTopBarOverlay(
    sourceName: String,
    badgeLabel: String,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalReaderPalette.current
    val isEInk = LocalIsEInkMode.current

    Surface(
        modifier = modifier,
        color = if (isEInk) Color.White else palette.background.copy(alpha = 0.97f),
        shadowElevation = if (isEInk) 0.dp else 2.dp
    ) {
        Column {
            TopAppBar(
                title = {
                    Text(
                        text = sourceName,
                        fontFamily = FontFamily.Serif,
                        fontSize = 16.sp,
                        color = palette.inkPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回文章列表",
                            tint = palette.inkPrimary
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = if (isFavorite) "取消收藏" else "收藏本文",
                            tint = if (isFavorite) palette.accent else palette.inkPrimary
                        )
                    }
                    DifficultyStampBadge(
                        label = badgeLabel,
                        modifier = Modifier.padding(end = 16.dp)
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (isEInk) Color.White else palette.background.copy(alpha = 0.97f),
                    navigationIconContentColor = palette.inkPrimary
                )
            )
            HorizontalDivider(thickness = palette.dividerThickness, color = palette.outline)
        }
    }
}

@Composable
private fun EInkBottomPageBar(
    currentPage: Int,
    totalPages: Int,
    canGoPrev: Boolean,
    canGoNext: Boolean,
    onPrevClick: () -> Unit,
    onNextClick: () -> Unit,
    onFullRefreshClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.White,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(thickness = 1.dp, color = Color.Black)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "‹ 上一页",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = if (canGoPrev) Color.Black else Color(0xFF999999),
                    modifier = Modifier
                        .clickable(enabled = canGoPrev, onClick = onPrevClick)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "$currentPage / $totalPages",
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color.Black
                    )
                    Surface(
                        shape = RoundedCornerShape(3.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color.Black),
                        modifier = Modifier.clickable(onClick = onFullRefreshClick)
                    ) {
                        Text(
                            text = "全刷",
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = Color.Black,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = "下一页 ›",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = if (canGoNext) Color.Black else Color(0xFF999999),
                    modifier = Modifier
                        .clickable(enabled = canGoNext, onClick = onNextClick)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun DifficultyStampBadge(
    label: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalReaderPalette.current
    val isEInk = LocalIsEInkMode.current

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(if (isEInk) 2.dp else 4.dp),
        color = palette.selectedChipBg,
        border = BorderStroke(1.dp, palette.accent)
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            letterSpacing = 1.sp,
            color = palette.selectedChipText,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
