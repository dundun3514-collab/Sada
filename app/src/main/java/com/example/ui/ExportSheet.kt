package com.example.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DubbingRecord

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportAudioBottomSheet(
    record: DubbingRecord,
    onDismiss: () -> Unit,
    onExportToPhoneMusic: () -> Unit,
    onExportSaveAsSaf: () -> Unit,
    onExportSrt: () -> Unit,
    onShareAudio: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.AudioFile,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                )
                Column {
                    Text(
                        text = "导出与分享音频",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${record.title}.wav · ${DubbingViewModel.formatDuration(record.durationMs)} · ${(record.fileSizeBytes / 1024L).coerceAtLeast(1L)} KB",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            ExportOptionTile(
                icon = Icons.Default.LibraryMusic,
                title = "一键保存到手机「音乐 / SadaDub」",
                subtitle = "免授权直接写入系统媒体库，可在文件管理或音乐播放器直接找到",
                tag = "export_option_music",
                onClick = {
                    onExportToPhoneMusic()
                    onDismiss()
                },
            )

            ExportOptionTile(
                icon = Icons.Default.FolderOpen,
                title = "自选文件夹另存为 24kHz WAV",
                subtitle = "打开系统目录选择器，自定义文件名与保存路径",
                tag = "export_option_saf",
                onClick = {
                    onDismiss()
                    onExportSaveAsSaf()
                },
            )

            ExportOptionTile(
                icon = Icons.Default.Subtitles,
                title = "导出配套 SRT 字幕文稿",
                subtitle = "将当前维吾尔语 / 汉语配音稿或时间轴导出为标准 .srt 字幕文件",
                tag = "export_option_srt",
                onClick = {
                    onDismiss()
                    onExportSrt()
                },
            )

            ExportOptionTile(
                icon = Icons.Default.Share,
                title = "分享 WAV 到剪映 / 微信等应用",
                subtitle = "通过系统分享面板直接发送到剪辑软件或聊天工具",
                tag = "export_option_share",
                onClick = {
                    onDismiss()
                    onShareAudio()
                },
            )

            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun ExportOptionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(10.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
