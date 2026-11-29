package com.example.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HandwritingScoringTest {

    @Test fun topGuess_passesHigh() {
        val e = HandwritingScoring.evaluation(listOf("夢", "蔑", "夣"), "夢", "13 strokes")
        assertEquals(95, e.score)
        assertTrue(e.isPass)
        assertTrue(e.strokeFeedback.contains("top match"))
    }

    @Test fun secondAndThirdGuess_stillPass() {
        assertTrue(HandwritingScoring.evaluation(listOf("蔑", "夢"), "夢", "").isPass)
        assertTrue(HandwritingScoring.evaluation(listOf("蔑", "夣", "夢"), "夢", "").isPass)
    }

    @Test fun fourthGuess_isAlmostButFails() {
        val e = HandwritingScoring.evaluation(listOf("a", "b", "c", "夢"), "夢", "")
        assertEquals(58, e.score)
        assertFalse(e.isPass)
        assertTrue(e.strokeFeedback.startsWith("Almost"))
    }

    @Test fun halfDrawnKanji_notRecognized_fails() {
        // The 68/100 "Great Form!" case from device testing: top half of 夢 only.
        val e = HandwritingScoring.evaluation(listOf("苗", "茜", "萌"), "夢", "13 strokes")
        assertEquals(15, e.score)
        assertFalse(e.isPass)
        assertTrue(e.strokeFeedback.contains("looks more like “苗”"))
    }

    @Test fun nothingRecognized_scoresZero() {
        val e = HandwritingScoring.evaluation(emptyList(), "あ", "3 strokes")
        assertEquals(0, e.score)
        assertFalse(e.isPass)
    }

    @Test fun accentsMatter_caseDoesNot() {
        assertEquals(0, HandwritingScoring.rankOf(listOf("Mañana"), "mañana"))
        assertEquals(-1, HandwritingScoring.rankOf(listOf("a"), "á"))
    }

    @Test fun nearMissWord_getsPartialCreditBelowPass() {
        val s = HandwritingScoring.score(listOf("Manana"), "Mañana")
        assertTrue("score was $s", s in 30..55)
        assertTrue(s < CALLIGRAPHY_PASS_SCORE)
    }
}
