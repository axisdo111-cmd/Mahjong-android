package fr.daniel.mahjong.ui.game

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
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

/** Vibration courte adaptée à l'événement (retour haptique du système, sans permission). */
fun View.vibrate(feedback: Feedback) {
    val modern = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
    val constant = when (feedback) {
        Feedback.SELECT, Feedback.TO_BAR, Feedback.UNDO -> HapticFeedbackConstants.CLOCK_TICK
        Feedback.MATCH, Feedback.TRIPLE, Feedback.HINT, Feedback.SHUFFLE ->
            if (modern) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
        Feedback.BLOCKED, Feedback.LOSE ->
            if (modern) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
        Feedback.WIN -> HapticFeedbackConstants.LONG_PRESS
    }
    performHapticFeedback(constant)
}
