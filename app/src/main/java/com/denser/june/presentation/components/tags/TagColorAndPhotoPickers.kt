package com.denser.june.presentation.components.tags

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.denser.june.core.R
import com.denser.june.core.domain.model.Tag
import com.denser.june.core.domain.model.enums.TagColor
import com.denser.june.presentation.utils.TagColorUi

/** Swatches for a tag avatar's colour; the first one goes back to the category colour. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagColorPicker(
    previewTag: Tag,
    selectedColor: TagColor?,
    onColorSelect: (TagColor?) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = stringResource(R.string.tag_color_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            val defaultColors = TagColorUi.colorsFor(previewTag.copy(color = null))
            ColorSwatch(
                container = defaultColors.container,
                content = defaultColors.content,
                isSelected = selectedColor == null,
                label = stringResource(R.string.tag_color_default),
                showDefaultMark = true,
                onClick = { onColorSelect(null) }
            )
            TagColor.entries.forEach { color ->
                val colors = TagColorUi.colors(color)
                ColorSwatch(
                    container = colors.container,
                    content = colors.content,
                    isSelected = selectedColor == color,
                    label = color.name,
                    onClick = { onColorSelect(color) }
                )
            }
        }
    }
}

@Composable
private fun ColorSwatch(
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
    isSelected: Boolean,
    label: String,
    onClick: () -> Unit,
    showDefaultMark: Boolean = false
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .border(
                BorderStroke(if (isSelected) 3.dp else 0.dp, content),
                CircleShape
            )
            .background(container)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics {
                contentDescription = label
                selected = isSelected
            },
        contentAlignment = Alignment.Center
    ) {
        when {
            isSelected -> Icon(
                painter = painterResource(R.drawable.check_24px),
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(22.dp)
            )
            showDefaultMark -> Icon(
                painter = painterResource(R.drawable.colors_24px),
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** Use a photo as the tag's avatar, or remove it. */
@Composable
fun TagPhotoPicker(
    previewTag: Tag,
    hasPhoto: Boolean,
    onPickPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TagAvatar(tag = previewTag, size = 120.dp, respectPlusGating = false)
        Text(
            text = stringResource(R.string.tag_photo_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Button(onClick = onPickPhoto, modifier = Modifier.fillMaxWidth()) {
            Icon(
                painter = painterResource(R.drawable.add_photo_alternate_24px),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(stringResource(if (hasPhoto) R.string.tag_photo_change else R.string.tag_photo_choose))
        }
        if (hasPhoto) {
            OutlinedButton(onClick = onRemovePhoto, modifier = Modifier.fillMaxWidth()) {
                Icon(
                    painter = painterResource(R.drawable.delete_24px),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.tag_photo_remove))
            }
        }
    }
}
