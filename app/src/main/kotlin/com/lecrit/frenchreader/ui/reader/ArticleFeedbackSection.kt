package com.lecrit.frenchreader.ui.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lecrit.frenchreader.model.ArticleFeedback
import com.lecrit.frenchreader.model.DifficultyFeedback
import com.lecrit.frenchreader.model.InterestFeedback
import com.lecrit.frenchreader.ui.theme.LocalIsEInkMode
import com.lecrit.frenchreader.ui.theme.LocalReaderPalette

@Composable
fun ArticleFeedbackSection(
    feedback: ArticleFeedback,
    onDifficultySelected: (DifficultyFeedback) -> Unit,
    onInterestToggled: (InterestFeedback) -> Unit,
    isFavorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalReaderPalette.current

    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = palette.dividerThickness, color = palette.outline)

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = "阅读回执 · VOTRE AVIS",
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 1.3.sp,
            color = palette.inkSecondary
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "篇幅与难度感",
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            color = palette.inkSecondary
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DifficultyFeedback.entries.forEach { item ->
                EditorialReceiptButton(
                    label = item.label,
                    selected = feedback.difficulty == item,
                    onClick = { onDifficultySelected(item) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "题材兴趣度",
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            color = palette.inkSecondary
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            InterestFeedback.entries.forEach { item ->
                EditorialReceiptButton(
                    label = item.label,
                    selected = feedback.interest == item,
                    onClick = { onInterestToggled(item) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (onToggleFavorite != null) {
            Spacer(modifier = Modifier.height(12.dp))
            EditorialReceiptButton(
                label = if (isFavorite) "♥ 已收藏本文" else "♡ 收藏本文",
                selected = isFavorite,
                onClick = onToggleFavorite,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun EditorialReceiptButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalReaderPalette.current
    val isEInk = LocalIsEInkMode.current

    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(38.dp),
        shape = RoundedCornerShape(if (isEInk) 4.dp else 6.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) palette.accent else palette.outline
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (selected) palette.selectedChipBg else palette.background,
            contentColor = if (selected) palette.selectedChipText else palette.inkSecondary
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.SansSerif,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = 13.sp,
            maxLines = 1
        )
    }
}
