package com.example.data.content

import androidx.test.core.app.ApplicationProvider
import com.example.data.model.DifficultyLevel
import com.example.data.model.TargetLanguage
import com.example.ui.games.speechText
import com.example.ui.speech.speechExampleText
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Temporary report (Wave 4.4): built-in phrases that have no bundled Kokoro clip. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AudioCoverageReportTest {

    @Test fun report() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        Lexicon.init(ctx)
        StoryCatalog.init(ctx)
        val out = StringBuilder()
        val json = org.json.JSONArray()
        for (lang in TargetLanguage.entries) {
            val phrases = linkedMapOf<String, String>() // text -> "where|id"
            for (d in DifficultyLevel.entries) {
                CuratedContent.cardPairs(lang, d).forEach { phrases.putIfAbsent(it.targetText, "cards|${it.id}") }
                CuratedContent.calligraphyItems(lang, d).forEach { phrases.putIfAbsent(it.speechText(lang), "ink|${it.id}") }
                CuratedContent.quizQuestions(lang, d).forEach { q ->
                    phrases.putIfAbsent(q.targetSnippet.replace("___", q.options.getOrElse(q.correctIndex) { "" }), "quiz|${q.id}")
                }
                CuratedContent.voiceChallenges(lang, d).forEach { phrases.putIfAbsent(it.targetPhrase, "voice|${it.id}") }
            }
            CuratedContent.phonemesFor(lang).forEach { phrases.putIfAbsent(it.speechExampleText(), "speech-guide|${it.id}") }
            val missing = phrases.filter { (text, _) ->
                Lexicon.audioAssetFor(lang, text) == null && StoryCatalog.audioAssetFor(lang, text) == null
            }
            out.appendLine("== ${lang.code}: ${phrases.size - missing.size}/${phrases.size} covered")
            missing.forEach { (text, tag) -> json.put(org.json.JSONObject().put("lang", lang.code).put("where", tag.substringBefore("|")).put("id", tag.substringAfter("|")).put("text", text)) }
            missing.entries.groupBy({ it.value.substringBefore("|") }, { it.key }).forEach { (where, texts) ->
                out.appendLine("  MISSING $where (${texts.size}): ${texts.joinToString(" | ")}")
            }
        }
        java.io.File("build/audio-coverage-missing.json").writeText(json.toString(1))
        println("AUDIO_COVERAGE_REPORT\n$out")
    }
}
