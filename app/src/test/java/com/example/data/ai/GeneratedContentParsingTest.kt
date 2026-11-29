package com.example.data.ai

import com.example.data.model.TargetLanguage
import com.example.ui.games.expectedStrokeCount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Gemini's "Fresh AI Set" rounds for Ink & Stroke Studio and Echo Voice Arena. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GeneratedContentParsingTest {

    @Test
    fun `writing prompts lose any stroke count gemini adds`() {
        val raw = """{"prompts":[
            {"character":"森","phonetic":"mori","meaning":"Forest","strokeHint":"12 strokes: three trees"},
            {"character":"林","phonetic":"hayashi","meaning":"Woods","strokeHint":"Two trees side by side"}
        ]}"""
        val items = parseGeneratedCalligraphyPrompts(raw, TargetLanguage.JAPANESE)
        assertEquals(listOf("森", "林"), items.map { it.character })
        assertEquals("Three trees", items[0].strokeHint)
        items.forEach { assertNull(it.expectedStrokeCount()) }
    }

    @Test
    fun `japanese writing prompts must be a single character`() {
        val raw = """{"prompts":[
            {"character":"日本","phonetic":"nihon","meaning":"Japan","strokeHint":"x"},
            {"character":"海","phonetic":"umi","meaning":"Sea","strokeHint":"Water radical first"},
            {"character":"海","phonetic":"umi","meaning":"Sea","strokeHint":"duplicate"}
        ]}"""
        assertEquals(listOf("海"), parseGeneratedCalligraphyPrompts(raw, TargetLanguage.JAPANESE).map { it.character })
    }

    @Test
    fun `spanish writing prompts may be short words`() {
        val raw = """{"prompts":[{"character":"Corazón","phonetic":"koh-rah-SOHN","meaning":"Heart","strokeHint":""}]}"""
        val item = parseGeneratedCalligraphyPrompts(raw, TargetLanguage.SPANISH).single()
        assertEquals("Corazón", item.character)
        assertEquals("Copy the shape slowly and keep it centered on the pad.", item.strokeHint)
    }

    @Test(expected = IllegalStateException::class)
    fun `an empty writing round throws so the backup model is tried`() {
        parseGeneratedCalligraphyPrompts("""{"prompts":[{"character":"","phonetic":"","meaning":"","strokeHint":""}]}""", TargetLanguage.FRENCH)
    }

    @Test
    fun `voice phrases skip blanks and repeats`() {
        val raw = """{"phrases":[
            {"phrase":"Bonjour !","phonetic":"bohn-ZHOOR","english":"Hello!","modeHint":""},
            {"phrase":"Bonjour !","phonetic":"bohn-ZHOOR","english":"Hello!","modeHint":"x"},
            {"phrase":"","phonetic":"x","english":"x","modeHint":"x"}
        ]}"""
        val items = parseGeneratedVoiceChallenges(raw, TargetLanguage.FRENCH)
        assertEquals(1, items.size)
        assertEquals("Listen & repeat cleanly", items[0].modeHint)
        assertEquals(true, items[0].id.startsWith("ai_french_v_"))
    }

    @Test(expected = IllegalStateException::class)
    fun `an empty voice round throws so the backup model is tried`() {
        parseGeneratedVoiceChallenges("""{"phrases":[]}""", TargetLanguage.SPANISH)
    }
}
