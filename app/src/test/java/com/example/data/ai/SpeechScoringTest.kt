package com.example.data.ai

import java.io.IOException
import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechScoringTest {

    /** 16 kHz mono PCM16 WAV: [loudMs] of a loud tone, the rest near-silent. */
    private fun wav(totalMs: Int, loudMs: Int, quietAmplitude: Int = 60): ByteArray {
        val samples = totalMs * 16
        val loudSamples = loudMs * 16
        val out = ByteArray(44 + samples * 2)
        for (n in 0 until samples) {
            val amp = if (n < loudSamples) 8000 else quietAmplitude
            val v = if (n % 2 == 0) amp else -amp
            out[44 + 2 * n] = (v and 0xFF).toByte()
            out[44 + 2 * n + 1] = (v shr 8).toByte()
        }
        return out
    }

    @Test fun silentRecording_isSilent() = assertTrue(SpeechScoring.isSilent(wav(3000, 0)))

    @Test fun shortClick_isStillSilent() = assertTrue(SpeechScoring.isSilent(wav(3000, 100)))

    @Test fun realSpeechLength_isNotSilent() = assertFalse(SpeechScoring.isSilent(wav(3000, 600)))

    @Test fun emptyOrHeaderOnly_isSilent() {
        assertTrue(SpeechScoring.isSilent(ByteArray(0)))
        assertTrue(SpeechScoring.isSilent(ByteArray(44)))
    }

    @Test fun noSpeech_scoresZero() {
        val e = SpeechScoring.noSpeech()
        assertEquals(0, e.accuracyScore)
        assertEquals(SpeechScoring.NO_SPEECH_TRANSCRIPT, e.transcript)
    }

    @Test fun exactSpanish_ignoringAccentsAndPunctuation_is100() =
        assertEquals(100, SpeechScoring.score("buenos dias como estas", null, "Buenos días, ¿cómo estás?", null, false))

    @Test fun differentPhrase_scoresLow() {
        val s = SpeechScoring.score("hola", null, "Una mesa para dos, por favor", null, false)
        assertTrue("score was $s", s < 30)
    }

    @Test fun japaneseKanjiVsKana_matchesByRomaji() {
        // Transcribed with kana, target written with kanji: romaji vs reading decides.
        val s = SpeechScoring.score("えきはどこですか", "eki wa doko desu ka", "駅はどこですか", "E-ki wa do-ko de-su ka", true)
        assertEquals(100, s)
    }

    @Test fun japaneseLongVowelSpellings_compareEqual() =
        assertEquals(100, SpeechScoring.score("おはよう", "ohayō", "おはようございます".take(4), "O-ha-you", true))

    @Test fun japaneseVoicingMarks_areKept() {
        // が vs か must count as a difference, not be stripped away.
        assertTrue(SpeechScoring.similarity(SpeechScoring.normalize("がき"), SpeechScoring.normalize("かき")) < 1.0)
    }

    @Test fun wrongJapaneseWord_scoresLow() {
        val s = SpeechScoring.score("さようなら", "sayounara", "ありがとう", "a-ri-ga-tou", true)
        assertTrue("score was $s", s < 40)
    }

    @Test fun feedbackBands() {
        assertEquals("Great match!", SpeechScoring.evaluation("x", 90, "y").feedback)
        assertTrue(SpeechScoring.evaluation("x", 70, "y").feedback.startsWith("Close"))
        assertTrue(SpeechScoring.evaluation("x", 20, "y").feedback.startsWith("That didn't match"))
    }

    @Test fun failureMessages_nameTheRealCause() {
        val appCheck = IllegalStateException("wrap", RuntimeException("Firebase App Check token is invalid."))
        assertTrue(aiFailureMessage("Lumi", appCheck).contains("couldn't verify this copy of the app"))

        assertTrue(aiFailureMessage("Lumi", RuntimeException("HTTP 429 RESOURCE_EXHAUSTED")).contains("AI limit"))
        assertTrue(aiFailureMessage("Lumi", IOException("x", UnknownHostException("host"))).contains("internet connection"))
        assertEquals("Lumi is busy right now. Please try again in a moment.", aiFailureMessage("Lumi", RuntimeException("503")))
        // A number that merely contains 429 is not a rate limit.
        assertTrue(aiFailureMessage("Lumi", RuntimeException("id 14290")).contains("busy"))
    }

    @Test fun gradingMessage_keepsSkipHint() {
        assertEquals(
            "Grading is busy right now. Please try again in a moment, or tap Skip.",
            GradingUnavailableException(RuntimeException("timeout")).message
        )
        assertTrue(GradingUnavailableException(RuntimeException("App Check")).message!!.endsWith("You can tap Skip."))
    }
}
