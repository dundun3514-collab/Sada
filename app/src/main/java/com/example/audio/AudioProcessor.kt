package com.example.audio

import com.example.data.VocalWeight
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class DecodedPcm(
    val samples: ShortArray,
    val sampleRate: Int,
)

data class TimedPcmSegment(
    val startMs: Long,
    val pcm: DecodedPcm,
)

object AudioProcessor {
    const val STUDIO_SAMPLE_RATE = 24_000

    fun decodeAudioBytes(bytes: ByteArray, mimeType: String?): DecodedPcm {
        if (bytes.size >= 44 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()
        ) {
            return parseWav(bytes)
        }

        val parsedRate = parseRateFromMime(mimeType) ?: STUDIO_SAMPLE_RATE
        val isBigEndian = mimeType?.contains("L16", ignoreCase = true) == true &&
            mimeType.contains("endianness=big", ignoreCase = true)
        val byteOrder = if (isBigEndian) ByteOrder.BIG_ENDIAN else ByteOrder.LITTLE_ENDIAN

        val sampleCount = bytes.size / 2
        val shorts = ShortArray(sampleCount)
        ByteBuffer.wrap(bytes, 0, sampleCount * 2)
            .order(byteOrder)
            .asShortBuffer()
            .get(shorts)

        return resampleIfNeeded(DecodedPcm(shorts, parsedRate), STUDIO_SAMPLE_RATE)
    }

    private fun parseRateFromMime(mimeType: String?): Int? {
        if (mimeType.isNullOrBlank()) return null
        val match = Regex("""rate=(\d+)""").find(mimeType) ?: return null
        return match.groupValues[1].toIntOrNull()?.takeIf { it in 8_000..96_000 }
    }

    private fun parseWav(bytes: ByteArray): DecodedPcm {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var channels = 1
        var sampleRate = STUDIO_SAMPLE_RATE
        var bitsPerSample = 16
        var dataOffset = 44
        var dataLength = bytes.size - 44

        var pos = 12
        while (pos + 8 <= bytes.size) {
            val chunkId = String(bytes, pos, 4, Charsets.US_ASCII)
            val chunkSize = buf.getInt(pos + 4).coerceAtLeast(0)
            val chunkDataStart = pos + 8
            if (chunkId == "fmt " && chunkDataStart + 16 <= bytes.size) {
                channels = buf.getShort(chunkDataStart + 2).toInt().coerceAtLeast(1)
                sampleRate = buf.getInt(chunkDataStart + 4).coerceIn(8_000, 96_000)
                bitsPerSample = buf.getShort(chunkDataStart + 14).toInt().coerceAtLeast(8)
            } else if (chunkId == "data") {
                dataOffset = chunkDataStart
                dataLength = min(chunkSize, bytes.size - chunkDataStart).coerceAtLeast(0)
                break
            }
            pos = chunkDataStart + chunkSize + (chunkSize and 1)
        }

        if (bitsPerSample != 16 || dataLength < 2) {
            return DecodedPcm(ShortArray(0), STUDIO_SAMPLE_RATE)
        }

        val totalFrames = dataLength / (2 * channels)
        val mono = ShortArray(totalFrames)
        val dataBuf = ByteBuffer.wrap(bytes, dataOffset, dataLength).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until totalFrames) {
            var sum = 0
            for (c in 0 until channels) {
                sum += dataBuf.short.toInt()
            }
            mono[i] = (sum / channels).toShort()
        }
        return resampleIfNeeded(DecodedPcm(mono, sampleRate), STUDIO_SAMPLE_RATE)
    }

    fun resampleIfNeeded(input: DecodedPcm, targetRate: Int): DecodedPcm {
        if (input.sampleRate == targetRate || input.samples.isEmpty()) return input
        val ratio = input.sampleRate.toDouble() / targetRate.toDouble()
        val outLen = max(1, (input.samples.size / ratio).toInt())
        val out = ShortArray(outLen)
        for (i in 0 until outLen) {
            val srcPos = i * ratio
            val idx = srcPos.toInt().coerceIn(0, input.samples.lastIndex)
            val next = (idx + 1).coerceIn(0, input.samples.lastIndex)
            val frac = srcPos - idx
            val interpolated = input.samples[idx] * (1.0 - frac) + input.samples[next] * frac
            out[i] = interpolated.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return DecodedPcm(out, targetRate)
    }

    fun applyVocalWeightDsp(
        pcm: DecodedPcm,
        weight: VocalWeight,
        pitchFactor: Float = 1.0f,
    ): DecodedPcm {
        if (pcm.samples.isEmpty()) return pcm

        // Optional mild pitch/formant shift when user adjusts pitch slider outside 0.98..1.02
        val baseSamples = if (abs(pitchFactor - 1.0f) > 0.025f) {
            shiftPitchSimple(pcm.samples, pitchFactor.coerceIn(0.75f, 1.35f))
        } else {
            pcm.samples
        }

        val floatBuf = FloatArray(baseSamples.size) { baseSamples[it] / 32768f }

        // Low-shelf biquad filter at 220 Hz to shape vocal weight (音重)
        if (abs(weight.lowShelfGainDb) > 0.1f) {
            applyBiquadShelf(
                samples = floatBuf,
                sampleRate = pcm.sampleRate,
                freqHz = 220.0,
                gainDb = weight.lowShelfGainDb.toDouble(),
                isHighShelf = false,
            )
        }

        // Presence shelf at 3400 Hz for clarity (音色明晰度)
        if (abs(weight.presenceGainDb) > 0.1f) {
            applyBiquadShelf(
                samples = floatBuf,
                sampleRate = pcm.sampleRate,
                freqHz = 3400.0,
                gainDb = weight.presenceGainDb.toDouble(),
                isHighShelf = true,
            )
        }

        // Normalize gently to -1.2 dBFS peak
        var peak = 0f
        for (s in floatBuf) {
            val a = abs(s)
            if (a > peak) peak = a
        }
        val gain = if (peak > 0.001f) min(2.2f, 0.87f / peak) else 1f
        val out = ShortArray(floatBuf.size)
        for (i in floatBuf.indices) {
            val v = (floatBuf[i] * gain).coerceIn(-0.99f, 0.99f)
            out[i] = (v * 32767f).toInt().toShort()
        }
        return DecodedPcm(out, pcm.sampleRate)
    }

    private fun shiftPitchSimple(samples: ShortArray, factor: Float): ShortArray {
        val outLen = max(1, (samples.size / factor).toInt())
        val out = ShortArray(outLen)
        for (i in 0 until outLen) {
            val pos = i * factor
            val idx = pos.toInt().coerceIn(0, samples.lastIndex)
            val next = (idx + 1).coerceIn(0, samples.lastIndex)
            val frac = pos - idx
            val v = samples[idx] * (1f - frac) + samples[next] * frac
            out[i] = v.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun applyBiquadShelf(
        samples: FloatArray,
        sampleRate: Int,
        freqHz: Double,
        gainDb: Double,
        isHighShelf: Boolean,
    ) {
        val aAmp = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freqHz / sampleRate
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / 2.0 * sqrt((aAmp + 1.0 / aAmp) * (1.0 / 0.9 - 1.0) + 2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(aAmp) * alpha

        val b0: Double
        val b1: Double
        val b2: Double
        val a0: Double
        val a1: Double
        val a2: Double

        if (!isHighShelf) {
            b0 = aAmp * ((aAmp + 1) - (aAmp - 1) * cosW0 + twoSqrtAAlpha)
            b1 = 2 * aAmp * ((aAmp - 1) - (aAmp + 1) * cosW0)
            b2 = aAmp * ((aAmp + 1) - (aAmp - 1) * cosW0 - twoSqrtAAlpha)
            a0 = (aAmp + 1) + (aAmp - 1) * cosW0 + twoSqrtAAlpha
            a1 = -2 * ((aAmp - 1) + (aAmp + 1) * cosW0)
            a2 = (aAmp + 1) + (aAmp - 1) * cosW0 - twoSqrtAAlpha
        } else {
            b0 = aAmp * ((aAmp + 1) + (aAmp - 1) * cosW0 + twoSqrtAAlpha)
            b1 = -2 * aAmp * ((aAmp - 1) + (aAmp + 1) * cosW0)
            b2 = aAmp * ((aAmp + 1) + (aAmp - 1) * cosW0 - twoSqrtAAlpha)
            a0 = (aAmp + 1) - (aAmp - 1) * cosW0 + twoSqrtAAlpha
            a1 = 2 * ((aAmp - 1) - (aAmp + 1) * cosW0)
            a2 = (aAmp + 1) - (aAmp - 1) * cosW0 - twoSqrtAAlpha
        }

        val nb0 = b0 / a0
        val nb1 = b1 / a0
        val nb2 = b2 / a0
        val na1 = a1 / a0
        val na2 = a2 / a0

        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0

        for (i in samples.indices) {
            val x0 = samples[i].toDouble()
            val y0 = nb0 * x0 + nb1 * x1 + nb2 * x2 - na1 * y1 - na2 * y2
            x2 = x1
            x1 = x0
            y2 = y1
            y1 = y0
            samples[i] = y0.toFloat()
        }
    }

    fun stitchSegments(
        segments: List<TimedPcmSegment>,
        alignToSubtitleTimestamps: Boolean,
        gapBetweenCuesMs: Long = 320L,
    ): DecodedPcm {
        if (segments.isEmpty()) return DecodedPcm(ShortArray(0), STUDIO_SAMPLE_RATE)
        val sr = STUDIO_SAMPLE_RATE

        if (!alignToSubtitleTimestamps) {
            val gapSamples = ((gapBetweenCuesMs * sr) / 1000L).toInt().coerceAtLeast(0)
            val totalSamples = segments.sumOf { it.pcm.samples.size } + gapSamples * (segments.size - 1)
            val out = ShortArray(totalSamples)
            var cursor = 0
            for ((index, seg) in segments.withIndex()) {
                seg.pcm.samples.copyInto(out, cursor)
                cursor += seg.pcm.samples.size
                if (index < segments.lastIndex) cursor += gapSamples
            }
            return DecodedPcm(out, sr)
        }

        var requiredEnd = 0
        val placements = mutableListOf<Pair<Int, ShortArray>>()
        var minNextStart = 0
        for (seg in segments.sortedBy { it.startMs }) {
            val desiredStart = ((seg.startMs * sr) / 1000L).toInt().coerceAtLeast(0)
            val actualStart = max(desiredStart, minNextStart)
            placements.add(actualStart to seg.pcm.samples)
            val end = actualStart + seg.pcm.samples.size
            minNextStart = end + (sr / 10) // 100ms minimal separation to prevent overlapping overlap
            if (end > requiredEnd) requiredEnd = end
        }

        val out = ShortArray(requiredEnd)
        for ((start, arr) in placements) {
            arr.copyInto(out, start)
        }
        return DecodedPcm(out, sr)
    }

    fun writeWavFile(pcm: DecodedPcm, outputFile: File): Long {
        outputFile.parentFile?.mkdirs()
        val wavBytes = encodeWavBytes(pcm)
        FileOutputStream(outputFile).use { it.write(wavBytes) }
        return durationMs(pcm)
    }

    fun durationMs(pcm: DecodedPcm): Long =
        if (pcm.sampleRate <= 0) 0L else (pcm.samples.size.toLong() * 1000L) / pcm.sampleRate

    fun encodeWavBytes(pcm: DecodedPcm): ByteArray {
        val dataBytes = pcm.samples.size * 2
        val byteRate = pcm.sampleRate * 2
        val out = ByteArrayOutputStream(44 + dataBytes)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + dataBytes)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16) // PCM fmt chunk size
        header.putShort(1) // PCM format
        header.putShort(1) // Mono
        header.putInt(pcm.sampleRate)
        header.putInt(byteRate)
        header.putShort(2) // Block align
        header.putShort(16) // Bits per sample
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataBytes)
        out.write(header.array())

        val pcmBuf = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        pcmBuf.asShortBuffer().put(pcm.samples)
        out.write(pcmBuf.array())
        return out.toByteArray()
    }

    fun computeWaveformEnvelope(pcm: DecodedPcm, barCount: Int = 48): List<Float> {
        if (pcm.samples.isEmpty() || barCount <= 0) return List(barCount.coerceAtLeast(1)) { 0.12f }
        val chunkSize = max(1, pcm.samples.size / barCount)
        val result = ArrayList<Float>(barCount)
        var maxVal = 1f
        for (b in 0 until barCount) {
            val start = b * chunkSize
            val end = min(pcm.samples.size, start + chunkSize)
            if (start >= end) {
                result.add(0.1f)
                continue
            }
            var sumAbs = 0L
            for (i in start until end) {
                sumAbs += abs(pcm.samples[i].toInt())
            }
            val avg = sumAbs.toFloat() / (end - start) / 32768f
            if (avg > maxVal) maxVal = avg
            result.add(avg)
        }
        return result.map { (it / maxVal).coerceIn(0.08f, 1.0f) }
    }

    fun extractWaveformFromWavFile(file: File, barCount: Int = 48): List<Float> {
        if (!file.exists()) return List(barCount) { 0.12f }
        return runCatching {
            val bytes = file.readBytes()
            val pcm = decodeAudioBytes(bytes, "audio/wav")
            computeWaveformEnvelope(pcm, barCount)
        }.getOrDefault(List(barCount) { 0.12f })
    }
}
