package com.example.data.content

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.DifficultyLevel
import com.example.data.model.TargetLanguage
import com.example.ui.games.expectedStrokeCount
import com.example.ui.games.speechText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CuratedCatalogTest {

    private val levelSizes = mapOf(
        DifficultyLevel.BEGINNER to 34,
        DifficultyLevel.INTERMEDIATE to 33,
        DifficultyLevel.ADVANCED to 33
    )

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        CuratedCatalog.resetForTest()
        CuratedCatalog.init(context)
        Lexicon.init(context)
    }

    @Test
    fun `every game has 100 items per language split 34-33-33`() {
        for (language in TargetLanguage.entries) for ((level, size) in levelSizes) {
            val where = "${language.code}/${level.code}"
            assertEquals("calligraphy $where", size, CuratedCatalog.calligraphy(language, level).size)
            assertEquals("quiz $where", size, CuratedCatalog.quiz(language, level).size)
            assertEquals("voice $where", size, CuratedCatalog.voice(language, level).size)
        }
    }

    @Test
    fun `ids are unique and existing ids are kept`() {
        for (language in TargetLanguage.entries) {
            val all = DifficultyLevel.entries.flatMap { level ->
                CuratedCatalog.calligraphy(language, level).map { it.id } +
                    CuratedCatalog.quiz(language, level).map { it.id } +
                    CuratedCatalog.voice(language, level).map { it.id }
            }
            assertEquals("${language.code} duplicate ids", all.size, all.toSet().size)
            for (level in DifficultyLevel.entries) {
                val ids = all.toSet()
                CuratedContent.builtInCalligraphyItems(language, level).forEach { assertTrue(it.id, it.id in ids) }
                CuratedContent.builtInQuizQuestions(language, level).forEach { assertTrue(it.id, it.id in ids) }
                CuratedContent.builtInVoiceChallenges(language, level).forEach { assertTrue(it.id, it.id in ids) }
            }
        }
    }

    @Test
    fun `quiz questions have four distinct options and a valid answer`() {
        for (language in TargetLanguage.entries) for (level in DifficultyLevel.entries) {
            for (q in CuratedCatalog.quiz(language, level)) {
                assertEquals(q.id, 4, q.options.toSet().size)
                assertTrue(q.id, q.correctIndex in q.options.indices)
                assertTrue(q.id, q.prompt.isNotBlank() && q.grammarRule.isNotBlank())
            }
        }
    }

    @Test
    fun `japanese writing prompts state their stroke count`() {
        for (level in DifficultyLevel.entries) {
            for (item in CuratedCatalog.calligraphy(TargetLanguage.JAPANESE, level)) {
                assertNotNull("${item.id} '${item.strokeHint}'", item.expectedStrokeCount())
                assertEquals(item.id, 1, item.character.length)
            }
        }
    }

    @Test
    fun `rounds draw a fixed number of items and repeat with the same seed`() {
        val language = TargetLanguage.SPANISH
        val level = DifficultyLevel.INTERMEDIATE
        val a = CuratedContent.calligraphyRound(language, level, Random(7))
        assertEquals(RoundSize.CALLIGRAPHY, a.size)
        assertEquals(a, CuratedContent.calligraphyRound(language, level, Random(7)))
        assertEquals(RoundSize.VOICE, CuratedContent.voiceRound(language, level, Random(7)).size)
        assertEquals(RoundSize.QUIZ, CuratedContent.quizRound(language, level, Random(7)).size)
        assertEquals(a.size, a.map { it.id }.toSet().size)
    }

    @Test
    fun `shuffling quiz options keeps the right answer`() {
        val pool = CuratedCatalog.quiz(TargetLanguage.FRENCH, DifficultyLevel.ADVANCED)
        val seen = mutableSetOf<Int>()
        for ((i, q) in pool.withIndex()) {
            val shuffled = q.withShuffledOptions(Random(i))
            assertEquals(q.options.toSet(), shuffled.options.toSet())
            assertEquals(q.options[q.correctIndex], shuffled.options[shuffled.correctIndex])
            seen += shuffled.correctIndex
        }
        assertEquals("answers should land in every position", setOf(0, 1, 2, 3), seen)
    }

    @Test
    fun `a round never repeats an item and covers the pool over many rounds`() {
        val pool = CuratedCatalog.voice(TargetLanguage.JAPANESE, DifficultyLevel.BEGINNER).map { it.id }.toSet()
        val random = Random(1)
        val played = mutableSetOf<String>()
        repeat(60) { played += CuratedContent.voiceRound(TargetLanguage.JAPANESE, DifficultyLevel.BEGINNER, random).map { it.id } }
        assertEquals(pool, played)
    }

    @Test
    fun `every bundled phrase, character and quiz answer has a Kokoro clip`() {
        val missing = mutableListOf<String>()
        for (language in TargetLanguage.entries) for (level in DifficultyLevel.entries) {
            CuratedCatalog.voice(language, level).forEach {
                if (Lexicon.audioAssetFor(language, it.targetPhrase) == null) missing += "${it.id} '${it.targetPhrase}'"
            }
            CuratedCatalog.calligraphy(language, level).forEach {
                val text = it.speechText(language)
                if (Lexicon.audioAssetFor(language, text) == null) missing += "${it.id} '$text'"
            }
            CuratedCatalog.quiz(language, level).forEach {
                val text = it.targetSnippet.replace("___", it.options[it.correctIndex])
                if (Lexicon.audioAssetFor(language, text) == null) missing += "${it.id} '$text'"
            }
        }
        assertTrue("No clip for:\n" + missing.joinToString("\n"), missing.isEmpty())
    }
}
