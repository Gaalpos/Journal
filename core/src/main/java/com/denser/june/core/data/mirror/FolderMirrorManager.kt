package com.denser.june.core.data.mirror

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.denser.june.core.data.repository.MoodRepository
import com.denser.june.core.domain.repository.JournalRepository
import com.denser.june.core.domain.logging.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface FolderSyncStatus {
    data object Off : FolderSyncStatus
    data object Syncing : FolderSyncStatus
    data class Synced(val at: Long, val entries: Int) : FolderSyncStatus
    data class Failed(val message: String) : FolderSyncStatus
}

/**
 * Keeps the folder copy ([FolderMirror]) up to date: a short while after any entry, mood
 * check-in or tag changes, it writes what changed. Runs while the app process is alive.
 */
class FolderMirrorManager(
    private val context: Context,
    private val journalRepo: JournalRepository,
    private val moodRepo: MoodRepository,
    private val moodOptionsRepo: com.denser.june.core.data.repository.MoodOptionsRepository,
    private val scope: CoroutineScope,
) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val mirror = FolderMirror(context)
    private val mutex = Mutex()
    private var started = false

    private val _folderUri = MutableStateFlow(prefs.getString(KEY_URI, null))
    val folderUri: StateFlow<String?> = _folderUri.asStateFlow()

    private val _status = MutableStateFlow<FolderSyncStatus>(
        if (_folderUri.value == null) FolderSyncStatus.Off
        else prefs.getLong(KEY_LAST_SYNC, 0L).takeIf { it > 0 }
            ?.let { FolderSyncStatus.Synced(it, prefs.getInt(KEY_LAST_COUNT, 0)) } ?: FolderSyncStatus.Syncing
    )
    val status: StateFlow<FolderSyncStatus> = _status.asStateFlow()

    private val manualTrigger = MutableStateFlow(0)

    @OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun start() {
        if (started) return
        started = true
        scope.launch(Dispatchers.IO) {
            _folderUri.flatMapLatest { uri ->
                if (uri == null) flowOf(null)
                else combine(
                    journalRepo.getJournals(),
                    moodRepo.observeCheckIns(),
                    journalRepo.observeTags(),
                    moodOptionsRepo.options,
                    manualTrigger
                ) { journals, checkIns, tags, options, _ -> Snapshot(uri, journals, checkIns, tags, options) }
                    .debounce(DEBOUNCE_MS)
            }
                // A sync in progress is allowed to finish; the newest change waits and runs next.
                .conflate()
                .collect { snapshot ->
                    if (snapshot == null) {
                        _status.value = FolderSyncStatus.Off
                    } else if (snapshot.uri == _folderUri.value) {
                        runSync(snapshot)
                    }
                }
        }
    }

    private data class Snapshot(
        val uri: String,
        val journals: List<com.denser.june.core.domain.model.Journal>,
        val checkIns: List<com.denser.june.core.domain.model.MoodCheckIn>,
        val tags: List<com.denser.june.core.domain.model.Tag>,
        val options: com.denser.june.core.domain.model.MoodOptions,
    )

    private suspend fun runSync(snapshot: Snapshot) = mutex.withLock {
        _status.value = FolderSyncStatus.Syncing
        val result = withContext(Dispatchers.IO) {
            runCatching { mirror.sync(Uri.parse(snapshot.uri), snapshot.journals, snapshot.checkIns, snapshot.tags, snapshot.options) }
        }
        result.onSuccess { report ->
            val now = System.currentTimeMillis()
            prefs.edit().putLong(KEY_LAST_SYNC, now).putInt(KEY_LAST_COUNT, report.total).apply()
            _status.value = FolderSyncStatus.Synced(now, report.total)
        }.onFailure { e ->
            if (e is kotlinx.coroutines.CancellationException) throw e
            AppLogger.e(AppLogger.Category.BACKUP, "FolderMirror", "Folder sync failed", e)
            _status.value = FolderSyncStatus.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    /** Use [uri] (persistable read/write permission already taken) as the folder. */
    fun setFolder(uri: Uri) {
        val previous = _folderUri.value
        if (previous != null && previous != uri.toString()) releasePermission(previous)
        mirror.resetIndex()
        prefs.edit().putString(KEY_URI, uri.toString()).remove(KEY_LAST_SYNC).apply()
        _status.value = FolderSyncStatus.Syncing
        _folderUri.value = uri.toString()
    }

    /** Stop updating the folder. Files already there are left alone. */
    fun stop() {
        _folderUri.value?.let(::releasePermission)
        mirror.resetIndex()
        prefs.edit().clear().apply()
        _folderUri.value = null
        _status.value = FolderSyncStatus.Off
    }

    /** Rewrite everything, for example after files were removed from the folder by hand. */
    fun syncNow() {
        if (_folderUri.value == null) return
        mirror.resetIndex()
        _status.value = FolderSyncStatus.Syncing
        manualTrigger.value++
    }

    private fun releasePermission(uri: String) {
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                Uri.parse(uri),
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
    }

    private companion object {
        const val PREFS = "folder_mirror"
        const val KEY_URI = "folder_uri"
        const val KEY_LAST_SYNC = "last_sync"
        const val KEY_LAST_COUNT = "last_count"
        const val DEBOUNCE_MS = 2500L
    }
}
