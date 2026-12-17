package com.cadence.routine.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import com.cadence.routine.core.haptics.HapticsEngine
import com.cadence.routine.data.preferences.SoundProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Multi-timbral SoundPool + cached 44.1 kHz 16-bit mono PCM WAV synthesizer (`cadence_sfx_v4`).
 * Each [SoundProfile] uses a fundamentally distinct DSP synthesis recipe:
 * - [SoundProfile.DROPLET]: exponential upward liquid pitch glides filtered at 2,200 Hz.
 * - [SoundProfile.WOOD]: 4ms band-passed mallet noise transient + damped hollow sine + 2.76x marimba partial filtered at 1,800 Hz.
 * - [SoundProfile.GLASS]: layered 1.0x / 2.42x / 3.85x crystal harmonics with airy 110-220ms decay filtered at 2,900 Hz.
 */
class CadenceSoundEngine(
    context: Context,
    private val hapticsEngine: HapticsEngine? = null,
) {

    private enum class HapticKind {
        TICK,
        CLICK,
        DOUBLE_CLICK,
    }

    private enum class SfxKey(
        val fileBase: String,
        val peakTarget: Double,
        val hapticKind: HapticKind,
    ) {
        TAB_0("tab_0", 0.56, HapticKind.CLICK),
        TAB_1("tab_1", 0.56, HapticKind.CLICK),
        TAB_2("tab_2", 0.56, HapticKind.CLICK),
        TAB_3("tab_3", 0.56, HapticKind.CLICK),
        DROPLET("droplet", 0.62, HapticKind.CLICK),
        COMPLETE("complete", 0.64, HapticKind.DOUBLE_CLICK),
        TOGGLE_ON("toggle_on", 0.58, HapticKind.CLICK),
        TOGGLE_OFF("toggle_off", 0.54, HapticKind.CLICK),
        SOFT_TAP("soft_tap", 0.52, HapticKind.TICK),
        DETENT_TICK("detent_tick", 0.45, HapticKind.TICK),
        UNDO_DELETE("undo_delete", 0.54, HapticKind.TICK),
        PROFILE_SIGNATURE("signature", 0.62, HapticKind.CLICK),
    }

    private val appContext = context.applicationContext
    private val audioManager by lazy {
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    private val sampleRate = 44_100
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var soundEnabled: Boolean = true

    @Volatile
    var soundVolume: Float = 0.70f

    @Volatile
    var soundProfile: SoundProfile = SoundProfile.DROPLET

    @Volatile
    var respectRingerMode: Boolean = true

    private val loadedSoundIds = ConcurrentHashMap.newKeySet<Int>()
    private val soundIdTable = ConcurrentHashMap<Pair<SoundProfile, SfxKey>, Int>()
    private val pendingLock = Any()

    @Volatile
    private var pendingKey: Pair<SoundProfile, SfxKey>? = null

    @Volatile
    private var pendingGain: Float = 0f

    @Volatile
    private var pendingRequestedAtMs: Long = 0L

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
        .apply {
            setOnLoadCompleteListener { pool, sampleId, status ->
                if (status == 0) {
                    loadedSoundIds.add(sampleId)
                    var replayGain: Float? = null
                    synchronized(pendingLock) {
                        val queuedKey = pendingKey
                        if (queuedKey != null && soundIdTable[queuedKey] == sampleId) {
                            val ageMs = System.currentTimeMillis() - pendingRequestedAtMs
                            val ringerAllowsSound = !respectRingerMode ||
                                (audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL) == AudioManager.RINGER_MODE_NORMAL
                            if (ageMs in 0..450L && soundEnabled && ringerAllowsSound) {
                                replayGain = pendingGain
                            }
                            pendingKey = null
                        }
                    }
                    replayGain?.let { gain ->
                        runCatching { pool.play(sampleId, gain, gain, 1, 0, 1.0f) }
                    }
                }
            }
        }

    init {
        ioScope.launch {
            prepareAndLoadAllProfiles()
        }
    }

    fun playTabSelect(tabIndex: Int) {
        val key = when (((tabIndex % 4) + 4) % 4) {
            0 -> SfxKey.TAB_0
            1 -> SfxKey.TAB_1
            2 -> SfxKey.TAB_2
            else -> SfxKey.TAB_3
        }
        play(key, soundProfile)
    }

    fun playHydrationDroplet() {
        play(SfxKey.DROPLET, soundProfile)
    }

    fun playHabitComplete() {
        play(SfxKey.COMPLETE, soundProfile)
    }

    fun playToggle(isOn: Boolean) {
        play(if (isOn) SfxKey.TOGGLE_ON else SfxKey.TOGGLE_OFF, soundProfile)
    }

    fun playSoftTap() {
        play(SfxKey.SOFT_TAP, soundProfile)
    }

    fun playDetentTick() {
        play(SfxKey.DETENT_TICK, soundProfile)
    }

    fun playUndoOrDelete() {
        play(SfxKey.UNDO_DELETE, soundProfile)
    }

    /**
     * Updates active [soundProfile] synchronously and plays that specific profile's
     * unmistakable acoustic signature right away (never the previous profile's tap).
     */
    fun playProfileSignaturePreview(profile: SoundProfile) {
        soundProfile = profile
        play(SfxKey.PROFILE_SIGNATURE, profile)
    }

    suspend fun rebuildSoundCache(): Int = withContext(Dispatchers.IO) {
        val dir = File(appContext.cacheDir, "cadence_sfx_v4")
        val existingIds = soundIdTable.values.toSet()
        loadedSoundIds.removeAll(existingIds)
        existingIds.forEach { id -> runCatching { soundPool.unload(id) } }
        soundIdTable.clear()
        if (dir.exists()) {
            runCatching { dir.deleteRecursively() }
        }
        prepareAndLoadAllProfiles()
        soundIdTable.size
    }

    fun release() {
        runCatching { soundPool.release() }
    }

    private fun play(key: SfxKey, profile: SoundProfile) {
        val ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        val allowHaptics = !respectRingerMode || ringerMode != AudioManager.RINGER_MODE_SILENT
        val allowSound = !respectRingerMode || ringerMode == AudioManager.RINGER_MODE_NORMAL

        if (allowHaptics) {
            when (key.hapticKind) {
                HapticKind.TICK -> hapticsEngine?.tick()
                HapticKind.CLICK -> hapticsEngine?.click()
                HapticKind.DOUBLE_CLICK -> hapticsEngine?.confirm()
            }
        }

        if (!soundEnabled || !allowSound) return
        val slider = soundVolume.coerceIn(0f, 1f)
        if (slider <= 0.01f) return

        val gain = slider.toDouble().pow(1.25).toFloat().coerceIn(0f, 1f)
        val requestedKey = profile to key
        val soundId = soundIdTable[requestedKey]
        if (soundId == null || !loadedSoundIds.contains(soundId)) {
            synchronized(pendingLock) {
                pendingKey = requestedKey
                pendingGain = gain
                pendingRequestedAtMs = System.currentTimeMillis()
            }
            return
        }

        synchronized(pendingLock) {
            pendingKey = null
        }
        runCatching {
            soundPool.play(soundId, gain, gain, 1, 0, 1.0f)
        }
    }

    private fun prepareAndLoadAllProfiles() {
        listOf("cadence_sfx", "cadence_sfx_v2", "cadence_sfx_v3").forEach { legacy ->
            val oldDir = File(appContext.cacheDir, legacy)
            if (oldDir.exists()) {
                runCatching { oldDir.deleteRecursively() }
            }
        }

        val dir = File(appContext.cacheDir, "cadence_sfx_v4")
        if (!dir.exists()) {
            dir.mkdirs()
        }

        val activeProfile = soundProfile
        val orderedProfiles = listOf(activeProfile) + SoundProfile.entries.filter { it != activeProfile }
        for (profile in orderedProfiles) {
            for (key in SfxKey.entries) {
                val wavFile = File(dir, "${profile.name.lowercase()}_${key.fileBase}.wav")
                if (!wavFile.exists() || wavFile.length() <= 44L) {
                    val samples = synthesizeWaveform(profile, key)
                    writeWavFile(wavFile, samples)
                }
                val id = runCatching { soundPool.load(wavFile.absolutePath, 1) }.getOrNull()
                if (id != null && id > 0) {
                    soundIdTable[profile to key] = id
                }
            }
        }
    }

    private fun synthesizeWaveform(profile: SoundProfile, key: SfxKey): ShortArray {
        val raw = when (profile) {
            SoundProfile.DROPLET -> synthDropletBank(key)
            SoundProfile.WOOD -> synthWoodBank(key)
            SoundProfile.GLASS -> synthGlassBank(key)
        }
        val cutoffHz = when (profile) {
            SoundProfile.DROPLET -> 2_200.0
            SoundProfile.WOOD -> 1_800.0
            SoundProfile.GLASS -> 2_900.0
        }
        val filtered = applyLowPassFilter(raw, cutoffHz)
        val tailSafe = applyPostFilterTailFade(filtered, tailMs = 4.5)
        return normalizeAndConvert(tailSafe, peakTarget = key.peakTarget)
    }

    // Profile 1: DROPLET - pure exponential liquid sine glides and bubble chimes

    private fun synthDropletBank(key: SfxKey): DoubleArray = when (key) {
        SfxKey.SOFT_TAP -> liquidBubble(fStart = 410.0, fEnd = 700.0, durationSec = 0.044)
        SfxKey.DETENT_TICK -> liquidBubble(fStart = 480.0, fEnd = 740.0, durationSec = 0.020)
        SfxKey.TOGGLE_ON -> liquidBubble(fStart = 340.0, fEnd = 560.0, durationSec = 0.058)
        SfxKey.TOGGLE_OFF -> liquidBubble(fStart = 520.0, fEnd = 310.0, durationSec = 0.058)
        SfxKey.TAB_0 -> liquidBubble(fStart = 360.0, fEnd = 680.0, durationSec = 0.062)
        SfxKey.TAB_1 -> liquidBubble(fStart = 410.0, fEnd = 760.0, durationSec = 0.062)
        SfxKey.TAB_2 -> liquidBubble(fStart = 460.0, fEnd = 840.0, durationSec = 0.062)
        SfxKey.TAB_3 -> liquidBubble(fStart = 520.0, fEnd = 940.0, durationSec = 0.064)
        SfxKey.DROPLET, SfxKey.PROFILE_SIGNATURE ->
            liquidBubble(fStart = 380.0, fEnd = 880.0, durationSec = 0.075)
        SfxKey.UNDO_DELETE -> liquidArpeggio(
            events = listOf(
                Triple(0.000, 540.0, 360.0),
                Triple(0.045, 420.0, 270.0),
            ),
            noteDurSec = 0.058,
        )
        SfxKey.COMPLETE -> liquidArpeggio(
            events = listOf(
                Triple(0.000, 440.0, 620.0),
                Triple(0.065, 660.0, 880.0),
                Triple(0.130, 880.0, 1180.0),
            ),
            noteDurSec = 0.095,
        )
    }

    private fun liquidBubble(fStart: Double, fEnd: Double, durationSec: Double): DoubleArray {
        val count = (sampleRate * durationSec).roundToInt().coerceAtLeast(1)
        var phase = 0.0
        return DoubleArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val norm = i.toDouble() / count
            val freq = fStart * (fEnd / fStart).pow(norm)
            phase += 2.0 * PI * freq / sampleRate
            val resonance = 0.14 * sin(PI * norm) * sin(phase * 2.0)
            val env = hannAttack(t, 0.004) *
                sin(PI * norm).coerceAtLeast(0.0).pow(0.55) *
                exp(-2.1 * norm) *
                cosineRelease(t, durationSec, 0.006)
            (sin(phase) + resonance) * env
        }
    }

    private fun liquidArpeggio(
        events: List<Triple<Double, Double, Double>>,
        noteDurSec: Double,
    ): DoubleArray {
        val totalSec = (events.maxOfOrNull { it.first } ?: 0.0) + noteDurSec + 0.02
        val totalCount = (sampleRate * totalSec).roundToInt().coerceAtLeast(1)
        val buffer = DoubleArray(totalCount)
        events.forEachIndexed { index, (offsetSec, fStart, fEnd) ->
            val noteBuf = liquidBubble(fStart, fEnd, noteDurSec)
            val startIdx = (offsetSec * sampleRate).roundToInt()
            val gain = 0.78 + index * 0.10
            for (j in noteBuf.indices) {
                val idx = startIdx + j
                if (idx in buffer.indices) {
                    buffer[idx] += noteBuf[j] * gain
                }
            }
        }
        return buffer
    }

    // Profile 2: WOOD - 4ms mallet noise transient, hollow sine, and 2.76x marimba bar

    private fun synthWoodBank(key: SfxKey): DoubleArray = when (key) {
        SfxKey.SOFT_TAP -> woodKnock(fundamentalHz = 365.0, durationSec = 0.048, decayRate = 82.0)
        SfxKey.DETENT_TICK -> woodKnock(fundamentalHz = 620.0, durationSec = 0.018, decayRate = 190.0)
        SfxKey.TOGGLE_ON -> woodPattern(
            notes = listOf(Pair(0.0, 370.0), Pair(0.032, 494.0)),
            noteDuration = 0.046,
            decayRate = 76.0,
        )
        SfxKey.TOGGLE_OFF -> woodKnock(fundamentalHz = 295.0, durationSec = 0.046, decayRate = 82.0)
        SfxKey.TAB_0 -> woodKnock(fundamentalHz = 330.0, durationSec = 0.058, decayRate = 64.0)
        SfxKey.TAB_1 -> woodKnock(fundamentalHz = 392.0, durationSec = 0.058, decayRate = 64.0)
        SfxKey.TAB_2 -> woodKnock(fundamentalHz = 440.0, durationSec = 0.058, decayRate = 64.0)
        SfxKey.TAB_3 -> woodKnock(fundamentalHz = 523.0, durationSec = 0.058, decayRate = 64.0)
        SfxKey.DROPLET -> woodPattern(
            notes = listOf(Pair(0.0, 415.0), Pair(0.048, 554.0)),
            noteDuration = 0.052,
            decayRate = 68.0,
        )
        SfxKey.PROFILE_SIGNATURE -> woodPattern(
            notes = listOf(Pair(0.0, 330.0), Pair(0.052, 440.0), Pair(0.104, 523.0)),
            noteDuration = 0.062,
            decayRate = 58.0,
        )
        SfxKey.UNDO_DELETE -> woodPattern(
            notes = listOf(Pair(0.0, 415.0), Pair(0.045, 293.0)),
            noteDuration = 0.056,
            decayRate = 68.0,
        )
        SfxKey.COMPLETE -> woodPattern(
            notes = listOf(Pair(0.0, 392.0), Pair(0.065, 494.0), Pair(0.130, 587.0)),
            noteDuration = 0.095,
            decayRate = 38.0,
        )
    }

    private fun woodKnock(
        fundamentalHz: Double,
        durationSec: Double,
        decayRate: Double,
    ): DoubleArray {
        val count = (sampleRate * durationSec).roundToInt().coerceAtLeast(1)
        val transientSamples = (sampleRate * 0.004).roundToInt().coerceAtLeast(1)
        // Generate deterministic 4ms mallet strike noise band-passed around 1,150 Hz
        val noise = DoubleArray(count)
        var seed = 0x5DEECE66DL
        for (i in 0 until transientSamples.coerceAtMost(count)) {
            seed = (seed * 6364136223846793005L + 1442695040888963407L)
            val white = ((seed ushr 33).toDouble() / Int.MAX_VALUE.toDouble()) * 2.0 - 1.0
            val env = sin(PI * i.toDouble() / transientSamples)
            noise[i] = white * env
        }
        val malletClick = applyBandPassFilter(noise, centerHz = 1_150.0, q = 2.4)

        return DoubleArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val bodyEnv = hannAttack(t, 0.0015) * exp(-decayRate * t) * cosineRelease(t, durationSec, 0.006)
            val overtoneEnv = hannAttack(t, 0.001) * exp(-(decayRate * 1.9) * t)
            val fundamental = sin(2.0 * PI * fundamentalHz * t)
            // Classic marimba / rosewood bar first overtone (~2.76x fundamental)
            val marimbaPartial = 0.22 * sin(2.0 * PI * (fundamentalHz * 2.76) * t) * overtoneEnv
            (fundamental * bodyEnv) + marimbaPartial + (malletClick[i] * 0.45)
        }
    }

    private fun woodPattern(
        notes: List<Pair<Double, Double>>,
        noteDuration: Double,
        decayRate: Double,
    ): DoubleArray {
        val totalSec = (notes.maxOfOrNull { it.first } ?: 0.0) + noteDuration + 0.015
        val totalCount = (sampleRate * totalSec).roundToInt().coerceAtLeast(1)
        val buffer = DoubleArray(totalCount)
        notes.forEachIndexed { idx, (offset, hz) ->
            val knock = woodKnock(hz, noteDuration, decayRate)
            val start = (offset * sampleRate).roundToInt()
            val gain = 0.85 + idx * 0.08
            for (j in knock.indices) {
                val target = start + j
                if (target in buffer.indices) {
                    buffer[target] += knock[j] * gain
                }
            }
        }
        return buffer
    }

    // Profile 3: GLASS - crystal 1.0x + 2.42x + 3.85x harmonics, 110-220ms decay

    private fun synthGlassBank(key: SfxKey): DoubleArray = when (key) {
        SfxKey.SOFT_TAP -> crystalNote(fundamentalHz = 587.33, durationSec = 0.115, decayRate = 28.0)
        SfxKey.DETENT_TICK -> crystalNote(fundamentalHz = 880.0, durationSec = 0.032, decayRate = 95.0)
        SfxKey.TOGGLE_ON -> crystalSequence(
            notes = listOf(Pair(0.0, 523.25), Pair(0.042, 783.99)),
            noteDurSec = 0.120,
            decayRate = 25.0,
        )
        SfxKey.TOGGLE_OFF -> crystalSequence(
            notes = listOf(Pair(0.0, 659.25), Pair(0.042, 493.88)),
            noteDurSec = 0.115,
            decayRate = 27.0,
        )
        SfxKey.TAB_0 -> crystalNote(fundamentalHz = 523.25, durationSec = 0.130, decayRate = 24.0)
        SfxKey.TAB_1 -> crystalNote(fundamentalHz = 587.33, durationSec = 0.130, decayRate = 24.0)
        SfxKey.TAB_2 -> crystalNote(fundamentalHz = 659.25, durationSec = 0.130, decayRate = 24.0)
        SfxKey.TAB_3 -> crystalNote(fundamentalHz = 783.99, durationSec = 0.135, decayRate = 23.0)
        SfxKey.DROPLET -> crystalSequence(
            notes = listOf(Pair(0.0, 659.25), Pair(0.045, 987.77)),
            noteDurSec = 0.155,
            decayRate = 21.0,
        )
        SfxKey.PROFILE_SIGNATURE -> crystalSequence(
            notes = listOf(Pair(0.0, 587.33), Pair(0.048, 880.0), Pair(0.098, 1174.66)),
            noteDurSec = 0.175,
            decayRate = 18.0,
        )
        SfxKey.UNDO_DELETE -> crystalSequence(
            notes = listOf(Pair(0.0, 659.25), Pair(0.055, 440.0)),
            noteDurSec = 0.145,
            decayRate = 24.0,
        )
        SfxKey.COMPLETE -> crystalSequence(
            notes = listOf(Pair(0.0, 523.25), Pair(0.060, 659.25), Pair(0.120, 987.77)),
            noteDurSec = 0.215,
            decayRate = 15.0,
        )
    }

    private fun crystalNote(
        fundamentalHz: Double,
        durationSec: Double,
        decayRate: Double,
    ): DoubleArray {
        val count = (sampleRate * durationSec).roundToInt().coerceAtLeast(1)
        return DoubleArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val env1 = hannAttack(t, 0.003) * exp(-decayRate * t) * cosineRelease(t, durationSec, 0.016)
            val env2 = hannAttack(t, 0.003) * exp(-(decayRate * 1.45) * t) * cosineRelease(t, durationSec, 0.016)
            val env3 = hannAttack(t, 0.003) * exp(-(decayRate * 1.95) * t) * cosineRelease(t, durationSec, 0.016)
            val p1 = sin(2.0 * PI * fundamentalHz * t) * env1
            val p2 = 0.28 * sin(2.0 * PI * (fundamentalHz * 2.42) * t) * env2
            val p3 = 0.10 * sin(2.0 * PI * (fundamentalHz * 3.85) * t) * env3
            p1 + p2 + p3
        }
    }

    private fun crystalSequence(
        notes: List<Pair<Double, Double>>,
        noteDurSec: Double,
        decayRate: Double,
    ): DoubleArray {
        val totalSec = (notes.maxOfOrNull { it.first } ?: 0.0) + noteDurSec + 0.02
        val totalCount = (sampleRate * totalSec).roundToInt().coerceAtLeast(1)
        val buffer = DoubleArray(totalCount)
        notes.forEachIndexed { idx, (offset, hz) ->
            val noteBuf = crystalNote(hz, noteDurSec, decayRate)
            val start = (offset * sampleRate).roundToInt()
            val gain = 0.78 + idx * 0.11
            for (j in noteBuf.indices) {
                val target = start + j
                if (target in buffer.indices) {
                    buffer[target] += noteBuf[j] * gain
                }
            }
        }
        return buffer
    }

    // -------------------------------------------------------------------------
    // DSP Filters & WAV Encoding
    // -------------------------------------------------------------------------

    private fun hannAttack(t: Double, attackSec: Double): Double {
        if (t <= 0.0) return 0.0
        if (t >= attackSec) return 1.0
        return 0.5 * (1.0 - cos(PI * t / attackSec))
    }

    private fun cosineRelease(t: Double, durationSec: Double, releaseSec: Double): Double {
        val rem = (durationSec - t).coerceAtLeast(0.0)
        if (rem >= releaseSec) return 1.0
        return 0.5 * (1.0 - cos(PI * rem / releaseSec))
    }

    private fun applyLowPassFilter(samples: DoubleArray, cutoffHz: Double): DoubleArray {
        if (samples.isEmpty()) return samples
        val omega = 2.0 * PI * (cutoffHz / sampleRate)
        val sinW = sin(omega)
        val cosW = cos(omega)
        val q = 0.7071067811865476
        val alpha = sinW / (2.0 * q)

        val b0 = (1.0 - cosW) * 0.5
        val b1 = 1.0 - cosW
        val b2 = (1.0 - cosW) * 0.5
        val a0 = 1.0 + alpha
        val a1 = -2.0 * cosW
        val a2 = 1.0 - alpha

        return runBiquad(samples, b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }

    private fun applyBandPassFilter(samples: DoubleArray, centerHz: Double, q: Double): DoubleArray {
        if (samples.isEmpty()) return samples
        val omega = 2.0 * PI * (centerHz / sampleRate)
        val sinW = sin(omega)
        val cosW = cos(omega)
        val alpha = sinW / (2.0 * q)

        val b0 = alpha
        val b1 = 0.0
        val b2 = -alpha
        val a0 = 1.0 + alpha
        val a1 = -2.0 * cosW
        val a2 = 1.0 - alpha

        return runBiquad(samples, b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }

    private fun runBiquad(
        samples: DoubleArray,
        nb0: Double,
        nb1: Double,
        nb2: Double,
        na1: Double,
        na2: Double,
    ): DoubleArray {
        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0
        return DoubleArray(samples.size) { i ->
            val x0 = samples[i]
            val y0 = nb0 * x0 + nb1 * x1 + nb2 * x2 - na1 * y1 - na2 * y2
            x2 = x1
            x1 = x0
            y2 = y1
            y1 = y0
            y0
        }
    }

    private fun applyPostFilterTailFade(samples: DoubleArray, tailMs: Double): DoubleArray {
        val fadeSamples = ((tailMs / 1000.0) * sampleRate).roundToInt().coerceIn(1, samples.size)
        val startIdx = samples.size - fadeSamples
        return DoubleArray(samples.size) { i ->
            if (i < startIdx) {
                samples[i]
            } else {
                val frac = (samples.size - 1 - i).toDouble() / fadeSamples.coerceAtLeast(1)
                val w = 0.5 * (1.0 - cos(PI * frac))
                samples[i] * w
            }
        }
    }

    private fun normalizeAndConvert(samples: DoubleArray, peakTarget: Double): ShortArray {
        var peak = 0.0
        for (v in samples) {
            val absV = abs(v)
            if (absV > peak) peak = absV
        }
        val scale = if (peak > 1e-6) (peakTarget / peak) * Short.MAX_VALUE else 0.0
        return ShortArray(samples.size) { idx ->
            (samples[idx] * scale).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
    }

    private fun writeWavFile(file: File, pcm: ShortArray) {
        val dataBytes = pcm.size * 2
        val totalFileSizeMinus8 = 36 + dataBytes
        val byteRate = sampleRate * 2
        val out = ByteArrayOutputStream(44 + dataBytes)

        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        writeIntLE(out, totalFileSizeMinus8)
        out.write("WAVE".toByteArray(Charsets.US_ASCII))
        out.write("fmt ".toByteArray(Charsets.US_ASCII))
        writeIntLE(out, 16)
        writeShortLE(out, 1)
        writeShortLE(out, 1)
        writeIntLE(out, sampleRate)
        writeIntLE(out, byteRate)
        writeShortLE(out, 2)
        writeShortLE(out, 16)
        out.write("data".toByteArray(Charsets.US_ASCII))
        writeIntLE(out, dataBytes)

        for (sample in pcm) {
            val s = sample.toInt()
            out.write(s and 0xFF)
            out.write((s ushr 8) and 0xFF)
        }

        FileOutputStream(file).use { fos ->
            fos.write(out.toByteArray())
            fos.flush()
        }
    }

    private fun writeIntLE(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 24) and 0xFF)
    }

    private fun writeShortLE(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }
}
