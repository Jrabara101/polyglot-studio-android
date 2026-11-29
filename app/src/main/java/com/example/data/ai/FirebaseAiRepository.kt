package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.content.CalligraphyPromptItem
import com.example.data.content.QuizQuestionItem
import com.example.data.content.VoiceChallengeItem
import com.example.data.content.StoryChoiceSeed
import com.example.data.model.DifficultyLevel
import com.example.data.model.TargetLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.Chat
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Collections

private const val TAG = "FirebaseAiRepository"
private const val AI_TIMEOUT_MS = 60_000L

/** Each model in a fast-first fallback chain gets this long before the backup model is tried. */
internal const val MODEL_FALLBACK_TIMEOUT_MS = 20_000L

internal const val FAST_MODEL_NAME = "gemini-3.5-flash-lite"
internal const val STANDARD_MODEL_NAME = "gemini-3.8-flash"
internal const val TTS_MODEL_NAME = "gemini-3.1-flash-tts-preview"
internal const val LIVE_MODEL_NAME = "gemini-3.1-flash-live-preview"

/** Fast model first; standard Flash is an automatic backup if the fast model times out or 503s. */
internal val FAST_FALLBACK_MODELS = listOf(FAST_MODEL_NAME, STANDARD_MODEL_NAME)

/** A drawing passes at or above this score. The app decides, not the model. */
const val CALLIGRAPHY_PASS_SCORE = 65

data class CalligraphyEvaluation(
    val score: Int,
    val isPass: Boolean,
    val strokeFeedback: String,
    val improvementTip: String
)

/** Everything the grader needs about one drawing. */
data class CalligraphyRequest(
    val bitmap: Bitmap,
    val targetChar: String,
    val reading: String,
    val strokeHint: String,
    /** Strokes in the order drawn, e.g. "1. line from (30,40) to (70,40), going right". */
    val strokeDescription: String,
    val language: TargetLanguage,
    /** The drawn strokes as (x, y) points normalized 0–1 to the pad, in drawing order. */
    val inkStrokes: List<List<Pair<Float, Float>>> = emptyList(),
    /** Pad width ÷ height, so normalized x can be scaled back to the real shape. */
    val padAspect: Float = 1f
)

/**
 * Names the real reason an AI call failed instead of always saying "busy". The "busy" message
 * once hid an App Check rejection for days, so each known cause gets its own wording.
 */
internal fun aiFailureMessage(label: String, cause: Throwable?): String {
    val details = generateSequence(cause) { it.cause }
        .take(8)
        .joinToString(" | ") { "${it::class.java.simpleName}: ${it.message.orEmpty()}" }
    val lower = details.lowercase()
    return when {
        "app check" in lower || "attestation" in lower || "appcheck" in lower ->
            "$label couldn't verify this copy of the app. Please update or reinstall Polyglot Studio."
        Regex("\\b429\\b").containsMatchIn(details) || "resource_exhausted" in lower || "quota" in lower || "rate limit" in lower ->
            "$label has reached its AI limit for now. Please try again later."
        "unknownhost" in lower || "unable to resolve host" in lower || "connectexception" in lower ||
            "no address associated" in lower || "network is unreachable" in lower ->
            "$label needs an internet connection. Check your connection and try again."
        else -> "$label is busy right now. Please try again in a moment."
    }
}

class GradingUnavailableException(cause: Throwable?) : IllegalStateException(
    aiFailureMessage("Grading", cause).let { msg ->
        if (msg.endsWith("busy right now. Please try again in a moment.")) {
            "Grading is busy right now. Please try again in a moment, or tap Skip."
        } else {
            "$msg You can tap Skip."
        }
    },
    cause
)

/**
 * Tries each `(modelName, model)` in order with a per-model timeout, falling back to the next
 * model on timeouts or transient errors while immediately propagating external cancellation
 * (including outer timeouts).
 */
internal suspend fun <M, T> runWithModelFallback(
    label: String,
    models: List<Pair<String, M>>,
    timeoutMs: Long = MODEL_FALLBACK_TIMEOUT_MS,
    failureFactory: (Throwable?) -> Exception = { cause ->
        IllegalStateException(aiFailureMessage(label, cause), cause)
    },
    call: suspend (M) -> T
): T {
    var lastError: Throwable? = null
    for ((name, model) in models) {
        currentCoroutineContext().ensureActive()
        try {
            return withTimeout(timeoutMs) { call(model) }
        } catch (e: TimeoutCancellationException) {
            // Re-throw if an outer coroutine/timeout cancelled us rather than this per-model timeout.
            currentCoroutineContext().ensureActive()
            safeLogWarn("$label with $name timed out after ${timeoutMs}ms", e)
            lastError = e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            safeLogWarn("$label with $name failed", e)
            lastError = e
        }
    }
    throw failureFactory(lastError)
}

/**
 * Streams chunks from a list of model names with a per-model first-chunk timeout and automatic
 * pre-first-chunk failover. Maintains a canonical `(role, text)` transcript so failing over
 * mid-conversation seeds the backup model with full prior turns.
 */
internal fun <M> streamChatWithModelFallback(
    modelNames: List<String>,
    preferredIndex: Int,
    onPreferredIndexChanged: (Int) -> Unit,
    firstChunkTimeoutMs: Long = MODEL_FALLBACK_TIMEOUT_MS,
    openStream: (modelName: String) -> Flow<String>,
    onTurnCompleted: (fullReply: String) -> Unit = {}
): Flow<String> = flow {
    val orderedIndices = (preferredIndex until modelNames.size) + (0 until preferredIndex)
    var lastError: Throwable? = null

    for (idx in orderedIndices) {
        currentCoroutineContext().ensureActive()
        val name = modelNames[idx]
        var emittedAny = false
        val replyBuffer = StringBuilder()

        try {
            coroutineScope {
                val channel = Channel<Result<String>>(Channel.BUFFERED)
                val collectorJob = launch {
                    try {
                        openStream(name).collect { chunk ->
                            if (chunk.isNotEmpty()) {
                                channel.send(Result.success(chunk))
                            }
                        }
                        channel.close()
                    } catch (e: CancellationException) {
                        channel.close()
                        throw e
                    } catch (e: Exception) {
                        channel.trySend(Result.failure(e))
                        channel.close()
                    }
                }

                try {
                    val first = withTimeout(firstChunkTimeoutMs) {
                        channel.receiveCatching()
                    }
                    val firstValue = first.getOrNull()
                    if (firstValue != null) {
                        val text = firstValue.getOrThrow()
                        emittedAny = true
                        replyBuffer.append(text)
                        emit(text)

                        for (next in channel) {
                            val chunkText = next.getOrThrow()
                            replyBuffer.append(chunkText)
                            emit(chunkText)
                        }
                    }
                } finally {
                    collectorJob.cancel()
                }
            }

            onPreferredIndexChanged(idx)
            onTurnCompleted(replyBuffer.toString())
            return@flow
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (emittedAny) throw e
            safeLogWarn("Tutor stream with $name timed out waiting for first chunk", e)
            lastError = e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (emittedAny) throw e
            safeLogWarn("Tutor stream with $name failed before first chunk, trying fallback", e)
            lastError = e
        }
    }

    throw IllegalStateException(aiFailureMessage("Lumi", lastError), lastError)
}

private fun safeLogWarn(message: String, error: Throwable) {
    try {
        Log.w(TAG, message, error)
    } catch (_: Throwable) {
        // Pure JVM unit tests without Robolectric do not mock android.util.Log.
    }
}

private val LEADING_STROKE_COUNT = Regex("""^\s*\d+\s*strokes?\s*[:.,-]?\s*""", RegexOption.IGNORE_CASE)

/**
 * Parses Gemini's voice round, dropping blank, overlong and repeated phrases.
 * Throws when nothing usable is left, so the backup model is tried.
 */
internal fun parseGeneratedVoiceChallenges(raw: String, language: TargetLanguage): List<VoiceChallengeItem> {
    val arr = JSONObject(raw).getJSONArray("phrases")
    val stamp = System.currentTimeMillis()
    val items = (0 until arr.length()).mapNotNull { i ->
        val o = arr.getJSONObject(i)
        val phrase = o.optString("phrase").trim()
        val phonetic = o.optString("phonetic").trim()
        if (phrase.isEmpty() || phonetic.isEmpty() || phrase.length > 80) return@mapNotNull null
        VoiceChallengeItem(
            id = "ai_${language.code}_v_${stamp}_$i",
            targetPhrase = phrase,
            phonetic = phonetic,
            englishMeaning = o.optString("english").trim(),
            modeHint = o.optString("modeHint").trim().ifEmpty { "Listen & repeat cleanly" }
        )
    }.distinctBy { it.targetPhrase }
    if (items.isEmpty()) throw IllegalStateException("No usable phrases in the AI response.")
    return items
}

/**
 * Parses Gemini's writing round. Any stroke count the model added is removed from the hint, so
 * the game never checks a drawing against an unverified count. Japanese prompts must be one
 * character; other languages at most 16 characters.
 */
internal fun parseGeneratedCalligraphyPrompts(raw: String, language: TargetLanguage): List<CalligraphyPromptItem> {
    val arr = JSONObject(raw).getJSONArray("prompts")
    val stamp = System.currentTimeMillis()
    val maxLength = if (language == TargetLanguage.JAPANESE) 1 else 16
    val items = (0 until arr.length()).mapNotNull { i ->
        val o = arr.getJSONObject(i)
        val character = o.optString("character").trim()
        if (character.isEmpty() || character.codePointCount(0, character.length) > maxLength) return@mapNotNull null
        CalligraphyPromptItem(
            id = "ai_${language.code}_c_${stamp}_$i",
            character = character,
            phonetic = o.optString("phonetic").trim(),
            meaning = o.optString("meaning").trim(),
            strokeHint = o.optString("strokeHint").trim().replace(LEADING_STROKE_COUNT, "")
                .replaceFirstChar { it.uppercase() }
                .ifEmpty { "Copy the shape slowly and keep it centered on the pad." }
        )
    }.distinctBy { it.character }
    if (items.isEmpty()) throw IllegalStateException("No usable characters in the AI response.")
    return items
}

/** Parses the model's JSON. Throws if the score is missing so the next model can be tried. */
internal fun parseCalligraphyEvaluation(raw: String): CalligraphyEvaluation {
    val json = JSONObject(raw)
    require(json.has("score")) { "Grading response had no score" }
    val score = json.getInt("score").coerceIn(0, 100)
    return CalligraphyEvaluation(
        score = score,
        isPass = score >= CALLIGRAPHY_PASS_SCORE,
        strokeFeedback = json.optString("strokeFeedback").ifBlank { "Good effort on the main strokes." },
        improvementTip = json.optString("improvementTip").ifBlank { "Keep proportions balanced inside the square." }
    )
}

data class VoiceEvaluation(
    val transcript: String,
    val accuracyScore: Int,
    val feedback: String,
    val phoneticTip: String
)

data class StoryTurnResponse(
    val npcLine: String,
    val npcPhonetic: String,
    val npcEnglish: String,
    val replyFeedback: String,
    val naturalnessScore: Int,
    val suggestedReplies: List<StoryChoiceSeed>
)

/**
 * Holds canonical conversation history and per-model chat factories so Tutor streaming can
 * fail over cleanly from fast-lite to standard Flash without losing prior turns.
 */
class TutorChatSession internal constructor(
    internal val modelNames: List<String>,
    private val createChat: (modelName: String, history: List<Content>) -> Chat
) {
    private val lock = Any()
    private val canonicalHistory = mutableListOf<Content>()
    private var activeModelIndex: Int = 0
    private var activeChat: Chat? = null

    @Volatile
    internal var preferredIndex: Int = 0

    internal fun openStreamForModel(modelName: String, message: String): Flow<String> {
        val chat = synchronized(lock) {
            val targetIdx = modelNames.indexOf(modelName)
            val existing = activeChat
            if (existing != null && activeModelIndex == targetIdx) {
                existing
            } else {
                createChat(modelName, canonicalHistory.toList()).also {
                    activeChat = it
                    activeModelIndex = targetIdx
                }
            }
        }
        return flow {
            chat.sendMessageStream(message).collect { chunk ->
                val text = chunk.text.orEmpty()
                if (text.isNotEmpty()) emit(text)
            }
        }
    }

    internal fun recordCompletedTurn(userMessage: String, assistantReply: String) {
        synchronized(lock) {
            canonicalHistory += content(role = "user") { text(userMessage) }
            if (assistantReply.isNotBlank()) {
                canonicalHistory += content(role = "model") { text(assistantReply) }
            }
        }
    }
}

@OptIn(PublicPreviewAPI::class)
class FirebaseAiRepository {

    private val ttsCache = Collections.synchronizedMap(
        object : LinkedHashMap<String, ByteArray>(32, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ByteArray>?): Boolean =
                size > 24
        }
    )

    private val textModels: List<Pair<String, GenerativeModel>> by lazy {
        FAST_FALLBACK_MODELS.map { name ->
            name to Firebase.ai(backend = GenerativeBackend.googleAI())
                .generativeModel(modelName = name)
        }
    }

    private val quizModels: List<Pair<String, GenerativeModel>> by lazy {
        val quizSchema = Schema.obj(
            properties = mapOf(
                "questions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "prompt" to Schema.string(description = "English question prompt"),
                            "targetSnippet" to Schema.string(description = "Target language sentence with ___ blank"),
                            "options" to Schema.array(items = Schema.string(), description = "4 answer choices"),
                            "correctIndex" to Schema.integer(description = "0-based index of the correct option"),
                            "grammarRule" to Schema.string(description = "Short 1-2 sentence explanation")
                        )
                    )
                )
            )
        )
        FAST_FALLBACK_MODELS.map { name ->
            name to Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = name,
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = quizSchema
                }
            )
        }
    }

    private val voicePhraseModels: List<Pair<String, GenerativeModel>> by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "phrases" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "phrase" to Schema.string(description = "Natural everyday phrase in the target language"),
                            "phonetic" to Schema.string(description = "Syllable-hyphenated pronunciation guide; Hepburn romaji for Japanese"),
                            "english" to Schema.string(description = "Natural English translation"),
                            "modeHint" to Schema.string(description = "Short pronunciation focus, under 5 words")
                        )
                    )
                )
            )
        )
        jsonModels(schema)
    }

    private val calligraphyPromptModels: List<Pair<String, GenerativeModel>> by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "prompts" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "character" to Schema.string(description = "The character or short word to write"),
                            "phonetic" to Schema.string(description = "Reading or pronunciation guide"),
                            "meaning" to Schema.string(description = "Short English meaning"),
                            "strokeHint" to Schema.string(description = "One-sentence writing tip; never state a stroke count")
                        )
                    )
                )
            )
        )
        jsonModels(schema)
    }

    private fun jsonModels(schema: Schema): List<Pair<String, GenerativeModel>> =
        FAST_FALLBACK_MODELS.map { name ->
            name to Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = name,
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = schema
                }
            )
        }

    private val calligraphyModels: List<Pair<String, GenerativeModel>> by lazy {
        val evalSchema = Schema.obj(
            properties = mapOf(
                "score" to Schema.integer(description = "Accuracy score 0 to 100"),
                "strokeFeedback" to Schema.string(description = "Specific observation of shape, proportions and accents"),
                "improvementTip" to Schema.string(description = "Actionable next-attempt tip")
            )
        )
        FAST_FALLBACK_MODELS.map { name ->
            name to Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = name,
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = evalSchema
                }
            )
        }
    }

    /** Transcribes only. Never given the target phrase, so it can't echo it back. */
    private val voiceEvalModels: List<Pair<String, GenerativeModel>> by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "heard" to Schema.boolean(description = "True only if clear human speech is audible"),
                "transcript" to Schema.string(description = "Exactly what was said, uncorrected; empty if nothing was heard"),
                "romaji" to Schema.string(description = "Hepburn romaji of the transcript for Japanese; empty otherwise")
            )
        )
        FAST_FALLBACK_MODELS.map { name ->
            name to Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = name,
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = schema
                }
            )
        }
    }

    private val storyModels: List<Pair<String, GenerativeModel>> by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "npcLine" to Schema.string(description = "NPC response in the target language"),
                "npcPhonetic" to Schema.string(description = "Romaji or phonetic guide for the NPC line"),
                "npcEnglish" to Schema.string(description = "Natural English translation of NPC line"),
                "replyFeedback" to Schema.string(description = "Brief note on how natural the user's reply was"),
                "naturalnessScore" to Schema.integer(description = "Pragmatic naturalness score 0 to 100"),
                "suggestedReplies" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "targetText" to Schema.string(),
                            "phonetic" to Schema.string(),
                            "englishMeaning" to Schema.string()
                        )
                    ),
                    description = "2 to 3 natural reply choices for the learner's next turn"
                )
            )
        )
        FAST_FALLBACK_MODELS.map { name ->
            name to Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = name,
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = schema
                }
            )
        }
    }

    /** Cached TTS GenerativeModel per target language to avoid per-tap model allocations. */
    private val ttsModels: Map<TargetLanguage, GenerativeModel> by lazy {
        TargetLanguage.entries.associateWith { language ->
            val bcp47 = when (language) {
                TargetLanguage.JAPANESE -> "ja-JP"
                TargetLanguage.SPANISH -> "es-ES"
                TargetLanguage.FRENCH -> "fr-FR"
            }
            val voiceName = when (language) {
                TargetLanguage.JAPANESE -> "Kore"
                TargetLanguage.SPANISH -> "Aoede"
                TargetLanguage.FRENCH -> "Charon"
            }
            Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = TTS_MODEL_NAME,
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(
                        voice = Voice(voiceName),
                        languageCode = bcp47
                    )
                }
            )
        }
    }

    suspend fun synthesizeSpeechPcm(
        text: String,
        language: TargetLanguage,
        slow: Boolean = false
    ): ByteArray {
        val cacheKey = "${language.code}|$slow|$text"
        ttsCache[cacheKey]?.let { return it }

        val model = ttsModels.getValue(language)
        val paceInstruction = if (slow) {
            "Speak very slowly, clearly, and enunciate every syllable for a language learner"
        } else {
            "Speak naturally and clearly like a native ${language.displayName} tutor"
        }
        val prompt = "$paceInstruction: $text"

        return runWithTimeout("TTS") {
            val response = model.generateContent(prompt)
            val part = response.candidates.firstOrNull()?.content?.parts
                ?.filterIsInstance<InlineDataPart>()
                ?.firstOrNull()
                ?: throw IllegalStateException("TTS returned no audio data.")
            val bytes = part.inlineData
            if (bytes.isNotEmpty()) {
                ttsCache[cacheKey] = bytes
            }
            bytes
        }
    }

    /**
     * Grades a drawing. Tries each model in [FAST_FALLBACK_MODELS] with a [MODEL_FALLBACK_TIMEOUT_MS]
     * limit and throws [GradingUnavailableException] if none answers.
     */
    suspend fun evaluateCalligraphy(request: CalligraphyRequest): CalligraphyEvaluation {
        val prompt = content {
            image(request.bitmap)
            text(
                "You are a gentle, expert ${request.language.displayName} writing tutor. " +
                    "The learner attempted to write '${request.targetChar}' (${request.reading}) on a touch canvas. " +
                    "Expected strokes: ${request.strokeHint}. " +
                    "Strokes in the order the learner drew them (x,y from 0 to 100, origin top-left): " +
                    "${request.strokeDescription}. " +
                    "Evaluate legibility, proportions, stroke shapes and accents/diacritics. " +
                    "Do NOT comment on stroke order or stroke count; the app checks those separately. " +
                    "Score 65 or more only if the character is clearly recognizable. " +
                    "If the canvas is nearly blank, score below 20 and explain kindly."
            )
        }
        return runWithModelFallback(
            label = "Calligraphy grading",
            models = calligraphyModels,
            failureFactory = { GradingUnavailableException(it) }
        ) { model ->
            val raw = model.generateContent(prompt).text
                ?: throw IllegalStateException("Empty calligraphy evaluation.")
            parseCalligraphyEvaluation(raw)
        }
    }

    suspend fun generateQuizQuestions(
        language: TargetLanguage,
        difficulty: DifficultyLevel,
        count: Int = 4
    ): List<QuizQuestionItem> = runWithModelFallback("Quiz generation", quizModels) { model ->
        val response = model.generateContent(
            "Generate $count unique, engaging ${difficulty.label}-level ${language.displayName} grammar & syntax " +
                "multiple-choice questions for an English speaker. Keep targetSnippet concise with '___' for the blank, " +
                "provide exactly 4 distinct options, and a crisp 1-sentence grammarRule."
        )
        val raw = response.text ?: throw IllegalStateException("Empty quiz response.")
        val json = JSONObject(raw)
        val arr = json.getJSONArray("questions")
        (0 until arr.length()).map { idx ->
            val obj = arr.getJSONObject(idx)
            val optsArr = obj.getJSONArray("options")
            val opts = (0 until optsArr.length()).map { optsArr.getString(it) }
            QuizQuestionItem(
                id = "ai_${language.code}_${System.currentTimeMillis()}_$idx",
                prompt = obj.getString("prompt"),
                targetSnippet = obj.getString("targetSnippet"),
                options = opts,
                correctIndex = obj.optInt("correctIndex", 0).coerceIn(0, (opts.size - 1).coerceAtLeast(0)),
                grammarRule = obj.getString("grammarRule")
            )
        }
    }

    /**
     * A fresh Echo Voice Arena round from Gemini. These phrases have no bundled Kokoro clip,
     * so the sound button plays them with Gemini TTS.
     */
    suspend fun generateVoiceChallenges(
        language: TargetLanguage,
        difficulty: DifficultyLevel,
        count: Int = 5
    ): List<VoiceChallengeItem> = runWithModelFallback("Voice phrase generation", voicePhraseModels) { model ->
        val guide = if (language == TargetLanguage.JAPANESE) {
            "Write each phrase in natural Japanese script. phonetic must be Hepburn romaji split into syllables " +
                "with hyphens, words separated by spaces (e.g. 'E-ki wa do-ko de-su ka'); it is used to grade speech."
        } else {
            "phonetic is an English-style respelling with hyphens and the stressed syllable in capitals " +
                "(e.g. 'BWEH-nos DEE-as')."
        }
        val raw = model.generateContent(
            "Generate $count different short ${difficulty.label}-level ${language.displayName} phrases for an English " +
                "speaker to practise saying aloud: travel, food, daily life or small talk. Keep each under 12 words. $guide"
        ).text ?: throw IllegalStateException("Empty voice phrase response.")
        parseGeneratedVoiceChallenges(raw, language)
    }

    /**
     * A fresh Ink & Stroke Studio round from Gemini. Stroke counts are left out on purpose:
     * the game's stroke-count check only runs on reviewed bundled prompts.
     */
    suspend fun generateCalligraphyPrompts(
        language: TargetLanguage,
        difficulty: DifficultyLevel,
        count: Int = 5
    ): List<CalligraphyPromptItem> = runWithModelFallback("Writing prompt generation", calligraphyPromptModels) { model ->
        val scope = when (language) {
            TargetLanguage.JAPANESE -> when (difficulty) {
                DifficultyLevel.BEGINNER -> "single hiragana characters"
                DifficultyLevel.INTERMEDIATE -> "single katakana characters or very common kanji (JLPT N5)"
                DifficultyLevel.ADVANCED -> "single common kanji (JLPT N4 to N3)"
            } + ". character is exactly one character; phonetic is its romaji reading"
            TargetLanguage.SPANISH, TargetLanguage.FRENCH -> when (difficulty) {
                DifficultyLevel.BEGINNER -> "single accented letters or short words (up to 5 letters) with accents"
                DifficultyLevel.INTERMEDIATE -> "everyday words of 5 to 9 letters that use accents or special marks"
                DifficultyLevel.ADVANCED -> "longer words or very short phrases (up to 16 characters) rich in accents"
            } + ". phonetic is an English-style respelling such as 'kah-FAY'"
        }
        val raw = model.generateContent(
            "Generate $count different ${language.displayName} handwriting practice prompts for an English speaker: $scope. " +
                "strokeHint is one short sentence on shape, proportion or accent placement. Do not mention stroke counts."
        ).text ?: throw IllegalStateException("Empty writing prompt response.")
        parseGeneratedCalligraphyPrompts(raw, language)
    }

    suspend fun explainGrammarDetail(
        language: TargetLanguage,
        snippet: String,
        correctOption: String
    ): String = runWithModelFallback("Grammar explanation", textModels) { model ->
        val response = model.generateContent(
            "In 3 concise bullet-free sentences, explain why '$correctOption' fits '$snippet' in ${language.displayName} " +
                "and give one bonus everyday example with English translation."
        )
        response.text?.trim().takeIf { !it.isNullOrBlank() }
            ?: "That choice matches the grammatical structure of the sentence."
    }

    /**
     * Grades a spoken attempt honestly:
     * 1. A near-silent recording scores 0 on the phone and is never sent.
     * 2. The AI transcribes "blind": it is told the language but NOT the target phrase.
     * 3. The score is computed on the phone by comparing the transcript with the target
     *    ([SpeechScoring]); for Japanese, romaji is compared with [expectedReading].
     */
    suspend fun evaluateSpokenAudio(
        wavBytes: ByteArray,
        expectedPhrase: String,
        language: TargetLanguage,
        expectedReading: String? = null
    ): VoiceEvaluation {
        if (SpeechScoring.isSilent(wavBytes)) return SpeechScoring.noSpeech()
        val isJapanese = language == TargetLanguage.JAPANESE
        return runWithModelFallback("Voice evaluation", voiceEvalModels) { model ->
            val response = model.generateContent(
                content {
                    inlineData(wavBytes, "audio/wav")
                    text(
                        "You are a strict speech transcriber. This is a short recording of a language learner " +
                            "speaking ${language.displayName}. Write down exactly what they said, even if it is " +
                            "wrong, incomplete or mispronounced. Do not correct it and do not guess a likely phrase. " +
                            "If you cannot clearly hear human speech, set heard to false and leave transcript empty." +
                            if (isJapanese) " Also give the Hepburn romaji of what was said." else ""
                    )
                }
            )
            val raw = response.text ?: throw IllegalStateException("Empty voice evaluation.")
            val json = JSONObject(raw)
            val transcript = json.optString("transcript").trim()
            if (!json.optBoolean("heard", transcript.isNotEmpty()) || transcript.isEmpty()) {
                return@runWithModelFallback SpeechScoring.noSpeech()
            }
            val score = SpeechScoring.score(
                heardText = transcript,
                heardRomaji = json.optString("romaji").trim().ifEmpty { null },
                expectedPhrase = expectedPhrase,
                expectedReading = expectedReading,
                isJapanese = isJapanese
            )
            SpeechScoring.evaluation(transcript, score, expectedPhrase)
        }
    }

    suspend fun continueStoryTurn(
        scenarioTitle: String,
        language: TargetLanguage,
        difficulty: DifficultyLevel,
        historySummary: String,
        userReply: String
    ): StoryTurnResponse = runWithModelFallback("Story turn", storyModels) { model ->
        val response = model.generateContent(
            "You are roleplaying a friendly local character in the ${language.displayName} scenario '$scenarioTitle' " +
                "at ${difficulty.label} level. Recent dialogue:\n$historySummary\n" +
                "The learner just replied: \"$userReply\".\n" +
                "Respond naturally in ${language.displayName}, rate their reply's naturalness 0-100 with a short tip, " +
                "and provide 2 distinct natural next reply options with phonetic guide and English translation."
        )
        val raw = response.text ?: throw IllegalStateException("Empty story turn.")
        val json = JSONObject(raw)
        val arr = json.getJSONArray("suggestedReplies")
        val replies = (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            StoryChoiceSeed(
                targetText = o.getString("targetText"),
                phonetic = o.getString("phonetic"),
                englishMeaning = o.getString("englishMeaning")
            )
        }
        StoryTurnResponse(
            npcLine = json.getString("npcLine"),
            npcPhonetic = json.getString("npcPhonetic"),
            npcEnglish = json.getString("npcEnglish"),
            replyFeedback = json.optString("replyFeedback", "Natural phrasing!"),
            naturalnessScore = json.optInt("naturalnessScore", 85).coerceIn(0, 100),
            suggestedReplies = replies
        )
    }

    fun startTutorChat(language: TargetLanguage, difficulty: DifficultyLevel): TutorChatSession {
        val sys = content {
            text(
                "You are Lumi, an encouraging, playful ${language.displayName} (${language.nativeLabel}) tutor in Polyglot Studio. " +
                    "The learner's base language is English and their level is ${difficulty.label}. " +
                    "Always include the target script, a phonetic/romaji guide in parentheses, and a clear English translation for new phrases. " +
                    "Keep responses crisp, structured, and under 120 words unless asked for deeper grammar."
            )
        }
        val modelsByName = FAST_FALLBACK_MODELS.associateWith { modelName ->
            Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = modelName,
                systemInstruction = sys
            )
        }
        return TutorChatSession(
            modelNames = FAST_FALLBACK_MODELS,
            createChat = { modelName, history ->
                modelsByName.getValue(modelName).startChat(history = history)
            }
        )
    }

    fun sendTutorMessageStream(session: TutorChatSession, message: String): Flow<String> =
        streamChatWithModelFallback<Unit>(
            modelNames = session.modelNames,
            preferredIndex = session.preferredIndex,
            onPreferredIndexChanged = { session.preferredIndex = it },
            firstChunkTimeoutMs = MODEL_FALLBACK_TIMEOUT_MS,
            openStream = { modelName -> session.openStreamForModel(modelName, message) },
            onTurnCompleted = { fullReply -> session.recordCompletedTurn(message, fullReply) }
        )

    suspend fun connectLiveTutorSession(
        language: TargetLanguage,
        difficulty: DifficultyLevel
    ): LiveSession {
        val sys = content {
            text(
                "You are Lumi, a warm spoken ${language.displayName} conversation partner at ${difficulty.label} level. " +
                    "Speak mostly in short, natural ${language.displayName} sentences followed by brief English encouragement or gentle corrections."
            )
        }
        val voice = when (language) {
            TargetLanguage.JAPANESE -> Voice("Kore")
            TargetLanguage.SPANISH -> Voice("Aoede")
            TargetLanguage.FRENCH -> Voice("Charon")
        }
        val liveModel = Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
            modelName = LIVE_MODEL_NAME,
            generationConfig = liveGenerationConfig {
                responseModality = ResponseModality.AUDIO
                speechConfig = SpeechConfig(voice = voice)
            },
            systemInstruction = sys
        )
        return withTimeout(AI_TIMEOUT_MS) {
            liveModel.connect()
        }
    }

    private suspend fun <T> runWithTimeout(label: String, block: suspend () -> T): T {
        return try {
            withTimeout(AI_TIMEOUT_MS) { block() }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.e(TAG, "$label timed out after ${AI_TIMEOUT_MS}ms", e)
            throw IllegalStateException("$label timed out. Please try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "$label failed", e)
            throw e
        }
    }
}
