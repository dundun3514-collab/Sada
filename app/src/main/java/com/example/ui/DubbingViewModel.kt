package com.example.ui

import android.app.Application
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiDubbingService
import com.example.ai.ScriptTransformMode
import com.example.audio.AndroidTtsSynthesizer
import com.example.audio.AudioProcessor
import com.example.audio.DecodedPcm
import com.example.audio.OpenSourceEndpointClient
import com.example.audio.PlaybackState
import com.example.audio.StudioAudioPlayer
import com.example.audio.TimedPcmSegment
import com.example.data.DubbingDatabase
import com.example.data.DubbingRecord
import com.example.data.OpenSourceVoiceModel
import com.example.data.ScriptLanguage
import com.example.data.StudioVoicePreset
import com.example.data.SubtitleCue
import com.example.data.SubtitleParser
import com.example.data.SynthesisEngine
import com.example.data.UyghurFontChoice
import com.example.data.VocalWeight
import com.example.data.VoiceCatalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "DubbingViewModel"
private const val PREFS_NAME = "sada_studio_prefs"
private const val KEY_FONT = "uyghur_font"
private const val KEY_ENDPOINT_URL = "custom_endpoint_url"
private const val KEY_ENDPOINT_TOKEN = "custom_endpoint_token"

data class DubbingUiState(
    val scriptText: String = "",
    val importedFileName: String? = null,
    val importedFormatLabel: String? = null,
    val subtitleCues: List<SubtitleCue> = emptyList(),
    val alignToSubtitleTimestamps: Boolean = true,
    val selectedLanguage: ScriptLanguage = ScriptLanguage.AUTO,
    val selectedPreset: StudioVoicePreset = VoiceCatalog.studioPresets.first(),
    val selectedVocalWeight: VocalWeight = VoiceCatalog.studioPresets.first().defaultWeight,
    val speechSpeed: Float = 1.0f,
    val pitchFactor: Float = 1.0f,
    val selectedEngine: SynthesisEngine = SynthesisEngine.GEMINI_NEURAL,
    val selectedFont: UyghurFontChoice = UyghurFontChoice.NOTO_NASKH_ARABIC,
    val customEndpointUrl: String = "",
    val customEndpointToken: String = "",
    val isGenerating: Boolean = false,
    val generationProgressText: String = "",
    val isTransformingScript: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val latestDubbing: DubbingRecord? = null,
    val latestWaveform: List<Float> = emptyList(),
    val savedRecords: List<DubbingRecord> = emptyList(),
    val activeOpenSourceModelId: String? = null,
    val auditioningKey: String? = null,
    val activeAuditionFilePath: String? = null,
)

class DubbingViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val dao = DubbingDatabase.getInstance(application).dubbingDao()
    private val geminiService = GeminiDubbingService()
    private val offlineTts = AndroidTtsSynthesizer(application)
    private val endpointClient = OpenSourceEndpointClient()
    private val audioPlayer = StudioAudioPlayer(viewModelScope)

    val playbackState: StateFlow<PlaybackState> = audioPlayer.playbackState

    private val _uiState = MutableStateFlow(
        DubbingUiState(
            selectedFont = runCatching {
                UyghurFontChoice.valueOf(
                    prefs.getString(KEY_FONT, UyghurFontChoice.NOTO_NASKH_ARABIC.name).orEmpty()
                )
            }.getOrDefault(UyghurFontChoice.NOTO_NASKH_ARABIC),
            customEndpointUrl = prefs.getString(KEY_ENDPOINT_URL, "").orEmpty(),
            customEndpointToken = prefs.getString(KEY_ENDPOINT_TOKEN, "").orEmpty(),
        )
    )
    val uiState: StateFlow<DubbingUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            dao.observeAll().collectLatest { records ->
                val latest = records.firstOrNull()
                val waveform = if (latest != null) {
                    withContext(Dispatchers.IO) {
                        AudioProcessor.extractWaveformFromWavFile(File(latest.filePath))
                    }
                } else {
                    emptyList()
                }
                _uiState.update { state ->
                    state.copy(
                        savedRecords = records,
                        latestDubbing = state.latestDubbing ?: latest,
                        latestWaveform = if (state.latestWaveform.isEmpty()) waveform else state.latestWaveform,
                    )
                }
            }
        }
    }

    fun updateScriptText(text: String) {
        _uiState.update {
            it.copy(
                scriptText = text,
                errorMessage = null,
            )
        }
    }

    fun clearImportedSubtitles() {
        _uiState.update {
            it.copy(
                importedFileName = null,
                importedFormatLabel = null,
                subtitleCues = emptyList(),
            )
        }
    }

    fun setAlignToSubtitleTimestamps(enabled: Boolean) {
        _uiState.update { it.copy(alignToSubtitleTimestamps = enabled) }
    }

    fun selectLanguage(language: ScriptLanguage) {
        _uiState.update { it.copy(selectedLanguage = language) }
    }

    fun selectPreset(preset: StudioVoicePreset) {
        _uiState.update {
            it.copy(
                selectedPreset = preset,
                selectedVocalWeight = preset.defaultWeight,
                activeOpenSourceModelId = preset.openSourceReferenceId,
                errorMessage = null,
            )
        }
    }

    fun applyOpenSourceModel(model: OpenSourceVoiceModel, useCustomEndpoint: Boolean = false) {
        val mappedPreset = VoiceCatalog.presetById(model.mappedStudioPresetId)
        val updatedUrl = if (useCustomEndpoint && _uiState.value.customEndpointUrl.isBlank()) {
            prefs.edit().putString(KEY_ENDPOINT_URL, model.inferenceHintUrl).apply()
            model.inferenceHintUrl
        } else {
            _uiState.value.customEndpointUrl
        }
        _uiState.update {
            it.copy(
                selectedPreset = mappedPreset,
                selectedVocalWeight = model.recommendedWeight,
                activeOpenSourceModelId = model.id,
                selectedEngine = if (useCustomEndpoint) SynthesisEngine.OPEN_SOURCE_ENDPOINT else it.selectedEngine,
                customEndpointUrl = updatedUrl,
                statusMessage = "已应用「${model.name}」的音色与音重配置",
                errorMessage = null,
            )
        }
    }

    fun selectVocalWeight(weight: VocalWeight) {
        _uiState.update { it.copy(selectedVocalWeight = weight) }
    }

    fun updateSpeechSpeed(speed: Float) {
        _uiState.update { it.copy(speechSpeed = speed) }
    }

    fun updatePitchFactor(pitch: Float) {
        _uiState.update { it.copy(pitchFactor = pitch) }
    }

    fun selectEngine(engine: SynthesisEngine) {
        _uiState.update { it.copy(selectedEngine = engine, errorMessage = null) }
    }

    fun selectFont(font: UyghurFontChoice) {
        prefs.edit().putString(KEY_FONT, font.name).apply()
        _uiState.update {
            it.copy(
                selectedFont = font,
                statusMessage = "已切换字库为 ${font.displayName}",
            )
        }
    }

    fun saveCustomEndpoint(url: String, token: String) {
        prefs.edit()
            .putString(KEY_ENDPOINT_URL, url.trim())
            .putString(KEY_ENDPOINT_TOKEN, token.trim())
            .apply()
        _uiState.update {
            it.copy(
                customEndpointUrl = url.trim(),
                customEndpointToken = token.trim(),
                statusMessage = "开源推理接口配置已保存",
            )
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    private fun isValidHttpUrl(url: String): Boolean {
        val trimmed = url.trim()
        return (trimmed.startsWith("http://") || trimmed.startsWith("https://")) && trimmed.length > 10
    }

    fun loadSampleScript(isUyghur: Boolean) {
        val sample = if (isUyghur) {
            "ياخشىمۇسىز، ئۇيغۇرچە ئاۋاز ئۆيىگە خۇش كەپسىز.\nبۈگۈن بىز ئوچۇق ئۇيغۇرچە ئاۋاز توپلىمى بىلەن ياڭراق ھەم سۈزۈك ئاۋازلىق ئەسەر ياسايمىز."
        } else {
            "欢迎来到丝路声境配音工作室。\n在这里，你可以结合开源维吾尔语音色参数与 AI 神经配音，一键生成清晰饱满的维汉双语音频。"
        }
        _uiState.update {
            it.copy(
                scriptText = sample,
                importedFileName = null,
                importedFormatLabel = null,
                subtitleCues = emptyList(),
                selectedLanguage = if (isUyghur) ScriptLanguage.UYGHUR else ScriptLanguage.CHINESE,
                errorMessage = null,
            )
        }
    }

    fun importFileFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val context = getApplication<Application>()
                val fileName = resolveFileName(context, uri)
                val rawText = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val bytes = stream.readBytes()
                        decodeTextSmart(bytes)
                    } ?: throw IllegalStateException("无法读取所选文件")
                }

                val parsed = SubtitleParser.parse(rawText, fileName)
                val detectedLang = SubtitleParser.detectScriptLanguage(parsed.plainText)
                _uiState.update {
                    it.copy(
                        scriptText = parsed.plainText,
                        importedFileName = fileName,
                        importedFormatLabel = parsed.formatLabel,
                        subtitleCues = parsed.cues,
                        selectedLanguage = detectedLang,
                        statusMessage = "已成功导入 ${fileName ?: "文稿"}（${parsed.formatLabel}）",
                        errorMessage = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Import file failed", e)
                _uiState.update { it.copy(errorMessage = "导入失败：${e.localizedMessage ?: "文件格式不支持"}") }
            }
        }
    }

    fun transformScriptWithAi(mode: ScriptTransformMode) {
        val currentText = _uiState.value.scriptText.trim()
        if (currentText.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "请先输入或导入要处理的文本") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isTransformingScript = true, errorMessage = null, statusMessage = null) }
            try {
                val transformed = geminiService.transformScript(currentText, mode)
                val detectedLang = SubtitleParser.detectScriptLanguage(transformed)
                _uiState.update {
                    it.copy(
                        scriptText = transformed,
                        selectedLanguage = detectedLang,
                        isTransformingScript = false,
                        statusMessage = "已完成「${mode.labelZh}」",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Script transform failed", e)
                _uiState.update {
                    it.copy(
                        isTransformingScript = false,
                        errorMessage = e.localizedMessage ?: "AI 文本处理失败，请检查网络或稍后重试",
                    )
                }
            }
        }
    }

    fun generateDubbingAudio() {
        val state = _uiState.value
        val rawScript = state.scriptText.trim()
        if (rawScript.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "请输入维吾尔语/汉语文本，或先导入 SRT/TXT 字幕文件") }
            return
        }
        if (state.selectedEngine == SynthesisEngine.OPEN_SOURCE_ENDPOINT && !isValidHttpUrl(state.customEndpointUrl)) {
            _uiState.update {
                it.copy(
                    errorMessage = "当前已选「开源推理接口」，请先在下方填写有效的 HTTP/HTTPS 推理地址并保存，或切回「AI 神经配音」"
                )
            }
            return
        }

        val resolvedLang = if (state.selectedLanguage == ScriptLanguage.AUTO) {
            SubtitleParser.detectScriptLanguage(rawScript)
        } else {
            state.selectedLanguage
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    generationProgressText = "正在准备声学参数与配音文本…",
                    errorMessage = null,
                    statusMessage = null,
                )
            }

            try {
                val cues = state.subtitleCues
                val finalPcm: DecodedPcm = if (cues.isNotEmpty()) {
                    val segments = mutableListOf<TimedPcmSegment>()
                    for ((idx, cue) in cues.withIndex()) {
                        _uiState.update {
                            it.copy(generationProgressText = "正在合成第 ${idx + 1} / ${cues.size} 条字幕配音…")
                        }
                        val rawPcm = synthesizeSingleSegment(cue.text, state, resolvedLang)
                        val shapedPcm = withContext(Dispatchers.Default) {
                            AudioProcessor.applyVocalWeightDsp(
                                pcm = rawPcm,
                                weight = state.selectedVocalWeight,
                                pitchFactor = state.pitchFactor,
                            )
                        }
                        segments.add(TimedPcmSegment(startMs = cue.startMs, pcm = shapedPcm))
                    }
                    withContext(Dispatchers.Default) {
                        AudioProcessor.stitchSegments(
                            segments = segments,
                            alignToSubtitleTimestamps = state.alignToSubtitleTimestamps,
                        )
                    }
                } else {
                    val chunks = splitTextIntoChunks(rawScript, maxChars = 420)
                    val segments = mutableListOf<TimedPcmSegment>()
                    for ((idx, chunk) in chunks.withIndex()) {
                        _uiState.update {
                            it.copy(
                                generationProgressText = if (chunks.size > 1) {
                                    "正在合成第 ${idx + 1} / ${chunks.size} 段配音…"
                                } else {
                                    "正在生成高保真配音音频…"
                                }
                            )
                        }
                        val rawPcm = synthesizeSingleSegment(chunk, state, resolvedLang)
                        val shapedPcm = withContext(Dispatchers.Default) {
                            AudioProcessor.applyVocalWeightDsp(
                                pcm = rawPcm,
                                weight = state.selectedVocalWeight,
                                pitchFactor = state.pitchFactor,
                            )
                        }
                        segments.add(TimedPcmSegment(startMs = 0L, pcm = shapedPcm))
                    }
                    withContext(Dispatchers.Default) {
                        AudioProcessor.stitchSegments(
                            segments = segments,
                            alignToSubtitleTimestamps = false,
                        )
                    }
                }

                if (finalPcm.samples.isEmpty()) {
                    throw IllegalStateException("未能生成有效的音频采样数据")
                }

                _uiState.update { it.copy(generationProgressText = "正在封装 24kHz WAV 母带文件…") }

                val context = getApplication<Application>()
                val dubsDir = File(context.filesDir, "dubs").apply { mkdirs() }
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val outFile = File(dubsDir, "sada_dub_$stamp.wav")

                val durationMs = withContext(Dispatchers.IO) {
                    AudioProcessor.writeWavFile(finalPcm, outFile)
                }
                val waveform = withContext(Dispatchers.Default) {
                    AudioProcessor.computeWaveformEnvelope(finalPcm, barCount = 48)
                }

                val titleBase = state.importedFileName?.substringBeforeLast('.')
                    ?: rawScript.lineSequence().firstOrNull()?.take(18)?.trim()?.ifBlank { null }
                    ?: "配音作品"

                val record = DubbingRecord(
                    title = titleBase,
                    scriptPreview = rawScript.replace("\n", " ").take(80),
                    fullScript = rawScript,
                    languageLabel = resolvedLang.labelZh,
                    voiceName = state.selectedPreset.displayName,
                    vocalWeightLabel = state.selectedVocalWeight.labelZh,
                    engineLabel = state.selectedEngine.labelZh,
                    filePath = outFile.absolutePath,
                    durationMs = durationMs,
                    fileSizeBytes = outFile.length(),
                    cueCount = cues.size,
                    createdAtMs = System.currentTimeMillis(),
                )

                val insertedId = withContext(Dispatchers.IO) { dao.insert(record) }
                val savedRecord = record.copy(id = insertedId)

                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        generationProgressText = "",
                        latestDubbing = savedRecord,
                        latestWaveform = waveform,
                        statusMessage = "配音生成成功！时长 ${formatDuration(durationMs)}",
                    )
                }
                audioPlayer.playFile(outFile.absolutePath)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Audio generation failed", e)
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        generationProgressText = "",
                        errorMessage = e.localizedMessage ?: "配音生成失败，请稍后重试",
                    )
                }
            }
        }
    }

    private suspend fun synthesizeSingleSegment(
        text: String,
        state: DubbingUiState,
        resolvedLang: ScriptLanguage,
    ): DecodedPcm {
        return when (state.selectedEngine) {
            SynthesisEngine.GEMINI_NEURAL -> {
                val payload = geminiService.synthesizeSpeech(
                    text = text,
                    voiceName = state.selectedPreset.geminiVoiceName,
                    vocalWeight = state.selectedVocalWeight,
                    language = resolvedLang,
                    speedRatio = state.speechSpeed,
                    pitchRatio = state.pitchFactor,
                )
                withContext(Dispatchers.Default) {
                    AudioProcessor.decodeAudioBytes(payload.bytes, payload.mimeType)
                }
            }
            SynthesisEngine.ANDROID_OFFLINE_TTS -> {
                val wavBytes = offlineTts.synthesizeToWavBytes(
                    text = text,
                    language = resolvedLang,
                    speechRate = state.speechSpeed,
                    pitch = state.pitchFactor,
                )
                withContext(Dispatchers.Default) {
                    AudioProcessor.decodeAudioBytes(wavBytes, "audio/wav")
                }
            }
            SynthesisEngine.OPEN_SOURCE_ENDPOINT -> {
                val (bytes, mime) = endpointClient.synthesizeViaEndpoint(
                    endpointUrl = state.customEndpointUrl,
                    text = text,
                    bearerToken = state.customEndpointToken,
                )
                withContext(Dispatchers.Default) {
                    AudioProcessor.decodeAudioBytes(bytes, mime)
                }
            }
        }
    }

    fun togglePlay(filePath: String) {
        audioPlayer.togglePlay(filePath)
    }

    fun seekPlayback(fraction: Float) {
        audioPlayer.seekTo(fraction)
    }

    fun loadRecordIntoStudio(record: DubbingRecord) {
        viewModelScope.launch {
            val waveform = withContext(Dispatchers.IO) {
                AudioProcessor.extractWaveformFromWavFile(File(record.filePath))
            }
            _uiState.update {
                it.copy(
                    scriptText = record.fullScript,
                    latestDubbing = record,
                    latestWaveform = waveform,
                    statusMessage = "已载入作品「${record.title}」",
                )
            }
        }
    }

    fun deleteRecord(record: DubbingRecord) {
        viewModelScope.launch(Dispatchers.IO) {
            if (playbackState.value.activeFilePath == record.filePath) {
                withContext(Dispatchers.Main) { audioPlayer.stop() }
            }
            runCatching { File(record.filePath).delete() }
            dao.deleteById(record.id)
        }
    }

    fun auditionStudioPreset(preset: StudioVoicePreset, useCurrentWeight: Boolean = false) {
        val state = _uiState.value
        val weight = if (useCurrentWeight) state.selectedVocalWeight else preset.defaultWeight
        val useChinese = state.selectedLanguage == ScriptLanguage.CHINESE
        val sampleText = if (useChinese) {
            "你好，欢迎使用丝路配音，这是${preset.displayName}的试听音色。"
        } else {
            "ياخشىمۇسىز، بۇ ${preset.uyghurTitle} نىڭ سىناق ئاۋازى."
        }
        val lang = if (useChinese) ScriptLanguage.CHINESE else ScriptLanguage.UYGHUR
        val cacheKey = "preset_${preset.id}_${weight.name}_${lang.code}_${state.selectedEngine.name}"
        auditionSample(
            auditionKey = cacheKey,
            voiceName = preset.geminiVoiceName,
            vocalWeight = weight,
            sampleText = sampleText,
            language = lang,
            label = preset.displayName,
        )
    }

    fun auditionOpenSourceModel(model: OpenSourceVoiceModel) {
        val mapped = VoiceCatalog.presetById(model.mappedStudioPresetId)
        val state = _uiState.value
        val cacheKey = "os_${model.id}_${model.recommendedWeight.name}_${state.selectedEngine.name}"
        auditionSample(
            auditionKey = cacheKey,
            voiceName = mapped.geminiVoiceName,
            vocalWeight = model.recommendedWeight,
            sampleText = model.sampleTextUg,
            language = ScriptLanguage.UYGHUR,
            label = model.name,
        )
    }

    private fun auditionSample(
        auditionKey: String,
        voiceName: String,
        vocalWeight: VocalWeight,
        sampleText: String,
        language: ScriptLanguage,
        label: String,
    ) {
        val context = getApplication<Application>()
        val auditionsDir = File(context.cacheDir, "auditions").apply { mkdirs() }
        val cachedFile = File(auditionsDir, "$auditionKey.wav")

        if (playbackState.value.activeFilePath == cachedFile.absolutePath) {
            audioPlayer.togglePlay(cachedFile.absolutePath)
            return
        }

        if (cachedFile.exists() && cachedFile.length() > 44L) {
            _uiState.update {
                it.copy(
                    activeAuditionFilePath = cachedFile.absolutePath,
                    statusMessage = "正在试听「$label」",
                    errorMessage = null,
                )
            }
            audioPlayer.playFile(cachedFile.absolutePath)
            return
        }

        val currentState = _uiState.value
        if (currentState.selectedEngine == SynthesisEngine.OPEN_SOURCE_ENDPOINT &&
            !isValidHttpUrl(currentState.customEndpointUrl)
        ) {
            _uiState.update {
                it.copy(
                    errorMessage = "试听「开源推理接口」前，请先填写有效的推理 URL 并保存，或切回「AI 神经配音」"
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    auditioningKey = auditionKey,
                    errorMessage = null,
                    statusMessage = "正在生成「$label」试听样音…",
                )
            }
            try {
                val state = _uiState.value
                val rawPcm = when (state.selectedEngine) {
                    SynthesisEngine.GEMINI_NEURAL -> {
                        val payload = geminiService.synthesizeSpeech(
                            text = sampleText,
                            voiceName = voiceName,
                            vocalWeight = vocalWeight,
                            language = language,
                            speedRatio = state.speechSpeed,
                            pitchRatio = state.pitchFactor,
                        )
                        withContext(Dispatchers.Default) {
                            AudioProcessor.decodeAudioBytes(payload.bytes, payload.mimeType)
                        }
                    }
                    SynthesisEngine.ANDROID_OFFLINE_TTS -> {
                        val wavBytes = offlineTts.synthesizeToWavBytes(
                            text = sampleText,
                            language = language,
                            speechRate = state.speechSpeed,
                            pitch = state.pitchFactor,
                        )
                        withContext(Dispatchers.Default) {
                            AudioProcessor.decodeAudioBytes(wavBytes, "audio/wav")
                        }
                    }
                    SynthesisEngine.OPEN_SOURCE_ENDPOINT -> {
                        val (bytes, mime) = endpointClient.synthesizeViaEndpoint(
                            endpointUrl = state.customEndpointUrl,
                            text = sampleText,
                            bearerToken = state.customEndpointToken,
                        )
                        withContext(Dispatchers.Default) {
                            AudioProcessor.decodeAudioBytes(bytes, mime)
                        }
                    }
                }
                val shaped = withContext(Dispatchers.Default) {
                    AudioProcessor.applyVocalWeightDsp(rawPcm, vocalWeight, state.pitchFactor)
                }
                withContext(Dispatchers.IO) {
                    AudioProcessor.writeWavFile(shaped, cachedFile)
                }
                _uiState.update {
                    it.copy(
                        auditioningKey = null,
                        activeAuditionFilePath = cachedFile.absolutePath,
                        statusMessage = "正在试听「$label」",
                    )
                }
                audioPlayer.playFile(cachedFile.absolutePath)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Audition failed", e)
                _uiState.update {
                    it.copy(
                        auditioningKey = null,
                        errorMessage = "试听失败：${e.localizedMessage ?: "请检查网络或切换引擎"}",
                    )
                }
            }
        }
    }

    fun exportWavToDeviceMusic(record: DubbingRecord) {
        viewModelScope.launch {
            try {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    _uiState.update {
                        it.copy(errorMessage = "当前系统版本请使用下方「自选文件夹另存为 WAV」导出")
                    }
                    return@launch
                }
                val context = getApplication<Application>()
                val src = File(record.filePath)
                if (!src.exists()) throw IllegalStateException("音频文件不存在")

                val safeName = record.title
                    .replace(Regex("""[^\w\u4e00-\u9fa5\u0600-\u06FF_-]"""), "_")
                    .ifBlank { "sada_dub" }
                val fileName = "${safeName}_${System.currentTimeMillis() % 10000}.wav"

                withContext(Dispatchers.IO) {
                    val values = ContentValues().apply {
                        put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
                        put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/SadaDub")
                        put(MediaStore.Audio.Media.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                        ?: throw IllegalStateException("无法创建系统媒体导出路径")

                    resolver.openOutputStream(uri)?.use { out ->
                        src.inputStream().use { input -> input.copyTo(out) }
                    } ?: throw IllegalStateException("无法写入音频流")

                    values.clear()
                    values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                _uiState.update {
                    it.copy(statusMessage = "已导出至手机「音乐/SadaDub/$fileName」")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "MediaStore export failed", e)
                _uiState.update { it.copy(errorMessage = "导出到音乐目录失败：${e.localizedMessage}") }
            }
        }
    }

    fun exportWavToUri(sourceFilePath: String, destUri: Uri) {
        viewModelScope.launch {
            try {
                val context = getApplication<Application>()
                val src = File(sourceFilePath)
                if (!src.exists()) throw IllegalStateException("音频文件不存在")
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(destUri)?.use { out ->
                        src.inputStream().use { input -> input.copyTo(out) }
                    } ?: throw IllegalStateException("无法写入目标路径")
                }
                _uiState.update { it.copy(statusMessage = "WAV 音频已成功导出至所选位置") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "导出失败：${e.localizedMessage}") }
            }
        }
    }

    fun exportSrtToUri(destUri: Uri) {
        viewModelScope.launch {
            try {
                val state = _uiState.value
                val srtContent = if (state.subtitleCues.isNotEmpty()) {
                    state.subtitleCues.joinToString("\n\n") { cue ->
                        "${cue.index}\n${cue.formattedRange()}\n${cue.text}"
                    }
                } else {
                    val lines = state.scriptText.lines().map { it.trim() }.filter { it.isNotEmpty() }
                    if (lines.isEmpty()) throw IllegalStateException("当前没有可导出的文本或字幕")
                    var cursorMs = 0L
                    lines.mapIndexed { idx, line ->
                        val durMs = (line.length * 220L).coerceIn(1800L, 6500L)
                        val start = SubtitleCue.formatTime(cursorMs)
                        val end = SubtitleCue.formatTime(cursorMs + durMs)
                        cursorMs += durMs + 250L
                        "${idx + 1}\n$start --> $end\n$line"
                    }.joinToString("\n\n")
                }

                val context = getApplication<Application>()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(destUri)?.use { out ->
                        out.write(srtContent.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("无法写入字幕文件")
                }
                _uiState.update { it.copy(statusMessage = "SRT 字幕文件已导出") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "字幕导出失败：${e.localizedMessage}") }
            }
        }
    }

    fun createShareIntent(context: Context, record: DubbingRecord): Intent? {
        val file = File(record.filePath)
        if (!file.exists()) return null
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "audio/wav"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${record.title}.wav")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioPlayer.stop()
    }

    private fun resolveFileName(context: Context, uri: Uri): String? {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIdx != -1 && cursor.moveToFirst()) {
                return cursor.getString(nameIdx)
            }
        }
        return uri.lastPathSegment
    }

    private fun decodeTextSmart(bytes: ByteArray): String {
        if (bytes.size >= 2) {
            if (bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
                return String(bytes, Charsets.UTF_16LE)
            }
            if (bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
                return String(bytes, Charsets.UTF_16BE)
            }
        }
        return String(bytes, Charsets.UTF_8)
    }

    private fun splitTextIntoChunks(text: String, maxChars: Int): List<String> {
        if (text.length <= maxChars) return listOf(text)
        val result = mutableListOf<String>()
        val current = StringBuilder()
        for (line in text.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            if (current.length + trimmed.length + 1 > maxChars && current.isNotEmpty()) {
                result.add(current.toString().trim())
                current.clear()
            }
            if (trimmed.length > maxChars) {
                var start = 0
                while (start < trimmed.length) {
                    val end = (start + maxChars).coerceAtMost(trimmed.length)
                    result.add(trimmed.substring(start, end))
                    start = end
                }
            } else {
                if (current.isNotEmpty()) current.append('\n')
                current.append(trimmed)
            }
        }
        if (current.isNotEmpty()) result.add(current.toString().trim())
        return result
    }

    companion object {
        fun formatDuration(ms: Long): String {
            val totalSec = (ms / 1000L).coerceAtLeast(0L)
            val min = totalSec / 60L
            val sec = totalSec % 60L
            return String.format(Locale.US, "%02d:%02d", min, sec)
        }
    }
}
