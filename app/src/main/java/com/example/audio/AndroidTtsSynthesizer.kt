package com.example.audio

import android.content.Context
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.data.ScriptLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class AndroidTtsSynthesizer(private val context: Context) {

    suspend fun synthesizeToWavBytes(
        text: String,
        language: ScriptLanguage,
        speechRate: Float,
        pitch: Float,
    ): ByteArray = suspendCancellableCoroutine { cont ->
        var ttsRef: TextToSpeech? = null
        val tempFile = File(context.cacheDir, "offline_tts_${UUID.randomUUID()}.wav")

        val tts = TextToSpeech(context.applicationContext) { status ->
            val engine = ttsRef
            if (status != TextToSpeech.SUCCESS || engine == null) {
                tempFile.delete()
                if (cont.isActive) {
                    cont.resumeWithException(IllegalStateException("设备离线 TTS 引擎初始化失败，请切换为 AI 神经配音"))
                }
                return@TextToSpeech
            }

            val targetLocale = when (language) {
                ScriptLanguage.UYGHUR -> Locale("ug", "CN")
                ScriptLanguage.CHINESE -> Locale.SIMPLIFIED_CHINESE
                ScriptLanguage.BILINGUAL, ScriptLanguage.AUTO -> Locale.SIMPLIFIED_CHINESE
            }

            val langResult = engine.setLanguage(targetLocale)
            if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                if (language == ScriptLanguage.UYGHUR) {
                    tempFile.delete()
                    engine.shutdown()
                    if (cont.isActive) {
                        cont.resumeWithException(
                            IllegalStateException("本机系统未安装维吾尔语离线语音包，请使用「AI 神经配音」或「开源推理接口」")
                        )
                    }
                    return@TextToSpeech
                }
                engine.setLanguage(Locale.CHINESE)
            }

            engine.setSpeechRate(speechRate.coerceIn(0.5f, 2.0f))
            engine.setPitch(pitch.coerceIn(0.5f, 2.0f))

            val utteranceId = UUID.randomUUID().toString()
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}

                override fun onDone(id: String?) {
                    if (id != utteranceId) return
                    val bytes = runCatching { tempFile.readBytes() }.getOrElse { ByteArray(0) }
                    tempFile.delete()
                    engine.shutdown()
                    if (cont.isActive) {
                        if (bytes.size > 44) {
                            cont.resume(bytes)
                        } else {
                            cont.resumeWithException(IllegalStateException("本机 TTS 输出音频为空"))
                        }
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {
                    tempFile.delete()
                    engine.shutdown()
                    if (cont.isActive) {
                        cont.resumeWithException(IllegalStateException("本机离线 TTS 合成失败"))
                    }
                }

                override fun onError(id: String?, errorCode: Int) {
                    tempFile.delete()
                    engine.shutdown()
                    if (cont.isActive) {
                        cont.resumeWithException(IllegalStateException("本机离线 TTS 合成失败 (code=$errorCode)"))
                    }
                }
            })

            val params = Bundle()
            val synthStatus = engine.synthesizeToFile(text, params, tempFile, utteranceId)
            if (synthStatus != TextToSpeech.SUCCESS) {
                tempFile.delete()
                engine.shutdown()
                if (cont.isActive) {
                    cont.resumeWithException(IllegalStateException("无法启动本机 TTS 合成任务"))
                }
            }
        }
        ttsRef = tts

        cont.invokeOnCancellation {
            runCatching {
                tts.stop()
                tts.shutdown()
                tempFile.delete()
            }
        }
    }
}

data class PlaybackState(
    val activeFilePath: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
)

class StudioAudioPlayer(private val scope: CoroutineScope) {
    private var mediaPlayer: MediaPlayer? = null
    private var tickerJob: Job? = null

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    fun togglePlay(filePath: String) {
        val current = _playbackState.value
        if (current.activeFilePath == filePath && mediaPlayer != null) {
            if (current.isPlaying) {
                pause()
            } else {
                resume()
            }
            return
        }
        playFile(filePath)
    }

    fun playFile(filePath: String) {
        stop()
        val file = File(filePath)
        if (!file.exists()) return

        val player = MediaPlayer()
        runCatching {
            player.setDataSource(filePath)
            player.prepare()
            val totalDuration = player.duration.toLong().coerceAtLeast(0L)
            player.setOnCompletionListener {
                tickerJob?.cancel()
                _playbackState.value = _playbackState.value.copy(
                    isPlaying = false,
                    positionMs = 0L,
                )
            }
            player.start()
            mediaPlayer = player
            _playbackState.value = PlaybackState(
                activeFilePath = filePath,
                isPlaying = true,
                positionMs = 0L,
                durationMs = totalDuration,
            )
            startTicker()
        }.onFailure {
            runCatching { player.release() }
        }
    }

    fun pause() {
        mediaPlayer?.let {
            if (it.isPlaying) it.pause()
        }
        tickerJob?.cancel()
        _playbackState.value = _playbackState.value.copy(isPlaying = false)
    }

    fun resume() {
        mediaPlayer?.let {
            it.start()
            _playbackState.value = _playbackState.value.copy(isPlaying = true)
            startTicker()
        }
    }

    fun seekTo(fraction: Float) {
        val player = mediaPlayer ?: return
        val dur = _playbackState.value.durationMs
        if (dur <= 0L) return
        val targetMs = (dur * fraction.coerceIn(0f, 1f)).toInt()
        player.seekTo(targetMs)
        _playbackState.value = _playbackState.value.copy(positionMs = targetMs.toLong())
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                val player = mediaPlayer ?: break
                val pos = runCatching { player.currentPosition.toLong() }.getOrDefault(0L)
                _playbackState.value = _playbackState.value.copy(positionMs = pos)
                delay(80L)
            }
        }
    }

    fun stop() {
        tickerJob?.cancel()
        mediaPlayer?.let {
            runCatching {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        mediaPlayer = null
        _playbackState.value = PlaybackState()
    }
}
