package com.denser.june.presentation.screens.settings.tiles

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.denser.june.core.R
import com.denser.june.core.data.mirror.FolderMirrorManager
import com.denser.june.core.data.mirror.FolderSyncStatus
import com.denser.june.presentation.screens.settings.components.SettingsItem
import org.koin.compose.koinInject

/**
 * Keep a live copy of the journal (.md files, photos, voice notes, moods, tags) in a folder
 * the user picks, for example one synced with Syncthing.
 */
@Composable
fun FolderSyncTile() {
    val context = LocalContext.current
    val manager = koinInject<FolderMirrorManager>()
    val folderUri by manager.folderUri.collectAsStateWithLifecycle()
    val status by manager.status.collectAsStateWithLifecycle()
    var showOptions by remember { mutableStateOf(false) }
    val failedMsg = stringResource(R.string.folder_sync_permission_failed)

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val granted = runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }.isSuccess
            if (granted) manager.setFolder(uri) else Toast.makeText(context, failedMsg, Toast.LENGTH_LONG).show()
        }
    }

    val subtitle = when (val s = status) {
        FolderSyncStatus.Off -> stringResource(R.string.folder_sync_desc)
        FolderSyncStatus.Syncing -> stringResource(R.string.folder_sync_syncing, folderLabel(folderUri))
        is FolderSyncStatus.Synced -> stringResource(
            R.string.folder_sync_synced,
            folderLabel(folderUri),
            DateUtils.getRelativeTimeSpanString(s.at, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
        )
        is FolderSyncStatus.Failed -> stringResource(R.string.folder_sync_failed, s.message)
    }

    SettingsItem(
        title = stringResource(R.string.folder_sync),
        subtitle = subtitle,
        leadingContent = {
            Icon(
                painterResource(if (status is FolderSyncStatus.Failed) R.drawable.sync_problem_24px else R.drawable.folder_open_24px),
                null,
                tint = if (status is FolderSyncStatus.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
            )
        },
        trailingContent = {
            Switch(
                checked = folderUri != null,
                onCheckedChange = { enabled -> if (enabled) picker.launch(null) else manager.stop() }
            )
        },
        onClick = { if (folderUri == null) picker.launch(null) else showOptions = true }
    )

    if (showOptions && folderUri != null) {
        AlertDialog(
            onDismissRequest = { showOptions = false },
            icon = { Icon(painterResource(R.drawable.folder_open_24px), null) },
            title = { Text(stringResource(R.string.folder_sync)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(folderLabel(folderUri), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.folder_sync_explainer), style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { manager.syncNow(); showOptions = false }) {
                            Text(stringResource(R.string.folder_sync_now))
                        }
                        OutlinedButton(onClick = { showOptions = false; picker.launch(null) }) {
                            Text(stringResource(R.string.folder_sync_change))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showOptions = false }) { Text(stringResource(R.string.action_close)) }
            },
            dismissButton = {
                TextButton(onClick = { manager.stop(); showOptions = false }) {
                    Text(stringResource(R.string.folder_sync_stop), color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }
}

/** "primary:Syncthing/Journal" → "Syncthing/Journal". */
private fun folderLabel(uri: String?): String {
    if (uri == null) return ""
    val docId = runCatching { DocumentsContract.getTreeDocumentId(Uri.parse(uri)) }.getOrNull() ?: return uri
    return docId.substringAfter(':').ifBlank { docId }
}
