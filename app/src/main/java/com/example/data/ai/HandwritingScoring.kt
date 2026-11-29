package com.example.data.ai

import java.util.Locale
import kotlin.math.roundToInt

/**
 * Honest Ink & Stroke grading rules.
 *
 * An on-device handwriting recognizer reads the drawing WITHOUT being told the target and returns
 * its guesses, best first. The score depends on where the target lands in that list, so a drawing
 * only passes if it actually reads as the character.
 */
object HandwritingScoring {

    /** Folds case and spacing only. Accents are kept: "a" is not "á". */
    fun normalize(text: String): String =
        text.lowercase(Locale.ROOT).filterNot { it.isWhitespace() }

    /** Position of [target] among [candidates] (0 = top guess), or -1 if it isn't there. */
    fun rankOf(candidates: List<String>, target: String): Int {
        val wanted = normalize(target)
        return candidates.take(10).indexOfFirst { normalize(it) == wanted }
    }

    /**
     * 95 / 82 / 72 for the top three guesses (all pass at [CALLIGRAPHY_PASS_SCORE]);
     * 58 for 4th–5th ("almost", fails). Otherwise a fail: words get partial credit for how close
     * the top guess is, capped well below the pass mark; single characters get 15.
     */
    fun score(candidates: List<String>, target: String): Int {
        return when (val rank = rankOf(candidates, target)) {
            0 -> 95
            1 -> 82
            2 -> 72
            3, 4 -> 58
            -1 -> {
                val top = candidates.firstOrNull() ?: return 0
                if (normalize(target).length <= 1) 15
                else (SpeechScoring.similarity(normalize(top), normalize(target)) * 55).roundToInt().coerceIn(0, 55)
            }
            else -> 45
        }
    }

    fun evaluation(candidates: List<String>, target: String, strokeHint: String): CalligraphyEvaluation {
        val score = score(candidates, target)
        val rank = rankOf(candidates, target)
        val other = candidates.firstOrNull { normalize(it) != normalize(target) }
        val t = "“$target”"
        val o = other?.let { "“$it”" }
        val (feedback, tip) = when {
            candidates.isEmpty() ->
                "The handwriting reader couldn't read this drawing." to
                    "Write a little larger and use the whole pad: $strokeHint"
            rank == 0 ->
                "Clearly reads as $t — it was the handwriting reader's top match." to
                    "Keep refining balance and proportions: $strokeHint"
            rank in 1..2 ->
                "Reads as $t, though ${o ?: "another character"} was a closer match." to
                    "Tidy the parts that look like ${o ?: "something else"}: $strokeHint"
            rank in 3..9 ->
                "Almost — $t was only guess #${rank + 1}; it reads more like ${o ?: "something else"}." to
                    "Turn on Guide and match each part: $strokeHint"
            else ->
                "This doesn't read as $t yet${o?.let { " — it looks more like $it" } ?: ""}." to
                    "Turn on Guide and trace each part: $strokeHint"
        }
        return CalligraphyEvaluation(
            score = score,
            isPass = score >= CALLIGRAPHY_PASS_SCORE,
            strokeFeedback = feedback,
            improvementTip = tip
        )
    }
}
