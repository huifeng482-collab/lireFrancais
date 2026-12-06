package com.lecrit.frenchreader.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lecrit.frenchreader.model.Article
import com.lecrit.frenchreader.model.InterestFeedback
import com.lecrit.frenchreader.ui.theme.ArticleListTitleStyle
import com.lecrit.frenchreader.ui.theme.ArticlePreviewStyle
import com.lecrit.frenchreader.ui.theme.LocalIsEInkMode
import com.lecrit.frenchreader.ui.theme.LocalReaderPalette
import com.lecrit.frenchreader.util.EInkPagination
import com.lecrit.frenchreader.util.PageTurnDirection
import com.lecrit.frenchreader.util.PageTurnKeyDispatcher

private const val EINK_HOME_PAGE_SIZE = 5

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onArticleClick: (String) -> Unit,
    pageTurnDispatcher: PageTurnKeyDispatcher? = null
) {
    val articles by viewModel.articles.collectAsStateWithLifecycle()
    val feeds by viewModel.feeds.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val readArticleIds by viewModel.readArticleIds.collectAsStateWithLifecycle()
    val feedbacks by viewModel.feedbacks.collectAsStateWithLifecycle()
    val readingProfile by viewModel.readingProfile.collectAsStateWithLifecycle()
    val deepSeekConfig by viewModel.deepSeekConfig.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()

    val isEInk = LocalIsEInkMode.current
    val palette = LocalReaderPalette.current

    var showRssDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showLibraryDialog by remember { mutableStateOf(false) }
    var currentPage by remember { mutableIntStateOf(0) }

    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())

    val totalPages = remember(articles.size, isEInk) {
        if (isEInk) EInkPagination.totalListPages(articles.size, EINK_HOME_PAGE_SIZE) else 1
    }

    LaunchedEffect(articles.size) {
        if (currentPage >= totalPages) {
            currentPage = 0
        }
    }

    if (isEInk && pageTurnDispatcher != null) {
        LaunchedEffect(pageTurnDispatcher, totalPages, showRssDialog, showSettingsDialog, showLibraryDialog) {
            pageTurnDispatcher.events.collect { direction ->
                if (!showRssDialog && !showSettingsDialog && !showLibraryDialog) {
                    currentPage = when (direction) {
                        PageTurnDirection.PREVIOUS -> (currentPage - 1).coerceAtLeast(0)
                        PageTurnDirection.NEXT -> (currentPage + 1).coerceAtMost(totalPages - 1)
                    }
                }
            }
        }
    }

    val displayedArticles = remember(articles, isEInk, currentPage) {
        if (isEInk) EInkPagination.slicePage(articles, currentPage, EINK_HOME_PAGE_SIZE) else articles
    }

    val showHeaderInEInk = !isEInk || currentPage == 0

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = palette.background,
        topBar = {
            if (showHeaderInEInk) {
                Column {
                    CenterAlignedTopAppBar(
                        navigationIcon = {
                            IconButton(onClick = { showLibraryDialog = true }) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "历史记录与收藏",
                                    tint = palette.accent
                                )
                            }
                        },
                        title = {
                            Text(
                                text = if (isEInk) "L'Écrit · E-Ink" else "L'Écrit",
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                color = palette.inkPrimary
                            )
                        },
                        actions = {
                            IconButton(onClick = viewModel::refreshFeeds) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "刷新 RSS 订阅",
                                    tint = palette.inkPrimary
                                )
                            }
                            IconButton(onClick = { showRssDialog = true }) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "管理 RSS 订阅源",
                                    tint = palette.accent
                                )
                            }
                            IconButton(onClick = { showSettingsDialog = true }) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "阅读与接口设置",
                                    tint = palette.inkPrimary
                                )
                            }
                        },
                        scrollBehavior = scrollBehavior,
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = palette.background,
                            scrolledContainerColor = palette.background,
                            titleContentColor = palette.inkPrimary
                        )
                    )
                    if (scrollBehavior.state.collapsedFraction < 0.98f) {
                        HorizontalDivider(thickness = palette.dividerThickness, color = palette.outline)
                    }
                    if (isRefreshing) {
                        if (isEInk) {
                            Text(
                                text = "[ 正在同步法语 RSS 订阅… ]",
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 12.sp,
                                color = palette.inkPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.White)
                                    .padding(horizontal = 24.dp, vertical = 6.dp)
                            )
                            HorizontalDivider(thickness = 1.dp, color = palette.outline)
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp),
                                color = palette.accent,
                                trackColor = palette.outline
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (isEInk && articles.isNotEmpty()) {
                Surface(color = Color.White, shadowElevation = 0.dp) {
                    Column(modifier = Modifier.navigationBarsPadding()) {
                        HorizontalDivider(thickness = 1.dp, color = Color.Black)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val canPrev = currentPage > 0
                            val canNext = currentPage < totalPages - 1
                            Text(
                                text = "‹ 上一页",
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = if (canPrev) Color.Black else Color(0xFF999999),
                                modifier = Modifier.clickable(enabled = canPrev) {
                                    currentPage = (currentPage - 1).coerceAtLeast(0)
                                }
                            )
                            Text(
                                text = "第 ${currentPage + 1} / $totalPages 页",
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.Black
                            )
                            Text(
                                text = "下一页 ›",
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = if (canNext) Color.Black else Color(0xFF999999),
                                modifier = Modifier.clickable(enabled = canNext) {
                                    currentPage = (currentPage + 1).coerceAtMost(totalPages - 1)
                                }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(if (!showHeaderInEInk) Modifier.statusBarsPadding() else Modifier),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            if (statusMessage != null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.surfaceSecondary)
                            .padding(horizontal = 24.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = statusMessage.orEmpty(),
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 12.sp,
                            color = palette.inkSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "重试",
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = palette.accent,
                            modifier = Modifier.clickable {
                                viewModel.clearStatusMessage()
                                viewModel.refreshFeeds()
                            }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = viewModel::clearStatusMessage,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "关闭通知",
                                tint = palette.inkSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    HorizontalDivider(thickness = palette.dividerThickness, color = palette.outline)
                }
            }

            if (displayedArticles.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isRefreshing) "正在拉取法语 RSS 订阅…" else "暂无文章，可点击右上角刷新或添加 RSS 源",
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 14.sp,
                            color = palette.inkSecondary
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = displayedArticles,
                    key = { _, article -> article.id }
                ) { index, article ->
                    EditorialArticleRow(
                        article = article,
                        isRead = article.id in readArticleIds,
                        isFavorite = article.id in favoriteIds,
                        interest = feedbacks[article.id]?.interest,
                        onClick = { onArticleClick(article.id) }
                    )
                    if (index < displayedArticles.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 24.dp),
                            thickness = palette.dividerThickness,
                            color = palette.outline
                        )
                    }
                }
            }
        }
    }

    if (showRssDialog) {
        RssManageDialog(
            feeds = feeds,
            onAddFeed = viewModel::addFeed,
            onToggleFeed = viewModel::toggleFeed,
            onRemoveFeed = viewModel::removeFeed,
            onDismiss = { showRssDialog = false }
        )
    }

    if (showSettingsDialog) {
        SettingsDialog(
            initialConfig = deepSeekConfig,
            profile = readingProfile,
            onSaveConfig = viewModel::saveDeepSeekConfig,
            onTestConnection = viewModel::testDeepSeekConnection,
            onResetPreferences = viewModel::resetReadingPreferences,
            onDismiss = { showSettingsDialog = false }
        )
    }

    if (showLibraryDialog) {
        LibraryDialog(
            history = history,
            favorites = favorites,
            favoriteIds = favoriteIds,
            onOpenArticle = { articleId ->
                showLibraryDialog = false
                onArticleClick(articleId)
            },
            onToggleFavorite = viewModel::toggleFavorite,
            onRemoveHistoryItem = viewModel::removeHistoryItem,
            onClearHistory = viewModel::clearHistory,
            onDismiss = { showLibraryDialog = false }
        )
    }
}

@Composable
private fun EditorialArticleRow(
    article: Article,
    isRead: Boolean,
    isFavorite: Boolean,
    interest: InterestFeedback?,
    onClick: () -> Unit
) {
    val palette = LocalReaderPalette.current
    val isEInk = LocalIsEInkMode.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val baseTag = if (article.isFromRss) {
                "${article.sourceName.uppercase()} · ${article.category}"
            } else {
                article.category
            }
            val tagText = if (interest == InterestFeedback.INTERESTED) "★ $baseTag" else baseTag
            Text(
                text = tagText,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                letterSpacing = 1.1.sp,
                color = palette.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val timeText = buildString {
                    article.publishedAt?.let {
                        append(it)
                        append(" · ")
                    }
                    append("${article.readingMinutes} min")
                    if (isFavorite) {
                        append(if (isEInk) " · [已藏]" else " · ♥")
                    }
                    if (isRead) {
                        append(if (isEInk) " · [已读]" else " · 已读")
                    }
                }
                Text(
                    text = timeText,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    color = palette.inkSecondary
                )

                Surface(
                    shape = RoundedCornerShape(if (isEInk) 2.dp else 4.dp),
                    color = palette.selectedChipBg,
                    border = BorderStroke(1.dp, palette.accent)
                ) {
                    Text(
                        text = article.difficulty.label,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = palette.selectedChipText,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = article.title,
            style = ArticleListTitleStyle.copy(
                color = if (isRead && !isEInk) palette.inkSecondary else palette.inkPrimary
            )
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = article.preview,
            style = ArticlePreviewStyle.copy(color = palette.inkSecondary),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
