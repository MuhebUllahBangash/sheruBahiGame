package com.sherubhai.game.managers

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.files.FileHandle
import kotlin.math.PI
import kotlin.math.sin

class AudioManager(private val settings: SettingsManager) {
    private var sfxClick: Sound? = null
    private var sfxPunch: Sound? = null
    private var sfxShoot: Sound? = null
    private var sfxFootstep: Sound? = null
    private var sfxPickup: Sound? = null
    private var sfxWin: Sound? = null
    private var sfxFail: Sound? = null
    private var sfxEngine: Sound? = null
    private var sfxSiren: Sound? = null
    private var bgmMusic: Music? = null

    private var engineLoopId: Long = -1L
    private var sirenLoopId: Long = -1L
    private var footstepCooldown = 0f

    fun init() {
        try {
            ensureGeneratedAudio()
            sfxClick = loadSound("click.wav")
            sfxPunch = loadSound("punch.wav")
            sfxShoot = loadSound("shoot.wav")
            sfxFootstep = loadSound("footstep.wav")
            sfxPickup = loadSound("pickup.wav")
            sfxWin = loadSound("win.wav")
            sfxFail = loadSound("fail.wav")
            sfxEngine = loadSound("engine.wav")
            sfxSiren = loadSound("siren.wav")
            bgmMusic = loadMusic("bgm.wav")?.apply {
                isLooping = true
                volume = settings.musicVolume
            }
        } catch (_: Throwable) {
            // Gracefully stay silent on devices without audio output
        }
    }

    private fun loadSound(name: String): Sound? {
        val internal = Gdx.files.internal("audio/$name")
        val handle = if (internal.exists()) internal else Gdx.files.local("audio/$name")
        return if (handle.exists()) Gdx.audio.newSound(handle) else null
    }

    private fun loadMusic(name: String): Music? {
        val internal = Gdx.files.internal("audio/$name")
        val handle = if (internal.exists()) internal else Gdx.files.local("audio/$name")
        return if (handle.exists()) Gdx.audio.newMusic(handle) else null
    }

    private fun ensureGeneratedAudio() {
        val dir = Gdx.files.local("audio")
        if (!dir.exists()) dir.mkdirs()

        writeIfMissing("click.wav") { generateTone(0.05f, 820f, 1100f, 0.35f, false) }
        writeIfMissing("punch.wav") { generatePunch() }
        writeIfMissing("shoot.wav") { generateTone(0.14f, 950f, 220f, 0.45f, true) }
        writeIfMissing("footstep.wav") { generateTone(0.07f, 140f, 70f, 0.25f, true) }
        writeIfMissing("pickup.wav") { generateArpeggio(floatArrayOf(587f, 880f, 1175f), 0.08f, 0.4f) }
        writeIfMissing("win.wav") { generateArpeggio(floatArrayOf(523f, 659f, 784f, 1046f), 0.12f, 0.45f) }
        writeIfMissing("fail.wav") { generateArpeggio(floatArrayOf(392f, 330f, 262f), 0.16f, 0.45f) }
        writeIfMissing("engine.wav") { generateEngineLoop() }
        writeIfMissing("siren.wav") { generateSirenLoop() }
        writeIfMissing("bgm.wav") { generateBgmLoop() }
    }

    private fun writeIfMissing(fileName: String, generator: () -> ShortArray) {
        val f: FileHandle = Gdx.files.local("audio/$fileName")
        if (!f.exists()) {
            val samples = generator()
            writeWav(f, samples, 22050)
        }
    }

    private fun generateTone(duration: Float, fStart: Float, fEnd: Float, amp: Float, noiseMix: Boolean): ShortArray {
        val sr = 22050
        val n = (duration * sr).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        var seed = 12345
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val freq = fStart + (fEnd - fStart) * t
            phase += 2.0 * PI * freq / sr
            val env = (1f - t) * (1f - t)
            var v = sin(phase).toFloat()
            if (noiseMix) {
                seed = seed * 1103515245 + 12345
                val rnd = ((seed ushr 16) and 0x7FFF) / 16384f - 1f
                v = v * 0.65f + rnd * 0.35f
            }
            out[i] = (v * env * amp * 32767f).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun generatePunch(): ShortArray {
        val sr = 22050
        val n = (0.16f * sr).toInt()
        val out = ShortArray(n)
        var seed = 9991
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val freq = 190f - 130f * t
            phase += 2.0 * PI * freq / sr
            seed = seed * 1103515245 + 12345
            val rnd = ((seed ushr 16) and 0x7FFF) / 16384f - 1f
            val env = (1f - t) * (1f - t)
            val v = sin(phase).toFloat() * 0.7f + rnd * 0.3f
            out[i] = (v * env * 0.55f * 32767f).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun generateArpeggio(notes: FloatArray, stepSec: Float, amp: Float): ShortArray {
        val sr = 22050
        val stepSamples = (stepSec * sr).toInt()
        val out = ShortArray(notes.size * stepSamples)
        for (idx in notes.indices) {
            val freq = notes[idx]
            for (i in 0 until stepSamples) {
                val t = i.toFloat() / stepSamples
                val env = 1f - t * 0.7f
                val v = sin(2.0 * PI * freq * i / sr).toFloat()
                out[idx * stepSamples + i] = (v * env * amp * 32767f).toInt().coerceIn(-32767, 32767).toShort()
            }
        }
        return out
    }

    private fun generateEngineLoop(): ShortArray {
        val sr = 22050
        val n = sr / 2
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / sr
            val v = (sin(2.0 * PI * 68.0 * t) * 0.6 + sin(2.0 * PI * 136.0 * t) * 0.3 + sin(2.0 * PI * 204.0 * t) * 0.1).toFloat()
            out[i] = (v * 0.28f * 32767f).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun generateSirenLoop(): ShortArray {
        val sr = 22050
        val n = sr
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val freq = if (t < 0.5f) 620f + 260f * (t * 2f) else 880f - 260f * ((t - 0.5f) * 2f)
            phase += 2.0 * PI * freq / sr
            out[i] = (sin(phase).toFloat() * 0.25f * 32767f).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun generateBgmLoop(): ShortArray {
        val sr = 22050
        val bars = 8
        val stepSamples = (0.25f * sr).toInt()
        val total = bars * 4 * stepSamples
        val out = ShortArray(total)
        val bass = floatArrayOf(110f, 110f, 130.8f, 146.8f, 110f, 110f, 164.8f, 146.8f)
        val lead = floatArrayOf(440f, 523.2f, 587.3f, 523.2f, 659.2f, 587.3f, 523.2f, 392f)
        for (step in 0 until bars * 4) {
            val bFreq = bass[(step / 2) % bass.size]
            val lFreq = lead[step % lead.size]
            val playLead = step % 2 == 0
            for (i in 0 until stepSamples) {
                val t = i.toFloat() / stepSamples
                val env = 1f - t * 0.65f
                var v = sin(2.0 * PI * bFreq * i / sr).toFloat() * 0.45f
                if (playLead) {
                    v += sin(2.0 * PI * lFreq * i / sr).toFloat() * 0.25f
                }
                out[step * stepSamples + i] = (v * env * 0.35f * 32767f).toInt().coerceIn(-32767, 32767).toShort()
            }
        }
        return out
    }

    private fun writeWav(file: FileHandle, samples: ShortArray, sampleRate: Int) {
        val dataSize = samples.size * 2
        val totalSize = 44 + dataSize
        val bytes = ByteArray(totalSize)
        fun putInt(offset: Int, v: Int) {
            bytes[offset] = (v and 0xFF).toByte()
            bytes[offset + 1] = ((v ushr 8) and 0xFF).toByte()
            bytes[offset + 2] = ((v ushr 16) and 0xFF).toByte()
            bytes[offset + 3] = ((v ushr 24) and 0xFF).toByte()
        }
        fun putShort(offset: Int, v: Int) {
            bytes[offset] = (v and 0xFF).toByte()
            bytes[offset + 1] = ((v ushr 8) and 0xFF).toByte()
        }
        val header = "RIFF".toByteArray()
        System.arraycopy(header, 0, bytes, 0, 4)
        putInt(4, 36 + dataSize)
        System.arraycopy("WAVEfmt ".toByteArray(), 0, bytes, 8, 8)
        putInt(16, 16)
        putShort(20, 1)
        putShort(22, 1)
        putInt(24, sampleRate)
        putInt(28, sampleRate * 2)
        putShort(32, 2)
        putShort(34, 16)
        System.arraycopy("data".toByteArray(), 0, bytes, 36, 4)
        putInt(40, dataSize)
        for (i in samples.indices) {
            putShort(44 + i * 2, samples[i].toInt())
        }
        file.writeBytes(bytes, false)
    }

    fun playClick() { sfxClick?.play(settings.soundVolume) }
    fun playPunch() { sfxPunch?.play(settings.soundVolume) }
    fun playShoot() { sfxShoot?.play(settings.soundVolume) }
    fun playPickup() { sfxPickup?.play(settings.soundVolume) }
    fun playWin() { sfxWin?.play(settings.soundVolume) }
    fun playFail() { sfxFail?.play(settings.soundVolume) }

    fun updateFootstep(delta: Float, movingOnFoot: Boolean, running: Boolean) {
        if (footstepCooldown > 0f) footstepCooldown -= delta
        if (movingOnFoot && footstepCooldown <= 0f) {
            sfxFootstep?.play(settings.soundVolume * 0.55f)
            footstepCooldown = if (running) 0.28f else 0.44f
        }
    }

    fun updateEngine(isDriving: Boolean, speedRatio: Float) {
        val snd = sfxEngine ?: return
        if (isDriving && settings.soundVolume > 0.01f) {
            if (engineLoopId == -1L) {
                engineLoopId = snd.loop(settings.soundVolume * 0.45f)
            }
            snd.setVolume(engineLoopId, settings.soundVolume * (0.25f + 0.35f * speedRatio.coerceIn(0f, 1f)))
            snd.setPitch(engineLoopId, 0.85f + 0.75f * speedRatio.coerceIn(0f, 1f))
        } else if (engineLoopId != -1L) {
            snd.stop(engineLoopId)
            engineLoopId = -1L
        }
    }

    fun updateSiren(wantedLevel: Int) {
        val snd = sfxSiren ?: return
        if (wantedLevel > 0 && settings.soundVolume > 0.01f) {
            if (sirenLoopId == -1L) {
                sirenLoopId = snd.loop(settings.soundVolume * 0.30f)
            }
            snd.setVolume(sirenLoopId, settings.soundVolume * 0.30f)
        } else if (sirenLoopId != -1L) {
            snd.stop(sirenLoopId)
            sirenLoopId = -1L
        }
    }

    fun startMusic() {
        bgmMusic?.let {
            it.volume = settings.musicVolume
            if (!it.isPlaying && settings.musicVolume > 0.01f) it.play()
        }
    }

    fun refreshVolumes() {
        bgmMusic?.let {
            it.volume = settings.musicVolume
            if (settings.musicVolume <= 0.01f && it.isPlaying) it.pause()
            else if (settings.musicVolume > 0.01f && !it.isPlaying) it.play()
        }
    }

    fun pauseAll() {
        sfxEngine?.let { if (engineLoopId != -1L) { it.stop(engineLoopId); engineLoopId = -1L } }
        sfxSiren?.let { if (sirenLoopId != -1L) { it.stop(sirenLoopId); sirenLoopId = -1L } }
        bgmMusic?.pause()
    }

    fun resumeAll() {
        startMusic()
    }

    fun dispose() {
        pauseAll()
        sfxClick?.dispose()
        sfxPunch?.dispose()
        sfxShoot?.dispose()
        sfxFootstep?.dispose()
        sfxPickup?.dispose()
        sfxWin?.dispose()
        sfxFail?.dispose()
        sfxEngine?.dispose()
        sfxSiren?.dispose()
        bgmMusic?.dispose()
    }
}