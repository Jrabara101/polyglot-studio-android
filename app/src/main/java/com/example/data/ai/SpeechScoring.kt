package com.example.data.ai

import java.text.Normalizer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Honest pronunciation scoring, done on the phone.
 *
 * The AI only transcribes — it is never told the target phrase, so it cannot "hear" what the
 * learner was supposed to say. The score is the similarity between what was heard and the target,
 * and a silent recording scores 0 without being sent anywhere.
 */
object SpeechScoring {

    private const val WAV_HEADER_BYTES = 44
    private const val FRAME_SAMPLES = 320 // 20 ms at 16 kHz
    /** Frame loudness (RMS of 16-bit samples) that counts as "someone is making sound". */
    internal const val VOICED_RMS_THRESHOLD = 500.0
    /** At least this many loud frames (~200 ms) before a recording counts as speech. */
    internal const val MIN_VOICED_FRAMES = 10

    const val NO_SPEECH_TRANSCRIPT = "(no speech heard)"

    /** True when a 16-bit mono PCM WAV has less than ~200 ms of sound above room noise. */
    fun isSilent(wavBytes: ByteArray): Boolean {
        if (wavBytes.size <= WAV_HEADER_BYTES + 1) return true
        var voicedFrames = 0
        var i = WAV_HEADER_BYTES
        val end = wavBytes.size - 1
        while (i < end) {
            var sumSquares = 0.0
            var count = 0
            while (count < FRAME_SAMPLES && i < end) {
                val sample = ((wavBytes[i + 1].toInt() shl 8) or (wavBytes[i].toInt() and 0xFF)).toShort().toInt()
                sumSquares += sample.toDouble() * sample
                count++
                i += 2
            }
            if (count > 0 && sqrt(sumSquares / count) >= VOICED_RMS_THRESHOLD) {
                voicedFrames++
                if (voicedFrames >= MIN_VOICED_FRAMES) return false
            }
        }
        return true
    }

    /**
     * Folds text so only the sounds matter: lowercase, accents and long-vowel marks removed,
     * punctuation and spaces dropped. Japanese romaji long vowels ("ou", "oo", "uu", "ō") are
     * collapsed so "benkyou", "benkyō" and "benkyo" compare equal.
     */
    fun normalize(text: String, romaji: Boolean = false): String {
        // Drop Latin accents only (é → e, ō → o); Japanese voicing marks (が) must survive.
        val stripped = Normalizer.normalize(
            Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("[\\u0300-\\u036f]"), ""),
            Normalizer.Form.NFC
        )
        val kept = stripped.filter { it.isLetterOrDigit() }
        if (!romaji) return kept
        return kept
            .replace("ou", "o")
            .replace("oo", "o")
            .replace("uu", "u")
            .replace("aa", "a")
            .replace("ii", "i")
            .replace("ee", "e")
    }

    /** 1.0 = identical, 0.0 = nothing in common (normalized Levenshtein distance). */
    fun similarity(a: String, b: String): Double {
        if (a.isEmpty() && b.isEmpty()) return 1.0
        if (a.isEmpty() || b.isEmpty()) return 0.0
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = min(min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            val t = prev; prev = cur; cur = t
        }
        return 1.0 - prev[b.length].toDouble() / max(a.length, b.length)
    }

    /**
     * Scores 0–100. Japanese is compared by romaji against the phrase's reading (so kanji vs kana
     * spelling doesn't matter), falling back to the written form; other languages compare text.
     */
    fun score(
        heardText: String,
        heardRomaji: String?,
        expectedPhrase: String,
        expectedReading: String?,
        isJapanese: Boolean
    ): Int {
        val candidates = mutableListOf(similarity(normalize(heardText), normalize(expectedPhrase)))
        if (isJapanese && !heardRomaji.isNullOrBlank() && !expectedReading.isNullOrBlank()) {
            candidates += similarity(normalize(heardRomaji, romaji = true), normalize(expectedReading, romaji = true))
        }
        return (candidates.max() * 100).roundToInt().coerceIn(0, 100)
    }

    fun noSpeech(): VoiceEvaluation = VoiceEvaluation(
        transcript = NO_SPEECH_TRANSCRIPT,
        accuracyScore = 0,
        feedback = "I didn't hear any speech.",
        phoneticTip = "Speak close to the mic and keep talking until you tap Grade."
    )

    /** Builds the learner-facing result from the measured score. */
    fun evaluation(transcript: String, score: Int, expectedPhrase: String): VoiceEvaluation {
        val (feedback, tip) = when {
            score >= 85 -> "Great match!" to "Keep the same rhythm and pitch."
            score >= 60 -> "Close — some sounds differed from \"$expectedPhrase\"." to
                "Tap Slow, listen for the sounds that differ, then try again."
            else -> "That didn't match \"$expectedPhrase\" yet." to
                "Listen to Normal and Slow first, then say the whole phrase clearly."
        }
        return VoiceEvaluation(transcript = transcript, accuracyScore = score, feedback = feedback, phoneticTip = tip)
    }
}
