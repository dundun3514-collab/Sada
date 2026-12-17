package com.example

import com.example.audio.AudioProcessor
import com.example.audio.DecodedPcm
import com.example.audio.TimedPcmSegment
import com.example.data.ScriptLanguage
import com.example.data.SubtitleParser
import com.example.data.VocalWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DubbingEngineUnitTest {

    @Test
    fun subtitleParser_parsesSrtWithUyghurAndChinese() {
        val srt = """
            1
            00:00:01,500 --> 00:00:04,250
            ئەسسالامۇ ئەلەيكۇم

            2
            00:00:05,000 --> 00:00:08,000
            欢迎来到丝路配音工作室
        """.trimIndent()

        val parsed = SubtitleParser.parse(srt, "demo.srt")
        assertEquals(2, parsed.cues.size)
        assertEquals(1_500L, parsed.cues[0].startMs)
        assertEquals(4_250L, parsed.cues[0].endMs)
        assertEquals("ئەسسالامۇ ئەلەيكۇم", parsed.cues[0].text)
        assertEquals(ScriptLanguage.BILINGUAL, SubtitleParser.detectScriptLanguage(parsed.plainText))
    }

    @Test
    fun audioProcessor_appliesVocalWeightAndWritesValidWav() {
        val tone = ShortArray(2400) { i -> ((i % 100) * 150).toShort() }
        val pcm = DecodedPcm(tone, AudioProcessor.STUDIO_SAMPLE_RATE)
        val weighted = AudioProcessor.applyVocalWeightDsp(pcm, VocalWeight.DEEP, 1.0f)
        assertEquals(tone.size, weighted.samples.size)

        val stitched = AudioProcessor.stitchSegments(
            segments = listOf(
                TimedPcmSegment(startMs = 0L, pcm = weighted),
                TimedPcmSegment(startMs = 500L, pcm = weighted),
            ),
            alignToSubtitleTimestamps = true,
        )
        assertTrue(stitched.samples.size >= 12_000 + tone.size)

        val outFile = File.createTempFile("test_dub", ".wav")
        try {
            val durationMs = AudioProcessor.writeWavFile(stitched, outFile)
            assertTrue(durationMs >= 500L)
            val bytes = outFile.readBytes()
            assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
            assertEquals("WAVE", String(bytes, 8, 4, Charsets.US_ASCII))
        } finally {
            outFile.delete()
        }
    }
}
