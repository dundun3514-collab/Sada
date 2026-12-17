package com.example.ui

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.PlaybackState
import com.example.data.OpenSourceVoiceModel
import com.example.data.SynthesisEngine
import com.example.data.UyghurFontChoice
import com.example.data.VocalWeight
import com.example.data.VoiceCatalog
import com.example.ui.theme.uyghurFontFamily

@Composable
fun VoiceLibraryScreen(
    selectedFont: UyghurFontChoice,
    selectedEngine: SynthesisEngine,
    activeOpenSourceModelId: String?,
    auditioningKey: String?,
    playbackState: PlaybackState,
    statusMessage: String?,
    errorMessage: String?,
    customEndpointUrl: String,
    customEndpointToken: String,
    onAuditionModel: (OpenSourceVoiceModel) -> Unit,
    onApplyModelToStudio: (OpenSourceVoiceModel, Boolean) -> Unit,
    onSaveEndpointConfig: (String, String) -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var weightFilter by remember { mutableStateOf<VocalWeight?>(null) }
    var endpointDraft by remember(customEndpointUrl) { mutableStateOf(customEndpointUrl) }
    var tokenDraft by remember(customEndpointToken) { mutableStateOf(customEndpointToken) }
    var showEndpointPanel by remember { mutableStateOf(false) }

    val filteredModels = remember(weightFilter) {
        if (weightFilter == null) VoiceCatalog.openSourceModels
        else VoiceCatalog.openSourceModels.filter { it.recommendedWeight == weightFilter }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "开源维吾尔语音色与声学参数库",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = "汇总 Hugging Face 与 GitHub 免费开源的维吾尔语 TTS 模型、音色特征、音重（Vocal Weight）与基频范围，支持直接试听或一键套用到配音工作台。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (errorMessage != null || statusMessage != null) {
                item {
                    val isError = errorMessage != null
                    val message = errorMessage ?: statusMessage.orEmpty()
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

            // Filter by Vocal Weight + Custom Endpoint toggle
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = weightFilter == null,
                            onClick = { weightFilter = null },
                            label = { Text("全部音重") },
                            modifier = Modifier.testTag("filter_weight_all"),
                        )
                        VocalWeight.entries.take(3).forEach { w ->
                            FilterChip(
                                selected = weightFilter == w,
                                onClick = { weightFilter = if (weightFilter == w) null else w },
                                label = { Text(w.labelZh) },
                                modifier = Modifier.testTag("filter_weight_${w.name.lowercase()}"),
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { showEndpointPanel = !showEndpointPanel },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("toggle_endpoint_config_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.SettingsEthernet,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (showEndpointPanel) "收起开源模型 HTTP 推理接口设置"
                            else "配置自定义开源推理接口 (Hugging Face / Sherpa-ONNX / Gradio)"
                        )
                    }
                }
            }

            if (showEndpointPanel) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "直连开源 TTS 推理端点",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "若你在本地或云端部署了 facebook/mms-tts-uig-script_arabic、anke01/qwen3-tts-uyghur 或 sherpa-onnx HTTP 服务，可填入端点地址并在配音台选择「开源推理接口」直接合成。",
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = 12.5.sp,
                            )
                            OutlinedTextField(
                                value = endpointDraft,
                                onValueChange = { endpointDraft = it },
                                label = { Text("推理 API URL") },
                                placeholder = { Text("https://router.huggingface.co/hf-inference/models/facebook/mms-tts-uig-script_arabic") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("endpoint_url_input"),
                            )
                            OutlinedTextField(
                                value = tokenDraft,
                                onValueChange = { tokenDraft = it },
                                label = { Text("Bearer Token（可选，HF 私有/限流时填写）") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("endpoint_token_input"),
                            )
                            Button(
                                onClick = { onSaveEndpointConfig(endpointDraft, tokenDraft) },
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .testTag("save_endpoint_button"),
                            ) {
                                Text("保存接口配置")
                            }
                        }
                    }
                }
            }

            items(filteredModels, key = { it.id }) { model ->
                val isApplied = activeOpenSourceModelId == model.id
                val modelKey = "os_${model.id}_${model.recommendedWeight.name}_${selectedEngine.name}"
                val isAuditioning = auditioningKey == modelKey
                val isPlayingThis = playbackState.isPlaying &&
                    playbackState.activeFilePath?.endsWith("$modelKey.wav") == true

                OpenSourceVoiceCard(
                    model = model,
                    selectedFont = selectedFont,
                    isApplied = isApplied,
                    isAuditioning = isAuditioning,
                    isPlaying = isPlayingThis,
                    auditionDisabled = auditioningKey != null && !isAuditioning,
                    onAudition = { onAuditionModel(model) },
                    onApplyStudio = { onApplyModelToStudio(model, false) },
                    onUseEndpoint = { onApplyModelToStudio(model, true) },
                    onOpenSourceUrl = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(model.sourceUrl)))
                        }
                    },
                )
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun OpenSourceVoiceCard(
    model: OpenSourceVoiceModel,
    selectedFont: UyghurFontChoice,
    isApplied: Boolean,
    isAuditioning: Boolean,
    isPlaying: Boolean,
    auditionDisabled: Boolean,
    onAudition: () -> Unit,
    onApplyStudio: () -> Unit,
    onUseEndpoint: () -> Unit,
    onOpenSourceUrl: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("open_source_model_${model.id}"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = model.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = model.repoId,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(
                        text = model.license,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetadataPill(label = "架构: ${model.architecture}")
                MetadataPill(label = "基频: ${model.f0PitchRange}")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetadataPill(label = "采样率: ${model.sampleRate}")
                if (model.supportsCloning) {
                    MetadataPill(label = "支持声音克隆")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            DetailRow(title = "说话人角色", content = model.genderAndRole)
            DetailRow(title = "音色特征", content = model.timbreDetail)
            DetailRow(
                title = "音重分布",
                content = "${model.recommendedWeight.labelZh} · ${model.vocalWeightDetail}",
            )
            DetailRow(title = "语料来源", content = model.datasetSummary)

            // Pure Uyghur Sample Script Preview
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = model.sampleTextUg,
                    style = TextStyle(
                        fontFamily = uyghurFontFamily(selectedFont),
                        fontSize = 17.sp,
                        lineHeight = 28.sp,
                        textDirection = TextDirection.Rtl,
                    ),
                    modifier = Modifier.padding(12.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onAudition,
                    enabled = !auditionDisabled && !isAuditioning,
                    modifier = Modifier.testTag("audition_model_${model.id}"),
                ) {
                    if (isAuditioning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(if (isPlaying) "暂停" else "试听")
                }

                Button(
                    onClick = onApplyStudio,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("apply_voice_${model.id}"),
                ) {
                    Icon(
                        imageVector = if (isApplied) Icons.Default.CheckCircle else Icons.Default.GraphicEq,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isApplied) "已套用" else "套用音色")
                }

                OutlinedButton(
                    onClick = onUseEndpoint,
                    modifier = Modifier.testTag("use_endpoint_${model.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Hub,
                        contentDescription = "设为自定义开源端点",
                        modifier = Modifier.size(18.dp),
                    )
                }

                OutlinedButton(
                    onClick = onOpenSourceUrl,
                    modifier = Modifier.testTag("open_repo_${model.id}"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "在浏览器打开开源仓库",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MetadataPill(label: String) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun DetailRow(title: String, content: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.width(74.dp),
        )
        Text(
            text = content,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
    }
}
