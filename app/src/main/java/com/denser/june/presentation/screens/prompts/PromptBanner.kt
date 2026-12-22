package com.denser.june.presentation.screens.prompts

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.denser.june.core.R

/** The question an entry answers, or the intention it is about: above the title in the editor, smaller on entry cards. */
@Composable
fun PromptBanner(
    prompt: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    emoji: String = "💭",
    removeLabel: String = stringResource(R.string.prompt_remove),
    onRemove: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (compact) 12.dp else 16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (compact) 0.6f else 0.8f),
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(
                start = if (compact) 10.dp else 14.dp,
                end = if (onRemove != null) 4.dp else if (compact) 10.dp else 14.dp,
                top = if (compact) 6.dp else 10.dp,
                bottom = if (compact) 6.dp else 10.dp
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(emoji, style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(if (compact) 6.dp else 10.dp))
            Text(
                text = prompt,
                modifier = Modifier.weight(1f),
                style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall,
                fontStyle = FontStyle.Italic,
                maxLines = if (compact) 2 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis
            )
            if (onRemove != null) {
                IconButton(onClick = onRemove, modifier = Modifier.size(36.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.close_24px),
                        contentDescription = removeLabel,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
