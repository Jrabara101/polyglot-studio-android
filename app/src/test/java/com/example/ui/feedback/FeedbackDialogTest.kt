package com.example.ui.feedback

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.data.feedback.CrashFreezeAnswer
import com.example.data.feedback.GoogleFormsSchema
import com.example.data.feedback.TesterFeedbackSubmission
import com.example.data.feedback.VerificationErrorAnswer
import com.example.data.model.TargetLanguage
import com.example.ui.theme.PolyglotStudioTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class FeedbackDialogTest {

    @get:Rule
    val compose = createComposeRule()

    private fun samplePrefill(completedFeature: String? = "LexiMatch Cards") = FeedbackPrefillContext(
        displayName = "Sam",
        phoneModel = "OPPO CPH2481",
        androidVersion = "Android 14",
        practicedLanguages = setOf("Japanese"),
        triedAppParts = setOf(GoogleFormsSchema.PART_CARDS),
        completedFeatureTitle = completedFeature
    )

    @Test
    fun guides_user_through_4_steps_with_validation_and_submits_all_fields() {
        var captured: TesterFeedbackSubmission? = null
        var dismissed = false

        compose.setContent {
            PolyglotStudioTheme(activeLanguage = TargetLanguage.JAPANESE, darkTheme = false) {
                FeedbackDialog(
                    prefill = samplePrefill(),
                    onSubmit = { submission ->
                        captured = submission
                        Result.success(Unit)
                    },
                    onOpenInBrowser = {},
                    onDismiss = { dismissed = true }
                )
            }
        }

        // Celebratory context pill when opened after completing a core feature
        compose.onNodeWithText("LexiMatch Cards", substring = true).assertIsDisplayed()

        // Step 1: Next disabled until star rating + NPS chosen
        compose.onNodeWithTag("feedback_next").assertIsNotEnabled()
        compose.onNodeWithTag("feedback_star_5").performScrollTo().performClick()
        compose.onNodeWithTag("feedback_next").assertIsNotEnabled()
        compose.onNodeWithTag("feedback_nps_9").performScrollTo().performClick()
        compose.onNodeWithTag("feedback_next").assertIsEnabled().performClick()
        compose.waitForIdle()

        // Step 2: Health check
        compose.onNodeWithTag("feedback_next").assertIsNotEnabled()
        compose.onNodeWithTag("feedback_verify_no").performScrollTo().performClick()
        compose.onNodeWithTag("feedback_crash_no").performScrollTo().performClick()
        compose.onNodeWithTag("feedback_bugs_quick_0").performScrollTo().performClick()
        compose.onNodeWithTag("feedback_next").assertIsEnabled().performClick()
        compose.waitForIdle()

        // Step 3: Your thoughts
        compose.onNodeWithTag("feedback_next").assertIsNotEnabled()
        compose.onNodeWithTag("feedback_liked_input").performScrollTo().performTextInput("Love the tactile cards!")
        compose.onNodeWithTag("feedback_improve_input").performScrollTo().performTextInput("Add spaced repetition")
        compose.onNodeWithTag("feedback_next").assertIsEnabled().performClick()
        compose.waitForIdle()

        // Step 4: Roadmap & submit
        compose.onNodeWithTag("feedback_submit").assertIsNotEnabled()
        compose.onNodeWithTag("feedback_lang_opt_0").performScrollTo().performClick() // Korean
        compose.onNodeWithTag("feedback_imp_opt_1").performScrollTo().performClick() // Offline mode for all games
        compose.onNodeWithTag("feedback_submit").assertIsEnabled().performClick()
        compose.waitForIdle()

        val submitted = captured
        assertNotNull("Expected submission callback to fire", submitted)
        assertEquals("Sam", submitted!!.name)
        assertEquals("OPPO CPH2481", submitted.phoneModel)
        assertEquals("Android 14", submitted.androidVersion)
        assertEquals(setOf("Japanese"), submitted.practicedLanguages)
        assertEquals(setOf(GoogleFormsSchema.PART_CARDS), submitted.triedAppParts)
        assertEquals(5, submitted.overallRating)
        assertEquals(9, submitted.recommendScore)
        assertEquals(VerificationErrorAnswer.NO, submitted.sawVerificationError)
        assertEquals(CrashFreezeAnswer.NO, submitted.hadCrashOrFreeze)
        assertTrue(submitted.bugsDescription.isNotBlank())
        assertEquals("Love the tactile cards!", submitted.likedMost)
        assertEquals("Add spaced repetition", submitted.improveNext)
        assertEquals(setOf("Korean"), submitted.requestedLanguages)
        assertEquals(setOf("Offline mode for all games"), submitted.requestedImprovements)

        // Celebration done state
        compose.onNodeWithTag("feedback_done").assertIsDisplayed().performClick()
        assertTrue(dismissed)
    }

    @Test
    fun allows_editing_autofilled_details_and_recovers_from_submit_failure() {
        var shouldFail = true
        var browserOpened = false
        var captured: TesterFeedbackSubmission? = null

        compose.setContent {
            PolyglotStudioTheme(activeLanguage = TargetLanguage.FRENCH, darkTheme = true) {
                FeedbackDialog(
                    prefill = samplePrefill(completedFeature = null),
                    onSubmit = { submission ->
                        if (shouldFail) {
                            Result.failure(IOException("Offline"))
                        } else {
                            captured = submission
                            Result.success(Unit)
                        }
                    },
                    onOpenInBrowser = { browserOpened = true },
                    onDismiss = {}
                )
            }
        }

        // Complete steps 1..3 rapidly using quick chips
        compose.onNodeWithTag("feedback_star_4").performScrollTo().performClick()
        compose.onNodeWithTag("feedback_nps_8").performScrollTo().performClick()
        compose.onNodeWithTag("feedback_next").performClick()

        compose.onNodeWithTag("feedback_verify_no_ai").performScrollTo().performClick()
        compose.onNodeWithTag("feedback_crash_yes").performScrollTo().performClick()
        compose.onNodeWithTag("feedback_bugs_quick_1").performScrollTo().performClick()
        compose.onNodeWithTag("feedback_next").performClick()

        compose.onNodeWithTag("feedback_liked_quick_0").performScrollTo().performClick()
        compose.onNodeWithTag("feedback_improve_quick_0").performScrollTo().performClick()
        compose.onNodeWithTag("feedback_next").performClick()

        // Step 4: select wishlist items + edit auto-filled details
        compose.onNodeWithTag("feedback_lang_opt_5").performScrollTo().performClick() // Filipino / Tagalog
        compose.onNodeWithTag("feedback_imp_opt_0").performScrollTo().performClick()
        compose.onNodeWithTag("feedback_details_toggle").performScrollTo().performClick()
        compose.onNodeWithTag("feedback_phone_input").performScrollTo().performTextClearance()
        compose.onNodeWithTag("feedback_phone_input").performTextInput("Pixel 8")

        // First submit fails -> shows error and browser fallback
        compose.onNodeWithTag("feedback_submit").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("feedback_error").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("feedback_open_browser").performScrollTo().performClick()
        assertTrue(browserOpened)

        // Retry succeeds with edited phone model
        shouldFail = false
        compose.onNodeWithTag("feedback_submit").performClick()
        compose.waitForIdle()

        assertEquals("Pixel 8", captured?.phoneModel)
        assertEquals(VerificationErrorAnswer.DID_NOT_USE_AI, captured?.sawVerificationError)
        assertEquals(CrashFreezeAnswer.YES, captured?.hadCrashOrFreeze)
        compose.onNodeWithTag("feedback_done").assertIsDisplayed()
    }
}
