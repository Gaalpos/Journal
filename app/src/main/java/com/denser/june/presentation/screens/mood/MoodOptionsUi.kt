package com.denser.june.presentation.screens.mood

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.denser.june.core.data.repository.MoodOptionsRepository
import com.denser.june.core.domain.model.MoodOption
import com.denser.june.core.domain.model.MoodOptions
import org.koin.compose.koinInject

/** The current emotions and reasons, with the user's names, emojis and own ones. */
@Composable
fun rememberMoodOptions(): MoodOptions {
    val repo = koinInject<MoodOptionsRepository>()
    val options by repo.options.collectAsStateWithLifecycle()
    return options
}

@Composable
fun MoodOption.displayName(): String = label(LocalContext.current)
