package com.example.ui.feedback

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.feedback.CrashFreezeAnswer
import com.example.data.feedback.GoogleFormsSchema
import com.example.data.feedback.TesterFeedbackSubmission
import com.example.data.feedback.VerificationErrorAnswer
import com.example.data.feedback.detectAndroidVersionOption
import com.example.data.feedback.detectPhoneModel
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioIcons
import com.example.ui.components.TactileButton
import com.example.ui.theme.FranceCobalt
import com.example.ui.theme.GoldStreak
import com.example.ui.theme.JapanPersimmon
import com.example.ui.theme.LocalStudioPalette
import com.example.ui.theme.SpainSaffron
import com.example.ui.theme.StudioInk
import kotlinx.coroutines.launch

private val StarGold = Color(0xFFF5B301)
private val StarGoldSoftLight = Color(0xFFFFF6D6)
private val StarGoldSoftDark = Color(0xFF3E3213)

private val RATING_LABELS = listOf(
    "Needs major work",
    "Rough edges",
    "Solid start",
    "Really good!",
    "Love it!"
)

private val BUG_QUICK_CHIPS = listOf(
    "No bugs found — worked smoothly",
    "Slow loading",
    "Audio / mic issue",
    "Layout / touch glitch"
)

private val LIKED_QUICK_CHIPS = listOf(
    "Tactile games & UI",
    "Story Café dialogues",
    "Voice pronunciation tips",
    "Ink & Stroke drawing",
    "AI Live Tutor"
)

private val IMPROVE_QUICK_CHIPS = listOf(
    "More lessons & levels",
    "Offline mode",
    "Faster loading",
    "More languages"
)

private enum class FeedbackStep(val label: String, val headline: String) {
    VIBE("Overall Vibe", "How's the studio feeling?"),
    HEALTH("Health Check", "Quick app health check"),
    THOUGHTS("Your Thoughts", "In your own words"),
    ROADMAP("Roadmap & Send", "Shape what comes next")
}

data class FeedbackPrefillContext(
    val displayName: String = "",
    val phoneModel: String = detectPhoneModel(),
    val androidVersion: String = detectAndroidVersionOption(),
    val practicedLanguages: Set<String> = setOf("Japanese"),
    val triedAppParts: Set<String> = setOf(GoogleFormsSchema.PART_PROGRESS),
    val completedFeatureTitle: String? = null
)

/**
 * Tactile 4-step tester feedback modal styled to match Polyglot Studio's visual language
 * and connected directly to the Google Form submission endpoint.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeedbackDialog(
    prefill: FeedbackPrefillContext = FeedbackPrefillContext(),
    onSubmit: suspend (TesterFeedbackSubmission) -> Result<Unit>,
    onOpenInBrowser: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val palette = LocalStudioPalette.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var step by rememberSaveable { mutableStateOf(FeedbackStep.VIBE) }

    // Step 1
    var overallRating by rememberSaveable { mutableIntStateOf(0) }
    var recommendScore by rememberSaveable { mutableIntStateOf(-1) }

    // Step 2
    var verificationError by rememberSaveable { mutableStateOf<VerificationErrorAnswer?>(null) }
    var crashOrFreeze by rememberSaveable { mutableStateOf<CrashFreezeAnswer?>(null) }
    var bugsDescription by rememberSaveable { mutableStateOf("") }

    // Step 3
    var likedMost by rememberSaveable { mutableStateOf("") }
    var improveNext by rememberSaveable { mutableStateOf("") }

    // Step 4
    var requestedLanguages by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var requestedImprovements by rememberSaveable { mutableStateOf(emptyList<String>()) }

    // Auto-filled details (editable in collapsible drawer on Step 4)
    var showDetailsEditor by rememberSaveable { mutableStateOf(false) }
    var testerName by rememberSaveable { mutableStateOf(prefill.displayName) }
    var phoneModel by rememberSaveable {
        mutableStateOf(prefill.phoneModel.ifBlank { detectPhoneModel() })
    }
    var androidVersion by rememberSaveable {
        mutableStateOf(
            prefill.androidVersion.takeIf { it in GoogleFormsSchema.ANDROID_VERSION_OPTIONS }
                ?: detectAndroidVersionOption()
        )
    }
    var practicedLanguages by rememberSaveable {
        mutableStateOf(
            prefill.practicedLanguages
                .filter { it in GoogleFormsSchema.PRACTICED_LANGUAGE_OPTIONS }
                .ifEmpty { listOf("Japanese") }
        )
    }
    var triedAppParts by rememberSaveable {
        mutableStateOf(
            prefill.triedAppParts
                .filter { it in GoogleFormsSchema.APP_PART_OPTIONS }
                .ifEmpty { listOf(GoogleFormsSchema.PART_PROGRESS) }
        )
    }

    var isSending by remember { mutableStateOf(false) }
    var isSent by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(step, isSent) {
        scrollState.scrollTo(0)
    }

    val isStep1Valid = overallRating in 1..5 && recommendScore in 0..10
    val isStep2Valid = verificationError != null && crashOrFreeze != null && bugsDescription.isNotBlank()
    val isStep3Valid = likedMost.isNotBlank() && improveNext.isNotBlank()
    val isDetailsValid = phoneModel.isNotBlank() &&
        androidVersion in GoogleFormsSchema.ANDROID_VERSION_OPTIONS &&
        practicedLanguages.isNotEmpty() &&
        triedAppParts.isNotEmpty()
    val isStep4Valid = requestedLanguages.isNotEmpty() &&
        requestedImprovements.isNotEmpty() &&
        isDetailsValid

    val canAdvance = when (step) {
        FeedbackStep.VIBE -> isStep1Valid
        FeedbackStep.HEALTH -> isStep2Valid
        FeedbackStep.THOUGHTS -> isStep3Valid
        FeedbackStep.ROADMAP -> isStep4Valid
    }

    fun submitNow() {
        val submission = TesterFeedbackSubmission(
            name = testerName,
            phoneModel = phoneModel,
            androidVersion = androidVersion,
            practicedLanguages = practicedLanguages.toSet(),
            triedAppParts = triedAppParts.toSet(),
            overallRating = overallRating,
            sawVerificationError = verificationError,
            hadCrashOrFreeze = crashOrFreeze,
            bugsDescription = bugsDescription,
            likedMost = likedMost,
            improveNext = improveNext,
            recommendScore = recommendScore,
            requestedLanguages = requestedLanguages.toSet(),
            requestedImprovements = requestedImprovements.toSet()
        )
        val validationErrors = submission.validate()
        if (validationErrors.isNotEmpty()) {
            error = validationErrors.first()
            if (!isDetailsValid) showDetailsEditor = true
            return
        }
        isSending = true
        error = null
        scope.launch {
            onSubmit(submission)
                .onSuccess { isSent = true }
                .onFailure {
                    error = "Couldn't send right now. Check your connection and retry, or open the form in your browser."
                }
            isSending = false
        }
    }

    Dialog(
        onDismissRequest = { if (!isSending) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = !isSending
        )
    ) {
        BackHandler(enabled = !isSending && !isSent && step != FeedbackStep.VIBE) {
            step = FeedbackStep.entries[step.ordinal - 1]
            error = null
        }

        val modalShape = RoundedCornerShape(26.dp)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(horizontal = 14.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(bottom = 6.dp, end = 4.dp)
            ) {
                // Solid tactile offset drop-plate matching Polyglot Studio's design system
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .offset(x = 4.dp, y = 6.dp)
                        .clip(modalShape)
                        .background(palette.shadowColor)
                )

                Surface(
                    shape = modalShape,
                    color = palette.cardSurface,
                    border = BorderStroke(2.dp, palette.inkBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 720.dp)
                        .testTag("feedback_dialog")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Polyglot tri-color brand stripe
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                        ) {
                            Box(Modifier.weight(1f).height(7.dp).background(JapanPersimmon))
                            Box(Modifier.weight(1f).height(7.dp).background(SpainSaffron))
                            Box(Modifier.weight(1f).height(7.dp).background(FranceCobalt))
                        }

                        if (isSent) {
                            FeedbackSentCelebration(
                                testerName = testerName,
                                rating = overallRating,
                                nps = recommendScore,
                                onDone = onDismiss
                            )
                        } else {
                            // Modal header
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    val badgeText = prefill.completedFeatureTitle?.let {
                                        "COMPLETED • $it"
                                    } ?: "TESTER FEEDBACK"
                                    StudioBadge(
                                        text = badgeText,
                                        containerColor = if (prefill.completedFeatureTitle != null) {
                                            palette.successSoft
                                        } else {
                                            palette.languageTint
                                        },
                                        contentColor = if (prefill.completedFeatureTitle != null) {
                                            palette.success
                                        } else {
                                            palette.languageAccent
                                        },
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    IconButton(
                                        onClick = { if (!isSending) onDismiss() },
                                        enabled = !isSending,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("feedback_cancel")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(palette.subtleSurface)
                                                .border(1.dp, palette.inkBorder.copy(alpha = 0.4f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Close feedback",
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                val stepHeadline = if (step == FeedbackStep.VIBE && prefill.completedFeatureTitle != null) {
                                    "Nice round! How did it feel?"
                                } else {
                                    step.headline
                                }
                                Text(
                                    text = stepHeadline,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(end = 8.dp)
                                )

                                SegmentedStepBar(
                                    currentStep = step,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(end = 8.dp)
                                )
                            }

                            HorizontalDivider(color = palette.inkBorder.copy(alpha = 0.14f))

                            // Scrollable step content
                            AnimatedContent(
                                targetState = step,
                                transitionSpec = {
                                    val forward = targetState.ordinal >= initialState.ordinal
                                    (slideInHorizontally { w -> if (forward) w / 4 else -w / 4 } + fadeIn()) togetherWith
                                        (slideOutHorizontally { w -> if (forward) -w / 4 else w / 4 } + fadeOut())
                                },
                                label = "feedback_step_transition",
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .fillMaxWidth()
                            ) { activeStep ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(scrollState)
                                        .padding(horizontal = 18.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    when (activeStep) {
                                        FeedbackStep.VIBE -> VibeStepContent(
                                            overallRating = overallRating,
                                            recommendScore = recommendScore,
                                            enabled = !isSending,
                                            onSelectRating = { overallRating = it; error = null },
                                            onSelectNps = { recommendScore = it; error = null }
                                        )

                                        FeedbackStep.HEALTH -> HealthStepContent(
                                            verificationError = verificationError,
                                            crashOrFreeze = crashOrFreeze,
                                            bugsDescription = bugsDescription,
                                            enabled = !isSending,
                                            onSelectVerification = { verificationError = it; error = null },
                                            onSelectCrash = { crashOrFreeze = it; error = null },
                                            onBugsChange = { bugsDescription = it.take(1500); error = null }
                                        )

                                        FeedbackStep.THOUGHTS -> ThoughtsStepContent(
                                            likedMost = likedMost,
                                            improveNext = improveNext,
                                            enabled = !isSending,
                                            onLikedChange = { likedMost = it.take(1500); error = null },
                                            onImproveChange = { improveNext = it.take(1500); error = null }
                                        )

                                        FeedbackStep.ROADMAP -> RoadmapStepContent(
                                            requestedLanguages = requestedLanguages,
                                            requestedImprovements = requestedImprovements,
                                            showDetailsEditor = showDetailsEditor,
                                            testerName = testerName,
                                            phoneModel = phoneModel,
                                            androidVersion = androidVersion,
                                            practicedLanguages = practicedLanguages,
                                            triedAppParts = triedAppParts,
                                            error = error,
                                            enabled = !isSending,
                                            onToggleRequestedLanguage = { option ->
                                                requestedLanguages = toggleListOption(requestedLanguages, option)
                                                error = null
                                            },
                                            onToggleRequestedImprovement = { option ->
                                                requestedImprovements = toggleListOption(requestedImprovements, option)
                                                error = null
                                            },
                                            onToggleDetailsEditor = { showDetailsEditor = !showDetailsEditor },
                                            onNameChange = { testerName = it.take(120) },
                                            onPhoneModelChange = { phoneModel = it.take(120); error = null },
                                            onAndroidVersionChange = { androidVersion = it; error = null },
                                            onTogglePracticedLanguage = { option ->
                                                practicedLanguages = toggleListOption(practicedLanguages, option)
                                                error = null
                                            },
                                            onToggleTriedPart = { option ->
                                                triedAppParts = toggleListOption(triedAppParts, option)
                                                error = null
                                            },
                                            onOpenInBrowser = onOpenInBrowser
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = palette.inkBorder.copy(alpha = 0.14f))

                            // Sticky tactile footer bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (step == FeedbackStep.VIBE) {
                                    TextButton(
                                        onClick = onDismiss,
                                        enabled = !isSending,
                                        modifier = Modifier.testTag("feedback_later")
                                    ) {
                                        Text(
                                            text = "Not now",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    TactileButton(
                                        onClick = {
                                            step = FeedbackStep.entries[step.ordinal - 1]
                                            error = null
                                        },
                                        enabled = !isSending,
                                        containerColor = palette.subtleSurface,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                        modifier = Modifier.testTag("feedback_back")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Back", style = MaterialTheme.typography.labelLarge)
                                    }
                                }

                                Spacer(Modifier.weight(1f))

                                if (step != FeedbackStep.ROADMAP) {
                                    TactileButton(
                                        onClick = {
                                            step = FeedbackStep.entries[step.ordinal + 1]
                                            error = null
                                        },
                                        enabled = canAdvance && !isSending,
                                        containerColor = palette.languageAccent,
                                        contentColor = palette.onLanguageAccent,
                                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                                        modifier = Modifier.testTag("feedback_next")
                                    ) {
                                        Text("Continue", style = MaterialTheme.typography.labelLarge)
                                        Spacer(Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else {
                                    TactileButton(
                                        onClick = ::submitNow,
                                        enabled = canAdvance && !isSending,
                                        containerColor = palette.success,
                                        contentColor = palette.onSuccess,
                                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                                        modifier = Modifier.testTag("feedback_submit")
                                    ) {
                                        if (isSending) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = palette.onSuccess
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text("Sending…", style = MaterialTheme.typography.labelLarge)
                                        } else {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("Submit Feedback", style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentedStepBar(
    currentStep: FeedbackStep,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioPalette.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FeedbackStep.entries.forEach { entry ->
                val isCompleted = entry.ordinal < currentStep.ordinal
                val isCurrent = entry == currentStep
                val barColor by animateColorAsState(
                    targetValue = when {
                        isCurrent -> palette.languageAccent
                        isCompleted -> palette.success
                        else -> palette.subtleSurface
                    },
                    label = "step_bar_color_${entry.ordinal}"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(barColor)
                        .border(
                            width = if (isCurrent) 1.2.dp else 1.dp,
                            color = if (isCurrent || isCompleted) palette.inkBorder else palette.inkBorder.copy(alpha = 0.28f),
                            shape = CircleShape
                        )
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "STEP ${currentStep.ordinal + 1} OF ${FeedbackStep.entries.size}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.languageAccent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = currentStep.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun VibeStepContent(
    overallRating: Int,
    recommendScore: Int,
    enabled: Boolean,
    onSelectRating: (Int) -> Unit,
    onSelectNps: (Int) -> Unit
) {
    val palette = LocalStudioPalette.current
    val starSoft = if (palette.isDark) StarGoldSoftDark else StarGoldSoftLight

    // Star rating card
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.subtleSurface,
        border = BorderStroke(1.5.dp, palette.inkBorder.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Overall rating",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                StudioBadge(
                    text = if (overallRating == 0) "Tap a star" else RATING_LABELS[overallRating - 1],
                    containerColor = if (overallRating > 0) starSoft else palette.cardSurface,
                    contentColor = if (overallRating > 0) {
                        if (palette.isDark) StarGold else Color(0xFF8C6200)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.testTag("feedback_rating_label")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (star in 1..5) {
                    val filled = star <= overallRating
                    val isPeak = star == overallRating
                    val scale by animateFloatAsState(
                        targetValue = if (isPeak) 1.07f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "star_scale_$star"
                    )
                    val lift by animateDpAsState(
                        targetValue = if (filled) 0.dp else 2.dp,
                        label = "star_lift_$star"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .scale(scale)
                            .padding(bottom = 3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .offset(y = 3.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (filled) palette.shadowColor else palette.shadowColor.copy(alpha = 0.25f)
                                )
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (filled) starSoft else palette.cardSurface,
                            border = BorderStroke(
                                width = if (filled) 1.8.dp else 1.2.dp,
                                color = if (filled) palette.inkBorder else palette.inkBorder.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset(y = lift)
                                .defaultMinSize(minHeight = 52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .selectable(
                                    selected = isPeak,
                                    enabled = enabled,
                                    role = Role.RadioButton,
                                    onClick = { onSelectRating(star) }
                                )
                                .testTag("feedback_star_$star")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = "$star star${if (star > 1) "s" else ""}",
                                    tint = if (filled) StarGold else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 0-10 NPS card
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.subtleSurface,
        border = BorderStroke(1.5.dp, palette.inkBorder.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recommend to a friend?",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (recommendScore in 0..10) {
                    val (npsBg, npsFg, npsText) = when {
                        recommendScore >= 9 -> Triple(palette.successSoft, palette.success, "$recommendScore/10 • Promoter")
                        recommendScore >= 7 -> Triple(starSoft, if (palette.isDark) StarGold else Color(0xFF8C6200), "$recommendScore/10 • Neutral")
                        else -> Triple(palette.dangerSoft, palette.danger, "$recommendScore/10")
                    }
                    StudioBadge(text = npsText, containerColor = npsBg, contentColor = npsFg)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                NpsPillRow(
                    values = 0..5,
                    selectedValue = recommendScore,
                    enabled = enabled,
                    onSelect = onSelectNps
                )
                NpsPillRow(
                    values = 6..10,
                    selectedValue = recommendScore,
                    enabled = enabled,
                    onSelect = onSelectNps
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "0 · Not likely",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "10 · Very likely",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun NpsPillRow(
    values: IntRange,
    selectedValue: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit
) {
    val palette = LocalStudioPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for (value in values) {
            val isSelected = value == selectedValue
            val (bg, fg) = when {
                !isSelected -> palette.cardSurface to MaterialTheme.colorScheme.onSurface
                value >= 9 -> palette.success to palette.onSuccess
                value >= 7 -> GoldStreak to StudioInk
                else -> palette.danger to palette.onDanger
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = bg,
                border = BorderStroke(
                    width = if (isSelected) 1.8.dp else 1.dp,
                    color = if (isSelected) palette.inkBorder else palette.inkBorder.copy(alpha = 0.4f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .selectable(
                        selected = isSelected,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = { onSelect(value) }
                    )
                    .testTag("feedback_nps_$value")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = value.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = fg,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HealthStepContent(
    verificationError: VerificationErrorAnswer?,
    crashOrFreeze: CrashFreezeAnswer?,
    bugsDescription: String,
    enabled: Boolean,
    onSelectVerification: (VerificationErrorAnswer) -> Unit,
    onSelectCrash: (CrashFreezeAnswer) -> Unit,
    onBugsChange: (String) -> Unit
) {
    val palette = LocalStudioPalette.current

    // App Check verification error question
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Did you see the error \"couldn't verify this copy of the app\"?",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            val verifyTags = mapOf(
                VerificationErrorAnswer.NO to "feedback_verify_no",
                VerificationErrorAnswer.YES to "feedback_verify_yes",
                VerificationErrorAnswer.DID_NOT_USE_AI to "feedback_verify_no_ai"
            )
            VerificationErrorAnswer.entries.forEach { option ->
                val isSelected = verificationError == option
                val accentTint = if (option == VerificationErrorAnswer.YES) palette.dangerSoft else palette.languageTint
                val accentColor = if (option == VerificationErrorAnswer.YES) palette.danger else palette.languageAccent
                TactileChoiceChip(
                    label = option.shortLabel,
                    selected = isSelected,
                    enabled = enabled,
                    selectedContainerColor = accentTint,
                    selectedBorderColor = accentColor,
                    selectedContentColor = accentColor,
                    onClick = { onSelectVerification(option) },
                    modifier = Modifier.testTag(verifyTags.getValue(option))
                )
            }
        }
    }

    // Crash or freeze question
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Did the app crash, freeze, or close by itself?",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CrashFreezeAnswer.entries.forEach { option ->
                val isSelected = crashOrFreeze == option
                val isIssue = option == CrashFreezeAnswer.YES
                val bg = when {
                    !isSelected -> palette.cardSurface
                    isIssue -> palette.dangerSoft
                    else -> palette.successSoft
                }
                val fg = when {
                    !isSelected -> MaterialTheme.colorScheme.onSurface
                    isIssue -> palette.danger
                    else -> palette.success
                }
                val border = when {
                    !isSelected -> palette.inkBorder.copy(alpha = 0.45f)
                    isIssue -> palette.danger
                    else -> palette.success
                }
                val tag = if (isIssue) "feedback_crash_yes" else "feedback_crash_no"
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = bg,
                    border = BorderStroke(if (isSelected) 2.dp else 1.2.dp, border),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .selectable(
                            selected = isSelected,
                            enabled = enabled,
                            role = Role.RadioButton,
                            onClick = { onSelectCrash(option) }
                        )
                        .testTag(tag)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = fg,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(
                            text = option.shortLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    // Bug notes + 1-tap chips
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Describe any bugs or problems you found",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BUG_QUICK_CHIPS.forEachIndexed { idx, chipText ->
                QuickStarterChip(
                    label = chipText,
                    enabled = enabled,
                    onClick = {
                        val updated = if (idx == 0) {
                            chipText
                        } else {
                            appendStarter(bugsDescription, chipText)
                        }
                        onBugsChange(updated)
                    },
                    modifier = Modifier.testTag("feedback_bugs_quick_$idx")
                )
            }
        }
        TactileMultilineField(
            value = bugsDescription,
            onValueChange = onBugsChange,
            enabled = enabled,
            placeholder = "What you did, what happened, what you expected — or tap \"No bugs found\" above.",
            testTag = "feedback_bugs_input"
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThoughtsStepContent(
    likedMost: String,
    improveNext: String,
    enabled: Boolean,
    onLikedChange: (String) -> Unit,
    onImproveChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "What did you like most about the app?",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LIKED_QUICK_CHIPS.forEachIndexed { idx, chip ->
                QuickStarterChip(
                    label = chip,
                    enabled = enabled,
                    onClick = { onLikedChange(appendStarter(likedMost, chip)) },
                    modifier = Modifier.testTag("feedback_liked_quick_$idx")
                )
            }
        }
        TactileMultilineField(
            value = likedMost,
            onValueChange = onLikedChange,
            enabled = enabled,
            placeholder = "Favorite game, audio quality, design feel…",
            testTag = "feedback_liked_input"
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "What should we improve or add next?",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IMPROVE_QUICK_CHIPS.forEachIndexed { idx, chip ->
                QuickStarterChip(
                    label = chip,
                    enabled = enabled,
                    onClick = { onImproveChange(appendStarter(improveNext, chip)) },
                    modifier = Modifier.testTag("feedback_improve_quick_$idx")
                )
            }
        }
        TactileMultilineField(
            value = improveNext,
            onValueChange = onImproveChange,
            enabled = enabled,
            placeholder = "Anything confusing, missing, or worth polishing…",
            testTag = "feedback_improve_input"
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoadmapStepContent(
    requestedLanguages: List<String>,
    requestedImprovements: List<String>,
    showDetailsEditor: Boolean,
    testerName: String,
    phoneModel: String,
    androidVersion: String,
    practicedLanguages: List<String>,
    triedAppParts: List<String>,
    error: String?,
    enabled: Boolean,
    onToggleRequestedLanguage: (String) -> Unit,
    onToggleRequestedImprovement: (String) -> Unit,
    onToggleDetailsEditor: () -> Unit,
    onNameChange: (String) -> Unit,
    onPhoneModelChange: (String) -> Unit,
    onAndroidVersionChange: (String) -> Unit,
    onTogglePracticedLanguage: (String) -> Unit,
    onToggleTriedPart: (String) -> Unit,
    onOpenInBrowser: () -> Unit
) {
    val palette = LocalStudioPalette.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Which other languages should we add?",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            StudioBadge(
                text = if (requestedLanguages.isEmpty()) "Pick 1+" else "${requestedLanguages.size} picked",
                containerColor = palette.languageTint,
                contentColor = palette.languageAccent
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GoogleFormsSchema.REQUESTED_LANGUAGE_OPTIONS.forEachIndexed { idx, option ->
                TactileChoiceChip(
                    label = option,
                    selected = option in requestedLanguages,
                    enabled = enabled,
                    selectedContainerColor = palette.languageTint,
                    selectedBorderColor = palette.languageAccent,
                    selectedContentColor = palette.languageAccent,
                    onClick = { onToggleRequestedLanguage(option) },
                    modifier = Modifier.testTag("feedback_lang_opt_$idx")
                )
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Which improvements would you like most?",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            StudioBadge(
                text = if (requestedImprovements.isEmpty()) "Pick 1+" else "${requestedImprovements.size} picked",
                containerColor = palette.aiSoft,
                contentColor = palette.aiAccent
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GoogleFormsSchema.REQUESTED_IMPROVEMENT_OPTIONS.forEachIndexed { idx, option ->
                TactileChoiceChip(
                    label = option,
                    selected = option in requestedImprovements,
                    enabled = enabled,
                    selectedContainerColor = palette.aiSoft,
                    selectedBorderColor = palette.aiAccent,
                    selectedContentColor = palette.aiAccent,
                    onClick = { onToggleRequestedImprovement(option) },
                    modifier = Modifier.testTag("feedback_imp_opt_$idx")
                )
            }
        }
    }

    // Collapsible auto-filled tester & device context drawer
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.subtleSurface,
        border = BorderStroke(1.2.dp, palette.inkBorder.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable(enabled = enabled, onClick = onToggleDetailsEditor)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("feedback_details_toggle"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto-filled tester details",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${phoneModel.ifBlank { "Phone required" }} · $androidVersion · ${practicedLanguages.size} lang · ${triedAppParts.size} tried",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (showDetailsEditor) {
                        Icons.Rounded.KeyboardArrowUp
                    } else {
                        Icons.Rounded.KeyboardArrowDown
                    },
                    contentDescription = if (showDetailsEditor) "Hide details" else "Edit details",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = showDetailsEditor,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = palette.inkBorder.copy(alpha = 0.14f))

                    OutlinedTextField(
                        value = testerName,
                        onValueChange = onNameChange,
                        enabled = enabled,
                        singleLine = true,
                        label = { Text("Name (optional)") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("feedback_name_input")
                    )

                    OutlinedTextField(
                        value = phoneModel,
                        onValueChange = onPhoneModelChange,
                        enabled = enabled,
                        singleLine = true,
                        label = { Text("Phone model") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("feedback_phone_input")
                    )

                    Text(
                        text = "Android version",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GoogleFormsSchema.ANDROID_VERSION_OPTIONS.forEachIndexed { idx, ver ->
                            TactileChoiceChip(
                                label = ver,
                                selected = androidVersion == ver,
                                enabled = enabled,
                                selectedContainerColor = palette.languageTint,
                                selectedBorderColor = palette.languageAccent,
                                selectedContentColor = palette.languageAccent,
                                onClick = { onAndroidVersionChange(ver) },
                                modifier = Modifier.testTag("feedback_android_opt_$idx")
                            )
                        }
                    }

                    Text(
                        text = "Languages practiced",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GoogleFormsSchema.PRACTICED_LANGUAGE_OPTIONS.forEachIndexed { idx, lang ->
                            TactileChoiceChip(
                                label = lang,
                                selected = lang in practicedLanguages,
                                enabled = enabled,
                                selectedContainerColor = palette.languageTint,
                                selectedBorderColor = palette.languageAccent,
                                selectedContentColor = palette.languageAccent,
                                onClick = { onTogglePracticedLanguage(lang) },
                                modifier = Modifier.testTag("feedback_practiced_$idx")
                            )
                        }
                    }

                    Text(
                        text = "Parts of the app tried",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GoogleFormsSchema.APP_PART_OPTIONS.forEachIndexed { idx, part ->
                            TactileChoiceChip(
                                label = part,
                                selected = part in triedAppParts,
                                enabled = enabled,
                                selectedContainerColor = palette.successSoft,
                                selectedBorderColor = palette.success,
                                selectedContentColor = palette.success,
                                onClick = { onToggleTriedPart(part) },
                                modifier = Modifier.testTag("feedback_part_$idx")
                            )
                        }
                    }
                }
            }
        }
    }

    if (error != null) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.dangerSoft,
            border = BorderStroke(1.5.dp, palette.danger),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.danger,
                    modifier = Modifier.testTag("feedback_error")
                )
                TextButton(
                    onClick = onOpenInBrowser,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("feedback_open_browser")
                ) {
                    Text(
                        text = "Open Google Form in browser",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.danger
                    )
                }
            }
        }
    }
}

@Composable
private fun FeedbackSentCelebration(
    testerName: String,
    rating: Int,
    nps: Int,
    onDone: () -> Unit
) {
    val palette = LocalStudioPalette.current
    val firstName = testerName.trim().substringBefore(" ")
    val greeting = if (firstName.isNotBlank()) "Thank you, $firstName!" else "Thank you!"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = palette.successSoft,
            border = BorderStroke(2.dp, palette.success)
        ) {
            Box(
                modifier = Modifier.padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = StudioIcons.EmojiEvents,
                    contentDescription = "Feedback submitted",
                    tint = palette.success,
                    modifier = Modifier.size(44.dp)
                )
            }
        }

        Text(
            text = greeting,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Text(
            text = "Your response has been submitted to the Polyglot Studio tester board. Every note helps us make the next version sharper.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.subtleSurface,
            border = BorderStroke(1.dp, palette.inkBorder.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = palette.success,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "★ $rating/5 · NPS $nps/10 · Submitted",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        TactileButton(
            onClick = onDone,
            containerColor = palette.languageAccent,
            contentColor = palette.onLanguageAccent,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("feedback_done")
        ) {
            Text("Back to Studio", style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun TactileChoiceChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    selectedContainerColor: Color,
    selectedBorderColor: Color,
    selectedContentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioPalette.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) selectedContainerColor else palette.cardSurface,
        border = BorderStroke(
            width = if (selected) 1.8.dp else 1.2.dp,
            color = if (selected) selectedBorderColor else palette.inkBorder.copy(alpha = 0.42f)
        ),
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .semantics {
                this.selected = selected
                role = Role.Checkbox
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = selectedContentColor,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) selectedContentColor else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun QuickStarterChip(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioPalette.current
    Surface(
        shape = RoundedCornerShape(50),
        color = palette.subtleSurface,
        border = BorderStroke(1.dp, palette.inkBorder.copy(alpha = 0.35f)),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Text(
            text = "+ $label",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun TactileMultilineField(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    placeholder: String,
    testTag: String
) {
    val palette = LocalStudioPalette.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = palette.languageAccent,
            unfocusedBorderColor = palette.inkBorder.copy(alpha = 0.45f),
            focusedContainerColor = palette.cardSurface,
            unfocusedContainerColor = palette.cardSurface
        ),
        minLines = 2,
        maxLines = 4,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 80.dp)
            .testTag(testTag)
    )
}

private fun toggleListOption(current: List<String>, option: String): List<String> =
    if (option in current) current - option else current + option

private fun appendStarter(existing: String, addition: String): String {
    val trimmed = existing.trim()
    if (trimmed.isEmpty()) return addition
    if (trimmed.contains(addition, ignoreCase = true)) return existing
    return "$trimmed, $addition"
}
