package com.example.data.feedback

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.URLDecoder

class GoogleFormsFeedbackClientTest {

    private fun validSubmission() = TesterFeedbackSubmission(
        name = "Alex",
        phoneModel = "OPPO CPH2481",
        androidVersion = "Android 14",
        practicedLanguages = setOf("Japanese", "Spanish"),
        triedAppParts = setOf("LexiMatch Cards", "Story Café"),
        overallRating = 5,
        sawVerificationError = VerificationErrorAnswer.NO,
        hadCrashOrFreeze = CrashFreezeAnswer.NO,
        bugsDescription = "No bugs found — worked smoothly",
        likedMost = "Tactile cards and Story Café dialogues",
        improveNext = "More intermediate stories",
        recommendScore = 9,
        requestedLanguages = setOf("Korean", "Filipino / Tagalog"),
        requestedImprovements = setOf("More Story Café conversations", "Daily \"word of the day\" reminder")
    )

    @Test
    fun buildFormBody_encodes_all_14_google_form_entries_and_multi_checkbox_values() {
        val body = GoogleFormsFeedbackClient.buildFormBody(validSubmission())
        val pairs = body.split("&").map { segment ->
            val (k, v) = segment.split("=", limit = 2)
            URLDecoder.decode(k, "UTF-8") to URLDecoder.decode(v, "UTF-8")
        }

        fun valuesOf(key: String): List<String> = pairs.filter { it.first == key }.map { it.second }

        assertEquals(listOf("Alex"), valuesOf("entry.1557182462"))
        assertEquals(listOf("OPPO CPH2481"), valuesOf("entry.605291009"))
        assertEquals(listOf("Android 14"), valuesOf("entry.1748163549"))
        assertEquals(setOf("Japanese", "Spanish"), valuesOf("entry.1034907311").toSet())
        assertEquals(setOf("LexiMatch Cards", "Story Café"), valuesOf("entry.1477104987").toSet())
        assertEquals(listOf("5"), valuesOf("entry.204150758"))
        assertEquals(listOf("No"), valuesOf("entry.1394009808"))
        assertEquals(listOf("No"), valuesOf("entry.1945177148"))
        assertEquals(listOf("No bugs found — worked smoothly"), valuesOf("entry.688448239"))
        assertEquals(listOf("Tactile cards and Story Café dialogues"), valuesOf("entry.888962016"))
        assertEquals(listOf("More intermediate stories"), valuesOf("entry.50559661"))
        assertEquals(listOf("9"), valuesOf("entry.1532200263"))
        assertEquals(setOf("Korean", "Filipino / Tagalog"), valuesOf("entry.1970775410").toSet())
        assertEquals(
            setOf("More Story Café conversations", "Daily \"word of the day\" reminder"),
            valuesOf("entry.1963683084").toSet()
        )
        assertEquals(listOf("1"), valuesOf("fvv"))
        assertEquals(listOf("0"), valuesOf("pageHistory"))
    }

    @Test
    fun buildFormBody_omits_optional_name_when_blank() {
        val body = GoogleFormsFeedbackClient.buildFormBody(validSubmission().copy(name = "   "))
        assertFalse(body.contains("entry.1557182462="))
    }

    @Test
    fun validate_rejects_missing_required_fields() {
        assertTrue(validSubmission().validate().isEmpty())

        val invalid = validSubmission().copy(
            phoneModel = " ",
            practicedLanguages = emptySet(),
            overallRating = 0,
            recommendScore = -1,
            bugsDescription = "",
            requestedLanguages = emptySet()
        )
        val errors = invalid.validate()
        assertTrue("Expected validation errors for missing required fields", errors.size >= 5)
    }

    @Test
    fun detectAndroidVersionOption_maps_sdk_levels_to_exact_form_dropdown_options() {
        assertEquals("Android 16", detectAndroidVersionOption(36))
        assertEquals("Android 15", detectAndroidVersionOption(35))
        assertEquals("Android 14", detectAndroidVersionOption(34))
        assertEquals("Android 13", detectAndroidVersionOption(33))
        assertEquals("Android 12", detectAndroidVersionOption(32))
        assertEquals("Android 12", detectAndroidVersionOption(31))
        assertEquals("Android 11", detectAndroidVersionOption(30))
        assertEquals("Android 10 or older", detectAndroidVersionOption(29))
        assertEquals("Android 10 or older", detectAndroidVersionOption(24))
    }

    @Test
    fun detectPhoneModel_avoids_duplicate_manufacturer_prefix() {
        assertEquals("Samsung Galaxy A54", detectPhoneModel("samsung", "Galaxy A54"))
        assertEquals("Google Pixel 7", detectPhoneModel("Google", "Google Pixel 7"))
        assertEquals("OPPO CPH2481", detectPhoneModel("OPPO", "CPH2481"))
        assertEquals("Android device", detectPhoneModel("", ""))
    }

    @Test
    fun submit_posts_to_formResponse_and_returns_success_on_200() = runTest {
        var capturedUrl: String? = null
        var capturedBody: String? = null
        val transport = FormHttpTransport { url, body ->
            capturedUrl = url
            capturedBody = body
            200
        }
        val client = GoogleFormsFeedbackClient(transport = transport)

        val result = client.submit(validSubmission())

        assertTrue(result.isSuccess)
        assertEquals(GoogleFormsSchema.FORM_RESPONSE_URL, capturedUrl)
        assertTrue(capturedBody!!.contains("entry.204150758=5"))
    }

    @Test
    fun submit_returns_failure_on_400_or_network_error_without_throwing() = runTest {
        val rejectedClient = GoogleFormsFeedbackClient(transport = FormHttpTransport { _, _ -> 400 })
        val rejected = rejectedClient.submit(validSubmission())
        assertTrue(rejected.isFailure)

        val offlineClient = GoogleFormsFeedbackClient(
            transport = FormHttpTransport { _, _ -> throw IOException("No internet") }
        )
        val offline = offlineClient.submit(validSubmission())
        assertTrue(offline.isFailure)
    }
}
