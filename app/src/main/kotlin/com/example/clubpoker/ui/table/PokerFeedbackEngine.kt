package com.example.clubpoker.ui.table

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

class PokerFeedbackPlaybackGate(
    private val resumeQuietWindowMs: Long = 850L,
    private val minInterCueIntervalMs: Long = 60L,
    private val sameCueCooldownMs: Long = 140L,
) {
    private var isForegroundActive: Boolean = true
    private var suppressNonUrgentUntilMs: Long = Long.MIN_VALUE
    private var lastAnySoundMs: Long = -10_000L
    private val lastCueMs = HashMap<PokerCue, Long>()

    @Synchronized
    fun setForegroundActive(active: Boolean, nowMs: Long) {
        if (!active) {
            isForegroundActive = false
            return
        }
        val wasInactive = !isForegroundActive
        isForegroundActive = true
        if (wasInactive) {
            suppressNonUrgentUntilMs = nowMs + resumeQuietWindowMs
        }
    }

    @Synchronized
    fun isForeground(): Boolean = isForegroundActive

    @Synchronized
    fun shouldPlaySound(cue: PokerCue, nowMs: Long): Boolean {
        if (!isForegroundActive) return false
        if (nowMs < suppressNonUrgentUntilMs && cue != PokerCue.YOUR_TURN) return false
        val prevCueMs = lastCueMs[cue] ?: -10_000L
        if (nowMs - prevCueMs < sameCueCooldownMs) return false
        if (cue != PokerCue.YOUR_TURN && nowMs - lastAnySoundMs < minInterCueIntervalMs) return false
        lastCueMs[cue] = nowMs
        lastAnySoundMs = nowMs
        return true
    }
}

enum class PokerCue {
    CHECK_KNOCK,
    CHIP_CALL,
    CHIP_BET,
    ALL_IN,
    FOLD_MUCK,
    FOLD_WHIP,
    CHIP_SPLASH,
    CHIP_SHUFFLE,
    CARD_PEEK,
    CARD_DEAL,
    YOUR_TURN,
    POT_WIN,
    DRAG_THRESHOLD,
    SWEAT_PULSE,
    SWEAT_REVEAL,
}

internal data class HapticWaveform(
    val timingsMs: LongArray,
    val amplitudes: IntArray,
)

internal object PokerHapticPatterns {
    fun patternFor(cue: PokerCue): HapticWaveform = when (cue) {
        // Natural unhurried double wooden table knock (185ms cadence)
        PokerCue.CHECK_KNOCK -> HapticWaveform(
            timingsMs = longArrayOf(0L, 20L, 165L, 24L),
            amplitudes = intArrayOf(0, 175, 0, 215),
        )
        // Sharp single-double clay chip clack
        PokerCue.CHIP_CALL -> HapticWaveform(
            timingsMs = longArrayOf(0L, 14L, 30L, 18L),
            amplitudes = intArrayOf(0, 150, 0, 190),
        )
        // Cascading triple chip stack clatter
        PokerCue.CHIP_BET -> HapticWaveform(
            timingsMs = longArrayOf(0L, 12L, 26L, 16L, 26L, 22L),
            amplitudes = intArrayOf(0, 140, 0, 185, 0, 225),
        )
        // Heavy All-In crescendo push + thud
        PokerCue.ALL_IN -> HapticWaveform(
            timingsMs = longArrayOf(0L, 18L, 28L, 26L, 32L, 52L),
            amplitudes = intArrayOf(0, 160, 0, 215, 0, 255),
        )
        // Soft card-slide swoosh into muck
        PokerCue.FOLD_MUCK -> HapticWaveform(
            timingsMs = longArrayOf(0L, 26L),
            amplitudes = intArrayOf(0, 95),
        )
        // Snappy double card-flick snap for angled/whip fold
        PokerCue.FOLD_WHIP -> HapticWaveform(
            timingsMs = longArrayOf(0L, 10L, 18L, 14L),
            amplitudes = intArrayOf(0, 130, 0, 165),
        )
        // Crisp cascading clay chip splash taps
        PokerCue.CHIP_SPLASH -> HapticWaveform(
            timingsMs = longArrayOf(0L, 10L, 22L, 12L, 20L, 14L, 24L, 16L),
            amplitudes = intArrayOf(0, 120, 0, 155, 0, 185, 0, 140),
        )
        // Tactile one-handed casino chip riffle + square-up double clack
        PokerCue.CHIP_SHUFFLE -> HapticWaveform(
            timingsMs = longArrayOf(0L, 8L, 22L, 8L, 22L, 8L, 22L, 10L, 22L, 10L, 52L, 16L),
            amplitudes = intArrayOf(0, 75, 0, 88, 0, 102, 0, 118, 0, 130, 0, 165),
        )
        // Delicate paper-bend micro-tick
        PokerCue.CARD_PEEK -> HapticWaveform(
            timingsMs = longArrayOf(0L, 10L),
            amplitudes = intArrayOf(0, 80),
        )
        // Light card deal tick
        PokerCue.CARD_DEAL -> HapticWaveform(
            timingsMs = longArrayOf(0L, 8L),
            amplitudes = intArrayOf(0, 65),
        )
        // Gentle warm attention pulse when action reaches Hero
        PokerCue.YOUR_TURN -> HapticWaveform(
            timingsMs = longArrayOf(0L, 14L, 55L, 16L),
            amplitudes = intArrayOf(0, 110, 0, 130),
        )
        // Celebratory pot-win triple pulse
        PokerCue.POT_WIN -> HapticWaveform(
            timingsMs = longArrayOf(0L, 16L, 45L, 20L, 45L, 34L),
            amplitudes = intArrayOf(0, 150, 0, 190, 0, 240),
        )
        // Subtle detent crossing the betting / muck line
        PokerCue.DRAG_THRESHOLD -> HapticWaveform(
            timingsMs = longArrayOf(0L, 12L),
            amplitudes = intArrayOf(0, 125),
        )
        // Double heartbeat pulse while sweating an upcoming street
        PokerCue.SWEAT_PULSE -> HapticWaveform(
            timingsMs = longArrayOf(0L, 18L, 95L, 22L),
            amplitudes = intArrayOf(0, 110, 0, 145),
        )
        // Dramatic card snap + weighted thump when an all-in street lands
        PokerCue.SWEAT_REVEAL -> HapticWaveform(
            timingsMs = longArrayOf(0L, 20L, 30L, 32L),
            amplitudes = intArrayOf(0, 155, 0, 225),
        )
    }
}

/**
 * Pure deterministic 16-bit mono PCM synthesizer for low-latency casino sound effects.
 */
internal object PokerSoundSynth {
    const val SAMPLE_RATE = 22_050

    fun synthesize(cue: PokerCue): ShortArray = when (cue) {
        PokerCue.CHECK_KNOCK -> synthesizeCheckKnock()
        PokerCue.CHIP_CALL -> synthesizeChipCall()
        PokerCue.CHIP_BET -> synthesizeChipBet()
        PokerCue.ALL_IN -> synthesizeAllIn()
        PokerCue.FOLD_MUCK -> synthesizeFoldMuck()
        PokerCue.FOLD_WHIP -> synthesizeFoldWhip()
        PokerCue.CHIP_SPLASH -> synthesizeChipSplash()
        PokerCue.CHIP_SHUFFLE -> synthesizeChipShuffle()
        PokerCue.CARD_PEEK -> synthesizeCardPeek()
        PokerCue.CARD_DEAL -> synthesizeCardDeal()
        PokerCue.YOUR_TURN -> synthesizeYourTurn()
        PokerCue.POT_WIN -> synthesizePotWin()
        PokerCue.DRAG_THRESHOLD -> synthesizeChipTick()
        PokerCue.SWEAT_PULSE -> synthesizeSweatPulse()
        PokerCue.SWEAT_REVEAL -> synthesizeSweatReveal()
    }

    private fun nextNoise(state: IntArray): Double {
        // Fast deterministic xorshift32 in [-1, 1]
        var x = state[0]
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        state[0] = x
        return (x.toDouble() / Int.MAX_VALUE.toDouble()).coerceIn(-1.0, 1.0)
    }

    private fun toPcm(buf: DoubleArray, gain: Double = 0.85): ShortArray {
        var peak = 1e-6
        for (v in buf) {
            val a = kotlin.math.abs(v)
            if (a > peak) peak = a
        }
        val scale = if (peak > 1.0) gain / peak else gain
        return ShortArray(buf.size) { i ->
            (buf[i] * scale * 32767.0).roundToInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun addWoodKnock(
        buf: DoubleArray,
        startSec: Double,
        amp: Double,
        brightness: Double,
        rng: IntArray,
    ) {
        val start = (startSec * SAMPLE_RATE).toInt()
        val len = (0.065 * SAMPLE_RATE).toInt()
        var phaseLow = 0.0
        var lpNoise = 0.0
        var hpPrev = 0.0
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toDouble() / SAMPLE_RATE

            // Fast downward pitch-drop thud (240 Hz -> 95 Hz in ~10ms) for solid physical impact
            val instFreq = (95.0 + 145.0 * exp(-t / 0.0065)) * brightness
            phaseLow += 2.0 * PI * instFreq / SAMPLE_RATE
            val thock = sin(phaseLow) * exp(-t / 0.010) * 0.85

            // Dry inharmonic hardwood resonance modes (very short decay, no synth ring)
            val mode1 = sin(2.0 * PI * 375.0 * brightness * t) * exp(-t / 0.0065) * 0.42
            val mode2 = sin(2.0 * PI * 645.0 * brightness * t) * exp(-t / 0.0042) * 0.28
            val mode3 = sin(2.0 * PI * 1140.0 * brightness * t) * exp(-t / 0.0025) * 0.16

            // Band-limited knuckle-on-wood transient (no white hiss)
            val raw = nextNoise(rng)
            lpNoise = lpNoise * 0.62 + raw * 0.38
            val bpImpact = lpNoise - hpPrev * 0.45
            hpPrev = lpNoise
            val transient = bpImpact * exp(-t / 0.0028) * 0.72

            val attack = (t / 0.0012).coerceAtMost(1.0)
            buf[idx] += (thock + mode1 + mode2 + mode3 + transient) * attack * amp
        }
    }

    private fun addDryClayChipClack(
        buf: DoubleArray,
        startSec: Double,
        amp: Double,
        pitchMul: Double,
        rng: IntArray,
    ) {
        val start = (startSec * SAMPLE_RATE).toInt()
        val len = (0.048 * SAMPLE_RATE).toInt()
        var lp1 = 0.0
        var lp2 = 0.0
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toDouble() / SAMPLE_RATE

            // Band-passed dry ceramic impact burst (no metallic ring)
            val n = nextNoise(rng)
            lp1 = lp1 * 0.42 + n * 0.58
            lp2 = lp2 * 0.84 + lp1 * 0.16
            val ceramicBurst = (lp1 - lp2) * exp(-t / 0.0028) * 0.92

            // Ultra-short damped clay body resonances (dry "clack", zero bell sustain)
            val clayBody1 = sin(2.0 * PI * 720.0 * pitchMul * t) * exp(-t / 0.0038) * 0.46
            val clayBody2 = sin(2.0 * PI * 1280.0 * pitchMul * t) * exp(-t / 0.0024) * 0.30

            // Subtle felt landing weight
            val feltThud = sin(2.0 * PI * 150.0 * t) * exp(-t / 0.0085) * 0.24

            val attack = (t / 0.0008).coerceAtMost(1.0)
            buf[idx] += (ceramicBurst + clayBody1 + clayBody2 + feltThud) * attack * amp
        }
    }

    private fun addFeltSlide(
        buf: DoubleArray,
        startSec: Double,
        durSec: Double,
        amp: Double,
        rng: IntArray,
    ) {
        val start = (startSec * SAMPLE_RATE).toInt()
        val len = (durSec * SAMPLE_RATE).toInt()
        var lp1 = 0.0
        var lp2 = 0.0
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) break
            val frac = i.toDouble() / len.coerceAtLeast(1)
            val n = nextNoise(rng)
            lp1 = lp1 * 0.68 + n * 0.32
            lp2 = lp2 * 0.93 + lp1 * 0.07
            val bp = lp1 - lp2
            val env = sin(PI * frac).coerceAtLeast(0.0) * (1.0 - 0.25 * frac)
            buf[idx] += bp * env * amp
        }
    }

    private fun synthesizeCheckKnock(): ShortArray {
        val buf = DoubleArray((0.32 * SAMPLE_RATE).toInt())
        val rng = intArrayOf(0x1357_9BDF)
        addWoodKnock(buf, 0.004, 0.88, 0.96, rng)
        addWoodKnock(buf, 0.189, 1.00, 1.04, rng)
        return toPcm(buf, gain = 0.92)
    }

    private fun synthesizeChipCall(): ShortArray {
        val buf = DoubleArray((0.14 * SAMPLE_RATE).toInt())
        val rng = intArrayOf(0x2468_ACE1)
        addDryClayChipClack(buf, 0.003, 0.80, 0.97, rng)
        addDryClayChipClack(buf, 0.051, 1.00, 1.03, rng)
        return toPcm(buf, gain = 0.86)
    }

    private fun synthesizeChipBet(): ShortArray {
        val buf = DoubleArray((0.23 * SAMPLE_RATE).toInt())
        val rng = intArrayOf(0x369C_F125)
        addFeltSlide(buf, 0.002, 0.075, 0.30, rng)
        addDryClayChipClack(buf, 0.004, 0.72, 0.94, rng)
        addDryClayChipClack(buf, 0.050, 0.86, 1.02, rng)
        addDryClayChipClack(buf, 0.096, 0.94, 1.07, rng)
        addDryClayChipClack(buf, 0.148, 1.00, 0.98, rng)
        return toPcm(buf, gain = 0.88)
    }

    private fun synthesizeAllIn(): ShortArray {
        val buf = DoubleArray((0.35 * SAMPLE_RATE).toInt())
        val rng = intArrayOf(0x5A3C_7E11)
        // Heavy felt push slide
        addFeltSlide(buf, 0.0, 0.145, 0.65, rng)
        // Chunky stack of 6 dry clay chips clattering together
        val hits = doubleArrayOf(0.032, 0.064, 0.098, 0.130, 0.168, 0.212)
        val pitches = doubleArrayOf(0.91, 0.99, 1.05, 0.95, 1.08, 1.01)
        for (k in hits.indices) {
            addDryClayChipClack(buf, hits[k], 0.68 + k * 0.055, pitches[k], rng)
        }
        // Solid low padded-table thud
        val thudStart = (0.065 * SAMPLE_RATE).toInt()
        for (i in 0 until (0.11 * SAMPLE_RATE).toInt()) {
            val idx = thudStart + i
            if (idx !in buf.indices) break
            val t = i.toDouble() / SAMPLE_RATE
            buf[idx] += sin(2.0 * PI * 88.0 * t) * exp(-t / 0.026) * 0.65
        }
        return toPcm(buf, gain = 0.92)
    }

    private fun synthesizeFoldMuck(): ShortArray {
        val len = (0.16 * SAMPLE_RATE).toInt()
        val buf = DoubleArray(len)
        val rng = intArrayOf(0x71B2_9C43)
        addFeltSlide(buf, 0.002, 0.145, 0.88, rng)
        return toPcm(buf, gain = 0.70)
    }

    private fun synthesizeFoldWhip(): ShortArray {
        val buf = DoubleArray((0.115 * SAMPLE_RATE).toInt())
        val rng = intArrayOf(0x52D8_4A91)
        val snapLen = (0.022 * SAMPLE_RATE).toInt()
        var prev = 0.0
        for (i in 0 until snapLen) {
            val t = i.toDouble() / SAMPLE_RATE
            val n = nextNoise(rng)
            val hp = n - prev * 0.72
            prev = n
            buf[i] += hp * exp(-t / 0.006) * 0.85
        }
        addFeltSlide(buf, 0.006, 0.095, 0.92, rng)
        return toPcm(buf, gain = 0.78)
    }

    private fun synthesizeChipSplash(): ShortArray {
        val buf = DoubleArray((0.26 * SAMPLE_RATE).toInt())
        val rng = intArrayOf(0x6C41_B3E7)
        addFeltSlide(buf, 0.002, 0.065, 0.28, rng)
        val times = doubleArrayOf(0.005, 0.036, 0.068, 0.104, 0.148)
        val amps = doubleArrayOf(0.76, 0.94, 0.88, 0.98, 0.72)
        val pitches = doubleArrayOf(0.93, 1.06, 0.98, 1.11, 1.02)
        for (k in times.indices) {
            addDryClayChipClack(buf, times[k], amps[k], pitches[k], rng)
        }
        return toPcm(buf, gain = 0.88)
    }

    private fun synthesizeChipShuffle(): ShortArray {
        val buf = DoubleArray((0.39 * SAMPLE_RATE).toInt())
        val rng = intArrayOf(0x4E8A_31C7)
        addFeltSlide(buf, 0.002, 0.060, 0.22, rng)
        val hits = doubleArrayOf(0.062, 0.090, 0.117, 0.143, 0.169, 0.195)
        val pitches = doubleArrayOf(0.95, 1.02, 0.98, 1.06, 1.01, 1.09)
        for (k in hits.indices) {
            addDryClayChipClack(buf, hits[k], 0.62 + k * 0.045, pitches[k], rng)
        }
        addDryClayChipClack(buf, 0.262, 0.92, 0.96, rng)
        addDryClayChipClack(buf, 0.302, 0.68, 1.00, rng)
        return toPcm(buf, gain = 0.84)
    }

    private fun synthesizeCardPeek(): ShortArray {
        val len = (0.050 * SAMPLE_RATE).toInt()
        val buf = DoubleArray(len)
        val rng = intArrayOf(0x49AF_1237)
        var prev = 0.0
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            val n = nextNoise(rng)
            val hp = n - prev * 0.78
            prev = n
            val env = exp(-t / 0.014) * sin(PI * (t / 0.050)).coerceAtLeast(0.0)
            buf[i] = hp * env * 0.65
        }
        return toPcm(buf, gain = 0.40)
    }

    private fun synthesizeCardDeal(): ShortArray {
        val len = (0.055 * SAMPLE_RATE).toInt()
        val buf = DoubleArray(len)
        val rng = intArrayOf(0x63E1_8821)
        addFeltSlide(buf, 0.004, 0.048, 0.55, rng)
        var prev = 0.0
        for (i in 0 until (0.025 * SAMPLE_RATE).toInt()) {
            val t = i.toDouble() / SAMPLE_RATE
            val n = nextNoise(rng)
            val hp = n - prev * 0.62
            prev = n
            buf[i] += hp * exp(-t / 0.0065) * 0.70
        }
        return toPcm(buf, gain = 0.54)
    }

    private fun synthesizeYourTurn(): ShortArray {
        // Subtle, single muted wood/felt tap (no musical chime)
        val buf = DoubleArray((0.060 * SAMPLE_RATE).toInt())
        val rng = intArrayOf(0x28D4_7713)
        addWoodKnock(buf, 0.003, 0.55, 0.88, rng)
        return toPcm(buf, gain = 0.45)
    }

    private fun synthesizePotWin(): ShortArray {
        // Realistic felt chip-rake sweep + pile of dry clay chips gathering (no musical chords)
        val buf = DoubleArray((0.38 * SAMPLE_RATE).toInt())
        val rng = intArrayOf(0x19F3_4A7B)
        addFeltSlide(buf, 0.005, 0.27, 0.72, rng)
        val hits = doubleArrayOf(0.018, 0.052, 0.088, 0.120, 0.158, 0.194, 0.232, 0.272)
        val pitches = doubleArrayOf(0.92, 1.04, 0.96, 1.08, 0.94, 1.02, 1.06, 0.98)
        for (k in hits.indices) {
            addDryClayChipClack(buf, hits[k], 0.50 + k * 0.055, pitches[k], rng)
        }
        return toPcm(buf, gain = 0.84)
    }

    private fun synthesizeChipTick(): ShortArray {
        val buf = DoubleArray((0.032 * SAMPLE_RATE).toInt())
        val rng = intArrayOf(0x0B1E_5529)
        addDryClayChipClack(buf, 0.001, 0.58, 1.05, rng)
        return toPcm(buf, gain = 0.36)
    }

    private fun synthesizeSweatPulse(): ShortArray {
        // Subtle low-frequency double heartbeat ("lub-dub")
        val buf = DoubleArray((0.26 * SAMPLE_RATE).toInt())
        val beats = doubleArrayOf(0.005, 0.115)
        val amps = doubleArrayOf(0.68, 0.92)
        for (b in beats.indices) {
            val start = (beats[b] * SAMPLE_RATE).toInt()
            val len = (0.095 * SAMPLE_RATE).toInt()
            for (i in 0 until len) {
                val idx = start + i
                if (idx !in buf.indices) break
                val t = i.toDouble() / SAMPLE_RATE
                val freq = 62.0 - 14.0 * (1.0 - exp(-t / 0.018))
                val attack = (t / 0.004).coerceAtMost(1.0)
                buf[idx] += sin(2.0 * PI * freq * t) * exp(-t / 0.028) * attack * amps[b]
            }
        }
        return toPcm(buf, gain = 0.52)
    }

    private fun synthesizeSweatReveal(): ShortArray {
        // Crisp card flip snap + weighted padded-table thump
        val buf = DoubleArray((0.16 * SAMPLE_RATE).toInt())
        val rng = intArrayOf(0x41B9_220D)
        addFeltSlide(buf, 0.0, 0.055, 0.72, rng)
        var prev = 0.0
        for (i in 0 until (0.035 * SAMPLE_RATE).toInt()) {
            val t = i.toDouble() / SAMPLE_RATE
            val n = nextNoise(rng)
            val hp = n - prev * 0.65
            prev = n
            buf[i] += hp * exp(-t / 0.0075) * 0.85
        }
        val thudStart = (0.015 * SAMPLE_RATE).toInt()
        for (i in 0 until (0.12 * SAMPLE_RATE).toInt()) {
            val idx = thudStart + i
            if (idx !in buf.indices) break
            val t = i.toDouble() / SAMPLE_RATE
            buf[idx] += sin(2.0 * PI * 92.0 * t) * exp(-t / 0.028) * 0.78
        }
        return toPcm(buf, gain = 0.78)
    }
}

/**
 * Lifecycle-managed feedback controller combining custom Android waveform haptics
 * and low-latency synthesized casino sound effects.
 */
class PokerFeedbackEngine(context: Context) {
    private val appContext = context.applicationContext
    private val executor = Executors.newSingleThreadExecutor()
    private val clips = ConcurrentHashMap<PokerCue, ShortArray>()
    private val released = AtomicBoolean(false)
    private val generation = AtomicLong(0L)
    private val playbackGate = PokerFeedbackPlaybackGate()

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    init {
        executor.execute {
            if (released.get()) return@execute
            PokerCue.entries.forEach { cue ->
                if (!released.get()) {
                    clips[cue] = PokerSoundSynth.synthesize(cue)
                }
            }
        }
    }

    fun setForegroundActive(active: Boolean) {
        playbackGate.setForegroundActive(active, android.os.SystemClock.uptimeMillis())
        generation.incrementAndGet()
    }

    fun play(
        cue: PokerCue,
        playSound: Boolean,
        playHaptic: Boolean,
    ) {
        if (released.get()) return
        val nowMs = android.os.SystemClock.uptimeMillis()
        if (!playbackGate.isForeground()) return
        if (playHaptic) {
            triggerHaptic(cue)
        }
        if (playSound && playbackGate.shouldPlaySound(cue, nowMs)) {
            playSoundClip(cue, generation.get())
        }
    }

    private fun triggerHaptic(cue: PokerCue) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val wf = PokerHapticPatterns.patternFor(cue)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = if (v.hasAmplitudeControl()) {
                    VibrationEffect.createWaveform(wf.timingsMs, wf.amplitudes, -1)
                } else {
                    VibrationEffect.createWaveform(wf.timingsMs, -1)
                }
                v.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(wf.timingsMs, -1)
            }
        }
    }

    private fun playSoundClip(cue: PokerCue, expectedGeneration: Long) {
        executor.execute {
            if (released.get() || generation.get() != expectedGeneration || !playbackGate.isForeground()) {
                return@execute
            }
            val pcm = clips.getOrPut(cue) { PokerSoundSynth.synthesize(cue) }
            if (pcm.isEmpty()) return@execute
            runCatching {
                val byteLen = pcm.size * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(PokerSoundSynth.SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(byteLen.coerceAtLeast(1024))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                if (released.get() || generation.get() != expectedGeneration || !playbackGate.isForeground()) {
                    track.release()
                    return@execute
                }
                track.write(pcm, 0, pcm.size)
                track.play()
                val durationMs = ((pcm.size.toLong() * 1000L) / PokerSoundSynth.SAMPLE_RATE) + 35L
                Thread.sleep(durationMs.coerceIn(40L, 450L))
                track.stop()
                track.release()
            }
        }
    }

    fun release() {
        if (released.compareAndSet(false, true)) {
            executor.shutdownNow()
            clips.clear()
        }
    }
}
