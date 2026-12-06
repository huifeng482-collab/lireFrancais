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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.lecrit.frenchreader.data.DeepSeekConfig
import com.lecrit.frenchreader.model.ReadingProfileSummary
import com.lecrit.frenchreader.ui.theme.LocalIsEInkMode
import com.lecrit.frenchreader.ui.theme.LocalReaderPalette

@Composable
fun SettingsDialog(
    initialConfig: DeepSeekConfig,
    profile: ReadingProfileSummary,
    onSaveConfig: (apiKey: String, baseUrl: String, model: String) -> Unit,
    onTestConnection: (apiKey: String, baseUrl: String, model: String, onResult: (Result<String>) -> Unit) -> Unit,
    onResetPreferences: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalReaderPalette.current
    val isEInk = LocalIsEInkMode.current

    var apiKey by remember(initialConfig) { mutableStateOf(initialConfig.apiKey) }
    var baseUrl by remember(initialConfig) { mutableStateOf(initialConfig.baseUrl) }
    var model by remember(initialConfig) { mutableStateOf(initialConfig.model) }
    var showApiKey by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var isErrorStatus by remember { mutableStateOf(false) }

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
                    .heightIn(max = 580.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "阅读与接口设置",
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
                HorizontalDivider(thickness = palette.dividerThickness, color = palette.outline)
                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "DeepSeek 译原句与语法拆解",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = palette.accent
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "平时查单词完全走离线词典；仅点击「译原句」时按需请求接口，亦兼容任意 OpenAI 格式地址。",
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = palette.inkSecondary
                )

                Spacer(modifier = Modifier.height(10.dp))

                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.outline,
                    focusedLabelColor = palette.accent,
                    cursorColor = palette.accent
                )

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = {
                        apiKey = it
                        statusText = null
                    },
                    label = { Text("API Key（sk-...）", fontSize = 12.sp) },
                    singleLine = true,
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        Text(
                            text = if (showApiKey) "隐藏" else "显示",
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.accent,
                            modifier = Modifier
                                .clickable { showApiKey = !showApiKey }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    },
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = {
                        baseUrl = it
                        statusText = null
                    },
                    label = { Text("Base URL", fontSize = 12.sp) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = model,
                    onValueChange = {
                        model = it
                        statusText = null
                    },
                    label = { Text("模型名称（如 deepseek-chat）", fontSize = 12.sp) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                if (statusText != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = statusText.orEmpty(),
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = if (isErrorStatus) palette.accent else palette.inkPrimary
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        enabled = !isTesting,
                        onClick = {
                            isTesting = true
                            statusText = "正在测试接口连接…"
                            isErrorStatus = false
                            onTestConnection(apiKey, baseUrl, model) { result ->
                                isTesting = false
                                result.onSuccess { msg ->
                                    statusText = msg
                                    isErrorStatus = false
                                }.onFailure { err ->
                                    statusText = err.message ?: "连接失败"
                                    isErrorStatus = true
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(if (isEInk) 4.dp else 8.dp),
                        border = BorderStroke(1.dp, palette.accent),
                        contentPadding = PaddingValues(vertical = 10.dp)
                    ) {
                        Text(
                            text = if (isTesting) "测试中…" else "测试连接",
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = palette.accent
                        )
                    }

                    Button(
                        onClick = {
                            onSaveConfig(apiKey, baseUrl, model)
                            statusText = "已保存 DeepSeek 配置"
                            isErrorStatus = false
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(if (isEInk) 4.dp else 8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(vertical = 10.dp)
                    ) {
                        Text(
                            text = "保存配置",
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(thickness = palette.dividerThickness, color = palette.outline)
                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "阅读画像与推荐权重",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = palette.accent
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "已读 ${profile.readCount} 篇 · 估算舒适难度 ${profile.comfortLevel.label} · 感兴趣 ${profile.likedCount} 篇",
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 12.sp,
                    color = palette.inkPrimary
                )

                val prefParts = buildList {
                    if (profile.topSources.isNotEmpty()) {
                        add("偏好媒体：${profile.topSources.joinToString(" / ")}")
                    }
                    if (profile.topCategories.isNotEmpty()) {
                        add("偏好主题：${profile.topCategories.joinToString(" / ")}")
                    }
                }
                if (prefParts.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = prefParts.joinToString("\n"),
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = palette.inkSecondary
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = {
                        onResetPreferences()
                        statusText = "已清空阅读记录与推荐权重，首页文章已恢复默认排序"
                        isErrorStatus = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(if (isEInk) 4.dp else 8.dp),
                    border = BorderStroke(1.dp, palette.outline),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    Text(
                        text = "重置推荐偏好与已读记录",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 12.sp,
                        color = palette.inkSecondary
                    )
                }
            }
        }
    }
}
