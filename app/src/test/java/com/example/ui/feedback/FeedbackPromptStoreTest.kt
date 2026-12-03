package com.example.ui.feedback

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.feedback.GoogleFormsSchema
import com.example.data.model.GameType
import com.example.data.model.TargetLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FeedbackPromptStoreTest {

    private lateinit var store: FeedbackPromptStore

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("polyglot_feedback_prompt", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        store = FeedbackPromptStore(context)
    }

    @Test
    fun auto_prompts_once_after_first_feature_and_stops_after_prompted_or_submitted() {
        assertTrue(store.shouldAutoPromptAfterFeature("user_a"))

        store.markPrompted("user_a")
        assertFalse(store.shouldAutoPromptAfterFeature("user_a"))

        // Independent per user account
        assertTrue(store.shouldAutoPromptAfterFeature("user_b"))
        store.markSubmitted("user_b")
        assertFalse(store.shouldAutoPromptAfterFeature("user_b"))
        assertTrue(store.hasSubmitted("user_b"))
    }

    @Test
    fun tracks_tried_app_parts_and_practiced_languages_mapped_to_form_labels() {
        store.recordGameTried("user_a", GameType.CARDS)
        store.recordGameTried("user_a", GameType.STORY)
        store.recordAppPartTried("user_a", GoogleFormsSchema.PART_SPEECH_GUIDE)
        store.recordLanguagePracticed("user_a", TargetLanguage.JAPANESE)
        store.recordLanguagePracticed("user_a", TargetLanguage.FRENCH)

        assertEquals(
            setOf(
                GoogleFormsSchema.PART_CARDS,
                GoogleFormsSchema.PART_STORY,
                GoogleFormsSchema.PART_SPEECH_GUIDE
            ),
            store.triedParts("user_a")
        )
        assertEquals(
            setOf("Japanese", "French"),
            store.practicedLanguages("user_a")
        )
    }
}
