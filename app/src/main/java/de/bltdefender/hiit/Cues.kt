package de.bltdefender.hiit

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.view.KeyEvent
import java.util.Locale

/** Schnittstelle zu Ton, Sprache, Vibration und Musiklautstärke. Ermöglicht Tests ohne Android. */
interface AudioPort {
    fun beepCountdown()
    fun beepGo()
    fun beepRest()
    fun beepRoundEnd()
    fun say(text: String)
    fun stopSpeech()
    fun vibrate(pattern: LongArray)
    fun musicVolume(): Int
    fun musicMax(): Int
    fun setMusicVolume(v: Int)
    fun musicActive(): Boolean
    fun mediaKey(code: Int)
    fun release()

    companion object {
        const val KEY_PLAY = 126
        const val KEY_PAUSE = 127
    }
}

/**
 * Töne, Sprache, Vibration und Zugriff auf die Musiklautstärke.
 *
 * Signaltöne und Sprache laufen über den Alarm-Kanal. Dadurch bleiben sie laut, wenn die Medienlautstärke
 * in den Pausen abgesenkt wird, und sie unterbrechen die Musik nicht.
 */
class Cues(ctx: Context) : AudioPort {
    private val am: AudioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val tone: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_ALARM, 90)
    } catch (e: RuntimeException) {
        null
    }

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    init {
        tts = TextToSpeech(ctx.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val t = tts
                if (t != null) {
                    t.setLanguage(Locale.GERMANY)
                    t.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    ttsReady = true
                }
            }
        }
    }

    override fun beepCountdown() = play(ToneGenerator.TONE_PROP_BEEP, 110)
    override fun beepGo() = play(ToneGenerator.TONE_PROP_ACK, 350)
    override fun beepRest() = play(ToneGenerator.TONE_PROP_PROMPT, 300)
    override fun beepRoundEnd() = play(ToneGenerator.TONE_PROP_BEEP2, 600)

    private fun play(t: Int, ms: Int) {
        try {
            tone?.startTone(t, ms)
        } catch (e: RuntimeException) {
            // Ton nicht verfügbar, ignorieren.
        }
    }

    override fun say(text: String) {
        if (!ttsReady) return
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "hiit")
    }

    override fun stopSpeech() {
        tts?.stop()
    }

    override fun vibrate(pattern: LongArray) {
        try {
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } catch (e: RuntimeException) {
            // ignorieren
        }
    }

    override fun musicVolume(): Int = am.getStreamVolume(AudioManager.STREAM_MUSIC)

    override fun musicMax(): Int = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)

    override fun setMusicVolume(v: Int) {
        try {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, v.coerceIn(0, musicMax()), 0)
        } catch (e: SecurityException) {
            // Manche Geräte sperren das (z. B. Nicht stören mit Einschränkung).
        }
    }

    override fun musicActive(): Boolean = am.isMusicActive

    /** Sendet eine Medientaste an den aktiven Player (z. B. Spotify). */
    override fun mediaKey(code: Int) {
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    override fun release() {
        tts?.shutdown()
        tts = null
        tone?.release()
    }
}
