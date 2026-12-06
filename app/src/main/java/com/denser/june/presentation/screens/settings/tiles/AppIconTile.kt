package com.denser.june.presentation.screens.settings.tiles

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.denser.june.core.R
import com.denser.june.presentation.screens.settings.components.SettingsItem
import com.denser.june.presentation.utils.AppIcon
import com.denser.june.presentation.utils.AppIconManager

@Composable
fun AppIconTile() {
    val context = LocalContext.current
    var selected by remember { mutableStateOf(AppIconManager.current(context)) }

    SettingsItem(
        title = stringResource(R.string.app_icon),
        subtitle = stringResource(R.string.app_icon_desc),
        leadingContent = {
            Icon(
                painter = painterResource(R.drawable.palette_24px),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary
            )
        },
        content = {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                AppIcon.entries.forEach { icon ->
                    AppIconOption(
                        icon = icon,
                        label = stringResource(icon.label),
                        isSelected = icon == selected,
                        onClick = {
                            if (icon != selected) {
                                AppIconManager.set(context, icon)
                                selected = icon
                            }
                        }
                    )
                }
            }
        }
    )
}

@Composable
private fun AppIconOption(
    icon: AppIcon,
    label: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .size(52.dp)
            .clip(CircleShape)
            .border(
                width = if (isSelected) 3.dp else 0.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = CircleShape
            )
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .padding(if (isSelected) 5.dp else 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.fillMaxSize().clip(CircleShape)) {
            Image(
                painter = painterResource(icon.background),
                // Merged into the selectable option, so it names the radio button.
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // The foreground is drawn for a 108dp layer of which launchers show ~72dp.
            Image(
                painter = painterResource(icon.foreground),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().scale(1.5f)
            )
        }
    }
}
