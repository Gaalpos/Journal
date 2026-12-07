package com.denser.june.presentation.screens.home.components

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.denser.june.presentation.navigation.AppNavigator
import com.denser.june.presentation.screens.settings.components.sheets.UpdateBottomSheet
import com.denser.june.presentation.screens.settings.components.sheets.UpdateSheetState
import com.denser.june.presentation.utils.AppUpdater
import com.denser.june.presentation.utils.UpdateChecker
import org.koin.compose.koinInject

private const val PREFS = "app_updates"
private const val KEY_LAST_CHECK = "last_auto_check"
private const val CHECK_INTERVAL_MS = 12 * 60 * 60 * 1000L

// Once per process: Home can be composed again (navigation, configuration changes).
private var checkedThisProcess = false

/**
 * In builds that update themselves, looks for a new release when the app opens (at most
 * every 12 hours) and offers it. Errors and "no update" stay silent; the check respects
 * the app's internet setting.
 */
@Composable
fun AutoUpdatePrompt(navigator: AppNavigator) {
    val context = LocalContext.current
    val appUpdater = koinInject<AppUpdater>()
    val updateChecker = koinInject<UpdateChecker>()
    var updateInfo by remember { mutableStateOf<Triple<String, String, String>?>(null) }

    LaunchedEffect(Unit) {
        if (checkedThisProcess || !appUpdater.canInstallInApp) return@LaunchedEffect
        checkedThisProcess = true
        appUpdater.cleanUp(context)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - prefs.getLong(KEY_LAST_CHECK, 0L) < CHECK_INTERVAL_MS) return@LaunchedEffect
        prefs.edit().putLong(KEY_LAST_CHECK, now).apply()
        updateChecker.checkForUpdates(
            context = context,
            onUpdateAvailable = { version, changelog, url -> updateInfo = Triple(version, changelog, url) },
            onNoUpdate = {},
            onError = {}
        )
    }

    UpdateBottomSheet(
        state = UpdateSheetState(updateInfo = updateInfo),
        onDismissChecking = {},
        onDismissUpdateInfo = { updateInfo = null },
        onDismissNoUpdate = {},
        onDismissError = {},
        onDismissInternetDisabled = {},
        navigator = navigator
    )
}
