package com.example.ui.onboarding

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DifficultyLevel
import com.example.data.model.TargetLanguage
import com.example.ui.components.DifficultySelectorRow
import com.example.ui.components.LanguageSelectorRow
import com.example.ui.components.StudioIcons
import com.example.ui.components.TactileButton
import com.example.ui.components.TactileCard
import com.example.ui.theme.LocalStudioPalette
import com.example.ui.theme.PolyglotStudioTheme

/** Why the learner is studying. Saved on this phone for now; nothing reads it yet. */
enum class LearningGoal(val code: String, val label: String) {
    TRAVEL("travel", "Travel"),
    MEDIA("media", "Anime, music & films"),
    SCHOOL("school", "School"),
    CAREER("career", "Career or work abroad"),
    HERITAGE("heritage", "Family or heritage"),
    FUN("fun", "Just for fun");

    companion object {
        fun fromCode(code: String?): LearningGoal? = entries.firstOrNull { it.code == code }
    }
}

/** What the learner picked during onboarding. */
data class OnboardingResult(
    val language: TargetLanguage,
    val difficulty: DifficultyLevel,
    val goal: LearningGoal?,
    val dailyMinutes: Int?
)

/** Remembers on this phone which accounts finished (or skipped) onboarding, and their answers. */
class OnboardingStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("polyglot_onboarding", Context.MODE_PRIVATE)

    fun isDone(uid: String): Boolean = prefs.getBoolean("done_$uid", false)

    fun save(uid: String, result: OnboardingResult?) {
        prefs.edit().apply {
            putBoolean("done_$uid", true)
            result?.goal?.let { putString("goal_$uid", it.code) }
            result?.dailyMinutes?.let { putInt("minutes_$uid", it) }
        }.apply()
    }

    fun goal(uid: String): LearningGoal? = LearningGoal.fromCode(prefs.getString("goal_$uid", null))

    fun dailyMinutes(uid: String): Int? =
        prefs.getInt("minutes_$uid", 0).takeIf { it > 0 }
}

private enum class Step { WELCOME, LANGUAGE, GOAL, DAILY, LEVEL, STUDIO }

private val DAILY_OPTIONS = listOf(
    5 to "Casual · 5 min a day",
    10 to "Regular · 10 min a day",
    20 to "Serious · 20 min a day"
)

private fun languageNote(language: TargetLanguage): String = when (language) {
    TargetLanguage.JAPANESE ->
        "Japanese uses three writing systems. You'll trace kana and kanji by hand in Ink & Stroke Studio."
    TargetLanguage.SPANISH ->
        "Spanish has clear, steady vowels, so it's great for fast progress in Echo Voice Arena."
    TargetLanguage.FRENCH ->
        "French has silent letters and nasal vowels. Speech Guide slows them down so you can hear each sound."
}

private fun levelNote(level: DifficultyLevel): String = when (level) {
    DifficultyLevel.BEGINNER -> "I'm brand new or know only a few words."
    DifficultyLevel.INTERMEDIATE -> "I can read and say simple sentences."
    DifficultyLevel.ADVANCED -> "I can hold a basic conversation."
}

/**
 * First-run flow after sign-in: pick a language, a goal, a daily target and a level, then a
 * short tour of the practice modes. The theme follows the chosen language as the learner picks.
 * Every step can be skipped; [onSkip] keeps the learner's current settings.
 */
@Composable
fun OnboardingScreen(
    initialLanguage: TargetLanguage,
    initialDifficulty: DifficultyLevel,
    onFinish: (OnboardingResult) -> Unit,
    onSkip: () -> Unit
) {
    var step by rememberSaveable { mutableStateOf(Step.WELCOME) }
    var language by rememberSaveable { mutableStateOf(initialLanguage) }
    var difficulty by rememberSaveable { mutableStateOf(initialDifficulty) }
    var goal by rememberSaveable { mutableStateOf<LearningGoal?>(null) }
    var dailyMinutes by rememberSaveable { mutableStateOf<Int?>(null) }

    BackHandler(enabled = step != Step.WELCOME) { step = Step.entries[step.ordinal - 1] }

    fun next() {
        if (step == Step.STUDIO) {
            onFinish(OnboardingResult(language, difficulty, goal, dailyMinutes))
        } else {
            step = Step.entries[step.ordinal + 1]
        }
    }

    PolyglotStudioTheme(activeLanguage = language) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .safeDrawingPadding()
                .testTag("onboarding_root"),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                OnboardingTopBar(
                    step = step,
                    onBack = { step = Step.entries[step.ordinal - 1] },
                    onSkip = onSkip
                )

                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val forward = targetState.ordinal > initialState.ordinal
                        (slideInHorizontally { w -> if (forward) w / 4 else -w / 4 } + fadeIn()) togetherWith
                            (slideOutHorizontally { w -> if (forward) -w / 4 else w / 4 } + fadeOut())
                    },
                    label = "onboarding_step",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { current ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(top = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (current) {
                            Step.WELCOME -> WelcomeStep()
                            Step.LANGUAGE -> LanguageStep(language) { language = it }
                            Step.GOAL -> GoalStep(goal) { goal = it }
                            Step.DAILY -> DailyStep(dailyMinutes) { dailyMinutes = it }
                            Step.LEVEL -> LevelStep(difficulty) { difficulty = it }
                            Step.STUDIO -> StudioTourStep(language)
                        }
                    }
                }

                TactileButton(
                    onClick = ::next,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_next")
                ) {
                    Text(
                        text = when (step) {
                            Step.WELCOME -> "Let's get started"
                            Step.STUDIO -> "Start learning ${language.displayName}"
                            else -> "Continue"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingTopBar(step: Step, onBack: () -> Unit, onSkip: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            if (step != Step.WELCOME) {
                TextButton(onClick = onBack, modifier = Modifier.testTag("onboarding_back")) {
                    Icon(StudioIcons.ChevronLeft, contentDescription = "Back")
                }
            }
        }
        LinearProgressIndicator(
            progress = { (step.ordinal + 1f) / Step.entries.size },
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(CircleShape),
            color = LocalStudioPalette.current.languageAccent,
            trackColor = LocalStudioPalette.current.subtleSurface
        )
        TextButton(onClick = onSkip, modifier = Modifier.testTag("onboarding_skip")) {
            Text("Skip")
        }
    }
}

@Composable
private fun StepHeader(title: String, subtitle: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onBackground
    )
    Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(4.dp))
}

/** A tappable card that reads as a radio option to TalkBack. */
@Composable
private fun OptionCard(
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    content: @Composable () -> Unit
) {
    val palette = LocalStudioPalette.current
    TactileCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
            .semantics {
                this.selected = selected
                role = Role.RadioButton
            },
        containerColor = if (selected) palette.languageTint else palette.cardSurface,
        borderColor = if (selected) palette.languageAccent else palette.inkBorder,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
    ) {
        content()
    }
}

@Composable
private fun WelcomeStep() {
    StepHeader(
        title = "Welcome to Polyglot Studio",
        subtitle = "Most apps teach you to recognize words. Here you'll practice producing the " +
            "language: speaking, writing and real conversation."
    )
    FeatureRow(StudioIcons.Mic, "Speak and get feedback", "Pronunciation scores with tips on what to fix.")
    FeatureRow(StudioIcons.Brush, "Write by hand", "Draw characters and get AI grading on your strokes.")
    FeatureRow(StudioIcons.Forum, "Talk without pressure", "A private AI tutor that's patient with mistakes.")
    FeatureRow(StudioIcons.LocalFireDepartment, "Build a habit", "XP, streaks and mastery for every skill.")
    Text(
        text = "This takes about a minute.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun FeatureRow(icon: ImageVector, title: String, body: String) {
    val palette = LocalStudioPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(palette.languageTint),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = palette.languageAccent)
        }
        Column(modifier = Modifier.padding(start = 14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LanguageStep(selected: TargetLanguage, onSelect: (TargetLanguage) -> Unit) {
    StepHeader(
        title = "Which language do you want to learn?",
        subtitle = "You can switch any time from the Studio home."
    )
    LanguageSelectorRow(selectedLanguage = selected, onSelectLanguage = onSelect)
    TactileCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = languageNote(selected),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun GoalStep(selected: LearningGoal?, onSelect: (LearningGoal) -> Unit) {
    StepHeader(
        title = "What's your main reason?",
        subtitle = "We'll use this to pick stories and phrases that matter to you."
    )
    LearningGoal.entries.forEach { goal ->
        OptionCard(
            selected = goal == selected,
            onClick = { onSelect(goal) },
            tag = "goal_${goal.code}"
        ) {
            Text(goal.label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun DailyStep(selected: Int?, onSelect: (Int) -> Unit) {
    StepHeader(
        title = "How much time a day?",
        subtitle = "Small and steady beats long and rare. Your streak grows each day you practice."
    )
    DAILY_OPTIONS.forEach { (minutes, label) ->
        OptionCard(
            selected = minutes == selected,
            onClick = { onSelect(minutes) },
            tag = "daily_$minutes"
        ) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun LevelStep(selected: DifficultyLevel, onSelect: (DifficultyLevel) -> Unit) {
    StepHeader(
        title = "How much do you know already?",
        subtitle = "Pick your best guess. You can change it later."
    )
    DifficultySelectorRow(selectedDifficulty = selected, onSelectDifficulty = onSelect)
    TactileCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = levelNote(selected),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun StudioTourStep(language: TargetLanguage) {
    StepHeader(
        title = "Your practice studio",
        subtitle = "Each mode trains a different skill, so practice never feels the same twice."
    )
    FeatureRow(StudioIcons.Style, "Card Match", "Build vocabulary fast.")
    if (language == TargetLanguage.JAPANESE) {
        FeatureRow(StudioIcons.Brush, "Ink & Stroke Studio", "Draw kana and kanji; AI checks the form.")
    } else {
        FeatureRow(StudioIcons.Brush, "Ink & Stroke Studio", "Practice accented letters by hand.")
    }
    FeatureRow(StudioIcons.Quiz, "Grammar Quiz", "Use grammar in context, not just in tables.")
    FeatureRow(StudioIcons.GraphicEq, "Echo Voice Arena", "Say it out loud and get articulation tips.")
    FeatureRow(StudioIcons.MenuBook, "Story Café", "Role-play real situations in ${language.displayName}.")
    FeatureRow(StudioIcons.AutoAwesome, "Live Tutor", "Talk freely with a patient AI partner.")

    val palette = LocalStudioPalette.current
    TactileCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = palette.aiSoft,
        borderColor = palette.aiAccent
    ) {
        Text(
            text = "Mistakes are private. Only you hear your practice. We'll ask for the microphone " +
                "the first time you use a speaking mode.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
