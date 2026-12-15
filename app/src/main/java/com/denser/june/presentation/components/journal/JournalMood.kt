package com.denser.june.presentation.components.journal

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.denser.june.core.R
import com.denser.june.core.domain.model.JournalMood

/** The mood attached to an entry, as a slide in the editor's items pager. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JournalMoodItem(
    mood: JournalMood,
    onClick: (() -> Unit)?,
    onRemove: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val valence = mood.valenceLevel
    val accent = Color(valence.color)
    val container = accent.copy(alpha = 0.18f).compositeOver(MaterialTheme.colorScheme.surfaceContainer)
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = container,
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Box {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(valence.emoji, fontSize = 40.sp)
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = stringResource(valence.label),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                }
                val options = com.denser.june.presentation.screens.mood.rememberMoodOptions()
                val emotions = options.emotions(mood.emotions)
                if (emotions.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        emotions.forEach { emotion ->
                            MoodTag("${emotion.emoji} ${emotion.label(androidx.compose.ui.platform.LocalContext.current)}", MaterialTheme.colorScheme.surface)
                        }
                    }
                }
                val factors = options.factors(mood.factors)
                if (factors.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        factors.forEach { factor ->
                            MoodTag(
                                "${factor.emoji} ${factor.label(androidx.compose.ui.platform.LocalContext.current)}",
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                        }
                    }
                }
            }
            if (onRemove != null) {
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                ) {
                    Icon(
                        painterResource(R.drawable.close_24px),
                        contentDescription = stringResource(R.string.remove_mood),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MoodTag(text: String, color: Color) {
    Surface(shape = RoundedCornerShape(50), color = color) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

/** An entry's mood in one pill on home cards: the feeling's emoji and the emotions felt. */
@Composable
fun JournalMoodPill(mood: JournalMood?, modifier: Modifier = Modifier) {
    if (mood == null) return
    val valence = mood.valenceLevel
    val accent = Color(valence.color)
    val context = androidx.compose.ui.platform.LocalContext.current
    val emotions = com.denser.june.presentation.screens.mood.rememberMoodOptions().emotions(mood.emotions)
    val text = if (emotions.isEmpty()) stringResource(valence.label)
    else emotions.joinToString(", ") { it.label(context) }
    Surface(
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.22f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 3.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(valence.emoji, fontSize = 14.sp)
            Spacer(Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
