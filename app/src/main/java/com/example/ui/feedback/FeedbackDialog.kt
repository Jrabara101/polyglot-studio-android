package com.example.ui.feedback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.data.repository.FEEDBACK_MAX_CHARS
import kotlinx.coroutines.launch

private val StarGold = Color(0xFFF5B301)

private val RATING_LABELS = listOf("Terrible", "Not great", "Okay", "Good", "Love it!")

/**
 * Asks the learner for a 1-5 star rating and an optional message, then sends it with [onSubmit].
 * Shows a thank-you once it's saved; keeps the dialog open with an error if saving fails.
 */
@Composable
fun FeedbackDialog(
    onSubmit: suspend (rating: Int, message: String) -> Result<String>,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var rating by rememberSaveable { mutableIntStateOf(0) }
    var message by rememberSaveable { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var isSent by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSending) onDismiss() },
        properties = DialogProperties(dismissOnClickOutside = !isSending),
        modifier = Modifier.testTag("feedback_dialog"),
        title = {
            Text(if (isSent) "Thank you!" else "How are you enjoying Polyglot Studio?")
        },
        text = {
            if (isSent) {
                Text(
                    text = "Your feedback helps us make the games better.",
                    style = MaterialTheme.typography.bodyLarge
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StarRow(rating = rating, enabled = !isSending, onRate = { rating = it; error = null })
                    Text(
                        text = if (rating == 0) "Tap a star to rate" else RATING_LABELS[rating - 1],
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().testTag("feedback_rating_label")
                    )
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it.take(FEEDBACK_MAX_CHARS) },
                        enabled = !isSending,
                        label = { Text("Tell us more (optional)") },
                        placeholder = { Text("What did you like? What should we fix?") },
                        supportingText = {
                            Text(
                                text = "${message.length} / $FEEDBACK_MAX_CHARS",
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.End
                            )
                        },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 96.dp)
                            .testTag("feedback_message")
                    )
                    error?.let {
                        Text(
                            text = it,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.testTag("feedback_error")
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (isSent) {
                TextButton(onClick = onDismiss, modifier = Modifier.testTag("feedback_done")) {
                    Text("Done")
                }
            } else {
                TextButton(
                    onClick = {
                        isSending = true
                        error = null
                        scope.launch {
                            onSubmit(rating, message)
                                .onSuccess { isSent = true }
                                .onFailure { error = "Couldn't send your feedback. Check your connection and try again." }
                            isSending = false
                        }
                    },
                    enabled = rating > 0 && !isSending,
                    modifier = Modifier.testTag("feedback_submit")
                ) {
                    if (isSending) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Send")
                    }
                }
            }
        },
        dismissButton = {
            if (!isSent) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isSending,
                    modifier = Modifier.testTag("feedback_cancel")
                ) {
                    Text("Not now")
                }
            }
        }
    )
}

@Composable
private fun StarRow(rating: Int, enabled: Boolean, onRate: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (star in 1..5) {
            val filled = star <= rating
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = "$star star${if (star > 1) "s" else ""}",
                tint = if (filled) StarGold else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .selectable(
                        selected = star == rating,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = { onRate(star) }
                    )
                    .size(40.dp)
                    .testTag("feedback_star_$star")
            )
        }
    }
}
