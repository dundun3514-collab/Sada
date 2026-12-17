package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.PlaybackState
import com.example.data.DubbingRecord
import com.example.data.UyghurFontChoice
import com.example.ui.theme.NotoSansScFontFamily
import com.example.ui.theme.uyghurFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LibraryAndFontsScreen(
    selectedFont: UyghurFontChoice,
    savedRecords: List<DubbingRecord>,
    playbackState: PlaybackState,
    onSelectFont: (UyghurFontChoice) -> Unit,
    onTogglePlay: (String) -> Unit,
    onLoadIntoStudio: (DubbingRecord) -> Unit,
    onExportWav: (DubbingRecord) -> Unit,
    onShareWav: (DubbingRecord) -> Unit,
    onDeleteRecord: (DubbingRecord) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Typography / Font Library Switcher
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.FontDownload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                            Text(
                                text = "精品维汉双语字库",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }

                        Text(
                            text = "内置离线精排版字库：维吾尔语支持 Noto Naskh Arabic、Amiri 古典与 Scheherazade New 连写精排，汉语采用思源黑体 (Noto Sans SC)，时间轴采用 JetBrains Mono。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        UyghurFontChoice.entries.forEach { fontChoice ->
                            val isSelected = fontChoice == selectedFont
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                border = if (isSelected) {
                                    BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                } else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectFont(fontChoice) }
                                    .testTag("font_choice_${fontChoice.name.lowercase()}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column {
                                            Text(
                                                text = fontChoice.displayName,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = fontChoice.subtitle,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "当前已启用字体",
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }

                                    Text(
                                        text = fontChoice.sampleUyghur,
                                        style = TextStyle(
                                            fontFamily = uyghurFontFamily(fontChoice),
                                            fontSize = 19.sp,
                                            lineHeight = 32.sp,
                                            textDirection = TextDirection.Rtl,
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Text(
                                        text = "丝路声境配音预览 · Noto Sans SC 汉语混排效果",
                                        style = TextStyle(
                                            fontFamily = NotoSansScFontFamily,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Saved Dubbing History Section
            item {
                Text(
                    text = "已生成配音作品 (${savedRecords.size})",
                    style = MaterialTheme.typography.titleLarge,
                )
            }

            if (savedRecords.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.AudioFile,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp),
                            )
                            Text(
                                text = "暂无配音作品",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "在「配音台」输入维吾尔语或汉语，或导入 .srt / .txt 文件生成音频后，所有 WAV 成品会自动保存在这里。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(savedRecords, key = { it.id }) { record ->
                    val isPlaying = playbackState.activeFilePath == record.filePath && playbackState.isPlaying
                    DubbingRecordCard(
                        record = record,
                        selectedFont = selectedFont,
                        isPlaying = isPlaying,
                        onTogglePlay = { onTogglePlay(record.filePath) },
                        onLoadIntoStudio = { onLoadIntoStudio(record) },
                        onExportWav = { onExportWav(record) },
                        onShareWav = { onShareWav(record) },
                        onDelete = { onDeleteRecord(record) },
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun DubbingRecordCard(
    record: DubbingRecord,
    selectedFont: UyghurFontChoice,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onLoadIntoStudio: () -> Unit,
    onExportWav: () -> Unit,
    onShareWav: () -> Unit,
    onDelete: () -> Unit,
) {
    val dateLabel = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(record.createdAtMs))
    val kbSize = (record.fileSizeBytes / 1024L).coerceAtLeast(1L)

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_record_${record.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    onClick = onTogglePlay,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("record_play_${record.id}"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "暂停" else "播放",
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${record.voiceName} · ${record.vocalWeightLabel} · ${record.languageLabel}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_record_${record.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "删除配音记录",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Text(
                text = record.scriptPreview,
                style = TextStyle(
                    fontFamily = uyghurFontFamily(selectedFont),
                    fontSize = 15.sp,
                    lineHeight = 24.sp,
                    textDirection = TextDirection.ContentOrRtl,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "$dateLabel · ${DubbingViewModel.formatDuration(record.durationMs)} · ${kbSize} KB",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(
                        onClick = onLoadIntoStudio,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text("载入文稿", fontSize = 12.sp)
                    }
                    IconButton(onClick = onExportWav) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "导出 WAV",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = onShareWav) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "分享音频",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}
