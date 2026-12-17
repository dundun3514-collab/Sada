package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ai.ScriptTransformMode
import com.example.audio.PlaybackState
import com.example.data.DubbingRecord
import com.example.data.ScriptLanguage
import com.example.data.SynthesisEngine
import com.example.data.VocalWeight
import com.example.data.VoiceCatalog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NotoSansScFontFamily
import com.example.ui.theme.uyghurFontFamily
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(
    uiState: DubbingUiState,
    playbackState: PlaybackState,
    onScriptChange: (String) -> Unit,
    onImportFileClick: () -> Unit,
    onClearSubtitles: () -> Unit,
    onToggleTimestampAlign: (Boolean) -> Unit,
    onLoadSample: (Boolean) -> Unit,
    onSelectLanguage: (ScriptLanguage) -> Unit,
    onTransformScript: (ScriptTransformMode) -> Unit,
    onSelectPreset: (com.example.data.StudioVoicePreset) -> Unit,
    onAuditionPreset: (com.example.data.StudioVoicePreset, Boolean) -> Unit,
    onSelectWeight: (VocalWeight) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onSelectEngine: (SynthesisEngine) -> Unit,
    onSaveEndpointConfig: (String, String) -> Unit,
    onOpenVoiceLibrary: () -> Unit,
    onOpenFontSettings: () -> Unit,
    onGenerateDubbing: () -> Unit,
    onTogglePlay: (String) -> Unit,
    onSeekPlayback: (Float) -> Unit,
    onExportWav: (DubbingRecord) -> Unit,
    onShareWav: (DubbingRecord) -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSubtitleTimeline by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Studio Hero Banner
            item {
                StudioHeroHeader(
                    selectedFontName = uiState.selectedFont.displayName,
                    engineLabel = uiState.selectedEngine.labelZh,
                    onFontBadgeClick = onOpenFontSettings,
                )
            }

            // Status / Error Banner
            if (uiState.errorMessage != null || uiState.statusMessage != null) {
                item {
                    val isError = uiState.errorMessage != null
                    val message = uiState.errorMessage ?: uiState.statusMessage.orEmpty()
                    Surface(
                        color = if (isError) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isError) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                },
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = onDismissBanner) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "关闭提示",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 2. Latest Dubbing Master Player Card (if available)
            uiState.latestDubbing?.let { latest ->
                item {
                    MasterAudioPlayerCard(
                        record = latest,
                        waveform = uiState.latestWaveform,
                        playbackState = playbackState,
                        onTogglePlay = { onTogglePlay(latest.filePath) },
                        onSeek = onSeekPlayback,
                        onExport = { onExportWav(latest) },
                        onShare = { onShareWav(latest) },
                    )
                }
            }

            // 3. Script & Subtitle Input Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                )
                                Text(
                                    text = "配音文稿与字幕",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }

                            OutlinedButton(
                                onClick = onImportFileClick,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("import_subtitle_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.UploadFile,
                                    contentDescription = "导入字幕或文本文件",
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("导入 SRT / TXT")
                            }
                        }

                        // Quick sample & AI script helpers
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AssistChip(
                                onClick = { onLoadSample(true) },
                                label = { Text("填入维语示例") },
                                modifier = Modifier.testTag("sample_uyghur_chip"),
                            )
                            AssistChip(
                                onClick = { onLoadSample(false) },
                                label = { Text("填入汉语示例") },
                                modifier = Modifier.testTag("sample_chinese_chip"),
                            )
                            AssistChip(
                                onClick = { onTransformScript(ScriptTransformMode.ZH_TO_UG) },
                                enabled = !uiState.isTransformingScript && uiState.scriptText.isNotBlank(),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Translate,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text("汉译维配音稿") },
                                modifier = Modifier.testTag("translate_zh_to_ug_chip"),
                            )
                            AssistChip(
                                onClick = { onTransformScript(ScriptTransformMode.NORMALIZE_UYGHUR) },
                                enabled = !uiState.isTransformingScript && uiState.scriptText.isNotBlank(),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text("维语数字口语化") },
                                modifier = Modifier.testTag("normalize_uyghur_chip"),
                            )
                        }

                        if (uiState.isTransformingScript) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }

                        // Imported subtitle metadata bar
                        AnimatedVisibility(visible = uiState.importedFormatLabel != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Subtitles,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = "${uiState.importedFileName ?: "已导入文件"} · ${uiState.importedFormatLabel}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        TextButton(onClick = onClearSubtitles) {
                                            Text("清除时间轴")
                                        }
                                    }

                                    if (uiState.subtitleCues.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "按字幕时间轴精准对齐静音间隔",
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                            Switch(
                                                checked = uiState.alignToSubtitleTimestamps,
                                                onCheckedChange = onToggleTimestampAlign,
                                                modifier = Modifier.testTag("align_timestamps_switch"),
                                            )
                                        }
                                        TextButton(
                                            onClick = { showSubtitleTimeline = !showSubtitleTimeline },
                                            contentPadding = PaddingValues(0.dp),
                                        ) {
                                            Text(
                                                if (showSubtitleTimeline) "收起时间轴预览"
                                                else "展开查看 ${uiState.subtitleCues.size} 条字幕时间轴"
                                            )
                                        }

                                        if (showSubtitleTimeline) {
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                uiState.subtitleCues.take(8).forEach { cue ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .background(
                                                                MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                                                                RoundedCornerShape(8.dp),
                                                            )
                                                            .padding(8.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    ) {
                                                        Text(
                                                            text = cue.formattedRange(),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.secondary,
                                                        )
                                                        Text(
                                                            text = cue.text,
                                                            style = TextStyle(
                                                                fontFamily = uyghurFontFamily(uiState.selectedFont),
                                                                fontSize = 14.sp,
                                                                textDirection = TextDirection.ContentOrRtl,
                                                            ),
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                    }
                                                }
                                                if (uiState.subtitleCues.size > 8) {
                                                    Text(
                                                        text = "… 还有 ${uiState.subtitleCues.size - 8} 条字幕将在生成时依次配音",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Bilingual Script Editor with premium Uyghur/Chinese typography
                        val activeTextFont = if (uiState.selectedLanguage == ScriptLanguage.CHINESE) {
                            NotoSansScFontFamily
                        } else {
                            uyghurFontFamily(uiState.selectedFont)
                        }

                        OutlinedTextField(
                            value = uiState.scriptText,
                            onValueChange = onScriptChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 148.dp, max = 260.dp)
                                .testTag("script_input_field"),
                            label = { Text("输入维吾尔语 (ئۇيغۇرچە) 或汉语配音文本") },
                            placeholder = {
                                Text(
                                    text = "ياخشىمۇسىز… 或输入中文解说词、直接导入 .srt / .vtt / .txt 文件",
                                    style = TextStyle(
                                        fontFamily = uyghurFontFamily(uiState.selectedFont),
                                        textDirection = TextDirection.ContentOrRtl,
                                    ),
                                )
                            },
                            textStyle = TextStyle(
                                fontFamily = activeTextFont,
                                fontSize = 17.sp,
                                lineHeight = 28.sp,
                                textDirection = TextDirection.ContentOrRtl,
                            ),
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            ),
                        )

                        // Language mode selector
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "语种:",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            ScriptLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = uiState.selectedLanguage == lang,
                                    onClick = { onSelectLanguage(lang) },
                                    label = { Text(lang.labelZh) },
                                    leadingIcon = if (uiState.selectedLanguage == lang) {
                                        {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    } else null,
                                    modifier = Modifier.testTag("lang_chip_${lang.code}"),
                                )
                            }
                        }
                    }
                }
            }

            // 4. Voice Timbre & Vocal Weight Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "音色与音重调控",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                            TextButton(
                                onClick = onOpenVoiceLibrary,
                                modifier = Modifier.testTag("browse_open_source_voices_button"),
                            ) {
                                Text("查看开源维语声库 →")
                            }
                        }

                        // Voice Timbre Horizontal Carousel
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(VoiceCatalog.studioPresets, key = { it.id }) { preset ->
                                val isSelected = preset.id == uiState.selectedPreset.id
                                val presetLangCode = if (uiState.selectedLanguage == ScriptLanguage.CHINESE) {
                                    ScriptLanguage.CHINESE.code
                                } else {
                                    ScriptLanguage.UYGHUR.code
                                }
                                val presetAuditionKey = "preset_${preset.id}_${preset.defaultWeight.name}_${presetLangCode}_${uiState.selectedEngine.name}"
                                val isLoadingAudition = uiState.auditioningKey == presetAuditionKey
                                val isPlayingThisAudition = playbackState.isPlaying &&
                                    playbackState.activeFilePath?.endsWith("$presetAuditionKey.wav") == true

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                    },
                                    border = if (isSelected) {
                                        androidx.compose.foundation.BorderStroke(
                                            1.5.dp,
                                            MaterialTheme.colorScheme.primary,
                                        )
                                    } else null,
                                    modifier = Modifier
                                        .width(214.dp)
                                        .clickable { onSelectPreset(preset) }
                                        .testTag("voice_preset_${preset.id}"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = preset.displayName,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            IconButton(
                                                onClick = { onAuditionPreset(preset, false) },
                                                enabled = uiState.auditioningKey == null,
                                                modifier = Modifier.testTag("audition_preset_${preset.id}"),
                                            ) {
                                                if (isLoadingAudition) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(18.dp),
                                                        strokeWidth = 2.dp,
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = if (isPlayingThisAudition) {
                                                            Icons.Default.Pause
                                                        } else {
                                                            Icons.AutoMirrored.Filled.VolumeUp
                                                        },
                                                        contentDescription = "试听 ${preset.displayName}",
                                                        tint = MaterialTheme.colorScheme.secondary,
                                                        modifier = Modifier.size(20.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = preset.uyghurTitle,
                                            style = TextStyle(
                                                fontFamily = uyghurFontFamily(uiState.selectedFont),
                                                fontSize = 13.sp,
                                                textDirection = TextDirection.Rtl,
                                            ),
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
                                        Text(
                                            text = "${preset.genderLabel} · ${preset.pitchRangeHz}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = preset.timbreTag,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Vocal Weight (音重) Selector
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "音重（声线厚重度）",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Text(
                                    text = "${uiState.selectedVocalWeight.labelZh} · ${uiState.selectedVocalWeight.labelUg}",
                                    style = TextStyle(
                                        fontFamily = uyghurFontFamily(uiState.selectedFont),
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.secondary,
                                    ),
                                )
                            }

                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                VocalWeight.entries.forEachIndexed { index, weight ->
                                    SegmentedButton(
                                        selected = uiState.selectedVocalWeight == weight,
                                        onClick = { onSelectWeight(weight) },
                                        shape = SegmentedButtonDefaults.itemShape(
                                            index = index,
                                            count = VocalWeight.entries.size,
                                        ),
                                        modifier = Modifier.testTag("vocal_weight_${weight.name.lowercase()}"),
                                    ) {
                                        Text(
                                            text = weight.labelZh,
                                            maxLines = 1,
                                            fontSize = 12.sp,
                                        )
                                    }
                                }
                            }

                            Text(
                                text = uiState.selectedVocalWeight.description,
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        // Speed & Pitch Sliders
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("语速倍率", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = String.format(Locale.US, "%.2fx", uiState.speechSpeed),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            Slider(
                                value = uiState.speechSpeed,
                                onValueChange = onSpeedChange,
                                valueRange = 0.75f..1.35f,
                                modifier = Modifier.testTag("speech_speed_slider"),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("基频音调微调", style = MaterialTheme.typography.labelLarge)
                                val semitonePercent = ((uiState.pitchFactor - 1f) * 100f).roundToInt()
                                Text(
                                    text = if (semitonePercent >= 0) "+$semitonePercent%" else "$semitonePercent%",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            Slider(
                                value = uiState.pitchFactor,
                                onValueChange = onPitchChange,
                                valueRange = 0.85f..1.15f,
                                modifier = Modifier.testTag("pitch_factor_slider"),
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Synthesis Engine Choice
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text("合成引擎", style = MaterialTheme.typography.labelLarge)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SynthesisEngine.entries.forEach { engine ->
                                    FilterChip(
                                        selected = uiState.selectedEngine == engine,
                                        onClick = { onSelectEngine(engine) },
                                        label = { Text(engine.labelZh) },
                                        modifier = Modifier.testTag("engine_chip_${engine.name.lowercase()}"),
                                    )
                                }
                            }
                            Text(
                                text = "${uiState.selectedEngine.badge} — ${uiState.selectedEngine.description}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            AnimatedVisibility(visible = uiState.selectedEngine == SynthesisEngine.OPEN_SOURCE_ENDPOINT) {
                                var urlDraft by remember(uiState.customEndpointUrl) {
                                    mutableStateOf(uiState.customEndpointUrl)
                                }
                                var tokenDraft by remember(uiState.customEndpointToken) {
                                    mutableStateOf(uiState.customEndpointToken)
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = "开源推理端点设置",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            VoiceCatalog.openSourceModels.take(4).forEach { model ->
                                                AssistChip(
                                                    onClick = { urlDraft = model.inferenceHintUrl },
                                                    label = { Text(model.name.substringBefore(" (")) },
                                                )
                                            }
                                        }
                                        OutlinedTextField(
                                            value = urlDraft,
                                            onValueChange = { urlDraft = it },
                                            label = { Text("推理 API URL") },
                                            placeholder = { Text("https://router.huggingface.co/hf-inference/models/facebook/mms-tts-uig-script_arabic") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("studio_endpoint_url_input"),
                                        )
                                        OutlinedTextField(
                                            value = tokenDraft,
                                            onValueChange = { tokenDraft = it },
                                            label = { Text("Bearer Token（可选）") },
                                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("studio_endpoint_token_input"),
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            TextButton(
                                                onClick = { onSelectEngine(SynthesisEngine.GEMINI_NEURAL) },
                                                modifier = Modifier.testTag("switch_back_gemini_button"),
                                            ) {
                                                Text("切回 AI 神经配音")
                                            }
                                            Spacer(Modifier.weight(1f))
                                            Button(
                                                onClick = { onSaveEndpointConfig(urlDraft, tokenDraft) },
                                                modifier = Modifier.testTag("studio_save_endpoint_button"),
                                            ) {
                                                Text("保存接口")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Audition & Primary Generate Dubbing Action
            item {
                val activeLangCode = if (uiState.selectedLanguage == ScriptLanguage.CHINESE) {
                    ScriptLanguage.CHINESE.code
                } else {
                    ScriptLanguage.UYGHUR.code
                }
                val currentAuditionKey = "preset_${uiState.selectedPreset.id}_${uiState.selectedVocalWeight.name}_${activeLangCode}_${uiState.selectedEngine.name}"
                val isCurrentAuditionLoading = uiState.auditioningKey == currentAuditionKey
                val isCurrentAuditionPlaying = playbackState.isPlaying &&
                    playbackState.activeFilePath?.endsWith("$currentAuditionKey.wav") == true

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { onAuditionPreset(uiState.selectedPreset, true) },
                        enabled = !uiState.isGenerating && uiState.auditioningKey == null,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .height(56.dp)
                            .testTag("audition_current_button"),
                    ) {
                        if (isCurrentAuditionLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = if (isCurrentAuditionPlaying) {
                                    Icons.Default.Pause
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                },
                                contentDescription = "试听当前音色",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isCurrentAuditionPlaying) "暂停试听" else "试听音色",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }

                    Button(
                        onClick = onGenerateDubbing,
                        enabled = !uiState.isGenerating,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .testTag("generate_dubbing_button"),
                    ) {
                        if (uiState.isGenerating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp,
                                color = MaterialTheme.colorScheme.onSecondary,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = uiState.generationProgressText.ifBlank { "正在合成音频…" },
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = null,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (uiState.subtitleCues.isNotEmpty()) {
                                    "生成配音 (${uiState.subtitleCues.size} 条)"
                                } else {
                                    "生成配音音频"
                                },
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun StudioHeroHeader(
    selectedFontName: String,
    engineLabel: String,
    onFontBadgeClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(RoundedCornerShape(24.dp)),
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_studio_banner_1797502597115),
            contentDescription = "丝路声境配音工作室横幅",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xE60B1726),
                            Color(0xB30D2B45),
                            Color(0x660D2B45),
                        )
                    )
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = Color(0x33E9B44C),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .border(1.dp, Color(0x66E9B44C), RoundedCornerShape(999.dp)),
                ) {
                    Text(
                        text = engineLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFF7E8C3),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                Surface(
                    color = Color(0x40FFFFFF),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .clickable { onFontBadgeClick() }
                        .testTag("hero_font_badge"),
                ) {
                    Text(
                        text = "字库: $selectedFontName",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "ئۇيغۇرچە ئاۋاز · 丝路维汉配音",
                    style = TextStyle(
                        fontFamily = NotoSansScFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp,
                        color = Color.White,
                    ),
                )
                Text(
                    text = "维吾尔语 · 汉语双语神经配音与开源声库工作台",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFE5DFD5),
                )
            }
        }
    }
}

@Composable
fun MasterAudioPlayerCard(
    record: DubbingRecord,
    waveform: List<Float>,
    playbackState: PlaybackState,
    onTogglePlay: () -> Unit,
    onSeek: (Float) -> Unit,
    onExport: () -> Unit,
    onShare: () -> Unit,
) {
    val isThisActive = playbackState.activeFilePath == record.filePath
    val isPlaying = isThisActive && playbackState.isPlaying
    val totalMs = if (isThisActive && playbackState.durationMs > 0L) playbackState.durationMs else record.durationMs
    val currentMs = if (isThisActive) playbackState.positionMs else 0L
    val progressFraction = if (totalMs > 0L) (currentMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) else 0f

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("master_audio_player_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    onClick = onTogglePlay,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("master_play_pause_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "暂停播放" else "播放配音",
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${record.voiceName} · ${record.vocalWeightLabel}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Text(
                    text = "${DubbingViewModel.formatDuration(currentMs)} / ${DubbingViewModel.formatDuration(totalMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            // Interactive Waveform Scrubber
            val bars = if (waveform.isNotEmpty()) waveform else List(48) { 0.25f }
            val activeColor = MaterialTheme.colorScheme.secondary
            val inactiveColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.25f)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .pointerInput(totalMs) {
                        detectTapGestures { offset ->
                            if (size.width > 0) {
                                onSeek((offset.x / size.width).coerceIn(0f, 1f))
                            }
                        }
                    }
                    .testTag("master_waveform_canvas"),
            ) {
                val count = bars.size
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.62f).coerceAtLeast(3f)
                val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

                for (i in 0 until count) {
                    val amp = bars[i].coerceIn(0.1f, 1f)
                    val barH = size.height * amp
                    val top = (size.height - barH) / 2f
                    val left = i * slotWidth + (slotWidth - barWidth) / 2f
                    val barFraction = (i + 0.5f) / count
                    drawRoundRect(
                        color = if (barFraction <= progressFraction) activeColor else inactiveColor,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barH),
                        cornerRadius = corner,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onExport,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_wav_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = "导出 WAV 文件",
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("导出 WAV")
                }

                Button(
                    onClick = onShare,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("share_wav_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "分享音频",
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("分享音频")
                }
            }
        }
    }
}
