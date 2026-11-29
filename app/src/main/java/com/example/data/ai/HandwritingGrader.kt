package com.example.data.ai

import android.util.Log
import com.example.data.model.TargetLanguage
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.recognition.Ink
import com.google.mlkit.vision.digitalink.recognition.RecognitionContext
import com.google.mlkit.vision.digitalink.recognition.WritingArea
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

private const val TAG = "HandwritingGrader"
private const val DOWNLOAD_TIMEOUT_MS = 90_000L
/** Points are sent in a virtual writing area this many units tall (width keeps the pad's aspect). */
private const val AREA_UNITS = 1000f

class HandwritingModelUnavailableException(cause: Throwable?) : IllegalStateException(
    "Handwriting grading needs a one-time download (about 20 MB). " +
        "Connect to the internet and try again, or tap Skip.",
    cause
)

/**
 * Grades Ink & Stroke drawings on the phone with ML Kit Digital Ink Recognition. No Gemini call,
 * so grading can't be "busy"; it only needs internet once per language to fetch the model.
 */
class HandwritingGrader(
    private val modelManager: RemoteModelManager = RemoteModelManager.getInstance()
) {

    private fun modelFor(language: TargetLanguage): DigitalInkRecognitionModel {
        val tag = when (language) {
            TargetLanguage.JAPANESE -> "ja"
            TargetLanguage.SPANISH -> "es"
            TargetLanguage.FRENCH -> "fr"
        }
        val id = DigitalInkRecognitionModelIdentifier.fromLanguageTag(tag)
            ?: throw IllegalStateException("No handwriting model for $tag")
        return DigitalInkRecognitionModel.builder(id).build()
    }

    private suspend fun ensureDownloaded(model: DigitalInkRecognitionModel) {
        if (modelManager.isModelDownloaded(model).await()) return
        withTimeout(DOWNLOAD_TIMEOUT_MS) {
            modelManager.download(model, DownloadConditions.Builder().build()).await()
        }
    }

    /** Starts the one-time model download early (when the game opens). Failures are ignored here. */
    suspend fun prefetch(language: TargetLanguage) {
        try {
            ensureDownloaded(modelFor(language))
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) return
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Handwriting model prefetch failed for $language", e)
        }
    }

    suspend fun grade(request: CalligraphyRequest): CalligraphyEvaluation {
        if (request.inkStrokes.isEmpty()) return HandwritingScoring.evaluation(emptyList(), request.targetChar, request.strokeHint)
        val model = modelFor(request.language)
        try {
            ensureDownloaded(model)
        } catch (e: TimeoutCancellationException) {
            throw HandwritingModelUnavailableException(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw HandwritingModelUnavailableException(e)
        }

        val aspect = request.padAspect.takeIf { it > 0f } ?: 1f
        val ink = Ink.builder().apply {
            request.inkStrokes.forEach { points ->
                if (points.isEmpty()) return@forEach
                val stroke = Ink.Stroke.builder()
                points.forEach { (x, y) -> stroke.addPoint(Ink.Point.create(x * aspect * AREA_UNITS, y * AREA_UNITS)) }
                addStroke(stroke.build())
            }
        }.build()
        val context = RecognitionContext.builder()
            .setPreContext("")
            .setWritingArea(WritingArea(aspect * AREA_UNITS, AREA_UNITS))
            .build()

        val recognizer = DigitalInkRecognition.getClient(DigitalInkRecognizerOptions.builder(model).build())
        try {
            val candidates = recognizer.recognize(ink, context).await().candidates.map { it.text }
            Log.d(TAG, "Target '${request.targetChar}' -> top guesses ${candidates.take(5)}")
            return HandwritingScoring.evaluation(candidates, request.targetChar, request.strokeHint)
        } finally {
            recognizer.close()
        }
    }
}
