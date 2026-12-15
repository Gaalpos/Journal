package com.denser.june.presentation.screens.settings.tiles

import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.denser.june.core.R
import com.denser.june.core.domain.preferences.JournalPreferences
import com.denser.june.presentation.components.JuneSwitchTile
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
fun TagCategoriesAtBottomTile() {
    val journalPrefs = koinInject<JournalPreferences>()
    val scope = rememberCoroutineScope()
    val atBottom by journalPrefs.isTagCategoriesAtBottom().collectAsStateWithLifecycle(initialValue = false)

    JuneSwitchTile(
        title = stringResource(R.string.tag_categories_at_bottom),
        subtitle = stringResource(R.string.tag_categories_at_bottom_desc),
        iconRes = R.drawable.groups_24px,
        checked = atBottom,
        onCheckedChange = { enabled -> scope.launch { journalPrefs.setTagCategoriesAtBottom(enabled) } }
    )
}
