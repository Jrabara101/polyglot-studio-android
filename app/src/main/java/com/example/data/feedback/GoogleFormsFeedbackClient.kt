package com.example.data.feedback

import android.os.Build
import com.example.data.model.GameType
import com.example.data.model.TargetLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Exact field IDs and option strings from the live Google Form
 * ("Polyglot Studio v1 — Tester Feedback").
 */
object GoogleFormsSchema {
    const val FORM_SHORT_URL = "https://forms.gle/bi8Ls26z8yVNFZF7A"
    const val FORM_RESPONSE_URL =
        "https://docs.google.com/forms/d/e/1FAIpQLSeP5yx1-m8fzHcbB5cVcCvpPCckzcgMOqL0NqcFzDtlxHCpZw/formResponse"

    const val ENTRY_NAME = "entry.1557182462"
    const val ENTRY_PHONE_MODEL = "entry.605291009"
    const val ENTRY_ANDROID_VERSION = "entry.1748163549"
    const val ENTRY_LANGUAGES_PRACTICED = "entry.1034907311"
    const val ENTRY_APP_PARTS_TRIED = "entry.1477104987"
    const val ENTRY_OVERALL_RATING = "entry.204150758"
    const val ENTRY_VERIFICATION_ERROR = "entry.1394009808"
    const val ENTRY_CRASH_OR_FREEZE = "entry.1945177148"
    const val ENTRY_BUGS_DESCRIPTION = "entry.688448239"
    const val ENTRY_LIKED_MOST = "entry.888962016"
    const val ENTRY_IMPROVE_NEXT = "entry.50559661"
    const val ENTRY_RECOMMEND_SCORE = "entry.1532200263"
    const val ENTRY_REQUESTED_LANGUAGES = "entry.1970775410"
    const val ENTRY_REQUESTED_IMPROVEMENTS = "entry.1963683084"

    const val PART_ONBOARDING = "Onboarding / first-time setup"
    const val PART_CARDS = "LexiMatch Cards"
    const val PART_CALLIGRAPHY = "Ink & Stroke Studio"
    const val PART_QUIZ = "Syntax Sprint Quiz"
    const val PART_VOICE = "Echo Voice Arena"
    const val PART_STORY = "Story Café"
    const val PART_SPEECH_GUIDE = "Speech Guide"
    const val PART_LIVE_TUTOR = "Gemini Live Tutor"
    const val PART_PROGRESS = "Progress page (XP, streaks)"

    val ANDROID_VERSION_OPTIONS = listOf(
        "Android 16",
        "Android 15",
        "Android 14",
        "Android 13",
        "Android 12",
        "Android 11",
        "Android 10 or older",
        "Not sure"
    )

    val PRACTICED_LANGUAGE_OPTIONS = listOf(
        "Japanese",
        "Spanish",
        "French"
    )

    val APP_PART_OPTIONS = listOf(
        PART_ONBOARDING,
        PART_CARDS,
        PART_CALLIGRAPHY,
        PART_QUIZ,
        PART_VOICE,
        PART_STORY,
        PART_SPEECH_GUIDE,
        PART_LIVE_TUTOR,
        PART_PROGRESS
    )

    val REQUESTED_LANGUAGE_OPTIONS = listOf(
        "Korean",
        "Mandarin Chinese",
        "German",
        "Italian",
        "Portuguese",
        "Filipino / Tagalog",
        "Vietnamese",
        "Arabic",
        "Other"
    )

    val REQUESTED_IMPROVEMENT_OPTIONS = listOf(
        "More lessons and practice content",
        "Offline mode for all games",
        "Daily \"word of the day\" reminder",
        "Leaderboards / friend challenges",
        "More Story Café conversations",
        "Better pronunciation feedback",
        "Dark mode / theme options",
        "Faster loading",
        "Other"
    )

    fun partForGame(gameType: GameType): String = when (gameType) {
        GameType.CARDS -> PART_CARDS
        GameType.CALLIGRAPHY -> PART_CALLIGRAPHY
        GameType.QUIZ -> PART_QUIZ
        GameType.VOICE -> PART_VOICE
        GameType.STORY -> PART_STORY
    }

    fun languageLabel(language: TargetLanguage): String = language.displayName
}

enum class VerificationErrorAnswer(val formValue: String, val shortLabel: String) {
    NO("No", "No"),
    YES("Yes", "Yes"),
    DID_NOT_USE_AI("I didn't use the AI features", "Didn't use AI")
}

enum class CrashFreezeAnswer(val formValue: String, val shortLabel: String) {
    NO("No", "No, smooth"),
    YES("Yes", "Yes, had an issue")
}

data class TesterFeedbackSubmission(
    val name: String = "",
    val phoneModel: String,
    val androidVersion: String,
    val practicedLanguages: Set<String>,
    val triedAppParts: Set<String>,
    val overallRating: Int,
    val sawVerificationError: VerificationErrorAnswer?,
    val hadCrashOrFreeze: CrashFreezeAnswer?,
    val bugsDescription: String,
    val likedMost: String,
    val improveNext: String,
    val recommendScore: Int,
    val requestedLanguages: Set<String>,
    val requestedImprovements: Set<String>
) {
    fun validate(): List<String> {
        val errors = mutableListOf<String>()
        if (phoneModel.isBlank()) errors += "Phone model is required."
        if (androidVersion !in GoogleFormsSchema.ANDROID_VERSION_OPTIONS) {
            errors += "Select a valid Android version."
        }
        if (practicedLanguages.none { it in GoogleFormsSchema.PRACTICED_LANGUAGE_OPTIONS }) {
            errors += "Pick at least one language you practiced."
        }
        if (triedAppParts.none { it in GoogleFormsSchema.APP_PART_OPTIONS }) {
            errors += "Pick at least one part of the app you tried."
        }
        if (overallRating !in 1..5) errors += "Rate the app from 1 to 5 stars."
        if (sawVerificationError == null) errors += "Answer whether you saw the verification error."
        if (hadCrashOrFreeze == null) errors += "Answer whether the app crashed or froze."
        if (bugsDescription.isBlank()) errors += "Share bug notes (or tap \"No bugs found\")."
        if (likedMost.isBlank()) errors += "Tell us what you liked most."
        if (improveNext.isBlank()) errors += "Tell us what we should improve next."
        if (recommendScore !in 0..10) errors += "Pick a recommendation score from 0 to 10."
        if (requestedLanguages.none { it in GoogleFormsSchema.REQUESTED_LANGUAGE_OPTIONS }) {
            errors += "Pick at least one language to add next."
        }
        if (requestedImprovements.none { it in GoogleFormsSchema.REQUESTED_IMPROVEMENT_OPTIONS }) {
            errors += "Pick at least one improvement you'd like."
        }
        return errors
    }
}

fun detectAndroidVersionOption(sdkInt: Int = Build.VERSION.SDK_INT): String = when {
    sdkInt >= 36 -> "Android 16"
    sdkInt == 35 -> "Android 15"
    sdkInt == 34 -> "Android 14"
    sdkInt == 33 -> "Android 13"
    sdkInt == 32 || sdkInt == 31 -> "Android 12"
    sdkInt == 30 -> "Android 11"
    sdkInt in 1..29 -> "Android 10 or older"
    else -> "Not sure"
}

fun detectPhoneModel(
    manufacturer: String = Build.MANUFACTURER.orEmpty(),
    model: String = Build.MODEL.orEmpty()
): String {
    val cleanManufacturer = manufacturer.trim()
    val cleanModel = model.trim()
    if (cleanManufacturer.isEmpty() && cleanModel.isEmpty()) return "Android device"
    if (cleanManufacturer.isEmpty()) return cleanModel
    if (cleanModel.isEmpty()) return cleanManufacturer
    if (cleanModel.startsWith(cleanManufacturer, ignoreCase = true)) {
        return cleanModel
    }
    val formattedManufacturer = if (cleanManufacturer.all { it.isLowerCase() }) {
        cleanManufacturer.replaceFirstChar { it.titlecase() }
    } else {
        cleanManufacturer
    }
    return "$formattedManufacturer $cleanModel"
}

fun interface FormHttpTransport {
    fun postForm(url: String, encodedBody: String): Int
}

class HttpUrlConnectionFormTransport : FormHttpTransport {
    override fun postForm(url: String, encodedBody: String): Int {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            instanceFollowRedirects = true
            connectTimeout = 12_000
            readTimeout = 12_000
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            setRequestProperty("User-Agent", "PolyglotStudio-Android")
        }
        return try {
            val payload = encodedBody.toByteArray(Charsets.UTF_8)
            connection.setFixedLengthStreamingMode(payload.size)
            connection.outputStream.use { out ->
                out.write(payload)
                out.flush()
            }
            connection.responseCode
        } finally {
            connection.disconnect()
        }
    }
}

class GoogleFormsFeedbackClient(
    private val transport: FormHttpTransport = HttpUrlConnectionFormTransport(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    suspend fun submit(submission: TesterFeedbackSubmission): Result<Unit> {
        val errors = submission.validate()
        if (errors.isNotEmpty()) {
            return Result.failure(IllegalArgumentException(errors.first()))
        }
        val encodedBody = buildFormBody(submission)
        return try {
            val statusCode = withContext(ioDispatcher) {
                transport.postForm(GoogleFormsSchema.FORM_RESPONSE_URL, encodedBody)
            }
            if (statusCode in 200..299) {
                Result.success(Unit)
            } else {
                Result.failure(
                    IllegalStateException("Google Forms rejected submission (HTTP $statusCode).")
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        fun buildFormBody(submission: TesterFeedbackSubmission): String {
            val fields = mutableListOf<Pair<String, String>>()

            val trimmedName = submission.name.trim()
            if (trimmedName.isNotEmpty()) {
                fields += GoogleFormsSchema.ENTRY_NAME to trimmedName.take(120)
            }

            fields += GoogleFormsSchema.ENTRY_PHONE_MODEL to submission.phoneModel.trim().take(120)
            fields += GoogleFormsSchema.ENTRY_ANDROID_VERSION to submission.androidVersion

            GoogleFormsSchema.PRACTICED_LANGUAGE_OPTIONS
                .filter { it in submission.practicedLanguages }
                .forEach { fields += GoogleFormsSchema.ENTRY_LANGUAGES_PRACTICED to it }

            GoogleFormsSchema.APP_PART_OPTIONS
                .filter { it in submission.triedAppParts }
                .forEach { fields += GoogleFormsSchema.ENTRY_APP_PARTS_TRIED to it }

            fields += GoogleFormsSchema.ENTRY_OVERALL_RATING to submission.overallRating.toString()
            submission.sawVerificationError?.let {
                fields += GoogleFormsSchema.ENTRY_VERIFICATION_ERROR to it.formValue
            }
            submission.hadCrashOrFreeze?.let {
                fields += GoogleFormsSchema.ENTRY_CRASH_OR_FREEZE to it.formValue
            }

            fields += GoogleFormsSchema.ENTRY_BUGS_DESCRIPTION to submission.bugsDescription.trim().take(1500)
            fields += GoogleFormsSchema.ENTRY_LIKED_MOST to submission.likedMost.trim().take(1500)
            fields += GoogleFormsSchema.ENTRY_IMPROVE_NEXT to submission.improveNext.trim().take(1500)
            fields += GoogleFormsSchema.ENTRY_RECOMMEND_SCORE to submission.recommendScore.toString()

            GoogleFormsSchema.REQUESTED_LANGUAGE_OPTIONS
                .filter { it in submission.requestedLanguages }
                .forEach { fields += GoogleFormsSchema.ENTRY_REQUESTED_LANGUAGES to it }

            GoogleFormsSchema.REQUESTED_IMPROVEMENT_OPTIONS
                .filter { it in submission.requestedImprovements }
                .forEach { fields += GoogleFormsSchema.ENTRY_REQUESTED_IMPROVEMENTS to it }

            fields += "fvv" to "1"
            fields += "pageHistory" to "0"
            fields += "submissionTimestamp" to "-1"

            return fields.joinToString("&") { (key, value) ->
                "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
            }
        }
    }
}
