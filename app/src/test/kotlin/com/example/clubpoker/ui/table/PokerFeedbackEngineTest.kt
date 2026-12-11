package com.example.clubpoker.ui.table

import com.example.clubpoker.data.GameplayDisplayPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PokerFeedbackEngineTest {

    @Test
    fun soundEffectsDefaultToEnabled() {
        assertTrue(GameplayDisplayPrefs().soundEffectsEnabled)
    }

    @Test
    fun allHapticWaveformsAreWellFormed() {
        PokerCue.entries.forEach { cue ->
            val wf = PokerHapticPatterns.patternFor(cue)
            assertEquals("timings/amplitudes mismatch for $cue", wf.timingsMs.size, wf.amplitudes.size)
            assertTrue("empty waveform for $cue", wf.timingsMs.isNotEmpty())
            assertTrue("non-negative timings for $cue", wf.timingsMs.all { it >= 0L })
            assertTrue("valid amplitude range for $cue", wf.amplitudes.all { it in 0..255 })
            assertTrue("must contain at least one active vibration pulse for $cue", wf.amplitudes.any { it > 0 })
        }
    }

    @Test
    fun allSynthesizedSoundClipsProduceAudibleBoundedPcm() {
        PokerCue.entries.forEach { cue ->
            val pcm = PokerSoundSynth.synthesize(cue)
            assertTrue("PCM clip too short for $cue", pcm.size >= 500)
            val maxPeak = pcm.maxOf { abs(it.toInt()) }
            assertTrue("PCM clip silent for $cue (peak=$maxPeak)", maxPeak > 2000)
            assertTrue("PCM clip clipped for $cue (peak=$maxPeak)", maxPeak <= 32767)
        }
    }
}
