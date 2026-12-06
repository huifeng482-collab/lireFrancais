package com.lecrit.frenchreader.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.lecrit.frenchreader.model.Article
import com.lecrit.frenchreader.model.FavoriteArticleItem
import com.lecrit.frenchreader.model.ReadingHistoryItem
import com.lecrit.frenchreader.ui.theme.LocalIsEInkMode
import com.lecrit.frenchreader.ui.theme.LocalReaderPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LibraryDialog(
    history: List<ReadingHistoryItem>,
    favorites: List<FavoriteArticleItem>,
    favoriteIds: Set<String>,
    onOpenArticle: (String) -> Unit,
    onToggleFavorite: (Article) -> Unit,
    onRemoveHistoryItem: (String) -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalReaderPalette.current
    val isEInk = LocalIsEInkMode.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = 历史记录, 1 = 收藏

    val timeFormatter = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    val dateFormatter = remember { SimpleDateFormat("MM-dd", Locale.getDefault()) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(if (isEInk) 4.dp else 14.dp),
            color = palette.background,
            border = BorderStroke(palette.surfaceBorderWidth, palette.outline),
            shadowElevation = if (isEInk) 0.dp else 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "历史与收藏",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        color = palette.inkPrimary
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "关闭",
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArchiveTabButton(
                        label = "历史记录 (${history.size})",
                        selected = selectedTab == 0,
                        isEInk = isEInk,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.weight(1f)
                    )
                    ArchiveTabButton(
                        label = "我的收藏 (${favorites.size})",
                        selected = selectedTab == 1,
                        isEInk = isEInk,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(thickness = palette.dividerThickness, color = palette.outline)
                Spacer(modifier = Modifier.height(8.dp))

                if (selectedTab == 0) {
                    if (history.isEmpty()) {
                        EmptyArchiveState("暂无阅读历史，打开任意法语文章后会自动记录")
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                        ) {
                            items(history, key = { it.article.id }) { item ->
                                val progressPercent = (item.scrollProgress * 100f).toInt().coerceIn(0, 100)
                                val progressLabel = if (progressPercent > 0) "已读 $progressPercent%" else "已打开"
                                val timeLabel = if (item.lastOpenedAt > 0L) {
                                    timeFormatter.format(Date(item.lastOpenedAt))
                                } else {
                                    ""
                                }
                                val metaLine = listOfNotNull(
                                    "${item.article.sourceName} · ${item.article.difficulty.label}",
                                    timeLabel.takeIf { it.isNotBlank() },
                                    progressLabel
                                ).joinToString(" · ")
                                val isFav = item.article.id in favoriteIds

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenArticle(item.article.id) }
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = metaLine,
                                            fontFamily = FontFamily.SansSerif,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 11.sp,
                                            color = palette.accent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = item.article.title,
                                            fontFamily = FontFamily.Serif,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            lineHeight = 20.sp,
                                            color = palette.inkPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    IconButton(
                                        onClick = { onToggleFavorite(item.article) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                            contentDescription = if (isFav) "取消收藏" else "加入收藏",
                                            tint = if (isFav) palette.accent else palette.inkSecondary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onRemoveHistoryItem(item.article.id) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "删除此条历史",
                                            tint = palette.inkSecondary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                                HorizontalDivider(thickness = palette.dividerThickness, color = palette.outline)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = onClearHistory,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(if (isEInk) 4.dp else 8.dp),
                            border = BorderStroke(1.dp, palette.outline),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            Text(
                                text = "清空历史记录",
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 12.sp,
                                color = palette.inkSecondary
                            )
                        }
                    }
                } else {
                    if (favorites.isEmpty()) {
                        EmptyArchiveState("暂无收藏文章，阅读时点击顶栏或文末爱心即可收藏")
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 380.dp)
                        ) {
                            items(favorites, key = { it.article.id }) { item ->
                                val savedDate = if (item.savedAt > 0L) {
                                    "收藏于 ${dateFormatter.format(Date(item.savedAt))}"
                                } else {
                                    ""
                                }
                                val metaLine = listOfNotNull(
                                    "${item.article.sourceName} · ${item.article.difficulty.label}",
                                    savedDate.takeIf { it.isNotBlank() }
                                ).joinToString(" · ")

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenArticle(item.article.id) }
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = metaLine,
                                            fontFamily = FontFamily.SansSerif,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 11.sp,
                                            color = palette.accent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = item.article.title,
                                            fontFamily = FontFamily.Serif,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            lineHeight = 20.sp,
                                            color = palette.inkPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    IconButton(
                                        onClick = { onToggleFavorite(item.article) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Favorite,
                                            contentDescription = "取消收藏",
                                            tint = palette.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                HorizontalDivider(thickness = palette.dividerThickness, color = palette.outline)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchiveTabButton(
    label: String,
    selected: Boolean,
    isEInk: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalReaderPalette.current
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(if (isEInk) 3.dp else 6.dp),
        color = if (selected) palette.selectedChipBg else palette.surfaceSecondary,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) palette.accent else palette.outline
        )
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.SansSerif,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = 13.sp,
            color = if (selected) palette.selectedChipText else palette.inkSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun EmptyArchiveState(text: String) {
    val palette = LocalReaderPalette.current
    Text(
        text = text,
        fontFamily = FontFamily.SansSerif,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = palette.inkSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp)
    )
}
