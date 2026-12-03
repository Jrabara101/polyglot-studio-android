package com.example.ui.feedback

import android.content.Context
import com.example.data.feedback.GoogleFormsSchema
import com.example.data.model.GameType
import com.example.data.model.TargetLanguage

/**
 * Tracks per-account feedback prompt state and which features/languages the learner has tried,
 * so the post-feature feedback modal prompts once automatically and pre-fills context accurately.
 */
class FeedbackPromptStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun hasPrompted(uid: String): Boolean = prefs.getBoolean("prompted_$uid", false)

    fun hasSubmitted(uid: String): Boolean = prefs.getBoolean("submitted_$uid", false)

    fun shouldAutoPromptAfterFeature(uid: String): Boolean =
        !hasSubmitted(uid) && !hasPrompted(uid)

    fun markPrompted(uid: String) {
        prefs.edit().putBoolean("prompted_$uid", true).apply()
    }

    fun markSubmitted(uid: String) {
        prefs.edit()
            .putBoolean("submitted_$uid", true)
            .putBoolean("prompted_$uid", true)
            .apply()
    }

    fun recordGameTried(uid: String, gameType: GameType) {
        recordAppPartTried(uid, GoogleFormsSchema.partForGame(gameType))
    }

    fun recordAppPartTried(uid: String, partLabel: String) {
        if (partLabel !in GoogleFormsSchema.APP_PART_OPTIONS) return
        val updated = LinkedHashSet(triedParts(uid)).apply { add(partLabel) }
        prefs.edit().putStringSet("parts_$uid", updated).apply()
    }

    fun triedParts(uid: String): Set<String> =
        prefs.getStringSet("parts_$uid", emptySet()).orEmpty().toSet()

    fun recordLanguagePracticed(uid: String, language: TargetLanguage) {
        val label = GoogleFormsSchema.languageLabel(language)
        val updated = LinkedHashSet(practicedLanguages(uid)).apply { add(label) }
        prefs.edit().putStringSet("langs_$uid", updated).apply()
    }

    fun practicedLanguages(uid: String): Set<String> =
        prefs.getStringSet("langs_$uid", emptySet()).orEmpty().toSet()

    companion object {
        private const val PREFS_NAME = "polyglot_feedback_prompt"
    }
}
