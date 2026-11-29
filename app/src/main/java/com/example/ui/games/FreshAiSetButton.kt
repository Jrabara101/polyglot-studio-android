package com.example.ui.games

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.StudioIcons
import com.example.ui.components.TactileButton
import com.example.ui.theme.LocalStudioPalette

/** "Fresh AI Set": asks Gemini for a new round. Same look as the one in Syntax Sprint Quiz. */
@Composable
internal fun FreshAiSetButton(
    isGenerating: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioPalette.current
    TactileButton(
        onClick = onClick,
        enabled = enabled && !isGenerating,
        containerColor = palette.aiSoft,
        contentColor = palette.aiAccent,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = modifier.testTag(testTag)
    ) {
        if (isGenerating) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = palette.aiAccent,
                strokeWidth = 2.dp
            )
            Spacer(Modifier.width(6.dp))
            Text("Generating…", style = MaterialTheme.typography.labelLarge)
        } else {
            Icon(StudioIcons.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Fresh AI Set", style = MaterialTheme.typography.labelLarge)
        }
    }
}
