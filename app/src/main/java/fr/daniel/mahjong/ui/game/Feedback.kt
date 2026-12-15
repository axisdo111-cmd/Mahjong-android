package fr.daniel.mahjong.ui.game

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import fr.daniel.mahjong.R

/** Ce qui vient de se passer en jeu : chaque événement a son son et sa vibration. */
enum class Feedback(val sound: Int) {
    SELECT(R.raw.son_selection),
    MATCH(R.raw.son_paire),
    TO_BAR(R.raw.son_barre),
    TRIPLE(R.raw.son_triple),
    BLOCKED(R.raw.son_bloquee),
    SHUFFLE(R.raw.son_melange),
    HINT(R.raw.son_indice),
    UNDO(R.raw.son_annuler),
    WIN(R.raw.son_victoire),
    LOSE(R.raw.son_defaite),
}

/** Sons courts, chargés une fois au démarrage. */
class SoundPlayer(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val ids = Feedback.entries.associateWith { pool.load(context, it.sound, 1) }

    fun play(feedback: Feedback) {
        ids[feedback]?.let { pool.play(it, 1f, 1f, 1, 0, 1f) }
    }

    fun release() = pool.release()
}

/**
 * Vibrations commandées directement au vibreur (permission VIBRATE, accordée d'office) : elles ne
 * dépendent pas du « retour tactile » d'Android, dont les effets sont très discrets sur Samsung.
 */
class HapticPlayer(context: Context) {
    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }

    /** Motif de chaque événement : durées (ms, pause puis vibration…) et forces (0-255). */
    private fun pattern(feedback: Feedback): Pair<LongArray, IntArray> = when (feedback) {
        Feedback.SELECT, Feedback.TO_BAR, Feedback.UNDO -> longArrayOf(0, 18) to intArrayOf(0, 110)
        Feedback.MATCH -> longArrayOf(0, 35) to intArrayOf(0, 200)
        Feedback.HINT, Feedback.SHUFFLE -> longArrayOf(0, 30) to intArrayOf(0, 150)
        Feedback.TRIPLE -> longArrayOf(0, 30, 50, 30) to intArrayOf(0, 200, 0, 200)
        Feedback.BLOCKED -> longArrayOf(0, 40, 60, 40) to intArrayOf(0, 255, 0, 255)
        Feedback.LOSE -> longArrayOf(0, 120, 80, 200) to intArrayOf(0, 180, 0, 230)
        Feedback.WIN -> longArrayOf(0, 50, 60, 50, 60, 160) to intArrayOf(0, 180, 0, 200, 0, 255)
    }

    fun play(feedback: Feedback) {
        val vibrator = vibrator?.takeIf { it.hasVibrator() } ?: return
        val (timings, amplitudes) = pattern(feedback)
        val effect = if (vibrator.hasAmplitudeControl()) {
            VibrationEffect.createWaveform(timings, amplitudes, -1)
        } else {
            VibrationEffect.createWaveform(timings, -1)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build())
        }
    }

    fun cancel() = vibrator?.cancel()
}
