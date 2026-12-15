package com.denser.june.presentation.screens.mood

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.denser.june.core.R
import com.denser.june.core.domain.model.MoodOption
import com.denser.june.core.domain.model.MoodOptionType
import com.denser.june.presentation.components.overlay.JuneBottomSheet
import com.denser.june.presentation.components.pickers.emoji.EmojiPickerSheet

/** Add or edit an emotion or reason: emoji, name and, for emotions, how pleasant it is. */
@Composable
fun MoodOptionEditDialog(
    type: MoodOptionType,
    option: MoodOption?,
    onSave: (emoji: String, name: String, pleasantness: Int) -> Unit,
    onHide: (() -> Unit)?,
    onReset: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val defaultName = option?.defaultLabel?.let(context::getString)
    var emoji by remember { mutableStateOf(option?.emoji ?: if (type == MoodOptionType.Emotion) "🙂" else "⭐") }
    var name by remember { mutableStateOf(option?.label(context).orEmpty()) }
    var pleasantness by remember { mutableIntStateOf(option?.pleasantness ?: 0) }
    var pickingEmoji by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    when {
                        option != null -> R.string.mood_option_edit_title
                        type == MoodOptionType.Emotion -> R.string.mood_option_new_emotion
                        else -> R.string.mood_option_new_factor
                    }
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .size(56.dp)
                            .clickable { pickingEmoji = true }
                    ) {
                        Box(contentAlignment = Alignment.Center) { Text(emoji, fontSize = 28.sp) }
                    }
                    Spacer(Modifier.width(12.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(40) },
                        label = { Text(stringResource(R.string.mood_option_name)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (type == MoodOptionType.Emotion) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.mood_option_kind), style = MaterialTheme.typography.labelLarge)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            listOf(
                                1 to R.string.mood_option_positive,
                                0 to R.string.mood_option_mixed,
                                -1 to R.string.mood_option_negative
                            ).forEachIndexed { index, (value, label) ->
                                SegmentedButton(
                                    selected = pleasantness == value,
                                    onClick = { pleasantness = value },
                                    shape = SegmentedButtonDefaults.itemShape(index, 3),
                                    icon = {}
                                ) { Text(stringResource(label), maxLines = 1) }
                            }
                        }
                    }
                }
                if (onHide != null || onReset != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        onHide?.let {
                            OutlinedButton(onClick = it) {
                                Text(stringResource(if (option?.isHidden == true) R.string.mood_option_show else R.string.mood_option_hide))
                            }
                        }
                        onReset?.let {
                            OutlinedButton(onClick = it) { Text(stringResource(R.string.mood_option_reset)) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && emoji.isNotBlank(),
                onClick = {
                    // A built-in keeps following the app language unless really renamed.
                    val savedName = if (defaultName != null && name.trim() == defaultName) "" else name
                    onSave(emoji, savedName, pleasantness)
                }
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )

    if (pickingEmoji) {
        EmojiPickerSheet(
            initialEmoji = emoji,
            onEmojiSelected = { picked ->
                if (picked != null) emoji = picked
                pickingEmoji = false
            },
            onDismiss = { pickingEmoji = false }
        )
    }
}

/** Every emotion or reason, hidden ones included: edit, hide, show again, or add. */
@Composable
fun MoodOptionsManageSheet(
    type: MoodOptionType,
    options: List<MoodOption>,
    onEdit: (MoodOption) -> Unit,
    onAdd: () -> Unit,
    onToggleHidden: (MoodOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.7f).dp
    JuneBottomSheet(onDismiss = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (type == MoodOptionType.Emotion) R.string.mood_options_emotions else R.string.mood_options_factors),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(onClick = onAdd) {
                    Icon(painterResource(R.drawable.add_24px), null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.mood_option_add))
                }
            }
            Text(
                stringResource(R.string.mood_options_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
            )
            Column(
                modifier = Modifier
                    .heightIn(max = maxHeight)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
            ) {
                options.forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onEdit(option) }
                            .padding(vertical = 4.dp, horizontal = 4.dp)
                    ) {
                        val dim = if (option.isHidden) Modifier.alpha(0.45f) else Modifier
                        Text(option.emoji, fontSize = 22.sp, modifier = dim.width(36.dp))
                        Text(
                            option.displayName(),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = dim.weight(1f)
                        )
                        IconButton(onClick = { onEdit(option) }) {
                            Icon(painterResource(R.drawable.edit_24px), stringResource(R.string.mood_option_edit_title))
                        }
                        IconButton(onClick = { onToggleHidden(option) }) {
                            Icon(
                                painterResource(if (option.isHidden) R.drawable.visibility_off_24px else R.drawable.visibility_24px),
                                stringResource(if (option.isHidden) R.string.mood_option_show else R.string.mood_option_hide)
                            )
                        }
                    }
                }
            }
        }
    }
}
